package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.ThreadIssueLink
import java.time.Instant

// A thread's linked issues: the rules behind upstream's `ThreadLinkedIssueBadgeControl`
// (apps/web/src/components/ThreadStatusIndicators.tsx:741) on the Sidebar row and
// `ThreadDetailsIssueRows` (apps/web/src/components/chat/ThreadDetailsIssueRows.tsx) in T3
// Thread Details. Upstream reads each issue's live state through `issues.detail` when the server
// has `capabilities.issues`; the plugin's protocol doesn't carry that RPC yet, so both render
// from the shell's links alone, which is how upstream looks before the lookup answers.

/** `threadIssueKeyOf`, packages/contracts/src/issue.ts:587: a link's identity, as a row key. */
fun threadIssueKeyOf(link: ThreadIssueLink): String = listOf(
  link.tracker,
  link.host.trim().lowercase(),
  link.scope.trim().lowercase(),
  link.key.trim(),
).joinToString("\u0000")

/** What the row's issue badge says: its [text], and its [label], upstream's `aria-label`. */
data class IssueBadge(val text: String, val label: String)

/**
 * `ThreadLinkedIssueBadgeControl` before the live state answers: one issue shows its key without
 * a leading `#`, several show `+N`. Null with nothing linked, so the row's line can fold.
 */
fun issueBadge(issues: List<ThreadIssueLink>?): IssueBadge? {
  val links: List<ThreadIssueLink> = issues.orEmpty()
  val first: ThreadIssueLink = links.firstOrNull() ?: return null
  val count: Int = links.size
  if (count > 1) return IssueBadge("+$count", "$count linked issues")
  val label: String = "Issue ${first.displayKey}: ${first.title}"
  return IssueBadge(first.displayKey.removePrefix("#"), label)
}

/** `LINKED_ITEMS_PREVIEW_LIMIT`, ThreadStatusIndicators.tsx: the badge's hover list stays short. */
const val LINKED_ITEMS_PREVIEW_LIMIT: Int = 8

/**
 * `LinkedItemsOverflow` without `onShowAll`: "+N more" past [LINKED_ITEMS_PREVIEW_LIMIT], null
 * when everything fits. The plugin's hover list isn't clickable, so there's no "in Linked items"
 * button; clicking the badge opens T3 Thread Details instead.
 */
fun linkedItemsOverflow(count: Int): String? {
  val hidden: Int = count - LINKED_ITEMS_PREVIEW_LIMIT
  return if (hidden > 0) "+$hidden more" else null
}

/**
 * `issueTrackerPresentation`, apps/web/src/components/issue/issuePresentation.tsx: a git host's
 * tracker goes by the host's label (`sourceControlClients.find`, the built-in definitions in
 * packages/source-control-definitions/src/registry.ts), a standalone one by its own name, and
 * anything else by its kind. Upstream draws each host's mark next to it; the plugin ships no
 * host marks, so every tracker wears upstream's standalone fallback, lucide's `ticket`.
 */
fun issueTrackerPresentation(tracker: String): String =
  SOURCE_CONTROL_LABELS[tracker] ?: STANDALONE_TRACKERS[tracker] ?: tracker

/** Each built-in source control definition's `kind` and `label`. */
private val SOURCE_CONTROL_LABELS: Map<String, String> = mapOf(
  "github" to "GitHub",
  "cursor-origin" to "Cursor Origin",
  "gitlab" to "GitLab",
  "gitcafe" to "GitCafe",
  "tanstack-source" to "TanStack Source",
  "forgejo" to "Forgejo",
  "bitbucket" to "Bitbucket",
  "azure-devops" to "Azure DevOps",
)

/** `STANDALONE_TRACKERS`' names. */
private val STANDALONE_TRACKERS: Map<String, String> = mapOf(
  "linear" to "Linear",
  "jira" to "Jira",
)

/**
 * What `ThreadDetailsIssueRows` shows in a compact section: everything when there's one link,
 * else the first, the rest only while [expanded], and a "Show N more" or "Show less" toggle
 * counting the rest ([IssueRows.remaining], zero when there's no toggle).
 */
data class IssueRows(val shown: List<ThreadIssueLink>, val remaining: Int)

fun issueRows(links: List<ThreadIssueLink>, expanded: Boolean): IssueRows {
  val first: ThreadIssueLink = links.firstOrNull() ?: return IssueRows(emptyList(), 0)
  val rest: List<ThreadIssueLink> = links.drop(1)
  if (rest.isEmpty()) return IssueRows(links, 0)
  return IssueRows(if (expanded) links else listOf(first), rest.size)
}

/** `ThreadDetailsMoreButton`'s label. */
fun moreButtonLabel(expanded: Boolean, remaining: Int): String =
  if (expanded) "Show less" else "Show $remaining more"

/**
 * `RelativeTime` on the row's `updatedAt`, which is the link's `linkedAt` until the live state
 * answers: "5m ago", "just now", or null when it doesn't parse, as upstream shows nothing then.
 */
fun issueRowTime(link: ThreadIssueLink, now: Instant): String? {
  val then: Instant = link.linkedAt.toInstantOrNull() ?: return null
  val ago: String = relativeTime(then, now)
  return if (ago == "just now") ago else "$ago ago"
}
