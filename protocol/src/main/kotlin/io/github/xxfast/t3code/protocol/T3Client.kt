package io.github.xxfast.t3code.protocol

import io.github.xxfast.t3code.protocol.generated.AttachmentCreateUploadUrlInput
import io.github.xxfast.t3code.protocol.generated.AttachmentCreateUploadUrlResult
import io.github.xxfast.t3code.protocol.generated.DeviceDetail
import io.github.xxfast.t3code.protocol.generated.DeviceDetailInput
import io.github.xxfast.t3code.protocol.generated.DeviceListInput
import io.github.xxfast.t3code.protocol.generated.DeviceServiceState
import io.github.xxfast.t3code.protocol.generated.DiscoveredLocalServerList
import io.github.xxfast.t3code.protocol.generated.McpAppCallToolInput
import io.github.xxfast.t3code.protocol.generated.McpAppCallToolResult
import io.github.xxfast.t3code.protocol.generated.McpAppReadResourceInput
import io.github.xxfast.t3code.protocol.generated.McpAppReadResourceResult
import io.github.xxfast.t3code.protocol.generated.McpAppToolInfo
import io.github.xxfast.t3code.protocol.generated.McpAppToolInfoInput
import io.github.xxfast.t3code.protocol.generated.McpAppUpdateModelContextInput
import io.github.xxfast.t3code.protocol.generated.PersistChatAttachmentsInput
import io.github.xxfast.t3code.protocol.generated.PersistChatAttachmentsResult
import io.github.xxfast.t3code.protocol.generated.PreviewListResult
import io.github.xxfast.t3code.protocol.generated.PreviewStopLocalServerInput
import io.github.xxfast.t3code.protocol.generated.ProjectMutation
import io.github.xxfast.t3code.protocol.generated.ProjectSearchEntriesInput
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
import io.github.xxfast.t3code.protocol.generated.ScheduledTask
import io.github.xxfast.t3code.protocol.generated.SearchThreadsInput
import io.github.xxfast.t3code.protocol.generated.SearchThreadsResult
import io.github.xxfast.t3code.protocol.generated.SecretRequestAnswerInput
import io.github.xxfast.t3code.protocol.generated.ServerProvider
import io.github.xxfast.t3code.protocol.generated.TerminalAttachInput
import io.github.xxfast.t3code.protocol.generated.TerminalAttachStreamEvent
import io.github.xxfast.t3code.protocol.generated.TerminalMetadataStreamEvent
import io.github.xxfast.t3code.protocol.generated.ThreadLaunchInput
import io.github.xxfast.t3code.protocol.generated.ThreadLaunchResult
import io.github.xxfast.t3code.protocol.generated.VcsListRefsInput
import io.github.xxfast.t3code.protocol.generated.VcsListRefsResult
import io.github.xxfast.t3code.protocol.generated.VcsCreateRefInput
import io.github.xxfast.t3code.protocol.generated.VcsCreateRefResult
import io.github.xxfast.t3code.protocol.generated.VcsSwitchRefInput
import io.github.xxfast.t3code.protocol.generated.VcsSwitchRefResult
import io.github.xxfast.t3code.protocol.generated.VcsStatusStreamEvent
import io.github.xxfast.t3code.protocol.generated.WorktreeSetupSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Where the client is with the server. The tool window header renders this. */
public sealed interface ConnectionState {
  /** Not trying. Initial state, and after [T3Client.disconnect]. */
  public data object Disconnected : ConnectionState

  /** No credential for this server yet. The UI shows the pairing flow. */
  public data object Unpaired : ConnectionState

  public data object Connecting : ConnectionState

  public data class Connected(val session: ServerSession) : ConnectionState

  /** The server rejected the credential. Pair again. */
  public data class AuthError(val message: String) : ConnectionState

  /** Transport trouble. The client retries on its own; [message] is for the header. */
  public data class Error(val message: String) : ConnectionState
}

/**
 * A client of one T3 server. The plugin container holds exactly one, picked at startup: the real
 * one over the WebSocket, or a fixture client that replays JSON from disk. Composables never see
 * this type; they take the state it exposes.
 *
 * State is a mirror of what the server projects. Nothing here reimplements T3 logic.
 */
public interface T3Client {
  public val connection: StateFlow<ConnectionState>

  /** Projects from the shell snapshot, in server order. */
  public val projects: StateFlow<List<Project>>

  /** Active and archived threads, in server order. Filter and sort in the UI. */
  public val threads: StateFlow<List<Thread>>

  /**
   * One thread, live. Subscribes on collect, unsubscribes when the collector goes away. The
   * first emission is the snapshot; later ones are the same view with items upserted by id.
   */
  public fun thread(id: String): Flow<ThreadView>

  /** `projects.readFile`. [path] is workspace-relative or absolute. */
  public suspend fun readFile(cwd: String, path: String): FileContents

