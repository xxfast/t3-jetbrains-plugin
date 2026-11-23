// Generated from v0.1.11 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
public data class McpAppUpdateModelContextInput(
  val threadId: String,
  val itemId: String,
  val conversationThreadId: String,
  // TODO(contracts): array without an item schema
  val content: List<JsonElement>? = null,
  // TODO(contracts): object with no declared properties
  val structuredContent: JsonObject? = null,
)
