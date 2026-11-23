package io.github.xxfast.t3code.plugin.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.intellij.ui.awt.RelativePoint
import io.github.xxfast.t3code.protocol.ArchivedShellSnapshot
import io.github.xxfast.t3code.protocol.Project
import io.github.xxfast.t3code.protocol.Thread
import java.awt.event.MouseEvent
import java.time.Instant
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.Icon
import org.jetbrains.jewel.ui.component.IconActionButton
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.component.TextField
import org.jetbrains.jewel.ui.component.VerticallyScrollableContainer
import org.jetbrains.jewel.ui.icons.AllIconsKeys

/**
 * What `orchestration.getArchivedShellSnapshot` gave: the last [snapshot] (kept while a refresh
 * is out), [loading] while one is, [error] when the last one failed.
 */
data class ArchivedThreadsLoad(
  val snapshot: ArchivedShellSnapshot? = null,
  val loading: Boolean = true,
  val error: String? = null,
)

/** What an archived row can do, each wired by the host. */
class ArchivedThreadActions(
  val onOpen: (Thread) -> Unit = {},
  val onUnarchive: (Thread) -> Unit = {},
  val onDelete: (Thread) -> Unit = {},
  val onContextMenu: (Thread, RelativePoint) -> Unit = { _, _ -> },
  val onRefresh: () -> Unit = {},
)

/**
 * The "Archived" tab in T3 Sidebar, upstream's `ArchivedThreadsPanel`
 * (apps/web/src/components/settings/ArchivedThreadsPanel.tsx): a section per project with a row
 * per archived thread, Unarchive and Delete on each. The search field and the refresh button
 * are ours. [blocked] is why nothing can change, null when it can. [busy] are the threads with a
 * call out, upstream's `pendingKeys`.
 */
@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip sits on Compose's TooltipArea
@Composable
fun ArchivedThreads(
  connected: Boolean,
  load: ArchivedThreadsLoad,
  projects: List<Project>,
  favicons: Map<String, ImageBitmap>,
  query: TextFieldState,
  blocked: String?,
  busy: Set<String>,
  actions: ArchivedThreadActions,
) {
  val now: Instant = rememberNow(60_000).value
  val text: String = query.text.toString()
  val snapshot: ArchivedShellSnapshot? = load.snapshot
  val groups: List<ArchivedThreadGroup> = remember(snapshot, projects, text, now) {
    snapshot?.let { archivedThreadGroups(it, projects, text, now) }.orEmpty()
  }
  Column(Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TextField(
        state = query,
        modifier = Modifier.weight(1f),
        placeholder = { Text("Search archived threads...") },
        leadingIcon = {
          Icon(AllIconsKeys.Actions.Search, contentDescription = null, Modifier.padding(end = 6.dp))
        },
      )
      IconActionButton(
        key = AllIconsKeys.Actions.Refresh,
        contentDescription = "Refresh archived threads",
        onClick = actions.onRefresh,
        enabled = connected && !load.loading,
        tooltip = { Text("Refresh") },
      )
    }
    VerticallyScrollableContainer(
      scrollState = rememberScrollState(),
      modifier = Modifier.fillMaxSize(),
    ) {
      Column(Modifier.fillMaxWidth().padding(8.dp)) {
        when {
          !connected -> StateRow(
            title = "Server disconnected",
            description = "Reconnect to view its archived threads.",
          )

          groups.isNotEmpty() -> groups.forEach { group ->
            key(group.key) {
              GroupHeader(group, favicons[group.project.id])
              group.threads.forEach { row ->
                key(row.thread.id) {
                  ArchivedThreadRowView(row, blocked, row.thread.id in busy, actions)
                }
              }
            }
          }

          // Upstream's empty section: loading, then the error, then nothing archived
          load.loading -> StateRow("Loading archived threads", "Checking the server.")
          load.error != null -> StateRow("Could not load archived threads", load.error)
          snapshot?.threads?.isNotEmpty() == true && text.isNotBlank() ->
            StateRow("No matching archived threads")

          else -> StateRow("No archived threads", "Archived threads will appear here.")
        }
      }
    }
  }
}

/** Upstream's `SettingsSection` title: the project's favicon and the group's title. */
@Composable
private fun GroupHeader(group: ArchivedThreadGroup, favicon: ImageBitmap?) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    ProjectIcon(group.project, favicon)
    Text(
      text = group.title,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/** Upstream's `SettingsRow` with only a title and a description. */
@Composable
private fun StateRow(title: String, description: String? = null) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Glyph("archive", muted(), 14.dp)
    Column {
      Text(title, fontWeight = FontWeight.Medium)
      description?.let { Text(it, style = small(), color = muted()) }
    }
  }
}

/**
 * One archived thread: the title over "Archived 3d ago · Created 5d ago", then Unarchive and
 * Delete. A click opens it, a right click shows the same two in a menu. The buttons are off
 * while [busy] or [blocked], with [blocked] as the hint.
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ArchivedThreadRowView(
  row: ArchivedThreadRow,
  blocked: String?,
  busy: Boolean,
  actions: ArchivedThreadActions,
) {
  val thread: Thread = row.thread
  val interactions: MutableInteractionSource = remember { MutableInteractionSource() }
  val hovered: Boolean by interactions.collectIsHoveredAsState()
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(6.dp))
      .background(if (hovered) subtle(0.08f) else Color.Transparent)
      .hoverable(interactions)
      .onPointerEvent(PointerEventType.Press) { event ->
        val mouse: MouseEvent = event.awtEventOrNull ?: return@onPointerEvent
        if (!event.buttons.isSecondaryPressed || busy) return@onPointerEvent
        event.changes.forEach { it.consume() }
        actions.onContextMenu(thread, RelativePoint(mouse))
      }
      .clickable(interactionSource = interactions, indication = null) { actions.onOpen(thread) }
      .padding(horizontal = 8.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        text = thread.title,
        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.85f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = row.description,
        style = small(),
        color = muted(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    val enabled: Boolean = blocked == null && !busy
    IconActionButton(
      key = AllIconsKeys.Actions.Rollback,
      contentDescription = "Unarchive ${thread.title}",
      onClick = { actions.onUnarchive(thread) },
      enabled = enabled,
      tooltip = { Text(blocked ?: UNARCHIVE) },
      modifier = Modifier.size(24.dp),
    )
    IconActionButton(
      key = AllIconsKeys.General.Delete,
      contentDescription = "Delete ${thread.title}",
      onClick = { actions.onDelete(thread) },
      enabled = enabled,
      tooltip = { Text(blocked ?: DELETE) },
      modifier = Modifier.size(24.dp),
    )
  }
}

/** `ARCHIVE_ACTIONS`' labels. */
const val UNARCHIVE: String = "Unarchive"
const val DELETE: String = "Delete"
