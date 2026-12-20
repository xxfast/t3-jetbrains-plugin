// Generated from v0.1.16 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class PullRequestChecks(
  val observedAt: Double? = null,
  val state: String,
  val checks: List<PullRequestCheck>,
  val workflowApprovalsRequired: Long? = null,
)
