// Generated from v0.1.17 by contracts/generate.ts, do not edit.

@file:OptIn(ExperimentalSerializationApi::class)

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

@Serializable
public data class AcpRegistryUrlAuthAction(
  val elicitationId: String,
  val url: String,
  val message: String,
  val createdAt: String? = null,
  val expiresAt: String? = null,
)

@Serializable
public data class AgentFeedbackPreview(
  val kind: String,
  val subject: String,
  val expected: String,
  val actual: String,
  val workaround: String,
  val trace: AgentFeedbackTrace?,
)

@Serializable
public data class AgentFeedbackTrace(
  val turns: Long,
  val textTurns: Long,
  val truncated: Boolean,
  val entries: List<AgentFeedbackTrace.Entry>,
) {
  @Serializable
  public data class Entry(
    val turn: Long,
    val type: String,
    val tool: String? = null,
    val outcome: String? = null,
    val durationMs: Long? = null,
    val length: Long? = null,
    val text: String? = null,
  )
}

@Serializable
public data class AssetImageDimensions(
  val width: Long,
  val height: Long,
)

@Serializable
public data class BooleanProviderOptionDescriptor(
  override val id: String,
  override val label: String,
  override val description: String? = null,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "boolean",
  val currentValue: Boolean? = null,
  override val role: String? = null,
) : ProviderOptionDescriptor

@Serializable(with = ChatAttachmentSerializer::class)
public sealed interface ChatAttachment {
  public val type: String
  public val id: String
  public val name: String
  public val mimeType: String
  public val sizeBytes: Long

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownChatAttachmentSerializer::class)
  public data class Unknown(
    override val type: String,
    override val id: String,
    override val name: String,
    override val mimeType: String,
    override val sizeBytes: Long,
    val raw: JsonObject,
  ) : ChatAttachment
}

