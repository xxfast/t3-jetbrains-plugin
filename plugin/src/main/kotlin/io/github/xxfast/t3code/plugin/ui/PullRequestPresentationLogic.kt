package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.PullRequestCheck

// Ports apps/web/src/components/pullRequest/pullRequestPresentation.tsx and the state table in
// pullRequestIcons.tsx: the labels and the rules, not the React. Upstream's ICU plurals are
// written out by hand in English.

/** `PULL_REQUEST_STATE_PRESENTATION`'s keys: `open`, `draft`, `closed`, `merged`. */
fun resolvePullRequestState(state: String, isDraft: Boolean): String =
  if (state == "open" && isDraft) "draft" else state

/** `PULL_REQUEST_STATE_PRESENTATION[key].label`. */
fun pullRequestStateLabel(key: String): String = when (key) {
  "open" -> "Open"
  "draft" -> "Draft"
  "closed" -> "Closed"
  "merged" -> "Merged"
  else -> key.replaceFirstChar { it.uppercase() }
}

/** `CHECK_STATUS_PRESENTATION[status].label`. */
fun pullRequestCheckStatusLabel(status: String): String = when (status) {
  "pending" -> "Running"
  "action-required" -> "Awaiting action"
  "success" -> "Passed"
  "failure" -> "Failed"
  "cancelled" -> "Cancelled"
  "skipped" -> "Skipped"
  "neutral" -> "Neutral"
  else -> status
}

private val WORKFLOW_RUN_PATH: Regex = Regex("""/actions/runs/\d+(?:/|$)""")

/** `isWorkflowApprovalCheck`: a GitHub Actions run waiting on someone to approve it. */
fun isWorkflowApprovalCheck(check: PullRequestCheck): Boolean =
  check.status == "action-required" &&
    check.url != null &&
    WORKFLOW_RUN_PATH.containsMatchIn(check.url!!)

/** `pullRequestCheckStatusLabel`: the status's label, or "Awaiting approval" for a workflow. */
fun pullRequestCheckStatusLabel(check: PullRequestCheck): String =
  if (isWorkflowApprovalCheck(check)) {
    "Awaiting approval"
  } else {
    pullRequestCheckStatusLabel(check.status)
  }

/** `CHECKS_STATE_PRESENTATION[state].label`, null for a state upstream doesn't have. */
fun pullRequestChecksStateLabel(state: String): String? = when (state) {
  "passing" -> "All checks have passed"
  "failing" -> "Some checks were not successful"
  "pending" -> "Some checks haven't completed yet"
  else -> null
}

/** `CHECKS_STATE_PRESENTATION[state].Icon`. */
fun pullRequestChecksStateGlyph(state: String): String = when (state) {
  "passing" -> "circle-check"
  "failing" -> "circle-x"
  else -> "circle-dot"
}

/** `pullRequestChecksState`: failing over pending over passing, null with nothing to say. */
fun pullRequestChecksState(checks: List<PullRequestCheck>): String? {
  if (checks.isEmpty()) return null
  val statuses: Set<String> = checks.map { it.status }.toSet()
  if ("failure" in statuses || "cancelled" in statuses) return "failing"
  if ("pending" in statuses || "action-required" in statuses) return "pending"
  return if ("success" in statuses) "passing" else null
}

/** `summarizePullRequestChecks`: one line for the checks, the worst news first. */
fun summarizePullRequestChecks(checks: List<PullRequestCheck>): String {
  if (checks.isEmpty()) return "No checks reported"
  val actionRequired: List<PullRequestCheck> = checks.filter { it.status == "action-required" }
  val workflowApprovalRequired: Int = actionRequired.count(::isWorkflowApprovalCheck)
  val otherActionRequired: Int = actionRequired.size - workflowApprovalRequired
  val failed: Int = checks.count { it.status == "failure" || it.status == "cancelled" }
  val pending: Int = checks.count { it.status == "pending" }
  val passed: Int = checks.count { it.status == "success" }
  val total: Int = checks.size
  return when {
    failed > 0 -> "$failed of $total failing"
    workflowApprovalRequired > 0 && otherActionRequired > 0 ->
      "${plural(workflowApprovalRequired, "workflow")} and " +
        "${plural(otherActionRequired, "check")} awaiting action"
    workflowApprovalRequired > 0 ->
      "${plural(workflowApprovalRequired, "workflow")} awaiting approval"
    otherActionRequired > 0 -> "${plural(otherActionRequired, "check")} awaiting action"
    pending > 0 -> "$pending of $total running"
    passed == total -> "All checks passed"
    else -> "$passed of $total passing"
  }
}

private fun plural(count: Int, noun: String): String = if (count == 1) "1 $noun" else
  "$count ${noun}s"

/** `reviewDecisionPresentation`'s glyph and label, null for a decision upstream doesn't have. */
data class ReviewDecisionPresentation(val glyph: String, val label: String)

fun reviewDecisionPresentation(decision: String): ReviewDecisionPresentation? = when (decision) {
  "approved" -> ReviewDecisionPresentation("user-check", "Approved")
  "changes-requested" -> ReviewDecisionPresentation("user-round-x", "Changes requested")
  "review-required" -> ReviewDecisionPresentation("user-round", "Awaiting review")
  else -> null
}

/** `SOURCE_LABELS` in ThreadPullRequestsPanel.tsx:68: how the link got onto the thread. */
fun threadPullRequestSourceLabel(source: String): String = when (source) {
  "manual" -> "Linked by you"
  "created" -> "Created from this thread"
  "agent" -> "Linked by the agent"
  "stack" -> "Found in the stack"
  "stack-dismissed" -> "Dismissed"
  else -> source
}
