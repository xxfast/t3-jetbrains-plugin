package io.github.xxfast.t3code.plugin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.commonmark.ext.gfm.tables.TableBody
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.node.CustomBlock
import org.commonmark.node.Node
import org.commonmark.parser.Parser
import org.commonmark.renderer.text.TextContentRenderer
import org.jetbrains.jewel.foundation.ExperimentalJewelApi
import org.jetbrains.jewel.markdown.InlineMarkdown
import org.jetbrains.jewel.markdown.MarkdownBlock
import org.jetbrains.jewel.markdown.extensions.MarkdownBlockProcessorExtension
import org.jetbrains.jewel.markdown.extensions.MarkdownBlockRendererExtension
import org.jetbrains.jewel.markdown.extensions.MarkdownProcessorExtension
import org.jetbrains.jewel.markdown.extensions.MarkdownRendererExtension
import org.jetbrains.jewel.markdown.extensions.github.tables.GfmTableStyling
import org.jetbrains.jewel.markdown.extensions.github.tables.GitHubTableProcessorExtension
import org.jetbrains.jewel.markdown.extensions.github.tables.RowBackgroundStyle
import org.jetbrains.jewel.markdown.processing.MarkdownProcessor
import org.jetbrains.jewel.markdown.processing.readInlineMarkdown
import org.jetbrains.jewel.markdown.rendering.InlineMarkdownRenderer
import org.jetbrains.jewel.markdown.rendering.InlinesStyling
import org.jetbrains.jewel.markdown.rendering.MarkdownBlockRenderer
import org.jetbrains.jewel.markdown.rendering.MarkdownStyling
import org.jetbrains.jewel.ui.component.HorizontallyScrollableContainer
import org.commonmark.ext.gfm.tables.TableBlock as CommonMarkTableBlock
import org.commonmark.ext.gfm.tables.TableCell as CommonMarkTableCell

/**
 * A GFM table, as Jewel's `TableBlock`, which is internal on 2025.3. Owning the model lets the
 * renderer size columns the browser's way (`ChatTableLayout`) instead of `BasicTableLayout`'s.
 */
data class ChatTableBlock(
  val header: List<ChatTableCell>,
  val rows: List<List<ChatTableCell>>,
) : MarkdownBlock.CustomBlock {
  val columnCount: Int get() = header.size
}

/** Jewel's `TableCell`, without the row and column indices the layout derives itself. */
data class ChatTableCell(
  val content: List<InlineMarkdown>,
  val alignment: Alignment.Horizontal?,
)

/**
 * `GitHubTableProcessorExtension` with our own block processor. The CommonMark parser and text
 * renderer extensions are Jewel's, public, so tables parse exactly as before.
 */
object ChatTableProcessorExtension : MarkdownProcessorExtension {
  override val parserExtension: Parser.ParserExtension? =
    GitHubTableProcessorExtension.parserExtension

  override val textRendererExtension: TextContentRenderer.TextContentRendererExtension? =
    GitHubTableProcessorExtension.textRendererExtension

  override val blockProcessorExtension: MarkdownBlockProcessorExtension? =
    ChatTableBlockProcessorExtension
}

/** Mirrors Jewel's private `GitHubTableProcessorExtension.GitHubTablesProcessorExtension`. */
private object ChatTableBlockProcessorExtension : MarkdownBlockProcessorExtension {
  override fun canProcess(block: CustomBlock): Boolean = block is CommonMarkTableBlock

  @OptIn(ExperimentalJewelApi::class)
  override fun processMarkdownBlock(
    block: CustomBlock,
    processor: MarkdownProcessor,
  ): MarkdownBlock.CustomBlock? {
    val table: CommonMarkTableBlock = block as CommonMarkTableBlock
    val head: TableHead = table.firstChild as? TableHead ?: return null
    val body: TableBody? = table.lastChild as? TableBody
    fun cells(row: Node?): List<ChatTableCell> = children(row)
      .filterIsInstance<CommonMarkTableCell>()
      .map { cell -> ChatTableCell(cell.readInlineMarkdown(processor), alignment(cell)) }
    val header: List<ChatTableCell> = cells(head.firstChild as? TableRow)
    val rows: List<List<ChatTableCell>> =
      children(body).filterIsInstance<TableRow>().map(::cells)
    return ChatTableBlock(header, rows)
  }

