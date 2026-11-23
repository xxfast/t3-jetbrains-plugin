package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.T3Json
import io.github.xxfast.t3code.protocol.generated.TurnItem
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Test

class RichOutputLogicTest {
  private fun dynamicTool(
    toolName: String?,
    output: String?,
    status: String = "completed",
  ): TurnItem.DynamicTool =
    TurnItem.DynamicTool(
      id = "item-1",
      threadId = "thr-1",
      runId = "run-1",
      nodeId = null,
      providerThreadId = null,
      providerTurnId = null,
      nativeItemRef = null,
      parentItemId = null,
      ordinal = 1,
      status = status,
      title = null,
      startedAt = null,
      completedAt = null,
      updatedAt = "2026-11-20T00:00:00.000Z",
      toolName = toolName,
      input = JsonObject(emptyMap()),
      output = output?.let { T3Json.parseToJsonElement(it) },
    )

  private val htmlOutput: String = """
    {"content":[{"type":"text","text":"Rendered"}],
     "structuredContent":{"htmlRender":{"attachmentId":"att-1","title":"  Chart ","height":260.4,
       "heights":[[728,260],[375,320]]}}}
  """.trimIndent()

  @Test
  fun `a completed html_render with an htmlRender reference is an artifact`() {
    val reference: HtmlRenderReference = assertNotNull(
      htmlRenderFromToolItem(dynamicTool("mcp__t3-code__html_render", htmlOutput)),
    )
    assertEquals("att-1", reference.attachmentId)
    assertEquals("Chart", reference.title)
    assertEquals(260, reference.height)
    assertEquals(listOf(375 to 320, 728 to 260), reference.heights)
    // OpenCode's code mode and a namespaced name resolve too
    assertNotNull(htmlRenderFromToolItem(dynamicTool("execute", htmlOutput)))
    assertNotNull(htmlRenderFromToolItem(dynamicTool("t3-code.html_render", htmlOutput)))
  }

  @Test
  fun `an errored or foreign tool result is not an artifact`() {
    val errored: String = """{"isError":true,
      "structuredContent":{"htmlRender":{"attachmentId":"a","title":"t","height":100}}}"""
    assertNull(htmlRenderFromToolItem(dynamicTool("mcp__t3-code__html_render", errored)))
    assertNull(htmlRenderFromToolItem(dynamicTool("mcp__t3-code__send_to_user", htmlOutput)))
    assertNull(htmlRenderFromToolItem(dynamicTool("mcp__other__html_render", htmlOutput)))
    assertNull(htmlRenderFromToolItem(dynamicTool("html_render", null)))
    val noTitle: String =
      """{"structuredContent":{"htmlRender":{"attachmentId":"a","height":100}}}"""
    assertNull(htmlRenderFromToolItem(dynamicTool("html_render", noTitle)))
  }

  private val appOutput: String = """
    {"content":[],"structuredContent":{"t3McpApp":{"attachmentId":"att-2","server":"demo",
      "tool":"show_table",
      "resourceUri":"ui://demo/show_table","prefersBorder":true,
      "csp":{"connectDomains":["https://api.example.com","not a domain"]},
      "permissions":{"camera":{},"geolocation":"yes"}}}}
  """.trimIndent()

  @Test
  fun `an mcp app is accepted only when the tool name is its server and tool`() {
    val app: McpAppReference =
      assertNotNull(mcpAppFromToolItem(dynamicTool("demo.show_table", appOutput)))
    assertEquals("att-2", app.attachmentId)
    assertEquals(listOf("https://api.example.com"), app.csp?.connectDomains)
    assertEquals(McpAppPermissions(camera = true), app.permissions)
    assertEquals(true, app.prefersBorder)
    assertEquals("camera", mcpAppAllowAttribute(app.permissions))
    assertNull(mcpAppFromToolItem(dynamicTool("other.show_table", appOutput)))
    assertNull(mcpAppFromToolItem(dynamicTool("demo.other", appOutput)))
    assertNull(mcpAppFromToolItem(dynamicTool(null, appOutput)))
    val wrongScheme: String = appOutput.replace("ui://demo/show_table", "https://demo/show_table")
    assertNull(mcpAppFromToolItem(dynamicTool("demo.show_table", wrongScheme)))
  }

  @Test
  fun `claude code's tool name form is accepted too`() {
    assertEquals("mcp__demo__show_table", claudeMcpToolName("demo", "show_table"))
    assertEquals("mcp__my_server__a_tool", claudeMcpToolName("my.server", "a tool"))
    assertEquals("mcp__claude_ai_Linear__list", claudeMcpToolName("claude.ai Linear", "list"))
    assertNotNull(mcpAppFromToolItem(dynamicTool("mcp__demo__show_table", appOutput)))
  }