public object ChatAttachmentSerializer : KSerializer<ChatAttachment> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<ChatAttachment> =
    when (element["type"]?.jsonPrimitive?.contentOrNull) {
      "image" -> ChatImageAttachment.serializer()
      "file" -> ChatFileAttachment.serializer()
      else -> ChatAttachment.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): ChatAttachment {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(ChatAttachment.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: ChatAttachment) {
    when (value) {
      is ChatImageAttachment -> ChatImageAttachment.serializer().serialize(encoder, value)
      is ChatFileAttachment -> ChatFileAttachment.serializer().serialize(encoder, value)
      is ChatAttachment.Unknown -> ChatAttachment.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownChatAttachmentSerializer : KSerializer<ChatAttachment.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): ChatAttachment.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    fun long(key: String): Long? = raw[key]?.jsonPrimitive?.longOrNull
    return ChatAttachment.Unknown(
      type = string("type") ?: "unknown",
      id = string("id") ?: "",
      name = string("name") ?: "",
      mimeType = string("mimeType") ?: "",
      sizeBytes = long("sizeBytes") ?: 0L,
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: ChatAttachment.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class ChatFileAttachment(
  @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "file",
  override val id: String,
  override val name: String,
  override val mimeType: String,
  override val sizeBytes: Long,
  val source: PastedTextAttachmentSource? = null,
  val fullSizeBytes: Long? = null,
) : ChatAttachment,
  Command.RuntimeRequestRespond.AttachmentsByQuestionIdItem,
  UserInputAttachmentAnswerPayload.AttachmentsByQuestionIdItem

@Serializable
public data class ChatImageAttachment(
  @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "image",
  override val id: String,
  override val name: String,
  override val mimeType: String,
  override val sizeBytes: Long,
  val source: SnapShotSource? = null,
) : ChatAttachment,
  Command.RuntimeRequestRespond.AttachmentsByQuestionIdItem,
  UserInputAttachmentAnswerPayload.AttachmentsByQuestionIdItem

@Serializable
public data class ChatUnknownAttachment(
  val type: String,
  val id: String,
  val name: String,
  val mimeType: String,
  val sizeBytes: Long,
)

@Serializable
public data class DeviceForegroundApp(
  val id: String,
  val name: String? = null,
  val version: String? = null,
)

@Serializable
public data class DevicePlatformAvailability(
  val platform: String,
  val available: Boolean,
  val reason: String? = null,
)

@Serializable
public data class DeviceSession(
  val threadId: String,
  val hostId: String,
  val deviceId: String,
  val openedAs: String? = null,
  val platform: String,
  val openedAt: String,
)

@Serializable
public data class DeviceSettings(
  val appearance: String? = null,
  val textSize: String? = null,
  val reduceMotion: Boolean? = null,
  val increaseContrast: Boolean? = null,
  val reduceTransparency: Boolean? = null,
  val showBorders: Boolean? = null,
  val voiceOver: Boolean? = null,
  val liquidGlass: String? = null,
  val colorFilter: String? = null,
  val networkEnabled: Boolean? = null,
  val location: DeviceSettings.Location? = null,
) {
  @Serializable
  public data class Location(
    val latitude: Double,
    val longitude: Double,
  )
}

@Serializable
public data class DeviceSummary(
  val hostId: String,
  val id: String,
  val platform: String,
  val name: String,
  val version: String,
  val booted: Boolean,
  val physical: Boolean,
)

@Serializable
public data class DeviceToolVersion(
  val requiredVersion: String,
  val installedVersions: List<String>,
  val runningVersion: String?,
)

@Serializable
public data class DeviceToolVersions(
  val hub: DeviceToolVersion,
  val agent: DeviceToolVersion,
)

@Serializable
public data class DiscoveredLocalServer(
  val host: String,
  val port: Long,
  val url: String,
  val processName: String?,
  val pid: Long?,
  val terminal: TerminalClearInput?,
  val agent: PreviewListInput? = null,
)

@Serializable
public data class EnvironmentSpeechModelLinkRequest(
  val path: String,
)

@Serializable
public data class GuestMessageAttribution(
  val guestMessageId: String,
  val name: String,
  val text: String,
  val shareId: String? = null,
)

@Serializable
public data class IssueActor(
  val isBot: Boolean? = null,
  val login: String,
  val name: String?,
  val avatarUrl: String?,
)

@Serializable
public data class IssueLabel(
  val name: String,
  val color: String?,
  val description: String? = null,
)

@Serializable
public data class LastThreadTitleRegeneration(
  val status: String,
  val message: String? = null,
  val requestId: String,
  val completedAt: String,
)

@Serializable
public data class McpStartupFailure(
  val name: String,
  val canDisable: Boolean,
  val definedBy: String,
  val projectId: String?,
  val signIn: McpStartupFailure.SignIn? = null,
) {
  @Serializable
  public data class SignIn(
    val threadId: String,
    val providerThreadId: String,
  )
}

@Serializable
public data class ModelCapabilities(
  val optionDescriptors: List<ProviderOptionDescriptor>? = null,
  val optionProfileId: String? = null,
)

@Serializable
public data class ModelSelection(
  // TODO(contracts): unconstrained upstream (Schema.Unknown or an opaque type)
  val provider: JsonElement? = null,
  // TODO(contracts): unconstrained upstream (Schema.Unknown or an opaque type)
  val instanceId: JsonElement? = null,
  // TODO(contracts): unconstrained upstream (Schema.Unknown or an opaque type)
  val model: JsonElement,
  // TODO(contracts): union of unrelated shapes
  val options: JsonElement? = null,
)

@Serializable
public data class ThreadSearchMatch(
  val threadId: String,
  val projectId: String,
  val source: String,
  val snippet: String,
  val messageCreatedAt: String?,
  val quality: Double? = null,
  val hits: Long? = null,
  val messageId: String? = null,
)

@Serializable
public data class AppThread(
  val createdBy: String,
  val creationSource: String,
  val id: String,
  val projectId: String,
  val title: String,
  val providerInstanceId: String,
  val modelSelection: ModelSelection,
  val runtimeMode: String,
  val interactionMode: String,
  val branch: String?,
  val worktreePath: String?,
  val linkedPullRequest: ThreadLinkedPullRequest? = null,
  val pullRequests: List<ThreadPullRequestLink>? = null,
  val branchPullRequest: ThreadLinkedPullRequest? = null,
  val issues: List<ThreadIssueLink>? = null,
  val activeProviderThreadId: String?,
  val historyOrigin: String? = null,
  val linkOrigin: LinkOrigin? = null,
  val delegatedFrom: LinkedSender? = null,
  val workflowRun: WorkflowOrigin? = null,
  val handoff: ThreadHandoff? = null,
  val movedSubagentBranches: List<String>? = null,
  val lineage: AppThreadLineage,
  val forkedFrom: AppThread.ForkedFrom?,
  val createdAt: String,
  val updatedAt: String,
  val archivedAt: String?,
  val settledOverride: String? = null,
  val settledAt: String? = null,
  val unsettledAt: String? = null,
  val snoozedUntil: String? = null,
  val snoozedAt: String? = null,
  val lastSnoozeWakeAt: String? = null,
  val limitRecovery: LimitRecovery? = null,
  val guestShare: ThreadGuestShare? = null,
  val pinnedAt: String? = null,
  val autoSettleDisabledAt: String? = null,
  val pinOrderKey: String? = null,
  val activeOrderKey: String? = null,
  val activeOrderAt: String? = null,
  val tags: List<String>? = null,
  val group: ThreadGroup? = null,
  val toolOverrides: ThreadToolOverrides? = null,
  val lastVisitedAt: String? = null,
  val opens: ThreadOpens? = null,
  val titleRegeneration: ThreadTitleRegeneration? = null,
  val lastTitleRegeneration: LastThreadTitleRegeneration? = null,
  val titleRenamed: Boolean? = null,
  val rollbackRequestId: String? = null,
  val rollbackFailure: AppThread.RollbackFailure? = null,
  val rollbackUnrestored: AppThread.RollbackUnrestored? = null,
  val deletedAt: String?,
) {
  @Serializable(with = ForkedFrom.ForkedFromSerializer::class)
  public sealed interface ForkedFrom {
    public val type: String

    @Serializable
    public data class ForkedFromRun(
      @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "run",
      val threadId: String,
      val runId: String,
    ) : AppThread.ForkedFrom

    @Serializable
    public data class Node(
      @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "node",
      val nodeId: String,
    ) : AppThread.ForkedFrom

    @Serializable
    public data class ForkedFromProviderThread(
      @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "provider_thread",
      val providerThreadId: String,
      val providerTurnId: String? = null,
    ) : AppThread.ForkedFrom

    /** A variant this build doesn't know. [raw] is the whole object as received. */
    @Serializable(with = ForkedFrom.UnknownForkedFromSerializer::class)
    public data class Unknown(
      override val type: String,
      val raw: JsonObject,
    ) : ForkedFrom

    public object ForkedFromSerializer : KSerializer<ForkedFrom> {
      override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

      private fun select(element: JsonObject): DeserializationStrategy<ForkedFrom> =
        when (element["type"]?.jsonPrimitive?.contentOrNull) {
          "run" -> ForkedFrom.ForkedFromRun.serializer()
          "node" -> ForkedFrom.Node.serializer()
          "provider_thread" -> ForkedFrom.ForkedFromProviderThread.serializer()
          else -> ForkedFrom.Unknown.serializer()
        }

      override fun deserialize(decoder: Decoder): ForkedFrom {
        val input: JsonDecoder = decoder as JsonDecoder
        val element: JsonObject = input.decodeJsonElement().jsonObject
        return try {
          input.json.decodeFromJsonElement(select(element), element)
        } catch (_: IllegalArgumentException) {
          input.json.decodeFromJsonElement(ForkedFrom.Unknown.serializer(), element)
        }
      }

      override fun serialize(encoder: Encoder, value: ForkedFrom) {
        when (value) {
          is ForkedFrom.ForkedFromRun ->
            ForkedFrom.ForkedFromRun.serializer().serialize(encoder, value)
          is ForkedFrom.Node -> ForkedFrom.Node.serializer().serialize(encoder, value)
          is ForkedFrom.ForkedFromProviderThread ->
            ForkedFrom.ForkedFromProviderThread.serializer().serialize(encoder, value)
          is ForkedFrom.Unknown -> ForkedFrom.Unknown.serializer().serialize(encoder, value)
        }
      }
    }

    public object UnknownForkedFromSerializer : KSerializer<ForkedFrom.Unknown> {
      override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

      override fun deserialize(decoder: Decoder): ForkedFrom.Unknown {
        val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
        return ForkedFrom.Unknown(
          type = string("type") ?: "unknown",
          raw = raw,
        )
      }

      override fun serialize(encoder: Encoder, value: ForkedFrom.Unknown) {
        (encoder as JsonEncoder).encodeJsonElement(value.raw)
      }
    }
  }

  @Serializable
  public data class RollbackFailure(
    val requestId: String,
    val message: String,
  )

  @Serializable
  public data class RollbackUnrestored(
    val requestId: String,
    val repositories: List<String>,
  )
}

@Serializable
public data class AppThreadLineage(
  val parentThreadId: String?,
  val relationshipToParent: String?,
  val rootThreadId: String,
  val sideChat: Boolean? = null,
  val workflowStep: Boolean? = null,
)

@Serializable
public data class ApprovalCapabilities(
  val supportsCommandApproval: Boolean,
  val supportsFileReadApproval: Boolean,
  val supportsFileChangeApproval: Boolean,
  val supportsApplyPatchApproval: Boolean,
  val approvalsHaveNativeRequestIds: Boolean,
  val approvalCallbacksAreLiveOnly: Boolean,
  val approvalsCanOriginateFromSubagents: Boolean,
)

@Serializable
public data class Checkpoint(
  val id: String,
  val threadId: String,
  val scopeId: String,
  val runId: String?,
  val nodeId: String,
  val parentCheckpointId: String?,
  val ordinalWithinScope: Long,
  val appRunOrdinal: Long?,
  val ref: String,
  val conversationOnly: Boolean? = null,
  val status: String,
  val files: List<CheckpointFileSummary>,
  val filesTotal: CheckpointFileTotals? = null,
  val capturedAt: String,
)

@Serializable
public data class CheckpointCapabilities(
  val appCanCheckpointFilesystem: Boolean,
  val supportsNestedCheckpointScopes: Boolean,
  val providerCanRollbackConversation: Boolean,
  val providerRollbackReturnsSnapshot: Boolean,
  val providerCanReadConversationSnapshot: Boolean,
)

@Serializable
public data class CheckpointFileSummary(
  val path: String,
  val kind: String,
  val additions: Long,
  val deletions: Long,
)

@Serializable
public data class CheckpointFileTotals(
  val count: Long,
  val additions: Long,
  val deletions: Long,
)

@Serializable
public data class CheckpointRollbackRequest(
  val scopeId: String,
  val checkpointId: String,
  val requestedAt: String,
)

@Serializable
public data class CheckpointScope(
  val id: String,
  val threadId: String,
  val runId: String?,
  val nodeId: String,
  val parentScopeId: String?,
  val providerThreadId: String?,
  val kind: String,
  val ordinalWithinParent: Long,
  val advancesAppRunCount: Boolean,
  val cwd: String,
  val label: String? = null,
  val repositoryPath: String? = null,
  val createdAt: String,
)

@Serializable
public data class ContextCapabilities(
  val acceptsSystemContext: Boolean,
  val acceptsDeveloperContext: Boolean,
  val acceptsSyntheticUserContext: Boolean,
  val canGenerateSummaries: Boolean,
  val canConsumeHandoffSummaries: Boolean,
  val supportsDeltaHandoff: Boolean,
  val supportsFullThreadHandoff: Boolean,
  val maxRecommendedHandoffChars: Long?,
)

@Serializable
public data class ContextHandoff(
  val id: String,
  val transferId: String? = null,
  val threadId: String,
  val targetRunId: String,
  val fromProviderThreadIds: List<String>,
  val toProviderThreadId: String,
  val coveredRunOrdinals: ContextHandoff.CoveredRunOrdinals,
  val strategy: String,
  val status: String,
  val summaryMessageId: String?,
  val summaryText: String,
  val history: ContextHandoff.History? = null,
  val delivery: ContextHandoff.Delivery? = null,
  val detailInTurnItem: Boolean? = null,
  val createdByProviderInstanceId: String?,
  val createdAt: String,
  val updatedAt: String,
) {
  @Serializable
  public data class CoveredRunOrdinals(
    val from: Long,
    val to: Long,
  )

  @Serializable
  public data class History(
    val messages: List<HistoricalMessage>,
    val coverage: String,
    val omittedItems: Long,
    val omittedItemIds: List<String>? = null,
  )

  @Serializable
  public data class Delivery(
    val nativeThreadId: String,
    val status: String,
    val runId: String? = null,
    val itemIds: List<String>,
    val omittedItemIds: List<String>? = null,
  )
}

@Serializable
public data class ContextSourcePoint(
  val threadId: String,
  val runId: String? = null,
  val checkpointId: String? = null,
  val turnItemId: String? = null,
  val providerThreadRef: ProviderRef? = null,
  val providerTurnRef: ProviderRef? = null,
)

@Serializable
public data class ContextTransfer(
  val id: String,
  val type: String,
  val sourceThreadId: String,
  val targetThreadId: String,
  val sourcePoint: ContextSourcePoint,
  val basePoint: ContextSourcePoint?,
  val sourceProviderInstanceId: String?,
  val sourceTokenUsage: ProviderTurnTokenUsage? = null,
  val targetProviderInstanceId: String?,
  val targetRunId: String?,
  val status: String,
  val resolution: ContextTransferResolution?,
  val createdBy: String,
  val error: String?,
  val createdAt: String,
  val updatedAt: String,
  val consumedAt: String?,
)

@Serializable(with = ContextTransferResolutionSerializer::class)
public sealed interface ContextTransferResolution {
  public val strategy: String

  @Serializable
  public data class NativeFork(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val strategy: String = "native_fork",
    val providerThreadRef: ProviderRef,
  ) : ContextTransferResolution

  @Serializable
  public data class PortableContext(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val strategy: String = "portable_context",
    val contextHandoffId: String,
  ) : ContextTransferResolution

  @Serializable
  public data class DeltaContext(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val strategy: String = "delta_context",
    val contextHandoffId: String,
  ) : ContextTransferResolution

  @Serializable
  public data class ForkDeltaContext(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val strategy: String = "fork_delta_context",
    val contextHandoffId: String,
  ) : ContextTransferResolution

  @Serializable
  public data class CheckpointContext(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val strategy: String = "checkpoint_context",
    val contextHandoffId: String,
  ) : ContextTransferResolution

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownContextTransferResolutionSerializer::class)
  public data class Unknown(
    override val strategy: String,
    val raw: JsonObject,
  ) : ContextTransferResolution
}

public object ContextTransferResolutionSerializer : KSerializer<ContextTransferResolution> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<ContextTransferResolution> =
    when (element["strategy"]?.jsonPrimitive?.contentOrNull) {
      "native_fork" -> ContextTransferResolution.NativeFork.serializer()
      "portable_context" -> ContextTransferResolution.PortableContext.serializer()
      "delta_context" -> ContextTransferResolution.DeltaContext.serializer()
      "fork_delta_context" -> ContextTransferResolution.ForkDeltaContext.serializer()
      "checkpoint_context" -> ContextTransferResolution.CheckpointContext.serializer()
      else -> ContextTransferResolution.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): ContextTransferResolution {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(ContextTransferResolution.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: ContextTransferResolution) {
    when (value) {
      is ContextTransferResolution.NativeFork ->
        ContextTransferResolution.NativeFork.serializer().serialize(encoder, value)
      is ContextTransferResolution.PortableContext ->
        ContextTransferResolution.PortableContext.serializer().serialize(encoder, value)
      is ContextTransferResolution.DeltaContext ->
        ContextTransferResolution.DeltaContext.serializer().serialize(encoder, value)
      is ContextTransferResolution.ForkDeltaContext ->
        ContextTransferResolution.ForkDeltaContext.serializer().serialize(encoder, value)
      is ContextTransferResolution.CheckpointContext ->
        ContextTransferResolution.CheckpointContext.serializer().serialize(encoder, value)
      is ContextTransferResolution.Unknown ->
        ContextTransferResolution.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownContextTransferResolutionSerializer :
  KSerializer<ContextTransferResolution.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): ContextTransferResolution.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return ContextTransferResolution.Unknown(
      strategy = string("strategy") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: ContextTransferResolution.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class ConversationMessage(
  val notification: Notification? = null,
  val createdBy: String,
  val creationSource: String,
  val scheduledTaskId: String? = null,
  val followsThreadSelection: Boolean? = null,
  val senderThreadId: String? = null,
  val linkedSender: LinkedSender? = null,
  val idleCompaction: String? = null,
  val workflowScript: Boolean? = null,
  val id: String,
  val threadId: String,
  val runId: String?,
  val nodeId: String?,
  val role: String,
  val text: String,
  val context: MessageContext? = null,
  val attachments: List<ChatAttachment>,
  val mediaSizes: Map<String, AssetImageDimensions>? = null,
  val streaming: Boolean,
  val createdAt: String,
  val updatedAt: String,
  val delegatedCompletion: ConversationMessage.DelegatedCompletion? = null,
) {
  @Serializable
  public data class DelegatedCompletion(
    val parentRunId: String,
    val generation: Long,
    val taskIds: List<String>,
  )
}

@Serializable
public data class DelegatedCompletionCohort(
  val disposition: String,
  val reopenedAfterStop: Boolean? = null,
  val nextGeneration: Long,
  val delivery: DelegatedCompletionDelivery?,
)

@Serializable
public data class DelegatedCompletionDelivery(
  val generation: Long,
  val messageId: String,
  val taskIds: List<String>,
)

@Serializable
public data class DelegatedCompletionTaskDelivery(
  val state: String,
  val observedByRunId: String?,
)

@Serializable
public data class ExecutionNode(
  val id: String,
  val threadId: String,
  val runId: String?,
  val parentNodeId: String?,
  val rootNodeId: String,
  val kind: String,
  val status: String,
  val countsForRun: Boolean,
  val providerThreadId: String?,
  val providerTurnId: String?,
  val nativeItemRef: ProviderRef?,
  val runtimeRequestId: String?,
  val checkpointScopeId: String?,
  val startedAt: String?,
  val completedAt: String?,
)

@Serializable
public data class FileChangeDetail(
  val operation: String,
  val path: String,
  val oldPath: String? = null,
  val fileType: String? = null,
  val mimeType: String? = null,
)

@Serializable
public data class FileSearchResult(
  val fileName: String,
  val line: Long? = null,
  val column: Long? = null,
  val preview: String? = null,
)

@Serializable
public data class HistoricalMessage(
  val role: String,
  val text: String,
  val runStatus: String? = null,
  val usageLimitResume: Boolean? = null,
  val compactionCommand: Boolean? = null,
  val threadId: String,
  val runId: String?,
  val itemId: String,
  val providerThreadId: String?,
  val status: String,
  val kind: String,
)

@Serializable
public data class IdentityCapabilities(
  val nativeThreadIds: String,
  val nativeTurnIds: String,
  val nativeItemIds: String,
  val nativeRequestIds: String,
)

@Serializable
public data class LatestVisibleMessageSummary(
  val id: String,
  val role: String,
  val text: String,
  val updatedAt: String,
)

@Serializable
public data class LimitRecovery(
  val requestId: String? = null,
  val runId: String,
  val resetAt: String,
  val autoResume: Boolean,
  val snooze: Boolean? = null,
)

@Serializable
public data class LimitRecoveryUpdate(
  val runId: String,
  val resetAt: String,
  val autoResume: Boolean? = null,
  val snooze: Boolean? = null,
)

@Serializable
public data class LinkOrigin(
  val sessionId: String,
  val label: String,
  val access: String? = null,
  val adopted: Boolean? = null,
)

@Serializable
public data class LinkedSender(
  val environmentId: String,
  val threadId: String,
  val title: String,
)

@Serializable
public data class ModelSwitch(
  val from: ModelSelection,
  val to: ModelSelection,
)

@Serializable
public data class Notification(
  val source: NotificationSource,
  val sourceRunId: String? = null,
  val outcome: String,
  val summary: String,
  val detail: String? = null,
)

@Serializable(with = NotificationSourceSerializer::class)
public sealed interface NotificationSource {
  public val kind: String

  @Serializable
  public data class DelegatedTask(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "delegated_task",
    val taskIds: List<String>,
    val childThreadId: String? = null,
  ) : NotificationSource

  @Serializable
  public data class BackgroundTask(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "background_task",
    val work: String,
    val childThreadId: String? = null,
  ) : NotificationSource

  @Serializable
  public data class BackgroundCommand(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "background_command",
  ) : NotificationSource

  @Serializable
  public data class NotificationSourceSubagent(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "subagent",
    val childThreadId: String? = null,
  ) : NotificationSource

  @Serializable
  public data class NotificationSourceCommand(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "command",
  ) : NotificationSource

  @Serializable
  public data class Monitor(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "monitor",
    val pullRequest: NotificationSource.Monitor.PullRequest? = null,
    val otherPullRequests: List<NotificationSource.Monitor.OtherPullRequest>? = null,
  ) : NotificationSource {
    @Serializable
    public data class PullRequest(
      val host: String,
      val repository: String,
      val number: Long,
      val watchStartedAt: String,
      val headSha: String?,
      val watchEnded: Boolean? = null,
      val section: NotificationSource.Monitor.PullRequest.Section? = null,
    ) {
      @Serializable
      public data class Section(
        val text: String,
        val outcome: String,
        val summary: String,
      )
    }

    @Serializable
    public data class OtherPullRequest(
      val host: String,
      val repository: String,
      val number: Long,
      val watchStartedAt: String,
      val headSha: String?,
      val watchEnded: Boolean? = null,
      val section: NotificationSource.Monitor.OtherPullRequest.Section? = null,
    ) {
      @Serializable
      public data class Section(
        val text: String,
        val outcome: String,
        val summary: String,
      )
    }
  }

  @Serializable
  public data class System(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "system",
  ) : NotificationSource

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownNotificationSourceSerializer::class)
  public data class Unknown(
    override val kind: String,
    val raw: JsonObject,
  ) : NotificationSource
}

public object NotificationSourceSerializer : KSerializer<NotificationSource> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<NotificationSource> =
    when (element["kind"]?.jsonPrimitive?.contentOrNull) {
      "delegated_task" -> NotificationSource.DelegatedTask.serializer()
      "background_task" -> NotificationSource.BackgroundTask.serializer()
      "background_command" -> NotificationSource.BackgroundCommand.serializer()
      "subagent" -> NotificationSource.NotificationSourceSubagent.serializer()
      "command" -> NotificationSource.NotificationSourceCommand.serializer()
      "monitor" -> NotificationSource.Monitor.serializer()
      "system" -> NotificationSource.System.serializer()
      else -> NotificationSource.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): NotificationSource {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(NotificationSource.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: NotificationSource) {
    when (value) {
      is NotificationSource.DelegatedTask ->
        NotificationSource.DelegatedTask.serializer().serialize(encoder, value)
      is NotificationSource.BackgroundTask ->
        NotificationSource.BackgroundTask.serializer().serialize(encoder, value)
      is NotificationSource.BackgroundCommand ->
        NotificationSource.BackgroundCommand.serializer().serialize(encoder, value)
      is NotificationSource.NotificationSourceSubagent ->
        NotificationSource.NotificationSourceSubagent.serializer().serialize(encoder, value)
      is NotificationSource.NotificationSourceCommand ->
        NotificationSource.NotificationSourceCommand.serializer().serialize(encoder, value)
      is NotificationSource.Monitor ->
        NotificationSource.Monitor.serializer().serialize(encoder, value)
      is NotificationSource.System ->
        NotificationSource.System.serializer().serialize(encoder, value)
      is NotificationSource.Unknown ->
        NotificationSource.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownNotificationSourceSerializer : KSerializer<NotificationSource.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): NotificationSource.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return NotificationSource.Unknown(
      kind = string("kind") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: NotificationSource.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class OlderSettledCount(
  val projectId: String,
  val count: Long,
)

@Serializable
public data class OlderSettledThreads(
  val before: String,
  val asOfSequence: Long,
  val counts: List<OlderSettledCount>,
)

@Serializable(with = PendingBackgroundTaskSerializer::class)
public sealed interface PendingBackgroundTask {
  public val command: String?
  public val itemId: String?
  public val sourceThreadId: String?
  public val taskId: String
  public val description: String?
  public val parentTaskId: String?
  public val nativeItemId: String?
  public val runId: String?
  public val awaited: Boolean?
  public val needsUserAction: Boolean?
  public val needsUserActionAt: String?
  public val kind: String

  @Serializable
  public data class PendingBackgroundTaskSubagent(
    override val command: String? = null,
    override val itemId: String? = null,
    override val sourceThreadId: String? = null,
    override val taskId: String,
    override val description: String? = null,
    override val parentTaskId: String? = null,
    override val nativeItemId: String? = null,
    override val runId: String? = null,
    override val awaited: Boolean? = null,
    override val needsUserAction: Boolean? = null,
    override val needsUserActionAt: String? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "subagent",
    val providerInstanceId: String? = null,
    val childThreadId: String? = null,
  ) : PendingBackgroundTask

  @Serializable
  public data class PendingBackgroundTaskCommand(
    override val command: String? = null,
    override val itemId: String? = null,
    override val sourceThreadId: String? = null,
    override val taskId: String,
    override val description: String? = null,
    override val parentTaskId: String? = null,
    override val nativeItemId: String? = null,
    override val runId: String? = null,
    override val awaited: Boolean? = null,
    override val needsUserAction: Boolean? = null,
    override val needsUserActionAt: String? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "command",
  ) : PendingBackgroundTask

  @Serializable
  public data class Monitor(
    override val command: String? = null,
    override val itemId: String? = null,
    override val sourceThreadId: String? = null,
    override val taskId: String,
    override val description: String? = null,
    override val parentTaskId: String? = null,
    override val nativeItemId: String? = null,
    override val runId: String? = null,
    override val awaited: Boolean? = null,
    override val needsUserAction: Boolean? = null,
    override val needsUserActionAt: String? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "monitor",
  ) : PendingBackgroundTask

  @Serializable
  public data class BackgroundTask(
    override val command: String? = null,
    override val itemId: String? = null,
    override val sourceThreadId: String? = null,
    override val taskId: String,
    override val description: String? = null,
    override val parentTaskId: String? = null,
    override val nativeItemId: String? = null,
    override val runId: String? = null,
    override val awaited: Boolean? = null,
    override val needsUserAction: Boolean? = null,
    override val needsUserActionAt: String? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "background_task",
  ) : PendingBackgroundTask

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownPendingBackgroundTaskSerializer::class)
  public data class Unknown(
    override val command: String?,
    override val itemId: String?,
    override val sourceThreadId: String?,
    override val taskId: String,
    override val description: String?,
    override val parentTaskId: String?,
    override val nativeItemId: String?,
    override val runId: String?,
    override val awaited: Boolean?,
    override val needsUserAction: Boolean?,
    override val needsUserActionAt: String?,
    override val kind: String,
    val raw: JsonObject,
  ) : PendingBackgroundTask
}

public object PendingBackgroundTaskSerializer : KSerializer<PendingBackgroundTask> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<PendingBackgroundTask> =
    when (element["kind"]?.jsonPrimitive?.contentOrNull) {
      "subagent" -> PendingBackgroundTask.PendingBackgroundTaskSubagent.serializer()
      "command" -> PendingBackgroundTask.PendingBackgroundTaskCommand.serializer()
      "monitor" -> PendingBackgroundTask.Monitor.serializer()
      "background_task" -> PendingBackgroundTask.BackgroundTask.serializer()
      else -> PendingBackgroundTask.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): PendingBackgroundTask {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(PendingBackgroundTask.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: PendingBackgroundTask) {
    when (value) {
      is PendingBackgroundTask.PendingBackgroundTaskSubagent ->
        PendingBackgroundTask.PendingBackgroundTaskSubagent.serializer().serialize(encoder, value)
      is PendingBackgroundTask.PendingBackgroundTaskCommand ->
        PendingBackgroundTask.PendingBackgroundTaskCommand.serializer().serialize(encoder, value)
      is PendingBackgroundTask.Monitor ->
        PendingBackgroundTask.Monitor.serializer().serialize(encoder, value)
      is PendingBackgroundTask.BackgroundTask ->
        PendingBackgroundTask.BackgroundTask.serializer().serialize(encoder, value)
      is PendingBackgroundTask.Unknown ->
        PendingBackgroundTask.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownPendingBackgroundTaskSerializer : KSerializer<PendingBackgroundTask.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): PendingBackgroundTask.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    fun boolean(key: String): Boolean? = raw[key]?.jsonPrimitive?.booleanOrNull
    return PendingBackgroundTask.Unknown(
      command = string("command"),
      itemId = string("itemId"),
      sourceThreadId = string("sourceThreadId"),
      taskId = string("taskId") ?: "",
      description = string("description"),
      parentTaskId = string("parentTaskId"),
      nativeItemId = string("nativeItemId"),
      runId = string("runId"),
      awaited = boolean("awaited"),
      needsUserAction = boolean("needsUserAction"),
      needsUserActionAt = string("needsUserActionAt"),
      kind = string("kind") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: PendingBackgroundTask.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class PendingRuntimeRequestSummary(
  val id: String,
  val kind: String,
  val createdAt: String,
  val blocking: Boolean? = null,
  val userOnly: Boolean? = null,
)

@Serializable(with = PlanArtifactSerializer::class)
public sealed interface PlanArtifact {
  public val id: String
  public val threadId: String
  public val runId: String?
  public val nodeId: String
  public val status: String
  public val detailInTurnItem: Boolean?
  public val kind: String

  @Serializable
  public data class ProposedPlan(
    override val id: String,
    override val threadId: String,
    override val runId: String?,
    override val nodeId: String,
    override val status: String,
    override val detailInTurnItem: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "proposed_plan",
    val markdown: String,
  ) : PlanArtifact

  @Serializable
  public data class TodoList(
    override val id: String,
    override val threadId: String,
    override val runId: String?,
    override val nodeId: String,
    override val status: String,
    override val detailInTurnItem: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "todo_list",
    val steps: List<PlanStep>,
    val explanation: String? = null,
    val reportedByRunId: String? = null,
  ) : PlanArtifact

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownPlanArtifactSerializer::class)
  public data class Unknown(
    override val id: String,
    override val threadId: String,
    override val runId: String?,
    override val nodeId: String,
    override val status: String,
    override val detailInTurnItem: Boolean?,
    override val kind: String,
    val raw: JsonObject,
  ) : PlanArtifact
}

public object PlanArtifactSerializer : KSerializer<PlanArtifact> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<PlanArtifact> =
    when (element["kind"]?.jsonPrimitive?.contentOrNull) {
      "proposed_plan" -> PlanArtifact.ProposedPlan.serializer()
      "todo_list" -> PlanArtifact.TodoList.serializer()
      else -> PlanArtifact.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): PlanArtifact {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(PlanArtifact.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: PlanArtifact) {
    when (value) {
      is PlanArtifact.ProposedPlan ->
        PlanArtifact.ProposedPlan.serializer().serialize(encoder, value)
      is PlanArtifact.TodoList -> PlanArtifact.TodoList.serializer().serialize(encoder, value)
      is PlanArtifact.Unknown -> PlanArtifact.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownPlanArtifactSerializer : KSerializer<PlanArtifact.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): PlanArtifact.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    fun boolean(key: String): Boolean? = raw[key]?.jsonPrimitive?.booleanOrNull
    return PlanArtifact.Unknown(
      id = string("id") ?: "",
      threadId = string("threadId") ?: "",
      runId = string("runId"),
      nodeId = string("nodeId") ?: "",
      status = string("status") ?: "",
      detailInTurnItem = boolean("detailInTurnItem"),
      kind = string("kind") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: PlanArtifact.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class PlanStep(
  val id: String,
  val text: String,
  val status: String,
  val durationAnchorAt: String? = null,
  val durationMs: Long? = null,
)

@Serializable
public data class PlanningCapabilities(
  val emitsPlanUpdated: Boolean,
  val emitsTodoList: Boolean,
  val emitsProposedPlan: Boolean,
  val supportsStructuredQuestions: Boolean,
  val planDeltasHaveItemIds: Boolean,
)

@Serializable
public data class ProviderCapabilities(
  val sessions: SessionCapabilities,
  val threads: ThreadCapabilities,
  val turns: TurnCapabilities,
  val streaming: StreamingCapabilities,
  val tools: ToolCapabilities,
  val approvals: ApprovalCapabilities,
  val planning: PlanningCapabilities,
  val subagents: SubagentCapabilities,
  val context: ContextCapabilities,
  val checkpointing: CheckpointCapabilities,
  val identity: IdentityCapabilities,
  val runtimePolicy: RuntimePolicyCapabilities? = null,
)

@Serializable
public data class ProviderFailure(
  val `class`: String,
  val message: String,
  val code: String?,
  val retryable: Boolean?,
  val resetAt: String? = null,
  val verificationUrl: String? = null,
)

@Serializable
public data class ProviderGoal(
  val objective: String,
  val status: String,
  val resumeOnWake: Boolean? = null,
  val tokensUsed: Long? = null,
  val tokenBudget: Long? = null,
  val timeUsedSeconds: Long? = null,
  val checks: Long? = null,
  val lastCheck: String? = null,
)

@Serializable
public data class ProviderRef(
  val driver: String,
  val nativeId: String?,
  val strength: String,
  val fingerprint: String? = null,
  val ordinal: Long? = null,
)

@Serializable
public data class ProviderRetry(
  val attempt: Long,
  val maxAttempts: Long?,
  val retryDelayMs: Long?,
)

@Serializable
public data class ProviderSession(
  val id: String,
  val driver: String,
  val providerInstanceId: String,
  val status: String,
  val cwd: String,
  val model: String?,
  val capabilities: ProviderCapabilities,
  val extensionStatuses: List<ProviderSession.ExtensionStatus>? = null,
  val startupPhase: String? = null,
  val startupPhaseThreadId: String? = null,
  val createdAt: String,
  val updatedAt: String,
  val lastError: String?,
) {
  @Serializable
  public data class ExtensionStatus(
    val key: String,
    val text: String,
  )
}

@Serializable
public data class ProviderSessionDetached(
  val providerSessionId: String,
  val detachedAt: String,
  val reason: String? = null,
)

@Serializable
public data class ProviderThread(
  val id: String,
  val driver: String,
  val providerInstanceId: String,
  val providerSessionId: String?,
  val appThreadId: String?,
  val ownerNodeId: String?,
  val nativeThreadRef: ProviderRef?,
  val nativeConversationHeadRef: ProviderRef?,
  val status: String,
  val firstRunOrdinal: Long?,
  val lastRunOrdinal: Long?,
  val handoffIds: List<String>,
  val forkedFrom: ProviderThread.ForkedFrom?,
  val pendingBackgroundTasks: List<PendingBackgroundTask>? = null,
  val contextUsage: ThreadTokenUsageSnapshot? = null,
  val nativeMetadata: ProviderThreadNativeMetadata? = null,
  val goal: ProviderGoal? = null,
  val createdAt: String,
  val updatedAt: String,
) {
  @Serializable
  public data class ForkedFrom(
    val providerThreadId: String,
    val providerTurnId: String? = null,
    val checkpointId: String? = null,
  )
}

@Serializable
public data class ProviderThreadNativeMetadata(
  val cursorStoreCwd: String? = null,
  val modelSelection: ModelSelection? = null,
  val title: String? = null,
  val updatedAt: String? = null,
  val itemIdentityVersion: Long? = null,
  val forkHeadMessageId: String? = null,
  val claudeAttachmentBudget: ProviderThreadNativeMetadata.ClaudeAttachmentBudget? = null,
  val claudeDeliveredAppContext: Map<String, String>? = null,
) {
  @Serializable
  public data class ClaudeAttachmentBudget(
    val bytesUsed: Long,
    val pagesUsed: Long,
  )
}

@Serializable
public data class ProviderTurn(
  val id: String,
  val providerThreadId: String,
  val nodeId: String,
  val runAttemptId: String?,
  val nativeTurnRef: ProviderRef?,
  val nativeThreadRef: ProviderRef? = null,
  val ordinal: Long,
  val status: String,
  val startedAt: String?,
  val completedAt: String?,
  val tokenUsage: ProviderTurnTokenUsage? = null,
  val turnTokenUsage: TurnTokenUsage? = null,
  val model: String? = null,
  val promptDropped: Boolean? = null,
)

@Serializable
public data class ProviderTurnTokenUsage(
  val usedTokens: Long,
  val maxTokens: Long? = null,
  val inputTokens: Long? = null,
  val cachedInputTokens: Long? = null,
  val outputTokens: Long? = null,
  val reasoningOutputTokens: Long? = null,
  val promptCacheTtlMs: Long? = null,
  val autoCompactThreshold: Long? = null,
  val promptCacheExpiresAt: String? = null,
  val updatedAt: String,
)

@Serializable
public data class RemoteTaskChild(
  val environmentId: String,
  val threadId: String,
  val label: String,
  val title: String? = null,
  val runId: String? = null,
  val stoppedThere: Boolean? = null,
  val stopCount: Long? = null,
)

@Serializable
public data class RestartCancelledBackgroundWork(
  val kind: String,
  val label: String,
  val id: String? = null,
  val awaited: Boolean? = null,
)

@Serializable
public data class RunAttempt(
  val id: String,
  val nativeThreadId: String? = null,
  val runId: String,
  val attemptOrdinal: Long,
  val rootNodeId: String,
  val providerInstanceId: String,
  val providerThreadId: String,
  val providerTurnId: String?,
  val reason: String,
  val status: String,
  val startedAt: String?,
  val completedAt: String?,
  val startedModes: RunAttempt.StartedModes? = null,
) {
  @Serializable
  public data class StartedModes(
    val runtimeMode: String,
    val interactionMode: String,
  )
}

@Serializable
public data class RunBackgroundWorkCancelled(
  val runId: String,
  val restartCancelledBackgroundWork: List<RestartCancelledBackgroundWork>,
)

@Serializable
public data class RunOutput(
  // Any JSON (`Schema.Json`), checked against the run's outputSchema.
  val value: JsonElement,
  val submittedAt: String,
)

@Serializable
public data class RunOutputSubmitted(
  val runId: String,
  val output: RunOutput,
)

@Serializable
public data class RuntimePolicyCapabilities(
  val enforcement: String,
)

@Serializable
public data class SecretRequestField(
  val name: String,
  val label: String,
  val placeholder: String? = null,
  val secret: Boolean? = null,
  val optional: Boolean? = null,
)

@Serializable
public data class SessionCapabilities(
  val supportsMultipleProviderThreadsPerSession: Boolean,
  val supportsModelSwitchInSession: Boolean,
  val supportsProviderSwitchingViaHandoff: Boolean,
  val supportsRuntimeModeSwitchInSession: Boolean,
  val pendingRequestsSurviveRestart: Boolean,
)

@Serializable
public data class ShellSnapshot(
  val schemaVersion: Long,
  val snapshotSequence: Long,
  val threads: List<ThreadShell>,
  val archivedThreads: List<ThreadShell>,
  val projects: List<ProjectShell>,
  val olderSettled: OlderSettledThreads? = null,
)

@Serializable
public data class StreamingCapabilities(
  val streamsAssistantText: Boolean,
  val streamsReasoning: Boolean,
  val streamsToolOutput: Boolean,
  val streamsPlanText: Boolean,
  val emitsMessageCompleted: Boolean,
)

@Serializable
public data class Subagent(
  val id: String,
  val threadId: String,
  val runId: String?,
  val parentNodeId: String,
  val origin: String,
  val createdBy: String,
  val driver: String,
  val providerInstanceId: String,
  val providerThreadId: String?,
  val childThreadId: String?,
  val remoteChild: RemoteTaskChild? = null,
  val nativeTaskRef: ProviderRef?,
  val prompt: String,
  val title: String?,
  val model: String?,
  val modelSelection: ModelSelection? = null,
  val executedModel: String? = null,
  val completionWake: String? = null,
  val completionDelivery: DelegatedCompletionTaskDelivery? = null,
  val cancelledRunId: String? = null,
  val status: String,
  val parked: Boolean? = null,
  val progress: String? = null,
  val workflow: SubagentWorkflow? = null,
  val result: String?,
  val startedAt: String?,
  val completedAt: String?,
  val updatedAt: String,
  val promptOmitted: Boolean? = null,
  val resultOmitted: Boolean? = null,
)

@Serializable
public data class SubagentCapabilities(
  val supportsSubagents: Boolean,
  val exposesSubagentThreadIds: Boolean,
  val emitsSubagentLifecycle: Boolean,
  val canWaitForSubagents: Boolean,
  val canCloseSubagents: Boolean,
  val canForkSubagentThread: Boolean,
)

@Serializable
public data class SubagentWorkflow(
  val name: String? = null,
  val runHandles: WorkflowRunHandles? = null,
  val phases: List<WorkflowPhase>,
  val agents: List<WorkflowAgent>,
  val totalTokens: Long? = null,
  val toolCalls: Long? = null,
  val durationMs: Long? = null,
)

@Serializable
public data class ThreadCapabilities(
  val canCreateEmptyThread: Boolean,
  val canReadThreadSnapshot: Boolean,
  val canRollbackThread: Boolean,
  val canForkThread: Boolean,
  val canForkFromTurn: Boolean,
  val canForkWhileSourceRunning: Boolean? = null,
  val canForkFromSubagentThread: Boolean,
  val exposesNativeThreadId: Boolean,
)

@Serializable(with = ThreadForkSourcePointSerializer::class)
public sealed interface ThreadForkSourcePoint {
  public val type: String

  @Serializable
  public data class LatestStable(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "latest_stable",
  ) : ThreadForkSourcePoint

  @Serializable
  public data class ThreadForkSourcePointRun(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "run",
    val runId: String,
  ) : ThreadForkSourcePoint

  @Serializable
  public data class ThreadForkSourcePointCheckpoint(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "checkpoint",
    val checkpointId: String,
  ) : ThreadForkSourcePoint

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownThreadForkSourcePointSerializer::class)
  public data class Unknown(
    override val type: String,
    val raw: JsonObject,
  ) : ThreadForkSourcePoint
}

public object ThreadForkSourcePointSerializer : KSerializer<ThreadForkSourcePoint> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<ThreadForkSourcePoint> =
    when (element["type"]?.jsonPrimitive?.contentOrNull) {
      "latest_stable" -> ThreadForkSourcePoint.LatestStable.serializer()
      "run" -> ThreadForkSourcePoint.ThreadForkSourcePointRun.serializer()
      "checkpoint" -> ThreadForkSourcePoint.ThreadForkSourcePointCheckpoint.serializer()
      else -> ThreadForkSourcePoint.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): ThreadForkSourcePoint {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(ThreadForkSourcePoint.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: ThreadForkSourcePoint) {
    when (value) {
      is ThreadForkSourcePoint.LatestStable ->
        ThreadForkSourcePoint.LatestStable.serializer().serialize(encoder, value)
      is ThreadForkSourcePoint.ThreadForkSourcePointRun ->
        ThreadForkSourcePoint.ThreadForkSourcePointRun.serializer().serialize(encoder, value)
      is ThreadForkSourcePoint.ThreadForkSourcePointCheckpoint ->
        ThreadForkSourcePoint.ThreadForkSourcePointCheckpoint.serializer().serialize(encoder, value)
      is ThreadForkSourcePoint.Unknown ->
        ThreadForkSourcePoint.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownThreadForkSourcePointSerializer : KSerializer<ThreadForkSourcePoint.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): ThreadForkSourcePoint.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return ThreadForkSourcePoint.Unknown(
      type = string("type") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: ThreadForkSourcePoint.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable(with = ThreadHandoffSerializer::class)
public sealed interface ThreadHandoff {
  public val state: String
  public val handoffId: String
  public val environmentId: String
  public val label: String

  @Serializable
  public data class Pending(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val state: String = "pending",
    override val handoffId: String,
    override val environmentId: String,
    override val label: String,
    val projectId: String? = null,
    val continuationPrompt: String? = null,
    val acceptedAt: String? = null,
  ) : ThreadHandoff

  @Serializable
  public data class Departing(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val state: String = "departing",
    override val handoffId: String,
    override val environmentId: String,
    override val label: String,
    val projectId: String? = null,
    val continuationPrompt: String? = null,
    val confirmingImport: Boolean? = null,
    val sentBundle: ThreadHandoff.Departing.SentBundle? = null,
    val sentScratch: String? = null,
  ) : ThreadHandoff {
    @Serializable
    public data class SentBundle(
      val attachmentId: String,
      val branch: String?,
      val tip: String,
      val snapshot: String,
    )
  }

  @Serializable
  public data class Departed(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val state: String = "departed",
    override val handoffId: String,
    override val environmentId: String,
    override val label: String,
    val threadId: String,
  ) : ThreadHandoff

  @Serializable
  public data class Failed(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val state: String = "failed",
    override val handoffId: String,
    override val environmentId: String,
    override val label: String,
    val lastError: String,
  ) : ThreadHandoff

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownThreadHandoffSerializer::class)
  public data class Unknown(
    override val state: String,
    override val handoffId: String,
    override val environmentId: String,
    override val label: String,
    val raw: JsonObject,
  ) : ThreadHandoff
}

public object ThreadHandoffSerializer : KSerializer<ThreadHandoff> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<ThreadHandoff> =
    when (element["state"]?.jsonPrimitive?.contentOrNull) {
      "pending" -> ThreadHandoff.Pending.serializer()
      "departing" -> ThreadHandoff.Departing.serializer()
      "departed" -> ThreadHandoff.Departed.serializer()
      "failed" -> ThreadHandoff.Failed.serializer()
      else -> ThreadHandoff.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): ThreadHandoff {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(ThreadHandoff.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: ThreadHandoff) {
    when (value) {
      is ThreadHandoff.Pending -> ThreadHandoff.Pending.serializer().serialize(encoder, value)
      is ThreadHandoff.Departing -> ThreadHandoff.Departing.serializer().serialize(encoder, value)
      is ThreadHandoff.Departed -> ThreadHandoff.Departed.serializer().serialize(encoder, value)
      is ThreadHandoff.Failed -> ThreadHandoff.Failed.serializer().serialize(encoder, value)
      is ThreadHandoff.Unknown -> ThreadHandoff.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownThreadHandoffSerializer : KSerializer<ThreadHandoff.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): ThreadHandoff.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return ThreadHandoff.Unknown(
      state = string("state") ?: "unknown",
      handoffId = string("handoffId") ?: "",
      environmentId = string("environmentId") ?: "",
      label = string("label") ?: "",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: ThreadHandoff.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable(with = ThreadLaunchWorkspaceStrategySerializer::class)
public sealed interface ThreadLaunchWorkspaceStrategy {
  public val type: String
  public val branch: String?

  @Serializable
  public data class Root(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "root",
    override val branch: String? = null,
  ) : ThreadLaunchWorkspaceStrategy

  @Serializable
  public data class ExistingWorktree(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "existing_worktree",
    val worktreePath: String,
    override val branch: String? = null,
  ) : ThreadLaunchWorkspaceStrategy

  @Serializable
  public data class Worktree(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "worktree",
    val baseRef: String,
    override val branch: String? = null,
    val startFromOrigin: Boolean? = null,
    val repositories: List<EnvironmentSpeechModelLinkRequest>? = null,
    val discoveredOptional: Boolean? = null,
  ) : ThreadLaunchWorkspaceStrategy

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownThreadLaunchWorkspaceStrategySerializer::class)
  public data class Unknown(
    override val type: String,
    override val branch: String?,
    val raw: JsonObject,
  ) : ThreadLaunchWorkspaceStrategy
}

public object ThreadLaunchWorkspaceStrategySerializer : KSerializer<ThreadLaunchWorkspaceStrategy> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<ThreadLaunchWorkspaceStrategy> =
    when (element["type"]?.jsonPrimitive?.contentOrNull) {
      "root" -> ThreadLaunchWorkspaceStrategy.Root.serializer()
      "existing_worktree" -> ThreadLaunchWorkspaceStrategy.ExistingWorktree.serializer()
      "worktree" -> ThreadLaunchWorkspaceStrategy.Worktree.serializer()
      else -> ThreadLaunchWorkspaceStrategy.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): ThreadLaunchWorkspaceStrategy {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(ThreadLaunchWorkspaceStrategy.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: ThreadLaunchWorkspaceStrategy) {
    when (value) {
      is ThreadLaunchWorkspaceStrategy.Root ->
        ThreadLaunchWorkspaceStrategy.Root.serializer().serialize(encoder, value)
      is ThreadLaunchWorkspaceStrategy.ExistingWorktree ->
        ThreadLaunchWorkspaceStrategy.ExistingWorktree.serializer().serialize(encoder, value)
      is ThreadLaunchWorkspaceStrategy.Worktree ->
        ThreadLaunchWorkspaceStrategy.Worktree.serializer().serialize(encoder, value)
      is ThreadLaunchWorkspaceStrategy.Unknown ->
        ThreadLaunchWorkspaceStrategy.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownThreadLaunchWorkspaceStrategySerializer :
  KSerializer<ThreadLaunchWorkspaceStrategy.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): ThreadLaunchWorkspaceStrategy.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return ThreadLaunchWorkspaceStrategy.Unknown(
      type = string("type") ?: "unknown",
      branch = string("branch"),
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: ThreadLaunchWorkspaceStrategy.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class ThreadOpens(
  val openedAt: Double,
  val scoredAt: Double? = null,
  val score: Double,
  val picks: List<ThreadOpens.Pick>,
) {
  @Serializable
  public data class Pick(
    val query: String,
    val at: Double,
  )
}

@Serializable
public data class ThreadShellPatch(
  val createdBy: String? = null,
  val creationSource: String? = null,
  val projectId: String? = null,
  val title: String? = null,
  val providerInstanceId: String? = null,
  val modelSelection: ModelSelection? = null,
  val runtimeMode: String? = null,
  val interactionMode: String? = null,
  val branch: String? = null,
  val worktreePath: String? = null,
  val linkedPullRequest: ThreadLinkedPullRequest? = null,
  val pullRequests: List<ThreadPullRequestLink>? = null,
  val branchPullRequest: ThreadLinkedPullRequest? = null,
  val issues: List<ThreadIssueLink>? = null,
  val lineage: AppThreadLineage? = null,
  val forkedFrom: ThreadShellPatch.ForkedFrom? = null,
  val activeProviderThreadId: String? = null,
  val historyOrigin: String? = null,
  val linkOrigin: LinkOrigin? = null,
  val delegatedFrom: LinkedSender? = null,
  val workflowRun: WorkflowOrigin? = null,
  val handoff: ThreadHandoff? = null,
  val latestRunId: String? = null,
  val latestRunRequestedAt: String? = null,
  val latestRunStartedAt: String? = null,
  val latestRunCompletedAt: String? = null,
  val latestRunStopRequested: Boolean? = null,
  val latestRunBackgroundWake: Boolean? = null,
  val latestRunQuiet: Boolean? = null,
  val activeRunId: String? = null,
  val activityRunStartedAt: String? = null,
  val activityRunStatus: String? = null,
  val blockedOnThreadWait: Boolean? = null,
  val handoffBlocked: Boolean? = null,
  val status: String? = null,
  val lastError: String? = null,
  val lastErrorClass: String? = null,
  val lastErrorCode: String? = null,
  val usageLimitResetAt: String? = null,
  val pendingRuntimeRequest: PendingRuntimeRequestSummary? = null,
  val pendingGuestMessageCount: Long? = null,
  val latestVisibleMessage: LatestVisibleMessageSummary? = null,
  val latestUserMessageAt: String? = null,
  val latestUserAuthoredMessageAt: String? = null,
  val hasActionableProposedPlan: Boolean? = null,
  val pendingBackgroundTasks: List<PendingBackgroundTask> = emptyList(),
  val runningSubagentCount: Long? = null,
  val providerInstanceHistory: List<String> = emptyList(),
  val goal: ProviderGoal? = null,
  val itemCount: Long? = null,
  val visibleItemCount: Long? = null,
  val createdAt: String? = null,
  val updatedAt: String? = null,
  val archivedAt: String? = null,
  val settledOverride: String? = null,
  val settledAt: String? = null,
  val unsettledAt: String? = null,
  val snoozedUntil: String? = null,
  val snoozedAt: String? = null,
  val limitRecovery: LimitRecovery? = null,
  val pinnedAt: String? = null,
  val autoSettleDisabledAt: String? = null,
  val pinOrderKey: String? = null,
  val activeOrderKey: String? = null,
  val activeOrderAt: String? = null,
  val tags: List<String>? = null,
  val group: ThreadGroup? = null,
  val toolOverrides: ThreadToolOverrides? = null,
  val lastVisitedAt: String? = null,
  val opens: ThreadOpens? = null,
  val titleRegeneration: ThreadTitleRegeneration? = null,
  val lastTitleRegeneration: LastThreadTitleRegeneration? = null,
  val deletedAt: String? = null,
) {
  @Serializable(with = ForkedFrom.ForkedFromSerializer::class)
  public sealed interface ForkedFrom {
    public val type: String

    @Serializable
    public data class ForkedFromRun(
      @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "run",
      val threadId: String,
      val runId: String,
    ) : ThreadShellPatch.ForkedFrom

    @Serializable
    public data class Node(
      @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "node",
      val nodeId: String,
    ) : ThreadShellPatch.ForkedFrom

    @Serializable
    public data class ForkedFromProviderThread(
      @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "provider_thread",
      val providerThreadId: String,
      val providerTurnId: String? = null,
    ) : ThreadShellPatch.ForkedFrom

    /** A variant this build doesn't know. [raw] is the whole object as received. */
    @Serializable(with = ForkedFrom.UnknownForkedFromSerializer::class)
    public data class Unknown(
      override val type: String,
      val raw: JsonObject,
    ) : ForkedFrom

    public object ForkedFromSerializer : KSerializer<ForkedFrom> {
      override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

      private fun select(element: JsonObject): DeserializationStrategy<ForkedFrom> =
        when (element["type"]?.jsonPrimitive?.contentOrNull) {
          "run" -> ForkedFrom.ForkedFromRun.serializer()
          "node" -> ForkedFrom.Node.serializer()
          "provider_thread" -> ForkedFrom.ForkedFromProviderThread.serializer()
          else -> ForkedFrom.Unknown.serializer()
        }

      override fun deserialize(decoder: Decoder): ForkedFrom {
        val input: JsonDecoder = decoder as JsonDecoder
        val element: JsonObject = input.decodeJsonElement().jsonObject
        return try {
          input.json.decodeFromJsonElement(select(element), element)
        } catch (_: IllegalArgumentException) {
          input.json.decodeFromJsonElement(ForkedFrom.Unknown.serializer(), element)
        }
      }

      override fun serialize(encoder: Encoder, value: ForkedFrom) {
        when (value) {
          is ForkedFrom.ForkedFromRun ->
            ForkedFrom.ForkedFromRun.serializer().serialize(encoder, value)
          is ForkedFrom.Node -> ForkedFrom.Node.serializer().serialize(encoder, value)
          is ForkedFrom.ForkedFromProviderThread ->
            ForkedFrom.ForkedFromProviderThread.serializer().serialize(encoder, value)
          is ForkedFrom.Unknown -> ForkedFrom.Unknown.serializer().serialize(encoder, value)
        }
      }
    }

    public object UnknownForkedFromSerializer : KSerializer<ForkedFrom.Unknown> {
      override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

      override fun deserialize(decoder: Decoder): ForkedFrom.Unknown {
        val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
        return ForkedFrom.Unknown(
          type = string("type") ?: "unknown",
          raw = raw,
        )
      }

      override fun serialize(encoder: Encoder, value: ForkedFrom.Unknown) {
        (encoder as JsonEncoder).encodeJsonElement(value.raw)
      }
    }
  }
}

@Serializable
public data class ThreadVisit(
  val lastVisitedAt: String? = null,
  val opens: ThreadOpens? = null,
)

@Serializable
public data class ToolCapabilities(
  val exposesToolItemIds: Boolean,
  val emitsToolStarted: Boolean,
  val emitsToolCompleted: Boolean,
  val emitsToolOutput: Boolean,
  val supportsMcpTools: Boolean,
  val supportsDynamicToolCallbacks: Boolean,
  val supportsBackgroundWait: Boolean? = null,
)

@Serializable
public data class TurnCapabilities(
  val supportsNativeGoals: Boolean? = null,
  val exposesNativeTurnId: Boolean,
  val emitsTurnStarted: Boolean,
  val emitsTurnCompleted: Boolean,
  val supportsInterrupt: Boolean,
  val supportsNativeResume: Boolean? = null,
  val supportsActiveSteering: Boolean,
  val activeSteeringInterruptsTools: Boolean? = null,
  val activeSteeringAcceptsAttachments: Boolean? = null,
  val activeSteeringDuringCompaction: Boolean? = null,
  val supportsSteeringByInterruptRestart: Boolean,
  val supportsQueuedMessages: Boolean,
  val terminalStatusQuality: String,
)

@Serializable
public data class UserInputQuestion(
  val id: String,
  val header: String,
  val question: String,
  val options: List<UserInputQuestion.Option>,
  val multiSelect: Boolean? = null,
  val minSelections: Long? = null,
  val allowCustomAnswer: Boolean? = null,
  val initialAnswer: String? = null,
  val required: Boolean? = null,
) {
  @Serializable
  public data class Option(
    val label: String,
    val description: String,
    val value: String? = null,
    val preview: String? = null,
  )
}

@Serializable
public data class WebSearchResult(
  val title: String? = null,
  val url: String? = null,
  val snippet: String? = null,
)

@Serializable
public data class WorkflowAgent(
  val index: Long,
  val label: String,
  val agentId: String? = null,
  val childThreadId: String? = null,
  val state: String,
  val stopped: Boolean? = null,
  val cached: Boolean? = null,
  val phaseIndex: Long? = null,
  val phaseTitle: String? = null,
  val model: String? = null,
  val effort: String? = null,
  val speed: String? = null,
  val attempt: Long? = null,
  val totalTokens: Long? = null,
  val toolCalls: Long? = null,
  val durationMs: Long? = null,
  val queuedAt: Long? = null,
  val startedAt: Long? = null,
  val completedAt: Long? = null,
  val prompt: String? = null,
  val result: String? = null,
)

@Serializable
public data class WorkflowOrigin(
  val environmentId: String,
  val runId: String,
  val workflow: String,
  val step: String,
)

@Serializable
public data class WorkflowPhase(
  val index: Long,
  val title: String,
)

@Serializable
public data class WorkflowRunHandles(
  val runId: String? = null,
  val transcriptDir: String? = null,
  val scriptPath: String? = null,
)

@Serializable
public data class PastedTextAttachmentSource(
  @SerialName("_tag") val tag: String,
)

@Serializable(with = PreviewNavStatusSerializer::class)
public sealed interface PreviewNavStatus {
  public val tag: String

  @Serializable
  public data class Idle(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val tag: String = "Idle",
  ) : PreviewNavStatus

  @Serializable
  public data class Loading(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    override val tag: String = "Loading",
    val url: String,
    val title: String,
  ) : PreviewNavStatus

  @Serializable
  public data class Success(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    override val tag: String = "Success",
    val url: String,
    val title: String,
  ) : PreviewNavStatus

  @Serializable
  public data class LoadFailed(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    override val tag: String = "LoadFailed",
    val url: String,
    val title: String,
    val code: Long,
    val description: String,
    val download: PreviewNavStatus.LoadFailed.Download? = null,
  ) : PreviewNavStatus {
    @Serializable
    public data class Download(
      val id: String,
      val fileName: String,
    )
  }

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownPreviewNavStatusSerializer::class)
  public data class Unknown(
    override val tag: String,
    val raw: JsonObject,
  ) : PreviewNavStatus
}

public object PreviewNavStatusSerializer : KSerializer<PreviewNavStatus> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<PreviewNavStatus> =
    when (element["_tag"]?.jsonPrimitive?.contentOrNull) {
      "Idle" -> PreviewNavStatus.Idle.serializer()
      "Loading" -> PreviewNavStatus.Loading.serializer()
      "Success" -> PreviewNavStatus.Success.serializer()
      "LoadFailed" -> PreviewNavStatus.LoadFailed.serializer()
      else -> PreviewNavStatus.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): PreviewNavStatus {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(PreviewNavStatus.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: PreviewNavStatus) {
    when (value) {
      is PreviewNavStatus.Idle -> PreviewNavStatus.Idle.serializer().serialize(encoder, value)
      is PreviewNavStatus.Loading -> PreviewNavStatus.Loading.serializer().serialize(encoder, value)
      is PreviewNavStatus.Success -> PreviewNavStatus.Success.serializer().serialize(encoder, value)
      is PreviewNavStatus.LoadFailed ->
        PreviewNavStatus.LoadFailed.serializer().serialize(encoder, value)
      is PreviewNavStatus.Unknown -> PreviewNavStatus.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownPreviewNavStatusSerializer : KSerializer<PreviewNavStatus.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): PreviewNavStatus.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return PreviewNavStatus.Unknown(
      tag = string("_tag") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: PreviewNavStatus.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class PreviewSessionSnapshot(
  val threadId: String,
  val tabId: String,
  val navStatus: PreviewNavStatus,
  val canGoBack: Boolean,
  val canGoForward: Boolean,
  val viewport: PreviewViewportSetting? = null,
  val colorScheme: String? = null,
  val zoomFactor: Double? = null,
  val profileId: String? = null,
  val runtime: String? = null,
  val headless: Boolean? = null,
  val automationOwner: String? = null,
  val reveal: Boolean? = null,
  val revealRequest: PreviewSessionSnapshot.RevealRequest? = null,
  val openerTabId: String? = null,
  val updatedAt: String,
) {
  @Serializable
  public data class RevealRequest(
    val id: String,
    val force: Boolean,
  )
}

@Serializable(with = PreviewViewportSettingSerializer::class)
public sealed interface PreviewViewportSetting {
  public val tag: String

  @Serializable
  public data class Fill(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val tag: String = "fill",
  ) : PreviewViewportSetting

  @Serializable
  public data class Freeform(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    override val tag: String = "freeform",
    val width: Long,
    val height: Long,
  ) : PreviewViewportSetting

  @Serializable
  public data class Preset(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    override val tag: String = "preset",
    val width: Long,
    val height: Long,
    val presetId: String,
  ) : PreviewViewportSetting

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownPreviewViewportSettingSerializer::class)
  public data class Unknown(
    override val tag: String,
    val raw: JsonObject,
  ) : PreviewViewportSetting
}

public object PreviewViewportSettingSerializer : KSerializer<PreviewViewportSetting> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<PreviewViewportSetting> =
    when (element["_tag"]?.jsonPrimitive?.contentOrNull) {
      "fill" -> PreviewViewportSetting.Fill.serializer()
      "freeform" -> PreviewViewportSetting.Freeform.serializer()
      "preset" -> PreviewViewportSetting.Preset.serializer()
      else -> PreviewViewportSetting.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): PreviewViewportSetting {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(PreviewViewportSetting.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: PreviewViewportSetting) {
    when (value) {
      is PreviewViewportSetting.Fill ->
        PreviewViewportSetting.Fill.serializer().serialize(encoder, value)
      is PreviewViewportSetting.Freeform ->
        PreviewViewportSetting.Freeform.serializer().serialize(encoder, value)
      is PreviewViewportSetting.Preset ->
        PreviewViewportSetting.Preset.serializer().serialize(encoder, value)
      is PreviewViewportSetting.Unknown ->
        PreviewViewportSetting.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownPreviewViewportSettingSerializer :
  KSerializer<PreviewViewportSetting.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): PreviewViewportSetting.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return PreviewViewportSetting.Unknown(
      tag = string("_tag") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: PreviewViewportSetting.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class ProjectEntry(
  val path: String,
  val kind: String,
  val ignored: Boolean? = null,
)

@Serializable(with = ProjectIconOverrideSerializer::class)
public sealed interface ProjectIconOverride {
  public val kind: String

  @Serializable
  public data class Lucide(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "lucide",
    val name: String,
    val color: String,
  ) : ProjectIconOverride

  @Serializable
  public data class Emoji(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "emoji",
    val emoji: String,
  ) : ProjectIconOverride

  @Serializable
  public data class Monogram(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "monogram",
    val text: String,
    val color: String,
  ) : ProjectIconOverride

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownProjectIconOverrideSerializer::class)
  public data class Unknown(
    override val kind: String,
    val raw: JsonObject,
  ) : ProjectIconOverride
}

public object ProjectIconOverrideSerializer : KSerializer<ProjectIconOverride> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<ProjectIconOverride> =
    when (element["kind"]?.jsonPrimitive?.contentOrNull) {
      "lucide" -> ProjectIconOverride.Lucide.serializer()
      "emoji" -> ProjectIconOverride.Emoji.serializer()
      "monogram" -> ProjectIconOverride.Monogram.serializer()
      else -> ProjectIconOverride.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): ProjectIconOverride {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(ProjectIconOverride.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: ProjectIconOverride) {
    when (value) {
      is ProjectIconOverride.Lucide ->
        ProjectIconOverride.Lucide.serializer().serialize(encoder, value)
      is ProjectIconOverride.Emoji ->
        ProjectIconOverride.Emoji.serializer().serialize(encoder, value)
      is ProjectIconOverride.Monogram ->
        ProjectIconOverride.Monogram.serializer().serialize(encoder, value)
      is ProjectIconOverride.Unknown ->
        ProjectIconOverride.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownProjectIconOverrideSerializer : KSerializer<ProjectIconOverride.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): ProjectIconOverride.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return ProjectIconOverride.Unknown(
      kind = string("kind") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: ProjectIconOverride.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class ProjectScript(
  val id: String,
  val name: String,
  val command: String,
  val icon: String,
  val runOnWorktreeCreate: Boolean,
  val runOnSettle: Boolean? = null,
  val stopOnSettle: Boolean? = null,
  val async: Boolean? = null,
  val previewUrl: String? = null,
  val autoOpenPreview: Boolean? = null,
)

@Serializable
public data class ProjectTrackedFolder(
  val path: String,
  val name: String,
  val discovered: Boolean? = null,
)

@Serializable
public data class ProviderApprovalOption(
  val decision: String,
  val label: String,
  val warning: String? = null,
  val scope: String? = null,
)

@Serializable
public data class ProviderApprovalPushHooks(
  val branch: String,
  val files: List<String>,
  val commands: List<ProviderApprovalPushHooks.ProviderApprovalPushHooksCommand>,
) {
  @Serializable
  public data class ProviderApprovalPushHooksCommand(
    val name: String,
    val command: String,
  )
}

@Serializable
public data class ProviderOptionChoice(
  val id: String,
  val label: String,
  val description: String? = null,
  val isDefault: Boolean? = null,
)

@Serializable(with = ProviderOptionDescriptorSerializer::class)
public sealed interface ProviderOptionDescriptor {
  public val id: String
  public val label: String
  public val description: String?
  public val type: String
  public val role: String?

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownProviderOptionDescriptorSerializer::class)
  public data class Unknown(
    override val id: String,
    override val label: String,
    override val description: String?,
    override val type: String,
    override val role: String?,
    val raw: JsonObject,
  ) : ProviderOptionDescriptor
}

public object ProviderOptionDescriptorSerializer : KSerializer<ProviderOptionDescriptor> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<ProviderOptionDescriptor> =
    when (element["type"]?.jsonPrimitive?.contentOrNull) {
      "select" -> SelectProviderOptionDescriptor.serializer()
      "boolean" -> BooleanProviderOptionDescriptor.serializer()
      else -> ProviderOptionDescriptor.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): ProviderOptionDescriptor {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(ProviderOptionDescriptor.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: ProviderOptionDescriptor) {
    when (value) {
      is SelectProviderOptionDescriptor ->
        SelectProviderOptionDescriptor.serializer().serialize(encoder, value)
      is BooleanProviderOptionDescriptor ->
        BooleanProviderOptionDescriptor.serializer().serialize(encoder, value)
      is ProviderOptionDescriptor.Unknown ->
        ProviderOptionDescriptor.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownProviderOptionDescriptorSerializer :
  KSerializer<ProviderOptionDescriptor.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): ProviderOptionDescriptor.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return ProviderOptionDescriptor.Unknown(
      id = string("id") ?: "",
      label = string("label") ?: "",
      description = string("description"),
      type = string("type") ?: "unknown",
      role = string("role"),
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: ProviderOptionDescriptor.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class ProviderOptionSelection(
  val id: String,
  // TODO(contracts): union of unrelated shapes
  val value: JsonElement,
)

@Serializable
public data class PullRequestCapabilities(
  val diff: Boolean,
  val comment: Boolean,
  val actions: ForwardCompatibleList<String>,
  val mergeMethods: ForwardCompatibleList<String>,
  val deleteBranch: Boolean? = null,
  val updateMethods: ForwardCompatibleList<String>? = null,
  val search: Boolean,
  val reactions: Boolean? = null,
  val viewedFiles: String? = null,
  val review: PullRequestReviewCapabilities,
  val reviewers: PullRequestReviewerCapabilities,
  val edit: PullRequestEditCapabilities? = null,
  val artifacts: Boolean? = null,
  val stacks: Boolean? = null,
  val stackActions: Boolean? = null,
  val stackAutoMerge: Boolean? = null,
  val labels: Boolean? = null,
  val mentions: Boolean? = null,
  val referenceSigils: ForwardCompatibleList<String>? = null,
  val checksAlwaysReport: Boolean? = null,
  val withheldFileDiff: Boolean? = null,
)

@Serializable
public data class PullRequestCheck(
  val name: String,
  val status: String,
  val description: String?,
  val url: String?,
  val required: Boolean? = null,
  val placeholder: Boolean? = null,
)

@Serializable
public data class PullRequestEditCapabilities(
  val changeRequest: Boolean,
  val comment: Boolean,
  val maintainerEdits: Boolean? = null,
)

@Serializable
public data class PullRequestListEntry(
  val stack: PullRequestStackMembership? = null,
  val viewer: String? = null,
  val provider: String,
  val host: String,
  val projectId: String,
  val projectTitle: String,
  val repository: String,
  val number: Long,
  val title: String,
  val url: String,
  val author: IssueActor?,
  val headBranch: String,
  val baseBranch: String,
  val state: String,
  val isDraft: Boolean,
  val mergeability: String,
  val rebaseRequired: Boolean? = null,
  val additions: Long,
  val deletions: Long,
  val createdAt: String,
  val updatedAt: String,
  val observedAt: Double? = null,
  val viewerReviewRequested: Boolean,
  val labels: List<IssueLabel>,
  val reviewDecision: String? = null,
  val checksState: String? = null,
  val visibility: String? = null,
)

@Serializable
public data class PullRequestListFilters(
  val draft: String? = null,
  val review: String? = null,
  val checks: String? = null,
  val labels: List<List<String>>? = null,
  val excludedLabels: List<String>? = null,
  val author: String? = null,
)

@Serializable
public data class PullRequestListProjectError(
  val projectId: String,
  val projectTitle: String,
  val message: String,
  val reason: String? = null,
)

@Serializable
public data class PullRequestMergeCapabilities(
  val merge: Boolean,
  val squash: Boolean,
  val rebase: Boolean,
  @SerialName("fast-forward") val fastForward: Boolean? = null,
)

@Serializable
public data class PullRequestMergeQueueEntry(
  val state: String,
  val position: Long,
)

@Serializable
public data class PullRequestMergeQueueRemoval(
  val id: String,
  val removedAt: String,
  val reason: String?,
)

@Serializable
public data class PullRequestOmittedFileStat(
  val path: String,
  val additions: Double,
  val deletions: Double,
)

@Serializable
public data class PullRequestProviderSummary(
  val host: String,
  val kind: String,
  val searchesOnHost: Boolean,
  val actions: ForwardCompatibleList<String>? = null,
  val projectCount: Long,
  val projectIds: List<String>? = null,
  val configured: Boolean,
  val detail: String?,
)

@Serializable
public data class PullRequestReviewCapabilities(
  val inlineComment: Boolean,
  val rangeComment: Boolean? = null,
  val reply: Boolean,
  val resolve: Boolean,
  val verdicts: ForwardCompatibleList<String>,
)

@Serializable
public data class PullRequestReviewerCapabilities(
  val request: Boolean,
  val listCandidates: Boolean,
  val searchCandidates: Boolean? = null,
)

@Serializable
public data class PullRequestStackMembership(
  val number: Long,
  val position: Long,
  val size: Long,
  val base: String,
)

@Serializable
public data class PullRequestViewerPermissions(
  val stackRebase: Boolean? = null,
  val actions: ForwardCompatibleList<String>,
  val comment: Boolean,
  val resolve: Boolean,
  val verdicts: ForwardCompatibleList<String>,
  val requestReviewers: Boolean,
  val updateMethods: ForwardCompatibleList<String>? = null,
  val labels: Boolean? = null,
  val editChangeRequest: Boolean? = null,
  val maintainerEdits: Boolean? = null,
  val approvalAdvisory: Boolean? = null,
)

@Serializable
public data class RepositoryIdentity(
  val canonicalKey: String,
  val locator: RepositoryIdentityLocator,
  val webUrl: String? = null,
  val rootPath: String? = null,
  val displayName: String? = null,
  val provider: String? = null,
  val owner: String? = null,
  val name: String? = null,
  val origin: RepositoryOrigin? = null,
)

@Serializable
public data class RepositoryIdentityLocator(
  val source: String,
  val remoteName: String,
  val remoteUrl: String,
)

@Serializable
public data class RepositoryOrigin(
  val canonicalKey: String,
  val remoteUrl: String? = null,
  val displayName: String? = null,
)

@Serializable(with = ScheduledTaskScheduleSerializer::class)
public sealed interface ScheduledTaskSchedule {
  public val type: String

  @Serializable
  public data class Interval(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "interval",
    val everyMs: Long,
  ) : ScheduledTaskSchedule

  @Serializable
  public data class FixedTime(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "fixed_time",
    val timeOfDay: String,
    val weekdays: List<Long>? = null,
  ) : ScheduledTaskSchedule

  @Serializable
  public data class Once(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "once",
    val runAt: String,
  ) : ScheduledTaskSchedule

  @Serializable
  public data class Webhook(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "webhook",
    val signature: ScheduledTaskWebhookSignature?,
    val maxDeliveryAgeMinutes: Long? = null,
    val dedupe: ScheduledTaskSchedule.Webhook.Dedupe? = null,
    val filters: List<ScheduledTaskWebhookFilter>? = null,
  ) : ScheduledTaskSchedule {
    @Serializable
    public data class Dedupe(
      val replayKey: String? = null,
      val coalesceKey: String? = null,
      val coalesceWindowSeconds: Long? = null,
    )
  }

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownScheduledTaskScheduleSerializer::class)
  public data class Unknown(
    override val type: String,
    val raw: JsonObject,
  ) : ScheduledTaskSchedule
}

public object ScheduledTaskScheduleSerializer : KSerializer<ScheduledTaskSchedule> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<ScheduledTaskSchedule> =
    when (element["type"]?.jsonPrimitive?.contentOrNull) {
      "interval" -> ScheduledTaskSchedule.Interval.serializer()
      "fixed_time" -> ScheduledTaskSchedule.FixedTime.serializer()
      "once" -> ScheduledTaskSchedule.Once.serializer()
      "webhook" -> ScheduledTaskSchedule.Webhook.serializer()
      else -> ScheduledTaskSchedule.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): ScheduledTaskSchedule {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(ScheduledTaskSchedule.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: ScheduledTaskSchedule) {
    when (value) {
      is ScheduledTaskSchedule.Interval ->
        ScheduledTaskSchedule.Interval.serializer().serialize(encoder, value)
      is ScheduledTaskSchedule.FixedTime ->
        ScheduledTaskSchedule.FixedTime.serializer().serialize(encoder, value)
      is ScheduledTaskSchedule.Once ->
        ScheduledTaskSchedule.Once.serializer().serialize(encoder, value)
      is ScheduledTaskSchedule.Webhook ->
        ScheduledTaskSchedule.Webhook.serializer().serialize(encoder, value)
      is ScheduledTaskSchedule.Unknown ->
        ScheduledTaskSchedule.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownScheduledTaskScheduleSerializer : KSerializer<ScheduledTaskSchedule.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): ScheduledTaskSchedule.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return ScheduledTaskSchedule.Unknown(
      type = string("type") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: ScheduledTaskSchedule.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class ScheduledTaskWebhookEndpoint(
  val path: String,
  val url: String?,
  val hasSecret: Boolean,
)

@Serializable(with = ScheduledTaskWebhookFilterSerializer::class)
public sealed interface ScheduledTaskWebhookFilter {
  public val path: String
  public val op: String

  @Serializable
  public data class Equals(
    override val path: String,
    override val op: String,
    val value: String,
  ) : ScheduledTaskWebhookFilter

  @Serializable
  public data class In(
    override val path: String,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val op: String = "in",
    val value: List<String>,
  ) : ScheduledTaskWebhookFilter

  @Serializable
  public data class Exists(
    override val path: String,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val op: String = "exists",
  ) : ScheduledTaskWebhookFilter

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownScheduledTaskWebhookFilterSerializer::class)
  public data class Unknown(
    override val path: String,
    override val op: String,
    val raw: JsonObject,
  ) : ScheduledTaskWebhookFilter
}

public object ScheduledTaskWebhookFilterSerializer : KSerializer<ScheduledTaskWebhookFilter> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<ScheduledTaskWebhookFilter> =
    when (element["op"]?.jsonPrimitive?.contentOrNull) {
      "equals", "notEquals", "startsWith" -> ScheduledTaskWebhookFilter.Equals.serializer()
      "in" -> ScheduledTaskWebhookFilter.In.serializer()
      "exists" -> ScheduledTaskWebhookFilter.Exists.serializer()
      else -> ScheduledTaskWebhookFilter.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): ScheduledTaskWebhookFilter {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(ScheduledTaskWebhookFilter.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: ScheduledTaskWebhookFilter) {
    when (value) {
      is ScheduledTaskWebhookFilter.Equals ->
        ScheduledTaskWebhookFilter.Equals.serializer().serialize(encoder, value)
      is ScheduledTaskWebhookFilter.In ->
        ScheduledTaskWebhookFilter.In.serializer().serialize(encoder, value)
      is ScheduledTaskWebhookFilter.Exists ->
        ScheduledTaskWebhookFilter.Exists.serializer().serialize(encoder, value)
      is ScheduledTaskWebhookFilter.Unknown ->
        ScheduledTaskWebhookFilter.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownScheduledTaskWebhookFilterSerializer :
  KSerializer<ScheduledTaskWebhookFilter.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): ScheduledTaskWebhookFilter.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return ScheduledTaskWebhookFilter.Unknown(
      path = string("path") ?: "",
      op = string("op") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: ScheduledTaskWebhookFilter.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class ScheduledTaskWebhookSignature(
  val header: String,
  val encoding: String,
  val prefix: String,
)

@Serializable
public data class SecretReference(
  val provider: String,
  val reference: String,
)

@Serializable
public data class SelectProviderOptionDescriptor(
  override val id: String,
  override val label: String,
  override val description: String? = null,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "select",
  val options: List<ProviderOptionChoice>,
  val currentValue: String? = null,
  val promptInjectedValues: List<String>? = null,
  override val role: String? = null,
) : ProviderOptionDescriptor

@Serializable
public data class ServerAuthDescriptor(
  val policy: String,
  val bootstrapMethods: List<String>,
  val sessionMethods: List<String>,
  val sessionCookieName: String,
  val serverUpdateScope: String? = null,
)

@Serializable
public data class ServerProviderAuth(
  val status: String,
  val type: String? = null,
  val label: String? = null,
  val email: String? = null,
  val action: AcpRegistryUrlAuthAction? = null,
  val canLogout: Boolean? = null,
  val subscriptionSharing: Boolean? = null,
  val profileId: String? = null,
  val workspaceId: String? = null,
  val endpoint: String? = null,
)

@Serializable
public data class ServerProviderCompatibilityAdvisory(
  val status: String,
  val latestVersionStatus: String? = null,
  val message: String?,
  val recommendedVersion: String?,
  val recommendedRange: String?,
)

@Serializable
public data class ServerProviderContinuation(
  val groupKey: String,
)

@Serializable
public data class ServerProviderModel(
  val slug: String,
  val name: String,
  val shortName: String? = null,
  val subProvider: String? = null,
  val aliases: List<String>? = null,
  val badge: String? = null,
  val isCustom: Boolean,
  val isDefault: Boolean? = null,
  val isLegacy: Boolean? = null,
  val supportsTextGeneration: Boolean? = null,
  val supportsAudioInput: Boolean? = null,
  val capabilities: ModelCapabilities?,
)

@Serializable
public data class ServerProviderResetCreditOption(
  val creditId: String,
  val label: String,
  val description: String,
  val availableCount: Long,
  val expiresAt: String? = null,
)

@Serializable
public data class ServerProviderResetCredits(
  val availableCount: Long,
  val nextExpiresAt: String? = null,
  val nextCreditId: String? = null,
  val options: ForwardCompatibleList<ServerProviderResetCreditOption>? = null,
)

@Serializable
public data class ServerProviderSkill(
  val name: String,
  val description: String? = null,
  val path: String,
  val scope: String? = null,
  val enabled: Boolean,
  val displayName: String? = null,
  val shortDescription: String? = null,
  val userInvocationOnly: Boolean? = null,
  val userInvocable: Boolean? = null,
)

@Serializable
public data class ServerProviderSlashCommand(
  val name: String,
  val description: String? = null,
  val input: ServerProviderSlashCommandInput? = null,
)

@Serializable
public data class ServerProviderSlashCommandInput(
  val hint: String,
)

@Serializable
public data class ServerProviderSubProvider(
  val name: String,
  val unavailableReason: String? = null,
)

@Serializable
public data class ServerProviderUpdateRequiredModel(
  val slug: String,
  val name: String,
  val badge: String? = null,
  val minVersion: String,
)

@Serializable
public data class ServerProviderUpdateState(
  val status: String,
  val startedAt: String?,
  val finishedAt: String?,
  val message: String?,
  val output: String?,
)

@Serializable
public data class ServerProviderUsageLimits(
  val checkedAt: String,
  val windows: ForwardCompatibleList<ServerProviderUsageWindow>,
  val zeroSpendCap: Boolean? = null,
  val credentialFingerprint: String? = null,
  val resetCredits: ServerProviderResetCredits? = null,
  val externalUsage: ServerProviderUsageLimits.ExternalUsage? = null,
  val needsUsageAccess: Boolean? = null,
  val unavailable: ServerProviderUsageLimits.Unavailable? = null,
) {
  @Serializable
  public data class ExternalUsage(
    val label: String,
    val url: String,
  )

  @Serializable
  public data class Unavailable(
    val reason: String,
    val message: String? = null,
  )
}

@Serializable
public data class ServerProviderUsageWindow(
  val id: String,
  val kind: String,
  val label: String,
  val modelIds: List<String>? = null,
  val providerIds: List<String>? = null,
  val usedPercent: Double,
  val resetsAt: String? = null,
  val windowDurationMins: Long? = null,
)

@Serializable
public data class ServerProviderVersionAdvisory(
  val status: String,
  val currentVersion: String?,
  val latestVersion: String?,
  val updateCommand: String?,
  val canUpdate: Boolean? = null,
  val canInstallVersion: Boolean? = null,
  val checkedAt: String?,
  val message: String?,
)

@Serializable
public data class ServerProviderWorkspaceSnapshot(
  val cwd: String,
  val fallbackCwd: String? = null,
  val checkedAt: String,
  val slashCommands: List<ServerProviderSlashCommand>,
  val slashCommandsPending: Boolean? = null,
  val skills: List<ServerProviderSkill>,
  val optionDescriptors: List<ProviderOptionDescriptor>? = null,
  val models: List<ServerProviderModel>? = null,
  val modelsPending: Boolean? = null,
)

@Serializable(with = SnapShotAccessibilitySerializer::class)
public sealed interface SnapShotAccessibility {
  public val format: String
  public val truncated: Boolean

  @Serializable
  public data class FlatText(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val format: String = "flat-text",
    val text: String,
    override val truncated: Boolean,
  ) : SnapShotAccessibility

  @Serializable
  public data class ElementTree(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val format: String = "element-tree",
    val coordinateSpace: String,
    val imageSize: AssetImageDimensions,
    override val truncated: Boolean,
    val root: SnapShotAccessibilityNode,
  ) : SnapShotAccessibility

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownSnapShotAccessibilitySerializer::class)
  public data class Unknown(
    override val format: String,
    override val truncated: Boolean,
    val raw: JsonObject,
  ) : SnapShotAccessibility
}

public object SnapShotAccessibilitySerializer : KSerializer<SnapShotAccessibility> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<SnapShotAccessibility> =
    when (element["format"]?.jsonPrimitive?.contentOrNull) {
      "flat-text" -> SnapShotAccessibility.FlatText.serializer()
      "element-tree" -> SnapShotAccessibility.ElementTree.serializer()
      else -> SnapShotAccessibility.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): SnapShotAccessibility {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(SnapShotAccessibility.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: SnapShotAccessibility) {
    when (value) {
      is SnapShotAccessibility.FlatText ->
        SnapShotAccessibility.FlatText.serializer().serialize(encoder, value)
      is SnapShotAccessibility.ElementTree ->
        SnapShotAccessibility.ElementTree.serializer().serialize(encoder, value)
      is SnapShotAccessibility.Unknown ->
        SnapShotAccessibility.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownSnapShotAccessibilitySerializer : KSerializer<SnapShotAccessibility.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): SnapShotAccessibility.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    fun boolean(key: String): Boolean? = raw[key]?.jsonPrimitive?.booleanOrNull
    return SnapShotAccessibility.Unknown(
      format = string("format") ?: "unknown",
      truncated = boolean("truncated") ?: false,
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: SnapShotAccessibility.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class SnapShotAccessibilityNode(
  val role: String,
  val name: String? = null,
  val value: String? = null,
  val description: String? = null,
  val bounds: SnapShotAccessibilityNode.Bounds?,
  val state: SnapShotAccessibilityNode.State? = null,
  val actions: List<String> = emptyList(),
  val children: List<SnapShotAccessibilityNode>,
) {
  @Serializable
  public data class Bounds(
    val x: Long,
    val y: Long,
    val width: Long,
    val height: Long,
  )

  @Serializable
  public data class State(
    val active: Boolean? = null,
    val busy: Boolean? = null,
    val checked: String? = null,
    val editable: Boolean? = null,
    val enabled: Boolean? = null,
    val expanded: Boolean? = null,
    val focused: Boolean? = null,
    val selected: Boolean? = null,
    val visible: Boolean? = null,
  )
}

@Serializable
public data class SnapShotSource(
  val kind: String,
  val capturedAt: String,
  val appName: String,
  val windowTitle: String,
  val accessibleText: String? = null,
  val accessibility: SnapShotAccessibility? = null,
  val appIdentifier: String? = null,
  val appIconDataUrl: String? = null,
)

@Serializable
public data class SourceControlProviderInfo(
  val kind: String,
  val name: String,
  val baseUrl: String,
)

@Serializable(with = StoredProjectIconSerializer::class)
public sealed interface StoredProjectIcon {
  public val kind: String

  @Serializable
  public data class Lucide(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "lucide",
    val name: String,
    val color: String,
    val monogramText: String? = null,
    val monogram: String? = null,
  ) : StoredProjectIcon

  @Serializable
  public data class Emoji(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "emoji",
    val emoji: String,
  ) : StoredProjectIcon

  @Serializable
  public data class Monogram(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val kind: String = "monogram",
    val text: String,
    val color: String,
  ) : StoredProjectIcon

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownStoredProjectIconSerializer::class)
  public data class Unknown(
    override val kind: String,
    val raw: JsonObject,
  ) : StoredProjectIcon
}

public object StoredProjectIconSerializer : KSerializer<StoredProjectIcon> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<StoredProjectIcon> =
    when (element["kind"]?.jsonPrimitive?.contentOrNull) {
      "lucide" -> StoredProjectIcon.Lucide.serializer()
      "emoji" -> StoredProjectIcon.Emoji.serializer()
      "monogram" -> StoredProjectIcon.Monogram.serializer()
      else -> StoredProjectIcon.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): StoredProjectIcon {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(StoredProjectIcon.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: StoredProjectIcon) {
    when (value) {
      is StoredProjectIcon.Lucide -> StoredProjectIcon.Lucide.serializer().serialize(encoder, value)
      is StoredProjectIcon.Emoji -> StoredProjectIcon.Emoji.serializer().serialize(encoder, value)
      is StoredProjectIcon.Monogram ->
        StoredProjectIcon.Monogram.serializer().serialize(encoder, value)
      is StoredProjectIcon.Unknown ->
        StoredProjectIcon.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownStoredProjectIconSerializer : KSerializer<StoredProjectIcon.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): StoredProjectIcon.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return StoredProjectIcon.Unknown(
      kind = string("kind") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: StoredProjectIcon.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class TerminalClearInput(
  val threadId: String,
  val terminalId: String,
)

@Serializable
public data class TerminalSummary(
  val threadId: String,
  val terminalId: String,
  val cwd: String,
  val worktreePath: String?,
  val status: String,
  val pid: Long?,
  val exitCode: Long?,
  val exitSignal: Long?,
  val hasRunningSubprocess: Boolean,
  val label: String,
  val updatedAt: String,
)

@Serializable
public data class ThreadGroup(
  val id: String,
  val name: String,
  val icon: ProjectIconOverride? = null,
)

@Serializable
public data class ThreadGuestMessage(
  val id: String,
  val text: String,
  val status: String,
  val submittedAt: String,
  val attachments: List<ChatAttachment>? = null,
)

@Serializable
public data class ThreadGuestShare(
  val id: String,
  val host: String,
  val createdAt: String,
  val expiresAt: String,
  val guestName: String?,
  val messages: List<ThreadGuestMessage>,
)

@Serializable
public data class ThreadIssueLink(
  val tracker: String,
  val host: String,
  val scope: String,
  val key: String,
  val projectId: String,
  val url: String,
  val source: String,
  val linkedAt: String,
  val displayKey: String,
  val title: String,
)

@Serializable
public data class ThreadLinkedPullRequest(
  val projectId: String,
  val repository: String,
  val number: Long,
  val url: String,
)

@Serializable
public data class ThreadPullRequestLink(
  val host: String,
  val repository: String,
  val number: Long,
  val url: String,
  val repositoryWebUrl: String? = null,
  val source: String,
  val reviewTarget: Boolean? = null,
  val linkedAt: String,
  val snapshot: ThreadPullRequestSnapshot?,
  val stack: ThreadPullRequestStack?,
  val watch: ThreadPullRequestWatch? = null,
  val endedWatch: ThreadPullRequestWatch? = null,
)

@Serializable
public data class ThreadPullRequestSnapshot(
  val state: String,
  val title: String,
  val headBranch: String,
  val baseBranch: String,
  val isDraft: Boolean,
  val updatedAt: String?,
  val syncedAt: String,
  val closedAt: String? = null,
  val mergedAt: String? = null,
  val author: IssueActor? = null,
  val additions: Long? = null,
  val deletions: Long? = null,
  val changedFiles: Long? = null,
  val reviewDecision: String? = null,
  val checksState: String? = null,
  val mergeability: String? = null,
  val rebaseRequired: Boolean? = null,
)

@Serializable
public data class ThreadPullRequestStack(
  val kind: String,
  val id: String,
  val number: Long,
  val url: String,
  val base: String,
  val layers: List<ThreadPullRequestStackLayer>,
)

@Serializable
public data class ThreadPullRequestStackLayer(
  val number: Long,
  val headBranch: String,
  val state: String,
)

@Serializable
public data class ThreadPullRequestWatch(
  val startedAt: String,
  val headSha: String?,
  val failedChecks: List<String>,
  val passed: Boolean,
  val passedChecks: List<String>? = null,
  val owedChecks: List<String>? = null,
  val awaitingApproval: List<String>? = null,
  val approvalAnnounced: Boolean? = null,
  val remarksThrough: String,
  val remarkIds: List<String>,
  val conflicting: Boolean,
  val rebaseRequired: Boolean? = null,
  val mergeQueueRemovalId: String? = null,
  val wakes: Long,
  val awaitingBaseline: String? = null,
  val checksAwaitedSince: String? = null,
  val checksPending: Boolean? = null,
  val pushedAt: String? = null,
  val until: String? = null,
  val stoppedAt: String? = null,
)

@Serializable
public data class ThreadTitleRegeneration(
  val requestId: String,
  val startedAt: String,
)

@Serializable
public data class ThreadTitleRegenerationOutcome(
  val status: String,
  val message: String? = null,
)

@Serializable
public data class ThreadTokenUsageSnapshot(
  val usedTokens: Long,
  val totalProcessedTokens: Long? = null,
  val maxTokens: Long? = null,
  val inputTokens: Long? = null,
  val cachedInputTokens: Long? = null,
  val outputTokens: Long? = null,
  val reasoningOutputTokens: Long? = null,
  val lastUsedTokens: Long? = null,
  val lastInputTokens: Long? = null,
  val lastCachedInputTokens: Long? = null,
  val lastOutputTokens: Long? = null,
  val lastReasoningOutputTokens: Long? = null,
  val toolUses: Long? = null,
  val durationMs: Long? = null,
  val compactsAutomatically: Boolean? = null,
  val autoCompactThreshold: Long? = null,
  val cost: ThreadTokenUsageSnapshot.Cost? = null,
) {
  @Serializable
  public data class Cost(
    val amount: Double,
    val currency: String,
  )
}

@Serializable
public data class ThreadToolOverrides(
  val mcpServers: Map<String, Boolean> = emptyMap(),
  val skills: Map<String, Boolean> = emptyMap(),
)

@Serializable
public data class ThreadTurnDiff(
  val fromTurnCount: Long,
  val toTurnCount: Long,
  val threadId: String,
  val diff: String,
  val repositories: List<ThreadTurnRepositoryDiff> = emptyList(),
)

@Serializable
public data class ThreadTurnRepositoryDiff(
  val name: String,
  val repositoryPath: String,
  val relativePath: String,
  val diff: String,
)

@Serializable(with = ToolActivityIconSerializer::class)
public sealed interface ToolActivityIcon {
  public val tag: String

  @Serializable
  public data class Website(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    override val tag: String = "website",
    val pageUrl: String,
    val faviconUrl: String? = null,
    val faviconUrlDark: String? = null,
  ) : ToolActivityIcon

  @Serializable
  public data class NativeApp(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    override val tag: String = "native-app",
    val app: ToolActivityNativeAppReference,
  ) : ToolActivityIcon

  @Serializable
  public data class ThemedLogo(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    override val tag: String = "themed-logo",
    val logoUrl: String,
    val logoUrlDark: String? = null,
  ) : ToolActivityIcon

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownToolActivityIconSerializer::class)
  public data class Unknown(
    override val tag: String,
    val raw: JsonObject,
  ) : ToolActivityIcon
}

public object ToolActivityIconSerializer : KSerializer<ToolActivityIcon> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<ToolActivityIcon> =
    when (element["_tag"]?.jsonPrimitive?.contentOrNull) {
      "website" -> ToolActivityIcon.Website.serializer()
      "native-app" -> ToolActivityIcon.NativeApp.serializer()
      "themed-logo" -> ToolActivityIcon.ThemedLogo.serializer()
      else -> ToolActivityIcon.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): ToolActivityIcon {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(ToolActivityIcon.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: ToolActivityIcon) {
    when (value) {
      is ToolActivityIcon.Website -> ToolActivityIcon.Website.serializer().serialize(encoder, value)
      is ToolActivityIcon.NativeApp ->
        ToolActivityIcon.NativeApp.serializer().serialize(encoder, value)
      is ToolActivityIcon.ThemedLogo ->
        ToolActivityIcon.ThemedLogo.serializer().serialize(encoder, value)
      is ToolActivityIcon.Unknown -> ToolActivityIcon.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownToolActivityIconSerializer : KSerializer<ToolActivityIcon.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): ToolActivityIcon.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return ToolActivityIcon.Unknown(
      tag = string("_tag") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: ToolActivityIcon.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable(with = ToolActivityNativeAppReferenceSerializer::class)
public sealed interface ToolActivityNativeAppReference {
  public val tag: String

  @Serializable
  public data class AppId(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    override val tag: String = "app-id",
    val appId: String,
  ) : ToolActivityNativeAppReference

  @Serializable
  public data class DisplayName(
    @SerialName("_tag") @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    override val tag: String = "display-name",
    val displayName: String,
  ) : ToolActivityNativeAppReference

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownToolActivityNativeAppReferenceSerializer::class)
  public data class Unknown(
    override val tag: String,
    val raw: JsonObject,
  ) : ToolActivityNativeAppReference
}

public object ToolActivityNativeAppReferenceSerializer :
  KSerializer<ToolActivityNativeAppReference> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<ToolActivityNativeAppReference> =
    when (element["_tag"]?.jsonPrimitive?.contentOrNull) {
      "app-id" -> ToolActivityNativeAppReference.AppId.serializer()
      "display-name" -> ToolActivityNativeAppReference.DisplayName.serializer()
      else -> ToolActivityNativeAppReference.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): ToolActivityNativeAppReference {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(ToolActivityNativeAppReference.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: ToolActivityNativeAppReference) {
    when (value) {
      is ToolActivityNativeAppReference.AppId ->
        ToolActivityNativeAppReference.AppId.serializer().serialize(encoder, value)
      is ToolActivityNativeAppReference.DisplayName ->
        ToolActivityNativeAppReference.DisplayName.serializer().serialize(encoder, value)
      is ToolActivityNativeAppReference.Unknown ->
        ToolActivityNativeAppReference.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownToolActivityNativeAppReferenceSerializer :
  KSerializer<ToolActivityNativeAppReference.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): ToolActivityNativeAppReference.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    return ToolActivityNativeAppReference.Unknown(
      tag = string("_tag") ?: "unknown",
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: ToolActivityNativeAppReference.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class ToolActivitySource(
  val key: String,
  val name: String,
  val kind: String,
  val icon: ToolActivityIcon? = null,
)

@Serializable(with = TurnTokenUsageSerializer::class)
public sealed interface TurnTokenUsage {
  public val usageScope: String
  public val cachedInputTokens: Long?
  public val cacheCreationTokens: Long?
  public val reasoningTokens: Long?
  public val hasSubagents: Boolean
  public val localCommand: Boolean?
  public val usageStatus: String
  public val inputTokens: Long
  public val outputTokens: Long

  @Serializable
  public data class MainAgent(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val usageScope: String = "main_agent",
    override val cachedInputTokens: Long? = null,
    override val cacheCreationTokens: Long? = null,
    override val reasoningTokens: Long? = null,
    override val hasSubagents: Boolean,
    val models: List<String>? = null,
    override val localCommand: Boolean? = null,
    val otherUsage: TurnTokenUsage.MainAgent.OtherUsage? = null,
    override val usageStatus: String,
    override val inputTokens: Long,
    override val outputTokens: Long,
  ) : TurnTokenUsage {
    @Serializable
    public data class OtherUsage(
      val inputTokens: Long,
      val outputTokens: Long,
    )
  }

  /** A variant this build doesn't know. [raw] is the whole object as received. */
  @Serializable(with = UnknownTurnTokenUsageSerializer::class)
  public data class Unknown(
    override val usageScope: String,
    override val cachedInputTokens: Long?,
    override val cacheCreationTokens: Long?,
    override val reasoningTokens: Long?,
    override val hasSubagents: Boolean,
    override val localCommand: Boolean?,
    override val usageStatus: String,
    override val inputTokens: Long,
    override val outputTokens: Long,
    val raw: JsonObject,
  ) : TurnTokenUsage
}

public object TurnTokenUsageSerializer : KSerializer<TurnTokenUsage> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  private fun select(element: JsonObject): DeserializationStrategy<TurnTokenUsage> =
    when (element["usageScope"]?.jsonPrimitive?.contentOrNull) {
      "main_agent" -> TurnTokenUsage.MainAgent.serializer()
      else -> TurnTokenUsage.Unknown.serializer()
    }

  override fun deserialize(decoder: Decoder): TurnTokenUsage {
    val input: JsonDecoder = decoder as JsonDecoder
    val element: JsonObject = input.decodeJsonElement().jsonObject
    return try {
      input.json.decodeFromJsonElement(select(element), element)
    } catch (_: IllegalArgumentException) {
      input.json.decodeFromJsonElement(TurnTokenUsage.Unknown.serializer(), element)
    }
  }

  override fun serialize(encoder: Encoder, value: TurnTokenUsage) {
    when (value) {
      is TurnTokenUsage.MainAgent -> TurnTokenUsage.MainAgent.serializer().serialize(encoder, value)
      is TurnTokenUsage.Unknown -> TurnTokenUsage.Unknown.serializer().serialize(encoder, value)
    }
  }
}

public object UnknownTurnTokenUsageSerializer : KSerializer<TurnTokenUsage.Unknown> {
  override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

  override fun deserialize(decoder: Decoder): TurnTokenUsage.Unknown {
    val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
    fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
    fun long(key: String): Long? = raw[key]?.jsonPrimitive?.longOrNull
    fun boolean(key: String): Boolean? = raw[key]?.jsonPrimitive?.booleanOrNull
    return TurnTokenUsage.Unknown(
      usageScope = string("usageScope") ?: "unknown",
      cachedInputTokens = long("cachedInputTokens"),
      cacheCreationTokens = long("cacheCreationTokens"),
      reasoningTokens = long("reasoningTokens"),
      hasSubagents = boolean("hasSubagents") ?: false,
      localCommand = boolean("localCommand"),
      usageStatus = string("usageStatus") ?: "",
      inputTokens = long("inputTokens") ?: 0L,
      outputTokens = long("outputTokens") ?: 0L,
      raw = raw,
    )
  }

  override fun serialize(encoder: Encoder, value: TurnTokenUsage.Unknown) {
    (encoder as JsonEncoder).encodeJsonElement(value.raw)
  }
}

@Serializable
public data class UploadChatImageAttachment(
  val id: String? = null,
  val type: String,
  val name: String,
  val mimeType: String,
  val sizeBytes: Long,
  val dataUrl: String,
  val source: SnapShotSource? = null,
)

@Serializable
public data class UserInputAttachmentAnswerPayload(
  val requestId: String,
  val questionTextById: Map<String, String>? = null,
  // TODO(contracts): object with no declared properties
  val answers: JsonObject,
  val attachmentsByQuestionId:
      Map<String, List<UserInputAttachmentAnswerPayload.AttachmentsByQuestionIdItem>>,
) {
  @Serializable(with = AttachmentsByQuestionIdItem.AttachmentsByQuestionIdItemSerializer::class)
  public sealed interface AttachmentsByQuestionIdItem {
    public val type: String
    public val id: String
    public val name: String
    public val mimeType: String
    public val sizeBytes: Long

    /** A variant this build doesn't know. [raw] is the whole object as received. */
    @Serializable(
      with = AttachmentsByQuestionIdItem.UnknownAttachmentsByQuestionIdItemSerializer::class,
    )
    public data class Unknown(
      override val type: String,
      override val id: String,
      override val name: String,
      override val mimeType: String,
      override val sizeBytes: Long,
      val raw: JsonObject,
    ) : AttachmentsByQuestionIdItem

    public object AttachmentsByQuestionIdItemSerializer : KSerializer<AttachmentsByQuestionIdItem> {
      override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

      private fun select(
        element: JsonObject,
      ): DeserializationStrategy<AttachmentsByQuestionIdItem> =
        when (element["type"]?.jsonPrimitive?.contentOrNull) {
          "image" -> ChatImageAttachment.serializer()
          "file" -> ChatFileAttachment.serializer()
          else -> AttachmentsByQuestionIdItem.Unknown.serializer()
        }

      override fun deserialize(decoder: Decoder): AttachmentsByQuestionIdItem {
        val input: JsonDecoder = decoder as JsonDecoder
        val element: JsonObject = input.decodeJsonElement().jsonObject
        return try {
          input.json.decodeFromJsonElement(select(element), element)
        } catch (_: IllegalArgumentException) {
          input.json.decodeFromJsonElement(
            AttachmentsByQuestionIdItem.Unknown.serializer(),
            element,
          )
        }
      }

      override fun serialize(encoder: Encoder, value: AttachmentsByQuestionIdItem) {
        when (value) {
          is ChatImageAttachment -> ChatImageAttachment.serializer().serialize(encoder, value)
          is ChatFileAttachment -> ChatFileAttachment.serializer().serialize(encoder, value)
          is AttachmentsByQuestionIdItem.Unknown ->
            AttachmentsByQuestionIdItem.Unknown.serializer().serialize(encoder, value)
        }
      }
    }

    public object UnknownAttachmentsByQuestionIdItemSerializer :
      KSerializer<AttachmentsByQuestionIdItem.Unknown> {
      override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

      override fun deserialize(decoder: Decoder): AttachmentsByQuestionIdItem.Unknown {
        val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
        fun long(key: String): Long? = raw[key]?.jsonPrimitive?.longOrNull
        return AttachmentsByQuestionIdItem.Unknown(
          type = string("type") ?: "unknown",
          id = string("id") ?: "",
          name = string("name") ?: "",
          mimeType = string("mimeType") ?: "",
          sizeBytes = long("sizeBytes") ?: 0L,
          raw = raw,
        )
      }

      override fun serialize(encoder: Encoder, value: AttachmentsByQuestionIdItem.Unknown) {
        (encoder as JsonEncoder).encodeJsonElement(value.raw)
      }
    }
  }
}

@Serializable
public data class VcsRef(
  val name: String,
  val isRemote: Boolean? = null,
  val remoteName: String? = null,
  val upstreamRef: String? = null,
  val current: Boolean,
  val isDefault: Boolean,
  val worktreePath: String?,
)

@Serializable
public data class VcsStatusLocalResult(
  val isRepo: Boolean,
  val sourceControlProvider: SourceControlProviderInfo? = null,
  val hasPrimaryRemote: Boolean,
  val isDefaultRef: Boolean,
  val refName: String?,
  val headSha: String? = null,
  val hasWorkingTreeChanges: Boolean,
  val workingTree: VcsStatusLocalResult.WorkingTree,
  val branchChanges: VcsStatusLocalResult.BranchChanges? = null,
) {
  @Serializable
  public data class WorkingTree(
    val rootPath: String? = null,
    val files: List<VcsStatusLocalResult.WorkingTree.File>,
    val filesOmitted: Boolean? = null,
    val fileCount: Long? = null,
    val filesDigest: String? = null,
    val insertions: Long,
    val deletions: Long,
  ) {
    @Serializable
    public data class File(
      val path: String,
      val insertions: Long,
      val deletions: Long,
    )
  }

  @Serializable
  public data class BranchChanges(
    val baseRef: String?,
    val insertions: Long,
    val deletions: Long,
  )
}

@Serializable
public data class VcsStatusRemoteResult(
  val hasUpstream: Boolean,
  val aheadCount: Long,
  val behindCount: Long,
  val aheadOfDefaultCount: Long? = null,
  val pr: VcsStatusRemoteResult.Pr?,
  val refsRevision: Long? = null,
) {
  @Serializable
  public data class Pr(
    val number: Long,
    val title: String,
    val url: String,
    val baseRef: String,
    val headRef: String,
    val state: String,
    val isDraft: Boolean? = null,
    val updatedAt: String? = null,
  )
}

@Serializable
public data class WorktreeSetupStage(
  val id: String,
  val status: String,
  val startedAt: String?,
  val endedAt: String?,
  val percent: Long?,
  val detail: String?,
  val tail: List<String>,
)
