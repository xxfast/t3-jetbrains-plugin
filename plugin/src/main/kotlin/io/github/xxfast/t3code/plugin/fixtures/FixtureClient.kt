package io.github.xxfast.t3code.plugin.fixtures

import com.intellij.openapi.diagnostic.Logger
import io.github.xxfast.t3code.plugin.ui.PULL_REQUESTS
import io.github.xxfast.t3code.plugin.ui.THREAD_ACTIVE_REORDER
import io.github.xxfast.t3code.plugin.ui.THREAD_AUTO_SETTLE_OPT_OUT
import io.github.xxfast.t3code.plugin.ui.THREAD_PINNING
import io.github.xxfast.t3code.plugin.ui.THREAD_PIN_REORDER
import io.github.xxfast.t3code.plugin.ui.THREAD_SETTLEMENT
import io.github.xxfast.t3code.plugin.ui.THREAD_SNOOZE
import io.github.xxfast.t3code.plugin.ui.THREAD_TITLE_REGENERATION
import io.github.xxfast.t3code.plugin.ui.instance
import io.github.xxfast.t3code.plugin.ui.serverKey
import io.github.xxfast.t3code.protocol.ArchivedShellSnapshot
import io.github.xxfast.t3code.protocol.archived
import io.github.xxfast.t3code.protocol.ConnectionState
import io.github.xxfast.t3code.protocol.ConversationMessage
import io.github.xxfast.t3code.protocol.DEFAULT_SNOOZE_PRESETS
import io.github.xxfast.t3code.protocol.PlanArtifact
import io.github.xxfast.t3code.protocol.generated.PlanArtifact as GenPlanArtifact
import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestLink
import io.github.xxfast.t3code.protocol.generated.TurnItem as GenTurnItem
import io.github.xxfast.t3code.protocol.FileContents
import io.github.xxfast.t3code.protocol.OrchestrationV2Command
import io.github.xxfast.t3code.protocol.Project
import io.github.xxfast.t3code.protocol.ProjectRecord
import io.github.xxfast.t3code.protocol.ProviderSession
import io.github.xxfast.t3code.protocol.Run
import io.github.xxfast.t3code.protocol.RuntimeRequest
import io.github.xxfast.t3code.protocol.ProjectRuntimeSettings
import io.github.xxfast.t3code.protocol.ProjectScriptSettings
import io.github.xxfast.t3code.protocol.ServerInfo
import io.github.xxfast.t3code.protocol.ServerSession
import io.github.xxfast.t3code.protocol.T3Client
import io.github.xxfast.t3code.protocol.T3Exception
import io.github.xxfast.t3code.protocol.previewStopLocalServerErrorMessage
import io.github.xxfast.t3code.protocol.generated.DiscoveredLocalServerList
import io.github.xxfast.t3code.protocol.generated.PreviewStopLocalServerInput
import io.github.xxfast.t3code.protocol.T3Json
import io.github.xxfast.t3code.protocol.Thread
import io.github.xxfast.t3code.protocol.ThreadView
import io.github.xxfast.t3code.protocol.generated.AppThreadLineage
import io.github.xxfast.t3code.protocol.generated.AttachmentCreateUploadUrlInput
import io.github.xxfast.t3code.protocol.generated.AttachmentCreateUploadUrlResult
import io.github.xxfast.t3code.protocol.generated.BooleanProviderOptionDescriptor
import io.github.xxfast.t3code.protocol.generated.ChatFileAttachment
import io.github.xxfast.t3code.protocol.generated.ChatImageAttachment
import io.github.xxfast.t3code.protocol.generated.Command
import io.github.xxfast.t3code.protocol.generated.DeviceDetail
import io.github.xxfast.t3code.protocol.generated.DeviceDetailInput
import io.github.xxfast.t3code.protocol.generated.DeviceListInput
import io.github.xxfast.t3code.protocol.generated.DeviceServiceState
import io.github.xxfast.t3code.protocol.generated.LatestVisibleMessageSummary
import io.github.xxfast.t3code.protocol.generated.LimitRecovery
import io.github.xxfast.t3code.protocol.generated.LimitRecoveryUpdate
import io.github.xxfast.t3code.protocol.generated.McpAppCallToolInput
import io.github.xxfast.t3code.protocol.generated.McpAppCallToolResult
import io.github.xxfast.t3code.protocol.generated.McpAppReadResourceInput
import io.github.xxfast.t3code.protocol.generated.McpAppReadResourceResult
import io.github.xxfast.t3code.protocol.generated.McpAppToolInfo
import io.github.xxfast.t3code.protocol.generated.McpAppToolInfoInput
import io.github.xxfast.t3code.protocol.generated.McpAppUpdateModelContextInput
import io.github.xxfast.t3code.protocol.generated.ModelCapabilities
import io.github.xxfast.t3code.protocol.generated.ModelSelection
import io.github.xxfast.t3code.protocol.generated.PersistChatAttachmentsInput
import io.github.xxfast.t3code.protocol.generated.PersistChatAttachmentsResult
import io.github.xxfast.t3code.protocol.generated.ProjectMutation
import io.github.xxfast.t3code.protocol.generated.PreviewListResult
import io.github.xxfast.t3code.protocol.generated.ProjectSearchEntriesInput
import io.github.xxfast.t3code.protocol.generated.ProjectScript
import io.github.xxfast.t3code.protocol.generated.ProjectSearchEntriesResult
import io.github.xxfast.t3code.protocol.generated.PullRequestChecks
import io.github.xxfast.t3code.protocol.generated.PullRequestDetail
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffFileContentsInput
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffFileContentsResult
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffInput
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffResult
import io.github.xxfast.t3code.protocol.generated.PullRequestListEntry
import io.github.xxfast.t3code.protocol.generated.PullRequestListInput
import io.github.xxfast.t3code.protocol.generated.PullRequestListResult
import io.github.xxfast.t3code.protocol.generated.PullRequestRef
import io.github.xxfast.t3code.protocol.generated.ScheduledTask
import io.github.xxfast.t3code.protocol.generated.ScheduledTaskSchedule
import io.github.xxfast.t3code.protocol.generated.ProviderOptionChoice
import io.github.xxfast.t3code.protocol.generated.SecretRequestAnswerInput
import io.github.xxfast.t3code.protocol.generated.SelectProviderOptionDescriptor
import io.github.xxfast.t3code.protocol.generated.ServerProvider
import io.github.xxfast.t3code.protocol.generated.ServerProviderAuth
import io.github.xxfast.t3code.protocol.generated.ServerProviderModel
import io.github.xxfast.t3code.protocol.generated.ServerProviderSlashCommand
import io.github.xxfast.t3code.protocol.generated.ServerProviderUsageLimits
import io.github.xxfast.t3code.protocol.generated.ServerProviderWorkspaceSnapshot
import io.github.xxfast.t3code.protocol.generated.TerminalAttachInput
import io.github.xxfast.t3code.protocol.generated.TerminalAttachStreamEvent
import io.github.xxfast.t3code.protocol.generated.TerminalMetadataStreamEvent
import io.github.xxfast.t3code.protocol.generated.TerminalSessionSnapshot
import io.github.xxfast.t3code.protocol.generated.ThreadLaunchInput
import io.github.xxfast.t3code.protocol.generated.SearchThreadsInput
import io.github.xxfast.t3code.protocol.generated.SearchThreadsResult
import io.github.xxfast.t3code.protocol.generated.ThreadLaunchResult
import io.github.xxfast.t3code.protocol.generated.ThreadLaunchWorkspaceStrategy
import io.github.xxfast.t3code.protocol.generated.ThreadProjection
import io.github.xxfast.t3code.protocol.generated.VcsListRefsInput
import io.github.xxfast.t3code.protocol.generated.VcsListRefsResult
import io.github.xxfast.t3code.protocol.generated.VcsCreateRefInput
import io.github.xxfast.t3code.protocol.generated.VcsCreateRefResult
import io.github.xxfast.t3code.protocol.generated.VcsRef
import io.github.xxfast.t3code.protocol.generated.VcsSwitchRefInput
import io.github.xxfast.t3code.protocol.generated.VcsSwitchRefResult
import io.github.xxfast.t3code.protocol.generated.WorktreeSetupSnapshot
import io.github.xxfast.t3code.protocol.generated.ThreadTitleRegeneration
import io.github.xxfast.t3code.protocol.generated.TurnItem
import io.github.xxfast.t3code.protocol.generated.UserInputAttachmentAnswerPayload
import io.github.xxfast.t3code.protocol.generated.VcsStatusLocalResult
import io.github.xxfast.t3code.protocol.generated.VcsStatusRemoteResult
import io.github.xxfast.t3code.protocol.generated.VcsStatusStreamEvent
import io.github.xxfast.t3code.protocol.has
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.io.path.extension
import kotlin.io.path.getLastModifiedTime
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.readText
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * A [T3Client] that replays one scenario instead of talking to a server: every `*.json` in
 * [directory], merged by [Scenario.merge] in filename order. Polls the directory, so editing,
 * adding or removing a file updates whoever is collecting.
 *
 * [dispatch] never touches the files. It changes an in-memory [Overlay] that every flow reads
 * through, so the harness shows what a command does; the overlay resets when the directory
 * reloads.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FixtureClient(
  private val directory: Path,
  private val scope: CoroutineScope,
  private val pollInterval: Duration = 1.seconds,
) : T3Client {
  private val log: Logger = Logger.getInstance(FixtureClient::class.java)

  private val loaded: MutableStateFlow<Scenario?> = MutableStateFlow(null)
  private val overlay: MutableStateFlow<Overlay> = MutableStateFlow(Overlay())
  private val online: MutableStateFlow<Boolean> = MutableStateFlow(true)
  private var loadedStamp: List<Pair<String, Long>>? = null
  private val sequence: AtomicLong = AtomicLong(0)
  private val failedSecretRequests: MutableSet<String> = ConcurrentHashMap.newKeySet()

  /** Attachments minted by [createUploadUrl] and not deleted, by their number. */
  private val minted: MutableSet<String> = ConcurrentHashMap.newKeySet()

  /** What [upload] received, by attachment id, so a sent image shows in the timeline. */
  private val uploaded: ConcurrentHashMap<String, ByteArray> = ConcurrentHashMap()

  /** Workspace snapshots [refreshProviders] stamped, by provider instance then cwd. */
  private val refreshedSnapshots:
    ConcurrentHashMap<String, Map<String, ServerProviderWorkspaceSnapshot>> = ConcurrentHashMap()

  /** The fake assistant replies in flight, by thread id, so an interrupt can stop one. */
  private val replies: ConcurrentHashMap<String, Job> = ConcurrentHashMap()

  /** The scenario's `transitions` playing, restarted when the directory reloads. */
  private var transitions: Job? = null

  /** What [terminalWrite] echoes, by `threadId/terminalId`. */
  private val terminals: ConcurrentHashMap<String, MutableSharedFlow<TerminalAttachStreamEvent>> =
    ConcurrentHashMap()

  /** Each thread's worktree setup as `subscribeWorktreeSetup` would stream it, by thread id. */
  private val setups: ConcurrentHashMap<String, MutableStateFlow<WorktreeSetupSnapshot?>> =
    ConcurrentHashMap()

  /** The fake setups in flight, by thread id, so a cancel can stop one. */
  private val setupJobs: ConcurrentHashMap<String, Job> = ConcurrentHashMap()

  /** The fixture checkout's branch, what `vcs.switchRef` and `vcs.createRef` move. */
  private val currentRef: MutableStateFlow<String> = MutableStateFlow("fixture/phase-2")

  /** The refs the fixture checkout has, grown by `vcs.createRef`. */
  private val refs: MutableStateFlow<List<VcsRef>> = MutableStateFlow(FIXTURE_REFS)

  /** The scenario's `discoveredServers` that `preview.stopLocalServer` stopped, by `serverKey`. */
  private val stoppedServers: MutableStateFlow<Set<String>> = MutableStateFlow(emptySet())

  override val connection: StateFlow<ConnectionState> = combine(loaded, online) { scenario, on ->
    if (!on) ConnectionState.Disconnected else scenario?.connection ?: ConnectionState.Connecting
  }.stateIn(scope, SharingStarted.Eagerly, ConnectionState.Connecting)

  override val projects: StateFlow<List<Project>> = combine(loaded, overlay) { scenario, overlay ->
    overlay.projectsOver(scenario?.projects.orEmpty())
  }.stateIn(scope, SharingStarted.Eagerly, emptyList())

  override val threads: StateFlow<List<Thread>> = combine(loaded, overlay) { scenario, overlay ->
    val created: List<Thread> = overlay.created.mapNotNull { overlay.threads[it] }
    (scenario?.threads.orEmpty() + created).filter { it.id !in overlay.deleted }.map(overlay::row)
  }.stateIn(scope, SharingStarted.Eagerly, emptyList())

  init {
    scope.launch(Dispatchers.IO) {
      while (isActive) {
        poll()
        delay(pollInterval)
      }
    }
  }

  override fun thread(id: String): Flow<ThreadView> = combine(
    loaded.filterNotNull(),
    // A created thread's row only has to exist; its changes come through the overlay below
    overlay.map { it.threads[id]?.takeIf { _ -> id in it.created } }.distinctUntilChanged(),
  ) { scenario, created -> scenario to created }
    .flatMapLatest { (scenario, created) ->
      val thread: Thread? = scenario.threads.find { it.id == id } ?: created
      if (thread == null) emptyFlow()
      else combine(replay(thread, scenario), overlay) { base, overlay ->
        projectForWire(overlay.over(base))
      }
    }

  private fun replay(thread: Thread, scenario: Scenario): Flow<ThreadView> = flow {
    val entries: List<FixtureItem> = scenario.items[thread.id].orEmpty()
    val snapshot: Int = entries.indexOfFirst { it.after > 0 }.takeIf { it >= 0 } ?: entries.size
    val items: LinkedHashMap<String, TurnItem> = LinkedHashMap()
    entries.take(snapshot).forEach { items[it.item.id] = it.item }
    fun view() = ThreadView(
      thread = thread,
      runs = scenario.runs[thread.id].orEmpty(),
      items = items.values.toList(),
      plans = (scenario.plans[thread.id].orEmpty() + items.values
        .filterIsInstance<GenTurnItem.TodoList>()
        .map { turnItem ->
          GenPlanArtifact.TodoList(
            id = turnItem.planId,
            threadId = turnItem.threadId,
            runId = turnItem.runId,
            nodeId = turnItem.nodeId ?: "",
            status = turnItem.status,
            steps = turnItem.steps,
            explanation = turnItem.explanation,
          )
        }).associateBy { it.id }.values.toList(),
      runtimeRequests = scenario.runtimeRequests[thread.id].orEmpty(),
      providerSessions = scenario.providerSessions[thread.id].orEmpty(),
      checkpoints = scenario.checkpoints[thread.id].orEmpty(),
      providerThreads = scenario.providerThreads[thread.id].orEmpty(),
      providerTurns = scenario.providerTurns[thread.id].orEmpty(),
      messages = scenario.messages[thread.id].orEmpty(),
      subagents = scenario.subagents[thread.id].orEmpty(),
      contextTransfers = scenario.contextTransfers[thread.id].orEmpty(),
    )
    emit(view())
    entries.drop(snapshot).forEach { entry ->
      delay(entry.after)
      items[entry.item.id] = entry.item
      emit(view())
    }
  }

  override suspend fun answerSecretRequest(
    input: SecretRequestAnswerInput,
  ) {
    val session: ServerSession = (connection.value as? ConnectionState.Connected)?.session
      ?: throw T3Exception.Transport("Not connected")
    if (!session.has("orchestration:operate")) {
      throw T3Exception.Transport("Could not answer the request. Try again.")
    }
    delay(400)
    // The retry demo fails once without retaining the submitted value.
    if (input.turnItemId == "secret-retry" && failedSecretRequests.add(input.turnItemId)) {
      throw T3Exception.Transport("Could not answer the request. Try again.")
    }
    overlay.update { current ->
      val item: TurnItem.SecretRequest = itemsOf(current, input.threadId)
        .filterIsInstance<TurnItem.SecretRequest>()
        .firstOrNull { it.id == input.turnItemId && it.threadId == input.threadId }
        ?: throw T3Exception.Transport("Could not answer the request. Try again.")
      check(item.secretStatus == "pending")
      val status: String = when (input.answer) {
        is SecretRequestAnswerInput.Answer.SaveSecret,
        is SecretRequestAnswerInput.Answer.SaveValues -> "saved"
        is SecretRequestAnswerInput.Answer.Decline ->
          "declined"
        else -> throw T3Exception.Transport("Could not answer the request. Try again.")
      }
      current.upsertItem(input.threadId, item.copy(secretStatus = status, status = "completed"))
    }
  }

  override suspend fun readFile(cwd: String, path: String): FileContents {
    val contents = "// fixture content for $path\n"
    return FileContents(path, contents, byteLength = contents.length.toLong(), truncated = false)
  }

  /** The scenario's `projectEntries`, after a moment so the menu shows its loading line. */
  override suspend fun searchEntries(
    input: ProjectSearchEntriesInput,
  ): ProjectSearchEntriesResult {
    delay(SEARCH_ENTRIES_MILLIS)
    return fixtureSearchEntries(loaded.value?.projectEntries.orEmpty(), input)
  }

  /** The scenario's `pullRequests`, after a moment so the menu shows its loading line. */
  override suspend fun pullRequests(input: PullRequestListInput): PullRequestListResult {
    delay(PULL_REQUEST_LOOKUP_MILLIS)
    return fixtureListPullRequests(loaded.value?.pullRequests.orEmpty(), input)
  }

  /** One of the scenario's `pullRequests` or `olderPullRequests`. */
  override suspend fun pullRequestDetail(ref: PullRequestRef): PullRequestDetail {
    delay(PULL_REQUEST_LOOKUP_MILLIS)
    val scenario: Scenario? = loaded.value
    val known: List<PullRequestListEntry> =
      scenario?.pullRequests.orEmpty() + scenario?.olderPullRequests.orEmpty()
    return fixturePullRequestDetail(known, ref)
  }

  /**
   * The scenario's archived threads and their projects, after a moment so the Archived tab shows
   * its loading line. Read from [threads], so an unarchive or delete in this session drops the row
   * here, and the unarchived row reaches the Sidebar the way `thread.updated` would.
   */
  override suspend fun archivedShellSnapshot(): ArchivedShellSnapshot {
    delay(ARCHIVED_SNAPSHOT_MILLIS)
    val archived: List<Thread> = threads.value.filter { it.archived }
    val projectIds: Set<String> = archived.map { it.projectId }.toSet()
    return ArchivedShellSnapshot(
      schemaVersion = 2,
      snapshotSequence = sequence.get(),
      projects = projects.value.filter { it.id in projectIds },
      threads = archived,
    )
  }

  /** The scenario's `pullRequestChecks` for [ref], null when it has none, as a host can. */
  override suspend fun pullRequestChecks(ref: PullRequestRef): PullRequestChecks? {
    delay(PULL_REQUEST_LOOKUP_MILLIS)
    val checks: Map<String, PullRequestChecks> = loaded.value?.pullRequestChecks.orEmpty()
    return checks.entries
      .find { (key, _) -> key.equals("${ref.repository}#${ref.number}", ignoreCase = true) }
      ?.value
  }

  /** The same canned two files for every pull request, [fixturePullRequestDiff]. */
  override suspend fun pullRequestDiff(input: PullRequestDiffInput): PullRequestDiffResult {
    delay(PULL_REQUEST_LOOKUP_MILLIS)
    return fixturePullRequestDiff()
  }

  override suspend fun pullRequestDiffFileContents(
    input: PullRequestDiffFileContentsInput,
  ): PullRequestDiffFileContentsResult {
    delay(PULL_REQUEST_LOOKUP_MILLIS)
    return fixturePullRequestDiffFileContents(input)
  }

  /** The scenario's `previewSessions` for [threadId]. */
  override suspend fun previewSessions(threadId: String): PreviewListResult = PreviewListResult(
    sessions = loaded.value?.previewSessions?.get(threadId).orEmpty(),
    serverEpoch = "fixture",
    revision = 0,
  )

  /** The scenario's `deviceState`, after a moment as a rescan takes one. */
  override suspend fun devices(input: DeviceListInput): DeviceServiceState {
    delay(DEVICE_SCAN_MILLIS)
    return deviceStateOf(loaded.value)
  }

  /** The scenario's `deviceState`, again each time the directory reloads. */
  override fun deviceState(): Flow<DeviceServiceState> = loaded
    .filterNotNull()
    .map(::deviceStateOf)

  /** One of the scenario's `deviceDetails`, else upstream's `DeviceNotFoundError`. */
  override suspend fun deviceDetail(input: DeviceDetailInput): DeviceDetail {
    val hostId: String = input.hostId ?: LOCAL_DEVICE_HOST_ID
    return loaded.value?.deviceDetails
      ?.find { it.hostId == hostId && it.deviceId == input.deviceId }
      ?: throw T3Exception.Rpc(
        "DeviceNotFoundError",
        "Device ${input.deviceId} was not found on host $hostId.",
      )
  }

  override suspend fun projectFavicon(cwd: String, path: String?): ByteArray? = null

  override suspend fun turnDiff(threadId: String, fromTurn: Long, toTurn: Long): String = PATCH

  override suspend fun fullThreadDiff(threadId: String, toTurn: Long): String = PATCH

  /** The scenario's item whole, what [thread] strips for the wire. */
  override suspend fun turnItem(threadId: String, itemId: String, revision: String?): TurnItem? =
    itemsOf(overlay.value, threadId).find { it.id == itemId }

  override suspend fun dispatch(command: OrchestrationV2Command): Long {
    val now: String = Instant.now().toString()
    val at: Long = sequence.incrementAndGet()
    when (command) {
      is Command.MessageDispatch -> send(command, now, at)

      is Command.RuntimeRequestRespond -> respond(command, now)

      // Resolves like an answer with none: the card says it was dismissed
      is Command.ThreadUserInputDismiss -> respond(
        Command.RuntimeRequestRespond(
          commandId = command.commandId,
          threadId = command.threadId,
          requestId = command.requestId,
        ),
        now,
      )

      is Command.RunInterrupt -> {
        replies.remove(command.threadId)?.cancel()
        overlay.update { overlay ->
          val run: Run = runsOf(overlay, command.threadId).find { it.id == command.runId }
            ?: return@update overlay
          // What the run left in flight is cancelled, as upstream's ProviderEventIngestor.ts
          // (around line 384) does; streaming stops too, or the reply would keep its caret
          val cancelled: List<TurnItem> = itemsOf(overlay, command.threadId)
            .filter { item -> item.runId == run.id && item.status in IN_FLIGHT }
            .map { item -> cancelled(item, now) }
          return@update cancelled
            .fold(overlay) { next, item -> next.upsertItem(command.threadId, item) }
            .upsertRun(command.threadId, run.copy(status = "interrupted", completedAt = now))
            .withRow(command.threadId) { row ->
              row.copy(status = "interrupted", activeRunId = null, latestRunCompletedAt = now)
            }
            .let { next ->
              if (command.holdQueue == true) holdQueue(next, command.threadId) else next
            }
        }
      }

      // The queue, apps/server/src/orchestration-v2/Orchestrator.ts at the pinned tag
      is Command.QueuedRunReorder -> overlay.update { overlay -> reorder(overlay, command) }

      is Command.QueuedRunCancel -> overlay.update { overlay ->
        val run: Run = queuedOf(overlay, command.threadId).find { it.id == command.runId }
          ?: return@update overlay
        overlay.upsertRun(command.threadId, cancelledRun(run, now))
      }

      is Command.QueuedRunEdit -> overlay.update { overlay -> editQueued(overlay, command, now) }

      is Command.QueuedMessagePromoteToSteer -> overlay.update { overlay ->
        promote(overlay, command, now)
      }

      is Command.QueueResume -> overlay.update { overlay ->
        startNextQueued(unhold(overlay, command.threadId), command.threadId, now)
      }

      // Send now on an idle thread: that run starts, whatever its place, Orchestrator.ts:12654
      is Command.QueuedRunStart -> overlay.update { overlay ->
        val threadId: String = command.threadId
        val selected: Run? = queuedOf(overlay, threadId).find { it.id == command.runId }
        if (selected == null || runsOf(overlay, threadId).any { it.status in ACTIVE_RUN }) {
          throw T3Exception.Rpc("OrchestratorDispatchError", QUEUED_RUN_START_REFUSED)
        }
        startNextQueued(unhold(overlay, threadId), threadId, now, selected.id)
      }

      is Command.ProviderSessionDetach -> overlay.update { overlay ->
        overlay
          .copy(detachedSessions = overlay.detachedSessions + command.providerSessionId)
          .withRow(command.threadId) { row -> row.copy(status = "idle") }
      }

      // Orchestrator.ts's `thread.create`: a fresh idle row, listed last as the newest
      is Command.ThreadCreate -> create(command, now)

      // The thread.* rows below port apps/server/src/orchestration-v2/Orchestrator.ts at the
      // pinned tag, line for line. The shell row has no lastSnoozeWakeAt, so pin can't set it.

      // Orchestrator.ts:2829
      is Command.ThreadArchive -> updateRow(command.threadId) { row ->
        row.copy(
          archivedAt = now,
          titleRegeneration = null,
          pullRequests = row.pullRequests?.map { link -> link.copy(watch = null) },
          updatedAt = now,
        )
      }

      // Orchestrator.ts:2837
      is Command.ThreadUnarchive -> updateRow(command.threadId) { row ->
        row.copy(archivedAt = null, updatedAt = now)
      }

      // Orchestrator.ts:2897
      is Command.ThreadPin -> updateRow(command.threadId) { row ->
        val alreadyPinned: Boolean = row.pinnedAt != null
        val promotes: Boolean = row.settledOverride == "settled" || row.snoozedUntil != null
        val settled: Boolean = row.settledOverride == "settled"
        row.copy(
          pinnedAt = if (alreadyPinned) row.pinnedAt else now,
          pinOrderKey = if (alreadyPinned || command.orderKey == null) row.pinOrderKey
          else command.orderKey,
          settledOverride = if (settled) "active" else row.settledOverride,
          settledAt = if (settled) null else row.settledAt,
          snoozedUntil = null,
          snoozedAt = null,
          updatedAt = if (alreadyPinned && !promotes) row.updatedAt else now,
        )
      }

      // Orchestrator.ts:2915
      is Command.ThreadUnpin -> updateRow(command.threadId) { row ->
        val alreadyUnpinned: Boolean = row.pinnedAt == null
        row.copy(
          pinnedAt = null,
          pinOrderKey = null,
          updatedAt = if (alreadyUnpinned) row.updatedAt else now,
        )
      }

      // Orchestrator.ts:2796 rejects a reorder outside its section, then 3153 and 3161 apply it
      is Command.ThreadPinReorder -> {
        val row: Thread? = rowOf(overlay.value, command.threadId)
        if (row?.pinnedAt == null) {
          throw T3Exception.Rpc(
            "OrchestratorDispatchError",
            "Thread ${command.threadId} is not pinned and cannot be reordered.",
          )
        }
        updateRow(command.threadId) { pinned ->
          val keyUnchanged: Boolean = pinned.pinOrderKey == command.orderKey
          pinned.copy(
            pinOrderKey = command.orderKey,
            updatedAt = if (keyUnchanged) pinned.updatedAt else now,
          )
        }
      }

      is Command.ThreadActiveReorder -> {
        val row: Thread? = rowOf(overlay.value, command.threadId)
        if (row?.pinnedAt != null || row?.settledOverride == "settled") {
          throw T3Exception.Rpc(
            "OrchestratorDispatchError",
            "Thread ${command.threadId} is not active and cannot be reordered.",
          )
        }
        updateRow(command.threadId) { active -> active.copy(activeOrderKey = command.orderKey) }
      }

      // Orchestrator.ts:2839
      is Command.ThreadSettle -> updateRow(command.threadId) { row ->
        val wasPinned: Boolean = row.pinnedAt != null
        val alreadySettled: Boolean =
          row.settledOverride == "settled" && row.settledAt != null && !wasPinned
        row.copy(
          settledOverride = "settled",
          settledAt = if (alreadySettled) row.settledAt else command.settledAt ?: now,
          pullRequests = row.pullRequests?.map { link -> link.copy(watch = null) },
          unsettledAt = null,
          pinnedAt = null,
          pinOrderKey = null,
          activeOrderKey = null,
          updatedAt = if (alreadySettled) row.updatedAt else now,
        )
      }

      // Orchestrator.ts:2855
      is Command.ThreadUnsettle -> updateRow(command.threadId) { row ->
        val alreadyActive: Boolean = row.settledOverride == "active"
        row.copy(
          settledOverride = "active",
          settledAt = null,
          unsettledAt = if (alreadyActive) row.unsettledAt else now,
          updatedAt = if (alreadyActive) row.updatedAt else now,
        )
      }

      // Orchestrator.ts:2865. The server also refuses a snooze while a run is queued; the
      // fixture doesn't check
      is Command.ThreadSnooze -> updateRow(command.threadId) { row ->
        val sameWakeTime: Boolean = row.snoozedUntil != null &&
          Instant.parse(row.snoozedUntil) == Instant.parse(command.snoozedUntil)
        val existingSnoozedAt: String? = if (sameWakeTime) row.snoozedAt else null
        row.copy(
          snoozedUntil = command.snoozedUntil,
          limitRecovery = row.limitRecovery?.copy(snooze = false),
          snoozedAt = existingSnoozedAt ?: now,
          updatedAt = if (existingSnoozedAt == null) now else row.updatedAt,
        )
      }

      // Orchestrator.ts:2879. The shell has no lastSnoozeWakeAt to stamp
      is Command.ThreadUnsnooze -> updateRow(command.threadId) { row ->
        val alreadyAwake: Boolean = row.snoozedUntil == null
        row.copy(
          snoozedUntil = null,
          snoozedAt = null,
          updatedAt = if (alreadyAwake) row.updatedAt else now,
        )
      }

      // Orchestrator.ts:2941, the title and branch halves. A regeneration stands in for the
      // server's title generator: it runs a couple of seconds, then completes with a made-up title
      is Command.ThreadMetadataUpdate -> {
        val title: String? = command.title
        if (title != null) {
          updateRow(command.threadId) { row -> row.copy(title = title, updatedAt = now) }
        }
        val branch: String? = command.branch
        if (branch != null) {
          updateRow(command.threadId) { row -> row.copy(branch = branch, updatedAt = now) }
        }
        command.limitRecovery?.let { update -> updateLimitRecovery(command, update, now) }
        if (command.regenerateTitle == true) {
          regenerateTitle(command.threadId, command.commandId, now)
        }
      }

      // Orchestrator.ts:11262. Gone from the shell, as `thread.removed` takes it
      is Command.ThreadDelete -> overlay.update { overlay ->
        overlay.copy(deleted = overlay.deleted + command.threadId)
      }

      // Orchestrator.ts:2889
      is Command.ThreadAutoSettleSet -> updateRow(command.threadId) { row ->
        val unchanged: Boolean = command.enabled == (row.autoSettleDisabledAt == null)
        row.copy(
          autoSettleDisabledAt = if (command.enabled) null else row.autoSettleDisabledAt ?: now,
          updatedAt = if (unchanged) row.updatedAt else now,
        )
      }

      // Orchestrator.ts:2814 and 2939
      is Command.ThreadMarkUnread -> overlay.update { overlay ->
        // The last visit goes just before the latest run completed
        val completedAt: String? = runsOf(overlay, command.threadId).lastOrNull()?.completedAt
        if (completedAt == null) {
          log.info("Fixture: ${command.threadId} has no completed run to mark unread")
          return@update overlay
        }
        val visitedAt: String = Instant.parse(completedAt).minusMillis(1).toString()
        return@update overlay.withRow(command.threadId) { row ->
          row.copy(lastVisitedAt = visitedAt)
        }
      }

      // Orchestrator.ts:2321, dispatchThreadVisit: a visit only ever moves forward
      is Command.CommandThreadVisit -> updateRow(command.threadId) { row ->
        val last: String? = row.lastVisitedAt
        val movesForward: Boolean =
          last == null || Instant.parse(command.visitedAt).isAfter(Instant.parse(last))
        if (movesForward) row.copy(lastVisitedAt = command.visitedAt) else row
      }

      is Command.ThreadRuntimeModeSet -> updateRow(command.threadId) { row ->
        row.copy(runtimeMode = command.runtimeMode, updatedAt = now)
      }

      is Command.ThreadInteractionModeSet -> updateRow(command.threadId) { row ->
        row.copy(interactionMode = command.interactionMode, updatedAt = now)
      }

      // Both move the row to the selection's instance, like the server
      is Command.ThreadModelSelectionSet -> updateRow(command.threadId) { row ->
        row.withModel(command.modelSelection, now)
      }

      is Command.ProviderSwitch -> updateRow(command.threadId) { row ->
        row.withModel(command.modelSelection, now)
      }

      is Command.CheckpointRollback -> overlay.update { overlay ->
        val notice = TurnItem.SystemNotice(
          id = "item_fixture_rollback_${command.commandId}",
          threadId = command.threadId,
          runId = null,
          nodeId = null,
          providerThreadId = null,
          providerTurnId = null,
          nativeItemRef = null,
          parentItemId = null,
          ordinal = nextOrdinal(overlay, command.threadId),
          status = "completed",
          title = null,
          startedAt = now,
          completedAt = now,
          updatedAt = now,
          message = "Rolled back to checkpoint ${command.checkpointId}",
        )
        overlay.upsertItem(command.threadId, notice)
      }

      is Command.CommandThreadPullRequestLink -> updateRow(command.threadId) { row ->
        val scenario: Scenario? = loaded.value
        val known: List<PullRequestListEntry> =
          scenario?.pullRequests.orEmpty() + scenario?.olderPullRequests.orEmpty()
        val links: List<ThreadPullRequestLink> =
          fixtureLinkPullRequest(row.pullRequests.orEmpty(), command, known, now)
        row.copy(pullRequests = links, updatedAt = now)
      }

      is Command.ThreadPullRequestUnlink -> updateRow(command.threadId) { row ->
        row.copy(
          pullRequests = fixtureUnlinkPullRequest(row.pullRequests.orEmpty(), command),
          updatedAt = now,
        )
      }

      else -> log.info("Fixture ignores ${command.type}")
    }
    return at
  }

  private fun create(command: Command.ThreadCreate, now: String) {
    val row = Thread(
      createdBy = command.createdBy,
      creationSource = command.creationSource,
      id = command.threadId,
      projectId = command.projectId,
      title = command.title,
      providerInstanceId = command.modelSelection.instance ?: "codex",
      modelSelection = command.modelSelection,
      runtimeMode = command.runtimeMode,
      interactionMode = command.interactionMode,
      branch = command.branch,
      worktreePath = command.worktreePath,
      lineage = AppThreadLineage(
        parentThreadId = null,
        relationshipToParent = null,
        rootThreadId = command.threadId,
      ),
      forkedFrom = null,
      activeProviderThreadId = null,
      latestRunId = null,
      activeRunId = null,
      status = "idle",
      pendingRuntimeRequest = null,
      latestVisibleMessage = null,
      latestUserMessageAt = null,
      hasActionableProposedPlan = false,
      itemCount = 0,
      visibleItemCount = 0,
      createdAt = now,
      updatedAt = now,
      archivedAt = null,
      settledOverride = null,
      settledAt = null,
      deletedAt = null,
    )
    overlay.update { overlay ->
      if (rowOf(overlay, row.id) != null) return@update overlay
      overlay.copy(threads = overlay.threads + (row.id to row), created = overlay.created + row.id)
    }
  }

  /**
   * `orchestration.launchThread` as the fixture server: the thread is created (or, reused,
   * must already be there), a `worktree` strategy plays a fake setup over a few seconds on
   * [worktreeSetup] and lands the row on a worktree path, then the initial message goes out as
   * a `message.dispatch` would. The answer's projection is the row as it stands after the
   * claim, which is all the plugin reads from it.
   */
  override suspend fun launchThread(input: ThreadLaunchInput): ThreadLaunchResult {
    val now: String = Instant.now().toString()
    val threadId: String = input.threadId ?: "thr_fixture_${input.commandId}"
    if (input.reuseExistingThread != true) {
      create(
        Command.ThreadCreate(
          createdBy = "user",
          creationSource = input.creationSource ?: "web",
          commandId = input.commandId,
          threadId = threadId,
          projectId = input.projectId,
          title = input.title,
          modelSelection = input.modelSelection,
          runtimeMode = input.runtimeMode,
          interactionMode = input.interactionMode,
          branch = input.workspaceStrategy.branch,
          worktreePath =
            (input.workspaceStrategy as? ThreadLaunchWorkspaceStrategy.ExistingWorktree)?.worktreePath,
        ),
        now,
      )
    }
    val row: Thread = rowOf(overlay.value, threadId)
      ?: throw T3Exception.Rpc("OrchestrationV2ThreadLaunchError", "Thread not found.")
    if (input.reuseExistingThread == true && itemsOf(overlay.value, threadId).isNotEmpty()) {
      throw T3Exception.Rpc("OrchestrationV2ThreadLaunchError", "Thread already has messages.")
    }
    updateRow(threadId) { it.copy(title = input.title, updatedAt = now) }
    val message: Command.MessageDispatch? = input.initialMessage?.let { initial ->
      Command.MessageDispatch(
        createdBy = "user",
        creationSource = input.creationSource ?: "web",
        commandId = "${input.commandId}:initial-message",
        threadId = threadId,
        messageId = initial.messageId ?: "msg_fixture_${input.commandId}",
        text = initial.text,
        attachments = initial.attachments,
        dispatchMode = Command.MessageDispatch.DispatchMode.StartImmediately(),
        context = initial.context,
        modelSelection = input.modelSelection,
      )
    }
    val strategy: ThreadLaunchWorkspaceStrategy = input.workspaceStrategy
    if (strategy is ThreadLaunchWorkspaceStrategy.Worktree) {
      val branch: String = strategy.branch ?: "t3/${threadId.takeLast(6).lowercase()}"
      val root: String = loaded.value?.projects?.find { it.id == row.projectId }?.workspaceRoot
        ?: directory.toString()
      val path: String = fixtureWorktreePath(root, branch)
      val steps: List<FixtureSetupStep> =
        fixtureSetupSteps(threadId, strategy.baseRef, branch, path, Instant.now())
      val stream: MutableStateFlow<WorktreeSetupSnapshot?> = setupOf(threadId)
      updateRow(threadId) { it.copy(status = "running", updatedAt = now) }
      setupJobs[threadId]?.cancel()
      setupJobs[threadId] = scope.launch {
        for (step in steps) {
          delay(step.after)
          stream.value = step.snapshot
        }
        val done: String = Instant.now().toString()
        updateRow(threadId) { it.copy(branch = branch, worktreePath = path, updatedAt = done) }
        if (message != null) send(message, done, sequence.incrementAndGet())
        // The server drops a finished snapshot after a grace period and answers null
        delay(SETUP_GRACE_MILLIS)
        stream.value = null
      }
    } else if (message != null) {
      send(message, now, sequence.incrementAndGet())
    }
    val claimed: Thread = rowOf(overlay.value, threadId) ?: row
    return ThreadLaunchResult(
      threadId = threadId,
      projection = ThreadProjection(
        thread = appThread(claimed),
        runs = runsOf(overlay.value, threadId),
        attempts = emptyList(),
        nodes = emptyList(),
        subagents = emptyList(),
        providerSessions = emptyList(),
        providerThreads = emptyList(),
        providerTurns = emptyList(),
        runtimeRequests = emptyList(),
        messages = overlay.value.messages[threadId].orEmpty(),
        plans = emptyList(),
        turnItems = itemsOf(overlay.value, threadId),
        checkpointScopes = emptyList(),
        checkpoints = emptyList(),
        contextHandoffs = emptyList(),
        contextTransfers = emptyList(),
        visibleTurnItems = emptyList(),
        updatedAt = claimed.updatedAt,
      ),
      resumed = input.reuseExistingThread == true,
    )
  }

  override fun worktreeSetup(threadId: String): Flow<WorktreeSetupSnapshot?> = setupOf(threadId)

  override suspend fun worktreeSetupCancel(threadId: String): Boolean {
    val job: Job = setupJobs.remove(threadId) ?: return false
    job.cancel()
    val stream: MutableStateFlow<WorktreeSetupSnapshot?> = setupOf(threadId)
    val running: WorktreeSetupSnapshot = stream.value?.takeIf { it.phase == "running" }
      ?: return false
    val now: Instant = Instant.now()
    stream.value = cancelledSetup(running, now)
    updateRow(threadId) { it.copy(status = "idle", updatedAt = now.toString()) }
    return true
  }

  override suspend fun listRefs(input: VcsListRefsInput): VcsListRefsResult =
    fixtureListRefs(input, refs.value, currentRef.value)

  // Slow enough that the Sidebar's "Searching thread messages…" shows in the harness
  override suspend fun searchThreads(input: SearchThreadsInput): SearchThreadsResult {
    delay(SEARCH_LATENCY)
    val overlay: Overlay = overlay.value
    return fixtureSearchThreads(input, threads.value) { threadId -> itemsOf(overlay, threadId) }
  }

  // The Sidebar redraws off the overlay, as it would off the shell's next snapshot
  override suspend fun mutateProject(mutation: ProjectMutation): ProjectRecord {
    val now: String = Instant.now().toString()
    var stored: ProjectRecord? = null
    overlay.update { overlay ->
      val current: List<Project> = overlay.projectsOver(loaded.value?.projects.orEmpty())
      val (next: Overlay, record: ProjectRecord) = overlay.mutateProject(current, mutation, now)
      stored = record
      next
    }
    return checkNotNull(stored)
  }

  override suspend fun switchRef(input: VcsSwitchRefInput): VcsSwitchRefResult {
    val ref: VcsRef = refs.value.find { it.name == input.refName }
      ?: throw T3Exception.Rpc("GitCommandError", "No ref ${input.refName}")
    // A remote ref gets a local branch of the same short name, as the server does
    val local: String = if (ref.isRemote == true) ref.name.substringAfter('/') else ref.name
    if (refs.value.none { it.name == local }) {
      refs.update { it + VcsRef(name = local, current = false, isDefault = false, worktreePath = null) }
    }
    currentRef.value = local
    return VcsSwitchRefResult(refName = local)
  }

  override suspend fun createRef(input: VcsCreateRefInput): VcsCreateRefResult {
    if (refs.value.any { it.name == input.refName }) {
      throw T3Exception.Rpc("GitCommandError", "Ref ${input.refName} exists")
    }
    refs.update {
      it + VcsRef(name = input.refName, current = false, isDefault = false, worktreePath = null)
    }
    if (input.switchRef == true) currentRef.value = input.refName
    return VcsCreateRefResult(refName = input.refName)
  }

  /**
   * The scenario's `scheduledTasks`, with what [runScheduledTask] and the toggle changed. A
   * `nextRunAt` that has passed rolls forward, so the file doesn't go stale.
   */
  override fun scheduledTasks(): Flow<List<ScheduledTask>> =
    combine(loaded.filterNotNull(), overlay) { scenario, overlay ->
      scenario.scheduledTasks.map { task -> rolledForward(overlay.scheduledTasks[task.id] ?: task) }
    }.distinctUntilChanged()

  /** Running at once, succeeded a moment later, as a quick run would on the server. */
  override suspend fun runScheduledTask(id: String): ScheduledTask {
    val started: ScheduledTask = updateScheduledTask(id) { task ->
      val now: String = Instant.now().toString()
      task.copy(lastRunAt = now, lastRunStatus = "running", lastRunError = null, updatedAt = now)
    }
    scope.launch {
      delay(SCHEDULED_RUN_MILLIS)
      // The directory may have reloaded without it meanwhile
      runCatching {
        updateScheduledTask(id) { task ->
          task.copy(
            lastRunStatus = "succeeded",
            runCount = task.runCount + 1,
            updatedAt = Instant.now().toString(),
          )
        }
      }
    }
    return started
  }

  override suspend fun setScheduledTaskEnabled(id: String, enabled: Boolean): ScheduledTask =
    updateScheduledTask(id) { task ->
      task.copy(enabled = enabled, updatedAt = Instant.now().toString())
    }

  /** An interval steps by its interval, a fixed time by a day until it's on one of its weekdays. */
  private fun rolledForward(task: ScheduledTask): ScheduledTask {
    val now: Instant = Instant.now()
    var next: Instant = task.nextRunAt?.let(Instant::parse) ?: return task
    if (next.isAfter(now)) return task
    when (val schedule: ScheduledTaskSchedule = task.schedule) {
      is ScheduledTaskSchedule.Interval -> {
        val every: Long = schedule.everyMs.takeIf { it > 0 } ?: return task
        while (!next.isAfter(now)) next = next.plusMillis(every)
      }

      is ScheduledTaskSchedule.FixedTime -> {
        // Upstream's weekdays count from Sunday, 0 to 6
        val days: List<Long> = schedule.weekdays.orEmpty().filter { it in 0L..6L }
        fun on(at: Instant): Boolean = days.isEmpty() ||
          at.atZone(ZoneId.systemDefault()).dayOfWeek.value % 7L in days
        while (!next.isAfter(now) || !on(next)) next = next.plus(1, ChronoUnit.DAYS)
      }

      else -> return task
    }
    return task.copy(nextRunAt = next.toString())
  }

  private fun updateScheduledTask(
    id: String,
    change: (ScheduledTask) -> ScheduledTask,
  ): ScheduledTask {
    val listed: ScheduledTask = loaded.value?.scheduledTasks?.find { it.id == id }
      ?: throw T3Exception.Rpc("ScheduledTaskError", "Scheduled task not found.")
    val next: Overlay = overlay.updateAndGet { overlay ->
      val changed: ScheduledTask = change(overlay.scheduledTasks[id] ?: listed)
      overlay.copy(scheduledTasks = overlay.scheduledTasks + (id to changed))
    }
    return next.scheduledTasks.getValue(id)
  }

  /** The setup stream for [threadId], seeded from the scenario's `worktreeSetups` if it has one. */
  private fun setupOf(threadId: String): MutableStateFlow<WorktreeSetupSnapshot?> =
    setups.computeIfAbsent(threadId) {
      MutableStateFlow(loaded.value?.worktreeSetups?.get(threadId))
    }

  /** The user's message now, a streaming reply after 600 ms, done 600 ms after that. */
  private fun send(command: Command.MessageDispatch, now: String, at: Long) {
    val threadId: String = command.threadId
    if (command.dispatchMode is Command.MessageDispatch.DispatchMode.QueueAfterActive &&
      runsOf(overlay.value, threadId).any { it.status in ACTIVE_RUN }
    ) {
      return overlay.update { overlay -> enqueue(overlay, command, now, at) }
    }
    val runId = "run_fixture_${command.messageId}"
    val replyId = "msg_fixture_reply_${command.messageId}"
    val text = "Fixture reply to: ${command.text}"

    // Built inside the update from the overlay it's given, so concurrent dispatches can't share
    // an ordinal. The lambda may run more than once; the last run is the one that stuck.
    var sent: Run? = null
    overlay.update { overlay ->
      sent = null
      val row: Thread = rowOf(overlay, threadId) ?: return@update overlay
      val run = Run(
        id = runId,
        threadId = threadId,
        ordinal = runsOf(overlay, threadId).size + 1L,
        providerInstanceId = row.providerInstanceId,
        modelSelection = command.modelSelection ?: row.modelSelection,
        providerThreadId = null,
        userMessageId = command.messageId,
        rootNodeId = null,
        activeAttemptId = null,
        status = "running",
        requestedAt = now,
        startedAt = now,
        completedAt = null,
        checkpointId = null,
        contextHandoffId = null,
      )
      val message = TurnItem.UserMessage(
        id = "item_${command.messageId}",
        threadId = threadId,
        runId = runId,
        nodeId = null,
        providerThreadId = null,
        providerTurnId = null,
        nativeItemRef = null,
        parentItemId = null,
        ordinal = nextOrdinal(overlay, threadId),
        status = "completed",
        title = null,
        startedAt = now,
        completedAt = now,
        updatedAt = now,
        createdBy = command.createdBy,
        creationSource = command.creationSource,
        messageId = command.messageId,
        inputIntent = "turn_start",
        text = command.text,
        context = command.context,
        attachments = command.attachments,
      )
      // The projection's message, what a queued send has before its run starts
      val conversation = ConversationMessage(
        createdBy = command.createdBy,
        creationSource = command.creationSource,
        id = command.messageId,
        threadId = threadId,
        runId = runId,
        nodeId = null,
        role = "user",
        text = command.text,
        context = command.context,
        attachments = command.attachments,
        streaming = false,
        createdAt = now,
        updatedAt = now,
      )
      sent = run
      return@update overlay
        .upsertRun(threadId, run)
        .upsertItem(threadId, message)
        .upsertMessage(threadId, conversation)
        // What the views report, so a sent message retires by sequence like on a real server
        .copy(sequence = maxOf(overlay.sequence, at))
        .withRow(threadId) { thread ->
          thread.copy(
            status = "running",
            activeRunId = runId,
            latestRunId = runId,
            latestRunRequestedAt = now,
            latestRunStartedAt = now,
            latestUserMessageAt = now,
            latestVisibleMessage =
              LatestVisibleMessageSummary(command.messageId, "user", command.text, now),
            itemCount = thread.itemCount + 1,
            visibleItemCount = thread.visibleItemCount + 1,
            updatedAt = now,
          )
        }
    }
    val run: Run = sent ?: return

    fun reply(text: String, streaming: Boolean, at: String, ordinal: Long) =
      TurnItem.AssistantMessage(
        id = "item_$replyId",
        threadId = threadId,
        runId = runId,
        nodeId = null,
        providerThreadId = null,
        providerTurnId = null,
        nativeItemRef = null,
        parentItemId = null,
        ordinal = ordinal,
        status = if (streaming) "running" else "completed",
        title = null,
        startedAt = at,
        completedAt = if (streaming) null else at,
        updatedAt = at,
        messageId = replyId,
        text = text,
        streaming = streaming,
      )

    replies.remove(threadId)?.cancel()
    replies[threadId] = scope.launch {
      delay(REPLY_STEP_MILLIS)
      val started: String = Instant.now().toString()
      var ordinal = 0L
      overlay.update { overlay ->
        ordinal = nextOrdinal(overlay, threadId)
        overlay.upsertItem(threadId, reply(text.take(text.length / 2), true, started, ordinal))
      }

      delay(REPLY_STEP_MILLIS)
      val done: String = Instant.now().toString()
      overlay.update { overlay ->
        overlay
          .upsertItem(threadId, reply(text, false, done, ordinal))
          .upsertRun(threadId, run.copy(status = "completed", completedAt = done))
          .withRow(threadId) { thread ->
            // The shell's status is the latest run's; "idle" means no run at all
            // (`shellStatusFromStoredRunStatus`, ProjectionStore.ts)
            thread.copy(
              status = "completed",
              activeRunId = null,
              latestRunCompletedAt = done,
              latestVisibleMessage = LatestVisibleMessageSummary(replyId, "assistant", text, done),
              itemCount = thread.itemCount + 1,
              visibleItemCount = thread.visibleItemCount + 1,
              updatedAt = done,
            )
          }
      }
    }
  }

  /** The request's item completes; the thread stops waiting and runs on. */
  private fun respond(command: Command.RuntimeRequestRespond, now: String) {
    val threadId: String = command.threadId
    overlay.update { overlay ->
      val resolved: TurnItem? = when (val item: TurnItem? = itemOf(overlay, command)) {
        is TurnItem.ApprovalRequest ->
          item.copy(status = "completed", completedAt = now, updatedAt = now)

        is TurnItem.UserInputRequest -> item.copy(
          status = "completed",
          completedAt = now,
          updatedAt = now,
          questionAnswer = UserInputAttachmentAnswerPayload(
            requestId = command.requestId,
            answers = command.answers ?: JsonObject(emptyMap()),
            attachmentsByQuestionId = command.attachmentsByQuestionId.orEmpty()
              .mapValues { (_, attachments) -> attachments.map(::answerAttachment) },
          ),
        )

        else -> null
      }
      val listed: List<RuntimeRequest> = loaded.value?.runtimeRequests?.get(threadId).orEmpty() +
        overlay.runtimeRequests[threadId].orEmpty()
      // Scenarios rarely list requests; then it's the one the overlay stands in for the item
      val listedOrItem: RuntimeRequest? = listed.lastOrNull { it.id == command.requestId }
        ?: itemOf(overlay, command)?.let { item ->
          val sessions: List<ProviderSession> =
            loaded.value?.providerSessions?.get(threadId).orEmpty()
          requestsOf(listOf(item), sessionOf(sessions)).firstOrNull()
        }
      val request: RuntimeRequest? = listedOrItem?.copy(
        status = "resolved",
        resolvedAt = now,
        decision = command.decision,
        answers = command.answers,
      )
      var next: Overlay = overlay
      if (resolved != null) next = next.upsertItem(threadId, resolved)
      if (request != null) next = next.upsertRequest(threadId, request)
      return@update next.withRow(threadId) { row ->
        row.copy(pendingRuntimeRequest = null, status = "running", updatedAt = now)
      }
    }
  }

  private fun itemOf(overlay: Overlay, command: Command.RuntimeRequestRespond): TurnItem? =
    itemsOf(overlay, command.threadId).find { item ->
      when (item) {
        is TurnItem.ApprovalRequest -> item.requestId == command.requestId
        is TurnItem.UserInputRequest -> item.requestId == command.requestId
        else -> false
      }
    }

  private fun regenerateTitle(threadId: String, requestId: String, now: String) {
    updateRow(threadId) { row ->
      row.copy(titleRegeneration = ThreadTitleRegeneration(requestId, now), updatedAt = now)
    }
    scope.launch {
      delay(TITLE_REGENERATION)
      updateRow(threadId) { row ->
        if (row.titleRegeneration?.requestId != requestId) return@updateRow row
        val title: String = row.title.removeSuffix(REGENERATED) + REGENERATED
        row.copy(title = title, titleRegeneration = null, updatedAt = Instant.now().toString())
      }
    }
  }

  /** Queued runs in delivery order, `queuedRunsInDeliveryOrder` (QueuedRunOrder.ts:12). */
  private fun queuedOf(overlay: Overlay, threadId: String): List<Run> = runsOf(overlay, threadId)
    .filter { run -> run.status == "queued" }
    .sortedWith(compareBy<Run>({ run -> run.queuePosition ?: run.ordinal }, { it.ordinal }))

  private fun messagesOf(overlay: Overlay, threadId: String): List<ConversationMessage> =
    loaded.value?.messages?.get(threadId).orEmpty()
      .upsertAll(overlay.messages[threadId].orEmpty(), ConversationMessage::id)

  /** A `queue_after_active` send behind a run: a queued run and its message, no item yet. */
  private fun enqueue(
    overlay: Overlay,
    command: Command.MessageDispatch,
    now: String,
    at: Long,
  ): Overlay {
    val threadId: String = command.threadId
    val row: Thread = rowOf(overlay, threadId) ?: return overlay
    val queued: List<Run> = queuedOf(overlay, threadId)
    val run = Run(
      id = "run_fixture_${command.messageId}",
      threadId = threadId,
      ordinal = runsOf(overlay, threadId).size + 1L,
      providerInstanceId = row.providerInstanceId,
      modelSelection = command.modelSelection ?: row.modelSelection,
      providerThreadId = null,
      userMessageId = command.messageId,
      rootNodeId = null,
      activeAttemptId = null,
      status = "queued",
      queuePosition = (queued.maxOfOrNull { it.queuePosition ?: it.ordinal } ?: 0) + 1,
      requestedAt = now,
      startedAt = null,
      completedAt = null,
      checkpointId = null,
      contextHandoffId = null,
    )
    val message = ConversationMessage(
      createdBy = command.createdBy,
      creationSource = command.creationSource,
      id = command.messageId,
      threadId = threadId,
      runId = run.id,
      nodeId = null,
      role = "user",
      text = command.text,
      context = command.context,
      attachments = command.attachments,
      streaming = false,
      createdAt = now,
      updatedAt = now,
    )
    return overlay
      .upsertRun(threadId, run)
      .upsertMessage(threadId, message)
      .copy(sequence = maxOf(overlay.sequence, at))
  }

  /** `dispatchQueuedRunReorder`, Orchestrator.ts:8022: then every queued run renumbered from 1. */
  private fun reorder(overlay: Overlay, command: Command.QueuedRunReorder): Overlay {
    val queued: List<Run> = queuedOf(overlay, command.threadId)
    val moving: Run = queued.find { it.id == command.runId } ?: return overlay
    val without: List<Run> = queued - moving
    val before: Int = command.beforeRunId
      ?.let { id -> without.indexOfFirst { it.id == id } }
      ?: without.size
    if (before < 0) return overlay
    val reordered: List<Run> = without.take(before) + moving + without.drop(before)
    return reordered.foldIndexed(overlay) { index, next, run ->
      next.upsertRun(command.threadId, run.copy(queuePosition = index + 1L))
    }
  }

  /** `dispatchQueuedRunEdit`, Orchestrator.ts:8215: the message's text, the rest kept. */
  private fun editQueued(overlay: Overlay, command: Command.QueuedRunEdit, now: String): Overlay {
    val run: Run = queuedOf(overlay, command.threadId).find { it.id == command.runId }
      ?: return overlay
    val message: ConversationMessage =
      messagesOf(overlay, command.threadId).find { it.id == run.userMessageId } ?: return overlay
    val edited: ConversationMessage = message.copy(
      text = command.text,
      attachments = command.attachments ?: message.attachments,
      context = command.context ?: message.context,
      updatedAt = now,
    )
    return overlay.upsertMessage(command.threadId, edited)
  }

  /**
   * `dispatchQueuedMessagePromoteToSteer`, Orchestrator.ts:7883: the queued run is cancelled and
   * its message steers the target run.
   */
  private fun promote(
    overlay: Overlay,
    command: Command.QueuedMessagePromoteToSteer,
    now: String,
  ): Overlay {
    val threadId: String = command.threadId
    val run: Run = queuedOf(overlay, threadId).find { it.id == command.queuedRunId }
      ?: return overlay
    val message: ConversationMessage =
      messagesOf(overlay, threadId).find { it.id == run.userMessageId } ?: return overlay
    val steered: ConversationMessage = message.copy(runId = command.targetRunId, updatedAt = now)
    val item: TurnItem.UserMessage = userItem(
      overlay = overlay,
      message = steered,
      runId = command.targetRunId,
      inputIntent = "promoted_queued_to_steer",
      now = now,
    )
    return overlay
      .upsertRun(threadId, cancelledRun(run, now))
      .upsertMessage(threadId, steered)
      .upsertItem(threadId, item)
  }

  /** The held mark `run.interrupt` with `holdQueue` leaves on every queued run. */
  private fun holdQueue(overlay: Overlay, threadId: String): Overlay =
    queuedOf(overlay, threadId).fold(overlay) { next, run ->
      next.upsertRun(threadId, run.copy(queueHeld = true))
    }

  /** `queue.resume` and `queued-run.start` lift the hold on every queued run first. */
  private fun unhold(overlay: Overlay, threadId: String): Overlay =
    queuedOf(overlay, threadId).fold(overlay) { next, run ->
      next.upsertRun(threadId, run.copy(queueHeld = false))
    }

  /**
   * `startNextQueuedRun`: with nothing active, the first queued run starts, or [queuedRunId]
   * when Send now picked one, and its message shows. The fixture doesn't play a reply for it.
   */
  private fun startNextQueued(
    overlay: Overlay,
    threadId: String,
    now: String,
    queuedRunId: String? = null,
  ): Overlay {
    if (runsOf(overlay, threadId).any { it.status in ACTIVE_RUN }) return overlay
    val queued: List<Run> = queuedOf(overlay, threadId)
    val run: Run = queued.find { it.id == queuedRunId }
      ?: queued.firstOrNull { it.queueHeld != true }
      ?: return overlay
    val message: ConversationMessage? =
      messagesOf(overlay, threadId).find { it.id == run.userMessageId }
    val started: Run = run.copy(status = "running", queuePosition = null, startedAt = now)
    var next: Overlay = overlay.upsertRun(threadId, started)
    if (message != null) {
      next = next.upsertItem(threadId, userItem(next, message, run.id, "queued_turn", now))
    }
    return next.withRow(threadId) { row ->
      row.copy(status = "running", activeRunId = run.id, latestRunId = run.id, updatedAt = now)
    }
  }

  private fun cancelledRun(run: Run, now: String): Run =
    run.copy(status = "cancelled", queuePosition = null, completedAt = now)

  private fun userItem(
    overlay: Overlay,
    message: ConversationMessage,
    runId: String,
    inputIntent: String,
    now: String,
  ): TurnItem.UserMessage = TurnItem.UserMessage(
    id = "item_${message.id}",
    threadId = message.threadId,
    runId = runId,
    nodeId = null,
    providerThreadId = null,
    providerTurnId = null,
    nativeItemRef = null,
    parentItemId = null,
    ordinal = nextOrdinal(overlay, message.threadId),
    status = "completed",
    title = null,
    startedAt = now,
    completedAt = now,
    updatedAt = now,
    createdBy = message.createdBy,
    creationSource = message.creationSource,
    messageId = message.id,
    inputIntent = inputIntent,
    text = message.text,
    context = message.context,
    attachments = message.attachments,
  )

  /**
   * `thread.metadata.update`'s `limitRecovery` half, Orchestrator.ts at the pinned tag: a snooze
   * past the reset is refused, the other field carries over for the same run and reset, a
   * snooze sleeps the thread until the reset and turning it off wakes it. The server's checks
   * that the limit is still the latest failure aren't done.
   */
  private fun updateLimitRecovery(
    command: Command.ThreadMetadataUpdate,
    update: LimitRecoveryUpdate,
    now: String,
  ) {
    val reset: Instant = Instant.parse(update.resetAt)
    if (update.snooze == true && !reset.isAfter(Instant.parse(now))) {
      throw T3Exception.Rpc(
        "OrchestratorDispatchError",
        "The reset time has passed. Retry the thread manually.",
      )
    }
    updateRow(command.threadId) { row ->
      val previous: LimitRecovery? = row.limitRecovery
        ?.takeIf { it.runId == update.runId && it.resetAt == update.resetAt }
      val next = LimitRecovery(
        requestId = command.commandId,
        runId = update.runId,
        resetAt = update.resetAt,
        autoResume = update.autoResume ?: previous?.autoResume ?: false,
        snooze = update.snooze ?: previous?.snooze ?: false,
      )
      val current: LimitRecovery? = row.limitRecovery
      val snoozedUntil: String? = row.snoozedUntil
      val wasSnoozedUntilReset: Boolean = current?.snooze == true &&
        snoozedUntil != null &&
        Instant.parse(snoozedUntil) == Instant.parse(current.resetAt)
      when {
        next.snooze == true && reset.isAfter(Instant.parse(now)) ->
          row.copy(limitRecovery = next, snoozedUntil = next.resetAt, snoozedAt = now)
        wasSnoozedUntilReset ->
          row.copy(limitRecovery = next, snoozedUntil = null, snoozedAt = null)
        else -> row.copy(limitRecovery = next)
      }
    }
  }

  private fun updateRow(threadId: String, change: (Thread) -> Thread) =
    overlay.update { overlay -> overlay.withRow(threadId, change) }

  private fun Overlay.withRow(threadId: String, change: (Thread) -> Thread): Overlay {
    val row: Thread = rowOf(this, threadId) ?: return this
    return copy(threads = threads + (threadId to change(row)))
  }

  private fun rowOf(overlay: Overlay, threadId: String): Thread? =
    overlay.threads[threadId] ?: loaded.value?.threads?.find { it.id == threadId }

  private fun runsOf(overlay: Overlay, threadId: String): List<Run> = loaded.value?.runs
    ?.get(threadId)
    .orEmpty()
    .upsertAll(overlay.runs[threadId].orEmpty(), Run::id)

  private fun itemsOf(overlay: Overlay, threadId: String): List<TurnItem> = loaded.value?.items
    ?.get(threadId)
    .orEmpty()
    .map { it.item }
    .upsertAll(overlay.items[threadId].orEmpty(), TurnItem::id)

  private fun nextOrdinal(overlay: Overlay, threadId: String): Long =
    (itemsOf(overlay, threadId).maxOfOrNull { it.ordinal } ?: 0) + 1

  override fun terminal(input: TerminalAttachInput): Flow<TerminalAttachStreamEvent> = flow {
    val snapshot = TerminalSessionSnapshot(
      threadId = input.threadId,
      terminalId = input.terminalId,
      cwd = input.cwd ?: input.worktreePath ?: directory.toString(),
      worktreePath = input.worktreePath,
      status = "running",
      pid = null,
      history = "fixture shell\r\n$ ",
      exitCode = null,
      exitSignal = null,
      label = "fixture",
      updatedAt = Instant.now().toString(),
    )
    emit(TerminalAttachStreamEvent.Snapshot(snapshot = snapshot))
    emitAll(echoes(input.threadId, input.terminalId))
  }

  // The same shell, watched: an observer sees what other sessions type, and can't type itself
  override fun terminalObserve(
    threadId: String,
    terminalId: String,
  ): Flow<TerminalAttachStreamEvent> =
    terminal(TerminalAttachInput(threadId = threadId, terminalId = terminalId))

  // What the server tells attached clients when their terminal goes away
  override suspend fun terminalClose(threadId: String, terminalId: String, deleteHistory: Boolean) {
    val closed = TerminalAttachStreamEvent.Closed(threadId = threadId, terminalId = terminalId)
    echoes(threadId, terminalId).emit(closed)
  }

  override suspend fun terminalWrite(threadId: String, terminalId: String, data: String) {
    // What a shell would do: echo the keys, and prompt again after Enter
    val output = TerminalAttachStreamEvent.Output(
      threadId = threadId,
      terminalId = terminalId,
      data = data.replace("\r", "\r\n$ "),
    )
    echoes(threadId, terminalId).emit(output)
  }

  override suspend fun terminalResize(threadId: String, terminalId: String, cols: Int, rows: Int) =
    Unit

  private fun echoes(
    threadId: String,
    terminalId: String,
  ): MutableSharedFlow<TerminalAttachStreamEvent> = terminals
    .getOrPut("$threadId/$terminalId") { MutableSharedFlow(extraBufferCapacity = 64) }

  /** The scenario's `terminals`, as one snapshot each time the directory reloads. */
  override fun terminalMetadata(): Flow<TerminalMetadataStreamEvent> = loaded
    .filterNotNull()
    .map { scenario -> TerminalMetadataStreamEvent.Snapshot(terminals = scenario.terminals) }

  override fun vcsStatus(cwd: String): Flow<VcsStatusStreamEvent> = currentRef.map { ref ->
    val local = VcsStatusLocalResult(
      isRepo = true,
      hasPrimaryRemote = true,
      isDefaultRef = ref == "main",
      refName = ref,
      hasWorkingTreeChanges = true,
      workingTree = VcsStatusLocalResult.WorkingTree(
        files = listOf(
          VcsStatusLocalResult.WorkingTree.File("src/main/kotlin/App.kt", 3, 1),
          VcsStatusLocalResult.WorkingTree.File("README.md", 1, 0),
        ),
        insertions = 4,
        deletions = 1,
      ),
    )
    val remote =
      VcsStatusRemoteResult(hasUpstream = true, aheadCount = 2, behindCount = 1, pr = null)
    // A snapshot per switch; the flow never ends, like a live subscription
    VcsStatusStreamEvent.Snapshot(local = local, remote = remote) as VcsStatusStreamEvent
  }

  /** The scenario's `discoveredServers` less the stopped ones, scanned again on every change. */
  override fun discoveredLocalServers(): Flow<DiscoveredLocalServerList> =
    combine(loaded.filterNotNull(), stoppedServers) { scenario, stopped ->
      DiscoveredLocalServerList(
        servers = scenario.discoveredServers.filter { serverKey(it) !in stopped },
        scannedAt = Instant.now().toString(),
      )
    }

  /** After a moment so the button spins; a server that's gone is upstream's `not-found`. */
  override suspend fun stopLocalServer(input: PreviewStopLocalServerInput) {
    delay(STOP_SERVER_MILLIS)
    val running: Boolean = loaded.value?.discoveredServers.orEmpty().any { server ->
      server.pid == input.pid && server.port == input.port &&
        serverKey(server) !in stoppedServers.value
    }
    if (!running) {
      val message: String = previewStopLocalServerErrorMessage("not-found").orEmpty()
      throw T3Exception.Rpc("PreviewStopLocalServerError", message)
    }
    stoppedServers.update { stopped -> stopped + "${input.pid}:${input.port}" }
  }

  override suspend fun createUploadUrl(
    input: AttachmentCreateUploadUrlInput,
  ): AttachmentCreateUploadUrlResult {
    val id: Long = sequence.incrementAndGet()
    minted += id.toString()
    return AttachmentCreateUploadUrlResult(
      attachmentId = "att_fixture_$id",
      relativeUrl = "$UPLOAD_PATH$id",
      expiresAt = (System.currentTimeMillis() + UPLOAD_URL_TTL_MILLIS).toDouble(),
    )
  }

  // Slow enough to watch the chip's progress climb, and a refusal to design the failed chip
  // against
  override suspend fun upload(
    relativeUrl: String,
    mimeType: String,
    bytes: ByteArray,
    onProgress: (sent: Long) -> Unit,
  ) {
    for (step in 1..UPLOAD_STEPS) {
      delay(UPLOAD_MILLIS / UPLOAD_STEPS)
      onProgress(bytes.size.toLong() * step / UPLOAD_STEPS)
    }
    if (relativeUrl.removePrefix(UPLOAD_PATH) !in minted) {
      throw T3Exception.Transport("Upload rejected (404): no such attachment")
    }
    if (bytes.size > UPLOAD_MAX_BYTES) {
      throw T3Exception.Transport("Upload rejected (413): the fixture server takes up to 1 MiB")
    }
    uploaded["att_fixture_${relativeUrl.removePrefix(UPLOAD_PATH)}"] = bytes
  }

  override suspend fun deleteAttachment(attachmentId: String) {
    minted -= attachmentId.removePrefix("att_fixture_")
    uploaded -= attachmentId
  }

  /**
   * An attachment uploaded this session, else the scenario's `attachments/<id>.<ext>`, read on
   * each call so a swapped picture shows on the next fetch.
   */
  override suspend fun attachment(attachmentId: String): ByteArray {
    uploaded[attachmentId]?.let { return it }
    val file: Path? = withContext(Dispatchers.IO) {
      val folder: Path = directory.resolve(ATTACHMENTS_DIR)
      if (!Files.isDirectory(folder)) return@withContext null
      Files.list(folder).use { stream ->
        stream.filter { it.isRegularFile() && it.nameWithoutExtension == attachmentId }
          .findFirst()
          .orElse(null)
      }
    }
    file ?: throw T3Exception.Transport("Attachment not found (404): $attachmentId")
    return withContext(Dispatchers.IO) { Files.readAllBytes(file) }
  }

  /** Whether [attachmentId] was minted and not deleted since. */
  fun holds(attachmentId: String): Boolean = attachmentId.removePrefix("att_fixture_") in minted

  /** The scenario's file for [attachmentId]: `attachments/<id>.<ext>`, else `assets/<id>.<ext>`. */
  private fun attachmentFile(attachmentId: String): Path? {
    for (folder: String in listOf(ATTACHMENTS_DIR, ASSETS_DIR)) {
      val dir: Path = directory.resolve(folder)
      if (!Files.isDirectory(dir)) continue
      val found: Path? = Files.list(dir).use { stream ->
        stream.filter { it.isRegularFile() && it.nameWithoutExtension == attachmentId }
          .findFirst()
          .orElse(null)
      }
      if (found != null) return found
    }
    return null
  }

  /** The fixture asset server, started by the first [attachmentUrl], stopped with [scope]. */
  private val assetServer: HttpServer by lazy {
    val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/") { exchange: HttpExchange -> serveAsset(exchange) }
    server.start()
    scope.coroutineContext[Job]?.invokeOnCompletion { server.stop(0) }
    log.info("Fixture asset server on http://127.0.0.1:${server.address.port}")
    server
  }

  private fun serveAsset(exchange: HttpExchange) {
    exchange.use {
      val id: String = exchange.requestURI.path.trimStart('/').substringBefore('/')
      val file: Path? = attachmentFile(id)
      if (file == null) {
        exchange.sendResponseHeaders(404, -1)
        return
      }
      val bytes: ByteArray = Files.readAllBytes(file)
      val type: String = when (file.extension.lowercase()) {
        "html", "htm" -> "text/html; charset=utf-8"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "json" -> "application/json"
        else -> "application/octet-stream"
      }
      exchange.responseHeaders.add("Content-Type", type)
      // What the server puts on an attachment it serves inline, assetRoutes upstream
      exchange.responseHeaders.add(
        "Content-Security-Policy",
        "sandbox allow-scripts allow-forms allow-popups allow-downloads",
      )
      exchange.responseHeaders.add("Cache-Control", "no-store")
      exchange.sendResponseHeaders(200, bytes.size.toLong())
      exchange.responseBody.write(bytes)
    }
  }

  /**
   * A URL on the fixture asset server, where a frame can load the scenario's
   * `attachments/<id>.<ext>` or `assets/<id>.<ext>`, with the CSP header the real server sends.
   * The query carries what the real mint takes, so a scenario can be read off the log.
   */
  override suspend fun attachmentUrl(
    attachmentId: String,
    fileName: String?,
    mimeType: String?,
    disposition: String?,
    renderIntent: String?,
  ): String {
    attachmentFile(attachmentId)
      ?: throw T3Exception.Transport("Attachment not found (404): $attachmentId")
    val port: Int = withContext(Dispatchers.IO) { assetServer.address.port }
    val query: String = listOfNotNull(
      fileName?.let { "fileName=${URLEncoder.encode(it, Charsets.UTF_8)}" },
      renderIntent?.let { "renderIntent=$it" },
    ).joinToString("&")
    return "http://127.0.0.1:$port/${URLEncoder.encode(attachmentId, Charsets.UTF_8)}" +
      if (query.isEmpty()) "" else "?$query"
  }

  /** Every tool is callable and read-only, so the harness app runs without a dialog. */
  override suspend fun mcpAppToolInfo(input: McpAppToolInfoInput): McpAppToolInfo =
    McpAppToolInfo(callable = true, readOnly = true, title = input.name)

  /** Echoes the call as a text block, so the app shows the round trip. */
  override suspend fun mcpAppCallTool(input: McpAppCallToolInput): McpAppCallToolResult {
    delay(300.milliseconds)
    val text: String = "Fixture ran ${input.name} with ${input.arguments}"
    return McpAppCallToolResult(
      content = listOf(
        buildJsonObject {
          put("type", "text")
          put("text", text)
        },
      ),
      structuredContent = buildJsonObject {
        put("tool", input.name)
        put("echo", input.arguments)
      },
    )
  }

  override suspend fun mcpAppReadResource(
    input: McpAppReadResourceInput,
  ): McpAppReadResourceResult = McpAppReadResourceResult(
    contents = listOf(
      buildJsonObject {
        put("uri", input.uri)
        put("mimeType", "text/plain")
        put("text", "Fixture resource at ${input.uri}")
      },
    ),
  )

  override suspend fun mcpAppUpdateModelContext(input: McpAppUpdateModelContextInput) {
    val context: Any? = input.structuredContent ?: input.content
    log.info("Fixture model context for ${input.itemId}: $context")
  }

  override suspend fun persistAttachments(
    input: PersistChatAttachmentsInput,
  ): PersistChatAttachmentsResult {
    val attachments: List<ChatImageAttachment> = input.attachments.map { upload ->
      ChatImageAttachment(
        id = upload.id ?: "att_fixture_${sequence.incrementAndGet()}",
        name = upload.name,
        mimeType = upload.mimeType,
        sizeBytes = upload.sizeBytes,
      )
    }
    return PersistChatAttachmentsResult(attachments)
  }

  override suspend fun serverInfo(): ServerInfo = ServerInfo(
    // Codex shows Plan/Build and takes two runtime modes; Claude hides the toggle and takes all
    // four. Switch a thread's model to see one or the other.
    providers = listOf(
      provider(
        instanceId = "codex",
        driver = "codex",
        displayName = "Codex",
        showInteractionModeToggle = true,
        supportedRuntimeModes = listOf("approval-required", "full-access"),
        plan = "Plus",
        models = listOf(
          model("gpt-5", "GPT-5", capabilities = CODEX_TRAITS),
          model("gpt-5-mini", "GPT-5 mini", badge = "new", capabilities = CODEX_TRAITS),
          model("gpt-5-codex", "GPT-5 Codex", shortName = "Codex", capabilities = CODEX_TRAITS),
          model("gpt-4.1", "GPT-4.1", isLegacy = true),
          model("o3", "o3", isLegacy = true),
        ),
      ),
      // Claude can `/compact`, so its threads offer "Compact context" and compact-before-send
      provider(
        instanceId = "claude",
        driver = "claudeAgent",
        displayName = "Claude",
        showInteractionModeToggle = false,
        plan = "Max",
        // Real names; the trigger says "Opus 5.5" and "Sonnet 4.5", `resolveModelShortName`
        models = listOf(
          model("opus", "Claude Opus 5.5", capabilities = CLAUDE_TRAITS),
          model("sonnet", "Claude Sonnet 4.5", capabilities = CLAUDE_TRAITS),
        ),
        slashCommands = listOf(ServerProviderSlashCommand("compact", "Summarize the history")),
      ),
      // Other families' models: "Claude Sonnet 4.5" reads "Sonnet 4.5" here too, but
      // "Gemini 3 Pro" stays whole, "3 Pro" doesn't name a model without Gemini's icon
      provider(
        instanceId = "cursor",
        driver = "cursor",
        displayName = "Cursor",
        showInteractionModeToggle = false,
        models = listOf(
          model("composer-1", "Composer 1"),
          model("claude-4.5-sonnet", "Claude Sonnet 4.5"),
          model("gemini-3-pro", "Gemini 3 Pro"),
        ),
      ),
      // Not signed in, so the picker's sidebar dims it and lists none of its models
      provider(
        instanceId = "grok",
        driver = "grok",
        displayName = "Grok",
        showInteractionModeToggle = false,
        status = "error",
        message = "Run `grok login` to sign in.",
        models = listOf(model("grok-4", "Grok 4")),
      ),
    ),
    serverResolvedCommandContext = true,
    capabilities = setOf(
      THREAD_SETTLEMENT,
      THREAD_AUTO_SETTLE_OPT_OUT,
      THREAD_SNOOZE,
      THREAD_TITLE_REGENERATION,
      THREAD_PINNING,
      THREAD_PIN_REORDER,
      THREAD_ACTIVE_REORDER,
      PULL_REQUESTS,
    ) + loaded.value?.capabilities.orEmpty(),
    environmentLabel = "Fixture MacBook",
    environmentId = FIXTURE_ENVIRONMENT_ID,
    machine = "laptop",
    // `defaultProjectScripts`: what Decompose-Router, with no scripts of its own, inherits
    scriptSettings = ProjectScriptSettings(
      defaultProjectScripts = listOf(
        ProjectScript(
          id = "scr_01JC5M0DEFAULTLINT",
          name = "Lint",
          command = "./gradlew check",
          icon = "lint",
          runOnWorktreeCreate = false,
        ),
      ),
    ),
    snoozePresets = loaded.value?.snoozePresets ?: DEFAULT_SNOOZE_PRESETS,
    // Supervised by default, so most demo threads hide the permissions chip and the full access
    // ones show it
    runtimeSettings = ProjectRuntimeSettings(defaultRuntimeMode = "approval-required"),
  ).let { info -> info.copy(providers = info.providers.map(::withSkills)) }

  /**
   * [provider] with the scenario's `providerSkills`, `providerWorkspaceSnapshots` and
   * `providerUsageLimits` for it,
   * and the snapshots [refreshProviders] took since the directory loaded on top, by cwd.
   */
  private fun withSkills(provider: ServerProvider): ServerProvider {
    val scenario: Scenario = loaded.value ?: return provider
    val scripted: List<ServerProviderWorkspaceSnapshot> =
      scenario.providerWorkspaceSnapshots[provider.instanceId].orEmpty()
    val refreshed: Map<String, ServerProviderWorkspaceSnapshot> =
      refreshedSnapshots[provider.instanceId].orEmpty()
    val snapshots: List<ServerProviderWorkspaceSnapshot> =
      scripted.map { snapshot -> refreshed[snapshot.cwd] ?: snapshot } +
        refreshed.values.filter { snapshot -> scripted.none { it.cwd == snapshot.cwd } }
    return provider.copy(
      skills = scenario.providerSkills[provider.instanceId] ?: provider.skills,
      workspaceSnapshots = snapshots,
      usageLimits = scenario.providerUsageLimits[provider.instanceId]?.let(::rolledForward),
    )
  }

  /** [limits] with every window that has reset moved on to its next reset. */
  private fun rolledForward(limits: ServerProviderUsageLimits): ServerProviderUsageLimits {
    val now: Instant = Instant.now()
    return limits.copy(
      windows = limits.windows.map { window ->
        val resetsAt: Instant = window?.resetsAt?.let(Instant::parse) ?: return@map window
        val minutes: Long = window.windowDurationMins?.takeIf { it > 0 } ?: return@map window
        var next: Instant = resetsAt
        while (!next.isAfter(now)) next = next.plusSeconds(minutes * 60)
        window.copy(resetsAt = next.toString())
      },
    )
  }

  /**
   * After a short scan, stamps the snapshot for [cwd] as checked now: the scenario's skills for
   * it, or the machine's for a cwd the scenario has no snapshot for.
   */
  override suspend fun refreshProviders(instanceId: String?, cwd: String?): List<ServerProvider> {
    delay(PROVIDER_SCAN_MILLIS)
    if (instanceId != null && cwd != null) {
      val current: ServerProvider? = serverInfo().providers.find { it.instanceId == instanceId }
      val existing: ServerProviderWorkspaceSnapshot? =
        current?.workspaceSnapshots?.find { it.cwd == cwd }
      val snapshot = ServerProviderWorkspaceSnapshot(
        cwd = cwd,
        checkedAt = Instant.now().toString(),
        slashCommands = existing?.slashCommands ?: current?.slashCommands.orEmpty(),
        skills = existing?.skills ?: current?.skills.orEmpty(),
      )
      refreshedSnapshots.compute(instanceId) { _, byCwd -> byCwd.orEmpty() + (cwd to snapshot) }
    }
    return serverInfo().providers
  }

  override fun connect() {
    online.value = true
  }

  override fun disconnect() {
    online.value = false
  }

  private fun poll() {
    val files: List<Path>
    val stamp: List<Pair<String, Long>>
    try {
      files = Files.list(directory).use { stream ->
        stream.filter { it.isRegularFile() && it.extension == "json" }.toList().sortedBy { it.name }
      }
      stamp = files.map { it.name to it.getLastModifiedTime().toMillis() }
    } catch (e: Exception) {
      log.warn("Can't list fixtures in $directory", e)
      return
    }
    if (stamp == loadedStamp) return
    loadedStamp = stamp
    replies.values.forEach { it.cancel() }
    replies.clear()
    // The sequence only moves forward, or a sent message waiting on it would never retire
    overlay.value = Overlay(sequence = sequence.get())
    refreshedSnapshots.clear()
    stoppedServers.value = emptySet()
    transitions?.cancel()
    val scenario: Scenario = load(files)
    loaded.value = scenario
    transitions = play(scenario.transitions)
  }

  /** Each thread's transitions in order, every one laid over its row and stamping `updatedAt`. */
  private fun play(transitions: Map<String, List<FixtureTransition>>): Job = scope.launch {
    transitions.forEach { (threadId, steps) ->
      launch {
        steps.forEach { step ->
          delay(step.after)
          updateRow(threadId) { row -> row.with(step.fields, Instant.now().toString()) }
        }
      }
    }
  }

  private fun load(files: List<Path>): Scenario {
    val parts: List<Scenario> = files.map { file ->
      try {
        Scenario.decode(file.readText())
      } catch (e: Exception) {
        log.warn("Can't decode fixture ${file.name}", e)
        return Scenario.failed(file.name, e.message ?: e.javaClass.simpleName)
      }
    }
    return Scenario.merge(parts)
  }
}

