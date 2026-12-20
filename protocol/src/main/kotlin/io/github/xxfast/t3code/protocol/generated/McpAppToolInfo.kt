// Generated from v0.1.16 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
public data class McpAppToolInfo(
  val callable: Boolean,
  val readOnly: Boolean,
  val title: String? = null,
  // TODO(contracts): unconstrained upstream (Schema.Unknown or an opaque type)
  val tool: JsonElement? = null,
)