  @Test
  fun `the frame height picks the taller neighbouring measurement and clamps`() {
    val reference = HtmlRenderReference(
      attachmentId = "a",
      title = "t",
      height = 400,
      heights = listOf(375 to 500, 728 to 300, 1000 to 200),
    )
    // The column width measures under the agent's height, so the cap is the maximum
    assertEquals(500, htmlRenderFrameHeight(reference, 375))
    assertEquals(500, htmlRenderFrameHeight(reference, 500)) // between 375 and 728: the taller
    assertEquals(300, htmlRenderFrameHeight(reference, 728))
    assertEquals(300, htmlRenderFrameHeight(reference, 900))
    assertEquals(300, htmlRenderFrameHeight(reference, 2000)) // past the last: its neighbours
    // A measured column taller than the agent's height caps at the agent's height
    val tall: HtmlRenderReference = reference.copy(height = 250, heights = listOf(728 to 900))
    assertEquals(250, htmlRenderFrameHeight(tall, 728))
    // The live page's height wins, within the fit range
    assertEquals(80, htmlRenderFrameHeight(reference, 728, contentHeight = 10))
    assertEquals(5000, htmlRenderFrameHeight(reference, 728, contentHeight = 5000))
    assertEquals(20_000, htmlRenderFrameHeight(reference, 728, contentHeight = 30_000))
    // No measurements: the agent's height, clamped
    assertEquals(400, htmlRenderFrameHeight(reference.copy(heights = null), 728))
    assertEquals(2000, clampHtmlRenderHeight(5000.0))
    assertEquals(80, clampHtmlRenderHeight(1.0))
    assertEquals(320, clampMcpAppHeight(Double.NaN))
    assertEquals(2000, clampMcpAppHeight(9999.0))
  }

  @Test
  fun `escapeLiteralPercents repairs upstream's cases`() {
    val cases: List<Pair<String, String>> = listOf(
      "\\text{3.18% yield}" to "\\text{3.18\\% yield}",
      "\\text{100%% yield}" to "\\text{100\\%\\% yield}",
      "6\\% + 2\\%" to "6\\% + 2\\%",
      "x\\\\%" to "x\\\\\\%",
      "x % note\n+ 1" to "x % note\n+ 1",
      "% note\n\\text{2%}" to "% note\n\\text{2\\%}",
      "x &= 1 % +9%\n\\text{2%}" to "x &= 1 % +9%\n\\text{2\\%}",
      "\\verb|50%|+\\text{2%}" to "\\verb|50%|+\\text{2\\%}",
      "\\verb*%a%b%+c%" to "\\verb*%a%b\\%+c\\%",
      "\\verb|50%+\\text{2%}" to "\\verb|50%+\\text{2%}",
    )
    for ((tex: String, expected: String) in cases) {
      assertEquals(expected, escapeLiteralPercents(tex), tex)
    }
  }

  @Test
  fun `closed mermaid and math fences become their own segments`() {
    val text: String =
      "Before\n\n```mermaid\nflowchart LR\n  A --> B\n```\n\nMiddle\n\n```math\nx^2\n```\n\nAfter"
    val segments: List<RichSegment> = splitRichFences(text, streaming = false)
    assertEquals(5, segments.size)
    assertEquals(RichSegment.Markdown("Before\n"), segments[0])
    val mermaid: RichSegment.Mermaid = assertIs(segments[1])
    assertEquals("flowchart LR\n  A --> B", mermaid.source)
    assertEquals("```mermaid\nflowchart LR\n  A --> B\n```", mermaid.markdown)
    assertEquals(RichSegment.Markdown("\nMiddle\n"), segments[2])
    assertEquals("x^2", assertIs<RichSegment.Math>(segments[3]).tex)
    assertEquals(RichSegment.Markdown("\nAfter"), segments[4])
  }

  @Test
  fun `an open fence stays markdown while streaming and runs to the end once settled`() {
    val text: String = "Start\n\n```mermaid\nflowchart LR\n  A --> B\n"
    assertEquals(listOf(RichSegment.Markdown(text)), splitRichFences(text, streaming = true))
    val settled: List<RichSegment> = splitRichFences(text, streaming = false)
    assertEquals(2, settled.size)
    assertEquals("flowchart LR\n  A --> B\n", assertIs<RichSegment.Mermaid>(settled[1]).source)
  }