  private fun children(node: Node?): List<Node> = buildList {
    var child: Node? = node?.firstChild
    while (child != null) {
      add(child)
      child = child.next
    }
  }

  private fun alignment(cell: CommonMarkTableCell): Alignment.Horizontal? =
    when (cell.alignment) {
      CommonMarkTableCell.Alignment.LEFT -> Alignment.Start
      CommonMarkTableCell.Alignment.CENTER -> Alignment.CenterHorizontally
      CommonMarkTableCell.Alignment.RIGHT -> Alignment.End
      null -> null
    }
}

/** `GitHubTableRendererExtension`, drawing [ChatTableBlock] through [ChatTableBlockRenderer]. */
class ChatTableRendererExtension(
  tableStyling: GfmTableStyling,
  rootStyling: MarkdownStyling,
) : MarkdownRendererExtension {
  override val blockRenderer: MarkdownBlockRendererExtension? =
    ChatTableBlockRenderer(rootStyling, tableStyling)
}

/**
 * Mirrors Jewel's `GitHubTableBlockRenderer` (look, header weight, stripes, cell padding and
 * alignment), swapping its `BasicTableLayout` for [ChatTableLayout]. Every cell draws through
 * `RenderParagraph` on a `createCopy` of the renderer it's given, as Jewel's does, which is what
 * thread find hooks into (`ThreadFindMarkdownRenderer`).
 */
private class ChatTableBlockRenderer(
  private val rootStyling: MarkdownStyling,
  private val tableStyling: GfmTableStyling,
) : MarkdownBlockRendererExtension {
  override fun canRender(block: MarkdownBlock.CustomBlock): Boolean = block is ChatTableBlock

  @Composable
  override fun RenderCustomBlock(
    block: MarkdownBlock.CustomBlock,
    blockRenderer: MarkdownBlockRenderer,
    inlineRenderer: InlineMarkdownRenderer,
    enabled: Boolean,
    modifier: Modifier,
    onUrlClick: (String) -> Unit,
  ) {
    val table: ChatTableBlock = block as ChatTableBlock
    val headerWeight: FontWeight = tableStyling.headerBaseFontWeight
    val headerRenderer: MarkdownBlockRenderer = remember(blockRenderer, headerWeight) {
      val root: MarkdownStyling = blockRenderer.rootStyling
      val styling = MarkdownStyling(
        blockVerticalSpacing = root.blockVerticalSpacing,
        paragraph = MarkdownStyling.Paragraph(
          root.paragraph.inlinesStyling.withFontWeight(headerWeight),
        ),
        heading = root.heading,
        blockQuote = root.blockQuote,
        code = root.code,
        list = root.list,
        image = root.image,
        thematicBreak = root.thematicBreak,
        htmlBlock = root.htmlBlock,
      )
      blockRenderer.createCopy(rootStyling = styling)
    }
    val colors = tableStyling.colors
    val metrics = tableStyling.metrics
    val header: List<@Composable () -> Unit> = table.header.map { cell ->
      @Composable {
        Cell(
          cell = cell,
          background = colors.rowBackgroundColor,
          padding = metrics.cellPadding,
          defaultAlignment = metrics.headerDefaultCellContentAlignment,
          renderer = headerRenderer,
          enabled = enabled,
          paragraphStyling = headerRenderer.rootStyling.paragraph,
          onUrlClick = onUrlClick,
        )
      }
    }
    val rows: List<List<@Composable () -> Unit>> = table.rows.mapIndexed { index, row ->
      // Jewel counts body rows from 1 and stripes the even ones
      val striped: Boolean =
        colors.rowBackgroundStyle == RowBackgroundStyle.Striped && (index + 1) % 2 == 0
      val background: Color =
        if (striped) colors.alternateRowBackgroundColor else colors.rowBackgroundColor
      row.map { cell ->
        @Composable {
          Cell(
            cell = cell,
            background = background,
            padding = metrics.cellPadding,
            defaultAlignment = metrics.defaultCellContentAlignment,
            renderer = blockRenderer,
            enabled = enabled,
            paragraphStyling = rootStyling.paragraph,
            onUrlClick = onUrlClick,
          )
        }
      }
    }
    ChatTableLayout(
      columnCount = table.columnCount,
      rows = listOf(header) + rows,
      borderColor = colors.borderColor,
      borderWidth = metrics.borderWidth,
      modifier = modifier,
    )
  }

  @Composable
  private fun Cell(
    cell: ChatTableCell,
    background: Color,
    padding: PaddingValues,
    defaultAlignment: Alignment.Horizontal,
    renderer: MarkdownBlockRenderer,
    enabled: Boolean,
    paragraphStyling: MarkdownStyling.Paragraph,
    onUrlClick: (String) -> Unit,
  ) {
    Box(
      modifier = Modifier.background(background).padding(padding),
      contentAlignment = (cell.alignment ?: defaultAlignment).asContentAlignment(),
    ) {
      renderer.RenderParagraph(
        MarkdownBlock.Paragraph(cell.content),
        paragraphStyling,
        enabled,
        onUrlClick,
        Modifier,
      )
    }
  }
}

