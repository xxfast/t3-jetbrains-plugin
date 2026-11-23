package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.TurnItem
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

// Rich agent output (#83): HTML artifacts, MCP apps, mermaid diagrams and math. Ports of
// packages/shared/src/htmlRender.ts, mcpApp.ts and toolOutput.ts, of mathKind in
// markdownMath.ts, and of apps/web/src/components/chat/MathTypeset.logic.ts.

// htmlRender.ts

const val HTML_RENDER_TOOL_NAME: String = "html_render"
const val HTML_RENDER_MIN_HEIGHT: Int = 80
const val HTML_RENDER_MAX_HEIGHT: Int = 2000

/** A client fits the frame to the live page up to this; only vh pages grow with their frame. */
const val HTML_RENDER_MAX_FIT_HEIGHT: Int = 20_000
const val HTML_RENDER_MAX_TITLE_LENGTH: Int = 200
const val HTML_RENDER_COLUMN_WIDTH: Int = 728
private const val MAX_MEASURED_HEIGHTS: Int = 24

/** Upstream's `HtmlRenderReference`: [heights] are `[width, height]` pairs, sorted by width. */
data class HtmlRenderReference(
  val attachmentId: String,
  val title: String,
  val height: Int,
  val heights: List<Pair<Int, Int>>? = null,
)

/** `clampHtmlRenderHeight`. */
fun clampHtmlRenderHeight(height: Double): Int =
  min(HTML_RENDER_MAX_HEIGHT, max(HTML_RENDER_MIN_HEIGHT, height.roundToInt()))