  @Test
  fun `other fences, empty fences and plain text pass through whole`() {
    val code: String = "```kotlin\nval x = 1\n```\n\n```mermaid\n\n```\n\n$5 and $6 are prices"
    assertEquals(listOf(RichSegment.Markdown(code)), splitRichFences(code, streaming = false))
    // A mermaid fence inside another fence is that fence's text
    val nested: String = "````md\n```mermaid\nA --> B\n```\n````"
    assertEquals(listOf(RichSegment.Markdown(nested)), splitRichFences(nested, streaming = false))
  }

  @Test
  fun `dollar blocks are display math, inline dollars are not`() {
    val text: String = "Sum:\n\n$$\n\\sum_i x_i\n$$\n\nOne line \$\$y = mx + b\$\$ here\n\n" +
      "$$ a^2 $$\n\nInline \$x^2\$ stays."
    val segments: List<RichSegment> = splitRichFences(text, streaming = false)
    assertEquals("\\sum_i x_i", assertIs<RichSegment.Math>(segments[1]).tex)
    assertEquals("$$\n\\sum_i x_i\n$$", (segments[1] as RichSegment.Math).markdown)
    // A $$ inside a line is left to the paragraph
    assertEquals(RichSegment.Markdown("\nOne line \$\$y = mx + b\$\$ here\n"), segments[2])
    assertEquals("a^2", assertIs<RichSegment.Math>(segments[3]).tex)
    assertEquals(RichSegment.Markdown("\nInline \$x^2\$ stays."), segments[4])
    // Open while streaming: markdown
    val open: String = "Sum:\n\n$$\n\\sum_i x_i\n"
    assertEquals(listOf(RichSegment.Markdown(open)), splitRichFences(open, streaming = true))
  }

  @Test
  fun `math stays markdown with the setting off, mermaid does not`() {
    val text: String = "```math\nx^2\n```\n\n$$\ny\n$$\n\n```mermaid\nA --> B\n```"
    val segments: List<RichSegment> =
      splitRichFences(text, streaming = false, mathEnabled = false)
    assertEquals(2, segments.size)
    assertEquals(RichSegment.Markdown("```math\nx^2\n```\n\n$$\ny\n$$\n"), segments[0])
    assertIs<RichSegment.Mermaid>(segments[1])
    assertEquals("display", mathKind("math"))
    assertNull(mathKind("kotlin"))
  }

  @Test
  fun `the T3 tool id resolves prefixed names against upstream's table`() {
    assertEquals("html_render", resolveT3McpToolId("mcp__t3-code__html_render"))
    assertEquals("html_render", resolveT3McpToolId("t3-code-direct.html_render"))
    assertEquals("html_render", resolveT3McpToolId("mcp__t3-code-direct__html_render completed"))
    assertEquals("send_to_user", resolveT3McpToolId("t3-code-abc123_send_to_user"))
    assertNull(resolveT3McpToolId("mcp__t3-code__not_a_tool"))
    assertNull(resolveT3McpToolId("mcp__github__html_render"))
    assertNull(resolveT3McpToolId(null))
  }

  @Test
  fun `the mcp host normalizes a tool result the way the SDK accepts`() {
    val result: JsonElement = T3Json.parseToJsonElement(
      """{"content":[{"type":"text","text":"ok"},{"type":"image","data":"x"},
        {"type":"resource","resource":{"uri":"ui://a","text":"t"}}],
        "structuredContent":{"a":1},"isError":false,"_meta":null}""",
    )
    val decoded = T3Json.decodeFromJsonElement(
      io.github.xxfast.t3code.protocol.generated.McpAppCallToolResult.serializer(), result,
    )
    val normalized: JsonObject = normalizeMcpAppToolResult(decoded)
    assertEquals(2, (normalized["content"] as kotlinx.serialization.json.JsonArray).size)
    assertEquals(setOf("content", "structuredContent"), normalized.keys)
    assertEquals(
      "hello".toByteArray().toList(),
      mcpResourceBytes(T3Json.parseToJsonElement("""{"text":"hello"}"""))?.toList(),
    )
    assertEquals(
      listOf<Byte>(104, 105),
      mcpResourceBytes(T3Json.parseToJsonElement("""{"blob":"aGk="}"""))?.toList(),
    )
    val downloads: List<McpAppDownload> = assertNotNull(
      readDownloads(
        T3Json.parseToJsonElement(
          """[{"type":"resource",
              "resource":{"uri":"file:///a/b:c.txt","text":"x","mimeType":"text/plain"}},
             {"type":"resource_link","uri":"https://x.test/d.bin","name":"d.bin"}]""",
        ),
      ),
    )
    assertEquals("b-c.txt", downloads[0].name)
    assertEquals("d.bin", downloads[1].name)
    assertNull(readDownloads(T3Json.parseToJsonElement("""[{"type":"text","text":"no"}]""")))
  }
}