// `GitHubTableBlockRenderer.asContentAlignment`: cells sit at the top, as upstream's
// `vertical-align: top` does too
private fun Alignment.Horizontal.asContentAlignment(): Alignment = when (this) {
  Alignment.Start -> Alignment.TopStart
  Alignment.CenterHorizontally -> Alignment.TopCenter
  Alignment.End -> Alignment.TopEnd
  else -> Alignment.TopStart
}

// `GitHubTableBlockRenderer.withFontWeight`: the header weight on every inline style
private fun InlinesStyling.withFontWeight(weight: FontWeight): InlinesStyling = InlinesStyling(
  textStyle = textStyle.copy(fontWeight = weight),
  inlineCode = inlineCode.copy(fontWeight = weight),
  link = link.copy(fontWeight = weight),
  linkDisabled = linkDisabled.copy(fontWeight = weight),
  linkHovered = linkHovered.copy(fontWeight = weight),
  linkFocused = linkFocused.copy(fontWeight = weight),
  linkPressed = linkPressed.copy(fontWeight = weight),
  linkVisited = linkVisited.copy(fontWeight = weight),
  emphasis = emphasis.copy(fontWeight = weight),
  strongEmphasis = strongEmphasis.copy(fontWeight = weight),
  inlineHtml = inlineHtml.copy(fontWeight = weight),
)

/** Upstream's `max-width: 24rem` on `.chat-markdown :is(th, td)`, at the browser's 16px rem. */
private val CHAT_TABLE_CELL_MAX_WIDTH: Dp = 384.dp

/**
 * The browser's automatic table layout as upstream's `.chat-markdown table` CSS sets it up
 * (`apps/web/src/index.css`): a column never narrows past its longest word, a cell caps at
 * 24rem and wraps past it, `width: 100%` fills the lane, and the table scrolls sideways inside
 * a scroll area (`MarkdownTable.tsx`'s `ScrollArea`) only when even the floors don't fit.
 * Borders are Jewel's `BasicTableLayout`'s: one border width around every cell.
 */
@Composable
private fun ChatTableLayout(
  columnCount: Int,
  rows: List<List<@Composable () -> Unit>>,
  borderColor: Color,
  borderWidth: Dp,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier) {
    val lane: Int = constraints.maxWidth
    HorizontallyScrollableContainer(scrollState = rememberScrollState()) {
      ChatTableGrid(columnCount, rows, lane, borderColor, borderWidth)
    }
  }
}