private const val REPLY_STEP_MILLIS: Long = 600

/** How long the fixture's provider rescan takes. */
private const val PROVIDER_SCAN_MILLIS: Long = 400

/** How long the fake `pullRequests.list` and `pullRequests.detail` take. */
private const val PULL_REQUEST_LOOKUP_MILLIS: Long = 250

/** How long `orchestration.getArchivedShellSnapshot` takes in fixture mode. */
private const val ARCHIVED_SNAPSHOT_MILLIS: Long = 400

/** How long the fake `preview.stopLocalServer` takes. */
private const val STOP_SERVER_MILLIS: Long = 800

/** How long the fake `projects.searchEntries` takes. */
private const val SEARCH_ENTRIES_MILLIS: Long = 150

/** How long a scheduled task's run now stays running. */
private const val SCHEDULED_RUN_MILLIS: Long = 2_000
/** How long the fake `device.list` rescan takes. */
private const val DEVICE_SCAN_MILLIS: Long = 300

/** Upstream's `LOCAL_DEVICE_HOST_ID`, the host a device target without one means. */
private const val LOCAL_DEVICE_HOST_ID: String = "local"

/** The scenario's device state, or a server with device support off when it has none. */
private fun deviceStateOf(scenario: Scenario?): DeviceServiceState = scenario?.deviceState
  ?: DeviceServiceState(
    hostStatus = "disabled",
    hostStatuses = emptyMap(),
    devices = emptyList(),
    sessions = emptyList(),
    onboardingCompleted = false,
    agentAccessEnabled = false,
    hubBasePath = "",
    revision = 0,
    hosts = emptyList(),
  )

