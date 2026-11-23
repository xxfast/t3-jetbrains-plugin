package io.github.xxfast.t3code.plugin.ui

import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

// Ported from upstream's packages/shared/src/paletteSearch.test.ts
class PaletteSearchLogicTest {
  @Test
  fun `whole words beat prefixes beat newer mid-word matches`() {
    assertEquals(
      listOf("Share auth across worktrees", "Authentication cleanup", "Fix oauth redirect"),
      rankTitles(
        "auth",
        listOf(
          thread("Fix oauth redirect", activityAt = NOW),
          thread("Authentication cleanup"),
          thread("Share auth across worktrees"),
        ),
      ),
    )
  }

  @Test
  fun `camelCase, kebab, path and digit boundaries start words`() {
    fun starts(title: String, query: String): List<SearchRange>? =
      scoreThreadSearch(query, thread(title), NOW)?.ranges
    assertEquals(listOf(SearchRange(9, 15)), starts("useThreadSearch hook", "search"))
    assertEquals(listOf(SearchRange(12, 16)), starts("fix/sidebar-perf", "perf"))
    assertEquals(listOf(SearchRange(15, 17)), starts("Upgrade to pnpm12", "12"))
    assertEquals(listOf(SearchRange(8, 11)), starts("Fix JSONSchema parsing", "sch"))
    assertEquals(listOf(SearchRange(12, 15)), starts("Rename index.ts", ".ts"))
    assertEquals(
      listOf("Rename index.ts", "Fix parser.tsx"),
      rankTitles(".ts", listOf(thread("Fix parser.tsx"), thread("Rename index.ts"))),
    )
    // Short tokens never match mid-word
    assertNull(scoreThreadSearch("ci", thread("Decision log"), NOW))
  }

  @Test
  fun `a typo counts only when nothing matches exactly`() {
    val threads: List<ThreadSearchSubject> =
      listOf(thread("Hosting alternatives to Railway"), thread("Trim MCP model lists"))
    assertEquals(listOf("Hosting alternatives to Railway"), rankTitles("railwya", threads))
    assertEquals(listOf("Trim MCP model lists"), rankTitles("trim mpc", threads))
    val stats: ThreadSearchSubject =
      thread("Stats", pullRequests = listOf(ThreadSearchPullRequest(22189)))
    assertEquals(emptyList(), rankTitles("22889", listOf(stats)))
    assertFinds("t3coed", "t3code perf audit")
    assertEquals(
      listOf("De-risk idle tunnel cleanup", "Typesafe App Builder"),
      rankTitles(
        "ilde",
        listOf(thread("Typesafe App Builder"), thread("De-risk idle tunnel cleanup")),
      ),
    )
    assertMisses("ing", "Nightly build fix")
    assertMisses("cron", "Config cleanup")
    assertFinds("fix the sidebar", "Fix Sidebar Lag")
    assertMisses("the", "Fix sidebar lag")
    assertFinds("don't", "Don’t merge yet")
    assertFinds("githbu", "GitHub API usage")
    assertEquals(
      listOf("Fix Cmd+Enter"),
      rankTitles("cmd enter", listOf(thread("Fix Cmd+Enter"), thread("Open links external"))),
    )
  }

  @Test
  fun `words typed together read as whole words, scattered letters don't`() {
    val threads: List<ThreadSearchSubject> = listOf(
      thread("VS Code extension settings"),
      thread("Fix UI bug in sidebar"),
      thread("I plan to open source all of lakebed in the next few weeks"),
    )
    assertEquals(listOf("VS Code extension settings"), rankTitles("vscode", threads))
    assertEquals(listOf("Fix UI bug in sidebar"), rankTitles("fixuibug", threads))
    assertEquals(emptyList(), rankTitles("lint", threads))
    assertMisses("inth", "Show skill names in thread overview")
    assertFinds("t3co", "T3 Code vs Gemini")
    assertFinds("\"sidebar lag\"", "Fix sidebar lag")
    assertFinds("café", "Café menu")
    assertFinds("gomod", "Migrate to Go modules")
    assertEquals(0.6, scoreThreadSearch("vscode", thread("Fixvscode and VS Code"), NOW)?.quality)
  }

  @Test
  fun `pull request numbers, branches and projects all match, every token somewhere`() {
    val subject: ThreadSearchSubject = thread(
      "Trim model lists",
      branch = "t3/trim-mcp-models",
      projectTitle = "t3code",
      pullRequests = listOf(ThreadSearchPullRequest(22889, "Smaller MCP payloads")),
    )
    for (query in listOf("#22889", "22889", "trim mcp", "payloads t3code", "models trim")) {
      assertNotNull(scoreThreadSearch(foldSearchQuery(query), subject, NOW), query)
    }
    assertNull(scoreThreadSearch("trim lakebed", subject, NOW))
    // A pasted branch with the app's worktree prefix
    val cmdk: ThreadSearchSubject = thread("Cmd+K search", branch = "t3/cmdk-search-v2")
    assertNotNull(scoreThreadSearch(foldSearchQuery("t3/cmdk-search-v2"), cmdk, NOW))
    assertNotNull(scoreThreadSearch(foldSearchQuery("t3/cmdk"), cmdk, NOW))
  }

