package io.github.xxfast.t3code.plugin.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.xxfast.t3code.protocol.T3Json
import io.github.xxfast.t3code.protocol.generated.McpAppCallToolResult
import io.github.xxfast.t3code.protocol.generated.McpAppReadResourceResult
import io.github.xxfast.t3code.protocol.generated.McpAppToolInfo
import io.github.xxfast.t3code.protocol.generated.TurnItem
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.Link
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.component.Tooltip

// Rich agent output rows (#83): upstream's HtmlRenderFrame.tsx, McpAppFrame.tsx,
// MarkdownMermaidCodeBlock.tsx and MarkdownMath.tsx. Each is a browser on the plugin's host
// page (RichFrame.kt); without JCEF each degrades to a card, the code block or the source.

/** An attachment's signed URL request, upstream's `assets.createUrl` attachment resource. */
data class AttachmentUrlRequest(
  val attachmentId: String,
  val fileName: String? = null,
  val mimeType: String? = null,
  val disposition: String? = null,
  val renderIntent: String? = null,
)

/** What an MCP app may ask of the IDE. The IDE side confirms where upstream's `ask` does. */
interface McpAppActions {
  suspend fun toolInfo(threadId: String, itemId: String, name: String): McpAppToolInfo

  suspend fun callTool(
    threadId: String,
    itemId: String,
    name: String,
    arguments: JsonObject,
  ): McpAppCallToolResult

  suspend fun readResource(threadId: String, itemId: String, uri: String): McpAppReadResourceResult

  suspend fun updateModelContext(
    threadId: String,
    itemId: String,
    content: JsonArray?,
    structuredContent: JsonObject?,
  )

  /** A yes or no from the user, on the EDT. */
  suspend fun confirm(title: String, message: String): Boolean

  /** The text as a user message on the thread, the composer's own send path. */
  suspend fun sendMessage(text: String)

  /** A save dialog for [name], then the bytes written; false when the user cancelled. */
  suspend fun saveFile(name: String, bytes: ByteArray): Boolean
}

/**
 * The IDE side of the rows: whether JCEF is there, how a frame opens, where URLs and RPCs come
 * from. The defaults render without a server and without JCEF, for previews and tests.
 */
class RichOutputHost(
  val jcef: Boolean = false,
  val mathEnabled: Boolean = true,
  val hostVersion: String = "dev",
  val openFrame: ((onMessage: (JsonObject) -> Unit) -> RichFrameSession?)? = null,
  val attachmentUrl: (suspend (request: AttachmentUrlRequest) -> String)? = null,
  val openFullScreen: (url: String, title: String) -> Unit = { _, _ -> },
  val openInBrowser: (url: String) -> Unit = {},
  val mcp: McpAppActions? = null,
)

/** Provided around the ChatView; the rows and the assistant message's split read it. */
val LocalRichOutput: ProvidableCompositionLocal<RichOutputHost> =
  compositionLocalOf { RichOutputHost() }

/** The page's theme: the IDE's, as `ui/notifications/host-context-changed` carries it. */
private class FrameTheme(
  val dark: Boolean,
  val background: String,
  val foreground: String,
  val variables: Map<String, String>,
) {
  val name: String get() = if (dark) "dark" else "light"

  fun put(builder: kotlinx.serialization.json.JsonObjectBuilder) {
    builder.put("theme", name)
    builder.put("background", background)
    builder.put("foreground", foreground)
    builder.put("variables", JsonObject(variables.mapValues { JsonPrimitive(it.value) }))
  }

  /** `styles.variables` of the MCP host context, `mcpAppStyleVariables` in host.ts. */
  fun mcpStyles(): JsonObject = buildJsonObject {
    putJsonObject("variables") {
      put("--color-background-primary", background)
      put("--color-text-primary", foreground)
      variables["--muted-foreground"]?.let { put("--color-text-secondary", it) }
      variables["--border"]?.let { put("--color-border-primary", it) }
      variables["--ring"]?.let { put("--color-ring-primary", it) }
      variables["--font-sans"]?.let { put("--font-sans", it) }
      variables["--font-mono"]?.let { put("--font-mono", it) }
    }
  }
}

private fun Color.cssHex(): String = "#%06x".format(toArgb() and 0xFFFFFF)