/** The fixture server's `environment.environmentId`. */
const val FIXTURE_ENVIRONMENT_ID: String = "env_fixture"

/** How long the fixture keeps a finished worktree setup before answering null. */
private const val SETUP_GRACE_MILLIS: Long = 30_000

/** How long the fixture's title generator takes, and the mark it leaves on the title. */
private val TITLE_REGENERATION: Duration = 2.seconds

/** How long a message search takes in fixture mode. */
private val SEARCH_LATENCY: Duration = 800.milliseconds
private const val REGENERATED: String = " (regenerated)"

/** Item statuses that are still going; an interrupt cancels them. */
private val IN_FLIGHT: Set<String> = setOf("pending", "running", "waiting")

/** Run statuses a send queues behind, `ACTIVE_RUN_STATUSES` in threadWorkflows.ts:14. */
private val ACTIVE_RUN: Set<String> = setOf("preparing", "starting", "running", "waiting")

private const val QUEUED_RUN_START_REFUSED: String =
  "A queued user message can only be sent now while the thread is stopped."

/** This row with [fields] laid over it, through its JSON, updated at [now] unless they say. */
private fun Thread.with(fields: JsonObject, now: String): Thread {
  val json: JsonObject = T3Json.encodeToJsonElement(Thread.serializer(), this).jsonObject
  val updated: Map<String, JsonElement> = json + ("updatedAt" to JsonPrimitive(now)) + fields
  return T3Json.decodeFromJsonElement(Thread.serializer(), JsonObject(updated))
}

