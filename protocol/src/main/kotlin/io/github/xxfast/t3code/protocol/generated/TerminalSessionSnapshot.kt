// Generated from v0.1.17 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class TerminalSessionSnapshot(
  val threadId: String,
  val terminalId: String,
  val cwd: String,
  val worktreePath: String?,
  val status: String,
  val pid: Long?,
  val supportsConditionalWrites: Boolean? = null,
  val history: String,
  val historySequenceState: Long? = null,
  val exitCode: Long?,
  val exitSignal: Long?,
  val label: String,
  val updatedAt: String,
  val sequence: Long? = null,
  val sessionGeneration: String? = null,
  val incremental: Boolean? = null,
  val cols: Long? = null,
  val rows: Long? = null,
  val error: String? = null,
)
