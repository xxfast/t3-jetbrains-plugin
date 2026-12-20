// Generated from v0.1.17 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class ScheduledTaskListResult(
  val tasks: ForwardCompatibleList<ScheduledTask>,
  val timeZone: String? = null,
)
