package io.github.xxfast.t3code.plugin.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.ContextMenuDataProvider
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.TextContextMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.xxfast.t3code.protocol.ThreadView
import io.github.xxfast.t3code.protocol.generated.TurnItem
import kotlin.math.abs
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.markdown.InlineMarkdown
import org.jetbrains.jewel.markdown.MarkdownBlock
import org.jetbrains.jewel.markdown.extensions.MarkdownRendererExtension
import org.jetbrains.jewel.markdown.processing.MarkdownProcessor
import org.jetbrains.jewel.markdown.rendering.DefaultMarkdownBlockRenderer
import org.jetbrains.jewel.markdown.rendering.InlineMarkdownRenderer
import org.jetbrains.jewel.markdown.rendering.MarkdownBlockRenderer
import org.jetbrains.jewel.markdown.rendering.MarkdownStyling
import org.jetbrains.jewel.ui.component.Text

// Revealing a citation's source and citing a selection, upstream's `AssistantCitationSource.tsx`,
// `useAssistantCitationTarget.ts` and `AssistantSelectionToolbar.tsx`. The timeline holds one
// activation at a time: it scrolls the cited row into view, puts the quote about a third of the
// way down, pulses a highlight over it for three seconds and lets go. Escape dismisses it,
// user navigation stops the scroll while it is pending.

/** `AssistantCitationRequest`: one activation of a citation, a fresh [key] per click. */
data class AssistantCitationRequest(val citation: AssistantCitation, val key: String)

/** What the timeline's citations need from the host, `ChatView`'s props for them. */
class AssistantCitationActions(
  /** The server's `environmentId`, what a citation made here names. */
  val environmentId: String? = null,
  /** Cite the selection: the link goes into the composer, `citeAssistantText`. */
  val onCite: (AssistantCitation) -> Unit = {},
  /** The activation ended: shown, failed or dismissed. */
  val onDone: () -> Unit = {},
  /** Upstream's warning toasts. */
  val onNotice: (title: String, description: String) -> Unit = { _, _ -> },
)

private const val CITATION_PULSE_DURATION_MS: Int = 650
private const val CITATION_HIGHLIGHT_HOLD_MS: Int = 1_575
private const val CITATION_HIGHLIGHT_FADE_MS: Int = 450
private const val CITATION_HIGHLIGHT_TOTAL_MS: Int =
  CITATION_PULSE_DURATION_MS * 3 / 2 + CITATION_HIGHLIGHT_HOLD_MS + CITATION_HIGHLIGHT_FADE_MS
private const val CITATION_HIGHLIGHT_PEAK: Float = 0.45f

/** How far down the viewport the quote lands: `Math.min(120, clientHeight / 3)`. */
private val CITATION_SCROLL_MARGIN: Dp = 120.dp

/** Where a segment's quote is drawn: the text's coordinates and its glyphs' outline in them. */
class CitationGlyphs(val coordinates: LayoutCoordinates, val path: Path)

/**
 * The quote in the cited message, for its row: the [document] the message renders from, the
 * quote's range in each of its [ranges]' segments, and the pulse's [opacity]. The rendered
 * text reports where the glyphs are through [targets]; [onReveal] brings the first into view.
 * [wholeRow] when the quote sits where no text layout reaches (a table), so the row lights.
 */
class AssistantCitationHighlight(
  val document: ThreadFindDocument,
  val ranges: Map<Int, IntRange>,
  val wholeRow: Boolean,
  val opacity: State<Float>,
  val onReveal: suspend (Rect) -> Unit,
) {
  val targets: SnapshotStateMap<Int, CitationGlyphs> = mutableStateMapOf()

  /** The segment that reveals, the first the quote touches. */
  val revealSegment: Int? = ranges.keys.minOrNull()
}

/** The cited row's highlight, provided to that row only, as `LocalThreadFindHighlight` is. */
val LocalAssistantCitationHighlight =
  staticCompositionLocalOf<AssistantCitationHighlight?> { null }

