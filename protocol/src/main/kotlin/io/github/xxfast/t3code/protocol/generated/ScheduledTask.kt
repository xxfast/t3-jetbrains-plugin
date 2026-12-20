// Generated from v0.1.17 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class ScheduledTask(
  val id: String,
  val title: String,
  val prompt: String,
  val enabled: Boolean,
  val schedule: ScheduledTaskSchedule,
  val projectId: String,
  val threadId: String?,
  val threadMode: String? = null,
  val sendMode: String? = null,
  val workspaceStrategy: ThreadLaunchWorkspaceStrategy,
  val modelSelection: ModelSelection,
  val runtimeMode: String,
  val interactionMode: String,
  val createdBy: String,
  val creationSource: String,
  val createdAt: String,
  val updatedAt: String,
  val nextRunAt: String?,
  val lastRunAt: String?,
  val lastRunStatus: String,
  val lastRunError: String?,
  val lastRunQueued: Boolean? = null,
  val lastRunInProgress: Boolean? = null,
  val runCount: Long,
  val gateScript: String? = null,
  val webhook: ScheduledTaskWebhookEndpoint? = null,
  val blockedByPolicy: String? = null,
)