/** The handful of upstream's `htmlRenderTheme` variables the IDE's palette answers. */
@Composable
private fun frameTheme(): FrameTheme {
  val dark: Boolean = JewelTheme.isDark
  val colors = JewelTheme.globalColors
  return remember(dark, colors) {
    val background: String = colors.panelBackground.cssHex()
    val foreground: String = colors.text.normal.cssHex()
    FrameTheme(
      dark = dark,
      background = background,
      foreground = foreground,
      variables = mapOf(
        "--background" to background,
        "--foreground" to foreground,
        "--card" to background,
        "--card-foreground" to foreground,
        "--muted-foreground" to colors.text.info.cssHex(),
        "--border" to colors.borders.normal.cssHex(),
        "--input" to colors.borders.normal.cssHex(),
        "--ring" to colors.outlines.focused.cssHex(),
        "--destructive" to colors.text.error.cssHex(),
        "--warning" to colors.text.warning.cssHex(),
        "--font-sans" to "-apple-system, BlinkMacSystemFont, \"Segoe UI\", system-ui, sans-serif",
        "--font-mono" to "\"JetBrains Mono\", \"SF Mono\", Menlo, Consolas, monospace",
      ),
    )
  }
}

private fun JsonObject.type(): String? = (this["type"] as? JsonPrimitive)?.content

private fun JsonObject.text(key: String): String? =
  (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonObject.number(key: String): Double? =
  (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull

/** The frame's width in CSS pixels, what the page lays out in: Compose dp are CSS px here. */
@Composable
private fun rememberFrameWidth(): Pair<Int, Modifier> {
  var widthPx: Int by remember { mutableIntStateOf(0) }
  val density = LocalDensity.current
  val width: Int = with(density) { widthPx.toDp() }.value.toInt()
  return width to Modifier.onSizeChanged { widthPx = it.width }
}

/** "Needs JCEF to ..." with an optional action, where a frame would be. */
@Composable
private fun NeedsJcefCard(message: String, action: String? = null, onAction: () -> Unit = {}) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, JewelTheme.globalColors.borders.normal, RoundedCornerShape(8.dp))
      .padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(message, style = small(), color = muted(), modifier = Modifier.weight(1f))
    if (action != null) Link(action, onClick = onAction)
  }
}

// HtmlRenderFrame.tsx

/**
 * The page a finished `html_render` produced, in a frame fit to it. The frame keeps the first
 * URL it loads, as upstream's does; "Open full screen" mints a fresh one, the signed URL's
 * expiry isn't readable here. The button sits in the title row rather than on hover: the
 * browser's own component takes the pointer, so Compose never sees a hover over it.
 */
