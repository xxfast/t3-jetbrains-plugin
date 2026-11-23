package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.PendingBackgroundTask
import io.github.xxfast.t3code.protocol.generated.ProviderThread
import io.github.xxfast.t3code.protocol.generated.Run
import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestLink
import io.github.xxfast.t3code.protocol.generated.TurnItem
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

// The background work a thread still runs once its run settled,
// packages/shared/src/orchestrationV2PendingBackgroundWork.ts

/** `BACKGROUND_TURN_ITEM_TYPES`. */
private val BACKGROUND_TURN_ITEM_TYPES: Set<String> =
  setOf("command_execution", "dynamic_tool", "subagent")

/**
 * `SETTLED_FOR_BACKGROUND_WAIT_RUN_STATUSES`: waiting is completed work awaiting checkpoints;
 * rolled_back is out entirely because provider threads are not run-tied.
 */
private val SETTLED_FOR_BACKGROUND_WAIT_RUN_STATUSES: Set<String> =
  setOf("cancelled", "completed", "failed", "interrupted", "waiting")

/** `PULL_REQUEST_WATCH_TASK_ID`. */
private const val PULL_REQUEST_WATCH_TASK_ID: String = "pull-request-watch:"

/** `isPullRequestWatchTask`. */
fun isPullRequestWatchTask(task: PendingBackgroundTask): Boolean =
  task.taskId.startsWith(PULL_REQUEST_WATCH_TASK_ID)

/** `isLatestRunSettledForBackgroundWait`. */
private fun isLatestRunSettledForBackgroundWait(latestRun: Run?): Boolean =
  latestRun != null && latestRun.status in SETTLED_FOR_BACKGROUND_WAIT_RUN_STATUSES

/** `isPersistentDynamicToolInput`: an object input whose `persistent` is `true`. */
private fun isPersistentDynamicToolInput(item: TurnItem): Boolean {
  val input: JsonObject = (item as? TurnItem.DynamicTool)?.input as? JsonObject ?: return false
  return (input["persistent"] as? JsonPrimitive)
    ?.takeUnless { it.isString }
    ?.booleanOrNull == true
}

/** `descriptionFromTurnItem`: the title, else the command, tool name or prompt. */
private fun descriptionFromTurnItem(item: TurnItem): String? {
  item.title?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
  return when (item) {
    is TurnItem.CommandExecution -> item.input.trim().ifEmpty { null }
    is TurnItem.DynamicTool -> item.toolName?.trim()?.ifEmpty { null }
    is TurnItem.TurnItemSubagent -> item.prompt.trim().ifEmpty { null }
    else -> null
  }
}

/**
 * `pendingTaskFromTurnItem`. Upstream's `owningProviderInstanceId` is a shell reader's join;
 * projection items don't carry it, so a subagent's task has none.
 */
private fun pendingTaskFromTurnItem(taskId: String, item: TurnItem): PendingBackgroundTask {
  val description: String? = descriptionFromTurnItem(item)
  return when (item) {
    is TurnItem.TurnItemSubagent -> PendingBackgroundTask.PendingBackgroundTaskSubagent(
      taskId = taskId,
      description = description,
      childThreadId = item.childThreadId,
    )

    is TurnItem.CommandExecution ->
      if (item.monitor == true) {
        PendingBackgroundTask.Monitor(taskId = taskId, description = description)
      } else {
        PendingBackgroundTask.PendingBackgroundTaskCommand(
          taskId = taskId,
          description = description,
        )
      }

    else -> PendingBackgroundTask.BackgroundTask(taskId = taskId, description = description)
  }
}

/** `nativeTaskIdFromTurnItem`: the native id, else the item id. */
private fun nativeTaskIdFromTurnItem(item: TurnItem): String =
  nativeItemId(item)?.takeIf { it.isNotEmpty() } ?: item.id

/** `pendingBackgroundTurnItems`: items Stop ends, without the pending list's settled-run gate. */
fun pendingBackgroundTurnItems(turnItems: List<TurnItem>, runs: List<Run>?): List<TurnItem> {
  val rolledBackRunIds: Set<String> =
    runs.orEmpty().filter { run -> run.status == "rolled_back" }.map { run -> run.id }.toSet()
  return turnItems.filter { item ->
    item.type in BACKGROUND_TURN_ITEM_TYPES &&
      isOrchestrationV2WorkActive(item.status) &&
      !isPersistentDynamicToolInput(item) &&
      (item.runId == null || item.runId !in rolledBackRunIds)
  }
}

