package io.github.xxfast.t3code.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.intellij.ide.BrowserUtil
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationNamesInfo
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.openapi.wm.ToolWindowManager
import com.intellij.ui.content.Content
import com.intellij.ui.content.ContentFactory
import io.github.xxfast.t3code.plugin.actions.OPEN_IN_IDE_ACTION
import io.github.xxfast.t3code.plugin.actions.ThreadDetailsItemsMenuItems
import io.github.xxfast.t3code.plugin.actions.belongsIn
import io.github.xxfast.t3code.plugin.actions.gitCwd
import io.github.xxfast.t3code.plugin.actions.interruptCommand
import io.github.xxfast.t3code.plugin.actions.openInIdeReason
import io.github.xxfast.t3code.plugin.actions.performThreadAction
import io.github.xxfast.t3code.plugin.actions.showThreadDetailsItemsMenu
import io.github.xxfast.t3code.plugin.actions.stopCommands
import io.github.xxfast.t3code.plugin.ide.T3Opener
import io.github.xxfast.t3code.plugin.ide.VcsStatuses
import io.github.xxfast.t3code.plugin.ide.ideRunConfigurations
import io.github.xxfast.t3code.plugin.ide.runIdeConfiguration
import io.github.xxfast.t3code.plugin.ide.localRoots
import io.github.xxfast.t3code.plugin.ide.notify
import io.github.xxfast.t3code.plugin.ide.runIdeAction
import io.github.xxfast.t3code.plugin.ide.showIdeChanges
import io.github.xxfast.t3code.plugin.ide.threadCwd
import io.github.xxfast.t3code.plugin.settings.T3Settings
import io.github.xxfast.t3code.plugin.terminal.TERMINAL_OPERATE
import io.github.xxfast.t3code.plugin.terminal.ThreadTerminals
import io.github.xxfast.t3code.plugin.ui.BranchSelectionTarget
import io.github.xxfast.t3code.plugin.ui.DraftThread
import io.github.xxfast.t3code.plugin.ui.EnvMode
import io.github.xxfast.t3code.plugin.ui.LOCAL_SERVER_STOP
import io.github.xxfast.t3code.plugin.ui.Hint
import io.github.xxfast.t3code.plugin.ui.LineageBusyAction
import io.github.xxfast.t3code.plugin.ui.LineageSubagent
import io.github.xxfast.t3code.plugin.ui.OpenInState
import io.github.xxfast.t3code.plugin.ui.IdeRunConfiguration
import io.github.xxfast.t3code.plugin.ui.PullRequestListLine
import io.github.xxfast.t3code.plugin.ui.RefPickerActions
import io.github.xxfast.t3code.plugin.ui.ResolvedPullRequestLink
import io.github.xxfast.t3code.plugin.ui.RunItem
import io.github.xxfast.t3code.plugin.ui.ScheduledTaskActions
import io.github.xxfast.t3code.plugin.ui.ScheduledTasksLoad
import io.github.xxfast.t3code.plugin.ui.THREAD_STOP
import io.github.xxfast.t3code.plugin.ui.ThreadAutomationsState
import io.github.xxfast.t3code.plugin.ui.ThreadDetails
import io.github.xxfast.t3code.plugin.ui.ThreadDetailsPanelActions
import io.github.xxfast.t3code.plugin.ui.ThreadDetailsPanelState
import io.github.xxfast.t3code.plugin.ui.ThreadDetailsVisibility
import io.github.xxfast.t3code.plugin.ui.ThreadIssueActions
import io.github.xxfast.t3code.plugin.ui.ThreadIssuesState
import io.github.xxfast.t3code.plugin.ui.ThreadLineage
import io.github.xxfast.t3code.plugin.ui.ThreadLineageActions
import io.github.xxfast.t3code.plugin.ui.ThreadPullRequestActions
import io.github.xxfast.t3code.plugin.ui.ThreadPullRequestKey
import io.github.xxfast.t3code.plugin.ui.ThreadPullRequestsState
import io.github.xxfast.t3code.plugin.ui.ThreadServersActions
import io.github.xxfast.t3code.plugin.ui.ThreadServersState
import io.github.xxfast.t3code.plugin.ui.VcsStatus
import io.github.xxfast.t3code.plugin.ui.WorkspaceControlState
import io.github.xxfast.t3code.plugin.ui.boundTasks
import io.github.xxfast.t3code.plugin.ui.buildMenuItems
import io.github.xxfast.t3code.plugin.ui.canChangeThreadBranch
import io.github.xxfast.t3code.plugin.ui.changesTotals
import io.github.xxfast.t3code.plugin.ui.deriveThreadLineage
import io.github.xxfast.t3code.plugin.ui.ideActionForGitAction
import io.github.xxfast.t3code.plugin.ui.pullRequestKey
import io.github.xxfast.t3code.plugin.ui.linkPullRequestCommand
import io.github.xxfast.t3code.plugin.ui.mergeBackCommand
import io.github.xxfast.t3code.plugin.ui.operateBlockReason
import io.github.xxfast.t3code.plugin.ui.pullRequestLinkProject
import io.github.xxfast.t3code.plugin.ui.pullRequestListLines
import io.github.xxfast.t3code.plugin.ui.resolveBranchSelectionTarget
import io.github.xxfast.t3code.plugin.ui.resolvePrimaryRunItem
import io.github.xxfast.t3code.plugin.ui.resolveQuickAction
import io.github.xxfast.t3code.plugin.ui.resolveThreadDetailsVisibility
import io.github.xxfast.t3code.plugin.ui.resolveThreadPullRequestChains
import io.github.xxfast.t3code.plugin.ui.serverKey
import io.github.xxfast.t3code.plugin.ui.subagentStopCommand
import io.github.xxfast.t3code.plugin.ui.summarizePullRequestChecks
import io.github.xxfast.t3code.plugin.ui.supports
import io.github.xxfast.t3code.plugin.ui.unlinkPullRequestCommand
import io.github.xxfast.t3code.plugin.ui.useThreadDiscoveredPorts
import io.github.xxfast.t3code.plugin.ui.workspaceControlState
import io.github.xxfast.t3code.protocol.ConnectionState
import io.github.xxfast.t3code.protocol.OrchestrationV2Command
import io.github.xxfast.t3code.protocol.Project as T3Project
import io.github.xxfast.t3code.protocol.ServerInfo
import io.github.xxfast.t3code.protocol.ServerSession
import io.github.xxfast.t3code.protocol.T3Client
import io.github.xxfast.t3code.protocol.Thread
import io.github.xxfast.t3code.protocol.ThreadView
import io.github.xxfast.t3code.protocol.generated.Command
import io.github.xxfast.t3code.protocol.generated.DiscoveredLocalServer
import io.github.xxfast.t3code.protocol.generated.DiscoveredLocalServerList
import io.github.xxfast.t3code.protocol.generated.PreviewStopLocalServerInput
import io.github.xxfast.t3code.protocol.generated.ProjectScript
import io.github.xxfast.t3code.protocol.generated.PullRequestRef
import io.github.xxfast.t3code.protocol.generated.ScheduledTask
import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestLink
import io.github.xxfast.t3code.protocol.generated.VcsRef
import io.github.xxfast.t3code.protocol.has
import io.github.xxfast.t3code.protocol.resolveProjectScripts
import java.awt.datatransfer.StringSelection
import java.nio.file.Path
import java.util.UUID
import kotlin.io.path.isDirectory
import javax.swing.JComponent
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.jetbrains.jewel.bridge.JewelComposePanel

