package io.github.xxfast.t3code.plugin.web

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.util.Disposer
import com.intellij.ui.jcef.JBCefBrowser
import com.intellij.ui.jcef.JBCefJSQuery
import io.github.xxfast.t3code.plugin.ui.RichFrameSession
import io.github.xxfast.t3code.protocol.T3Json
import javax.swing.JComponent
import kotlin.math.min
import kotlinx.serialization.json.JsonObject
import org.cef.browser.CefBrowser
import org.cef.browser.CefFrame
import org.cef.callback.CefCallback
import org.cef.handler.CefLoadHandlerAdapter
import org.cef.handler.CefRequestHandlerAdapter
import org.cef.handler.CefResourceHandler
import org.cef.handler.CefResourceHandlerAdapter
import org.cef.handler.CefResourceRequestHandler
import org.cef.handler.CefResourceRequestHandlerAdapter
import org.cef.misc.BoolRef
import org.cef.misc.IntRef
import org.cef.misc.StringRef
import org.cef.network.CefRequest
import org.cef.network.CefResponse

/**
 * The origin the host page is served on. Not a real host: requests to it never leave the
 * browser, [RichFrameResources] answers them from the plugin's classpath. A fake `http` host
 * needs no scheme registration, which CEF only takes before it starts.
 */
private const val RICH_FRAME_ORIGIN: String = "http://t3code-rich-frame.invalid"
private const val RICH_FRAME_PAGE: String = "$RICH_FRAME_ORIGIN/rich-frame.html"

/**
 * A rich output frame, or null where this IDE has no JCEF. The only way to a
 * [RichFrameBrowser]: the class resolves JCEF, so it's touched behind [isJcefSupported].
 */
fun openRichFrame(onMessage: (JsonObject) -> Unit): RichFrameSession? =
  if (isJcefSupported()) RichFrameBrowser(onMessage) else null

/**
 * A [JBCefBrowser] on the host page, off-screen rendered so its component is a plain Swing
 * panel Compose's `SwingPanel` can carry inside the timeline. Page to Kotlin is a
 * [JBCefJSQuery] the page calls as `window.__t3Send(json)`, injected once the page has loaded;
 * Kotlin to page is `window.__t3host.receive(message)` through `executeJavaScript`.
 */
private class RichFrameBrowser(private val onMessage: (JsonObject) -> Unit) : RichFrameSession {
  private val browser: JBCefBrowser = JBCefBrowser.createBuilder()
    .setOffScreenRendering(true)
    .setEnableOpenDevToolsMenuItem(false)
    .build()
  private val query: JBCefJSQuery = JBCefJSQuery.create(browser)

  @Volatile private var disposed: Boolean = false

  init {
    query.addHandler { json ->
      if (!disposed) {
        val message: JsonObject? = runCatching { T3Json.parseToJsonElement(json) as? JsonObject }
          .getOrNull()
        if (message != null) onMessage(message) else LOG.warn("Rich frame sent non-JSON: $json")
      }
      null
    }
    browser.jbCefClient.addRequestHandler(RichFrameResources(), browser.cefBrowser)
    browser.jbCefClient.addLoadHandler(
      object : CefLoadHandlerAdapter() {
        override fun onLoadEnd(browser: CefBrowser?, frame: CefFrame?, httpStatusCode: Int) {
          if (frame?.isMain != true || disposed) return
          // The page queues what it has to say until this lands, then says it's ready
          val attach: String = "window.__t3Send = function (s) { ${query.inject("s")} };" +
            "if (window.__t3host) window.__t3host.attached();"
          browser?.executeJavaScript(attach, frame.url, 0)
        }
      },
      browser.cefBrowser,
    )
    browser.loadURL(RICH_FRAME_PAGE)
  }

  override val component: JComponent get() = browser.component

  override fun send(message: JsonObject) {
    if (disposed) return
    val script: String = "if (window.__t3host) window.__t3host.receive($message);"
    browser.cefBrowser.executeJavaScript(script, RICH_FRAME_PAGE, 0)
  }

  override fun dispose() {
    if (disposed) return
    disposed = true
    Disposer.dispose(query)
    Disposer.dispose(browser)
  }

  private companion object {
    val LOG: Logger = Logger.getInstance(RichFrameBrowser::class.java)
  }
}

/**
 * Serves the host page and its vendored libraries from `resources/web` for requests to
 * [RICH_FRAME_ORIGIN]; everything else, the server's signed URLs in the frames included, goes
 * to CEF's own handling. Only a plain path under `web/` is served, nothing with `..`.
 */
private class RichFrameResources : CefRequestHandlerAdapter() {
  private val resources: CefResourceRequestHandler = object : CefResourceRequestHandlerAdapter() {
    override fun getResourceHandler(
      browser: CefBrowser?,
      frame: CefFrame?,
      request: CefRequest?,
    ): CefResourceHandler? {
      val url: String = request?.url ?: return null
      if (!url.startsWith("$RICH_FRAME_ORIGIN/")) return null
      val path: String = url.removePrefix("$RICH_FRAME_ORIGIN/").substringBefore('?')
        .substringBefore('#')
      return ClasspathResource(path)
    }
  }

  override fun getResourceRequestHandler(
    browser: CefBrowser?,
    frame: CefFrame?,
    request: CefRequest?,
    isNavigation: Boolean,
    isDownload: Boolean,
    requestInitiator: String?,
    disableDefaultHandling: BoolRef?,
  ): CefResourceRequestHandler? =
    if (request?.url?.startsWith(RICH_FRAME_ORIGIN) == true) resources else null
}

private val SAFE_PATH: Regex = Regex("^[A-Za-z0-9_][A-Za-z0-9_./-]*$")

/** One classpath file as a CEF response, read whole: the largest is mermaid at 3.5 MB. */
private class ClasspathResource(path: String) : CefResourceHandlerAdapter() {
  private val bytes: ByteArray? = path
    .takeIf { SAFE_PATH.matches(it) && !it.contains("..") }
    ?.let { RichFrameResources::class.java.classLoader.getResourceAsStream("web/$it") }
    ?.use { it.readAllBytes() }
  private val mimeType: String = when (path.substringAfterLast('.', "")) {
    "html" -> "text/html"
    "js" -> "application/javascript"
    "css" -> "text/css"
    "woff2" -> "font/woff2"
    "svg" -> "image/svg+xml"
    else -> "application/octet-stream"
  }
  private var offset: Int = 0

  override fun processRequest(request: CefRequest?, callback: CefCallback?): Boolean {
    callback?.Continue()
    return true
  }

  override fun getResponseHeaders(
    response: CefResponse?,
    responseLength: IntRef?,
    redirectUrl: StringRef?,
  ) {
    response ?: return
    val body: ByteArray? = bytes
    if (body == null) {
      response.status = 404
      response.mimeType = "text/plain"
      responseLength?.set(0)
      return
    }
    response.status = 200
    response.mimeType = mimeType
    response.setHeaderByName("Cache-Control", "no-store", true)
    responseLength?.set(body.size)
  }

  override fun readResponse(
    dataOut: ByteArray?,
    bytesToRead: Int,
    bytesRead: IntRef?,
    callback: CefCallback?,
  ): Boolean {
    val body: ByteArray? = bytes
    if (body == null || dataOut == null || offset >= body.size) {
      bytesRead?.set(0)
      return false
    }
    val count: Int = min(bytesToRead, body.size - offset)
    System.arraycopy(body, offset, dataOut, 0, count)
    offset += count
    bytesRead?.set(count)
    return true
  }
}
