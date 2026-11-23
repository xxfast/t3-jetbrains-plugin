package io.github.xxfast.t3code.plugin.fixtures

import io.github.xxfast.t3code.protocol.T3Exception
import io.github.xxfast.t3code.protocol.generated.Command
import io.github.xxfast.t3code.protocol.generated.PullRequestCapabilities
import io.github.xxfast.t3code.protocol.generated.PullRequestDetail
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffFileContentsInput
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffFileContentsResult
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffResult
import io.github.xxfast.t3code.protocol.generated.PullRequestListEntry
import io.github.xxfast.t3code.protocol.generated.PullRequestListInput
import io.github.xxfast.t3code.protocol.generated.PullRequestListResult
import io.github.xxfast.t3code.protocol.generated.PullRequestMergeCapabilities
import io.github.xxfast.t3code.protocol.generated.PullRequestProviderSummary
import io.github.xxfast.t3code.protocol.generated.PullRequestRef
import io.github.xxfast.t3code.protocol.generated.PullRequestReviewCapabilities
import io.github.xxfast.t3code.protocol.generated.PullRequestReviewerCapabilities
import io.github.xxfast.t3code.protocol.generated.PullRequestViewerPermissions
import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestLink
import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestSnapshot

/**
 * A stand-in for `pullRequests.list` over the scenario's [listed] pull requests: the project's,
 * in the asked state, newest first, the `query` searched on the "host" (title, branch, number,
 * author), cut at `limit`. The provider says it searches on the host, as GitHub's does.
 */
fun fixtureListPullRequests(
  listed: List<PullRequestListEntry>,
  input: PullRequestListInput,
): PullRequestListResult {
  val projects: Set<String> = (listOfNotNull(input.projectId) + input.projectIds.orEmpty()).toSet()
  val query: String = input.query.orEmpty().trim().lowercase()
  val matches: List<PullRequestListEntry> = listed
    .filter { projects.isEmpty() || it.projectId in projects }
    .filter { input.state == "all" || it.state == input.state }
    .filter { entry ->
      query.isEmpty() ||
        "#${entry.number} ${entry.title} ${entry.headBranch} ${entry.author?.login.orEmpty()}"
          .lowercase()
          .contains(query)
    }
    .sortedByDescending { it.updatedAt }
  val limit: Int = input.limit?.toInt() ?: matches.size
  return PullRequestListResult(
    viewers = mapOf(FIXTURE_HOST to "xxfast"),
    providers = listOf(
      PullRequestProviderSummary(
        host = FIXTURE_HOST,
        kind = "github",
        searchesOnHost = true,
        projectCount = 1,
        configured = true,
        detail = null,
      ),
    ),
    entries = matches.take(limit),
    errors = emptyList(),
    truncated = matches.size > limit,
    nextCursors = emptyMap(),
  )
}

/**
 * A stand-in for `pullRequests.detail`: [ref]'s pull request out of [known], the listed ones
 * and the older ones the list never shows, so a number past the list still finds one.
 */
fun fixturePullRequestDetail(
  known: List<PullRequestListEntry>,
  ref: PullRequestRef,
): PullRequestDetail {
  val entry: PullRequestListEntry = known.find { entry ->
    entry.projectId == ref.projectId &&
      entry.repository.equals(ref.repository, ignoreCase = true) &&
      entry.number == ref.number
  } ?: throw T3Exception.Rpc("PullRequestNotFoundError", "No pull request #${ref.number}")
  return PullRequestDetail(
    provider = entry.provider,
    capabilities = PullRequestCapabilities(
      diff = true,
      comment = true,
      actions = emptyList(),
      mergeMethods = emptyList(),
      search = true,
      review = PullRequestReviewCapabilities(
        inlineComment = true,
        reply = true,
        resolve = true,
        verdicts = emptyList(),
      ),
      reviewers = PullRequestReviewerCapabilities(request = false, listCandidates = false),
    ),
    viewerPermissions = PullRequestViewerPermissions(
      actions = emptyList(),
      comment = true,
      resolve = true,
      verdicts = emptyList(),
      requestReviewers = false,
    ),
    projectId = entry.projectId,
    projectTitle = entry.projectTitle,
    workspaceRoot = "/fixture/${entry.projectTitle}",
    repository = entry.repository,
    number = entry.number,
    title = entry.title,
    body = "",
    url = entry.url,
    author = entry.author,
    state = entry.state,
    isDraft = entry.isDraft,
    mergeability = entry.mergeability,
    additions = entry.additions,
    deletions = entry.deletions,
    changedFiles = 0,
    headBranch = entry.headBranch,
    baseBranch = entry.baseBranch,
    createdAt = entry.createdAt,
    updatedAt = entry.updatedAt,
    mergedAt = null,
    closedAt = null,
    reviewers = emptyList(),
    labels = entry.labels,
    checks = emptyList(),
    mergeCapabilities = PullRequestMergeCapabilities(merge = true, squash = true, rebase = true),
  )
}

private const val FIXTURE_HOST: String = "github.com"

