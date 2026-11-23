// Generated from v0.1.11 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
public data class McpAppCallToolInput(
  val threadId: String,
  val itemId: String,
  val name: String,
  // TODO(contracts): object with no declared properties
  val arguments: JsonObject,
)
