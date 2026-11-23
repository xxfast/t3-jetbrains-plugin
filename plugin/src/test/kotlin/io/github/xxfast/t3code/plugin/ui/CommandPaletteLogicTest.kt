package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.plugin.actions.NOT_CONNECTED
import io.github.xxfast.t3code.protocol.ConnectionState
import io.github.xxfast.t3code.protocol.Project
import io.github.xxfast.t3code.protocol.T3Json
import io.github.xxfast.t3code.protocol.Thread
import io.github.xxfast.t3code.protocol.generated.AppThreadLineage
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class CommandPaletteLogicTest {
  private fun items(
    projects: List<Project>,
    threads: List<Thread> = emptyList(),
    preferred: String? = null,
    query: String = "",
  ): List<CommandPaletteItem> = filterCommandPaletteGroups(
    activeGroups = newThreadInGroups(projects, threads, preferred, "Local"),
    query = query,
    isInSubmenu = true,
  ).flatMap { it.items }

  @Test
  fun `no project goes second and numbering skips it`() {
    val items: List<CommandPaletteItem> = items(listOf(project("a", "Alpha"), project("b", "Beta")))
    assertEquals(listOf("a", null, "b"), items.map { it.projectId })
    assertEquals(
      listOf("thread.jump.1", NEW_WITHOUT_PROJECT_COMMAND, "thread.jump.2"),
      items.map { it.shortcutCommand },
    )
  }

  @Test
  fun `no project shows disabled and the arrows skip it`() {
    val items: List<CommandPaletteItem> = items(listOf(project("a", "Alpha"), project("b", "Beta")))
    assertEquals(listOf(false, true, false), items.map { it.disabled })
    assertEquals(2, nextEnabledIndex(items, from = 0, step = 1))
    assertEquals(0, nextEnabledIndex(items, from = 2, step = 1))
    assertEquals(0, nextEnabledIndex(items, from = 2, step = -1))
    assertEquals(0, nextEnabledIndex(items, from = -1, step = 1))
    assertEquals(-1, nextEnabledIndex(items(emptyList()), from = -1, step = 1))
  }

  @Test
  fun `no project is alone without projects`() {
    val items: List<CommandPaletteItem> = items(emptyList())
    assertEquals(listOf(NO_PROJECT_VALUE), items.map { it.value })
  }

  @Test
  fun `subtitle is the location and workspace root`() {
    val items: List<CommandPaletteItem> = items(listOf(project("a", "Alpha")))
    assertEquals("Local · /code/a", items.first().description)
    assertNull(items.last().description)
  }

  @Test
  fun `preferred project moves first`() {
    val projects: List<Project> = listOf(project("a", "A"), project("b", "B"), project("c", "C"))
    val picked: List<Project> = buildSidebarProjectPickerEntries(projects, "c")
    assertEquals(listOf("c", "a", "b"), picked.map { it.id })
    val unknown: List<Project> = buildSidebarProjectPickerEntries(projects, "x")
    assertEquals(listOf("a", "b", "c"), unknown.map { it.id })
    assertEquals(listOf("c", null, "a", "b"), items(projects, preferred = "c").map { it.projectId })
  }

  @Test
  fun `projects sort by latest live thread activity then title`() {
    val projects: List<Project> = listOf(
      project("z", "Zulu"),
      project("b", "bravo"),
      project("a", "Alpha"),
      project("old", "Old"),
    )
    val threads: List<Thread> = listOf(
      thread("t1", "old", updatedAt = "2026-01-01T00:00:00Z"),
      thread("t2", "z", updatedAt = "2026-01-02T00:00:00Z"),
      thread("t3", "old", updatedAt = "2026-02-01T00:00:00Z", archivedAt = "2026-02-02T00:00:00Z"),
      thread(
        "t4", "z",
        updatedAt = "2025-01-01T00:00:00Z",
        latestUserMessage = "2026-03-01T00:00:00Z",
      ),
    )
    assertEquals(
      listOf("z", "old", "a", "b"),
      sortProjectsForSidebar(projects, threads).map { it.id },
    )
  }

  @Test
  fun `a submenu filter needs every word and keeps the order on equal matches`() {
    val items: List<CommandPaletteItem> =
      items(listOf(project("web", "Web app"), project("api", "API web")), query = "web")
    // Both hold "web" as a whole word, so they keep the Sidebar's order, by title on a tie
    assertEquals(listOf("api", "web"), items.map { it.projectId })
    assertEquals(emptyList(), items(listOf(project("web", "Web app")), query = "web nope"))
    val none: List<CommandPaletteItem> = items(listOf(project("web", "Web app")), query = "none")
    assertEquals(listOf(null), none.map { it.projectId })
  }

  // Upstream: "ranks an order-independent setting title match above a split context match"
  @Test
  fun `order independent title match outranks a split context match`() {
    val groups: List<CommandPaletteGroup> = filterCommandPaletteGroups(
      activeGroups = listOf(
        CommandPaletteGroup(
          value = "actions",
          label = "Actions",
          items = listOf(
            item("setting:context-match", "Context match", "Pairing settings", "remote backend"),
            item("setting:remote-pairing", "Remote pairing", "Remote pairing", "connections"),
          ),
        ),
      ),
      query = "pairing remote",
      isInSubmenu = false,
    )
    assertEquals(
      listOf("setting:remote-pairing", "setting:context-match"),
      groups.single().items.map { it.value },
    )
  }

  // Upstream: "forgives a typo in a setting name when nothing matches exactly"
  @Test
  fun `a typo still finds the action when nothing matches exactly`() {
    val keybindings: CommandPaletteItem =
      item("action:keybindings", "Keybindings", "Keybindings", "General", "shortcuts")
    val groups: List<CommandPaletteGroup> = filterCommandPaletteGroups(
      activeGroups = listOf(CommandPaletteGroup("actions", "Actions", listOf(keybindings))),
      query = "keybindngs",
      isInSubmenu = false,
    )
    assertEquals(listOf("action:keybindings"), groups.flatMap { g -> g.items.map { it.value } })
  }

  // Upstream: "searches a styled command title by its plain text"
  @Test
  fun `a greater-than lists actions only, found by their plain title`() {
    val newThread: CommandPaletteItem = item("action:new-thread", "New thread in ", "new thread")
      .copy(searchTitle = "New thread in t3code")
    val groups: List<CommandPaletteGroup> = filterCommandPaletteGroups(
      activeGroups = listOf(
        CommandPaletteGroup("actions", "Actions", listOf(newThread)),
        CommandPaletteGroup("recent-threads", "Recent Threads", threadItems(listOf(t3codeThread))),
      ),
      query = "> new t3code",
      isInSubmenu = false,
      threadSearchItems = threadItems(listOf(t3codeThread)),
    )
    assertEquals(listOf("action:new-thread"), groups.flatMap { g -> g.items.map { it.value } })
    val actionsOnly: List<CommandPaletteGroup> = filterCommandPaletteGroups(
      activeGroups = listOf(
        CommandPaletteGroup("actions", "Actions", listOf(newThread)),
        CommandPaletteGroup("recent-threads", "Recent Threads", threadItems(listOf(t3codeThread))),
      ),
      query = ">",
      isInSubmenu = false,
    )
    assertEquals(listOf("actions"), actionsOnly.map { it.value })
  }

  // Upstream: "runs the command for its whole name over a thread with that title, and lists the
  // open thread last"
  @Test
  fun `commands come before threads and the open thread goes last`() {
    val threads: List<Thread> = listOf(
      thread("thread-new", "p", title = "New thread"),
      thread("thread-open", "p", title = "New thread layout"),
      thread("thread-other", "p", title = "New thread button"),
    )
    val groups: List<CommandPaletteGroup> = filterCommandPaletteGroups(
      activeGroups = listOf(
        CommandPaletteGroup(
          "actions", "Actions",
          listOf(item("action:new-thread", "New thread in t3code", "New thread in t3code")),
        ),
      ),
      query = "new thread",
      isInSubmenu = false,
      threadSearchItems = threadItems(threads, active = "thread-open"),
    )
    assertEquals(listOf("Actions", "Threads"), groups.map { it.label })
    assertEquals("New thread layout", groups[1].items.last().title)
  }

  // Upstream: "orders groups by their best match, so a strong thread is not under a weak action"
  @Test
  fun `groups order by their best match`() {
    fun labels(query: String): List<String> = filterCommandPaletteGroups(
      activeGroups = listOf(
        CommandPaletteGroup("actions", "Actions", listOf(item("action:upload", "Upload file"))),
      ),
      query = query,
      isInSubmenu = false,
      threadSearchItems = threadItems(listOf(thread("t", "p", title = "Upgrade to pnpm 12"))),
    ).map { it.label }
    assertEquals(listOf("Threads"), labels("upgrade"))
    assertEquals(listOf("Actions"), labels("upl"))
    assertEquals(listOf("Actions", "Threads"), labels("up"))
    assertEquals(listOf("Threads"), labels("pnpm up"))
  }

  // Upstream: "lists a project above threads that only hold its name when the name is typed"
  @Test
  fun `a project typed in full goes above threads holding its name`() {
    val projectSearchItems: List<CommandPaletteItem> =
      buildProjectSearchItems(listOf(project("lakebed", "Lakebed")), "Local") {}
    fun labels(query: String): List<String> = filterCommandPaletteGroups(
      activeGroups = emptyList(),
      query = query,
      isInSubmenu = false,
      projectSearchItems = projectSearchItems,
      threadSearchItems =
        threadItems(listOf(thread("t", "other", title = "Lakebed performance gains"))),
    ).map { it.label }
    assertEquals(listOf("Projects", "Threads"), labels("lakebed"))
    assertEquals(listOf("Threads", "Projects"), labels("lake"))
  }

  // Upstream: "searches submenu options from the root and from a submenu with no match"
  @Test
  fun `submenu options join the root search as suggestions`() {
    val projects: List<CommandPaletteItem> =
      listOf(item("new-thread-in:t3code", "t3code"), item("new-thread-in:web", "web"))
    val newThreadIn = CommandPaletteItem(
      kind = CommandPaletteItemKind.Submenu,
      value = "action:new-thread-in",
      searchTerms = listOf("new thread"),
      title = "New thread in...",
      groups = listOf(CommandPaletteGroup("projects", "Projects", projects)),
    )
    val addProject: CommandPaletteItem = item("action:add-project", "Add project")
    val rootGroups: List<CommandPaletteGroup> =
      listOf(CommandPaletteGroup("actions", "Actions", listOf(newThreadIn, addProject)))
    fun search(query: String, isInSubmenu: Boolean): List<Pair<String, List<String>>> =
      filterCommandPaletteGroups(
        activeGroups = if (isInSubmenu) newThreadIn.groups else rootGroups,
        query = query,
        isInSubmenu = isInSubmenu,
        allOptions = CommandPaletteAllOptions(
          rootGroups,
          buildNestedSearchItems(listOf(newThreadIn, addProject), query),
        ),
        threadSearchItems = threadItems(listOf(thread("t", "p", title = "Thread about t3code"))),
      ).map { group -> group.label to group.items.map { it.title } }

    assertEquals(
      "Suggestions" to listOf("New thread in t3code"),
      search("new thread in t3code", false)[0],
    )
    assertFalse(search("new thread", false).any { it.first == "Suggestions" })
    assertEquals(listOf("Projects" to listOf("t3code")), search("t3", true))
    assertEquals(listOf("Actions" to listOf("Add project")), search("add project", true))
  }

  // Upstream: "ranks word-start title matches above newer mid-word matches"
  @Test
  fun `word start title matches beat newer mid-word ones`() {
    val threads: List<Thread> = listOf(
      thread("mid-word", "p", title = "Fix oauth redirect", updatedAt = "2026-03-20T00:00:00Z"),
      thread("word-start", "p", title = "Clean up auth tokens", updatedAt = "2026-03-02T00:00:00Z"),
      thread("branch-word-start", "p", title = "Refactor login", updatedAt = "2026-03-01T00:00:00Z")
        .copy(branch = "feature/auth-cleanup"),
    )
    val groups: List<CommandPaletteGroup> = filterCommandPaletteGroups(
      activeGroups = emptyList(),
      query = "auth",
      isInSubmenu = false,
      threadSearchItems = threadItems(threads),
    )
    assertEquals(
      listOf("thread:word-start", "thread:branch-word-start", "thread:mid-word"),
      groups[0].items.map { it.value },
    )
  }

  // Upstream: "hides subagent threads and tasks shown under their parent but keeps forks"
  @Test
  fun `thread items leave out archived and subagent threads, and describe the rest`() {
    val items: List<CommandPaletteItem> = threadItems(
      listOf(
        thread("parent", "p", title = "Parent").copy(branch = "t3/feature"),
        thread("archived", "p", title = "Old", archivedAt = "2026-01-01T00:00:00Z"),
        thread("subagent", "p", title = "Subagent").copy(lineage = lineage("subagent")),
        thread("fork", "p", title = "Fork").copy(lineage = lineage("fork")),
      ),
      active = "parent",
    )
    assertEquals(listOf("thread:parent", "thread:fork"), items.map { it.value })
    assertEquals("Project P · #t3/feature · Current thread", items[0].description)
    assertTrue(items[0].secondary)
    assertFalse(items[1].secondary)
    assertEquals("parent", items[0].threadId)
  }

  @Test
  fun `recent threads leave out the open one and keep the latest twelve`() {
    val threads: List<Thread> = (1..15).map { index ->
      val day: String = index.toString().padStart(2, '0')
      val at = "2026-03-${day}T00:00:00Z"
      thread("t$index", "p", title = "Thread $index", latestUserMessage = at)
    }
    val recent: List<CommandPaletteItem> = recentThreadItems(threadItems(threads, "t15"), "t15")
    assertEquals(RECENT_THREAD_LIMIT, recent.size)
    assertEquals((14 downTo 3).map { "thread:t$it" }, recent.map { it.value })
  }

  @Test
  fun `root actions follow upstream's order and grey with the reason`() {
    val alpha: Project = project("a", "Alpha")
    val active: Thread = thread("t", "a", title = "Fix it").copy(branch = "fix")
    val actions: List<CommandPaletteItem> = buildRootActionItems(
      projects = listOf(alpha),
      contextualProject = alpha,
      activeThread = active,
      canFind = true,
      connection = ConnectionState.Disconnected,
      newThreadInGroups = emptyList(),
      actions = NoActions,
      now = Instant.parse("2026-03-01T00:00:00Z"),
    )
    assertEquals(
      listOf(
        "action:new-thread", "action:new-thread-in", "find-current-thread",
        "action:copy-thread-reference", "action:copy-thread-branch", "action:copy-thread-path",
        "action:restart-agent-session", "action:add-project", "action:settings",
        "action:project-settings",
      ),
      actions.map { it.value },
    )
    assertEquals("New thread in Alpha", actions[0].title)
    val restart: CommandPaletteItem = actions.single { it.value == "action:restart-agent-session" }
    assertTrue(restart.disabled)
    assertEquals(NOT_CONNECTED, restart.disabledReason)
    assertEquals(NOT_CONNECTED, restart.description)
    // Copying works on a read-only or lost connection, as upstream's menu has it
    assertFalse(actions.single { it.value == "action:copy-thread-reference" }.disabled)
  }

  @Test
  fun `root actions without a thread or a project`() {
    val actions: List<CommandPaletteItem> = buildRootActionItems(
      projects = emptyList(),
      contextualProject = null,
      activeThread = null,
      canFind = false,
      connection = ConnectionState.Disconnected,
      newThreadInGroups = emptyList(),
      actions = NoActions,
      now = Instant.EPOCH,
    )
    assertEquals(listOf("action:add-project", "action:settings"), actions.map { it.value })
  }

  @Test
  fun `a project row opens its latest open thread`() {
    val now: Instant = Instant.parse("2026-03-10T00:00:00Z")
    val threads: List<Thread> = listOf(
      thread("old", "a", updatedAt = "2026-03-01T00:00:00Z"),
      thread("settled", "a", updatedAt = "2026-03-05T00:00:00Z").copy(settledOverride = "settled"),
      thread("snoozed", "a", updatedAt = "2026-03-06T00:00:00Z")
        .copy(snoozedUntil = "2026-03-11T00:00:00Z"),
      thread("other", "b", updatedAt = "2026-03-09T00:00:00Z"),
    )
    assertEquals("old", latestOpenableThreadForProject(threads, "a", now)?.id)
    assertNull(latestOpenableThreadForProject(threads, "c", now))
  }

  // Upstream: "restores each parent query when backing out of nested pickers"
  @Test
  fun `back restores each parent query`() {
    val picker = CommandPaletteView(groups = emptyList())
    var state: CommandPaletteSearchState = createCommandPaletteSearchState(">new thread")
    state = reduceCommandPaletteSearchState(state, CommandPaletteSearchAction.Push(picker))
    assertEquals("", state.query)
    state =
      reduceCommandPaletteSearchState(state, CommandPaletteSearchAction.Query("remote project"))
    state = reduceCommandPaletteSearchState(
      state,
      CommandPaletteSearchAction.Push(picker.copy(initialQuery = "~/")),
    )
    assertEquals("~/", state.query)
    state = reduceCommandPaletteSearchState(state, CommandPaletteSearchAction.Query(""))
    state = reduceCommandPaletteSearchState(state, CommandPaletteSearchAction.Back)
    assertEquals("remote project", state.query)
    assertEquals(1, state.views.size)
    state = reduceCommandPaletteSearchState(state, CommandPaletteSearchAction.Back)
    assertEquals(">new thread", state.query)
    assertEquals(0, state.views.size)
    assertEquals(state, reduceCommandPaletteSearchState(state, CommandPaletteSearchAction.Back))
  }

  // Upstream: "cannot return to an old picker after a new search replaces it"
  @Test
  fun `reset forgets the pushed views`() {
    var state: CommandPaletteSearchState = reduceCommandPaletteSearchState(
      createCommandPaletteSearchState("old"),
      CommandPaletteSearchAction.Push(CommandPaletteView(groups = emptyList())),
    )
    state = reduceCommandPaletteSearchState(state, CommandPaletteSearchAction.Reset("fresh"))
    state = reduceCommandPaletteSearchState(state, CommandPaletteSearchAction.Back)
    assertEquals("fresh", state.query)
    assertEquals(0, state.views.size)
  }

  @Test
  fun `placeholder per mode`() {
    assertEquals(
      "Search commands, projects, and threads...",
      getCommandPaletteInputPlaceholder(getCommandPaletteMode(null)),
    )
    assertEquals(
      "Search...",
      getCommandPaletteInputPlaceholder(getCommandPaletteMode(CommandPaletteView(emptyList()))),
    )
  }

  // Upstream: "assigns positional jump shortcuts to the first nine displayed items"
  @Test
  fun `first nine get jump shortcuts`() {
    val items: List<CommandPaletteItem> = (1..10).map { index ->
      item("project-$index", "Project $index").copy(shortcutCommand = "chat.new")
    }
    assertEquals(
      THREAD_JUMP_KEYBINDING_COMMANDS + listOf(null),
      enumerateCommandPaletteItems(items).map { it.shortcutCommand },
    )
  }

  @Test
  fun `shortcut labels per platform`() {
    assertEquals("⌘1", shortcutLabelForCommand("thread.jump.1", isMac = true))
    assertEquals("⌥⌘N", shortcutLabelForCommand(NEW_WITHOUT_PROJECT_COMMAND, isMac = true))
    assertEquals("Ctrl+1", shortcutLabelForCommand("thread.jump.1", isMac = false))
    assertEquals("Ctrl+Alt+N", shortcutLabelForCommand(NEW_WITHOUT_PROJECT_COMMAND, isMac = false))
    assertNull(shortcutLabelForCommand(null, isMac = true))
  }

  @Test
  fun `key presses resolve per platform`() {
    fun resolve(key: String, meta: Boolean, ctrl: Boolean, alt: Boolean, isMac: Boolean): String? =
      resolveShortcutCommand(key, meta, ctrl, alt, shift = false, isMac = isMac)
    val jump: String? = resolve("3", meta = true, ctrl = false, alt = false, isMac = true)
    assertEquals("thread.jump.3", jump)
    assertNull(resolve("3", meta = true, ctrl = false, alt = false, isMac = false))
    assertEquals(
      NEW_WITHOUT_PROJECT_COMMAND,
      resolve("n", meta = false, ctrl = true, alt = true, isMac = false),
    )
  }
}