/** [item], whatever its type, closed as cancelled at [now], through its JSON to stay generic. */
private fun cancelled(item: TurnItem, now: String): TurnItem {
  val json: JsonObject = T3Json.encodeToJsonElement(TurnItem.serializer(), item).jsonObject
  val closed: Map<String, JsonElement> = buildMap {
    putAll(json)
    put("status", JsonPrimitive("cancelled"))
    put("completedAt", JsonPrimitive(now))
    put("updatedAt", JsonPrimitive(now))
    if ("streaming" in json) put("streaming", JsonPrimitive(false))
  }
  return T3Json.decodeFromJsonElement(TurnItem.serializer(), JsonObject(closed))
}

/**
 * The command's answer attachment as the item's. The known ones are the same classes, both
 * interfaces on `ChatImageAttachment` and `ChatFileAttachment`; only Unknown needs a copy.
 */
private fun answerAttachment(
  attachment: Command.RuntimeRequestRespond.AttachmentsByQuestionIdItem,
): UserInputAttachmentAnswerPayload.AttachmentsByQuestionIdItem = when (attachment) {
  is ChatImageAttachment -> attachment
  is ChatFileAttachment -> attachment
  is Command.RuntimeRequestRespond.AttachmentsByQuestionIdItem.Unknown ->
    UserInputAttachmentAnswerPayload.AttachmentsByQuestionIdItem.Unknown(
      type = attachment.type,
      id = attachment.id,
      name = attachment.name,
      mimeType = attachment.mimeType,
      sizeBytes = attachment.sizeBytes,
      raw = attachment.raw,
    )
}

