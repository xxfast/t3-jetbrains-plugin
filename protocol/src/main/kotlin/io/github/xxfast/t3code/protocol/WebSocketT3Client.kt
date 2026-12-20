package io.github.xxfast.t3code.protocol

import io.github.xxfast.t3code.protocol.generated.AttachmentCreateUploadUrlInput
import io.github.xxfast.t3code.protocol.generated.AttachmentCreateUploadUrlResult
import io.github.xxfast.t3code.protocol.generated.DeviceDetail
import io.github.xxfast.t3code.protocol.generated.DeviceDetailInput
import io.github.xxfast.t3code.protocol.generated.DeviceListInput
import io.github.xxfast.t3code.protocol.generated.DeviceServiceState
import io.github.xxfast.t3code.protocol.generated.DiscoveredLocalServerList
import io.github.xxfast.t3code.protocol.generated.DispatchCommandResult
import io.github.xxfast.t3code.protocol.generated.McpAppCallToolInput
import io.github.xxfast.t3code.protocol.generated.McpAppCallToolResult
import io.github.xxfast.t3code.protocol.generated.McpAppReadResourceInput
import io.github.xxfast.t3code.protocol.generated.McpAppReadResourceResult
import io.github.xxfast.t3code.protocol.generated.McpAppToolInfo
import io.github.xxfast.t3code.protocol.generated.McpAppToolInfoInput
import io.github.xxfast.t3code.protocol.generated.McpAppUpdateModelContextInput
import io.github.xxfast.t3code.protocol.generated.ModelSelection
import io.github.xxfast.t3code.protocol.generated.PersistChatAttachmentsInput
import io.github.xxfast.t3code.protocol.generated.PersistChatAttachmentsResult
import io.github.xxfast.t3code.protocol.generated.PlanArtifact as GenPlanArtifact
import io.github.xxfast.t3code.protocol.generated.PlanArtifactSerializer
import io.github.xxfast.t3code.protocol.generated.PreviewListInput
import io.github.xxfast.t3code.protocol.generated.PreviewListResult
import io.github.xxfast.t3code.protocol.generated.PreviewStopLocalServerInput
import io.github.xxfast.t3code.protocol.generated.TurnItem as GenTurnItem
import io.github.xxfast.t3code.protocol.generated.ProjectSearchEntriesInput
import io.github.xxfast.t3code.protocol.generated.ProjectScript
import io.github.xxfast.t3code.protocol.generated.ProjectSearchEntriesResult
import io.github.xxfast.t3code.protocol.generated.PullRequestChecks
import io.github.xxfast.t3code.protocol.generated.PullRequestDetail
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffFileContentsInput
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffFileContentsResult
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffInput
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffResult
import io.github.xxfast.t3code.protocol.generated.PullRequestListInput
import io.github.xxfast.t3code.protocol.generated.PullRequestListResult
import io.github.xxfast.t3code.protocol.generated.PullRequestRef
import io.github.xxfast.t3code.protocol.generated.RunOutputSubmitted
import io.github.xxfast.t3code.protocol.generated.ScheduledTask
import io.github.xxfast.t3code.protocol.generated.ScheduledTaskMutationResult
import io.github.xxfast.t3code.protocol.generated.ScheduledTaskRunNowInput
import io.github.xxfast.t3code.protocol.generated.ScheduledTaskRunNowResult
import io.github.xxfast.t3code.protocol.generated.ScheduledTaskSetEnabledInput
import io.github.xxfast.t3code.protocol.generated.SecretRequestAnswerInput
import io.github.xxfast.t3code.protocol.generated.ServerProvider
import io.github.xxfast.t3code.protocol.generated.TerminalAttachInput
import io.github.xxfast.t3code.protocol.generated.TerminalAttachStreamEvent
import io.github.xxfast.t3code.protocol.generated.TerminalMetadataStreamEvent
import io.github.xxfast.t3code.protocol.generated.ThreadLaunchInput
import io.github.xxfast.t3code.protocol.generated.ThreadLaunchResult
import io.github.xxfast.t3code.protocol.generated.ProjectMutation
import io.github.xxfast.t3code.protocol.generated.SearchThreadsInput
import io.github.xxfast.t3code.protocol.generated.SearchThreadsResult
import io.github.xxfast.t3code.protocol.generated.VcsListRefsInput
import io.github.xxfast.t3code.protocol.generated.VcsListRefsResult
import io.github.xxfast.t3code.protocol.generated.VcsCreateRefInput
import io.github.xxfast.t3code.protocol.generated.VcsCreateRefResult
import io.github.xxfast.t3code.protocol.generated.VcsSwitchRefInput
import io.github.xxfast.t3code.protocol.generated.VcsSwitchRefResult
import io.github.xxfast.t3code.protocol.generated.VcsStatusStreamEvent
import io.github.xxfast.t3code.protocol.generated.WorktreeSetupCancelResult
import io.github.xxfast.t3code.protocol.generated.WorktreeSetupSnapshot
import java.io.IOException
import java.net.URI
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpClient
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.future.await
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** The real [T3Client]: HTTP for the handshake, one Effect RPC socket for everything else. */
public class WebSocketT3Client internal constructor(
  private val auth: suspend () -> T3Auth,
  private val socketUri: suspend () -> URI,
  private val credential: suspend () -> Credential?,
  private val scope: CoroutineScope,
  private val http: HttpClient,
) : T3Client {
  /** [baseUrl] is read on every connection attempt, so a settings change lands on reconnect. */
  public constructor(
    baseUrl: suspend () -> String,
    credential: suspend () -> Credential?,
    scope: CoroutineScope,
    http: HttpClient = defaultHttpClient(),
  ) : this(
    auth = { T3Auth(baseUrl(), http) },
    socketUri = { URI("${baseUrl().trimEnd('/').replaceFirst("http", "ws")}$SOCKET_PATH") },
    credential = credential,
    scope = scope,
    http = http,
  )

  private val _connection: MutableStateFlow<ConnectionState> =
    MutableStateFlow(ConnectionState.Disconnected)
  private val _projects: MutableStateFlow<List<Project>> = MutableStateFlow(emptyList())
  private val _threads: MutableStateFlow<List<Thread>> = MutableStateFlow(emptyList())
  private val active: MutableStateFlow<RpcConnection?> = MutableStateFlow(null)
  private var job: Job? = null

  /** [serverInfo] for the connection it was fetched on. */
  @Volatile private var info: Pair<RpcConnection, ServerInfo>? = null

  override val connection: StateFlow<ConnectionState> = _connection.asStateFlow()
  override val projects: StateFlow<List<Project>> = _projects.asStateFlow()
  override val threads: StateFlow<List<Thread>> = _threads.asStateFlow()

  @Synchronized
  override fun connect() {
    val previous: Job? = job
    job = scope.launch {
      previous?.cancelAndJoin()
      run()
    }
  }

  @Synchronized
  override fun disconnect() {
    job?.cancel()
    job = null
    _connection.value = ConnectionState.Disconnected
  }

  override fun thread(id: String): Flow<ThreadView> = flow {
    val payload: JsonObject = buildJsonObject { put("threadId", id) }
    // A resubscription starts with a snapshot, and reduce() builds a fresh view from any snapshot
    var view: ThreadView? = null
    resubscribing("orchestration.subscribeThread", payload, JsonObject.serializer())
      .collect { item ->
        val next: ThreadView = reduce(view, id, item) ?: return@collect
        view = next
        emit(next)
      }
  }

  override suspend fun readFile(cwd: String, path: String): FileContents {
    val payload: JsonObject = buildJsonObject {
      put("cwd", cwd)
      put("relativePath", path)
    }
    return decode(FileContents.serializer(), call("projects.readFile", payload))
  }

  override suspend fun projectFavicon(cwd: String, path: String?): ByteArray? {
    val payload: JsonObject = buildJsonObject {
      putJsonObject("resource") {
        put("_tag", "project-favicon")
        put("cwd", cwd)
        if (path != null) put("path", path)
      }
    }
    val relative: String =
      (call("assets.createUrl", payload) as? JsonObject)?.string("relativeUrl") ?: return null
    // Upstream's marker for "this project has no favicon", see shared/projectFavicon.ts
    if (relative.substringAfterLast('/') == "project-favicon-missing") return null
    val request: HttpRequest = asset(relative).GET().build()
    return send(request, relative).takeIf { it.isNotEmpty() }
  }

  override suspend fun attachment(attachmentId: String): ByteArray {
    val payload: JsonObject = buildJsonObject {
      putJsonObject("resource") {
        put("_tag", "attachment")
        put("attachmentId", attachmentId)
      }
    }
    val relative: String = (call("assets.createUrl", payload) as? JsonObject)
      ?.string("relativeUrl")
      ?: throw T3Exception.Transport("No URL for attachment $attachmentId")
    return send(asset(relative).GET().build(), relative)
  }

  override suspend fun attachmentUrl(
    attachmentId: String,
    fileName: String?,
    mimeType: String?,
    disposition: String?,
    renderIntent: String?,
  ): String {
    val payload: JsonObject = buildJsonObject {
      putJsonObject("resource") {
        put("_tag", "attachment")
        put("attachmentId", attachmentId)
        if (fileName != null) put("fileName", fileName)
        if (mimeType != null) put("mimeType", mimeType)
        if (disposition != null) put("disposition", disposition)
        if (renderIntent != null) put("renderIntent", renderIntent)
      }
    }
    val relative: String = (call("assets.createUrl", payload) as? JsonObject)
      ?.string("relativeUrl")
      ?: throw T3Exception.Transport("No URL for attachment $attachmentId")
    return assetBase() + relative
  }

  override suspend fun mcpAppCallTool(input: McpAppCallToolInput): McpAppCallToolResult {
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(McpAppCallToolInput.serializer(), input)
    return decode(McpAppCallToolResult.serializer(), call("mcpApps.callTool", payload))
  }

  override suspend fun mcpAppToolInfo(input: McpAppToolInfoInput): McpAppToolInfo {
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(McpAppToolInfoInput.serializer(), input)
    return decode(McpAppToolInfo.serializer(), call("mcpApps.toolInfo", payload))
  }

  override suspend fun mcpAppReadResource(
    input: McpAppReadResourceInput,
  ): McpAppReadResourceResult {
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(McpAppReadResourceInput.serializer(), input)
    return decode(McpAppReadResourceResult.serializer(), call("mcpApps.readResource", payload))
  }

  override suspend fun mcpAppUpdateModelContext(input: McpAppUpdateModelContextInput) {
    val payload: JsonElement =
      T3Json.encodeToJsonElement(McpAppUpdateModelContextInput.serializer(), input)
    call("mcpApps.updateModelContext", payload)
  }

  override suspend fun dispatch(command: OrchestrationV2Command): Long {
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(OrchestrationV2Command.serializer(), command)
    val result: JsonElement = call("orchestration.dispatchCommand", payload)
    return decode(DispatchCommandResult.serializer(), result).sequence
  }

  override suspend fun answerSecretRequest(
    input: SecretRequestAnswerInput,
  ) {
    try {
      val payload: JsonElement = T3Json.encodeToJsonElement(
        SecretRequestAnswerInput.serializer(), input,
      )
      // Keep failures out of connection state too: an untrusted error may echo the input.
      val rpc: RpcConnection = active.value ?: throw T3Exception.Transport("Not connected")
      rpc.call("secrets.answerRequest", payload)
    } catch (e: CancellationException) {
      throw CancellationException("Secret request interrupted")
    } catch (_: Exception) {
      // No cause: callers may log the exception or display it in a notification.
      throw T3Exception.Transport("Could not answer the request. Try again.")
    }
  }

  override suspend fun launchThread(input: ThreadLaunchInput): ThreadLaunchResult {
    val payload: JsonElement = T3JsonOut.encodeToJsonElement(ThreadLaunchInput.serializer(), input)
    val result: JsonElement = call("orchestration.launchThread", payload)
    return decode(ThreadLaunchResult.serializer(), result)
  }

  override fun worktreeSetup(threadId: String): Flow<WorktreeSetupSnapshot?> {
    val payload: JsonObject = buildJsonObject { put("threadId", threadId) }
    // The event is `NullOr(snapshot)`, so null is a value here, not a decode failure
    return resubscribing("subscribeWorktreeSetup", payload, JsonElement.serializer())
      .map { element ->
        if (element is JsonNull) null else decodeOrNull(WorktreeSetupSnapshot.serializer(), element)
      }
  }

  override suspend fun worktreeSetupCancel(threadId: String): Boolean {
    val payload: JsonObject = buildJsonObject { put("threadId", threadId) }
    val result: JsonElement = call("worktreeSetup.cancel", payload)
    return decode(WorktreeSetupCancelResult.serializer(), result).cancelled
  }

  override suspend fun searchEntries(
    input: ProjectSearchEntriesInput,
  ): ProjectSearchEntriesResult {
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(ProjectSearchEntriesInput.serializer(), input)
    return decode(ProjectSearchEntriesResult.serializer(), call("projects.searchEntries", payload))
  }

  override suspend fun pullRequests(input: PullRequestListInput): PullRequestListResult {
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(PullRequestListInput.serializer(), input)
    return decode(PullRequestListResult.serializer(), call("pullRequests.list", payload))
  }

  override suspend fun pullRequestDetail(ref: PullRequestRef): PullRequestDetail {
    val payload: JsonElement = T3JsonOut.encodeToJsonElement(PullRequestRef.serializer(), ref)
    return decode(PullRequestDetail.serializer(), call("pullRequests.detail", payload))
  }

  override suspend fun archivedShellSnapshot(): ArchivedShellSnapshot {
    val result: JsonElement = call("orchestration.getArchivedShellSnapshot", buildJsonObject {})
    return decode(ArchivedShellSnapshot.serializer(), result)
  }

  override suspend fun pullRequestChecks(ref: PullRequestRef): PullRequestChecks? {
    val payload: JsonElement = T3JsonOut.encodeToJsonElement(PullRequestRef.serializer(), ref)
    val result: JsonElement = call("pullRequests.checks", payload)
    return if (result is JsonNull) null else decode(PullRequestChecks.serializer(), result)
  }

  override suspend fun pullRequestDiff(input: PullRequestDiffInput): PullRequestDiffResult {
    val body: String = T3JsonOut.encodeToString(PullRequestDiffInput.serializer(), input)
    val request: HttpRequest = asset(PULL_REQUEST_DIFF_PATH)
      .header("Content-Type", "application/json")
      .POST(HttpRequest.BodyPublishers.ofString(body))
      .build()
    val response: HttpResponse<String> = try {
      http.sendAsync(request, HttpResponse.BodyHandlers.ofString()).await()
    } catch (e: IOException) {
      throw T3Exception.Transport("Can't reach $PULL_REQUEST_DIFF_PATH: ${e.message}", e)
    }
    val status: Int = response.statusCode()
    if (status !in 200..299) {
      // The route's typed errors (`PullRequestUnavailableError`, ...) come back as the body
      val fallback = "HTTP $status from $PULL_REQUEST_DIFF_PATH"
      throw parseObject(response.body())?.toT3Exception(fallback)
        ?: T3Exception.Transport(fallback)
    }
    return try {
      T3Json.decodeFromString(PullRequestDiffResult.serializer(), response.body())
    } catch (e: SerializationException) {
      throw T3Exception.Transport("Unexpected answer from $PULL_REQUEST_DIFF_PATH", e)
    }
  }

  override suspend fun pullRequestDiffFileContents(
    input: PullRequestDiffFileContentsInput,
  ): PullRequestDiffFileContentsResult {
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(PullRequestDiffFileContentsInput.serializer(), input)
    val result: JsonElement = call("pullRequests.diffFileContents", payload)
    return decode(PullRequestDiffFileContentsResult.serializer(), result)
  }

  override suspend fun listRefs(input: VcsListRefsInput): VcsListRefsResult {
    val payload: JsonElement = T3JsonOut.encodeToJsonElement(VcsListRefsInput.serializer(), input)
    return decode(VcsListRefsResult.serializer(), call("vcs.listRefs", payload))
  }

  override suspend fun searchThreads(input: SearchThreadsInput): SearchThreadsResult {
    val payload: JsonElement = T3JsonOut.encodeToJsonElement(SearchThreadsInput.serializer(), input)
    return decode(SearchThreadsResult.serializer(), call("orchestration.searchThreads", payload))
  }

  override suspend fun mutateProject(mutation: ProjectMutation): ProjectRecord {
    val payload: JsonElement = T3JsonOut.encodeToJsonElement(ProjectMutation.serializer(), mutation)
    return decode(ProjectRecord.serializer(), call("projects.mutate", payload))
  }

  override suspend fun switchRef(input: VcsSwitchRefInput): VcsSwitchRefResult {
    val payload: JsonElement = T3JsonOut.encodeToJsonElement(VcsSwitchRefInput.serializer(), input)
    return decode(VcsSwitchRefResult.serializer(), call("vcs.switchRef", payload))
  }

  override suspend fun createRef(input: VcsCreateRefInput): VcsCreateRefResult {
    val payload: JsonElement = T3JsonOut.encodeToJsonElement(VcsCreateRefInput.serializer(), input)
    return decode(VcsCreateRefResult.serializer(), call("vcs.createRef", payload))
  }

  override fun scheduledTasks(): Flow<List<ScheduledTask>> = resubscribing(
    "scheduledTasks.subscribe",
    JsonObject(emptyMap()),
    JsonElement.serializer(),
  ).map { result -> decodeEach(ScheduledTask.serializer(), (result as? JsonObject)?.get("tasks")) }

  override suspend fun runScheduledTask(id: String): ScheduledTask {
    val input = ScheduledTaskRunNowInput(id)
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(ScheduledTaskRunNowInput.serializer(), input)
    val result: JsonElement = call("scheduledTasks.runNow", payload)
    return decode(ScheduledTaskRunNowResult.serializer(), result).task
  }

  override suspend fun setScheduledTaskEnabled(id: String, enabled: Boolean): ScheduledTask {
    val input = ScheduledTaskSetEnabledInput(id, enabled)
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(ScheduledTaskSetEnabledInput.serializer(), input)
    val result: JsonElement = call("scheduledTasks.setEnabled", payload)
    return decode(ScheduledTaskMutationResult.serializer(), result).task
  }

  override fun terminal(input: TerminalAttachInput): Flow<TerminalAttachStreamEvent> {
    val payload: JsonElement = T3JsonOut.encodeToJsonElement(TerminalAttachInput.serializer(), input)
    return resubscribing("terminal.attach", payload, TerminalAttachStreamEvent.serializer())
  }

  override fun terminalObserve(
    threadId: String,
    terminalId: String,
  ): Flow<TerminalAttachStreamEvent> {
    val payload: JsonObject = buildJsonObject {
      put("threadId", threadId)
      put("terminalId", terminalId)
    }
    return resubscribing("terminal.observe", payload, TerminalAttachStreamEvent.serializer())
  }

  override suspend fun terminalClose(threadId: String, terminalId: String, deleteHistory: Boolean) {
    val payload: JsonObject = buildJsonObject {
      put("threadId", threadId)
      put("terminalId", terminalId)
      put("deleteHistory", deleteHistory)
    }
    call("terminal.close", payload)
  }

  override suspend fun terminalWrite(threadId: String, terminalId: String, data: String) {
    // Upstream rejects empty writes and caps one at 65,536 chars, so split, never mid-surrogate
    var start = 0
    while (start < data.length) {
      var end: Int = minOf(start + TERMINAL_WRITE_MAX_CHARS, data.length)
      if (end < data.length && data[end - 1].isHighSurrogate()) end--
      val payload: JsonObject = buildJsonObject {
        put("threadId", threadId)
        put("terminalId", terminalId)
        put("data", data.substring(start, end))
      }
      call("terminal.write", payload)
      start = end
    }
  }

  override suspend fun terminalResize(threadId: String, terminalId: String, cols: Int, rows: Int) {
    val payload: JsonObject = buildJsonObject {
      put("threadId", threadId)
      put("terminalId", terminalId)
      put("cols", cols.coerceIn(1, TERMINAL_MAX_COLS))
      put("rows", rows.coerceIn(1, TERMINAL_MAX_ROWS))
    }
    call("terminal.resize", payload)
  }

  override fun terminalMetadata(): Flow<TerminalMetadataStreamEvent> = resubscribing(
    "subscribeTerminalMetadata",
    JsonObject(emptyMap()),
    TerminalMetadataStreamEvent.serializer(),
  )

  override fun vcsStatus(cwd: String): Flow<VcsStatusStreamEvent> {
    val payload: JsonObject = buildJsonObject {
      put("cwd", cwd)
      put("includeRemote", true)
    }
    return resubscribing("subscribeVcsStatus", payload, VcsStatusStreamEvent.serializer())
  }

  override fun discoveredLocalServers(): Flow<DiscoveredLocalServerList> = resubscribing(
    "subscribeDiscoveredLocalServers",
    JsonObject(emptyMap()),
    DiscoveredLocalServerList.serializer(),
  )

  override suspend fun stopLocalServer(input: PreviewStopLocalServerInput) {
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(PreviewStopLocalServerInput.serializer(), input)
    call("preview.stopLocalServer", payload)
  }

  override suspend fun createUploadUrl(
    input: AttachmentCreateUploadUrlInput,
  ): AttachmentCreateUploadUrlResult {
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(AttachmentCreateUploadUrlInput.serializer(), input)
    val result: JsonElement = call("attachments.createUploadUrl", payload)
    return decode(AttachmentCreateUploadUrlResult.serializer(), result)
  }

  override suspend fun deleteAttachment(attachmentId: String) {
    call("attachments.delete", buildJsonObject { put("attachmentId", attachmentId) })
  }

  override suspend fun upload(
    relativeUrl: String,
    mimeType: String,
    bytes: ByteArray,
    onProgress: (sent: Long) -> Unit,
  ) {
    val request: HttpRequest = asset(relativeUrl)
      .header("Content-Type", mimeType)
      .POST(countingBodyPublisher(bytes, onProgress))
      .build()
    send(request, relativeUrl)
  }

  override suspend fun persistAttachments(
    input: PersistChatAttachmentsInput,
  ): PersistChatAttachmentsResult {
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(PersistChatAttachmentsInput.serializer(), input)
    val result: JsonElement = call("assets.persistChatAttachments", payload)
    return decode(PersistChatAttachmentsResult.serializer(), result)
  }

  override suspend fun previewSessions(threadId: String): PreviewListResult {
    val payload: JsonElement =
      T3JsonOut.encodeToJsonElement(PreviewListInput.serializer(), PreviewListInput(threadId))
    return decode(PreviewListResult.serializer(), call("preview.list", payload))
  }

  override suspend fun devices(input: DeviceListInput): DeviceServiceState {
    val payload: JsonElement = T3JsonOut.encodeToJsonElement(DeviceListInput.serializer(), input)
    return decode(DeviceServiceState.serializer(), call("device.list", payload))
  }

  override fun deviceState(): Flow<DeviceServiceState> = resubscribing(
    "subscribeDeviceState",
    JsonObject(emptyMap()),
    DeviceServiceState.serializer(),
  )

  override suspend fun deviceDetail(input: DeviceDetailInput): DeviceDetail {
    val payload: JsonElement = T3JsonOut.encodeToJsonElement(DeviceDetailInput.serializer(), input)
    return decode(DeviceDetail.serializer(), call("device.detail", payload))
  }

  override suspend fun serverInfo(): ServerInfo {
    val rpc: RpcConnection = active.value ?: throw T3Exception.Transport("Not connected")
    info?.takeIf { (connection, _) -> connection === rpc }?.let { (_, cached) -> return cached }
    val config: JsonObject = call("server.getConfig", JsonObject(emptyMap()), rpc) as? JsonObject
      ?: throw T3Exception.Transport("No config from server.getConfig")
    val environment: JsonObject? = config["environment"] as? JsonObject
    val capabilities: JsonObject? = environment?.get("capabilities") as? JsonObject
    val platform: JsonObject? = environment?.get("platform") as? JsonObject
    val settings: JsonObject? = config["settings"] as? JsonObject
    val resolved: Boolean? =
      (capabilities?.get("serverResolvedCommandContext") as? JsonPrimitive)?.booleanOrNull
    val fresh = ServerInfo(
      providers = decodeEach(ServerProvider.serializer(), config["providers"]),
      serverResolvedCommandContext = resolved ?: false,
      capabilities = capabilities.orEmpty()
        .filterValues { flag -> (flag as? JsonPrimitive)?.booleanOrNull == true }
        .keys,
      environmentLabel = environment?.string("label"),
      environmentId = environment?.string("environmentId"),
      machine = settings?.string("environmentIcon") ?: platform?.string("machine") ?: "server",
      scriptSettings = settings?.let(::scriptSettings) ?: ProjectScriptSettings(),
      modelSettings = settings?.let(::modelSettings) ?: ProjectModelSettings(),
      snoozePresets = decodeSnoozePresets(settings?.get("snoozePresets")),
      runtimeSettings = settings?.let(::runtimeSettings) ?: ProjectRuntimeSettings(),
    )
    info = rpc to fresh
    return fresh
  }

  /** The four script fields of `settings`, each with upstream's decoding default when absent. */
  private fun scriptSettings(settings: JsonObject): ProjectScriptSettings {
    val legacy: Map<String, List<ProjectScript>?> =
      (settings["projectScriptOverrides"] as? JsonObject).orEmpty().mapValues { (_, scripts) ->
        if (scripts is JsonNull) null else decodeEach(ProjectScript.serializer(), scripts)
      }
    val overrides: Map<String, List<ProjectScript>> =
      (settings["projectSettingsOverrides"] as? JsonObject).orEmpty()
        .mapNotNull { (id, override) ->
          val scripts: JsonElement = (override as? JsonObject)?.get("defaultProjectScripts")
            ?: return@mapNotNull null
          if (scripts is JsonNull) null else id to decodeEach(ProjectScript.serializer(), scripts)
        }
        .toMap()
    return ProjectScriptSettings(
      defaultProjectScripts =
        decodeEach(ProjectScript.serializer(), settings["defaultProjectScripts"]),
      projectScriptOverrides = legacy,
      projectSettingsScripts = overrides,
      projectSettingsFolded =
        (settings["projectSettingsFolded"] as? JsonPrimitive)?.booleanOrNull ?: false,
    )
  }

  /** The model fields of `settings`; null, or a selection this build can't read, is none. */
  private fun modelSettings(settings: JsonObject): ProjectModelSettings {
    fun selection(element: JsonElement?): ModelSelection? =
      decodeOrNull(ModelSelection.serializer(), element)
    val overrides: Map<String, ModelSelection?> =
      (settings["projectSettingsOverrides"] as? JsonObject).orEmpty()
        .mapNotNull { (id, override) ->
          val model: JsonElement = (override as? JsonObject)?.get("defaultModelSelection")
            ?: return@mapNotNull null
          id to selection(model)
        }
        .toMap()
    return ProjectModelSettings(
      defaultModelSelection = selection(settings["defaultModelSelection"]),
      projectSettingsModels = overrides,
      projectSettingsFolded =
        (settings["projectSettingsFolded"] as? JsonPrimitive)?.booleanOrNull ?: false,
    )
  }

  /** The runtime mode fields of `settings`, with upstream's decoding default when absent. */
  private fun runtimeSettings(settings: JsonObject): ProjectRuntimeSettings {
    val overrides: Map<String, String> =
      (settings["projectSettingsOverrides"] as? JsonObject).orEmpty()
        .mapNotNull { (id, override) ->
          val mode: String = (override as? JsonObject)?.string("defaultRuntimeMode")
            ?: return@mapNotNull null
          id to mode
        }
        .toMap()
    return ProjectRuntimeSettings(
      defaultRuntimeMode = settings.string("defaultRuntimeMode") ?: DEFAULT_RUNTIME_MODE,
      projectSettingsRuntimeModes = overrides,
    )
  }

  override suspend fun refreshProviders(instanceId: String?, cwd: String?): List<ServerProvider> {
    val rpc: RpcConnection = active.value ?: throw T3Exception.Transport("Not connected")
    // An inline struct upstream (contracts/src/rpc.ts:608), every field optional
    val payload: JsonObject = buildJsonObject {
      if (instanceId != null) put("instanceId", instanceId)
      if (cwd != null) put("cwd", cwd)
    }
    val result: JsonObject = call("server.refreshProviders", payload, rpc) as? JsonObject
      ?: throw T3Exception.Transport("No providers from server.refreshProviders")
    val providers: List<ServerProvider> =
      decodeEach(ServerProvider.serializer(), result["providers"])
    // A later [serverInfo] on this connection answers with the refreshed providers
    info?.takeIf { (connection, _) -> connection === rpc }?.let { (_, cached) ->
      info = rpc to cached.copy(providers = providers)
    }
    return providers
  }

  override suspend fun turnDiff(threadId: String, fromTurn: Long, toTurn: Long): String {
    val payload: JsonObject = buildJsonObject {
      put("threadId", threadId)
      put("fromTurnCount", fromTurn)
      put("toTurnCount", toTurn)
    }
    return diffOf(call("orchestration.getTurnDiff", payload))
  }

  override suspend fun fullThreadDiff(threadId: String, toTurn: Long): String {
    val payload: JsonObject = buildJsonObject {
      put("threadId", threadId)
      put("toTurnCount", toTurn)
    }
    return diffOf(call("orchestration.getFullThreadDiff", payload))
  }

  override suspend fun turnItem(threadId: String, itemId: String, revision: String?): TurnItem? {
    val payload: JsonObject = buildJsonObject {
      put("threadId", threadId)
      put("itemId", itemId)
      if (revision != null) put("revision", revision)
    }
    // `{ item: NullOr(OrchestrationV2TurnItem) }`
    val result: JsonObject = call("orchestration.getTurnItem", payload) as? JsonObject
      ?: throw T3Exception.Transport("No answer from orchestration.getTurnItem")
    val item: JsonElement? = result["item"]
    return if (item == null || item is JsonNull) null else decode(TurnItem.serializer(), item)
  }

  private suspend fun run() {
    var attempt = 0
    while (true) {
      _connection.value = ConnectionState.Connecting
      try {
        val auth: T3Auth = auth()
        auth.probe()
        val credential: Credential = credential()
          ?: return run { _connection.value = ConnectionState.Unpaired }
        val rpc: RpcConnection =
          RpcConnection.open(http, socketUri(), credential.accessToken, scope)
        try {
          val session: ServerSession = auth.probe(credential)
          // The socket goes live before Connected does, so a caller that waits for Connected
          // can dispatch straight away
          info = null
          active.value = rpc
          attempt = 0
          _connection.value = ConnectionState.Connected(session)
          rpc.stream("orchestration.subscribeShell", JsonObject(emptyMap())).collect(::applyShell)
          throw T3Exception.Transport("The server ended the shell subscription")
        } finally {
          active.compareAndSet(rpc, null)
          rpc.close()
        }
      } catch (e: T3Exception.AuthInvalid) {
        _connection.value = ConnectionState.AuthError(e.message ?: "Credential rejected")
        return
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _connection.value = ConnectionState.Error(e.message ?: e.javaClass.simpleName)
      }
      delay(minOf(MAX_BACKOFF_MILLIS, 1_000L shl attempt.coerceAtMost(5)))
      attempt++
    }
  }

  private fun applyShell(element: JsonElement) {
    val item: JsonObject = element as? JsonObject ?: return
    when (item.string("kind")) {
      "snapshot" -> {
        val snapshot: JsonObject = item["snapshot"] as? JsonObject ?: return
        val projects: List<Project> = decodeEach(Project.serializer(), snapshot["projects"])
        val threads: List<Thread> = decodeEach(Thread.serializer(), snapshot["threads"]) +
          decodeEach(Thread.serializer(), snapshot["archivedThreads"])
        if (item.containsKey("resolvedRepositoryIdentityRoots")) {
          // A partial follow-up: only the projects whose repository identity just resolved, and
          // no threads. Replacing state with it would empty the list. Seen live on 2026-10-19.
          _projects.update { current -> current.upsertAll(projects, Project::id) }
          _threads.update { current -> current.upsertAll(threads, Thread::id) }
        } else {
          _projects.value = projects
          _threads.value = threads
        }
      }

      "thread.updated" -> decodeOrNull(Thread.serializer(), item["thread"])
        ?.let { thread -> _threads.update { it.upsert(thread, Thread::id) } }

      "thread.removed" -> item.string("threadId")
        ?.let { id -> _threads.update { threads -> threads.filterNot { it.id == id } } }

      "project.updated" -> decodeOrNull(Project.serializer(), item["project"])
        ?.let { project -> _projects.update { it.upsert(project, Project::id) } }

      "project.removed" -> item.string("projectId")
        ?.let { id -> _projects.update { projects -> projects.filterNot { it.id == id } } }
    }
  }

  /**
   * The next view after [item], or null when there's nothing to show yet. Every event moves
   * [ThreadView.sequence] on, even one this client doesn't otherwise render; a snapshot never
   * moves it back.
   */
  private fun reduce(view: ThreadView?, id: String, item: JsonObject): ThreadView? {
    if (item.string("kind") == "snapshot") {
      val projection: JsonObject = item["projection"] as? JsonObject ?: return null
      val shell: Thread? = _threads.value.find { it.id == id }
      val thread: Thread = shellOf(projection["thread"], shell) ?: return null
      val visible: List<JsonElement> = (projection["visibleTurnItems"] as? JsonArray).orEmpty()
      return ThreadView(
        thread = thread,
        runs = decodeEach(Run.serializer(), projection["runs"]),
        plans = decodeEach(PlanArtifactSerializer, projection["plans"]),
        items = visible.mapNotNull { entry ->
          decodeOrNull(TurnItem.serializer(), (entry as? JsonObject)?.get("item"))
        },
        itemVisibility = visible.mapNotNull { entry ->
          val row: JsonObject = entry as? JsonObject ?: return@mapNotNull null
          val itemId: String = (row["item"] as? JsonObject)?.string("id")
            ?: return@mapNotNull null
          itemId to (row.string("visibility") ?: "unknown")
        }.toMap(),
        itemSources = visible.mapNotNull { entry ->
          val row: JsonObject = entry as? JsonObject ?: return@mapNotNull null
          val itemId: String = (row["item"] as? JsonObject)?.string("id")
            ?: return@mapNotNull null
          val sourceThreadId: String = row.string("sourceThreadId") ?: return@mapNotNull null
          val sourceItemId: String = row.string("sourceItemId") ?: return@mapNotNull null
          itemId to TurnItemSource(sourceThreadId, sourceItemId)
        }.toMap(),
        runtimeRequests = decodeEach(RuntimeRequest.serializer(), projection["runtimeRequests"]),
        providerSessions =
          decodeEach(ProviderSession.serializer(), projection["providerSessions"]),
        checkpoints = decodeEach(Checkpoint.serializer(), projection["checkpoints"]),
        providerThreads = decodeEach(ProviderThread.serializer(), projection["providerThreads"]),
        providerTurns = decodeEach(ProviderTurn.serializer(), projection["providerTurns"]),
        messages = decodeEach(ConversationMessage.serializer(), projection["messages"]),
        subagents = decodeEach(Subagent.serializer(), projection["subagents"]),
        contextTransfers =
          decodeEach(ContextTransfer.serializer(), projection["contextTransfers"]),
        sequence = maxOf(view?.sequence ?: 0, item.long("snapshotSequence") ?: 0),
      )
    }
    if (view == null || item.string("kind") != "event") return null
    val event: JsonObject = item["event"] as? JsonObject ?: return null
    val type: String = event.string("type") ?: return null
    val payload: JsonElement? = event["payload"]
    val sequence: Long = item.long("sequence") ?: view.sequence
    val next: ThreadView? = when {
      type == "turn-item.updated" -> decodeOrNull(TurnItem.serializer(), payload)
        ?.let { turnItem ->
          val nextItems: List<TurnItem> = view.items.upsert(turnItem, TurnItem::id)
          val nextPlans: List<PlanArtifact> = if (turnItem is GenTurnItem.TodoList) {
            val plan: PlanArtifact = GenPlanArtifact.TodoList(
              id = turnItem.planId,
              threadId = turnItem.threadId,
              runId = turnItem.runId,
              nodeId = turnItem.nodeId ?: "",
              status = turnItem.status,
              steps = turnItem.steps,
              explanation = turnItem.explanation,
            )
            view.plans.upsert(plan, PlanArtifact::id)
          } else {
            view.plans
          }
          view.copy(items = nextItems, plans = nextPlans)
        }

      type == "plan.updated" -> decodeOrNull(PlanArtifactSerializer, payload)
        ?.let { plan -> view.copy(plans = view.plans.upsert(plan, PlanArtifact::id)) }

      // Mirrors client-runtime/src/state/orchestrationV2Projection.ts: what the run returned is
      // written by its own event, and an update without it must not take it away.
      type == "run.created" || type == "run.updated" -> decodeOrNull(Run.serializer(), payload)
        ?.let { run ->
          val known: Run? = view.runs.find { it.id == run.id }
          val kept: Run = if (run.output == null && known?.output != null) {
            run.copy(output = known.output)
          } else {
            run
          }
          view.copy(runs = view.runs.upsert(kept, Run::id))
        }

      type == "run.output-submitted" -> decodeOrNull(RunOutputSubmitted.serializer(), payload)
        ?.let { submitted ->
          val runs: List<Run> = view.runs.map { run ->
            if (run.id == submitted.runId) run.copy(output = submitted.output) else run
          }
          view.copy(runs = runs)
        }

      // Mirrors client-runtime/src/state/orchestrationV2Projection.ts
      type == "runtime-request.updated" -> decodeOrNull(RuntimeRequest.serializer(), payload)
        ?.let { request ->
          view.copy(runtimeRequests = view.runtimeRequests.upsert(request, RuntimeRequest::id))
        }

      type == "provider-session.attached" || type == "provider-session.updated" ->
        decodeOrNull(ProviderSession.serializer(), payload)?.let { session ->
          view.copy(providerSessions = view.providerSessions.upsert(session, ProviderSession::id))
        }

      type == "provider-session.detached" -> (payload as? JsonObject)?.string("providerSessionId")
        ?.let { id ->
          view.copy(providerSessions = view.providerSessions.filterNot { it.id == id })
        }

      type == "provider-thread.updated" -> decodeOrNull(ProviderThread.serializer(), payload)
        ?.let { thread ->
          view.copy(providerThreads = view.providerThreads.upsert(thread, ProviderThread::id))
        }

      // An update without usage keeps the turn's last report
      type == "provider-turn.updated" -> decodeOrNull(ProviderTurn.serializer(), payload)
        ?.let { turn ->
          val previous: ProviderTurn? = view.providerTurns.find { it.id == turn.id }
          val merged: ProviderTurn = turn.copy(tokenUsage = turn.tokenUsage ?: previous?.tokenUsage)
          view.copy(providerTurns = view.providerTurns.upsert(merged, ProviderTurn::id))
        }

      type == "message.updated" -> decodeOrNull(ConversationMessage.serializer(), payload)
        ?.let { message ->
          view.copy(messages = view.messages.upsert(message, ConversationMessage::id))
        }

      type == "subagent.updated" -> decodeOrNull(Subagent.serializer(), payload)
        ?.let { subagent -> view.copy(subagents = view.subagents.upsert(subagent, Subagent::id)) }

      type == "context-transfer.created" || type == "context-transfer.updated" ->
        decodeOrNull(ContextTransfer.serializer(), payload)?.let { transfer ->
          view.copy(
            contextTransfers = view.contextTransfers.upsert(transfer, ContextTransfer::id),
          )
        }

      type == "checkpoint.captured" -> decodeOrNull(Checkpoint.serializer(), payload)
        ?.let { checkpoint ->
          view.copy(checkpoints = view.checkpoints.upsert(checkpoint, Checkpoint::id))
        }

      type.startsWith("thread.") -> shellOf(payload, view.thread)
        ?.let { thread -> view.copy(thread = thread) }

      else -> null
    }
    return (next ?: view).copy(sequence = sequence)
  }

  /**
   * [tag]'s stream, decoded with [serializer], undecodable values dropped. When the socket dies
   * under it, it waits for the next connection and subscribes again, so the server replays. Any
   * other failure, a `Die` or an interrupted exit on a live socket, ends the flow with it.
   */
  private fun <T> resubscribing(
    tag: String,
    payload: JsonElement,
    serializer: KSerializer<T>,
  ): Flow<T> = flow {
    while (true) {
      val rpc: RpcConnection = active.filterNotNull().first()
      try {
        rpc.stream(tag, payload).collect { value ->
          decodeOrNull(serializer, value)?.let { emit(it) }
        }
        return@flow
      } catch (e: T3Exception.Transport) {
        if (!rpc.closed.isCompleted) throw e
        active.first { it !== rpc }
      }
    }
  }

  /** The server's HTTP origin, the socket's host under `http` or `https`, no trailing slash. */
  private suspend fun assetBase(): String {
    val socket: URI = socketUri()
    val scheme: String = if (socket.scheme == "wss") "https" else "http"
    return URI(scheme, null, socket.host, socket.port, null, null, null).toString()
  }

  /** A request for one of the server's signed asset URLs, on the socket's host, with the bearer. */
  private suspend fun asset(relativeUrl: String): HttpRequest.Builder {
    val request: HttpRequest.Builder = HttpRequest.newBuilder(URI(assetBase() + relativeUrl))
    credential()?.let { request.header("Authorization", "Bearer ${it.accessToken}") }
    return request
  }

  private suspend fun send(request: HttpRequest, relativeUrl: String): ByteArray {
    val response: HttpResponse<ByteArray> = try {
      http.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray()).await()
    } catch (e: IOException) {
      throw T3Exception.Transport("Can't reach $relativeUrl: ${e.message}", e)
    }
    if (response.statusCode() !in 200..299) {
      throw T3Exception.Transport("HTTP ${response.statusCode()} from $relativeUrl")
    }
    return response.body()
  }

  private suspend fun call(
    tag: String,
    payload: JsonElement,
    rpc: RpcConnection = active.value ?: throw T3Exception.Transport("Not connected"),
  ): JsonElement {
    try {
      return rpc.call(tag, payload)
    } catch (e: T3Exception.AuthInvalid) {
      synchronized(this) {
        job?.cancel()
        job = null
        _connection.value = ConnectionState.AuthError(e.message ?: "Credential rejected")
      }
      throw e
    }
  }

  private fun diffOf(result: JsonElement): String =
    (result as? JsonObject)?.string("diff") ?: throw T3Exception.Transport("No diff in $result")

  private companion object {
    const val MAX_BACKOFF_MILLIS: Long = 30_000
    const val SOCKET_PATH: String = "/ws?orchestrationProtocol=2"
    const val PULL_REQUEST_DIFF_PATH: String = "/api/pull-requests/diff"

    // Upstream's bounds, contracts/src/terminal.ts
    const val TERMINAL_WRITE_MAX_CHARS: Int = 65_536
    const val TERMINAL_MAX_COLS: Int = 1_000
    const val TERMINAL_MAX_ROWS: Int = 500
  }
}

