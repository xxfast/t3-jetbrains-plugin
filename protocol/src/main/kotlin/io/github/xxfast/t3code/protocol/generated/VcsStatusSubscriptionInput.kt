// Generated from v0.1.17 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class VcsStatusSubscriptionInput(
  val cwd: String,
  val includeRemote: Boolean? = null,
  val omitWorkingTreeFiles: Boolean? = null,
)
