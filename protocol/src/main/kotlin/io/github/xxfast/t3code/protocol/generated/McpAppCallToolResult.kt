// Generated from v0.1.17 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
public data class McpAppCallToolResult(
  // TODO(contracts): array without an item schema
  val content: List<JsonElement>,
  // TODO(contracts): unconstrained upstream (Schema.Unknown or an opaque type)
  val structuredContent: JsonElement? = null,
  val isError: Boolean? = null,
  // TODO(contracts): unconstrained upstream (Schema.Unknown or an opaque type)
  @SerialName("_meta") val meta: JsonElement? = null,
)
