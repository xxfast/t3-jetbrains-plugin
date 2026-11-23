package io.github.xxfast.t3code.plugin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import com.intellij.ide.DataManager
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.keymap.KeymapUtil
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.util.SystemInfo
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import io.github.xxfast.t3code.plugin.actions.T3DataKeys
import io.github.xxfast.t3code.plugin.ide.ProjectAwareness
import io.github.xxfast.t3code.plugin.ide.T3Opener
import io.github.xxfast.t3code.plugin.ide.ThreadVirtualFile
import io.github.xxfast.t3code.plugin.settings.T3Settings
import io.github.xxfast.t3code.plugin.ui.CommandPalette
import io.github.xxfast.t3code.plugin.ui.CommandPaletteActions
import io.github.xxfast.t3code.plugin.ui.CommandPaletteGroup
import io.github.xxfast.t3code.plugin.ui.CommandPaletteItem
import io.github.xxfast.t3code.plugin.ui.CommandPaletteView
import io.github.xxfast.t3code.plugin.ui.FIND_IN_THREAD_ACTION
import io.github.xxfast.t3code.plugin.ui.ProjectFilter
import io.github.xxfast.t3code.plugin.ui.STOP_THREAD_ACTION
import io.github.xxfast.t3code.plugin.ui.buildProjectSearchItems
import io.github.xxfast.t3code.plugin.ui.buildRootActionItems
import io.github.xxfast.t3code.plugin.ui.buildRootGroups
import io.github.xxfast.t3code.plugin.ui.buildSidebarProjectPickerEntries
import io.github.xxfast.t3code.plugin.ui.buildThreadActionItems
import io.github.xxfast.t3code.plugin.ui.latestOpenableThreadForProject
import io.github.xxfast.t3code.plugin.ui.newThreadInGroups
import io.github.xxfast.t3code.plugin.ui.recentThreadItems
import io.github.xxfast.t3code.plugin.ui.sortProjectsForSidebar
import io.github.xxfast.t3code.protocol.T3Client
import io.github.xxfast.t3code.protocol.Thread
import java.awt.Dimension
import java.net.URI
import java.time.Instant
import javax.swing.JComponent
import javax.swing.SwingUtilities
import org.jetbrains.jewel.bridge.JewelComposePanel
import io.github.xxfast.t3code.protocol.Project as T3Project

/** What the palette opens to, upstream's `CommandPaletteOpenIntent`. */
enum class CommandPaletteOpenIntent { Root, NewThreadIn }

/** "Open settings" goes to the plugin's own page, `applicationConfigurable`'s displayName. */
private const val SETTINGS_DISPLAY_NAME: String = "T3 Code"

private const val PLACE: String = "T3CommandPalette"

/**
 * Opens the "New thread in..." picker, the palette with that submenu pushed, so Back lands on
 * the root. [onPick] gets the T3 project's id, null for "No project", after the popup closes.
 */
fun showNewThreadIn(project: Project, onPick: (projectId: String?) -> Unit) {
  showCommandPalette(project, CommandPaletteOpenIntent.NewThreadIn, onPick)
}

/**
 * Opens the T3 command palette centred on [project]'s window (apps/web/src/components/
 * CommandPalette.tsx). [onNewThreadIn] runs a pick in "New thread in..."; by default it starts
 * the draft.
 */
