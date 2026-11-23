package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.Command
import io.github.xxfast.t3code.protocol.generated.RepositoryIdentity
import io.github.xxfast.t3code.protocol.generated.RepositoryIdentityLocator
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import org.junit.jupiter.api.Test

class PullRequestLinkInputLogicTest {
  private val identity = RepositoryIdentity(
    canonicalKey = "github.com/xxfast/kstore",
    locator = RepositoryIdentityLocator(
      source = "git-remote",
      remoteName = "origin",
      remoteUrl = "git@github.com:xxfast/KStore.git",
    ),
    webUrl = "https://github.com/xxfast/KStore",
    displayName = "xxfast/KStore",
    provider = "github",
    owner = "xxfast",
    name = "KStore",
  )
  private val project: PullRequestLinkProject? = pullRequestLinkProject(identity)

  private fun link(reference: String, project: PullRequestLinkProject? = this.project) =
    assertIs<LinkPullRequestInput.Link>(resolveLinkPullRequestInput(reference, project)).link

  @Test
  fun `a pull request URL links as written`() {
    assertEquals(
      ResolvedPullRequestLink(
        "github.com",
        "xxfast/Decompose-Router",
        212,
        "https://github.com/xxfast/Decompose-Router/pull/212",
      ),
      link(" https://github.com/xxfast/Decompose-Router/pull/212 ", project = null),
    )
    assertEquals(9, link("https://ghe.example.com/team/app/pull/9/files").number)
    val gitlab: ResolvedPullRequestLink =
      link("https://gitlab.com/group/sub/app/-/merge_requests/14")
    assertEquals("group/sub/app" to 14L, gitlab.repository to gitlab.number)
  }

  @Test
  fun `a bare number resolves against the project's repository`() {
    val expected = ResolvedPullRequestLink(
      "github.com",
      "xxfast/KStore",
      42,
      "https://github.com/xxfast/KStore/pull/42",
    )
    assertEquals(expected, link("42"))
    assertEquals(expected, link("#42"))
  }

  @Test
  fun `a number without a repository asks for the URL`() {
    val answer = assertIs<LinkPullRequestInput.Error>(resolveLinkPullRequestInput("42", null))
    assertEquals(
      "Paste the full pull request URL; this thread has no repository to resolve the number " +
        "against.",
      answer.message,
    )
    assertNull(pullRequestLinkProject(null))
    assertNull(pullRequestLinkProject(identity.copy(displayName = null, owner = null)))
  }

  @Test
  fun `anything else isn't a reference`() {
    assertNull(resolveLinkPullRequestInput("", project))
    assertNull(resolveLinkPullRequestInput("#0", project))
    assertNull(resolveLinkPullRequestInput("pr 42", project))
    assertNull(resolveLinkPullRequestInput("https://github.com/xxfast/KStore/issues/4", project))
  }

  @Test
  fun `the dialog says how to write one`() {
    assertEquals(
      "Paste a pull request URL or enter 123 / #123.",
      linkPullRequestValidation("  ", resolveLinkPullRequestInput("  ", project)),
    )
    assertEquals(
      "Use a pull request URL, 123, or #123.",
      linkPullRequestValidation("nope", resolveLinkPullRequestInput("nope", project)),
    )
    assertNull(linkPullRequestValidation("#1", resolveLinkPullRequestInput("#1", project)))
  }

  @Test
  fun `linking sends a manual link keyed lowercased`() {
    val command = linkPullRequestCommand("thr_1", link("#42"), "cmd_1")
    assertEquals(
      Command.CommandThreadPullRequestLink(
        commandId = "cmd_1",
        threadId = "thr_1",
        host = "github.com",
        repository = "xxfast/kstore",
        number = 42,
        url = "https://github.com/xxfast/KStore/pull/42",
        source = "manual",
      ),
      command,
    )
  }
}
