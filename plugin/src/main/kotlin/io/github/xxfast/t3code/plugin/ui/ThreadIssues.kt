package io.github.xxfast.t3code.plugin.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.xxfast.t3code.protocol.generated.ThreadIssueLink
import java.time.Instant
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.component.Tooltip

// A thread's linked issues on screen: the Sidebar row's badge (`ThreadLinkedIssueBadgeControl`,
// apps/web/src/components/ThreadStatusIndicators.tsx:741) and T3 Thread Details' rows under the
// pull requests (`ThreadDetailsIssueRows`, apps/web/src/components/chat/
// ThreadDetailsIssueRows.tsx). The rules are in ThreadIssuesLogic.kt. Without `issues.detail`
// there's no state, author, assignees or comment count, so every issue wears `IssueGlyph.issue`
// in the muted tone.

/** The thread's links, and whether the rows show past the first (`useThreadDetailsExpanded`). */
class ThreadIssuesState(
  val links: List<ThreadIssueLink> = emptyList(),
  val expanded: Boolean = false,
)

/** What the issue rows do, each wired by the host. */
class ThreadIssueActions(
  /**
   * A row's click. Upstream opens its issue panel when the server has `capabilities.issues` and
   * follows the link otherwise; the plugin has no issue panel, so it always follows the link.
   */
  val onOpen: (ThreadIssueLink) -> Unit = {},
  val onToggleExpanded: () -> Unit = {},
)

/**
 * The Sidebar row's issue badge: `IssueGlyph.issue` and the key or `+N`, muted, with the linked
 * issues as its hover card. [onClick] opens the linked items, upstream's `openLinkedItems`.
 */
@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip sits on Compose's TooltipArea
@Composable
fun ThreadLinkedIssueBadge(issues: List<ThreadIssueLink>?, onClick: (() -> Unit)?) {
  val badge: IssueBadge = issueBadge(issues) ?: return
  val links: List<ThreadIssueLink> = issues.orEmpty()
  Tooltip(tooltip = { LinkedIssuesCard(links) }) {
    Row(
      modifier = Modifier
        .semantics { contentDescription = badge.label }
        .clip(RoundedCornerShape(4.dp))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
      horizontalArrangement = Arrangement.spacedBy(3.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Glyph("circle-dot", muted(), 13.dp)
      Text(badge.text, color = muted(), style = small(), maxLines = 1)
    }
  }
}

/**
 * The badge's hover card, `ThreadDetailsIssueRows` with `compact={false}`: the first
 * [LINKED_ITEMS_PREVIEW_LIMIT] links as full rows, then "+N more".
 */
@Composable
private fun LinkedIssuesCard(links: List<ThreadIssueLink>) {
  val now: Instant = Instant.now()
  Column(Modifier.width(CARD_WIDTH), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    links.take(LINKED_ITEMS_PREVIEW_LIMIT).forEach { link ->
      key(threadIssueKeyOf(link)) { LinkedIssueLines(link, now) }
    }
    linkedItemsOverflow(links.size)?.let { more -> Text(more, color = muted()) }
  }
}

/** Upstream's `w-80`, the width of the rows' hover cards. */
private val CARD_WIDTH = 320.dp

/**
 * `LinkedIssueRow`'s `lines`: the glyph, then `PullRequestRowLines` with the key in mono and the
 * title, and under them the tracker, the scope and how long ago it was linked.
 */
@Composable
private fun LinkedIssueLines(link: ThreadIssueLink, now: Instant) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Glyph("circle-dot", muted(), 16.dp)
    Column(Modifier.weight(1f)) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = link.displayKey,
          style = small().copy(fontFamily = FontFamily.Monospace),
          color = muted(),
          maxLines = 1,
        )
        Text(link.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TrackerGlyph(link.tracker)
        Text(
          text = link.scope,
          modifier = Modifier.weight(1f, fill = false),
          style = small(),
          color = muted(),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        issueRowTime(link, now)?.let { time ->
          Text(time, style = small(), color = muted(), maxLines = 1)
        }
      }
    }
  }
}

/**
 * The rows under the pull requests in T3 Thread Details, compact as upstream's panel has them:
 * one row per link, past the first only while expanded, then "Show N more" or "Show less".
 */
@Composable
fun ThreadIssueRows(state: ThreadIssuesState, actions: ThreadIssueActions) {
  val rows: IssueRows = issueRows(state.links, state.expanded)
  rows.shown.forEach { link ->
    key(threadIssueKeyOf(link)) { LinkedIssueRow(link, actions.onOpen) }
  }
  if (rows.remaining > 0) {
    ThreadDetailsMoreButton(state.expanded, rows.remaining, actions.onToggleExpanded)
  }
}

/**
 * `LinkedIssueRow` compact: the glyph and up to two lines of title in a `part="title"` row with
 * the full lines as its hover card, and the key and tracker under it, lined up with the title.
 */
@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip sits on Compose's TooltipArea
@Composable
private fun LinkedIssueRow(link: ThreadIssueLink, onOpen: (ThreadIssueLink) -> Unit) {
  val interactions: MutableInteractionSource = remember { MutableInteractionSource() }
  val hovered: Boolean by interactions.collectIsHoveredAsState()
  Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
    val card: @Composable () -> Unit = {
      Box(Modifier.width(CARD_WIDTH)) { LinkedIssueLines(link, Instant.now()) }
    }
    Tooltip(tooltip = card) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 32.dp)
          .clip(ROW_SHAPE)
          .background(if (hovered) hoverFill() else Color.Transparent)
          .hoverable(interactions)
          .clickable(interactionSource = interactions, indication = null) { onOpen(link) }
          .padding(start = 10.dp, end = 10.dp, top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Glyph("circle-dot", muted(), 16.dp, Modifier.padding(top = 1.dp))
        Text(
          text = link.title,
          modifier = Modifier.weight(1f),
          color = rowText(),
          fontWeight = FontWeight.Medium,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth().height(20.dp).padding(start = 36.dp, end = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(link.displayKey, style = small(), color = muted(), maxLines = 1)
      TrackerGlyph(link.tracker)
    }
  }
}

/** The tracker's 12dp mark, named as upstream's `role="img"` names it. */
@Composable
private fun TrackerGlyph(tracker: String) {
  val name: String = issueTrackerPresentation(tracker)
  Box(Modifier.semantics { contentDescription = name }) { Glyph("ticket", muted(), 12.dp) }
}

/**
 * `ThreadDetailsMoreButton`, ThreadDetailsControl.tsx: a muted full-width row, a chevron and
 * "Show N more" or "Show less", that lights up like the panel's other rows.
 */
@Composable
private fun ThreadDetailsMoreButton(expanded: Boolean, remaining: Int, onToggle: () -> Unit) {
  val interactions: MutableInteractionSource = remember { MutableInteractionSource() }
  val hovered: Boolean by interactions.collectIsHoveredAsState()
  val tone: Color = if (hovered) rowText() else muted()
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(32.dp)
      .clip(ROW_SHAPE)
      .background(if (hovered) hoverFill() else Color.Transparent)
      .hoverable(interactions)
      .clickable(interactionSource = interactions, indication = null, onClick = onToggle)
      .padding(horizontal = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Glyph(if (expanded) "chevron-up" else "chevron-down", tone, 16.dp)
    Text(
      text = moreButtonLabel(expanded, remaining),
      color = tone,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
    )
  }
}
