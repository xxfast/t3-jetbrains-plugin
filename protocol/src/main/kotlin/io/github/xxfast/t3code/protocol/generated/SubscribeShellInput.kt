// Generated from v0.1.11 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class SubscribeShellInput(
  val afterSequence: Long? = null,
  val httpSnapshotFallback: Boolean? = null,
  val knownProjectIdentities: String? = null,
  val requestCompletionMarker: Boolean? = null,
  val omitIdleSubagents: Boolean? = null,
  val omitOlderSettled: Boolean? = null,
)
