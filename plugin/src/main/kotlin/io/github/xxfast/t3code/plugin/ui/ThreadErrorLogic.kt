package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.ProviderFailure
import io.github.xxfast.t3code.protocol.generated.Run
import io.github.xxfast.t3code.protocol.generated.TurnItem
import java.time.Instant

// Which run a thread presents as latest and what its failure says,
// packages/shared/src/orchestrationV2ThreadError.ts

/** `latestRootProviderFailure`: the failure of [latestRootProviderFailureItem]. */
fun latestRootProviderFailure(run: Run?, turnItems: List<TurnItem>): ProviderFailure? =
  latestRootProviderFailureItem(run, turnItems)?.failure

/**
 * `latestRootProviderFailureItem`: a failed run's newest failed error item on its root node, by
 * `updatedAt`, then ordinal, then id.
 */
fun latestRootProviderFailureItem(run: Run?, turnItems: List<TurnItem>): TurnItem.Error? {
  if (run?.status != "failed") return null
  var latest: TurnItem.Error? = null
  for (item in turnItems) {
    if (
      item !is TurnItem.Error ||
      item.status != "failed" ||
      item.runId != run.id ||
      item.nodeId != run.rootNodeId
    ) {
      continue
    }
    val current: TurnItem.Error? = latest
    if (
      current == null ||
      epochMillis(item.updatedAt) > epochMillis(current.updatedAt) ||
      (
        epochMillis(item.updatedAt) == epochMillis(current.updatedAt) &&
          (
            item.ordinal > current.ordinal ||
              (item.ordinal == current.ordinal && item.id > current.id)
            )
        )
    ) {
      latest = item
    }
  }
  return latest
}

/** What `threadErrorSummary` answers. */
data class ThreadErrorSummary(
  val usageLimitResetAt: String?,
  val lastError: String?,
  val lastErrorClass: String?,
  val lastErrorCode: String?,
)

/**
 * `threadErrorSummary`: the session's error wins; the failure only classifies it when it says
 * the same thing.
 */
fun threadErrorSummary(failure: ProviderFailure?, sessionError: String?): ThreadErrorSummary {
  val currentFailure: ProviderFailure? =
    if (sessionError != null && sessionError != failure?.message) null else failure
  return ThreadErrorSummary(
    usageLimitResetAt = currentFailure?.resetAt?.takeIf { currentFailure.`class` == "usage_limit" },
    lastError = sessionError ?: failure?.message,
    lastErrorClass = currentFailure?.`class`,
    lastErrorCode = currentFailure?.code,
  )
}

/** `latestExecutedRun`: the run that ran last, skipping queued and unstarted cancelled runs. */
fun latestExecutedRun(runs: List<Run>): Run? {
  var latest: Run? = null
  for (run in runs) {
    if (run.status == "queued") continue
    if (run.status == "cancelled" && run.startedAt == null) continue
    val current: Run? = latest
    if (current == null || runRanAfter(run, current)) latest = run
  }
  return latest
}

/** `runRanAfter`: held queues can execute out of ordinal order; unfinished runs count as latest. */
fun runRanAfter(run: Run, other: Run): Boolean {
  fun end(candidate: Run): Double =
    candidate.completedAt.takeUnless { it.isNullOrEmpty() }
      ?.let { epochMillis(it).toDouble() }
      ?: Double.POSITIVE_INFINITY
  return if (end(run) == end(other)) run.ordinal > other.ordinal else end(run) > end(other)
}

/** `usageLimitBlockedRun`: the latest executed run, when a usage limit failed it. */
fun usageLimitBlockedRun(runs: List<Run>, turnItems: List<TurnItem>, sessionError: String?): Run? {
  val executed: Run? = latestExecutedRun(runs)
  if (executed?.status != "failed") return null
  val summary: ThreadErrorSummary =
    threadErrorSummary(latestRootProviderFailure(executed, turnItems), sessionError)
  return executed.takeIf { summary.lastErrorClass == "usage_limit" }
}

/** `usageLimitRunPresentedAsLatest`: a limited run's outcome stands when later runs never ran. */
fun usageLimitRunPresentedAsLatest(
  runs: List<Run>,
  turnItems: List<TurnItem>,
  sessionError: String?,
): Run? {
  val blocked: Run = usageLimitBlockedRun(runs, turnItems, sessionError) ?: return null
  return blocked.takeIf { runs.any { run -> run.ordinal > blocked.ordinal } }
}

/** `latestUnheldRun`: the highest ordinal, skipping held queued runs and outlived cancellations. */
fun latestUnheldRun(runs: List<Run>): Run? {
  var latest: Run? = null
  for (run in runs) {
    if (run.status == "queued" && run.queueHeld == true) continue
    if (outlivedBeforeStart(run, runs)) continue
    val current: Run? = latest
    if (current == null || run.ordinal > current.ordinal) latest = run
  }
  return latest
}

/**
 * `outlivedBeforeStart`: steering a queued message cancels its run before it starts and hands the
 * message to the earlier run, which outlives the cancellation and then presents as latest.
 */
private fun outlivedBeforeStart(run: Run, runs: List<Run>): Boolean {
  val completedAt: String? = run.completedAt
  if (run.status != "cancelled" || run.startedAt != null || completedAt.isNullOrEmpty()) {
    return false
  }
  val cancelledAt: Long = epochMillis(completedAt)
  return runs.any { earlier ->
    val earlierCompletedAt: String? = earlier.completedAt
    earlier.ordinal < run.ordinal &&
      earlier.status != "queued" &&
      (earlierCompletedAt.isNullOrEmpty() || epochMillis(earlierCompletedAt) >= cancelledAt)
  }
}

private fun epochMillis(iso: String): Long =
  runCatching { Instant.parse(iso).toEpochMilli() }.getOrDefault(0)
