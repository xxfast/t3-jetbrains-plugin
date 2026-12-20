// Generated from v0.1.16 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class ProjectShell(
  val id: String,
  val title: String,
  val hasCustomTitle: Boolean? = null,
  val workspaceRoot: String,
  val repositoryIdentity: RepositoryIdentity? = null,
  val defaultModelSelection: ModelSelection?,
  val defaultThreadEnvMode: String? = null,
  val autoPull: Boolean? = null,
  val faviconPath: String? = null,
  val projectIcon: StoredProjectIcon? = null,
  val scripts: List<ProjectScript>,
  val trackedFolders: List<ProjectTrackedFolder>? = null,
  val pinnedAt: String? = null,
  val archivedAt: String? = null,
  val createdAt: String,
  val updatedAt: String,
)
