// Generated from v0.1.11 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class ScheduledTaskListResult(
  val tasks: List<ScheduledTask?>,
  val timeZone: String? = null,
)