@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip
@Composable
fun HtmlRenderRow(entry: TimelineEntry.HtmlRender) {
  val host: RichOutputHost = LocalRichOutput.current
  val reference: HtmlRenderReference = entry.htmlRender
  val theme: FrameTheme = frameTheme()
  val scope: CoroutineScope = rememberCoroutineScope()
  val (width: Int, widthModifier: Modifier) = rememberFrameWidth()
  var url: String? by remember(reference.attachmentId) { mutableStateOf(null) }
  var failed: Boolean by remember(reference.attachmentId) { mutableStateOf(false) }
  var ready: Boolean by remember(reference.attachmentId) { mutableStateOf(false) }
  var contentHeight: Int? by remember(reference.attachmentId) { mutableStateOf(null) }
  val request = AttachmentUrlRequest(
    attachmentId = reference.attachmentId,
    fileName = htmlRenderFileName(reference.title),
    mimeType = "text/html",
    disposition = "inline",
  )
  LaunchedEffect(reference.attachmentId, host) {
    val mint: (suspend (AttachmentUrlRequest) -> String) = host.attachmentUrl ?: run {
      failed = true
      return@LaunchedEffect
    }
    try {
      url = mint(request)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      failed = true
    }
  }
  val session: RichFrameSession? = rememberRichFrame(
    key = url?.takeIf { host.jcef },
    open = host.openFrame,
  ) { message ->
    scope.launch {
      when (message.type()) {
        "ready" -> ready = true
        "height" -> message.number("height")?.let { contentHeight = it.toInt() }
        "open-link" -> message.text("url")?.let(host.openInBrowser)
      }
    }
  }
  var initialized: Boolean by remember(session) { mutableStateOf(false) }
  LaunchedEffect(session, ready, theme) {
    val src: String = url ?: return@LaunchedEffect
    if (session == null || !ready) return@LaunchedEffect
    session.send(
      buildJsonObject {
        put("type", if (initialized) "theme" else "init")
        put("mode", "html")
        put("src", src)
        put("title", reference.title)
        theme.put(this)
      },
    )
    initialized = true
  }
  val height: Int = htmlRenderFrameHeight(
    reference,
    width.takeIf { it > 0 } ?: HTML_RENDER_COLUMN_WIDTH,
    contentHeight,
  )
  Column(modifier = Modifier.fillMaxWidth().then(widthModifier)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(reference.title, style = small(), fontWeight = FontWeight.Medium, color = muted())
      Spacer(Modifier.weight(1f))
      if (host.jcef && url != null) {
        Tooltip({ Text("Open full screen") }) {
          Link(
            "Open full screen",
            onClick = {
              scope.launch {
                // A fresh mint: the first URL may be near its expiry by now
                val fresh: String = host.attachmentUrl?.let { mint ->
                  runCatching { mint(request) }.getOrNull()
                } ?: url ?: return@launch
                host.openFullScreen(fresh, reference.title)
              }
            },
          )
        }
      }
    }
    when {
      failed -> Text("Unable to load ${reference.title}", style = small(), color = muted())
      !host.jcef -> NeedsJcefCard(
        message = "Needs JCEF to render ${reference.title}",
        action = url?.let { "Open in browser" },
        onAction = { url?.let(host.openInBrowser) },
      )
      session == null -> Box(Modifier.fillMaxWidth().height(height.dp))
      else -> Box(
        Modifier
          .fillMaxWidth()
          .height(height.dp)
          .clip(RoundedCornerShape(8.dp)),
      ) {
        RichFrame(session, Modifier.fillMaxSize())
      }
    }
  }
}

// McpAppFrame.tsx

/**
 * An MCP app in a frame, its bridge answered by [McpAppHost]. Teardown shows "The {server}
 * app was closed" with "Show app" to load it again, as upstream's does. Only the inline
 * display mode exists here; full screen is upstream's popover, which the timeline has no
 * place for.
 */
