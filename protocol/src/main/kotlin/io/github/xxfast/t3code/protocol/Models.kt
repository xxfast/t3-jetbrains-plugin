package io.github.xxfast.t3code.protocol

import io.github.xxfast.t3code.protocol.generated.AuthSessionState
import io.github.xxfast.t3code.protocol.generated.ModelSelection
import io.github.xxfast.t3code.protocol.generated.ProjectReadFileResult
import io.github.xxfast.t3code.protocol.generated.ProjectScript
import io.github.xxfast.t3code.protocol.generated.ProjectShell
import io.github.xxfast.t3code.protocol.generated.ServerProvider
import io.github.xxfast.t3code.protocol.generated.ThreadShell
import kotlinx.serialization.Serializable

// The wire shapes are generated from upstream into `generated`, see contracts/README.md. These
// aliases are the names the plugin uses, so a regenerated class name only moves one line.

/** What `GET /api/auth/session` answers. */
public typealias ServerSession = AuthSessionState

/** `OrchestrationProjectShell`. */
public typealias Project = ProjectShell

/**
 * Upstream's `Project` in `project.ts`, the stored record `projects.mutate` answers with. The
 * Sidebar still reads projects from the shell, as [Project].
 */
public typealias ProjectRecord = io.github.xxfast.t3code.protocol.generated.Project

/** `OrchestrationV2ThreadShell`, the list row. */
public typealias Thread = ThreadShell

/**
 * `OrchestrationV2ArchivedShellSnapshot`, what `orchestration.getArchivedShellSnapshot` answers:
 * every archived thread and the projects they belong to. The live shell stream never has them.
 */
public typealias ArchivedShellSnapshot =
  io.github.xxfast.t3code.protocol.generated.ArchivedShellSnapshot

/** A `Run` is upstream's "turn". `ordinal` is what the diff RPCs call a turn count. */
public typealias Run = io.github.xxfast.t3code.protocol.generated.Run

public typealias TurnItem = io.github.xxfast.t3code.protocol.generated.TurnItem

/** A plan artifact, `OrchestrationV2PlanArtifact`. */
public typealias PlanArtifact = io.github.xxfast.t3code.protocol.generated.PlanArtifact

/** A step in a plan or todo list, `OrchestrationV2PlanStep`. */
public typealias PlanStep = io.github.xxfast.t3code.protocol.generated.PlanStep

/**
 * What `orchestration.dispatchCommand` takes. Typealiases don't reach nested classes, so code
 * that builds a branch (`Command.ThreadPin`) imports `generated.Command` directly.
 */
public typealias OrchestrationV2Command = io.github.xxfast.t3code.protocol.generated.Command

/** An approval or question the provider is waiting on. */
public typealias RuntimeRequest = io.github.xxfast.t3code.protocol.generated.RuntimeRequest

public typealias ProviderSession = io.github.xxfast.t3code.protocol.generated.ProviderSession

public typealias ProviderThread = io.github.xxfast.t3code.protocol.generated.ProviderThread
public typealias ProviderTurn = io.github.xxfast.t3code.protocol.generated.ProviderTurn

/** A message in the conversation, queued ones included. `id` is the dispatched `messageId`. */
public typealias ConversationMessage =
  io.github.xxfast.t3code.protocol.generated.ConversationMessage

public typealias Checkpoint = io.github.xxfast.t3code.protocol.generated.Checkpoint

/** A subagent the thread started, `OrchestrationV2Subagent`. */
public typealias Subagent = io.github.xxfast.t3code.protocol.generated.Subagent

/** Context carried from one thread to another, `OrchestrationV2ContextTransfer`. */
public typealias ContextTransfer = io.github.xxfast.t3code.protocol.generated.ContextTransfer

/** What `projects.readFile` answers. */
public typealias FileContents = ProjectReadFileResult

public val Thread.archived: Boolean get() = archivedAt != null

public val Thread.pinned: Boolean get() = pinnedAt != null

/**
 * Whether the session grants [scope]. `permissions` is the exact grant and wins when present;
 * older servers send only the legacy `scopes`.
 */
public fun ServerSession.has(scope: String): Boolean =
  if (permissions.isNotEmpty()) scope in permissions else scope in scopes