private val LOG: Logger = Logger.getInstance(ThreadDetailsToolWindowFactory::class.java)

/** "T3 Thread Details": what's around the thread picked in T3 Sidebar. */
class ThreadDetailsToolWindowFactory : ToolWindowFactory, DumbAware {
  override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
    val client: T3Client = T3.get().client
    val selection: ThreadSelection = ThreadSelection.getInstance(project)
    val panel: JComponent = JewelComposePanel {
      when (val id: String? = selection.selected.collectAsState().value) {
        null -> Hint("Select a thread to see its details")
        else -> {
          // Keyed, so a new thread starts from a fresh state instead of the last one's view
          val load: ThreadLoad = key(id) {
            remember { client.threadLoad(id, DraftThreads.get().draft(id)) }
              .collectAsState(initial = ThreadLoad()).value
          }
          ThreadDetailsContent(project, id, load.view)
        }
      }
    }
    val content: Content = ContentFactory.getInstance().createContent(panel, null, false)
    toolWindow.contentManager.addContent(content)
    // Where IDE users look for what a tool window shows; the card's right click opens the same
    toolWindow.setAdditionalGearActions(ThreadDetailsItemsMenuItems())
  }
}

/** Selects [threadId] and brings T3 Thread Details up, where its linked pull requests are. */
fun showThreadDetails(project: Project, threadId: String) {
  ThreadSelection.getInstance(project).select(threadId)
  ToolWindowManager.getInstance(project).getToolWindow(THREAD_DETAILS_TOOL_WINDOW)?.activate(null)
}