/** The highlight's colour, `--primary` behind `::highlight(t3-assistant-citation)`. */
@Composable
fun citationHighlightColor(): Color = currentContextChipInks().ink(ContextChipKind.CITATION)

/** Draws [highlight]'s glyphs over the row's content, in [color] at the pulse's opacity. */
fun ContentDrawScope.drawCitationHighlight(
  highlight: AssistantCitationHighlight,
  row: LayoutCoordinates?,
  color: Color,
) {
  drawContent()
  val alpha: Float = highlight.opacity.value
  if (alpha <= 0f) return
  val ink: Color = color.copy(alpha = alpha * color.alpha)
  if (highlight.wholeRow) {
    drawRect(ink)
    return
  }
  val origin: LayoutCoordinates = row?.takeIf { it.isAttached } ?: return
  for (glyphs in highlight.targets.values) {
    if (!glyphs.coordinates.isAttached) continue
    val offset: Offset = origin.localPositionOf(glyphs.coordinates, Offset.Zero)
    translate(offset.x, offset.y) { drawPath(glyphs.path, ink) }
  }
}

/** The block renderer that marks [highlight]'s quote in the cited message's markdown. */
@Composable
fun assistantCitationRenderer(
  base: MarkdownBlockRenderer,
  highlight: AssistantCitationHighlight,
): MarkdownBlockRenderer = remember(base, highlight) {
  AssistantCitationMarkdownRenderer(
    base.rootStyling, base.rendererExtensions, base.inlineRenderer, highlight,
  )
}

/** Keeps a segment's layout and position together, and publishes them once it has both. */
private class CitationGlyphsHolder(
  private val segment: Int,
  private val highlight: AssistantCitationHighlight,
) {
  private var coordinates: LayoutCoordinates? = null
  private var path: Path? = null

  fun place(coordinates: LayoutCoordinates) {
    this.coordinates = coordinates
    publish()
  }

  fun outline(path: Path) {
    this.path = path
    publish()
  }

  private fun publish() {
    val at: LayoutCoordinates = coordinates ?: return
    val glyphs: Path = path ?: return
    highlight.targets[segment] = CitationGlyphs(at, glyphs)
  }

  fun clear() {
    highlight.targets.remove(segment)
  }
}

