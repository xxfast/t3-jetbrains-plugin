// Generated from v0.1.16 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
public data class TerminalAttachInput(
  val threadId: String,
  val terminalId: String,
  val supportsSnapshotSequenceState: Boolean? = null,
  val maxHistoryBytes: Long? = null,
  val afterSequence: Long? = null,
  val sessionGeneration: String? = null,
  val cwd: String? = null,
  val worktreePath: String? = null,
  val cols: Long? = null,
  val rows: Long? = null,
  // TODO(contracts): object with no declared properties
  val env: JsonObject? = null,
  val providerInstanceId: String? = null,
  val stopOnSettle: Boolean? = null,
  val restartIfNotRunning: Boolean? = null,
  val resume: Boolean? = null,
)
