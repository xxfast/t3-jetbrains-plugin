package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.PullRequestCheck
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class PullRequestPresentationLogicTest {
  private fun check(status: String, url: String? = null) =
    PullRequestCheck(name = "build", status = status, description = null, url = url)

  private val workflow: PullRequestCheck =
    check("action-required", "https://github.com/o/r/actions/runs/42")

  @Test
  fun `a workflow run waiting on approval is told apart from other actions`() {
    assertTrue(isWorkflowApprovalCheck(workflow))
    assertTrue(isWorkflowApprovalCheck(check("action-required", "https://h/o/r/actions/runs/7/")))
    assertFalse(isWorkflowApprovalCheck(check("action-required", "https://h/o/r/checks/7")))
    assertFalse(isWorkflowApprovalCheck(check("pending", "https://h/o/r/actions/runs/7")))
    assertFalse(isWorkflowApprovalCheck(check("action-required")))
    assertEquals("Awaiting approval", pullRequestCheckStatusLabel(workflow))
    assertEquals("Awaiting action", pullRequestCheckStatusLabel(check("action-required")))
    assertEquals("Running", pullRequestCheckStatusLabel(check("pending")))
  }

  @Test
  fun `checks state is failing over pending over passing`() {
    assertNull(pullRequestChecksState(emptyList()))
    assertEquals("failing", pullRequestChecksState(listOf(check("success"), check("cancelled"))))
    assertEquals("pending", pullRequestChecksState(listOf(check("success"), workflow)))
    assertEquals("passing", pullRequestChecksState(listOf(check("success"), check("skipped"))))
    assertNull(pullRequestChecksState(listOf(check("skipped"), check("neutral"))))
    assertEquals("Some checks haven't completed yet", pullRequestChecksStateLabel("pending"))
    assertEquals("All checks have passed", pullRequestChecksStateLabel("passing"))
  }

  @Test
  fun `the summary leads with the worst news`() {
    assertEquals("No checks reported", summarizePullRequestChecks(emptyList()))
    assertEquals(
      "1 of 3 failing",
      summarizePullRequestChecks(listOf(check("failure"), check("pending"), check("success"))),
    )
    assertEquals(
      "1 workflow and 2 checks awaiting action",
      summarizePullRequestChecks(
        listOf(workflow, check("action-required"), check("action-required")),
      ),
    )
    assertEquals(
      "2 workflows awaiting approval",
      summarizePullRequestChecks(listOf(workflow, workflow)),
    )
    assertEquals(
      "1 check awaiting action",
      summarizePullRequestChecks(listOf(check("action-required"))),
    )
    assertEquals(
      "1 of 3 running",
      summarizePullRequestChecks(listOf(check("success"), check("success"), check("pending"))),
    )
    assertEquals("All checks passed", summarizePullRequestChecks(listOf(check("success"))))
    assertEquals(
      "1 of 2 passing",
      summarizePullRequestChecks(listOf(check("success"), check("skipped"))),
    )
  }

  @Test
  fun `review decisions have upstream's labels`() {
    assertEquals(
      ReviewDecisionPresentation("user-check", "Approved"),
      reviewDecisionPresentation("approved"),
    )
    assertEquals("Changes requested", reviewDecisionPresentation("changes-requested")?.label)
    assertEquals("Awaiting review", reviewDecisionPresentation("review-required")?.label)
    assertNull(reviewDecisionPresentation("commented"))
  }

  @Test
  fun `an open draft reads as a draft`() {
    assertEquals("draft", resolvePullRequestState("open", isDraft = true))
    assertEquals("open", resolvePullRequestState("open", isDraft = false))
    assertEquals("merged", resolvePullRequestState("merged", isDraft = true))
    assertEquals("Draft", pullRequestStateLabel("draft"))
  }
}
