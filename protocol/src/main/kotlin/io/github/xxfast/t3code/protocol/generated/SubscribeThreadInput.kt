// Generated from v0.1.17 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class SubscribeThreadInput(
  val threadId: String,
  val afterSequence: Long? = null,
  val requestCompletionMarker: Boolean? = null,
  val acceptBoundedSnapshot: Boolean? = null,
  val acceptDeferredWork: Boolean? = null,
  val acceptDeferredTurns: Boolean? = null,
  val acceptCompactTurnItems: Boolean? = null,
  val acceptDedupedBodies: Boolean? = null,
  val acceptCompactIds: Boolean? = null,
  val acceptTextDeltas: Boolean? = null,
  val acceptCompactItemBodies: Boolean? = null,
  val acceptPrunedOffWindowMessages: Boolean? = null,
  val acceptHistoryGap: Boolean? = null,
)