/**
 * `derivePendingBackgroundWork`: nothing while a run is active; only pull request watches
 * without a run; else, once the latest run settled, the provider threads' tasks, then pending
 * background items, then pull request watches, one subagent per child thread.
 */
fun derivePendingBackgroundWork(
  latestRun: Run?,
  providerThreads: List<ProviderThread>,
  turnItems: List<TurnItem>,
  activeProviderThreadId: String? = null,
  hasActiveRun: Boolean? = null,
  runs: List<Run>? = null,
  pullRequests: List<ThreadPullRequestLink>? = null,
): List<PendingBackgroundTask> {
  val active: Boolean = hasActiveRun
    ?: runs?.any { run -> run.status in setOf("preparing", "starting", "running") }
    ?: false
  if (active) return emptyList()
  if (latestRun == null) return pullRequestWatchTasks(pullRequests)
  if (!isLatestRunSettledForBackgroundWait(latestRun)) return emptyList()

  val byTaskId: LinkedHashMap<String, PendingBackgroundTask> = LinkedHashMap()

  val threads: List<ProviderThread> =
    if (activeProviderThreadId == null) providerThreads
    else providerThreads.filter { thread -> thread.id == activeProviderThreadId }

  for (providerThread in threads) {
    for (task in providerThread.pendingBackgroundTasks.orEmpty()) {
      if (task.taskId.isEmpty() || task.taskId in byTaskId) continue
      val description: String? = task.description?.trim()?.ifEmpty { null }
      byTaskId[task.taskId] = when (task) {
        is PendingBackgroundTask.PendingBackgroundTaskSubagent -> task.copy(
          description = description,
          providerInstanceId = providerThread.providerInstanceId,
        )

        is PendingBackgroundTask.PendingBackgroundTaskCommand ->
          task.copy(description = description)

        is PendingBackgroundTask.Monitor -> task.copy(description = description)
        is PendingBackgroundTask.BackgroundTask -> task.copy(description = description)
        is PendingBackgroundTask.Unknown -> task.copy(description = description)
      }
    }
  }

  for (item in pendingBackgroundTurnItems(turnItems, runs)) {
    val taskId: String = nativeTaskIdFromTurnItem(item)
    if (taskId in byTaskId) continue
    byTaskId[taskId] = pendingTaskFromTurnItem(taskId, item)
  }

  // A re-put keeps its place, as a JavaScript Map's set does
  for (task in pullRequestWatchTasks(pullRequests)) byTaskId[task.taskId] = task

  // Follow-up tasks can share a child thread; the pending list counts agents, not messages
  val childThreadIds: MutableSet<String> = mutableSetOf()
  return byTaskId.values.filter { task ->
    val childThreadId: String = (task as? PendingBackgroundTask.PendingBackgroundTaskSubagent)
      ?.childThreadId
      ?: return@filter true
    childThreadIds.add(childThreadId)
  }
}

/**
 * `pullRequestWatchTasks`: a monitor per watched pull request, except links a stack dismissed.
 * Links store their normalized identity, and the id only has to be unique within the thread, so
 * it reads those fields instead of parsing the URL.
 */
private fun pullRequestWatchTasks(
  pullRequests: List<ThreadPullRequestLink>?,
): List<PendingBackgroundTask> = pullRequests.orEmpty()
  .filter { link -> link.watch != null && link.source != "stack-dismissed" }
  .map { link ->
    val host: String = link.host.lowercase()
    val repository: String = link.repository.lowercase()
    PendingBackgroundTask.Monitor(
      taskId = "$PULL_REQUEST_WATCH_TASK_ID$host/$repository#${link.number}",
      description = "Watching pull request #${link.number}",
      awaited = true.takeIf {
        pullRequestWatchAwaited(
          checksPending = link.watch?.checksPending,
          until = link.watch?.until,
          state = link.snapshot?.state,
        )
      },
    )
  }

/**
 * The `awaited` rule of `pullRequestWatchTasks`: once every check finished, a person moves the
 * PR next, so the watch holds nothing unless it waits for the merge. A merged PR's watch holds
 * until its read wakes the agent.
 */
internal fun pullRequestWatchAwaited(
  checksPending: Boolean?,
  until: String?,
  state: String?,
): Boolean =
  !(checksPending == false && until != "merged" && state != "merged")