@Composable
private fun ChatTableGrid(
  columnCount: Int,
  rows: List<List<@Composable () -> Unit>>,
  lane: Int,
  borderColor: Color,
  borderWidth: Dp,
) {
  var columnWidths: List<Int> by remember { mutableStateOf(emptyList()) }
  var rowHeights: List<Int> by remember { mutableStateOf(emptyList()) }
  Layout(
    content = { rows.forEach { row -> row.forEach { cell -> cell() } } },
    modifier = Modifier.drawTableBorders(borderColor, borderWidth, columnWidths, rowHeights),
  ) { measurables: List<Measurable>, _: Constraints ->
    val border: Int = borderWidth.roundToPx()
    val grid: List<List<Measurable>> = measurables.chunked(columnCount.coerceAtLeast(1))
    fun column(index: Int): List<Measurable> = grid.mapNotNull { it.getOrNull(index) }
    val mins: List<Int> = List(columnCount) { index ->
      column(index).maxOfOrNull { it.minIntrinsicWidth(Constraints.Infinity) } ?: 0
    }
    val maxes: List<Int> = List(columnCount) { index ->
      column(index).maxOfOrNull { it.maxIntrinsicWidth(Constraints.Infinity) } ?: 0
    }
    val cap: Int = CHAT_TABLE_CELL_MAX_WIDTH.roundToPx()
    // An unbounded lane has nothing to fill, so the columns take their ideals
    val available: Int =
      if (lane == Constraints.Infinity) {
        maxes.indices.sumOf { maxes[it].coerceIn(mins[it].coerceIn(0, cap), cap) }
      } else (lane - border * (columnCount + 1)).coerceAtLeast(0)
    val widths: List<Int> = chatTableColumnWidths(mins, maxes, available, cap)
    val heights: List<Int> = grid.map { row ->
      row.mapIndexed { index, cell -> cell.maxIntrinsicHeight(widths[index]) }.maxOrNull() ?: 0
    }
    columnWidths = widths
    rowHeights = heights
    val placeables: List<List<Placeable>> = grid.mapIndexed { rowIndex, row ->
      row.mapIndexed { index, cell ->
        cell.measure(Constraints.fixed(widths[index], heights[rowIndex]))
      }
    }
    val width: Int = widths.sum() + border * (columnCount + 1)
    val height: Int = heights.sum() + border * (heights.size + 1)
    layout(width, height) {
      var y: Int = border
      placeables.forEachIndexed { rowIndex, row ->
        var x: Int = border
        row.forEachIndexed { index, placeable ->
          placeable.placeRelative(x, y)
          x += widths[index] + border
        }
        y += heights[rowIndex] + border
      }
    }
  }
}

// `BasicTableLayout`'s `drawTableBorders`: an outer frame, then a line after every column and
// every row but the last
private fun Modifier.drawTableBorders(
  color: Color,
  width: Dp,
  columnWidths: List<Int>,
  rowHeights: List<Int>,
): Modifier = drawBehind {
  if (columnWidths.isEmpty() || rowHeights.isEmpty()) return@drawBehind
  val stroke: Float = width.toPx()
  val half: Float = stroke / 2
  drawRect(
    color = color,
    topLeft = Offset(half, half),
    size = size.copy(width = size.width - stroke, height = size.height - stroke),
    style = Stroke(stroke),
  )
  var x: Float = stroke
  columnWidths.dropLast(1).forEach { column ->
    x += column
    drawLine(color, Offset(x + half, 0f), Offset(x + half, size.height), stroke)
    x += stroke
  }
  var y: Float = stroke
  rowHeights.dropLast(1).forEach { row ->
    y += row
    drawLine(color, Offset(0f, y + half), Offset(size.width, y + half), stroke)
    y += stroke
  }
}

/**
 * Column widths for [available] pixels, the way a browser lays out an automatic table under
 * upstream's CSS. A column's floor is its longest word ([mins]) and its ideal is its unwrapped
 * text ([maxes]), both capped at [cap] (past it a cell wraps, words included, as
 * `overflow-wrap: break-word` does). When the ideals fit, the remainder stretches them in
 * proportion (`width: 100%`); when only the floors fit, the space past the floors goes to each
 * column in proportion to how much it wants; otherwise every column sits at its floor and the
 * table scrolls.
 */
fun chatTableColumnWidths(
  mins: List<Int>,
  maxes: List<Int>,
  available: Int,
  cap: Int,
): List<Int> {
  val floors: List<Int> = mins.map { it.coerceIn(0, cap) }
  val ideals: List<Int> = maxes.mapIndexed { index, max -> max.coerceIn(floors[index], cap) }
  return when {
    ideals.sum() <= available -> distribute(ideals, ideals, available - ideals.sum())
    floors.sum() <= available -> distribute(
      floors,
      ideals.mapIndexed { index, ideal -> ideal - floors[index] },
      available - floors.sum(),
    )
    else -> floors
  }
}

// Shares [extra] by [weights] with whole pixels that add up exactly, evenly when all weigh nothing
private fun distribute(base: List<Int>, weights: List<Int>, extra: Int): List<Int> {
  if (base.isEmpty()) return base
  val shares: List<Long> =
    if (weights.all { it == 0 }) List(base.size) { 1L } else weights.map { it.toLong() }
  val total: Long = shares.sum()
  var given = 0L
  var cumulative = 0L
  return base.mapIndexed { index, width ->
    cumulative += shares[index]
    val upTo: Long = extra * cumulative / total
    val share: Long = upTo - given
    given = upTo
    width + share.toInt()
  }
}
