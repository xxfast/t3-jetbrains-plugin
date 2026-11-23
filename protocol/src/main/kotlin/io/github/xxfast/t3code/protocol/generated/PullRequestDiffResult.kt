// Generated from v0.1.11 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class PullRequestDiffResult(
  val patch: String,
  val truncated: Boolean,
  val nextCursor: String?,
  val omittedFileStats: List<PullRequestOmittedFileStat>? = null,
  val withheldFilesReadable: Boolean? = null,
)