@Composable
fun McpAppRow(entry: TimelineEntry.McpApp, threadId: String) {
  val host: RichOutputHost = LocalRichOutput.current
  val app: McpAppReference = entry.mcpApp
  val item: TurnItem.DynamicTool = entry.item
  val theme: FrameTheme = frameTheme()
  val scope: CoroutineScope = rememberCoroutineScope()
  val (width: Int, widthModifier: Modifier) = rememberFrameWidth()
  var generation: Int by remember(app.attachmentId) { mutableIntStateOf(0) }
  var closed: Boolean by remember(app.attachmentId) { mutableStateOf(false) }
  var url: String? by remember(app.attachmentId, generation) { mutableStateOf(null) }
  var failed: Boolean by remember(app.attachmentId, generation) { mutableStateOf(false) }
  var ready: Boolean by remember(app.attachmentId, generation) { mutableStateOf(false) }
  var reportedHeight: Int? by remember(app.attachmentId, generation) { mutableStateOf(null) }
  LaunchedEffect(app.attachmentId, generation, host) {
    val mint: (suspend (AttachmentUrlRequest) -> String) = host.attachmentUrl ?: run {
      failed = true
      return@LaunchedEffect
    }
    try {
      url = mint(
        AttachmentUrlRequest(
          attachmentId = app.attachmentId,
          fileName = mcpAppFileName(app),
          mimeType = "text/html",
          disposition = "inline",
          renderIntent = "mcp-app",
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      failed = true
    }
  }
  val actions: McpAppActions? = host.mcp
  val frameWidth: Int = width.takeIf { it > 0 } ?: HTML_RENDER_COLUMN_WIDTH
  // Read when the bridge asks, not when it was made: the theme and width move under it
  val currentTheme: FrameTheme by rememberUpdatedState(theme)
  val currentWidth: Int by rememberUpdatedState(frameWidth)
  val hostContext: () -> JsonObject = {
    buildJsonObject {
      put("theme", currentTheme.name)
      put("styles", currentTheme.mcpStyles())
      put("displayMode", "inline")
      put("availableDisplayModes", JsonArray(listOf(JsonPrimitive("inline"))))
      putJsonObject("containerDimensions") {
        put("width", currentWidth)
        put("maxHeight", MCP_APP_MAX_HEIGHT)
      }
      put("platform", "desktop")
      put("locale", Locale.getDefault().toLanguageTag())
    }
  }
  val session: MutableState<RichFrameSession?> = remember { mutableStateOf(null) }
  val bridgeRef: MutableState<McpAppHost?> = remember { mutableStateOf(null) }
  val bridge: McpAppHost? = remember(app, generation, actions, threadId) {
    val mcp: McpAppActions = actions ?: return@remember null
    McpAppHost(
      options = McpAppHostOptions(
        app = app,
        hostVersion = host.hostVersion,
        post = { message ->
          session.value?.send(
            buildJsonObject {
              put("type", "post")
              put("message", message)
            },
          )
        },
        hostContext = hostContext,
        callTool = { name, arguments ->
          val info: McpAppToolInfo = mcp.toolInfo(threadId, item.id, name)
          if (!info.callable) throw McpAppHostRefusal("This app cannot call that tool.")
          if (!info.readOnly) {
            val approved: Boolean = mcp.confirm(
              "Allow ${app.server} to run ${info.title ?: name}?",
              T3Json.encodeToString(JsonObject.serializer(), arguments),
            )
            if (!approved) throw McpAppHostRefusal("Declined by the user.")
          }
          mcp.callTool(threadId, item.id, name, arguments)
        },
        readResource = { uri ->
          T3Json.encodeToJsonElement(
            McpAppReadResourceResult.serializer(),
            mcp.readResource(threadId, item.id, uri),
          )
        },
        openLink = { link -> host.openInBrowser(link) },
        sendMessage = { text ->
          val approved: Boolean = mcp.confirm("Send this message from ${app.server}?", text)
          if (!approved) throw McpAppHostRefusal("Declined by the user.")
          mcp.sendMessage(text)
        },
        updateModelContext = { content, structured ->
          mcp.updateModelContext(threadId, item.id, content, structured)
        },
        requestDisplayMode = { "inline" },
        downloadFile = { files ->
          val names: String = files.joinToString(", ") { it.name }
          val approved: Boolean = mcp.confirm("Save $names from ${app.server}?", "")
          if (!approved) throw McpAppHostRefusal("Declined by the user.")
          for (file in files) {
            val bytes: ByteArray = when (file) {
              is McpAppDownload.Embedded -> file.bytes
              is McpAppDownload.Link -> mcpResourceBytes(
                mcp.readResource(threadId, item.id, file.uri).contents.firstOrNull(),
              ) ?: throw McpAppHostRefusal("${file.name} has no contents.")
            }
            mcp.saveFile(file.name, bytes)
          }
        },
        onRequestTeardown = {
          // Upstream's: the app may save first, then its document goes
          scope.launch {
            bridgeRef.value?.teardown()
            closed = true
          }
        },
        onSizeChanged = { _, height ->
          if (height != null) scope.launch { reportedHeight = clampMcpAppHeight(height) }
        },
      ),
      scope = scope,
    )
  }
  val frame: RichFrameSession? = rememberRichFrame(
    key = url?.takeIf { host.jcef && !closed }?.let { it to generation },
    open = host.openFrame,
  ) { message ->
    scope.launch {
      when (message.type()) {
        "ready" -> ready = true
        "message" -> (message["message"] as? JsonElement)?.let { bridge?.receive(it) }
      }
    }
  }
  SideEffect {
    session.value = frame
    bridgeRef.value = bridge
  }
  DisposableEffect(bridge) {
    onDispose { bridge?.dispose() }
  }
  LaunchedEffect(frame, ready) {
    val src: String = url ?: return@LaunchedEffect
    if (frame == null || !ready) return@LaunchedEffect
    val separator: String = if ('?' in src) "&" else "?"
    frame.send(
      buildJsonObject {
        put("type", "init")
        put("mode", "mcp-app")
        put("src", "$src$separator$MCP_APP_COLOR_SCHEME_PARAM=${theme.name}")
        put("title", "${app.server} app")
        put("allow", mcpAppAllowAttribute(app.permissions))
        theme.put(this)
      },
    )
  }
  LaunchedEffect(bridge, theme, frameWidth) { bridge?.updateHostContext() }
  LaunchedEffect(bridge, item.input, item.output, item.status) {
    val result: McpAppCallToolResult? = item.output
      ?.takeIf { item.status == "completed" && it is JsonObject }
      ?.let { output ->
        runCatching { T3Json.decodeFromJsonElement(McpAppCallToolResult.serializer(), output) }
          .getOrNull()
      }
    bridge?.setToolCall(item.input, result)
  }
  val height: Int = reportedHeight ?: MCP_APP_DEFAULT_HEIGHT
  Column(modifier = Modifier.fillMaxWidth().then(widthModifier)) {
    when {
      closed -> Row(
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, JewelTheme.globalColors.borders.normal, RoundedCornerShape(8.dp))
          .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "The ${app.server} app was closed",
          style = small(),
          color = muted(),
          modifier = Modifier.weight(1f),
        )
        Link(
          "Show app",
          onClick = {
            closed = false
            generation += 1
          },
        )
      }
      failed -> Text("Unable to load the ${app.server} app", style = small(), color = muted())
      !host.jcef -> NeedsJcefCard("Needs JCEF to run the ${app.server} app")
      actions == null -> NeedsJcefCard("The ${app.server} app needs a server connection")
      frame == null -> Box(Modifier.fillMaxWidth().height(height.dp))
      else -> {
        val bordered: Modifier = if (app.prefersBorder == true) {
          Modifier.border(1.dp, JewelTheme.globalColors.borders.normal, RoundedCornerShape(8.dp))
        } else Modifier
        Box(
          Modifier
            .fillMaxWidth()
            .height(height.dp)
            .then(bordered)
            .clip(RoundedCornerShape(8.dp)),
        ) {
          RichFrame(frame, Modifier.fillMaxSize())
        }
      }
    }
  }
}