  /**
   * `projects.searchEntries` (`filesystem:read`): files and folders under `input.cwd` matching
   * `input.query`, in the server's order.
   */
  public suspend fun searchEntries(input: ProjectSearchEntriesInput): ProjectSearchEntriesResult

  /**
   * `pullRequests.list` (`orchestration:read`): pull requests across the server's projects,
   * filtered by `input`. Hosts that couldn't be read land in `errors`, not as a failure.
   */
  public suspend fun pullRequests(input: PullRequestListInput): PullRequestListResult

  /** `pullRequests.detail` (`orchestration:read`): one pull request by number. */
  public suspend fun pullRequestDetail(ref: PullRequestRef): PullRequestDetail

  /**
   * `orchestration.getArchivedShellSnapshot` (`orchestration:read`): every archived thread and
   * its project. `subscribeShell` always sends `archivedThreads: []`, so this is the only way to
   * list archives from before this session.
   */
  public suspend fun archivedShellSnapshot(): ArchivedShellSnapshot

  /**
   * `pullRequests.checks` (`orchestration:read`): the pull request's checks as the host reports
   * them now. Null when the host has none for it, upstream's `NullOr(PullRequestChecks)`.
   */
  public suspend fun pullRequestChecks(ref: PullRequestRef): PullRequestChecks?

  /**
   * `POST /api/pull-requests/diff` (packages/contracts/src/environmentHttp.ts:825), HTTP only:
   * one slice of the pull request's unified patch, `nextCursor` for the next one.
   */
  public suspend fun pullRequestDiff(input: PullRequestDiffInput): PullRequestDiffResult

  /**
   * `pullRequests.diffFileContents` (`orchestration:read`): one changed file's whole old and new
   * text, for a side by side diff.
   */
  public suspend fun pullRequestDiffFileContents(
    input: PullRequestDiffFileContentsInput,
  ): PullRequestDiffFileContentsResult

  /**
   * The project's favicon as encoded image bytes, or null when the server has none for it.
   * `assets.createUrl` then a GET of the signed URL it answers with; either failing throws.
   */
  public suspend fun projectFavicon(cwd: String, path: String?): ByteArray?

  /**
   * A sent message's attachment as its bytes: `assets.createUrl` with
   * `{_tag:"attachment", attachmentId}`, as upstream's `selectMessageImageResources`
   * (`apps/web/src/session-logic.ts:840`) asks for, then a GET of the signed URL. Either
   * failing throws.
   */
  public suspend fun attachment(attachmentId: String): ByteArray

  /**
   * An attachment's signed URL, absolute, for a browser frame to load on its own: the same
   * `assets.createUrl` as [attachment], with the `fileName`, `mimeType`, `disposition` and
   * `renderIntent` upstream's `HtmlRenderFrame.tsx` and `McpAppFrame.tsx` add to the resource,
   * each only when given. The URL carries its own signature, so no header goes with it.
   */
  public suspend fun attachmentUrl(
    attachmentId: String,
    fileName: String? = null,
    mimeType: String? = null,
    disposition: String? = null,
    renderIntent: String? = null,
  ): String

  /** `mcpApps.callTool` (packages/contracts/src/rpc.ts:1636): an app calls its server's tool. */
  public suspend fun mcpAppCallTool(input: McpAppCallToolInput): McpAppCallToolResult

  /** `mcpApps.toolInfo` (rpc.ts:1642): whether an app may call `input.name`, and its title. */
  public suspend fun mcpAppToolInfo(input: McpAppToolInfoInput): McpAppToolInfo

  /** `mcpApps.readResource` (rpc.ts:1653): an app reads a resource of its server. */
  public suspend fun mcpAppReadResource(input: McpAppReadResourceInput): McpAppReadResourceResult

  /** `mcpApps.updateModelContext` (rpc.ts:1648): what the app tells the agent on its next turn. */
  public suspend fun mcpAppUpdateModelContext(input: McpAppUpdateModelContextInput)

  /** `orchestration.getTurnDiff`: a unified patch for runs [fromTurn] to [toTurn], exclusive. */
  public suspend fun turnDiff(threadId: String, fromTurn: Long, toTurn: Long): String

  /** `orchestration.getFullThreadDiff`: everything up to run [toTurn] as a unified patch. */
  public suspend fun fullThreadDiff(threadId: String, toTurn: Long): String

  /**
   * `orchestration.getTurnItem` (`orchestration:read`): one item whole, with what the thread
   * stream strips (a file change's `diffStr`, `oldStr` and `newStr`). [revision] is upstream's
   * `turnItemDetailRevision`. Null when the server has no such item.
   */
  public suspend fun turnItem(threadId: String, itemId: String, revision: String?): TurnItem?

  /** `orchestration.dispatchCommand`. Returns the server's sequence. */
  public suspend fun dispatch(command: OrchestrationV2Command): Long

