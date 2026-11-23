package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.McpAppCallToolResult
import java.util.Base64
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

// The host side of an MCP app's bridge, a port of packages/client-runtime/src/mcpApps/host.ts:
// JSON-RPC 2.0 over postMessage, relayed through the rich output host page. The app's requests
// are answered here; what they do (the server's RPCs, the confirm dialogs, the composer's send)
// is the caller's, through [McpAppHostOptions].

private const val MAX_MESSAGE_BYTES: Int = 256 * 1024
private const val MAX_PENDING_REQUESTS: Int = 16
private const val TEARDOWN_TIMEOUT_MS: Long = 2000

/** What the host asks the caller to refuse an app with; its message goes back as the error. */
class McpAppHostRefusal(message: String) : Exception(message)

/** A file an app asks to save: its bytes, or a resource link the host reads first. */
sealed interface McpAppDownload {
  val name: String

  data class Embedded(override val name: String, val mimeType: String, val bytes: ByteArray) :
    McpAppDownload

  data class Link(override val name: String, val uri: String, val mimeType: String?) :
    McpAppDownload
}

/** Upstream's `McpAppHostOptions`. The suspend callbacks throw [McpAppHostRefusal] to refuse. */
class McpAppHostOptions(
  val app: McpAppReference,
  val hostVersion: String,
  val post: (JsonObject) -> Unit,
  /** Upstream's `McpAppHostContext` as JSON: theme, styles, display modes, dimensions, platform. */
  val hostContext: () -> JsonObject,
  val callTool: suspend (name: String, arguments: JsonObject) -> McpAppCallToolResult,
  val readResource: suspend (uri: String) -> JsonElement,
  val openLink: suspend (url: String) -> Unit,
  val sendMessage: suspend (text: String) -> Unit,
  /** Replaces what this app tells the agent on its next turn; null content clears it. */
  val updateModelContext: suspend (content: JsonArray?, structuredContent: JsonObject?) -> Unit,
  val requestDisplayMode: suspend (mode: String) -> String,
  val downloadFile: suspend (files: List<McpAppDownload>) -> Unit,
  val onRequestTeardown: () -> Unit,
  val onSizeChanged: (width: Double?, height: Double?) -> Unit,
)

private val MCP_CONTENT_BLOCK_STRING_FIELDS: Map<String, List<String>> = mapOf(
  "text" to listOf("text"),
  "image" to listOf("data", "mimeType"),
  "audio" to listOf("data", "mimeType"),
  "resource_link" to listOf("uri", "name"),
)