private const val THREAD_DETAILS_TOOL_WINDOW: String = "T3 Thread Details"

/**
 * [ThreadDetails] wired to the IDE: the Workspace and Version Control sections from the shell
 * row, the thread view, the checkout's `subscribeVcsStatus` and this window's roots; the
 * Servers from [rememberThreadServers]; the Automations from `scheduledTasks.subscribe`; the
 * Lineage from the shell list and the thread's projection, its actions dispatched as upstream's
 * `ThreadRelationshipsPanel` does, one at a time.
 */
@Composable
private fun ThreadDetailsContent(project: Project, threadId: String, view: ThreadView?) {
  val client: T3Client = T3.get().client
  val controller: ChatController = ChatController.getInstance(project)
  val threads: List<Thread> by client.threads.collectAsState()
  val projects: List<T3Project> by client.projects.collectAsState()
  val connection: ConnectionState by client.connection.collectAsState()
  val connected: Boolean = connection is ConnectionState.Connected
  // The catalog names the machine; the ChatView loads it too, which is fine, it answers once
  LaunchedEffect(connected) { if (connected) controller.loadCatalog() }
  val catalog: ServerInfo? by controller.catalog.collectAsState()
  val lineage: ThreadLineage? = remember(threadId, view, threads, catalog) {
    deriveThreadLineage(threadId, view, threads, catalog?.providers.orEmpty())
  }
  var busyAction: LineageBusyAction? by remember(threadId) { mutableStateOf(null) }
  var stoppingId: String? by remember(threadId) { mutableStateOf(null) }
  val scope: CoroutineScope = rememberCoroutineScope()
  val opener: T3Opener = T3Opener.getInstance(project)
  val items: Map<String, Boolean> by T3Settings.get().threadDetailsItemsFlow.collectAsState()
  val visible: ThreadDetailsVisibility = remember(items) { resolveThreadDetailsVisibility(items) }
  val (panel: ThreadDetailsPanelState?, panelActions: ThreadDetailsPanelActions) =
    rememberThreadDetailsPanel(project, threadId, view, connection, catalog, projects, threads)
  val (servers: ThreadServersState, serverActions: ThreadServersActions) =
    rememberThreadServers(project, threadId, connection, catalog)
  // Upstream leaves Automations out of a draft's details, `!props.draftId`
  val drafts: Map<String, DraftThread> by DraftThreads.get().drafts.collectAsState()
  val scheduled: ScheduledTasksLoad = rememberScheduledTasks(client, connected)
  var busyTaskId: String? by remember(threadId) { mutableStateOf(null) }
  val automations: ThreadAutomationsState? = if (threadId in drafts) null else {
    ThreadAutomationsState(
      tasks = boundTasks(scheduled.tasks.orEmpty(), threadId),
      error = scheduled.error,
      blocked = operateBlockReason(connection),
      busyTaskId = busyTaskId,
    )
  }
  val editor: (() -> Unit)? = remember(project) { scheduledTasksEditor(project) }
  // `toggleEnabled` and `runNow`: one call at a time, none without the operate scope
  fun act(task: ScheduledTask, title: String, call: suspend () -> Unit) {
    if (busyTaskId != null || operateBlockReason(connection) != null) return
    busyTaskId = task.id
    scope.launchTaskCall(project, title, call) { busyTaskId = null }
  }

  ThreadDetails(
    threadId = threadId,
    panel = panel,
    panelActions = panelActions,
    servers = servers,
    serverActions = serverActions,
    lineage = lineage,
    busyAction = busyAction,
    stoppingId = stoppingId,
    enabled = operateBlockReason(connection) == null,
    visible = visible,
    onItemsMenu = ::showThreadDetailsItemsMenu,
    automations = automations,
    automationActions = ScheduledTaskActions(
      onRunNow = { task ->
        act(task, "Could not run automation") { client.runScheduledTask(task.id) }
      },
      onEnabledChange = { task, enabled ->
        act(task, "Could not update automation") {
          client.setScheduledTaskEnabled(task.id, enabled)
        }
      },
    ),
    onManageAutomations = editor,
    actions = ThreadLineageActions(
      onOpenThread = opener::openThread,
      // `merge`: on success the merge target opens
      onMerge = onMerge@{
        val target: String = lineage?.mergeTargetThreadId ?: return@onMerge
        val runId: String = lineage.mergeBackRunId ?: return@onMerge
        if (busyAction != null) return@onMerge
        busyAction = LineageBusyAction.Merge
        scope.launch {
          val merged: Boolean = reporting(project, "Could not merge back") {
            client.dispatch(mergeBackCommand(threadId, target, runId, commandId()))
          }
          busyAction = null
          if (merged) opener.openThread(target)
        }
      },
      // `detach`: upstream's `stopThreadSession`
      onDetach = onDetach@{
        val current: ThreadView = view ?: return@onDetach
        if (lineage?.canDetach != true || busyAction != null) return@onDetach
        busyAction = LineageBusyAction.Detach
        scope.launch {
          reporting(project, "Could not disconnect agent session") {
            stopCommands(current, commandId()).forEach { command -> client.dispatch(command) }
          }
          busyAction = null
        }
      },
      // `stopSubagent`
      onStop = onStop@{ row ->
        val agent: LineageSubagent = row.agent ?: return@onStop
        if (stoppingId != null) return@onStop
        stoppingId = row.threadId
        scope.launch {
          reporting(project, "Could not stop subagent") {
            stopSubagentCommand(client, agent, row.threadId, catalog)
              ?.let { command -> client.dispatch(command) }
          }
          stoppingId = null
        }
      },
    ),
  )
}

