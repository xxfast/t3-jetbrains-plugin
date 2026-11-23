package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestLink
import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestSnapshot
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.Test

class ThreadPullRequestsLogicTest {
  private fun link(
    number: Long,
    state: String = "open",
    head: String = "feature-$number",
    base: String = "main",
    draft: Boolean = false,
    source: String = "manual",
  ) = ThreadPullRequestLink(
    host = "github.com",
    repository = "xxfast/KStore",
    number = number,
    url = "https://github.com/xxfast/KStore/pull/$number",
    source = source,
    linkedAt = "2026-10-19T08:00:00.000Z",
    snapshot = ThreadPullRequestSnapshot(
      state = state,
      title = "PR $number",
      headBranch = head,
      baseBranch = base,
      isDraft = draft,
      updatedAt = "2026-10-19T08:0$number:00.000Z",
      syncedAt = "2026-10-19T08:00:00.000Z",
    ),
    stack = null,
  )

  @Test
  fun `one link shows its number and opens itself`() {
    val one = link(1)
    val badge = pullRequestBadgePresentation(listOf(one), one)
    assertEquals(
      PullRequestBadgePresentation(
        state = "open",
        stack = false,
        text = "1",
        label = "PR #1 - Open: PR 1",
        opensList = false,
        url = one.url,
      ),
      badge,
    )
    assertNull(pullRequestBadgePresentation(emptyList(), null))
  }

  @Test
  fun `several unrelated links count up and open the list`() {
    val links = listOf(link(1), link(2, state = "merged"))
    val badge = pullRequestBadgePresentation(links, currentPullRequestLink(links))!!
    assertEquals("+2", badge.text)
    assertEquals("PR #1 - Open: PR 1, and 1 more linked; overall open", badge.label)
    assertEquals(true, badge.opensList)
  }

  @Test
  fun `links chained by base branch are one stack`() {
    val links = listOf(link(1, head = "a"), link(2, head = "b", base = "a"), link(3, base = "b"))
    val chains: List<ThreadPullRequestChain> = resolveThreadPullRequestChains(links)
    assertEquals(1, chains.size)
    assertEquals(listOf(0, 1, 2), chains.single().depths)
    val badge = pullRequestBadgePresentation(links, links.first())!!
    assertEquals(true to "3", badge.stack to badge.text)
    assertEquals("Stack of 3 pull requests, open", badge.label)
  }

  @Test
  fun `dismissed links are left out and all drafts read as draft`() {
    val links = listOf(
      link(1, draft = true),
      link(2, draft = true),
      link(3, source = "stack-dismissed"),
    )
    assertEquals(
      ThreadPullRequestBadge(stack = false, count = 2, state = "draft"),
      resolveThreadPullRequestBadge(links),
    )
    val lines: List<PullRequestListLine> =
      pullRequestListLines(resolveThreadPullRequestChains(links))
    assertEquals(listOf(2L, 1L), lines.map { it.link.number })
  }
}
