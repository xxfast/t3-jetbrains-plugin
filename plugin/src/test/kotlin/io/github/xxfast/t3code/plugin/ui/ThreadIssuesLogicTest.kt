package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.ThreadIssueLink
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.Test

class ThreadIssuesLogicTest {
  private fun link(
    key: String,
    displayKey: String = "#$key",
    title: String = "Issue $key",
    tracker: String = "github",
    host: String = "github.com",
    scope: String = "xxfast/KStore",
    linkedAt: String = "2026-11-20T10:00:00.000Z",
  ) = ThreadIssueLink(
    tracker = tracker,
    host = host,
    scope = scope,
    key = key,
    projectId = "prj_01JB2K7Q9V3XKSTORE",
    url = "https://github.com/xxfast/KStore/issues/$key",
    source = "manual",
    linkedAt = linkedAt,
    displayKey = displayKey,
    title = title,
  )

  @Test
  fun `no issues, no badge`() {
    assertNull(issueBadge(null))
    assertNull(issueBadge(emptyList()))
  }

  @Test
  fun `one issue shows its key without the hash`() {
    val badge: IssueBadge? = issueBadge(listOf(link("560", title = "Downgrades lose data")))
    assertEquals(IssueBadge("560", "Issue #560: Downgrades lose data"), badge)
  }

  @Test
  fun `a key without a hash shows as written`() {
    assertEquals("KST-142", issueBadge(listOf(link("KST-142", displayKey = "KST-142")))?.text)
  }

  @Test
  fun `only one leading hash goes`() {
    assertEquals("#7", issueBadge(listOf(link("7", displayKey = "##7")))?.text)
  }

  @Test
  fun `several issues count`() {
    val badge: IssueBadge? = issueBadge(listOf(link("1"), link("2"), link("3")))
    assertEquals(IssueBadge("+3", "3 linked issues"), badge)
  }

  @Test
  fun `the hover list says how many it left out`() {
    assertNull(linkedItemsOverflow(1))
    assertNull(linkedItemsOverflow(LINKED_ITEMS_PREVIEW_LIMIT))
    assertEquals("+1 more", linkedItemsOverflow(LINKED_ITEMS_PREVIEW_LIMIT + 1))
  }

  @Test
  fun `a link's key ignores case and padding in host and scope, not in the key`() {
    assertEquals(
      threadIssueKeyOf(link("560")),
      threadIssueKeyOf(link("560", host = " GitHub.com ", scope = "XXFAST/kstore ")),
    )
    assertNotEquals(
      threadIssueKeyOf(link("KST-1", tracker = "linear")),
      threadIssueKeyOf(link("kst-1", tracker = "linear")),
    )
    assertEquals(
      "github\u0000github.com\u0000xxfast/kstore\u0000560",
      threadIssueKeyOf(link(" 560 ")),
    )
  }

  @Test
  fun `trackers go by their host's label, their own name, or their kind`() {
    assertEquals("GitHub", issueTrackerPresentation("github"))
    assertEquals("Azure DevOps", issueTrackerPresentation("azure-devops"))
    assertEquals("Linear", issueTrackerPresentation("linear"))
    assertEquals("Jira", issueTrackerPresentation("jira"))
    assertEquals("youtrack", issueTrackerPresentation("youtrack"))
  }

  @Test
  fun `one link shows alone, with no toggle`() {
    val only: ThreadIssueLink = link("1")
    assertEquals(IssueRows(listOf(only), 0), issueRows(listOf(only), expanded = false))
    assertEquals(IssueRows(emptyList(), 0), issueRows(emptyList(), expanded = true))
  }

  @Test
  fun `several fold after the first until expanded`() {
    val links: List<ThreadIssueLink> = listOf(link("1"), link("2"), link("3"))
    assertEquals(IssueRows(links.take(1), 2), issueRows(links, expanded = false))
    assertEquals(IssueRows(links, 2), issueRows(links, expanded = true))
    assertEquals("Show 2 more", moreButtonLabel(expanded = false, remaining = 2))
    assertEquals("Show less", moreButtonLabel(expanded = true, remaining = 2))
  }

  @Test
  fun `the row's time is how long ago it was linked`() {
    val now: Instant = Instant.parse("2026-11-20T12:00:00.000Z")
    assertEquals("2h ago", issueRowTime(link("1"), now))
    assertEquals("just now", issueRowTime(link("1", linkedAt = "2026-11-20T11:59:30.000Z"), now))
    assertNull(issueRowTime(link("1", linkedAt = "yesterday"), now))
  }
}
