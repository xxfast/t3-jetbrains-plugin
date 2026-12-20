// Generated from v0.1.17 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class ProjectReadFileResult(
  val relativePath: String,
  val contents: String,
  val byteLength: Long,
  val truncated: Boolean,
  val exists: Boolean? = null,
  val readOnly: Boolean? = null,
)
