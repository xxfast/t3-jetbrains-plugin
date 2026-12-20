// Generated from v0.1.16 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class PullRequestDiffFileContentsInput(
  val projectId: String,
  val host: String? = null,
  val expectedAccountId: String? = null,
  val allowStale: Boolean? = null,
  val repository: String,
  val number: Long,
  val commit: String? = null,
  val changeType: String,
  val oldPath: String,
  val newPath: String,
)