private class AssistantCitationMarkdownRenderer(
  rootStyling: MarkdownStyling,
  rendererExtensions: List<MarkdownRendererExtension>,
  inlineRenderer: InlineMarkdownRenderer,
  private val highlight: AssistantCitationHighlight,
) : DefaultMarkdownBlockRenderer(rootStyling, rendererExtensions, inlineRenderer) {
  override fun createCopy(
    rootStyling: MarkdownStyling?,
    rendererExtensions: List<MarkdownRendererExtension>?,
    inlineRenderer: InlineMarkdownRenderer?,
  ): MarkdownBlockRenderer = AssistantCitationMarkdownRenderer(
    rootStyling ?: this.rootStyling,
    rendererExtensions ?: this.rendererExtensions,
    inlineRenderer ?: this.inlineRenderer,
    highlight,
  )

  /** The reveal of [segment]'s quote, and the holder its glyphs go through. */
  @Composable
  private fun rememberQuote(
    segment: Int,
    range: IntRange,
    wholeNode: Boolean,
  ): Pair<FindReveal, CitationGlyphsHolder> {
    val match: ThreadFindMatch? = if (segment == highlight.revealSegment) {
      ThreadFindMatch(
        highlight.document.entryId, highlight.document.runId, segment, range.first, range.last + 1,
      )
    } else null
    val reveal: FindReveal = rememberFindReveal(match, 0, highlight.onReveal, wholeNode)
    val holder: CitationGlyphsHolder = remember(segment, highlight) {
      CitationGlyphsHolder(segment, highlight)
    }
    DisposableEffect(holder) { onDispose { holder.clear() } }
    return reveal to holder
  }

  @Composable
  override fun RenderParagraph(
    block: MarkdownBlock.Paragraph,
    styling: MarkdownStyling.Paragraph,
    enabled: Boolean,
    onUrlClick: (String) -> Unit,
    onTextLayout: (TextLayoutResult) -> Unit,
    modifier: Modifier,
    overflow: TextOverflow,
    softWrap: Boolean,
    maxLines: Int,
  ) {
    val segment: Int? = highlight.document.segmentFor(block.inlineContent)
    val range: IntRange? = segment?.let { highlight.ranges[it] }
    if (segment == null || range == null) {
      return super.RenderParagraph(
        block, styling, enabled, onUrlClick, onTextLayout, modifier, overflow, softWrap, maxLines,
      )
    }
    val (reveal: FindReveal, holder: CitationGlyphsHolder) = rememberQuote(segment, range, false)
    super.RenderParagraph(
      block, styling, enabled, onUrlClick,
      onTextLayout = { layout ->
        onTextLayout(layout)
        reveal.onTextLayout(layout)
        holder.outline(quotePath(layout, range))
      },
      modifier = modifier.then(reveal.modifier).onGloballyPositioned(holder::place),
      overflow = overflow,
      softWrap = softWrap,
      maxLines = maxLines,
    )
  }

  // Jewel's heading keeps its text layout to itself, so a heading lights as a whole
  @Composable
  override fun RenderHeading(
    block: MarkdownBlock.Heading,
    styling: MarkdownStyling.Heading.HN,
    enabled: Boolean,
    onUrlClick: (String) -> Unit,
    modifier: Modifier,
  ) {
    val segment: Int? = highlight.document.segmentFor(block.inlineContent)
    val range: IntRange? = segment?.let { highlight.ranges[it] }
    if (segment == null || range == null) {
      return super.RenderHeading(block, styling, enabled, onUrlClick, modifier)
    }
    val (reveal: FindReveal, holder: CitationGlyphsHolder) = rememberQuote(segment, range, true)
    super.RenderHeading(
      block, styling, enabled, onUrlClick,
      modifier.then(reveal.modifier).onGloballyPositioned { coordinates ->
        holder.outline(Path().apply { addRect(Rect(Offset.Zero, coordinates.size.toSize())) })
        holder.place(coordinates)
      },
    )
  }

  @Composable
  override fun RenderFencedCodeBlock(
    block: MarkdownBlock.CodeBlock.FencedCodeBlock,
    styling: MarkdownStyling.Code.Fenced,
    enabled: Boolean,
    modifier: Modifier,
  ) {
    val segment: Int? = highlight.document.blockSegments[block]
    val range: IntRange? = segment?.let { highlight.ranges[it] }
    if (segment == null || range == null) {
      super.RenderFencedCodeBlock(block, styling, enabled, modifier)
    } else {
      RenderQuotedCode(block, segment, range, styling.background, styling.padding, modifier)
    }
  }

  @Composable
  override fun RenderIndentedCodeBlock(
    block: MarkdownBlock.CodeBlock.IndentedCodeBlock,
    styling: MarkdownStyling.Code.Indented,
    enabled: Boolean,
    modifier: Modifier,
  ) {
    val segment: Int? = highlight.document.blockSegments[block]
    val range: IntRange? = segment?.let { highlight.ranges[it] }
    if (segment == null || range == null) {
      super.RenderIndentedCodeBlock(block, styling, enabled, modifier)
    } else {
      RenderQuotedCode(block, segment, range, styling.background, styling.padding, modifier)
    }
  }

  // As thread find's code: plain text with a layout, since Jewel's keeps its own
  @Composable
  private fun RenderQuotedCode(
    block: MarkdownBlock.CodeBlock,
    segment: Int,
    range: IntRange,
    background: Color,
    padding: PaddingValues,
    modifier: Modifier,
  ) {
    val (reveal: FindReveal, holder: CitationGlyphsHolder) = rememberQuote(segment, range, false)
    Text(
      text = AnnotatedString(block.content),
      style = JewelTheme.editorTextStyle,
      modifier = modifier.fillMaxWidth().background(background).padding(padding)
        .then(reveal.modifier).onGloballyPositioned(holder::place),
      onTextLayout = { layout ->
        reveal.onTextLayout(layout)
        holder.outline(quotePath(layout, range))
      },
    )
  }
}

