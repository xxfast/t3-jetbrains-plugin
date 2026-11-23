package io.github.xxfast.t3code.plugin.ui

import androidx.compose.ui.Alignment
import kotlin.test.assertEquals
import kotlin.test.assertIs
import org.jetbrains.jewel.markdown.InlineMarkdown
import org.jetbrains.jewel.markdown.MarkdownBlock
import org.jetbrains.jewel.markdown.processing.MarkdownProcessor
import org.junit.jupiter.api.Test

class ChatMarkdownTableTest {
  @Test
  fun `columns that fit stretch in proportion to fill the lane`() {
    val widths: List<Int> = chatTableColumnWidths(
      mins = listOf(10, 20),
      maxes = listOf(100, 300),
      available = 800,
      cap = 384,
    )
    assertEquals(listOf(200, 600), widths)
  }

  @Test
  fun `columns between their floors and ideals share the space past the floors`() {
    // The issue's case: a short PR column and a long prose one in a narrow lane
    val widths: List<Int> = chatTableColumnWidths(
      mins = listOf(40, 60),
      maxes = listOf(40, 1000),
      available = 300,
      cap = 384,
    )
    assertEquals(listOf(40, 260), widths)
    assertEquals(300, widths.sum())
  }

  @Test
  fun `the leftover past the floors goes by how much each column wants`() {
    val widths: List<Int> = chatTableColumnWidths(
      mins = listOf(10, 10),
      maxes = listOf(110, 310),
      available = 120,
      cap = 384,
    )
    assertEquals(listOf(35, 85), widths)
  }

  @Test
  fun `columns sit at their floors when even those overflow`() {
    val widths: List<Int> = chatTableColumnWidths(
      mins = listOf(50, 60, 70),
      maxes = listOf(80, 90, 100),
      available = 100,
      cap = 384,
    )
    assertEquals(listOf(50, 60, 70), widths)
  }

  @Test
  fun `the cap bounds a column's ideal and its floor`() {
    val fits: List<Int> = chatTableColumnWidths(
      mins = listOf(20, 20),
      maxes = listOf(100, 2000),
      available = 600,
      cap = 384,
    )
    assertEquals(600, fits.sum())
    assertEquals(listOf(123, 477), fits)

    // A long path wraps at the cap instead of holding the table wider
    val floors: List<Int> = chatTableColumnWidths(
      mins = listOf(500),
      maxes = listOf(900),
      available = 100,
      cap = 384,
    )
    assertEquals(listOf(384), floors)
  }

  @Test
  fun `a GFM table parses into a chat table block`() {
    val processor = MarkdownProcessor(listOf(ChatTableProcessorExtension))
    val markdown = "| PR | State |\n| :--- | ---: |\n| #494 | **open** |\n| #495 | merged |"
    val table: ChatTableBlock = assertIs(processor.processMarkdownDocument(markdown).single())
    fun text(cell: ChatTableCell): String = cell.content.joinToString("") { inline ->
      when (inline) {
        is InlineMarkdown.Text -> inline.content
        is InlineMarkdown.StrongEmphasis ->
          inline.inlineContent.filterIsInstance<InlineMarkdown.Text>().joinToString("") {
            it.content
          }
        else -> ""
      }
    }
    assertEquals(listOf("PR", "State"), table.header.map(::text))
    assertEquals(listOf(Alignment.Start, Alignment.End), table.header.map { it.alignment })
    assertEquals(
      listOf(listOf("#494", "open"), listOf("#495", "merged")),
      table.rows.map { row -> row.map(::text) },
    )
    assertIs<MarkdownBlock.CustomBlock>(table)
  }
}