// Upstream's ATTACHMENT_UPLOAD_URL_TTL_MS, contracts/src/assets.ts
private const val UPLOAD_URL_TTL_MILLIS: Long = 10 * 60_000
private const val UPLOAD_MILLIS: Long = 1500
private const val UPLOAD_STEPS: Int = 10
private const val UPLOAD_MAX_BYTES: Int = 1024 * 1024
private const val UPLOAD_PATH: String = "/api/attachments/fixture/"

/** Where a scenario keeps the pictures its messages attach, named by attachment id. */
private const val ATTACHMENTS_DIR: String = "attachments"

/** Where a scenario keeps the pages its rich output rows load (#83). */
private const val ASSETS_DIR: String = "assets"

private fun provider(
  instanceId: String,
  driver: String,
  displayName: String,
  showInteractionModeToggle: Boolean,
  supportedRuntimeModes: List<String>? = null,
  models: List<ServerProviderModel>,
  slashCommands: List<ServerProviderSlashCommand>? = null,
  status: String = "ready",
  message: String? = null,
  plan: String? = null,
): ServerProvider = ServerProvider(
  instanceId = instanceId,
  driver = driver,
  displayName = displayName,
  showInteractionModeToggle = showInteractionModeToggle,
  supportedRuntimeModes = supportedRuntimeModes,
  enabled = true,
  installed = true,
  version = "fixture",
  status = status,
  auth = ServerProviderAuth(status = "authenticated", label = plan),
  checkedAt = "2026-10-19T06:00:00.000Z",
  message = message,
  models = models,
  slashCommands = slashCommands,
)