/**
 * The Servers section for [threadId], as `ThreadServersPanel` resolves it: the machine's
 * `subscribeDiscoveredLocalServers` list through [useThreadDiscoveredPorts], opening a row in
 * the system browser and stopping one with `preview.stopLocalServer`, one at a time. A loopback
 * URL from a server on another machine doesn't reach this one (upstream's
 * `resolveDiscoveredServerUrl` tunnels it, the plugin doesn't), so those rows stay disabled.
 */
@Composable
private fun rememberThreadServers(
  project: Project,
  threadId: String,
  connection: ConnectionState,
  catalog: ServerInfo?,
): Pair<ThreadServersState, ThreadServersActions> {
  val client: T3Client = T3.get().client
  val session: ServerSession? = (connection as? ConnectionState.Connected)?.session
  val connected: Boolean = session != null
  // Subscribed per connection: a failed stream ends, and the next connection starts it over.
  // Pairing with another server reconnects too, which is when locality can change.
  val discovered: DiscoveredLocalServerList? by remember(client, connected) {
    if (!connected) return@remember flowOf(null)
    client.discoveredLocalServers()
      .catch<DiscoveredLocalServerList?> { e ->
        LOG.info("subscribeDiscoveredLocalServers failed", e)
        emit(null)
      }
  }.collectAsState(initial = null)
  var stoppingKey: String? by remember(threadId) { mutableStateOf(null) }
  val scope: CoroutineScope = rememberCoroutineScope()
  val serverIsLocal: Boolean = remember(connected) { T3.serverIsLocal() }
  // Stale once the socket drops, and the next scan answers soon after it's back
  val ports: List<DiscoveredLocalServer> = if (connected) discovered?.servers.orEmpty() else
    emptyList()
  val state = ThreadServersState(
    servers = useThreadDiscoveredPorts(ports, threadId),
    openReason = if (serverIsLocal) null else
      "The server is on another machine, so its localhost doesn't reach this one",
    canStop = session?.has(TERMINAL_OPERATE) == true,
    supportsStop = catalog.supports(LOCAL_SERVER_STOP),
    stoppingKey = stoppingKey,
  )
  val actions = ThreadServersActions(
    onOpen = { server -> if (serverIsLocal) BrowserUtil.browse(server.url) },
    onStop = onStop@{ server ->
      val pid: Long = server.pid ?: return@onStop
      if (stoppingKey != null) return@onStop
      stoppingKey = serverKey(server)
      scope.launch {
        reporting(project, "Could not stop server") {
          client.stopLocalServer(PreviewStopLocalServerInput(pid = pid, port = server.port))
        }
        stoppingKey = null
      }
    },
  )
  return state to actions
}