/**
 * The thread view and `thread.*` events carry an `AppThread`, which lacks the shell summaries
 * (status, counts, latest message, pending request). Lay it over the row we already have, or over
 * an idle one when the shell hasn't listed the thread yet.
 */
private fun shellOf(app: JsonElement?, shell: Thread?): Thread? {
  val fields: JsonObject = app as? JsonObject ?: return null
  val base: JsonObject = shell
    ?.let { T3Json.encodeToJsonElement(Thread.serializer(), it) as JsonObject }
    ?: IdleShell
  return decodeOrNull(Thread.serializer(), JsonObject(base + fields))
}

private val IdleShell: JsonObject = buildJsonObject {
  put("status", "idle")
  put("itemCount", 0)
  put("visibleItemCount", 0)
  put("hasActionableProposedPlan", false)
}

private fun <T> List<T>.upsertAll(items: List<T>, id: (T) -> String): List<T> =
  items.fold(this) { acc, item -> acc.upsert(item, id) }

private fun <T> List<T>.upsert(item: T, id: (T) -> String): List<T> {
  val index: Int = indexOfFirst { id(it) == id(item) }
  return if (index < 0) this + item else toMutableList().apply { set(index, item) }
}

private fun <T> decode(serializer: KSerializer<T>, element: JsonElement): T = try {
  T3Json.decodeFromJsonElement(serializer, element)
} catch (e: IllegalArgumentException) {
  throw T3Exception.Transport("Unexpected answer: ${e.message}", e)
}

private fun <T> decodeOrNull(serializer: KSerializer<T>, element: JsonElement?): T? =
  element?.let { runCatching { T3Json.decodeFromJsonElement(serializer, it) }.getOrNull() }

private fun <T> decodeEach(serializer: KSerializer<T>, element: JsonElement?): List<T> =
  (element as? JsonArray).orEmpty().mapNotNull { decodeOrNull(serializer, it) }