/** The outline of [range]'s glyphs in [layout], clipped to the text it laid out. */
private fun quotePath(layout: TextLayoutResult, range: IntRange): Path {
  val length: Int = layout.layoutInput.text.length
  val start: Int = range.first.coerceIn(0, length)
  val end: Int = (range.last + 1).coerceIn(start, length)
  return if (end > start) layout.getPathForRange(start, end) else Path()
}

/**
 * `AssistantSelectionToolbar` as the timeline's context menu: Jewel's menu (Copy, Select All)
 * plus "Cite" for the selected text, "Shorten selection" when it's over the limit. Compose only
 * tells what text is selected, so [onCite] gets that and finds the response it came from.
 */
@OptIn(ExperimentalFoundationApi::class)
class CiteTextContextMenu(
  private val parent: TextContextMenu,
  private val onCite: (selected: String) -> Unit,
) : TextContextMenu {
  @Composable
  override fun Area(
    textManager: TextContextMenu.TextManager,
    state: ContextMenuState,
    content: @Composable () -> Unit,
  ) {
    ContextMenuDataProvider(
      items = {
        val selected: String = textManager.selectedText.text
        when {
          jsTrim(selected).isEmpty() -> emptyList()
          // Jewel's menu has no disabled rows, so the long one says what to do and does nothing
          selected.length > ASSISTANT_CITATION_MAX_TEXT_LENGTH ->
            listOf(ContextMenuItem("Shorten selection") {})
          else -> listOf(ContextMenuItem("Cite") { onCite(selected) })
        }
      },
    ) {
      parent.Area(textManager, state, content)
    }
  }
}

/** The responses in [items] as a citation reads them: the text as rendered, blocks on lines. */
fun assistantResponseTexts(
  items: List<TurnItem>,
  processor: MarkdownProcessor,
  renderInlines: (List<InlineMarkdown>) -> String,
): List<AssistantResponseText> {
  val messages: List<TurnItem.AssistantMessage> =
    items.filterIsInstance<TurnItem.AssistantMessage>()
  val documents: List<ThreadFindDocument> = threadFindDocuments(messages, processor, renderInlines)
  return documents.mapNotNull { document ->
    val message: TurnItem.AssistantMessage =
      messages.firstOrNull { it.id == document.entryId } ?: return@mapNotNull null
    AssistantResponseText(message.messageId, document.segments.joinToString("\n"))
  }
}

/**
 * Cite [selected], `AssistantSelectionToolbar`'s `cite`: the one response that holds it once
 * gives the citation; otherwise a notice says what to select.
 */
fun citeSelection(
  selected: String,
  view: ThreadView,
  processor: MarkdownProcessor,
  renderInlines: (List<InlineMarkdown>) -> String,
  actions: AssistantCitationActions,
) {
  val responses: List<AssistantResponseText> =
    assistantResponseTexts(view.items, processor, renderInlines)
  val source: AssistantSelectionSource? = locateAssistantSelection(selected, responses)
  if (source == null) {
    actions.onNotice(
      "Select text inside one assistant response",
      "The selection has to come from a single response and appear in it once.",
    )
    return
  }
  val selector: AssistantTextSelector = source.selector
  if (selector.text.length > ASSISTANT_CITATION_MAX_TEXT_LENGTH) return
  actions.onCite(
    AssistantCitation(
      environmentId = actions.environmentId ?: LOCAL_ENVIRONMENT_ID,
      threadId = view.thread.id,
      messageId = source.messageId,
      text = selector.text,
      start = selector.start,
      end = selector.end,
      prefix = selector.prefix,
      suffix = selector.suffix,
    ),
  )
}

