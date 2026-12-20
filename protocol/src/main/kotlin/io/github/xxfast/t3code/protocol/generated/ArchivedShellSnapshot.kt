// Generated from v0.1.16 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class ArchivedShellSnapshot(
  val schemaVersion: Long,
  val snapshotSequence: Long,
  val projects: List<ProjectShell>,
  val threads: List<ThreadShell>,
  val compactShell: Boolean? = null,
  val idTable: Boolean? = null,
)