/** A bearer session minted by `POST /oauth/token`. Stored by the plugin in PasswordSafe. */
@Serializable
public data class Credential(
  val accessToken: String,
  val tokenType: String = "Bearer",
  val scopes: List<String> = emptyList(),
  val expiresInSeconds: Long? = null,
)

/**
 * One open thread: the row, its runs and the items to render, in order, plus the projection's
 * pending requests, attached provider sessions and threads, captured checkpoints, its
 * conversation messages (queued ones have a message long before they have an item), its
 * plans, and its subagents and context transfers.
 */
public data class ThreadView(
  val thread: Thread,
  val runs: List<Run>,
  val items: List<TurnItem>,
  val plans: List<PlanArtifact> = emptyList(),
  val runtimeRequests: List<RuntimeRequest> = emptyList(),
  val providerSessions: List<ProviderSession> = emptyList(),
  val checkpoints: List<Checkpoint> = emptyList(),
  val providerThreads: List<ProviderThread> = emptyList(),
  /** Each provider turn, carrying the live context window usage while one runs. */
  val providerTurns: List<ProviderTurn> = emptyList(),
  val messages: List<ConversationMessage> = emptyList(),
  /** The subagents this thread started, what its Lineage lists. */
  val subagents: List<Subagent> = emptyList(),
  /** Context transfers into or out of this thread. */
  val contextTransfers: List<ContextTransfer> = emptyList(),
  /**
   * How far into the server's command log this view is: the last event's `sequence`, or a
   * snapshot's `snapshotSequence`, whichever is later. Compare with what `dispatch` returned.
   */
  val sequence: Long = 0,
  /** Projected row visibility, so inherited resources can't be answered from a fork. */
  val itemVisibility: Map<String, String> = emptyMap(),
  /** Each projected row's `sourceThreadId` and `sourceItemId`, by item id. */
  val itemSources: Map<String, TurnItemSource> = emptyMap(),
)

/** Where a projected row's item lives: what `orchestration.getTurnItem` is asked for. */
public data class TurnItemSource(val threadId: String, val itemId: String)

/**
 * [item]'s row source. A row the snapshot didn't carry came from a `turn-item.updated` event,
 * which only carries this thread's own items; the server projects those as the item's
 * `threadId` and `id` (`activeLocalTurnItems` in `apps/server/.../ProjectionStore.ts`).
 */
public fun ThreadView.sourceOf(item: TurnItem): TurnItemSource =
  itemSources[item.id] ?: TurnItemSource(item.threadId, item.id)

/** `server.getConfig`, the parts the plugin uses. */
public data class ServerInfo(
  val providers: List<ServerProvider>,
  /**
   * `environment.capabilities.serverResolvedCommandContext`: the server picks queue vs steer
   * itself.
   */
  val serverResolvedCommandContext: Boolean,
  /**
   * The `environment.capabilities` flags that are `true` (`threadSettlement`, `threadSnooze`,
   * ...). Upstream reads an absent flag as unsupported, so this only holds the ones that are on.
   */
  val capabilities: Set<String> = emptySet(),
  /** `environment.label`, what the Sidebar's hover card calls the machine. */
  val environmentLabel: String? = null,
  /**
   * `environment.environmentId`, the server's own id. A thread context record names the thread
   * by it (`threadContextRecord`, apps/web/src/lib/composerContextRecords.ts:161).
   */
  val environmentId: String? = null,
  /**
   * `resolveEnvironmentMachineKind`, packages/contracts/src/server.ts:629: the user's
   * `settings.environmentIcon`, else `environment.platform.machine`, else `server`.
   */
  val machine: String = "server",
  /** The settings that decide a project's scripts, see [ProjectScriptSettings]. */
  val scriptSettings: ProjectScriptSettings = ProjectScriptSettings(),
  /** The settings that decide a project's default model, see [ProjectModelSettings]. */
  val modelSettings: ProjectModelSettings = ProjectModelSettings(),
  /** `settings.snoozePresets`, the snooze menu the user picked in T3's settings. */
  val snoozePresets: List<SnoozePresetSetting> = DEFAULT_SNOOZE_PRESETS,
  /** The settings that decide a project's default runtime mode, see [ProjectRuntimeSettings]. */
  val runtimeSettings: ProjectRuntimeSettings = ProjectRuntimeSettings(),
)

/**
 * Upstream's `ProjectScriptSettings` (packages/shared/src/projectScripts.ts:3), the four
 * `settings` fields of `server.getConfig` that `resolveProjectScripts` reads. A project's
 * scripts live here more often than on its row: the desktop's script editor writes the
 * per-project override, or the defaults every project inherits.
 */
