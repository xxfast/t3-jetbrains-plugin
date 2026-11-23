package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.RepositoryIdentity
import java.net.URI

// Ports packages/client-runtime/src/pullRequestLinkInput.ts. Upstream asks a registry of source
// control definitions to read a URL; the plugin knows GitHub's route (any hostname, as GitHub
// Enterprise runs anywhere) and GitLab's, the two in source-control-github and -gitlab.

/** A pull request a URL or a number resolved to: what `thread.pull-request.link` carries. */
data class ResolvedPullRequestLink(
  val host: String,
  val repository: String,
  val number: Long,
  val url: String,
)

/** `resolveLinkPullRequestInput`'s answer: a link, or why the input can't be one. */
sealed interface LinkPullRequestInput {
  data class Link(val link: ResolvedPullRequestLink) : LinkPullRequestInput
  data class Error(val message: String) : LinkPullRequestInput
}

/** What `pullRequestLinkProject` answers: the thread's repository, to resolve a bare number. */
data class PullRequestLinkProject(
  val host: String,
  val repository: String,
  /** The provider's `changeRequestUrl`, null when it has no known one. */
  val webUrl: (number: Long) -> String?,
)

// source-control-github/shared/definition.ts:28, `CHANGE_REQUEST_PATH`
private val GITHUB_PULL_PATH: Regex = Regex("""^/([^/]+/[^/]+)/pull/(\d+)(?:/|$)""")

// GitLab's `-/merge_requests/<n>` under a group path of any depth
private val GITLAB_MERGE_REQUEST_PATH: Regex =
  Regex("""^/(.+?)/-/merge_requests/(\d+)(?:/|$)""")

private val PULL_REQUEST_NUMBER_PATTERN: Regex = Regex("""^#?(\d+)$""")

/**
 * `sourceControlClients.parseChangeRequestUrl`: the host, repository and number in a pull or
 * merge request URL, or null when [url] isn't one.
 */
fun parseChangeRequestUrl(url: String): ResolvedPullRequestLink? {
  val uri: URI = runCatching { URI(url.trim()) }.getOrNull() ?: return null
  if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
  val host: String = uri.host?.takeIf { it.isNotEmpty() } ?: return null
  val path: String = uri.rawPath.orEmpty()
  val match: MatchResult = GITLAB_MERGE_REQUEST_PATH.find(path)
    ?: GITHUB_PULL_PATH.find(path)
    ?: return null
  val number: Long = match.groupValues[2].toLongOrNull() ?: return null
  return ResolvedPullRequestLink(host, match.groupValues[1], number, url.trim())
}

/**
 * `parsePullRequestReference`: a URL as written, `123` or `#123` as the number, else null.
 * Upstream also unwraps a checkout command (`gh pr checkout 123`); the plugin doesn't.
 */
fun parsePullRequestReference(input: String): String? {
  val trimmed: String = input.trim()
  if (trimmed.isEmpty()) return null
  if (parseChangeRequestUrl(trimmed) != null) return trimmed
  return PULL_REQUEST_NUMBER_PATTERN.matchEntire(trimmed)?.groupValues?.get(1)
}

/**
 * `pullRequestLinkProject`: the thread project's repository, so a bare number resolves to one
 * of its pull requests. Null without an identity or a repository name.
 */
fun pullRequestLinkProject(identity: RepositoryIdentity?): PullRequestLinkProject? {
  if (identity == null) return null
  val repository: String = identity.displayName
    ?: if (identity.owner != null && identity.name != null) {
      "${identity.owner}/${identity.name}"
    } else {
      return null
    }
  val webHost: String? = identity.webUrl?.let { runCatching { URI(it).host }.getOrNull() }
  val host: String = webHost ?: identity.canonicalKey.substringBefore('/')
  val webUrl: String? = identity.webUrl
  val below: String = if (identity.provider == "gitlab") "-/merge_requests" else "pull"
  return PullRequestLinkProject(
    host = host,
    repository = repository,
    webUrl = { number ->
      // `changeRequestUrlBelow(webUrl, "pull/<n>")`, else the host's own origin
      val base: String = webUrl?.trimEnd('/') ?: "https://$host/$repository"
      "$base/$below/$number"
    },
  )
}

/**
 * `resolveLinkPullRequestInput`: what [reference] links, a URL as is, a number against
 * [project]. Null when it isn't a reference at all, so the dialog says how to write one.
 */
fun resolveLinkPullRequestInput(
  reference: String,
  project: PullRequestLinkProject?,
  hasProject: (ResolvedPullRequestLink) -> Boolean = { true },
): LinkPullRequestInput? {
  val parsed: String = parsePullRequestReference(reference) ?: return null
  val url: ResolvedPullRequestLink? = parseChangeRequestUrl(parsed)
  if (url != null) {
    if (!hasProject(url)) {
      return LinkPullRequestInput.Error(
        "No project in this environment can read ${url.host}/${url.repository}.",
      )
    }
    return LinkPullRequestInput.Link(url)
  }
  val number: Long = parsed.toLongOrNull()?.takeIf { it >= 1 } ?: return null
  if (project == null) {
    return LinkPullRequestInput.Error(
      "Paste the full pull request URL; this thread has no repository to resolve the number " +
        "against.",
    )
  }
  val webUrl: String? = project.webUrl(number)
  val web: ResolvedPullRequestLink = webUrl?.let(::parseChangeRequestUrl)
    ?: return LinkPullRequestInput.Error(
      "Paste a full URL; this project's host has no known pull request URL.",
    )
  return LinkPullRequestInput.Link(web)
}

/**
 * `LinkPullRequestDialog`'s validation line for [reference] once the user has typed: null when
 * it resolves to a link.
 */
fun linkPullRequestValidation(reference: String, resolved: LinkPullRequestInput?): String? =
  when {
    reference.trim().isEmpty() -> "Paste a pull request URL or enter 123 / #123."
    resolved == null -> "Use a pull request URL, 123, or #123."
    resolved is LinkPullRequestInput.Error -> resolved.message
    else -> null
  }