/** `readMeasuredHeights`: every entry must be a valid pair, or the list is dropped whole. */
private fun readMeasuredHeights(value: JsonElement?): List<Pair<Int, Int>>? {
  val entries: JsonArray = value as? JsonArray ?: return null
  if (entries.isEmpty() || entries.size > MAX_MEASURED_HEIGHTS) return null
  val heights: List<Pair<Int, Int>> = entries.mapNotNull { entry ->
    val pair: JsonArray = entry as? JsonArray ?: return@mapNotNull null
    if (pair.size != 2) return@mapNotNull null
    val width: Double = (pair[0] as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
    val height: Double = (pair[1] as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
    if (width != Math.floor(width) || width < 1 || width > 10_000 || !height.isFinite()) {
      return@mapNotNull null
    }
    width.toInt() to clampHtmlRenderHeight(height)
  }
  return heights.takeIf { it.size == entries.size }?.sortedBy { it.first }
}

/** `readHtmlRenderReference`: the `htmlRender` object of an `html_render` result. */
fun readHtmlRenderReference(value: JsonElement?): HtmlRenderReference? {
  val record: JsonObject = value as? JsonObject ?: return null
  val attachmentId: String = (record["attachmentId"] as? JsonPrimitive)
    ?.takeIf { it.isString }?.content ?: return null
  if (attachmentId.isEmpty() || attachmentId.length > 256) return null
  val title: String = (record["title"] as? JsonPrimitive)
    ?.takeIf { it.isString }?.content ?: return null
  val height: Double = (record["height"] as? JsonPrimitive)
    ?.takeUnless { it.isString }?.doubleOrNull?.takeIf { it.isFinite() } ?: return null
  return HtmlRenderReference(
    attachmentId = attachmentId,
    title = title.trim().take(HTML_RENDER_MAX_TITLE_LENGTH).ifEmpty { "HTML" },
    height = clampHtmlRenderHeight(height),
    heights = readMeasuredHeights(record["heights"]),
  )
}

/** `measuredHeight`: the taller of the neighbouring measurements, either may apply. */
private fun measuredHeight(heights: List<Pair<Int, Int>>, width: Int): Int {
  val above: Int = heights.indexOfFirst { it.first >= width }
  val high: Int = if (above == -1) heights.lastIndex else above
  val low: Int = if (heights[high].first == width) high else max(0, high - 1)
  return max(heights[low].second, heights[high].second)
}

/**
 * `htmlRenderFrameHeight`: the frame fits the page so it never scrolls inside the timeline. A
 * [contentHeight] the live page reported wins over what the agent measured.
 */
fun htmlRenderFrameHeight(
  reference: HtmlRenderReference,
  width: Int,
  contentHeight: Int? = null,
): Int {
  if (contentHeight != null) {
    return min(HTML_RENDER_MAX_FIT_HEIGHT, max(HTML_RENDER_MIN_HEIGHT, contentHeight))
  }
  val heights: List<Pair<Int, Int>> = reference.heights ?: emptyList()
  if (heights.isEmpty()) return clampHtmlRenderHeight(reference.height.toDouble())
  val cap: Int = if (measuredHeight(heights, HTML_RENDER_COLUMN_WIDTH) > reference.height) {
    reference.height
  } else {
    HTML_RENDER_MAX_HEIGHT
  }
  return clampHtmlRenderHeight(min(cap, measuredHeight(heights, width)).toDouble())
}

private val FILE_NAME_UNSAFE: Regex = Regex("[\\\\/:*?\"<>|\\p{Cc}]+")

/** `htmlRenderFileName`: the title as a file name, `Page.html` when nothing survives. */
fun htmlRenderFileName(title: String): String {
  val name: String = title
    .replace(FILE_NAME_UNSAFE, " ")
    .replace(Regex("\\s+"), " ")
    .trim()
    .take(120)
    .trim()
  return "${name.ifEmpty { "Page" }}.html"
}

// mcpApp.ts

const val MCP_APP_PROTOCOL_VERSION: String = "2026-01-26"
const val MCP_APP_OUTPUT_KEY: String = "t3McpApp"
const val MCP_APP_RESOURCE_SCHEME: String = "ui://"

/** Frame URL query parameter carrying the host's color scheme before `ui/initialize`. */
const val MCP_APP_COLOR_SCHEME_PARAM: String = "t3-color-scheme"
private const val MCP_APP_MIN_HEIGHT: Int = 80
const val MCP_APP_DEFAULT_HEIGHT: Int = 320
const val MCP_APP_MAX_HEIGHT: Int = 2000
private const val MAX_DOMAINS: Int = 32
private const val MAX_DOMAIN_LENGTH: Int = 256
private const val MAX_NAME_LENGTH: Int = 256
private const val MAX_RESOURCE_URI_LENGTH: Int = 4096

data class McpAppCsp(
  val connectDomains: List<String>? = null,
  val resourceDomains: List<String>? = null,
  val frameDomains: List<String>? = null,
  val baseUriDomains: List<String>? = null,
)

data class McpAppPermissions(
  val camera: Boolean = false,
  val microphone: Boolean = false,
  val geolocation: Boolean = false,
  val clipboardWrite: Boolean = false,
)

/** Upstream's `McpAppReference`: the `t3McpApp` object of a tool result. */
data class McpAppReference(
  val attachmentId: String,
  val server: String,
  val tool: String,
  val resourceUri: String,
  val csp: McpAppCsp? = null,
  val permissions: McpAppPermissions? = null,
  val prefersBorder: Boolean? = null,
)

// Accept only scheme-qualified origins with optional subdomain wildcards, never a bare host
private val DOMAIN_PATTERN: Regex = Regex(
  "^(?:https?|wss?)://(?:\\*\\.)?[a-z0-9-]+(?:\\.[a-z0-9-]+)*(?::\\d{1,5})?$",
  RegexOption.IGNORE_CASE,
)

private fun readDomains(value: JsonElement?): List<String>? {
  val entries: JsonArray = value as? JsonArray ?: return null
  val domains: List<String> = entries
    .mapNotNull { (it as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content }
    .filter { it.length <= MAX_DOMAIN_LENGTH && DOMAIN_PATTERN.matches(it) }
    .take(MAX_DOMAINS)
  return domains.ifEmpty { null }
}

/** `readMcpAppCsp`. */
fun readMcpAppCsp(value: JsonElement?): McpAppCsp? {
  val record: JsonObject = value as? JsonObject ?: return null
  val csp = McpAppCsp(
    connectDomains = readDomains(record["connectDomains"]),
    resourceDomains = readDomains(record["resourceDomains"]),
    frameDomains = readDomains(record["frameDomains"]),
    baseUriDomains = readDomains(record["baseUriDomains"]),
  )
  return csp.takeIf {
    it.connectDomains != null || it.resourceDomains != null || it.frameDomains != null ||
      it.baseUriDomains != null
  }
}

/** `readMcpAppPermissions`: a permission is granted by an object under its key. */
fun readMcpAppPermissions(value: JsonElement?): McpAppPermissions? {
  val record: JsonObject = value as? JsonObject ?: return null
  val permissions = McpAppPermissions(
    camera = record["camera"] is JsonObject,
    microphone = record["microphone"] is JsonObject,
    geolocation = record["geolocation"] is JsonObject,
    clipboardWrite = record["clipboardWrite"] is JsonObject,
  )
  return permissions.takeIf {
    it.camera || it.microphone || it.geolocation || it.clipboardWrite
  }
}

private fun boundedName(value: JsonElement?): String? = (value as? JsonPrimitive)
  ?.takeIf { it.isString }
  ?.content
  ?.takeIf { it.isNotBlank() && it.length <= MAX_NAME_LENGTH }

/** `readMcpAppReference`. */
fun readMcpAppReference(value: JsonElement?): McpAppReference? {
  val record: JsonObject = value as? JsonObject ?: return null
  val attachmentId: String = boundedName(record["attachmentId"]) ?: return null
  val server: String = boundedName(record["server"]) ?: return null
  val tool: String = boundedName(record["tool"]) ?: return null
  val resourceUri: String = (record["resourceUri"] as? JsonPrimitive)
    ?.takeIf { it.isString }?.content
    ?.takeIf { it.length <= MAX_RESOURCE_URI_LENGTH && it.startsWith(MCP_APP_RESOURCE_SCHEME) }
    ?: return null
  return McpAppReference(
    attachmentId = attachmentId,
    server = server,
    tool = tool,
    resourceUri = resourceUri,
    csp = readMcpAppCsp(record["csp"]),
    permissions = readMcpAppPermissions(record["permissions"]),
    prefersBorder = (record["prefersBorder"] as? JsonPrimitive)?.booleanOrNull,
  )
}

private val CLAUDE_TOOL_NAME_OTHER: Regex = Regex("[^a-zA-Z0-9_-]")

/** `claudeMcpToolNamePart`. */
fun claudeMcpToolNamePart(name: String): String = name.replace(CLAUDE_TOOL_NAME_OTHER, "_")

/**
 * `claudeMcpToolPrefix`: Claude Code's `mcp__<server>__`; it also collapses and trims `_` in
 * `claude.ai ` connector names.
 */
fun claudeMcpToolPrefix(server: String): String {
  val part: String = claudeMcpToolNamePart(server)
  val folded: String = if (server.startsWith("claude.ai ")) {
    part.replace(Regex("_+"), "_").replace(Regex("^_|_$"), "")
  } else {
    part
  }
  return "mcp__${folded}__"
}

/** `claudeMcpToolName`: how Claude Code names an MCP server's tool. */
fun claudeMcpToolName(server: String, tool: String): String =
  "${claudeMcpToolPrefix(server)}${claudeMcpToolNamePart(tool)}"

/** `mcpAppAllowAttribute`: the frame's `allow`, from the app's permissions. */
fun mcpAppAllowAttribute(permissions: McpAppPermissions?): String {
  val features: MutableList<String> = mutableListOf()
  if (permissions?.camera == true) features += "camera"
  if (permissions?.microphone == true) features += "microphone"
  if (permissions?.geolocation == true) features += "geolocation"
  if (permissions?.clipboardWrite == true) features += "clipboard-write"
  return features.joinToString("; ")
}

/** `clampMcpAppHeight`. */
fun clampMcpAppHeight(height: Double): Int {
  if (!height.isFinite()) return MCP_APP_DEFAULT_HEIGHT
  return min(MCP_APP_MAX_HEIGHT, max(MCP_APP_MIN_HEIGHT, height.roundToInt()))
}

/** `mcpAppFileName`. */
fun mcpAppFileName(reference: McpAppReference): String {
  val name: String = reference.tool.replace(Regex("[^\\w.-]+"), "-").take(80)
  return "${name.ifEmpty { "app" }}.html"
}

// toolOutput.ts

/** OpenCode 2 Code Mode reports a script's nested T3 tool calls as one `execute` item. */
const val OPENCODE_CODE_MODE_TOOL_NAME: String = "execute"

/** `htmlRenderFromToolItem`: the artifact a completed `html_render` call produced. */
fun htmlRenderFromToolItem(item: TurnItem.DynamicTool): HtmlRenderReference? {
  if (item.toolName != OPENCODE_CODE_MODE_TOOL_NAME &&
    resolveT3McpToolId(item.toolName) != HTML_RENDER_TOOL_NAME
  ) return null
  val output: CompactToolOutput = compactDynamicToolOutput(item.output) ?: return null
  return if (output.isError) null else output.htmlRender
}

/**
 * `mcpAppFromToolItem`: an app reference only when server and tool match the item's tool name,
 * so a tool can't impersonate another app source.
 */
fun mcpAppFromToolItem(item: TurnItem.DynamicTool): McpAppReference? {
  val app: McpAppReference = compactDynamicToolOutput(item.output)?.mcpApp ?: return null
  val name: String = item.toolName ?: return null
  return app.takeIf {
    name == "${app.server}.${app.tool}" || name == claudeMcpToolName(app.server, app.tool)
  }
}

// t3McpToolPresentation.ts

/** `resolveT3McpToolId`: the T3 tool behind a prefixed name, only one of [T3_MCP_TOOL_NAMES]. */
fun resolveT3McpToolId(toolName: String?): String? =
  resolveT3McpToolName(toolName)?.takeIf { it in T3_MCP_TOOL_NAMES }

// markdownMath.ts and MathTypeset.logic.ts

/** Upstream's `mathKind` reads remark's classes; here a fence's language word is all there is. */
fun mathKind(language: String?): String? = if (language == "math") "display" else null

/**
 * `escapeLiteralPercents`: escapes each `%` written right after other text, as in
 * `\text{3.18% yield}`. A `%` at a line start or after whitespace stays a comment. Skips
 * escapes and `\verb` like KaTeX's lexer, in one linear pass.
 */
fun escapeLiteralPercents(tex: String): String {
  val repaired = StringBuilder()
  var copied = 0
  var index = 0
  while (index < tex.length) {
    val char: Char = tex[index]
    if (char == '\\') {
      if (tex.startsWith("\\verb", index)) {
        val starred: Boolean = tex.getOrNull(index + 5) == '*'
        val delimiter: Char? = tex.getOrNull(index + (if (starred) 6 else 5))
        if (delimiter != null && (starred || !(delimiter == '*' || delimiter.isLetter()))) {
          val bodyStart: Int = index + (if (starred) 7 else 6)
          var close: Int = bodyStart
          while (close < tex.length && tex[close] != delimiter && tex[close] != '\n' &&
            tex[close] != '\r'
          ) close++
          // KaTeX rejects a \verb that does not close on its own line.
          if (tex.getOrNull(close) != delimiter) return tex
          index = close + 1
          continue
        }
      }
      // A control symbol such as `\%` or `\\` is two characters.
      index += 2
    } else if (char == '%' && index > 0 && !tex[index - 1].isWhitespace()) {
      repaired.append(tex, copied, index).append("\\%")
      copied = ++index
    } else if (char == '%') {
      val newline: Int = tex.indexOf('\n', index)
      index = if (newline == -1) tex.length else newline + 1
    } else {
      index++
    }
  }
  return if (copied == 0) tex else repaired.append(tex, copied, tex.length).toString()
}

// The row-level split. Jewel's markdown routes fences to its own code block, so a message is
// cut at its top-level mermaid and math fences and `$$` blocks here, and each piece gets its own
// composable: upstream's ChatMarkdown.tsx does the same inside its `code` renderer.

/** One piece of an assistant message. [markdown] of a rich segment is its fence as written. */
sealed interface RichSegment {
  data class Markdown(val text: String) : RichSegment

  data class Mermaid(val source: String, val markdown: String) : RichSegment

  data class Math(val tex: String, val markdown: String) : RichSegment
}

private val FENCE_OPEN: Regex = Regex("^ {0,3}(`{3,}|~{3,})(.*)$")

private fun fenceClose(line: String, marker: String): Boolean {
  val trimmed: String = line.trimStart(' ').trimEnd()
  if (line.length - line.trimStart(' ').length > 3) return false
  return trimmed.length >= marker.length && trimmed.all { it == marker[0] }
}

/**
 * Cuts [text] at its top-level ```` ```mermaid ```` and ```` ```math ```` fences and `$$`
 * blocks. A fence still open while [streaming] stays markdown, as upstream's
 * `isClosedCodeFence` keeps it a code block; settled, it runs to the end as commonmark reads
 * it. An empty fence stays markdown too, upstream shows the code block then. Math needs
 * [mathEnabled], the `mathRenderingEnabled` setting; mermaid doesn't. Inline `$x$` is left
 * in the markdown as its source: upstream typesets it in the paragraph, and a browser per
 * formula inside a paragraph isn't workable in Compose.
 */
fun splitRichFences(
  text: String,
  streaming: Boolean,
  mathEnabled: Boolean = true,
): List<RichSegment> {
  val lines: List<String> = text.split("\n")
  val segments: MutableList<RichSegment> = mutableListOf()
  val markdown: MutableList<String> = mutableListOf()
  fun flush() {
    if (markdown.any { it.isNotBlank() }) {
      segments += RichSegment.Markdown(markdown.joinToString("\n"))
    }
    markdown.clear()
  }
  var index = 0
  while (index < lines.size) {
    val line: String = lines[index]
    val fence: MatchResult? = FENCE_OPEN.find(line)
    if (fence != null) {
      val marker: String = fence.groupValues[1]
      val info: String = fence.groupValues[2]
      // A backtick fence's info string can't contain a backtick, commonmark 4.5
      if (marker[0] == '`' && info.contains('`')) {
        markdown += line
        index++
        continue
      }
      var close: Int = index + 1
      while (close < lines.size && !fenceClose(lines[close], marker)) close++
      val closed: Boolean = close < lines.size
      val end: Int = if (closed) close else lines.size - 1
      val language: String = extractFenceLanguage(info)
      val rich: Boolean = language == "mermaid" || (language == "math" && mathEnabled)
      val body: String = lines.subList(index + 1, if (closed) close else lines.size)
        .joinToString("\n")
      if (!rich || (!closed && streaming) || body.isBlank()) {
        for (at in index..end) markdown += lines[at]
        index = end + 1
        continue
      }
      flush()
      val source: String = lines.subList(index, end + 1).joinToString("\n")
      segments += if (language == "mermaid") {
        RichSegment.Mermaid(body, source)
      } else {
        RichSegment.Math(body, source)
      }
      index = end + 1
      continue
    }
    val trimmed: String = line.trim()
    if (mathEnabled && trimmed.startsWith("$$") && line.length - line.trimStart().length <= 3) {
      if (trimmed.length > 4 && trimmed.endsWith("$$")) {
        val tex: String = trimmed.substring(2, trimmed.length - 2).trim()
        if (tex.isNotEmpty()) {
          flush()
          segments += RichSegment.Math(tex, line)
          index++
          continue
        }
      } else {
        var close: Int = index + 1
        while (close < lines.size && !lines[close].trim().endsWith("$$")) close++
        val closed: Boolean = close < lines.size
        if (closed || !streaming) {
          val end: Int = if (closed) close else lines.size - 1
          val body: MutableList<String> = mutableListOf()
          trimmed.removePrefix("$$").takeIf { it.isNotBlank() }?.let { body += it }
          for (at in index + 1..end) {
            val inner: String = lines[at]
            body += if (closed && at == end) inner.trim().removeSuffix("$$") else inner
          }
          val tex: String = body.joinToString("\n").trim()
          if (tex.isNotEmpty()) {
            flush()
            segments += RichSegment.Math(tex, lines.subList(index, end + 1).joinToString("\n"))
            index = end + 1
            continue
          }
        }
      }
    }
    markdown += line
    index++
  }
  flush()
  return segments
}
