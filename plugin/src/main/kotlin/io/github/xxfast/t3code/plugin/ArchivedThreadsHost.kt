package io.github.xxfast.t3code.plugin

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.ui.awt.RelativePoint
import io.github.xxfast.t3code.plugin.actions.DELETE_WARNING
import io.github.xxfast.t3code.plugin.actions.ThreadTarget
import io.github.xxfast.t3code.plugin.actions.ThreadUndos
import io.github.xxfast.t3code.plugin.actions.UndoKind
import io.github.xxfast.t3code.plugin.actions.confirm
import io.github.xxfast.t3code.plugin.actions.delete
import io.github.xxfast.t3code.plugin.actions.deletePrompt
import io.github.xxfast.t3code.plugin.actions.unarchiveCommand
import io.github.xxfast.t3code.plugin.ide.T3Opener
import io.github.xxfast.t3code.plugin.ide.notify
import io.github.xxfast.t3code.plugin.settings.T3Settings
import io.github.xxfast.t3code.plugin.ui.ArchivedThreadActions
import io.github.xxfast.t3code.plugin.ui.ArchivedThreads
import io.github.xxfast.t3code.plugin.ui.ArchivedThreadsLoad
import io.github.xxfast.t3code.plugin.ui.DELETE
import io.github.xxfast.t3code.plugin.ui.UNARCHIVE
import io.github.xxfast.t3code.plugin.ui.operateBlockReason
import io.github.xxfast.t3code.protocol.ConnectionState
import io.github.xxfast.t3code.protocol.T3Client
import io.github.xxfast.t3code.protocol.Thread
import io.github.xxfast.t3code.protocol.archived
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import io.github.xxfast.t3code.protocol.Project as T3Project

private val LOG: Logger = Logger.getInstance("io.github.xxfast.t3code.plugin.ArchivedThreadsHost")

/**
 * The "Archived" tab wired to the client. `subscribeShell` never sends archives, so this asks
 * `orchestration.getArchivedShellSnapshot` while connected, again after every Unarchive or
 * Delete as upstream's panel does, whenever this session archives or unarchives a thread
 * (upstream's thread actions call `refreshArchivedThreadsForEnvironment`), and on Refresh. The
 * last snapshot stays up while the next one loads.
 */
@Composable
fun ArchivedThreadsContent(project: Project) {
  val client: T3Client = T3.get().client
  val connection: ConnectionState by client.connection.collectAsState()
  val connected: Boolean = connection is ConnectionState.Connected
  val projects: List<T3Project> by client.projects.collectAsState()
  val threads: List<Thread> by client.threads.collectAsState()
  val favicons: Map<String, ImageBitmap> by ProjectIcons.get().favicons.collectAsState()
  val archivedIds: Set<String> =
    remember(threads) { threads.filter { it.archived }.map { it.id }.toSet() }
  var refreshes: Int by remember { mutableIntStateOf(0) }
  var load: ArchivedThreadsLoad by remember { mutableStateOf(ArchivedThreadsLoad()) }
  LaunchedEffect(client, connected, archivedIds, refreshes) {
    if (!connected) return@LaunchedEffect
    load = load.copy(loading = true)
    load = try {
      val snapshot = client.archivedShellSnapshot()
      ProjectIcons.get().ensure(snapshot.projects)
      ArchivedThreadsLoad(snapshot, loading = false)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      LOG.info("orchestration.getArchivedShellSnapshot failed", e)
      load.copy(loading = false, error = e.message ?: e.javaClass.simpleName)
    }
  }
  val query: TextFieldState = rememberTextFieldState()
  val blocked: String? = operateBlockReason(connection)
  var busy: Set<String> by remember { mutableStateOf(emptySet()) }
  val scope: CoroutineScope = rememberCoroutineScope()

  // `handleThreadAction`: one call per thread at a time, a refresh after, a failure as a balloon
  fun act(thread: Thread, failure: String, call: suspend () -> Unit) {
    if (thread.id in busy || blocked != null) return
    busy = busy + thread.id
    scope.launch {
      try {
        call()
        refreshes++
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        LOG.info(failure, e)
        notify(project, e.message ?: e.javaClass.simpleName, NotificationType.ERROR, failure)
      } finally {
        busy = busy - thread.id
      }
    }
  }

  // `unarchiveThread`, as ArchiveThreadAction does for an archived row
  val unarchive: (Thread) -> Unit = { thread ->
    act(thread, "Failed to unarchive thread") {
      ThreadUndos.getInstance(project).undo.invalidate(UndoKind.ARCHIVE, thread.id)
      client.dispatch(unarchiveCommand(thread, UUID.randomUUID().toString()))
    }
  }

  // `confirmAndDeleteThread`, DeleteThreadAction's path
  val delete: (Thread) -> Unit = { thread ->
    act(thread, "Failed to delete thread") {
      val asks: Boolean = T3Settings.get().confirmThreadDelete
      if (asks && !confirm(project, deletePrompt(thread), DELETE_WARNING, "Delete")) {
        return@act
      }
      ThreadTarget(project, client, thread, live = null).delete()
    }
  }

  ArchivedThreads(
    connected = connected,
    load = load,
    projects = projects,
    favicons = favicons,
    query = query,
    blocked = blocked,
    busy = busy,
    actions = ArchivedThreadActions(
      onOpen = { thread -> T3Opener.getInstance(project).openThread(thread.id) },
      onUnarchive = unarchive,
      onDelete = delete,
      onContextMenu = { thread, at ->
        if (blocked == null) showArchivedThreadMenu(project, thread, unarchive, delete, at)
      },
      onRefresh = { refreshes++ },
    ),
  )
}

/** `handleContextMenu`: Unarchive and Delete, the row buttons' two. */
private fun showArchivedThreadMenu(
  project: Project,
  thread: Thread,
  unarchive: (Thread) -> Unit,
  delete: (Thread) -> Unit,
  at: RelativePoint,
) {
  val group = DefaultActionGroup()
  group.add(DumbAwareAction.create(UNARCHIVE) { unarchive(thread) })
  group.add(DumbAwareAction.create(DELETE) { delete(thread) })
  JBPopupFactory.getInstance()
    .createActionGroupPopup(
      null,
      group,
      SimpleDataContext.getProjectContext(project),
      JBPopupFactory.ActionSelectionAid.SPEEDSEARCH,
      true,
    )
    .show(at)
}