private fun model(
  slug: String,
  name: String,
  badge: String? = null,
  isLegacy: Boolean? = null,
  capabilities: ModelCapabilities? = null,
  shortName: String? = null,
): ServerProviderModel = ServerProviderModel(
  slug = slug,
  name = name,
  shortName = shortName,
  badge = badge,
  isCustom = false,
  isLegacy = isLegacy,
  capabilities = capabilities,
)

/** Codex's reasoning effort, for the traits picker. */
private val CODEX_TRAITS: ModelCapabilities = ModelCapabilities(
  optionDescriptors = listOf(
    SelectProviderOptionDescriptor(
      id = "reasoningEffort",
      label = "Reasoning effort",
      options = listOf(
        ProviderOptionChoice("low", "Low"),
        ProviderOptionChoice("medium", "Medium", isDefault = true),
        ProviderOptionChoice("high", "High"),
      ),
    ),
  ),
)

/** Claude's effort, with Ultrathink going into the prompt, and fast mode. */
private val CLAUDE_TRAITS: ModelCapabilities = ModelCapabilities(
  optionDescriptors = listOf(
    SelectProviderOptionDescriptor(
      id = "effort",
      label = "Effort",
      options = listOf(
        ProviderOptionChoice("low", "Low"),
        ProviderOptionChoice("medium", "Medium"),
        ProviderOptionChoice("high", "High", isDefault = true),
        ProviderOptionChoice("max", "Max", description = "Deepest reasoning, slowest replies"),
        ProviderOptionChoice("ultrathink", "Ultrathink"),
      ),
      promptInjectedValues = listOf("ultrathink"),
    ),
    BooleanProviderOptionDescriptor(id = "fastMode", label = "Fast mode", currentValue = false),
  ),
)

private val PATCH: String = """
  diff --git a/src/main/kotlin/App.kt b/src/main/kotlin/App.kt
  --- a/src/main/kotlin/App.kt
  +++ b/src/main/kotlin/App.kt
  @@ -1,3 +1,4 @@
   fun main() {
  -  println("hello")
  +  val name: String = "fixture"
  +  println("hello, ${'$'}name")
   }

""".trimIndent()

/** [selection] on this row, and its instance as the row's provider. */
private fun Thread.withModel(selection: ModelSelection, now: String): Thread = copy(
  modelSelection = selection,
  providerInstanceId = selection.instance ?: providerInstanceId,
  updatedAt = now,
)
