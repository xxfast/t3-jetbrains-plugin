// Generated from v0.1.11 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class PullRequestDiffInput(
  val projectId: String,
  val host: String? = null,
  val expectedAccountId: String? = null,
  val allowStale: Boolean? = null,
  val repository: String,
  val number: Long,
  val cursor: String? = null,
  val commit: String? = null,
  val path: String? = null,
)