private fun JsonElement?.string(): String? =
  (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

private fun JsonElement?.number(): Double? =
  (this as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull

/** `isMcpContentBlock`: a block MCP defines, whole. */
fun isMcpContentBlock(block: JsonElement): Boolean {
  val record: JsonObject = block as? JsonObject ?: return false
  val type: String = record["type"].string() ?: return false
  if (type == "resource") {
    val resource: JsonObject = record["resource"] as? JsonObject ?: return false
    return resource["uri"].string() != null &&
      (resource["text"].string() != null || resource["blob"].string() != null)
  }
  val fields: List<String> = MCP_CONTENT_BLOCK_STRING_FIELDS[type] ?: return false
  return fields.all { record[it].string() != null }
}

/**
 * `normalizeMcpAppToolResult`: the MCP Apps SDK rejects the whole notification or response
 * over one field it does not accept, a null for an absent field (Codex sends `_meta: null`) or
 * a content block MCP does not define, such as an image whose bytes storage stripped.
 */
fun normalizeMcpAppToolResult(result: McpAppCallToolResult): JsonObject = buildJsonObject {
  put("content", JsonArray(result.content.filter(::isMcpContentBlock)))
  (result.structuredContent as? JsonObject)?.let { put("structuredContent", it) }
  if (result.isError == true) put("isError", true)
  (result.meta as? JsonObject)?.let { put("_meta", it) }
}

/** `mcpResourceBytes`: a resource's `text` as UTF-8, or its base64 `blob`. */
fun mcpResourceBytes(content: JsonElement?): ByteArray? {
  val record: JsonObject = content as? JsonObject ?: return null
  record["text"].string()?.let { return it.toByteArray() }
  val blob: String = record["blob"].string() ?: return null
  return runCatching { Base64.getDecoder().decode(blob) }.getOrNull()
}

private const val MAX_DOWNLOAD_NAME: Int = 200

private fun downloadName(uri: JsonElement?, name: JsonElement?): String {
  val raw: String = name.string()?.takeIf { it.isNotBlank() }
    ?: uri.string()?.split('?', '#', limit = 2)?.first()?.split('/')?.lastOrNull { it.isNotEmpty() }
    ?: "download"
  val safe = StringBuilder()
  for (char in raw) {
    val next: Char = if (char in "\\/:*?\"<>|" || char.code < 32) '-' else char
    if (safe.length + 1 > MAX_DOWNLOAD_NAME) break
    safe.append(next)
  }
  return safe.toString().ifEmpty { "download" }
}

/** `readDownloads`: every entry an embedded resource or a resource link, or nothing. */
fun readDownloads(contents: JsonElement?): List<McpAppDownload>? {
  val entries: JsonArray = contents as? JsonArray ?: return null
  if (entries.isEmpty()) return null
  val files: MutableList<McpAppDownload> = mutableListOf()
  for (entry in entries) {
    val record: JsonObject = entry as? JsonObject ?: return null
    val resource: JsonObject? = record["resource"] as? JsonObject
    val uri: String? = record["uri"].string()
    if (record["type"].string() == "resource" && resource != null) {
      val bytes: ByteArray = mcpResourceBytes(resource) ?: return null
      files += McpAppDownload.Embedded(
        name = downloadName(resource["uri"], resource["name"]),
        mimeType = resource["mimeType"].string() ?: "application/octet-stream",
        bytes = bytes,
      )
    } else if (record["type"].string() == "resource_link" && uri != null) {
      files += McpAppDownload.Link(
        name = downloadName(record["uri"], record["name"]),
        uri = uri,
        mimeType = record["mimeType"].string(),
      )
    } else {
      return null
    }
  }
  return files
}

private fun strings(values: List<String>): JsonArray = JsonArray(values.map(::JsonPrimitive))

private fun isId(value: JsonElement?): Boolean {
  val primitive: JsonPrimitive = value as? JsonPrimitive ?: return false
  return primitive.isString || primitive.doubleOrNull?.isFinite() == true
}

/**
 * Upstream's `makeMcpAppHost`. Messages come in through [receive], already checked to be from
 * the app's frame; answers go out through the options' `post`. Requests run on [scope].
 */
class McpAppHost(private val options: McpAppHostOptions, private val scope: CoroutineScope) {
  private var initialized: Boolean = false

  @Volatile private var disposed: Boolean = false
  private var toolCall: Pair<JsonElement?, McpAppCallToolResult?>? = null
  private var toolCallSent: Boolean = false
  private var pending: Int = 0
  private var sentContext: JsonObject? = null
  private var appDisplayModes: List<String>? = null
  private var nextHostRequestId: Int = 0
  private val hostRequests: MutableMap<String, () -> Unit> = mutableMapOf()

  private fun post(message: JsonObject) {
    if (!disposed) options.post(message)
  }

  private fun notify(method: String, params: JsonElement) = post(
    buildJsonObject {
      put("jsonrpc", "2.0")
      put("method", method)
      put("params", params)
    },
  )

  private fun respond(id: JsonElement, result: JsonElement) = post(
    buildJsonObject {
      put("jsonrpc", "2.0")
      put("id", id)
      put("result", result)
    },
  )

  private fun fail(id: JsonElement, code: Int, message: String) = post(
    buildJsonObject {
      put("jsonrpc", "2.0")
      put("id", id)
      putJsonObject("error") {
        put("code", code)
        put("message", message)
      }
    },
  )

  private fun sendToolCall() {
    val call: Pair<JsonElement?, McpAppCallToolResult?> = toolCall ?: return
    if (!initialized || toolCallSent) return
    toolCallSent = true
    notify(
      "ui/notifications/tool-input",
      buildJsonObject { put("arguments", call.first as? JsonObject ?: JsonObject(emptyMap())) },
    )
    call.second?.let { notify("ui/notifications/tool-result", normalizeMcpAppToolResult(it)) }
  }

  private fun answer(id: JsonElement, run: suspend () -> JsonElement) {
    if (pending >= MAX_PENDING_REQUESTS) {
      fail(id, -32000, "Too many requests in flight.")
      return
    }
    pending += 1
    scope.launch {
      try {
        val result: JsonElement = run()
        pending -= 1
        respond(id, result)
      } catch (e: CancellationException) {
        pending -= 1
        throw e
      } catch (e: Exception) {
        pending -= 1
        fail(id, -32000, errorMessage(e))
      }
    }
  }

  private fun errorMessage(error: Exception): String = when {
    error is McpAppHostRefusal -> error.message ?: "Request failed."
    !error.message.isNullOrBlank() -> error.message!!
    else -> "Request failed."
  }

  private fun handleRequest(id: JsonElement, method: String, params: JsonObject) {
    when (method) {
      "ui/initialize" -> {
        val requested: String? = params["protocolVersion"].string()
        val declared: JsonElement? = (params["appCapabilities"] as? JsonObject)
          ?.get("availableDisplayModes")
        appDisplayModes = (declared as? JsonArray)?.mapNotNull { it.string() }
        val context: JsonObject = options.hostContext()
        sentContext = context
        respond(
          id,
          buildJsonObject {
            put("protocolVersion", requested?.takeIf { it == MCP_APP_PROTOCOL_VERSION }
              ?: MCP_APP_PROTOCOL_VERSION)
            putJsonObject("hostInfo") {
              put("name", "t3-code")
              put("version", options.hostVersion)
            }
            putJsonObject("hostCapabilities") {
              putJsonObject("openLinks") {}
              putJsonObject("serverTools") {}
              putJsonObject("serverResources") {}
              putJsonObject("logging") {}
              putJsonObject("message") { putJsonObject("text") {} }
              putJsonObject("updateModelContext") {
                putJsonObject("text") {}
                putJsonObject("structuredContent") {}
              }
              putJsonObject("downloadFile") {}
              putJsonObject("sandbox") {
                options.app.csp?.let { csp ->
                  putJsonObject("csp") {
                    csp.connectDomains?.let { put("connectDomains", strings(it)) }
                    csp.resourceDomains?.let { put("resourceDomains", strings(it)) }
                    csp.frameDomains?.let { put("frameDomains", strings(it)) }
                    csp.baseUriDomains?.let { put("baseUriDomains", strings(it)) }
                  }
                }
                options.app.permissions?.let { permissions ->
                  putJsonObject("permissions") {
                    if (permissions.camera) putJsonObject("camera") {}
                    if (permissions.microphone) putJsonObject("microphone") {}
                    if (permissions.geolocation) putJsonObject("geolocation") {}
                    if (permissions.clipboardWrite) putJsonObject("clipboardWrite") {}
                  }
                }
              }
            }
            put("hostContext", context)
          },
        )
      }
      "ping" -> respond(id, JsonObject(emptyMap()))
      "tools/call" -> {
        val name: String? = params["name"].string()?.takeIf { it.isNotBlank() }
        val arguments: JsonElement = params["arguments"] ?: JsonObject(emptyMap())
        if (name == null || arguments !is JsonObject) {
          fail(id, -32602, "tools/call needs a tool name and object arguments.")
          return
        }
        answer(id) { normalizeMcpAppToolResult(options.callTool(name, arguments)) }
      }
      "resources/read" -> {
        val uri: String? = params["uri"].string()?.takeIf { it.isNotBlank() }
        if (uri == null) {
          fail(id, -32602, "resources/read needs a uri.")
          return
        }
        answer(id) { options.readResource(uri) }
      }
      "ui/open-link" -> {
        val url: String? = params["url"].string()
        if (url == null || !Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(url)) {
          fail(id, -32602, "Only http(s) links can be opened.")
          return
        }
        answer(id) {
          options.openLink(url)
          JsonObject(emptyMap())
        }
      }
      "ui/message" -> {
        // The SDK sends an array of content blocks; the spec text shows one block.
        val blocks: List<JsonElement> = (params["content"] as? JsonArray)
          ?: listOf(params["content"] ?: JsonNull)
        val texts: List<String?> = blocks.map { block ->
          (block as? JsonObject)?.takeIf { it["type"].string() == "text" }?.get("text").string()
        }
        if (params["role"].string() != "user" || texts.isEmpty() || texts.any { it == null }) {
          fail(id, -32602, "Only text messages from the user role are supported.")
          return
        }
        val text: String = texts.joinToString("\n") { it.orEmpty() }.trim()
        if (text.isEmpty()) {
          fail(id, -32602, "ui/message needs non-empty text.")
          return
        }
        answer(id) {
          options.sendMessage(text)
          JsonObject(emptyMap())
        }
      }
      "ui/request-display-mode" -> {
        val context: JsonObject = options.hostContext()
        val current: String = context["displayMode"].string() ?: "inline"
        val mode: String? = params["mode"].string()
        val available: List<String> =
          (context["availableDisplayModes"] as? JsonArray)?.mapNotNull { it.string() }.orEmpty()
        // A mode the host lacks, or the app did not declare, leaves the current one
        val allowed: Boolean = mode != null && mode in available &&
          (appDisplayModes?.let { mode in it } ?: true)
        if (!allowed || mode == current) {
          respond(id, buildJsonObject { put("mode", current) })
          return
        }
        answer(id) { buildJsonObject { put("mode", options.requestDisplayMode(mode!!)) } }
      }
      "ui/update-model-context" -> {
        val content: JsonElement? = params["content"]
        val structured: JsonElement? = params["structuredContent"]
        if ((content != null && content !is JsonArray) ||
          (structured != null && structured !is JsonObject)
        ) {
          fail(id, -32602, "Model context needs content blocks or an object of structured content.")
          return
        }
        answer(id) {
          options.updateModelContext(content as? JsonArray, structured as? JsonObject)
          JsonObject(emptyMap())
        }
      }
      "ui/download-file" -> {
        val files: List<McpAppDownload>? = readDownloads(params["contents"])
        if (files == null) {
          fail(id, -32602, "ui/download-file needs embedded resources or resource links.")
          return
        }
        answer(id) {
          try {
            options.downloadFile(files)
            JsonObject(emptyMap())
          } catch (e: McpAppHostRefusal) {
            buildJsonObject { put("isError", true) }
          }
        }
      }
      else -> fail(id, -32601, "Method not found: $method")
    }
  }

  private fun handleNotification(method: String, params: JsonObject) {
    when (method) {
      "ui/notifications/initialized" -> {
        if (initialized) return
        initialized = true
        sendToolCall()
        updateHostContext()
      }
      "ui/notifications/size-changed" -> {
        val width: Double? = params["width"].number()
        val height: Double? = params["height"].number()
        if (width != null || height != null) options.onSizeChanged(width, height)
      }
      "ui/notifications/request-teardown" -> options.onRequestTeardown()
      else -> Unit
    }
  }

  private fun handleResponse(id: JsonElement) {
    val key: String = (id as? JsonPrimitive)?.content ?: return
    val settle: (() -> Unit) = hostRequests.remove(key) ?: return
    settle()
  }

  /** Handles one message the app posted; the caller has already checked its source. */
  fun receive(data: JsonElement) {
    if (disposed) return
    val message: JsonObject = data as? JsonObject ?: return
    if (message["jsonrpc"].string() != "2.0") return
    val id: JsonElement? = message["id"]?.takeIf(::isId)
    val method: String? = message["method"].string()
    val requestId: JsonElement? = if (method != null) id else null
    if (message.toString().toByteArray().size > MAX_MESSAGE_BYTES) {
      if (requestId != null) fail(requestId, -32600, "Message too large.")
      return
    }
    if (method == null) {
      if (id != null && ("result" in message || "error" in message)) handleResponse(id)
      return
    }
    val params: JsonObject = message["params"] as? JsonObject ?: JsonObject(emptyMap())
    if (id != null) handleRequest(id, method, params) else handleNotification(method, params)
  }

  /**
   * The call's input and result for the app. A running call has no result yet; only its
   * completion may replace it, and an app that has the input only needs the result.
   */
  fun setToolCall(arguments: JsonElement?, result: McpAppCallToolResult?) {
    val current: Pair<JsonElement?, McpAppCallToolResult?>? = toolCall
    if (current == null || !toolCallSent) {
      if (current?.second == null) toolCall = arguments to result
      sendToolCall()
      return
    }
    if (current.second != null || result == null) return
    toolCall = current.first to result
    notify("ui/notifications/tool-result", normalizeMcpAppToolResult(result))
  }

  /**
   * Sends what changed in the host context since the app last heard it. The spec forbids
   * messages before the app finishes initializing; it reads the then-current context from the
   * initialize response anyway.
   */
  fun updateHostContext() {
    val previous: JsonObject = sentContext ?: return
    if (!initialized) return
    val next: JsonObject = options.hostContext()
    val changes: Map<String, JsonElement> = next.filter { (key, value) -> previous[key] != value }
    sentContext = next
    if (changes.isNotEmpty()) notify("ui/notifications/host-context-changed", JsonObject(changes))
  }

  /**
   * Asks the app to wrap up before its document goes away (`ui/resource-teardown`), returns
   * once it answers or after a short timeout, then disposes the host. Before initialization
   * the app has nothing to save and may not be listening.
   */
  suspend fun teardown() {
    if (disposed || !initialized) {
      disposed = true
      return
    }
    val id = "t3-host-${nextHostRequestId++}"
    val done: CompletableDeferred<Unit> = CompletableDeferred()
    hostRequests[id] = { done.complete(Unit) }
    post(
      buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", id)
        put("method", "ui/resource-teardown")
        put("params", JsonObject(emptyMap()))
      },
    )
    withTimeoutOrNull(TEARDOWN_TIMEOUT_MS) { done.await() }
    hostRequests.remove(id)
    disposed = true
  }

  fun dispose() {
    disposed = true
  }
}