// ChatMarkdown.tsx's code renderer: the mermaid and math fences of an assistant message

/**
 * An assistant message's markdown, cut at its mermaid and math fences (`splitRichFences`).
 * Plain text takes the one path it always took, through [renderMarkdown], so a message with
 * no fence is rendered, searched and selected as before.
 */
@Composable
fun AssistantMarkdown(
  text: String,
  streaming: Boolean,
  renderMarkdown: @Composable (markdown: String) -> Unit,
) {
  val host: RichOutputHost = LocalRichOutput.current
  val segments: List<RichSegment> = remember(text, streaming, host.mathEnabled) {
    splitRichFences(text, streaming, host.mathEnabled)
  }
  val only: RichSegment? = segments.singleOrNull()
  if (only is RichSegment.Markdown || segments.isEmpty()) {
    renderMarkdown(text)
    return
  }
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    for (segment in segments) {
      when (segment) {
        is RichSegment.Markdown -> renderMarkdown(segment.text)
        is RichSegment.Mermaid -> MermaidBlock(segment, renderMarkdown)
        is RichSegment.Math -> MathBlock(segment, renderMarkdown)
      }
    }
  }
}

private const val FRAME_MIN_HEIGHT: Int = 40

@Composable
private fun errorColor(): Color = JewelTheme.globalColors.text.error

/**
 * `MarkdownMermaidCodeBlock.tsx` and `MermaidDiagram.tsx`: the diagram, a toggle between it
 * and the code, a click on the diagram to see it whole in a tab. Errors show "Unable to render
 * diagram" over the source; a renderer that failed to load gets Retry.
 */