/**
 * What `stopSubagent` hands `interruptThreadTurn` (commands.ts:769): a native subagent stops on
 * its parent's run with `subagent.stop`; an app-owned one interrupts its child thread, with
 * `thread.stop` where the server takes it, else the child's active run. Null with nothing to stop.
 */
private suspend fun stopSubagentCommand(
  client: T3Client,
  agent: LineageSubagent,
  childThreadId: String,
  info: ServerInfo?,
): OrchestrationV2Command? = when {
  agent.origin == "provider_native" -> subagentStopCommand(agent, commandId())
  info.supports(THREAD_STOP) ->
    Command.ThreadStop(commandId = commandId(), threadId = childThreadId)
  else -> interruptCommand(client.thread(childThreadId).first(), commandId())
}

/** Runs [block], reporting a failure in an error balloon titled as upstream's toast. */
private suspend fun reporting(
  project: Project,
  title: String,
  block: suspend () -> Unit,
): Boolean = try {
  block()
  true
} catch (e: CancellationException) {
  throw e
} catch (e: Exception) {
  LOG.info(title, e)
  notify(project, e.message ?: e.javaClass.simpleName, NotificationType.ERROR, title)
  false
}

private fun commandId(): String = UUID.randomUUID().toString()

/**
 * The Workspace and Version Control sections' state and actions for [threadId], as
 * `ThreadDetailsPanelProps` are resolved in ChatView.tsx: the project row's scripts, `gitCwd`,
 * the checkout's status, the composer's workspace draft (shared with the ChatView through
 * [ChatController]), and what this IDE window can do with the checkout. Null before the shell
 * row is known.
 */