  @Test
  fun `recent activity decides between equal matches`() {
    assertEquals(
      listOf("Fix auth refresh", "Auth refactor"),
      rankTitles(
        "auth",
        listOf(
          thread("Auth refactor", activityAt = NOW - 200 * DAY),
          thread("Fix auth refresh", activityAt = NOW),
        ),
      ),
    )
  }

  @Test
  fun `only thread titles match inside a word`() {
    assertNull(scoreSearchTerms("arch", listOf("Search project contents")))
    val notes: ThreadSearchSubject = thread("Notes", branch = "research-extension-system")
    assertNull(scoreThreadSearch("arch", notes, NOW))
    assertEquals(0.3, scoreThreadSearch("arch", thread("Research notes"), NOW)?.quality)
  }

  @Test
  fun `names forgive typos, hidden keywords don't`() {
    val groups = rankSearchGroups(
      listOf(
        "actions" to listOf(listOf("Open settings", "preferences", "keybindings")),
        "settings" to listOf(listOf("Keybindings", "General")),
      ),
    ) { terms, typos, _ -> scoreSearchTerms("keybindngs", terms, typos) }
    assertEquals(listOf("settings"), groups.map { it.group })
    assertNull(scoreSearchTerms("duckdb", listOf("Search engine", "duckduckgo"), typos = true))
    assertNull(scoreSearchTerms("rust", listOf("GitHub sharing", "trusted")))
    assertNull(scoreSearchTerms("the ci", listOf("Context window indicator", "circle")))
  }

  @Test
  fun `groups order by their best match and keep the given order on ties`() {
    val groups = rankSearchGroups(
      listOf(
        "actions" to listOf("Open settings", "New thread"),
        "threads" to listOf("Settings sync rewrite", "Thread settings"),
        "projects" to listOf("Settings app"),
      ),
    ) { item, typos, _ -> scoreSearchTerms("settings", listOf(item), typos) }
    assertEquals(
      listOf(
        "actions" to listOf("Open settings"),
        "threads" to listOf("Settings sync rewrite", "Thread settings"),
        "projects" to listOf("Settings app"),
      ),
      groups.map { group -> group.group to group.ranked.map { it.item } },
    )
  }

  @Test
  fun `queries that fold to nothing match nothing`() {
    assertFinds("# fix", "Fix sidebar lag")
    assertMisses("#", "Fix sidebar lag")
    assertMisses("´´´", "Fix sidebar lag")
    assertNull(scoreSearchTerms("# fix", listOf("Fix sidebar")))
  }

  @Test
  fun `a long id finds its thread without a title match`() {
    val subject: ThreadSearchSubject = thread("Unrelated work", id = "thread-alpha-1234")
    val match: ThreadSearchMatch? =
      scoreThreadSearch(foldSearchQuery("thread-alpha-1234"), subject, NOW)
    assertNotNull(match)
    assertTrue(match.ranges.isEmpty())
    assertEquals("reference", match.explain?.invoke()?.field)
  }

  @Test
  fun `branch hint says why a title without the words matched`() {
    val subject: ThreadSearchSubject = thread("Refactor login", branch = "feature/auth-cleanup")
    val match: ThreadSearchMatch? = scoreThreadSearch("auth cleanup", subject, NOW)
    assertEquals("Branch", match?.explain?.invoke()?.label)
  }

  @Test
  fun `recent use is the latest activity`() {
    assertEquals(NOW, threadRecentUse(thread("a", activityAt = NOW)))
    assertEquals(0, threadRecentUse(thread("a").copy(activityAt = null)))
  }
}

private const val DAY: Long = 24L * 60 * 60 * 1000

// 2026-10-23, as upstream's `NOW`
private const val NOW: Long = 1_792_713_600_000

private fun thread(
  title: String,
  activityAt: Long = NOW - 30 * DAY,
  branch: String? = null,
  projectTitle: String? = null,
  pullRequests: List<ThreadSearchPullRequest> = emptyList(),
  id: String? = null,
): ThreadSearchSubject = ThreadSearchSubject(
  id = id,
  title = title,
  branch = branch,
  projectTitle = projectTitle,
  pullRequests = pullRequests,
  activityAt = activityAt,
)

private fun assertFinds(query: String, title: String) {
  assertEquals(listOf(title), rankTitles(query, listOf(thread(title))), query)
}

private fun assertMisses(query: String, title: String) {
  assertEquals(emptyList(), rankTitles(query, listOf(thread(title))), query)
}

private fun rankTitles(query: String, threads: List<ThreadSearchSubject>): List<String> {
  val normalized: String = foldSearchQuery(query)
  return rankSearchGroups(listOf(Unit to threads)) { subject, typos, _ ->
    scoreThreadSearch(normalized, subject, NOW, typos)
  }.firstOrNull()?.ranked.orEmpty().map { it.item.title }
}
