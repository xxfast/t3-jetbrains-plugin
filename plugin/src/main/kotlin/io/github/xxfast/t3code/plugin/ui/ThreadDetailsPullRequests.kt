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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestLink
import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestSnapshot
import io.github.xxfast.t3code.protocol.generated.VcsStatusRemoteResult
import java.time.Instant
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.PopupMenu
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.component.Tooltip
import org.jetbrains.jewel.ui.component.separator

// T3 Thread Details' pull requests: upstream's `ThreadPullRequestsPanel` (apps/web/src/
// components/pullRequest/ThreadPullRequestsPanel.tsx) folded into the Version Control section,
// under the branch, in the section's row style.

/**
 * The thread's linked pull requests, `visibleThreadPullRequests` in `pullRequestListLines`
 * order, with each one's checks once `pullRequests.checks` answered (`summarizePullRequestChecks`,
 * or why it couldn't), and why linking is off, if it is.
 */
class ThreadPullRequestsState(
  val lines: List<PullRequestListLine> = emptyList(),
  val checks: Map<ThreadPullRequestKey, String> = emptyMap(),
  val linkReason: String? = null,
)

/** What the pull request rows do, each wired by the host. */
class ThreadPullRequestActions(
  val onOpen: (ThreadPullRequestLink) -> Unit = {},
  val onOpenDiff: (ThreadPullRequestLink) -> Unit = {},
  val onCopyLink: (ThreadPullRequestLink) -> Unit = {},
  val onUnlink: (ThreadPullRequestLink) -> Unit = {},
  /** The row is hovered: fetch its checks once, for the checks glyph's tooltip. */
  val onLoadChecks: (ThreadPullRequestLink) -> Unit = {},
  val onLink: () -> Unit = {},
)

/**
 * The rows under the branch: one per linked pull request and the "Link pull request..." row.
 * With nothing linked, the branch's own pull request from git ([branchPullRequest], upstream's
 * `branchPr`) stands in, then "No pull requests linked".
 */
@Composable
fun ThreadPullRequestRows(
  state: ThreadPullRequestsState,
  branchPullRequest: VcsStatusRemoteResult.Pr?,
  actions: ThreadPullRequestActions,
) {
  if (state.lines.isEmpty()) {
    if (branchPullRequest != null) {
      BranchPullRequestRow(branchPullRequest) { actions.onOpen(branchLink(branchPullRequest)) }
    } else {
      EmptyRow()
    }
  }
  state.lines.forEach { line ->
    PullRequestLinkRow(line, state.checks[line.link.pullRequestKey()], actions)
  }
  LinkPullRequestRow(state.linkReason, actions.onLink)
}

/** A [VcsStatusRemoteResult.Pr] as a link, only so the open action takes one shape. */
private fun branchLink(pr: VcsStatusRemoteResult.Pr): ThreadPullRequestLink =
  ThreadPullRequestLink(
    host = "",
    repository = "",
    number = pr.number,
    url = pr.url,
    source = "created",
    linkedAt = "",
    snapshot = null,
    stack = null,
  )