@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip
@Composable
private fun MermaidBlock(
  segment: RichSegment.Mermaid,
  renderMarkdown: @Composable (markdown: String) -> Unit,
) {
  val host: RichOutputHost = LocalRichOutput.current
  val theme: FrameTheme = frameTheme()
  val scope: CoroutineScope = rememberCoroutineScope()
  var showCode: Boolean by remember { mutableStateOf(false) }
  var attempt: Int by remember(segment.source) { mutableIntStateOf(0) }
  var ready: Boolean by remember(segment.source, attempt) { mutableStateOf(false) }
  var height: Int by remember(segment.source) { mutableIntStateOf(FRAME_MIN_HEIGHT) }
  var error: String? by remember(segment.source, attempt) { mutableStateOf(null) }
  var loadFailed: Boolean by remember(segment.source, attempt) { mutableStateOf(false) }
  val showDiagram: Boolean = host.jcef && !showCode
  val session: RichFrameSession? = rememberRichFrame(
    key = if (showDiagram) Triple(segment.source, attempt, "mermaid") else null,
    open = host.openFrame,
  ) { message ->
    scope.launch {
      when (message.type()) {
        "ready" -> ready = true
        "height" -> message.number("height")?.let { height = max(FRAME_MIN_HEIGHT, it.toInt()) }
        "error" -> {
          error = message.text("message") ?: "unknown"
          loadFailed = message["load"] == JsonPrimitive(true)
        }
        "expand" -> message.text("url")?.let { host.openFullScreen(it, "Mermaid diagram") }
      }
    }
  }
  var initialized: Boolean by remember(session) { mutableStateOf(false) }
  LaunchedEffect(session, ready, theme) {
    if (session == null || !ready) return@LaunchedEffect
    session.send(
      buildJsonObject {
        put("type", if (initialized) "theme" else "init")
        put("mode", "mermaid")
        put("source", segment.source)
        theme.put(this)
      },
    )
    initialized = true
  }
  Column(Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("mermaid", style = small(), color = muted())
      Spacer(Modifier.weight(1f))
      if (host.jcef) {
        val label: String = if (showCode) "Show diagram" else "Show code"
        Tooltip({ Text(label) }) {
          Link(label, onClick = { showCode = !showCode })
        }
      }
    }
    when {
      !host.jcef -> {
        renderMarkdown(segment.markdown)
        Hint("Needs JCEF to draw the diagram")
      }
      showCode -> renderMarkdown(segment.markdown)
      loadFailed -> {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("The diagram renderer failed to load.", style = small(), color = errorColor())
          Link("Retry", onClick = { attempt += 1 })
        }
        renderMarkdown(segment.markdown)
      }
      error != null -> {
        Text("Unable to render diagram: $error", style = small(), color = errorColor())
        renderMarkdown(segment.markdown)
      }
      session == null -> Box(Modifier.fillMaxWidth().height(height.dp))
      else -> Box(Modifier.fillMaxWidth().height(height.dp)) {
        RichFrame(session, Modifier.fillMaxSize())
      }
    }
  }
}

/**
 * `MarkdownMath.tsx` and `MathTypeset.tsx`: a math fence or `$$` block typeset by KaTeX in
 * a frame, with upstream's retry on escaped percents. Unfinished or unsupported TeX stays
 * readable as its source, `\[tex\]`.
 */
@Composable
private fun MathBlock(
  segment: RichSegment.Math,
  renderMarkdown: @Composable (markdown: String) -> Unit,
) {
  val host: RichOutputHost = LocalRichOutput.current
  val theme: FrameTheme = frameTheme()
  val scope: CoroutineScope = rememberCoroutineScope()
  var ready: Boolean by remember(segment.tex) { mutableStateOf(false) }
  var height: Int by remember(segment.tex) { mutableIntStateOf(FRAME_MIN_HEIGHT) }
  var failed: Boolean by remember(segment.tex) { mutableStateOf(false) }
  val session: RichFrameSession? = rememberRichFrame(
    key = if (host.jcef && !failed) segment.tex to "math" else null,
    open = host.openFrame,
  ) { message ->
    scope.launch {
      when (message.type()) {
        "ready" -> ready = true
        "height" -> message.number("height")?.let { height = max(FRAME_MIN_HEIGHT, it.toInt()) }
        "error" -> failed = true
      }
    }
  }
  var initialized: Boolean by remember(session) { mutableStateOf(false) }
  LaunchedEffect(session, ready, theme) {
    if (session == null || !ready) return@LaunchedEffect
    val repaired: String = escapeLiteralPercents(segment.tex)
    session.send(
      buildJsonObject {
        put("type", if (initialized) "theme" else "init")
        put("mode", "math")
        put("display", true)
        put("sources", JsonArray(listOf(segment.tex, repaired).distinct().map(::JsonPrimitive)))
        theme.put(this)
      },
    )
    initialized = true
  }
  when {
    !host.jcef -> Column(Modifier.fillMaxWidth()) {
      renderMarkdown(segment.markdown)
      Hint("Needs JCEF to typeset math")
    }
    failed -> Text("\\[${segment.tex}\\]", style = JewelTheme.editorTextStyle)
    session == null -> Box(Modifier.fillMaxWidth().height(height.dp))
    else -> Box(Modifier.fillMaxWidth().height(height.dp)) {
      RichFrame(session, Modifier.fillMaxSize())
    }
  }
}
