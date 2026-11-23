// Generated from v0.1.11 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class TerminalWriteInput(
  val threadId: String,
  val terminalId: String,
  val data: String,
  val binary: Boolean? = null,
  val reply: Boolean? = null,
)