  /** `secrets.answerRequest`: the value goes only to the server's one-use secret store. */
  public suspend fun answerSecretRequest(
    input: SecretRequestAnswerInput,
  )

  /**
   * `orchestration.launchThread`: creates a thread, or with `reuseExistingThread` claims an
   * empty one, prepares its workspace (a new worktree streams on [worktreeSetup]) and sends
   * `initialMessage` as its first turn. What upstream's `startThreadTurn` calls when a send
   * carries a `bootstrap` (`packages/client-runtime/src/operations/commands.ts:662`).
   */
  public suspend fun launchThread(input: ThreadLaunchInput): ThreadLaunchResult

  /**
   * `subscribeWorktreeSetup` for [threadId]: the setup's progress, a whole snapshot per
   * change. `null` is the server having nothing for the thread, or having dropped a finished
   * snapshot after its grace period; hold the last one across it.
   */
  public fun worktreeSetup(threadId: String): Flow<WorktreeSetupSnapshot?>

  /** `worktreeSetup.cancel`: stops a running setup. True once the server cancelled it. */
  public suspend fun worktreeSetupCancel(threadId: String): Boolean

  /** `vcs.listRefs`: branches and tags of the checkout at `input.cwd`, paged by `cursor`. */
  public suspend fun listRefs(input: VcsListRefsInput): VcsListRefsResult

  /**
   * `orchestration.searchThreads`: user and assistant messages containing `input.query`, at most
   * one match per thread, with a snippet around it. The query is 2 to 200 characters.
   */
  public suspend fun searchThreads(input: SearchThreadsInput): SearchThreadsResult

  /**
   * `projects.mutate` (`orchestration:operate`): creates, updates or deletes a project. The
   * shell snapshot follows with the change; the answer is the stored project.
   */
  public suspend fun mutateProject(mutation: ProjectMutation): ProjectRecord

  /**
   * `vcs.switchRef` (`source-control:write`): checks `refName` out in `cwd`. A remote ref
   * gets a local branch; the answer names what's checked out now.
   */
  public suspend fun switchRef(input: VcsSwitchRefInput): VcsSwitchRefResult

  /** `vcs.createRef` (`source-control:write`): a new branch in `cwd`, checked out with `switchRef`. */
  public suspend fun createRef(input: VcsCreateRefInput): VcsCreateRefResult

  /**
   * `scheduledTasks.subscribe` (`orchestration:read`): every scheduled task, the whole list again
   * on each change. The server sends the current list first, `scheduledTasks.list`'s answer, so
   * there's no separate list call. A task that doesn't decode is dropped, as upstream's
   * `ForwardCompatibleArray` drops it.
   */
  public fun scheduledTasks(): Flow<List<ScheduledTask>>

  /** `scheduledTasks.runNow` (`orchestration:operate`): runs task [id] now. The task after. */
  public suspend fun runScheduledTask(id: String): ScheduledTask

  /**
   * `scheduledTasks.setEnabled` (`orchestration:operate`): pauses or resumes task [id], only the
   * flag, so it can't undo an edit made elsewhere. The task after.
   */
  public suspend fun setScheduledTaskEnabled(id: String, enabled: Boolean): ScheduledTask

  /**
   * `terminal.attach`: a snapshot first (replay its `history`), then live events. Cancelling
   * detaches; it never kills the server's terminal.
   */
  public fun terminal(input: TerminalAttachInput): Flow<TerminalAttachStreamEvent>

  /**
   * `terminal.observe`: the same events as [terminal], for a session that can only read. Needs
   * `terminal:read` where attach needs `terminal:operate`, and never starts a terminal.
   */
  public fun terminalObserve(threadId: String, terminalId: String): Flow<TerminalAttachStreamEvent>

  /**
   * `terminal.close`: ends the server's terminal, and with [deleteHistory] forgets its output, so
   * the next attach starts a fresh shell. Detaching is cancelling [terminal], not this.
   */
  public suspend fun terminalClose(threadId: String, terminalId: String, deleteHistory: Boolean)

  /** `terminal.write`. */
  public suspend fun terminalWrite(threadId: String, terminalId: String, data: String)

  /** `terminal.resize`. */
  public suspend fun terminalResize(threadId: String, terminalId: String, cols: Int, rows: Int)

  /**
   * `subscribeTerminalMetadata`: every terminal on the server, a snapshot then upserts and
   * removes. Needs `terminal:read`.
   */
  public fun terminalMetadata(): Flow<TerminalMetadataStreamEvent>

  /** `subscribeVcsStatus` for [cwd]. */
  public fun vcsStatus(cwd: String): Flow<VcsStatusStreamEvent>

