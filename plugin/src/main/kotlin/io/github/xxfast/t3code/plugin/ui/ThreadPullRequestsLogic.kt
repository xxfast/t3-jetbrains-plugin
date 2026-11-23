package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.OrchestrationV2Command
import io.github.xxfast.t3code.protocol.generated.Command
import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestLink
import java.time.Instant

// Ports packages/source-control-core/src/shared/threadPullRequests.ts (chains, the badge),
// packages/client-runtime/src/threadPullRequestCompatibility.ts (the link and unlink commands)
// and ThreadStatusIndicators.tsx's `resolveThreadPullRequestBadgePresentation` (the header).

/** `ThreadPullRequestKey` after `normalizeThreadPullRequestKey`: host and repository lowercased. */
data class ThreadPullRequestKey(val host: String, val repository: String, val number: Long)

/**
 * `normalizeThreadPullRequestKey`, minus upstream's per-host `canonicalRepositoryKey` (Azure
 * DevOps' `_git` paths): trimmed and lowercased.
 */
fun normalizeThreadPullRequestKey(host: String, repository: String, number: Long) =
  ThreadPullRequestKey(host.trim().lowercase(), repository.trim().lowercase(), number)

fun ThreadPullRequestLink.pullRequestKey(): ThreadPullRequestKey =
  normalizeThreadPullRequestKey(host, repository, number)

/** One chain of `resolveThreadPullRequestChains`: its layers base first, each with its depth. */
data class ThreadPullRequestChain(
  val native: Boolean,
  val layers: List<ThreadPullRequestLink>,
  val depths: List<Int>,
)

/**
 * `resolveThreadPullRequestChains`: native stacks by stack id in their host's layer order, then
 * derived chains, a link sitting on the one whose head branch is its base, then loose links.
 */
fun resolveThreadPullRequestChains(
  links: List<ThreadPullRequestLink>,
): List<ThreadPullRequestChain> {
  val visible: List<ThreadPullRequestLink> = visibleThreadPullRequests(links)
  val chains: MutableList<ThreadPullRequestChain> = mutableListOf()
  val placed: MutableSet<ThreadPullRequestKey> = mutableSetOf()

  val nativeStacks: LinkedHashMap<String, MutableList<ThreadPullRequestLink>> = linkedMapOf()
  for (link in visible) {
    val stack = link.stack ?: continue
    val key: ThreadPullRequestKey = link.pullRequestKey()
    nativeStacks.getOrPut("${key.host}/${key.repository}#stack:${stack.id}") { mutableListOf() }
      .add(link)
  }
  for (members in nativeStacks.values) {
    // Saved snapshots can lag behind newer members of the same stack
    val numbers: Set<Long> = members.map { it.number }.toSet()
    var layers = members.first().stack!!.layers
    var coverage: Int = layers.count { it.number in numbers }
    for (member in members.drop(1)) {
      val candidate = member.stack!!.layers
      val candidateCoverage: Int = candidate.count { it.number in numbers }
      if (candidateCoverage > coverage ||
        (candidateCoverage == coverage && candidate.size > layers.size)
      ) {
        layers = candidate
        coverage = candidateCoverage
      }
    }
    val order: Map<Long, Int> =
      layers.withIndex().associate { (index, layer) -> layer.number to index }
    val sorted: List<ThreadPullRequestLink> =
      members.sortedBy { member -> order[member.number] ?: layers.size }
    sorted.forEach { member -> placed += member.pullRequestKey() }
    chains += ThreadPullRequestChain(native = true, sorted, sorted.indices.toList())
  }

  val remaining: List<ThreadPullRequestLink> = visible.filter { it.pullRequestKey() !in placed }
  fun branchKey(link: ThreadPullRequestLink, branch: String): String {
    val key: ThreadPullRequestKey = link.pullRequestKey()
    return "${key.host}/${key.repository}:$branch"
  }
  // A head two links share points at neither
  val byHead: MutableMap<String, ThreadPullRequestLink?> = mutableMapOf()
  for (link in remaining) {
    val snapshot = link.snapshot ?: continue
    val key: String = branchKey(link, snapshot.headBranch)
    byHead[key] = if (byHead.containsKey(key)) null else link
  }
  fun parentOf(link: ThreadPullRequestLink): ThreadPullRequestLink? {
    val snapshot = link.snapshot ?: return null
    val parent: ThreadPullRequestLink = byHead[branchKey(link, snapshot.baseBranch)] ?: return null
    return parent.takeIf { it !== link }
  }
  val children: MutableMap<ThreadPullRequestKey, MutableList<ThreadPullRequestLink>> =
    mutableMapOf()
  for (link in remaining) {
    val parent: ThreadPullRequestLink = parentOf(link) ?: continue
    children.getOrPut(parent.pullRequestKey()) { mutableListOf() }.add(link)
  }
  for (base in remaining) {
    if (parentOf(base) != null) continue
    val layers: MutableList<ThreadPullRequestLink> = mutableListOf()
    val depths: MutableList<Int> = mutableListOf()
    val pending: ArrayDeque<Pair<ThreadPullRequestLink, Int>> = ArrayDeque(listOf(base to 0))
    while (pending.isNotEmpty()) {
      val (link: ThreadPullRequestLink, depth: Int) = pending.removeLast()
      // Two links with one identity would otherwise share a child list and expand forever
      if (!placed.add(link.pullRequestKey())) continue
      layers += link
      depths += depth
      children[link.pullRequestKey()].orEmpty().asReversed()
        .forEach { child -> pending += child to depth + 1 }
    }
    if (layers.isNotEmpty()) chains += ThreadPullRequestChain(false, layers, depths)
  }
  for (link in remaining) {
    if (link.pullRequestKey() in placed) continue
    chains += ThreadPullRequestChain(native = false, listOf(link), listOf(0))
  }
  return chains
}