private object NoActions : CommandPaletteActions {
  override fun newThread(projectId: String) = Unit
  override fun findInThread(threadId: String) = Unit
  override fun copy(actionId: String, threadId: String) = Unit
  override fun restartAgentSession(threadId: String) = Unit
  override fun addProject() = Unit
  override fun openSettings() = Unit
  override fun projectSettings(projectId: String) = Unit
}

private val t3codeThread: Thread = thread("t3", "p", title = "Thread about t3code")

private fun threadItems(threads: List<Thread>, active: String? = null): List<CommandPaletteItem> =
  buildThreadActionItems(
    threads = threads,
    activeThreadId = active,
    projectById = mapOf("p" to project("p", "Project P")),
    now = Instant.parse("2026-03-20T00:00:00Z"),
  ) {}

private fun item(value: String, title: String, vararg terms: String): CommandPaletteItem =
  CommandPaletteItem(
    value = value,
    title = title,
    searchTerms = if (terms.isEmpty()) listOf(title) else terms.toList(),
  )

private fun lineage(relationship: String): AppThreadLineage = AppThreadLineage(
  parentThreadId = "parent",
  relationshipToParent = relationship,
  rootThreadId = "parent",
)

private fun project(id: String, title: String): Project = T3Json.decodeFromString(
  Project.serializer(),
  """
    {
      "id": "$id", "title": "$title", "workspaceRoot": "/code/$id", "scripts": [],
      "createdAt": "1970-01-01T00:00:00Z", "updatedAt": "1970-01-01T00:00:00Z"
    }
  """,
)

private fun thread(
  id: String,
  projectId: String,
  updatedAt: String = "2026-03-01T00:00:00Z",
  archivedAt: String? = null,
  latestUserMessage: String? = null,
  title: String = id,
): Thread = BASE_THREAD.copy(
  id = id,
  projectId = projectId,
  title = title,
  updatedAt = updatedAt,
  archivedAt = archivedAt,
  latestUserMessageAt = latestUserMessage,
)