@Composable
private fun rememberThreadDetailsPanel(
  project: Project,
  threadId: String,
  view: ThreadView?,
  connection: ConnectionState,
  catalog: ServerInfo?,
  projects: List<T3Project>,
  threads: List<Thread>,
): Pair<ThreadDetailsPanelState?, ThreadDetailsPanelActions> {
  val client: T3Client = T3.get().client
  val controller: ChatController = ChatController.getInstance(project)
  val row: Thread? = view?.thread ?: threads.find { it.id == threadId }
  val t3Project: T3Project? = row?.let { r -> projects.find { it.id == r.projectId } }
  val outboxes: Map<String, PendingMessages> by controller.outboxes.collectAsState()
  val pending: PendingMessages = outboxes[threadId] ?: PendingMessages()
  val cwd: String? = threadCwd(row, projects)
  val statuses: StateFlow<VcsStatus?> =
    remember(cwd) { VcsStatuses.getInstance(project).status(cwd) }
  val vcs: VcsStatus? by statuses.collectAsState()
  val setup: WorktreeSetupState = rememberWorktreeSetup(view, pending, client)
  var refsQuery: String by remember(threadId) { mutableStateOf("") }
  val (refs: List<VcsRef>, refsStatus: String?) = rememberRefs(cwd, refsQuery, client)
  // `lastInvokedScriptByProjectId`, per project while the tool window lives
  var preferredScriptId: String? by remember(row?.projectId) { mutableStateOf(null) }
  val session: ServerSession? = (connection as? ConnectionState.Connected)?.session
  // What this window has open, read once per thread: content roots rarely change under us
  val roots: List<Path> = remember(project, threadId) {
    ReadAction.compute<List<Path>, RuntimeException> { localRoots(project) }
  }
  val serverIsLocal: Boolean = remember { T3.serverIsLocal() }
  val ideName: String = remember { ApplicationNamesInfo.getInstance().fullProductName }
  val scope: CoroutineScope = rememberCoroutineScope()
  // `pullRequests.checks` per linked pull request, asked once when its row is first hovered
  var checks: Map<ThreadPullRequestKey, String> by remember(threadId) {
    mutableStateOf(emptyMap())
  }
  val checksAsked: MutableSet<ThreadPullRequestKey> = remember(threadId) { mutableSetOf() }
  // `useThreadDetailsExpanded(threadRef, "issues")`, per thread while the tool window lives
  var issuesExpanded: Boolean by remember(threadId) { mutableStateOf(false) }
  val links: List<ThreadPullRequestLink>? = row?.pullRequests
  val lines: List<PullRequestListLine> =
    remember(links) { pullRequestListLines(resolveThreadPullRequestChains(links.orEmpty())) }

  val state: ThreadDetailsPanelState? = if (row == null || t3Project == null) {
    null
  } else {
    val workspace: WorkspaceControlState? = view?.let { current ->
      workspaceControlState(
        view = current,
        draft = pending.workspace,
        currentGitBranch = vcs?.local?.refName,
        isGitRepo = vcs?.local?.isRepo ?: true,
        preparingWorktree = setup.preparing,
        refs = refs,
        refsQuery = refsQuery,
        refsStatus = refsStatus,
        canChangeBranch = canChangeThreadBranch(session),
      )
    }
    // `resolveProjectScripts`: the settings decide, the row is one input; the row alone until
    // the catalog answers
    val scripts: List<ProjectScript> =
      catalog?.let { resolveProjectScripts(it.scriptSettings, t3Project) } ?: t3Project.scripts
    val cwdPath: Path? = gitCwd(row, projects)
    val inWindow: Boolean = cwdPath != null && serverIsLocal && belongsIn(cwdPath, roots)
    // This window's run configurations count as the checkout's scripts once it's open here
    val configurations: List<IdeRunConfiguration> =
      remember(threadId, inWindow) { if (inWindow) ideRunConfigurations(project) else emptyList() }
    val gitActionsReason: String? = when {
      !serverIsLocal -> "Server is on another machine"
      !inWindow -> "${cwd ?: "The checkout"} isn't open in this window"
      else -> null
    }
    ThreadDetailsPanelState(
      environmentLabel = catalog?.environmentLabel,
      machine = catalog?.machine ?: "server",
      // `workspacePath` in `RunContextSelector`: none while a new worktree is still a choice
      workspacePath =
        if (workspace?.envMode == EnvMode.WORKTREE && row.worktreePath == null) null else cwd,
      workspace = workspace,
      // `OpenInIdeAction` hides itself when the thread is already this window's
      openIn = if (inWindow) null else OpenInState(
        label = "Open in $ideName",
        reason = openInIdeReason(row, cwdPath, serverIsLocal, Path::isDirectory),
      ),
      scripts = scripts,
      runConfigurations = configurations,
      primaryRun = resolvePrimaryRunItem(scripts, preferredScriptId, configurations),
      runScriptsReason = if (session?.has(TERMINAL_OPERATE) == true) null else
        "Pair this client again with permission to run terminal commands.",
      gitCwd = cwd,
      isGitRepo = vcs?.local?.isRepo ?: true,
      vcs = vcs,
      quickAction = resolveQuickAction(
        status = vcs,
        isBusy = false,
        isDefaultRef = vcs?.local?.isDefaultRef ?: false,
        hasPrimaryRemote = vcs?.local?.hasPrimaryRemote ?: false,
      ),
      menuItems = buildMenuItems(vcs, isBusy = false, vcs?.local?.hasPrimaryRemote ?: false),
      gitActionsReason = gitActionsReason,
      changes = changesTotals(vcs),
      pullRequest = vcs?.remote?.pr,
      pullRequests = ThreadPullRequestsState(
        lines = lines,
        checks = checks,
        linkReason = operateBlockReason(connection),
      ),
      issues = ThreadIssuesState(row.issues.orEmpty(), issuesExpanded),
    )
  }

  val actions = ThreadDetailsPanelActions(
    // Composer-side until the first message, as the ChatView's own strip keeps them
    onEnvMode = { mode -> controller.draftWorkspace(threadId) { it.copy(envMode = mode) } },
    refPicker = RefPickerActions(
      onRefsQuery = { query -> refsQuery = query },
      onBaseBranch = { branch -> controller.draftWorkspace(threadId) { it.copy(branch = branch) } },
      onPickRef = onPickRef@{ ref ->
        val current: ThreadView = view ?: return@onPickRef
        val root: String = t3Project?.workspaceRoot ?: return@onPickRef
        val target: BranchSelectionTarget =
          resolveBranchSelectionTarget(root, current.thread.worktreePath, ref)
        controller.pickRef(threadId, cwd ?: root, ref, target)
      },
      onCreateRef = { name -> if (cwd != null) controller.createRef(threadId, cwd, name) },
      onStartFromOrigin = { on ->
        controller.draftWorkspace(threadId) { it.copy(startFromOrigin = on) }
      },
    ),
    onOpenInIde = {
      performThreadAction(project, threadId, OPEN_IN_IDE_ACTION, fromSidebar = false)
    },
    onRun = { item ->
      when (item) {
        is RunItem.Script -> {
          preferredScriptId = item.script.id
          ThreadTerminals.getInstance(project).run(threadId, item.script)
        }
        is RunItem.Configuration -> if (!runIdeConfiguration(project, item.configuration.id)) {
          notify(project, "Run configuration ${item.name} is gone", NotificationType.WARNING)
        }
      }
    },
    onGitAction = { action ->
      val actionId: String? = ideActionForGitAction(action)
      if (actionId == null || !runIdeAction(project, actionId)) {
        notify(project, "This IDE has no action for \"$action\"", NotificationType.WARNING)
      }
    },
    onOpenChanges = {
      if (!showIdeChanges(project)) {
        notify(project, "No Commit tool window in this IDE", NotificationType.WARNING)
      }
    },
    onOpenUrl = BrowserUtil::browse,
    issues = ThreadIssueActions(
      onOpen = { link -> BrowserUtil.browse(link.url) },
      onToggleExpanded = { issuesExpanded = !issuesExpanded },
    ),
    pullRequests = ThreadPullRequestActions(
      onOpen = { link -> BrowserUtil.browse(link.url) },
      onOpenDiff = { link ->
        view?.let { current -> T3Opener.getInstance(project).showPullRequestDiff(current, link) }
      },
      onCopyLink = { link ->
        CopyPasteManager.getInstance().setContents(StringSelection(link.url))
      },
      onUnlink = { link ->
        scope.launch {
          reporting(project, "Could not unlink the pull request") {
            client.dispatch(unlinkPullRequestCommand(threadId, link, commandId()))
          }
        }
      },
      onLoadChecks = onLoadChecks@{ link ->
        val key: ThreadPullRequestKey = link.pullRequestKey()
        val projectId: String = row?.projectId ?: return@onLoadChecks
        if (!checksAsked.add(key)) return@onLoadChecks
        scope.launch {
          val ref = PullRequestRef(
            projectId = projectId,
            host = link.host,
            repository = link.repository,
            number = link.number,
          )
          val summary: String = try {
            client.pullRequestChecks(ref)?.checks?.let(::summarizePullRequestChecks)
              ?: "No checks reported"
          } catch (e: CancellationException) {
            checksAsked.remove(key)
            throw e
          } catch (e: Exception) {
            LOG.info("pullRequests.checks failed for #${link.number}", e)
            checksAsked.remove(key)
            return@launch
          }
          checks = checks + (key to summary)
        }
      },
      // `LinkPullRequestDialog`, then `planThreadPullRequestMutation`'s link
      onLink = {
        val dialog = LinkPullRequestDialog(
          project,
          pullRequestLinkProject(t3Project?.repositoryIdentity),
        )
        val link: ResolvedPullRequestLink? = if (dialog.showAndGet()) dialog.link else null
        if (link != null) {
          scope.launch {
            reporting(project, "Could not link the pull request") {
              client.dispatch(linkPullRequestCommand(threadId, link, commandId()))
            }
          }
        }
      },
    ),
  )
  return state to actions
}
