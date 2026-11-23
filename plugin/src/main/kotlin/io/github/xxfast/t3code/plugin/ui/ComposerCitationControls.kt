package io.github.xxfast.t3code.plugin.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import io.github.xxfast.t3code.plugin.showAssistantCitationCommentEditor
import java.awt.Point
import javax.swing.JComponent
import kotlin.math.roundToInt
import org.jetbrains.jewel.foundation.LocalComponent
import org.jetbrains.jewel.ui.icon.IconKey
import org.jetbrains.jewel.ui.icon.PathIconKey
import org.jetbrains.jewel.ui.painter.rememberResourcePainterProvider

/**
 * What the composer's citation chips do, upstream's `AssistantCitationChip`: the label goes to
 * the quoted response ([onReveal]), the pencil opens the comment editor. A chip just cited
 * opens its editor on its own, [editRequest] being its start in the draft
 * (`citationCommentAnchor`); the composer says when it has ([onEditRequestHandled]).
 */
class ComposerCitations(
  val onReveal: (AssistantCitation) -> Unit = {},
  val editRequest: Int? = null,
  val onEditRequestHandled: () -> Unit = {},
)

/** The pencil a citation chip draws after its label, `PencilIcon`. */
@Composable
fun rememberContextChipActionPainter(): Painter {
  val key: IconKey = PathIconKey("icons/lucide/pencil.svg", ProjectIconMarker::class.java)
  return rememberResourcePainterProvider(key, key.iconClass).getPainter().value
}

/**
 * The clickable parts of the citation chips, over the prompt: the label reveals the source,
 * the pencil slot opens the comment editor, which rewrites the chip's link in [draft] on save
 * and sends through [onSend] on Cmd/Ctrl+Enter. Positions come from the [layout] of the
 * transformed text, placed as [composerPromptDecorationBackgrounds] draws.
 */
@Composable
fun ComposerCitationControls(
  decorations: ComposerPromptDecorations,
  draft: TextFieldState,
  layout: State<(() -> TextLayoutResult?)?>,
  scroll: ScrollState,
  contentPadding: PaddingValues,
  enabled: Boolean,
  citations: ComposerCitations,
  onSend: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val text: String = draft.text.toString()
  val presentation: ComposerPromptPresentation =
    decorations.presentationFor(text, draft.selection)
  val chips: List<ComposerPromptChip> = presentation.chips.filter { it.citation != null }
  val result: TextLayoutResult? = layout.value?.invoke()
    ?.takeIf { it.layoutInput.text.length == presentation.displayLength(text.length) }
  val density: Density = LocalDensity.current
  val component: JComponent = LocalComponent.current
  val left: Float = with(density) {
    contentPadding.calculateLeftPadding(LocalLayoutDirection.current).toPx()
  }
  val top: Float = with(density) { contentPadding.calculateTopPadding().toPx() } - scroll.value
  var origin: LayoutCoordinates? by remember { mutableStateOf(null) }
  val currentSend: () -> Unit by rememberUpdatedState(onSend)

  // The chip's link may have moved by the time the editor closes; find it by its citation
  fun save(citation: AssistantCitation, comment: String): Boolean {
    val current: String = draft.text.toString()
    val chip: ComposerPromptChip = decorations.chipsFor(current)
      .firstOrNull { it.citation == citation } ?: return false
    val edit: ComposerPromptEdit =
      assistantCitationCommentEdit(current, chip.start, chip.end, citation, comment) ?: return false
    draft.apply(edit)
    return true
  }

  fun openEditor(citation: AssistantCitation, slot: Rect) {
    val at: LayoutCoordinates = origin?.takeIf { it.isAttached } ?: return
    val root: Offset = at.positionInRoot()
    val point = Point(
      ((root.x + left + slot.left) / density.density).roundToInt(),
      ((root.y + top + slot.bottom) / density.density).roundToInt(),
    )
    showAssistantCitationCommentEditor(
      component = component,
      at = point,
      citation = citation,
      onSubmit = { comment -> save(citation, comment) },
      onSubmitAndSend = { comment -> save(citation, comment).also { if (it) currentSend() } },
      onCancel = {},
    )
  }

  fun actionSlot(chip: ComposerPromptChip): Rect? {
    val laidOut: TextLayoutResult = result ?: return null
    val action: Int = composerChipDisplay(chip).action ?: return null
    return laidOut.getBoundingBox(presentation.displayOffset(chip.start) + action)
  }

  // A chip just cited opens its comment editor once it's laid out, `citationCommentAnchor`
  val request: Int? = citations.editRequest
  LaunchedEffect(request, chips, result, origin) {
    if (request == null || !enabled || origin?.isAttached != true) return@LaunchedEffect
    val chip: ComposerPromptChip =
      chips.firstOrNull { it.start == request } ?: return@LaunchedEffect
    val slot: Rect = actionSlot(chip) ?: return@LaunchedEffect
    withFrameNanos { }
    citations.onEditRequestHandled()
    openEditor(chip.citation ?: return@LaunchedEffect, slot)
  }

  Box(modifier.onGloballyPositioned { origin = it }) {
    val laidOut: TextLayoutResult = result ?: return@Box
    for (chip in chips) {
      val citation: AssistantCitation = chip.citation ?: continue
      val start: Int = presentation.displayOffset(chip.start)
      val slot: Rect = actionSlot(chip) ?: continue
      val first: Rect = laidOut.getBoundingBox(start)
      val line: Int = laidOut.getLineForOffset(start)
      val lineTop: Float = laidOut.getLineTop(line)
      val lineBottom: Float = laidOut.getLineBottom(line)
      // The label, from the icon's slot to the pencil's, `ContextChipLabel` as a link
      Box(
        Modifier
          .offset { IntOffset((left + first.left).roundToInt(), (top + lineTop).roundToInt()) }
          .size(
            width = with(density) { (slot.left - first.left).toDp() },
            height = with(density) { (lineBottom - lineTop).toDp() },
          )
          .pointerHoverIcon(PointerIcon.Hand)
          .clickable(enabled = enabled) { citations.onReveal(citation) },
      )
      // The pencil, `ContextChipAction`
      Box(
        Modifier
          .offset { IntOffset((left + slot.left).roundToInt(), (top + lineTop).roundToInt()) }
          .size(
            width = with(density) { slot.width.toDp() },
            height = with(density) { (lineBottom - lineTop).toDp() },
          )
          .pointerHoverIcon(PointerIcon.Hand)
          .clickable(enabled = enabled) { openEditor(citation, slot) },
      )
    }
  }
}