  /**
   * `subscribeDiscoveredLocalServers` (`orchestration:read`): the web servers listening on the
   * server's machine, the whole list again after every scan.
   */
  public fun discoveredLocalServers(): Flow<DiscoveredLocalServerList>

  /**
   * `preview.stopLocalServer` (`terminal:operate`): kills the server listening on `port` as
   * `pid`. A refusal is a [T3Exception.Rpc] tagged `PreviewStopLocalServerError` whose message
   * is upstream's, [previewStopLocalServerErrorMessage].
   */
  public suspend fun stopLocalServer(input: PreviewStopLocalServerInput)

  /**
   * `attachments.createUploadUrl`. Then [upload] the bytes to the signed `relativeUrl`, then
   * [persistAttachments]. Three calls so the UI can show progress and failures per step.
   */
  public suspend fun createUploadUrl(
    input: AttachmentCreateUploadUrlInput,
  ): AttachmentCreateUploadUrlResult

  /**
   * An HTTP POST of [bytes] to [relativeUrl] with `Content-Type: mimeType`, what the web app's
   * `uploadBytes` in `apps/web/src/lib/attachmentUploadQueue.ts` does. [onProgress] hears how
   * many bytes have gone to the connection so far, the web app's `upload.onprogress`.
   */
  public suspend fun upload(
    relativeUrl: String,
    mimeType: String,
    bytes: ByteArray,
    onProgress: (sent: Long) -> Unit = {},
  )

  /**
   * `attachments.delete`: releases an attachment minted by [createUploadUrl] that no message
   * took, what `deletePendingAttachmentUpload` in
   * `packages/client-runtime/src/state/attachments.ts` does when a draft drops it.
   */
  public suspend fun deleteAttachment(attachmentId: String)

  /** `assets.persistChatAttachments`. */
  public suspend fun persistAttachments(
    input: PersistChatAttachmentsInput,
  ): PersistChatAttachmentsResult

  /**
   * `preview.list` (`orchestration:read`): [threadId]'s open preview tabs. Opening, navigating
   * or closing one needs `preview:operate`, which the plugin doesn't ask for.
   */
  public suspend fun previewSessions(threadId: String): PreviewListResult

  /**
   * `device.list` (`orchestration:read` with an empty [input]): rescans the device hosts and
   * answers the state after. `retryHostId` and `updateTool` need `orchestration:operate`.
   */
  public suspend fun devices(input: DeviceListInput = DeviceListInput()): DeviceServiceState

  /** `subscribeDeviceState` (`orchestration:read`): the state first, then each change. */
  public fun deviceState(): Flow<DeviceServiceState>

  /** `device.detail` (`orchestration:read`): one device's settings and foreground app. */
  public suspend fun deviceDetail(input: DeviceDetailInput): DeviceDetail

  /** `server.getConfig`, the parts the plugin uses. Cached per connection. */
  public suspend fun serverInfo(): ServerInfo

  /**
   * `server.refreshProviders` (packages/contracts/src/rpc.ts:608, scope `orchestration:read`):
   * rescans [instanceId]'s provider, and with a [cwd] its workspace snapshot there (skills and
   * slash commands). Answers every provider as it stands after, and [serverInfo] on the same
   * connection follows.
   */
  public suspend fun refreshProviders(instanceId: String?, cwd: String?): List<ServerProvider>

  /** Start, or start over. Safe to call in any state. */
  public fun connect()

  public fun disconnect()
}

/**
 * `PreviewStopLocalServerError.message` (packages/contracts/src/preview.ts:336) for its
 * `reason`, which is all the wire carries. Null for a reason this doesn't know.
 */
public fun previewStopLocalServerErrorMessage(reason: String?): String? = when (reason) {
  "not-found" -> "This server is no longer running."
  "shared-group" -> "This server shares a process group with T3 Code, an agent, or a terminal " +
    "shell, so it can't be stopped on its own."
  "unsupported" -> "Stopping servers is not supported on this environment's platform."
  "signal-failed" -> "The server's processes could not be signaled."
  else -> null
}

/** Failures the client surfaces to callers of the suspend functions. */
public sealed class T3Exception(message: String) : Exception(message) {
  /** `EnvironmentAuthInvalidError`: the credential is missing or no longer valid. */
  public class AuthInvalid(message: String, public val reason: String?) : T3Exception(message)

  /** `EnvironmentAuthorizationError` or the HTTP 403: scope missing on the token. */
  public class ScopeRequired(
    message: String,
    public val requiredScope: String?,
    public val requiredPermission: String?,
  ) : T3Exception(message)

  /** A typed `Fail` from an RPC. [tag] is upstream's `_tag`. */
  public class Rpc(public val tag: String, message: String) : T3Exception(message)

  /** Transport, decoding, or the socket closing under a request. */
  public class Transport(message: String, cause: Throwable? = null) : T3Exception(message) {
    init {
      if (cause != null) initCause(cause)
    }
  }
}