/** `ThreadPullRequestBadge`: a stack of [count] layers, or one link and [count] - 1 others. */
data class ThreadPullRequestBadge(val stack: Boolean, val count: Int, val state: String)

/** `resolveThreadPullRequestBadge`: the links' aggregate state, and whether they're one stack. */
fun resolveThreadPullRequestBadge(links: List<ThreadPullRequestLink>?): ThreadPullRequestBadge? {
  val visible: List<ThreadPullRequestLink> = visibleThreadPullRequests(links.orEmpty())
  if (visible.isEmpty()) return null
  val states: List<String> = visible.map { it.snapshot?.state ?: "open" }
  val state: String = when {
    visible.all { it.snapshot?.state == "open" && it.snapshot?.isDraft == true } -> "draft"
    "open" in states -> "open"
    states.all { it == "merged" } -> "merged"
    else -> "closed"
  }
  val chains: List<ThreadPullRequestChain> = resolveThreadPullRequestChains(visible)
  return ThreadPullRequestBadge(stack = visible.size > 1 && chains.size == 1, visible.size, state)
}

/**
 * What the ChatView header's pull request badge shows, `resolveThreadPullRequestBadgePresentation`:
 * the [state] key for its glyph and tone (`pending` before the host answered), [text], the
 * tooltip [label], and whether a click opens the list ([opensList]) or [url].
 */
data class PullRequestBadgePresentation(
  val state: String,
  val stack: Boolean,
  val text: String,
  val label: String,
  val opensList: Boolean,
  val url: String,
)

fun pullRequestBadgePresentation(
  links: List<ThreadPullRequestLink>?,
  current: ThreadPullRequestLink?,
): PullRequestBadgePresentation? {
  val badge: ThreadPullRequestBadge = resolveThreadPullRequestBadge(links) ?: return null
  val link: ThreadPullRequestLink = current ?: return null
  if (badge.stack) {
    return PullRequestBadgePresentation(
      state = badge.state,
      stack = true,
      text = badge.count.toString(),
      label = "Stack of ${badge.count} pull requests, ${badge.state}",
      opensList = true,
      url = link.url,
    )
  }
  val snapshot = link.snapshot
  // `linkedPullRequestSnapshotStatus` and `prStatusIndicator`'s tooltip
  val tooltip: String = if (snapshot == null) {
    "PR #${link.number}, status pending"
  } else {
    val key: String = resolvePullRequestState(snapshot.state, snapshot.isDraft)
    "PR #${link.number} - ${pullRequestStateLabel(key)}: ${snapshot.title}"
  }
  val others: Int = badge.count - 1
  if (others > 0) {
    return PullRequestBadgePresentation(
      state = badge.state,
      stack = false,
      text = "+${others + 1}",
      label = "$tooltip, and $others more linked; overall ${badge.state}",
      opensList = true,
      url = link.url,
    )
  }
  return PullRequestBadgePresentation(
    state = snapshot?.let { resolvePullRequestState(it.state, it.isDraft) } ?: "pending",
    stack = false,
    text = link.number.toString(),
    label = tooltip,
    opensList = false,
    url = link.url,
  )
}

/**
 * `planThreadPullRequestMutation` with links supported: `thread.pull-request.link` from the
 * user (`source: "manual"`) for [link], keyed lowercased.
 */
fun linkPullRequestCommand(
  threadId: String,
  link: ResolvedPullRequestLink,
  commandId: String,
): OrchestrationV2Command {
  val key: ThreadPullRequestKey =
    normalizeThreadPullRequestKey(link.host, link.repository, link.number)
  return Command.CommandThreadPullRequestLink(
    commandId = commandId,
    threadId = threadId,
    host = key.host,
    repository = key.repository,
    number = key.number,
    url = link.url,
    source = "manual",
  )
}

/** `planThreadPullRequestMutation`'s other half: `thread.pull-request.unlink` for [link]. */
fun unlinkPullRequestCommand(
  threadId: String,
  link: ThreadPullRequestLink,
  commandId: String,
): OrchestrationV2Command {
  val key: ThreadPullRequestKey = link.pullRequestKey()
  return Command.ThreadPullRequestUnlink(
    commandId = commandId,
    threadId = threadId,
    host = key.host,
    repository = key.repository,
    number = key.number,
  )
}

/** The rows' order, `pullRequestListLines(resolveThreadPullRequestChains(links))`. */
data class PullRequestListLine(val link: ThreadPullRequestLink, val depth: Int)

/**
 * `pullRequestListLines`: the chains, the most recently updated first, each chain's layers in
 * order with their depth.
 */
fun pullRequestListLines(chains: List<ThreadPullRequestChain>): List<PullRequestListLine> =
  chains
    .sortedByDescending { chain -> chain.layers.maxOf(::latestUpdatedAt) }
    .flatMap { chain ->
      chain.layers.zip(chain.depths) { link, depth -> PullRequestListLine(link, depth) }
    }

/** `latestUpdatedAt`: the snapshot's update, else when it was linked, in epoch millis. */
private fun latestUpdatedAt(link: ThreadPullRequestLink): Long =
  runCatching { Instant.parse(link.snapshot?.updatedAt ?: link.linkedAt).toEpochMilli() }
    .getOrDefault(0)
