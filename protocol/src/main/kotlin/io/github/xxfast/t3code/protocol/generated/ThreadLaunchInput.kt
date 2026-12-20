// Generated from v0.1.17 by contracts/generate.ts, do not edit.

@file:OptIn(ExperimentalSerializationApi::class)

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
public data class ThreadLaunchInput(
  val commandId: String,
  val creationSource: String? = null,
  val threadId: String? = null,
  val reuseExistingThread: Boolean? = null,
  val projectId: String,
  val title: String,
  val generateTitle: Boolean? = null,
  val modelSelection: ModelSelection,
  val runtimeMode: String,
  val interactionMode: String,
  val workspaceStrategy: ThreadLaunchInput.WorkspaceStrategy,
  val group: ThreadGroup? = null,
  val initialMessage: ThreadLaunchInput.InitialMessage? = null,
) {
  @Serializable(with = WorkspaceStrategy.WorkspaceStrategySerializer::class)
  public sealed interface WorkspaceStrategy {
    public val type: String
    public val branch: String?

    @Serializable
    public data class Root(
      @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "root",
      override val branch: String? = null,
    ) : ThreadLaunchInput.WorkspaceStrategy

    @Serializable
    public data class ExistingWorktree(
      @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "existing_worktree",
      val worktreePath: String,
      override val branch: String? = null,
    ) : ThreadLaunchInput.WorkspaceStrategy

    @Serializable
    public data class Worktree(
      @EncodeDefault(EncodeDefault.Mode.ALWAYS) override val type: String = "worktree",
      val baseRef: String? = null,
      override val branch: String? = null,
      val startFromOrigin: Boolean? = null,
      val repositories: List<EnvironmentSpeechModelLinkRequest>? = null,
      val discoveredOptional: Boolean? = null,
      val plainProjectBaseRef: String? = null,
    ) : ThreadLaunchInput.WorkspaceStrategy

    /** A variant this build doesn't know. [raw] is the whole object as received. */
    @Serializable(with = WorkspaceStrategy.UnknownWorkspaceStrategySerializer::class)
    public data class Unknown(
      override val type: String,
      override val branch: String?,
      val raw: JsonObject,
    ) : WorkspaceStrategy

    public object WorkspaceStrategySerializer : KSerializer<WorkspaceStrategy> {
      override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

      private fun select(element: JsonObject): DeserializationStrategy<WorkspaceStrategy> =
        when (element["type"]?.jsonPrimitive?.contentOrNull) {
          "root" -> WorkspaceStrategy.Root.serializer()
          "existing_worktree" -> WorkspaceStrategy.ExistingWorktree.serializer()
          "worktree" -> WorkspaceStrategy.Worktree.serializer()
          else -> WorkspaceStrategy.Unknown.serializer()
        }

      override fun deserialize(decoder: Decoder): WorkspaceStrategy {
        val input: JsonDecoder = decoder as JsonDecoder
        val element: JsonObject = input.decodeJsonElement().jsonObject
        return try {
          input.json.decodeFromJsonElement(select(element), element)
        } catch (_: IllegalArgumentException) {
          input.json.decodeFromJsonElement(WorkspaceStrategy.Unknown.serializer(), element)
        }
      }

      override fun serialize(encoder: Encoder, value: WorkspaceStrategy) {
        when (value) {
          is WorkspaceStrategy.Root -> WorkspaceStrategy.Root.serializer().serialize(encoder, value)
          is WorkspaceStrategy.ExistingWorktree ->
            WorkspaceStrategy.ExistingWorktree.serializer().serialize(encoder, value)
          is WorkspaceStrategy.Worktree ->
            WorkspaceStrategy.Worktree.serializer().serialize(encoder, value)
          is WorkspaceStrategy.Unknown ->
            WorkspaceStrategy.Unknown.serializer().serialize(encoder, value)
        }
      }
    }

    public object UnknownWorkspaceStrategySerializer : KSerializer<WorkspaceStrategy.Unknown> {
      override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

      override fun deserialize(decoder: Decoder): WorkspaceStrategy.Unknown {
        val raw: JsonObject = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        fun string(key: String): String? = raw[key]?.jsonPrimitive?.contentOrNull
        return WorkspaceStrategy.Unknown(
          type = string("type") ?: "unknown",
          branch = string("branch"),
          raw = raw,
        )
      }

      override fun serialize(encoder: Encoder, value: WorkspaceStrategy.Unknown) {
        (encoder as JsonEncoder).encodeJsonElement(value.raw)
      }
    }
  }

  @Serializable
  public data class InitialMessage(
    val messageId: String? = null,
    val text: String,
    val context: MessageContext? = null,
    val attachments: List<ChatAttachment>,
  )
}
