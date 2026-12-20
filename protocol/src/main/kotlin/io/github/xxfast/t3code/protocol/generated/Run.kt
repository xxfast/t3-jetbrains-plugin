// Generated from v0.1.16 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
public data class Run(
  val id: String,
  val threadId: String,
  val ordinal: Long,
  val providerInstanceId: String,
  val modelSelection: ModelSelection,
  val providerThreadId: String?,
  val userMessageId: String,
  val rootNodeId: String?,
  val activeAttemptId: String?,
  val status: String,
  val queuePosition: Long? = null,
  val queueHeld: Boolean? = null,
  val explicitQueue: Boolean? = null,
  val steerWhenReadyRunId: String? = null,
  val requestedAt: String,
  val startedAt: String?,
  val completedAt: String?,
  val checkpointId: String?,
  val contextHandoffId: String?,
  val restartContinuationOfRunId: String? = null,
  val manualContinuationOfRunId: String? = null,
  val usageLimitContinuationOfRunId: String? = null,
  val delegatedTaskId: String? = null,
  val workStartedAt: String? = null,
  val restartCancelledBackgroundWork: List<RestartCancelledBackgroundWork>? = null,
  val sourcePlanRef: Run.SourcePlanRef? = null,
  val delegatedCompletion: DelegatedCompletionCohort? = null,
  val workspacePreparation: ThreadLaunchWorkspaceStrategy? = null,
  val freshContext: Boolean? = null,
  // A JSON Schema object (`Record(String, Json)`) the run's output must match.
  val outputSchema: JsonObject? = null,
  val output: RunOutput? = null,
) {
  @Serializable
  public data class SourcePlanRef(
    val threadId: String,
    val planId: String,
  )
}