/** One activation's progress, `activationRef` in `useAssistantCitationTarget`. */
private class CitationActivation {
  var scrolled: Boolean by mutableStateOf(false)
  var dismissed: Boolean by mutableStateOf(false)
  var done: Boolean = false

  /** The follow's navigation count after this activation's own cancel, not the user's. */
  var ownNavigation: Int = -1
}

/** The cited row and what it draws, from [rememberAssistantCitationTarget]. */
class AssistantCitationTarget(val rowId: String, val highlight: AssistantCitationHighlight)

/**
 * `useAssistantCitationTarget` and `observeAssistantCitationSource` for [request] in [view]:
 * resolves the phase against [rows], scrolls the row into view, settles the quote a third of
 * the way down [viewport], pulses, and reports through [actions]. Null when nothing is to be
 * drawn.
 */
@Composable
fun rememberAssistantCitationTarget(
  request: AssistantCitationRequest?,
  view: ThreadView,
  rows: List<TimelineRow>,
  state: LazyListState,
  follow: TimelineFollow,
  processor: MarkdownProcessor,
  renderInlines: (List<InlineMarkdown>) -> String,
  viewport: () -> Rect,
  actions: AssistantCitationActions,
): AssistantCitationTarget? {
  val key: String? = request?.key
  val activation: CitationActivation = remember(key) { CitationActivation() }
  var history: CitedHistory by remember(key) { mutableStateOf(CitedHistory.LOADING) }
  val currentActions: AssistantCitationActions by rememberUpdatedState(actions)
  val currentItems: List<TurnItem> by rememberUpdatedState(view.items)
  val currentViewport: () -> Rect by rememberUpdatedState(viewport)
  fun finish() {
    if (activation.done) return
    activation.done = true
    currentActions.onDone()
  }

  // The procedure: no history to page here, so it settles on the loaded items at once
  LaunchedEffect(key) {
    val citation: AssistantCitation = request?.citation ?: return@LaunchedEffect
    val outcome: CitedHistoryOutcome = loadCitedHistory(
      readThread = { citedThreadSnapshot(currentItems, citation.messageId) },
      loadThrough = { HistoryPageResult.NOOP },
    )
    when (outcome) {
      CitedHistoryOutcome.Found -> history = CitedHistory.FOUND
      is CitedHistoryOutcome.Failed -> {
        currentActions.onNotice(outcome.title, outcome.description)
        history = CitedHistory.FAILED
      }
      CitedHistoryOutcome.Aborted -> Unit
    }
  }
  if (request == null) return null
  val citation: AssistantCitation = request.citation
  val phase: CitationPhase =
    resolveCitationPhase(history, citation.messageId, view.items, rows.map { it.id })
  if (phase == CitationPhase.Failed) {
    LaunchedEffect(key) { finish() }
    return null
  }
  if (phase !is CitationPhase.Ready || activation.dismissed) return null
  val rowId: String = phase.rowId

  val item: TurnItem = view.items.firstOrNull { it.id == rowId } ?: return null
  val opacity: Animatable<Float, *> = remember(key) { Animatable(0f) }
  val marginPx: Float = with(LocalDensity.current) { CITATION_SCROLL_MARGIN.toPx() }
  val highlight: AssistantCitationHighlight = remember(key, item, processor, marginPx) {
    val document: ThreadFindDocument =
      threadFindDocuments(listOf(item), processor, renderInlines).first()
    val rendered: String = document.segments.joinToString("\n")
    val found: AssistantCitationRange? = findAssistantCitationText(rendered, citation.selector)
    val ranges: Map<Int, IntRange> = found?.let { quoteSegments(document, rendered, it) }.orEmpty()
    val tableSegments: Set<Int> = document.tableCells.values.flatten().toSet()
    AssistantCitationHighlight(
      document = document,
      ranges = ranges,
      wholeRow = ranges.keys.any { it in tableSegments },
      opacity = opacity.asState(),
      onReveal = { rect ->
        if (activation.scrolled || activation.dismissed) return@AssistantCitationHighlight
        val area: Rect = currentViewport()
        val margin: Float = minOf(marginPx, area.height / 3)
        val delta: Float = rect.top - area.top - margin
        if (abs(delta) > 1f) state.scrollBy(delta)
        activation.scrolled = true
      },
    )
  }

  // The follow must yield before the citation row starts scrolling
  LaunchedEffect(key, rowId, rows) {
    if (activation.scrolled || activation.dismissed) return@LaunchedEffect
    val index: Int = rows.indexOfFirst { it.id == rowId }
    if (index < 0) return@LaunchedEffect
    follow.cancelForUserNavigation()
    activation.ownNavigation = follow.userNavigations
    state.scrollToItem(index)
    // No text to land on: the row is the whole of it
    if (highlight.ranges.isEmpty() && !activation.scrolled) {
      activation.scrolled = true
      currentActions.onNotice(
        "The quoted text has changed",
        "Showing the source response. The saved quote is unchanged.",
      )
      finish()
    }
  }
  // User navigation stops a pending citation scroll; Escape dismisses it outright
  LaunchedEffect(key, follow.userNavigations) {
    if (activation.scrolled || activation.dismissed) return@LaunchedEffect
    if (follow.userNavigations != activation.ownNavigation && activation.ownNavigation >= 0) {
      activation.dismissed = true
      finish()
    }
  }
  // Once in view: two pulses, a hold and a fade, then the highlight goes
  LaunchedEffect(key, activation.scrolled) {
    if (!activation.scrolled || highlight.ranges.isEmpty()) return@LaunchedEffect
    // `root.animate(...)`'s keyframes: up, down, up, hold, then the fade, all `ease-in-out`
    opacity.animateTo(
      0f,
      keyframes {
        durationMillis = CITATION_HIGHLIGHT_TOTAL_MS
        0f at 0 using EaseInOut
        CITATION_HIGHLIGHT_PEAK at CITATION_PULSE_DURATION_MS / 2 using EaseInOut
        0f at CITATION_PULSE_DURATION_MS using EaseInOut
        CITATION_HIGHLIGHT_PEAK at CITATION_PULSE_DURATION_MS * 3 / 2 using EaseInOut
        CITATION_HIGHLIGHT_PEAK at CITATION_HIGHLIGHT_TOTAL_MS - CITATION_HIGHLIGHT_FADE_MS using
          EaseInOut
        0f at CITATION_HIGHLIGHT_TOTAL_MS
      },
    )
    finish()
  }
  return AssistantCitationTarget(rowId, highlight)
}

/**
 * [found] in the normalised [rendered] text, as the raw range in each segment it crosses.
 * Segments sit on their own lines in [rendered], so a segment's start is one past the
 * newline before it.
 */
fun quoteSegments(
  document: ThreadFindDocument,
  rendered: String,
  found: AssistantCitationRange,
): Map<Int, IntRange> {
  val start: Int = rawTextOffset(rendered, found.start)
  val end: Int = rawTextOffset(rendered, found.end)
  val ranges: MutableMap<Int, IntRange> = linkedMapOf()
  var cursor = 0
  document.segments.forEachIndexed { index, segment ->
    val segmentStart: Int = cursor
    val segmentEnd: Int = cursor + segment.length
    val from: Int = maxOf(start, segmentStart)
    val to: Int = minOf(end, segmentEnd)
    if (to > from) ranges[index] = (from - segmentStart) until (to - segmentStart)
    cursor = segmentEnd + 1
  }
  return ranges
}