/**
 * `thread.pull-request.link` on [links], as Orchestrator.ts:5128 has it minus the branch's own
 * pull request: a known link stays as it is unless it was dismissed, a new one lands last. The
 * fixture has no host to sync from, so the snapshot comes from what the scenario lists.
 */
fun fixtureLinkPullRequest(
  links: List<ThreadPullRequestLink>,
  command: Command.CommandThreadPullRequestLink,
  known: List<PullRequestListEntry>,
  now: String,
): List<ThreadPullRequestLink> {
  val existing: ThreadPullRequestLink? =
    links.find { it.matches(command.host, command.repository, command.number) }
  val undismisses: Boolean = existing?.source == "stack-dismissed" &&
    command.source != "stack" && command.source != "stack-dismissed"
  if (existing != null && !undismisses) return links
  val entry: PullRequestListEntry? = known.find { entry ->
    entry.repository.equals(command.repository, ignoreCase = true) && entry.number == command.number
  }
  val link: ThreadPullRequestLink = existing?.copy(source = command.source, url = command.url)
    ?: ThreadPullRequestLink(
      host = command.host,
      repository = command.repository,
      number = command.number,
      url = command.url,
      repositoryWebUrl = command.repositoryWebUrl,
      source = command.source,
      linkedAt = now,
      snapshot = entry?.let { fixtureSnapshot(it, now) },
      stack = null,
    )
  return links.filterNot { it === existing } + link
}

/**
 * `thread.pull-request.unlink` on [links], Orchestrator.ts:5177: a stack's layer is dismissed,
 * anything else goes.
 */
fun fixtureUnlinkPullRequest(
  links: List<ThreadPullRequestLink>,
  command: Command.ThreadPullRequestUnlink,
): List<ThreadPullRequestLink> {
  val existing: ThreadPullRequestLink =
    links.find { it.matches(command.host, command.repository, command.number) } ?: return links
  val belongsToStack: Boolean = existing.source == "stack" || existing.stack != null ||
    links.any { link ->
      link.host.equals(command.host, ignoreCase = true) &&
        link.repository.equals(command.repository, ignoreCase = true) &&
        link.stack?.layers?.any { layer -> layer.number == command.number } == true
    }
  return if (belongsToStack) {
    links.map { link ->
      if (link === existing) link.copy(watch = null, source = "stack-dismissed") else link
    }
  } else {
    links.filterNot { it === existing }
  }
}

private fun ThreadPullRequestLink.matches(host: String, repository: String, number: Long) =
  this.host.equals(host, ignoreCase = true) &&
    this.repository.equals(repository, ignoreCase = true) &&
    this.number == number

private fun fixtureSnapshot(entry: PullRequestListEntry, now: String) = ThreadPullRequestSnapshot(
  state = entry.state,
  title = entry.title,
  headBranch = entry.headBranch,
  baseBranch = entry.baseBranch,
  isDraft = entry.isDraft,
  updatedAt = entry.updatedAt,
  syncedAt = now,
  author = entry.author,
  additions = entry.additions,
  deletions = entry.deletions,
)

/**
 * A stand-in for `POST /api/pull-requests/diff`: the same two files for every pull request, one
 * changed and one new, so the diff viewer has a step of each.
 */
fun fixturePullRequestDiff(): PullRequestDiffResult = PullRequestDiffResult(
  patch = FIXTURE_PULL_REQUEST_PATCH,
  truncated = false,
  nextCursor = null,
)

/** A stand-in for `pullRequests.diffFileContents` over [fixturePullRequestDiff]'s two files. */
fun fixturePullRequestDiffFileContents(
  input: PullRequestDiffFileContentsInput,
): PullRequestDiffFileContentsResult {
  val contents: Pair<String, String> = FIXTURE_PULL_REQUEST_FILES[input.newPath]
    ?: throw T3Exception.Rpc("PullRequestOperationError", "No contents for ${input.newPath}")
  return PullRequestDiffFileContentsResult(contents.first, contents.second)
}

private val FIXTURE_PULL_REQUEST_FILES: Map<String, Pair<String, String>> = mapOf(
  "README.md" to Pair(
    "# KStore\n\nA tiny Kotlin multiplatform library.\n\n## Usage\n\nSee the docs.\n",
    "# KStore\n\nA tiny Kotlin multiplatform library.\n\n## Usage\n\n" +
      "See the docs, and the versioned migration sample.\n",
  ),
  "docs/migration-sample.md" to Pair(
    "",
    "# Versioned migrations\n\n```kotlin\nval store = storeOf(file, version = 2) { v, old ->\n" +
      "  migrate(v, old)\n}\n```\n",
  ),
)

private val FIXTURE_PULL_REQUEST_PATCH: String = """
diff --git a/README.md b/README.md
--- a/README.md
+++ b/README.md
@@ -5,3 +5,3 @@
 ## Usage
 
-See the docs.
+See the docs, and the versioned migration sample.
diff --git a/docs/migration-sample.md b/docs/migration-sample.md
new file mode 100644
--- /dev/null
+++ b/docs/migration-sample.md
@@ -0,0 +1,7 @@
+# Versioned migrations
+
+```kotlin
+val store = storeOf(file, version = 2) { v, old ->
+  migrate(v, old)
+}
+```
""".trimStart()