fun showCommandPalette(
  project: Project,
  intent: CommandPaletteOpenIntent,
  onNewThreadIn: (projectId: String?) -> Unit = { projectId ->
    if (projectId != null) NewThread.getInstance(project).start(projectId)
  },
) {
  val client: T3Client = T3.get().client
  val icons: ProjectIcons = ProjectIcons.get()
  // The IDE's open project, matched to a T3 project, is upstream's contextual project
  val filter: ProjectFilter = ProjectAwareness.getInstance(project).filter.value
  val filterProjectId: String? = when (filter) {
    ProjectFilter.All -> null
    is ProjectFilter.Only -> filter.ids.singleOrNull()
  }
  val activeThreadId: String? = ThreadSelection.getInstance(project).selected.value
  // Upstream labels a remote environment by name; the plugin has one server, named by its host
  val locationLabel: String =
    if (T3.serverIsLocal()) "Local" else hostOf(T3Settings.get().serverUrl)
  // Find works on a thread's open tab, where its find bar is
  val findContext: DataContext? = activeThreadId?.let { threadEditor(project, it) }
    ?.let { DataManager.getInstance().getDataContext(it.component) }
  var popup: JBPopup? = null
  // Closes first, then runs, so a dialog or a new tab the action opens gets the focus
  fun close(then: () -> Unit = {}) {
    popup?.cancel()
    SwingUtilities.invokeLater(then)
  }
  val actions: CommandPaletteActions = PaletteActions(project, findContext)
  val panel: JComponent = JewelComposePanel {
    val projects by client.projects.collectAsState()
    val threads by client.threads.collectAsState()
    val connection by client.connection.collectAsState()
    val favicons by icons.favicons.collectAsState()
    LaunchedEffect(projects) { icons.ensure(projects) }
    val now: Instant = remember(threads) { Instant.now() }
    val activeThread: Thread? = threads.find { it.id == activeThreadId }
    val draftProjectId: String? =
      activeThreadId?.let { id -> DraftThreads.get().drafts.value[id]?.projectId }
    val contextualProjectId: String? = activeThread?.projectId ?: draftProjectId ?: filterProjectId
    val contextualProject: T3Project? = projects.find { it.id == contextualProjectId }
    val pickerProjects: List<T3Project> = buildSidebarProjectPickerEntries(
      sortProjectsForSidebar(projects, threads),
      contextualProject?.id,
    )
    val newThreadIn: List<CommandPaletteGroup> = newThreadInGroups(
      projects = projects,
      threads = threads,
      preferredProjectId = contextualProject?.id,
      locationLabel = locationLabel,
      runProject = onNewThreadIn,
    )
    val threadItems: List<CommandPaletteItem> = buildThreadActionItems(
      threads = threads,
      activeThreadId = activeThreadId,
      projectById = projects.associateBy { it.id },
      now = now,
    ) { thread -> T3Opener.getInstance(project).openThread(thread.id) }
    val rootGroups: List<CommandPaletteGroup> = buildRootGroups(
      actionItems = buildRootActionItems(
        projects = projects,
        contextualProject = contextualProject,
        activeThread = activeThread,
        canFind = findContext != null,
        connection = connection,
        newThreadInGroups = newThreadIn,
        actions = actions,
        now = now,
      ),
      recentThreadItems = recentThreadItems(threadItems, activeThreadId),
    )
    // `openProjectFromSearch`: the project's latest open thread, else a new one in it
    val projectSearchItems: List<CommandPaletteItem> =
      buildProjectSearchItems(pickerProjects, locationLabel) { target ->
        val latest: Thread? = latestOpenableThreadForProject(threads, target.id, Instant.now())
        if (latest != null) T3Opener.getInstance(project).openThread(latest.id)
        else NewThread.getInstance(project).start(target.id)
      }
    CommandPalette(
      rootGroups = rootGroups,
      projectSearchItems = projectSearchItems,
      threadSearchItems = threadItems,
      initialView = when (intent) {
        CommandPaletteOpenIntent.Root -> null
        CommandPaletteOpenIntent.NewThreadIn -> CommandPaletteView(newThreadIn)
      },
      projects = projects,
      favicons = favicons,
      isMac = SystemInfo.isMac,
      onRun = { item -> if (item.keepOpen) item.run() else close(item.run) },
      onClose = { popup?.cancel() },
      modifier = Modifier.fillMaxSize(),
    )
  }
  panel.preferredSize = Dimension(JBUI.scale(640), JBUI.scale(PALETTE_HEIGHT))
  // The wrapper isn't focusable; Swing focus has to land on the ComposePanel inside it for
  // Compose to see keys at all, else nothing works until a click inside. Found by type, since
  // the wrapper's own `composePanel` getter is internal Jewel API and fails `verifyPlugin`
  val focusable: JComponent = UIUtil.findComponentOfType(panel, ComposePanel::class.java) ?: panel
  popup = JBPopupFactory.getInstance()
    .createComponentPopupBuilder(panel, focusable)
    .setRequestFocus(true)
    .setFocusable(true)
    .setCancelOnClickOutside(true)
    .setCancelKeyEnabled(true)
    .setResizable(false)
    .setMovable(false)
    .createPopup()
  popup.showCenteredInCurrentWindow(project)
}

/**
 * A Swing popup doesn't follow its Compose content's size, so it takes the most the list may
 * use up front: 480, as upstream's `max-h-[min(28rem,70vh)]` list.
 */
private const val PALETTE_HEIGHT: Int = 480

/** The root actions, run by the IDE. Thread actions get the thread in their data context. */
private class PaletteActions(
  private val project: Project,
  private val findContext: DataContext?,
) : CommandPaletteActions {
  override fun newThread(projectId: String) = NewThread.getInstance(project).start(projectId)

  override fun findInThread(threadId: String) {
    val context: DataContext = findContext ?: return
    threadEditor(project, threadId)?.let { editor ->
      FileEditorManager.getInstance(project).openFile(editor.file, true)
    }
    invoke(FIND_IN_THREAD_ACTION, context)
  }

  override fun copy(actionId: String, threadId: String) = invoke(actionId, threadContext(threadId))

  override fun restartAgentSession(threadId: String) =
    invoke(STOP_THREAD_ACTION, threadContext(threadId))

  override fun addProject() = addProject(project)

  override fun openSettings() =
    ShowSettingsUtil.getInstance().showSettingsDialog(project, SETTINGS_DISPLAY_NAME)

  override fun projectSettings(projectId: String) = invoke(
    PROJECT_SETTINGS_ACTION,
    SimpleDataContext.builder()
      .add(CommonDataKeys.PROJECT, project)
      .add(T3DataKeys.PROJECT_ID, projectId)
      .build(),
  )

  override fun shortcut(actionId: String): String? =
    KeymapUtil.getFirstKeyboardShortcutText(actionId).takeIf { it.isNotEmpty() }

  private fun threadContext(threadId: String): DataContext = SimpleDataContext.builder()
    .add(CommonDataKeys.PROJECT, project)
    .add(T3DataKeys.THREAD_ID, threadId)
    .build()

  private fun invoke(actionId: String, context: DataContext) {
    val action: AnAction = ActionManager.getInstance().getAction(actionId) ?: return
    ActionUtil.invokeAction(action, context, PLACE, null, null)
  }

  private companion object {
    const val PROJECT_SETTINGS_ACTION: String = "T3Code.ProjectSettings"
  }
}

/** The open editor tab of [threadId], if it has one. */
private fun threadEditor(project: Project, threadId: String): FileEditor? =
  FileEditorManager.getInstance(project).allEditors
    .firstOrNull { (it.file as? ThreadVirtualFile)?.threadId == threadId }

private fun hostOf(url: String): String = runCatching { URI(url).host }.getOrNull() ?: url