public data class ProjectScriptSettings(
  /** `defaultProjectScripts`: what a project without its own scripts inherits. */
  val defaultProjectScripts: List<ProjectScript> = emptyList(),
  /**
   * `projectScriptOverrides`, the legacy per-project list: a key with a null value means
   * "use the defaults", an absent key means "look at the row".
   */
  val projectScriptOverrides: Map<String, List<ProjectScript>?> = emptyMap(),
  /** `projectSettingsOverrides[id].defaultProjectScripts`, by project id, where defined. */
  val projectSettingsScripts: Map<String, List<ProjectScript>> = emptyMap(),
  /** `projectSettingsFolded`: the legacy overrides have been folded into the defaults. */
  val projectSettingsFolded: Boolean = false,
)

/** `resolveProjectScripts`, packages/shared/src/projectScripts.ts:11, precedence and all. */
public fun resolveProjectScripts(
  settings: ProjectScriptSettings,
  project: Project,
): List<ProjectScript> {
  settings.projectSettingsScripts[project.id]?.let { return it }
  if (settings.projectSettingsFolded) return settings.defaultProjectScripts
  if (project.id in settings.projectScriptOverrides) {
    return settings.projectScriptOverrides[project.id] ?: settings.defaultProjectScripts
  }
  return project.scripts.ifEmpty { settings.defaultProjectScripts }
}

/**
 * The `settings` fields of `server.getConfig` that decide `defaultModelSelection` in
 * `resolveProjectSettings` (packages/shared/src/projectSettings.ts:70). The project row's own
 * `defaultModelSelection` is legacy: once the server has folded it into the settings, the row
 * is stale and the settings alone decide.
 */
public data class ProjectModelSettings(
  /** `defaultModelSelection`, the environment's default for every project. */
  val defaultModelSelection: ModelSelection? = null,
  /**
   * `projectSettingsOverrides[id].defaultModelSelection`, by project id, where the key is
   * present. A null value overrides the default to none.
   */
  val projectSettingsModels: Map<String, ModelSelection?> = emptyMap(),
  /** `projectSettingsFolded`: the rows' legacy fields have been folded into the overrides. */
  val projectSettingsFolded: Boolean = false,
)

/**
 * `resolveProjectSettings(...).settings.defaultModelSelection`, as `resolveProjectOverrides`
 * (projectSettings.ts:114) has it: the project's override, then the row's legacy field until the
 * fold, then the environment's default. Upstream also drops an override on a provider instance
 * the project disables; the plugin skips a pick whose provider isn't ready instead.
 */
public fun resolveProjectDefaultModelSelection(
  settings: ProjectModelSettings,
  project: Project,
): ModelSelection? {
  if (project.id in settings.projectSettingsModels) return settings.projectSettingsModels[project.id]
  if (!settings.projectSettingsFolded) project.defaultModelSelection?.let { return it }
  return settings.defaultModelSelection
}

/** `DEFAULT_RUNTIME_MODE`, packages/contracts/src/providerPolicy.ts:32. */
public const val DEFAULT_RUNTIME_MODE: String = "full-access"

/**
 * The `settings` fields of `server.getConfig` that decide `defaultRuntimeMode` in
 * `resolveProjectSettings` (packages/shared/src/projectSettings.ts:53). The project row has no
 * legacy runtime mode, so the fold doesn't matter here.
 */
public data class ProjectRuntimeSettings(
  /** `defaultRuntimeMode`, the environment's default, [DEFAULT_RUNTIME_MODE] when absent. */
  val defaultRuntimeMode: String = DEFAULT_RUNTIME_MODE,
  /** `projectSettingsOverrides[id].defaultRuntimeMode`, by project id, where defined. */
  val projectSettingsRuntimeModes: Map<String, String> = emptyMap(),
)

/**
 * `resolveProjectSettings(settings, projectId).settings.defaultRuntimeMode`, as ChatView.tsx:921
 * reads it: the project's override, else the environment's default. No project, no override.
 */
public fun resolveProjectDefaultRuntimeMode(
  settings: ProjectRuntimeSettings,
  projectId: String?,
): String = projectId?.let(settings.projectSettingsRuntimeModes::get) ?: settings.defaultRuntimeMode