/** `ThreadDetailsPrRows`' first row: the branch's pull request, opening it in the browser. */
@Composable
private fun BranchPullRequestRow(pr: VcsStatusRemoteResult.Pr, onOpen: () -> Unit) {
  val key: String = resolvePullRequestState(pr.state, pr.isDraft == true)
  PullRequestRowSurface(onClick = onOpen, tooltip = pr.url) {
    Glyph(pullRequestStateGlyph(key), pullRequestStateTone(key), 16.dp)
    Text(
      text = "#${pr.number} ${pr.title}",
      modifier = Modifier.weight(1f),
      color = rowText(),
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/** The empty state's line, "No linked pull requests" in upstream's panel. */
@Composable
private fun EmptyRow() {
  Row(
    modifier = Modifier.fillMaxWidth().height(32.dp).padding(horizontal = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    PanelIcon("git-pull-request")
    Text("No pull requests linked", color = muted(), maxLines = 1)
  }
}

/** The footer's "Link pull request" button, as a row. */
@Composable
private fun LinkPullRequestRow(reason: String?, onLink: () -> Unit) {
  PullRequestRowSurface(
    onClick = onLink,
    enabled = reason == null,
    tooltip = reason,
    modifier = Modifier.alpha(if (reason == null) 1f else 0.64f),
  ) {
    PanelIcon("plus")
    Text(
      text = "Link pull request...",
      modifier = Modifier.weight(1f),
      color = rowText(),
      fontWeight = FontWeight.Medium,
      maxLines = 1,
    )
  }
}

/**
 * `LinkRowImpl` (ThreadPullRequestsPanel.tsx:97): the state's glyph, `#number` with how it got
 * linked as its tooltip, the title (the repository before the host answered), and for an open
 * one its checks and review glyphs; under it the +/- stat, the author, the repository and head
 * to base. A click opens it; the kebab and a right-click open its menu.
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun PullRequestLinkRow(
  line: PullRequestListLine,
  checks: String?,
  actions: ThreadPullRequestActions,
) {
  val link: ThreadPullRequestLink = line.link
  val snapshot: ThreadPullRequestSnapshot? = link.snapshot
  val open: Boolean = snapshot == null || snapshot.state == "open"
  val interactions: MutableInteractionSource = remember { MutableInteractionSource() }
  val hovered: Boolean by interactions.collectIsHoveredAsState()
  var menuOpen: Boolean by remember { mutableStateOf(false) }
  LaunchedEffect(hovered) { if (hovered && open) actions.onLoadChecks(link) }
  Box(Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 44.dp)
        .clip(ROW_SHAPE)
        .background(if (hovered || menuOpen) hoverFill() else Color.Transparent)
        .hoverable(interactions)
        .onPointerEvent(PointerEventType.Press) { event ->
          if (event.buttons.isSecondaryPressed) menuOpen = true
        }
        .clickable(interactionSource = interactions, indication = null) { actions.onOpen(link) }
        .padding(start = 10.dp + 16.dp * minOf(line.depth, 3), end = 4.dp)
        .padding(vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val key: String =
        snapshot?.let { resolvePullRequestState(it.state, it.isDraft) } ?: "pending"
      val stateLabel: String =
        if (snapshot == null) "Waiting for host state" else pullRequestStateLabel(key)
      Tooltip({ Text(stateLabel) }) {
        Glyph(pullRequestStateGlyph(key), pullRequestStateTone(key), 16.dp)
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        TitleLine(link, snapshot, open, checks)
        MetaLine(link, snapshot)
      }
      Box(Modifier.size(24.dp).alpha(if (hovered || menuOpen) 1f else 0f)) {
        Tooltip({ Text("Actions for #${link.number}") }) {
          Box(
            Modifier
              .size(24.dp)
              .clip(ROW_SHAPE)
              .clickable { menuOpen = !menuOpen },
            contentAlignment = Alignment.Center,
          ) {
            Glyph("ellipsis", muted(), 14.dp)
          }
        }
      }
    }
    if (menuOpen) PullRequestLinkMenu(link, actions) { menuOpen = false }
  }
}

@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip
@Composable
private fun TitleLine(
  link: ThreadPullRequestLink,
  snapshot: ThreadPullRequestSnapshot?,
  open: Boolean,
  checks: String?,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Tooltip({ Text("${threadPullRequestSourceLabel(link.source)} · ${linkedAgo(link)}") }) {
      Text("#${link.number}", color = muted(), maxLines = 1)
    }
    Text(
      text = snapshot?.title ?: link.repository,
      modifier = Modifier.weight(1f, fill = false),
      color = rowText(),
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (open) {
      snapshot?.checksState?.let { state ->
        val label: String = pullRequestChecksStateLabel(state) ?: return@let
        Tooltip({ Text(if (checks == null) label else "$label\n$checks") }) {
          Glyph(pullRequestChecksStateGlyph(state), checksTone(state), 14.dp)
        }
      }
      snapshot?.reviewDecision?.let(::reviewDecisionPresentation)?.let { review ->
        Tooltip({ Text(review.label) }) { Glyph(review.glyph, reviewTone(review.glyph), 14.dp) }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip
@Composable
private fun MetaLine(link: ThreadPullRequestLink, snapshot: ThreadPullRequestSnapshot?) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    val additions: Long = snapshot?.additions ?: 0
    val deletions: Long = snapshot?.deletions ?: 0
    // `PullRequestDiffStat` shows nothing for +0 -0
    if (additions != 0L || deletions != 0L) {
      val mono = small().copy(fontFamily = FontFamily.Monospace)
      Text("+${formatDiffCount(additions)}", style = mono, color = DIFF_ADDITION)
      Text("-${formatDiffCount(deletions)}", style = mono, color = DIFF_DELETION)
    }
    val meta: String = if (snapshot == null) {
      "${link.host}/${link.repository}"
    } else {
      listOfNotNull(
        snapshot.author?.login,
        link.repository,
        "${snapshot.headBranch} → ${snapshot.baseBranch}",
      ).joinToString(" · ")
    }
    Text(
      text = meta,
      style = small(),
      color = muted(),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.widthIn(min = 0.dp),
    )
  }
}

/** The row's menu: Open, Open diff, Copy link, then Unlink (Dismiss for a stack's layer). */
@Composable
private fun PullRequestLinkMenu(
  link: ThreadPullRequestLink,
  actions: ThreadPullRequestActions,
  close: () -> Unit,
) {
  PopupMenu(
    onDismissRequest = {
      close()
      return@PopupMenu true
    },
    horizontalAlignment = Alignment.End,
  ) {
    fun item(glyph: String, label: String, run: (ThreadPullRequestLink) -> Unit) {
      selectableItem(selected = false, onClick = {
        close()
        run(link)
      }) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Glyph(glyph, muted(), 16.dp)
          Text(label)
        }
      }
    }
    item("square-arrow-out-up-right", "Open", actions.onOpen)
    item("file-diff", "Open diff", actions.onOpenDiff)
    item("link", "Copy link", actions.onCopyLink)
    separator()
    val unlink: String = if (link.source == "stack") "Dismiss from thread" else "Unlink from thread"
    item("unlink", unlink, actions.onUnlink)
  }
}

/** The shared hover row: 32dp at least, the section's corners and fill. */
@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip
@Composable
private fun PullRequestRowSurface(
  onClick: () -> Unit,
  enabled: Boolean = true,
  tooltip: String? = null,
  modifier: Modifier = Modifier,
  content: @Composable RowScope.() -> Unit,
) {
  val interactions: MutableInteractionSource = remember { MutableInteractionSource() }
  val hovered: Boolean by interactions.collectIsHoveredAsState()
  val row: @Composable () -> Unit = {
    Row(
      modifier = modifier
        .fillMaxWidth()
        .height(32.dp)
        .clip(ROW_SHAPE)
        .background(if (hovered && enabled) hoverFill() else Color.Transparent)
        .hoverable(interactions, enabled)
        .clickable(
          interactionSource = interactions,
          indication = null,
          enabled = enabled,
          onClick = onClick,
        )
        .padding(horizontal = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      content = content,
    )
  }
  if (tooltip == null) row() else Tooltip({ Text(tooltip) }, content = row)
}

/** `RelativeTime` for when the link landed, "linked 5m ago". */
private fun linkedAgo(link: ThreadPullRequestLink): String {
  val then: Instant = runCatching { Instant.parse(link.linkedAt) }.getOrNull() ?: return "linked"
  val ago: String = relativeTime(then, Instant.now())
  return if (ago == "just now") "linked just now" else "linked $ago ago"
}

/** `CHECKS_STATE_PRESENTATION[state].toneClassName`. */
@Composable
private fun checksTone(state: String): Color {
  val dark: Boolean = JewelTheme.isDark
  return when (state) {
    "passing" -> if (dark) Color(0xFF6EE7B7) else Color(0xFF059669)
    "failing" -> JewelTheme.globalColors.text.error
    else -> if (dark) Color(0xFFFBBF24) else Color(0xFFD97706)
  }
}

/** `reviewDecisionPresentation(decision).toneClassName`, by its glyph. */
@Composable
private fun reviewTone(glyph: String): Color {
  val dark: Boolean = JewelTheme.isDark
  return when (glyph) {
    "user-check" -> if (dark) Color(0xFF6EE7B7) else Color(0xFF059669)
    "user-round-x" -> if (dark) Color(0xFFFBBF24) else Color(0xFFD97706)
    else -> muted()
  }
}
