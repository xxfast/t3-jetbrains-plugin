package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.plugin.actions.ThreadActionKind
import io.github.xxfast.t3code.plugin.actions.disabledReason
import io.github.xxfast.t3code.protocol.ConnectionState
import io.github.xxfast.t3code.protocol.Project
import io.github.xxfast.t3code.protocol.Thread
import io.github.xxfast.t3code.protocol.generated.ThreadLinkedPullRequest
import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestLink
import java.text.Collator
import java.text.Normalizer
import java.time.Instant

// The rules below port apps/web/src/components/CommandPalette.logic.ts at the pinned tag, and
// the parts of CommandPalette.tsx that decide what the palette lists.

/** `RECENT_THREAD_LIMIT`. */
const val RECENT_THREAD_LIMIT: Int = 12

/** `CommandPaletteItem.kind`. */
enum class CommandPaletteItemKind { Action, Submenu }

/** Which icon a row shows, for upstream's `icon` node. The UI maps it to an IDE icon. */
enum class CommandPaletteIcon {
  Project, NoProject, Thread, NewThread, Find, Copy, Restart, AddProject, Settings, Folder,
}

/**
 * A palette row, upstream's `CommandPaletteActionItem` and `CommandPaletteSubmenuItem` in one:
 * a [CommandPaletteItemKind.Submenu] carries [groups] and [initialQuery], an action [run]s.
 * [projectId] picks a project's favicon for the icon, [threadId] is a thread row's thread. A
 * [disabled] row shows but never runs, with [disabledReason] in place of its description, which
 * upstream mostly does by leaving the row out. [shortcutLabel] is an IDE keymap shortcut, for
 * rows the IDE runs, where upstream only has [shortcutCommand].
 */
data class CommandPaletteItem(
  val kind: CommandPaletteItemKind = CommandPaletteItemKind.Action,
  val value: String,
  val title: String,
  /** The title as plain text, for searching, when `title` is styled. */
  val searchTitle: String? = null,
  val description: String? = null,
  val searchTerms: List<String>,
  val timestamp: String? = null,
  /** Thread rows rank by this, with use history, instead of by [searchTerms]. */
  val threadSearch: ThreadSearchSubject? = null,
  val threadId: String? = null,
  /** Shown in place of the description when the match isn't in the title. */
  val matchHint: SearchMatchHint? = null,
  val icon: CommandPaletteIcon = CommandPaletteIcon.Folder,
  val projectId: String? = null,
  val disabled: Boolean = false,
  val disabledReason: String? = null,
  val shortcutCommand: String? = null,
  val shortcutLabel: String? = null,
  /** Last in its group, and never what decides where the group sits. */
  val secondary: Boolean = false,
  val keepOpen: Boolean = false,
  val groups: List<CommandPaletteGroup> = emptyList(),
  val initialQuery: String? = null,
  val run: () -> Unit = {},
)

/** `CommandPaletteGroup`. */
data class CommandPaletteGroup(
  val value: String,
  val label: String,
  val items: List<CommandPaletteItem>,
)

/** `CommandPaletteView`, without the addon icon. */
data class CommandPaletteView(
  val groups: List<CommandPaletteGroup>,
  val initialQuery: String? = null,
)

/** One of `CommandPaletteSearchState.views`: a pushed [view] and the query it replaced. */
data class CommandPaletteViewEntry(val view: CommandPaletteView, val parentQuery: String)

/** `CommandPaletteSearchState`. */
data class CommandPaletteSearchState(
  val query: String,
  val views: List<CommandPaletteViewEntry>,
) {
  val currentView: CommandPaletteView? get() = views.lastOrNull()?.view
}

/** The actions `reduceCommandPaletteSearchState` takes. */
sealed interface CommandPaletteSearchAction {
  data class Query(val query: String) : CommandPaletteSearchAction
  data class Push(val view: CommandPaletteView) : CommandPaletteSearchAction
  data object Back : CommandPaletteSearchAction
  data class Reset(val query: String = "") : CommandPaletteSearchAction
}

/** `createCommandPaletteSearchState`. */
fun createCommandPaletteSearchState(query: String = ""): CommandPaletteSearchState =
  CommandPaletteSearchState(query, emptyList())

/** `reduceCommandPaletteSearchState`: back restores the query the view replaced. */
fun reduceCommandPaletteSearchState(
  state: CommandPaletteSearchState,
  action: CommandPaletteSearchAction,
): CommandPaletteSearchState = when (action) {
  is CommandPaletteSearchAction.Query -> state.copy(query = action.query)
  is CommandPaletteSearchAction.Push -> CommandPaletteSearchState(
    query = action.view.initialQuery ?: "",
    views = state.views + CommandPaletteViewEntry(action.view, state.query),
  )

  CommandPaletteSearchAction.Back -> state.views.lastOrNull()
    ?.let { parent -> CommandPaletteSearchState(parent.parentQuery, state.views.dropLast(1)) }
    ?: state

  is CommandPaletteSearchAction.Reset -> createCommandPaletteSearchState(action.query)
}

/** `CommandPaletteMode`, without the browse modes: the plugin's Add project has no browser. */
enum class CommandPaletteMode { Root, Submenu }

/** `getCommandPaletteMode`. */
fun getCommandPaletteMode(currentView: CommandPaletteView?): CommandPaletteMode =
  if (currentView != null) CommandPaletteMode.Submenu else CommandPaletteMode.Root

/** `getCommandPaletteInputPlaceholder`. */
fun getCommandPaletteInputPlaceholder(mode: CommandPaletteMode): String = when (mode) {
  CommandPaletteMode.Root -> "Search commands, projects, and threads..."
  CommandPaletteMode.Submenu -> "Search..."
}

/** `THREAD_JUMP_KEYBINDING_COMMANDS`, packages/contracts/src/keybindings.ts. */
val THREAD_JUMP_KEYBINDING_COMMANDS: List<String> = (1..9).map { index -> "thread.jump.$index" }

const val NEW_WITHOUT_PROJECT_COMMAND: String = "chat.newWithoutProject"

/** `NEW_THREAD_IN_GROUP`, CommandPalette.tsx. */
const val NEW_THREAD_IN_GROUP: String = "projects"

/** "No project"'s value, `NEW_THREAD_NO_PROJECT_VALUE`. */
const val NO_PROJECT_VALUE: String = "new-thread-in:no-project"

/**
 * The "New thread in..." submenu's groups, as CommandPalette.tsx builds `projectThreadItems`
 * (896 to 960): projects in Sidebar order with [preferredProjectId] first, numbered ⌘1 to ⌘9,
 * then "No project" goes in. [runProject] gets the project's id, null for "No project".
 */
fun newThreadInGroups(
  projects: List<Project>,
  threads: List<Thread>,
  preferredProjectId: String?,
  locationLabel: String,
  runProject: (projectId: String?) -> Unit = {},
): List<CommandPaletteGroup> {
  val pickerProjects: List<Project> = buildSidebarProjectPickerEntries(
    projects = sortProjectsForSidebar(projects, threads),
    preferredProjectId = preferredProjectId,
  )
  val projectItems: List<CommandPaletteItem> = enumerateCommandPaletteItems(
    buildProjectActionItems(
      projects = pickerProjects,
      valuePrefix = "new-thread-in",
      runProject = { project -> runProject(project.id) },
      searchTerms = { listOf(locationLabel) },
      renderDescription = { project -> "$locationLabel · ${project.workspaceRoot}" },
    ),
  )
  // The plugin has no scratch workspace root to match, so the first project is never scratch
  val noProjectIndex = 1
  val noProject = CommandPaletteItem(
    value = NO_PROJECT_VALUE,
    title = "No project",
    searchTerms = listOf("no project", "without project", "none"),
    icon = CommandPaletteIcon.NoProject,
    shortcutCommand = NEW_WITHOUT_PROJECT_COMMAND,
    // Upstream opens the scratch project (useScratchProject.ts:56); the protocol can't yet
    disabled = true,
    run = { runProject(null) },
  )
  val items: List<CommandPaletteItem> =
    projectItems.take(noProjectIndex) + noProject + projectItems.drop(noProjectIndex)
  return listOf(CommandPaletteGroup(value = NEW_THREAD_IN_GROUP, label = "Projects", items))
}

/**
 * Where the arrows land from [from], moving [step] and looping as Base UI's list does, past
 * disabled rows. -1 when nothing is enabled.
 */
fun nextEnabledIndex(items: List<CommandPaletteItem>, from: Int, step: Int): Int {
  if (items.none { !it.disabled }) return -1
  var index: Int = if (from < 0 && step < 0) items.size else from
  do {
    index = (index + step).mod(items.size)
  } while (items[index].disabled)
  return index
}

/**
 * `buildProjectActionItems`, CommandPalette.logic.ts:383. A project's display name is its title.
 */
fun buildProjectActionItems(
  projects: List<Project>,
  valuePrefix: String,
  runProject: (Project) -> Unit = {},
  searchTerms: (Project) -> List<String> = { emptyList() },
  renderDescription: ((Project) -> String)? = null,
  shortcutCommand: String? = null,
): List<CommandPaletteItem> = projects.map { project ->
  CommandPaletteItem(
    value = "$valuePrefix:${project.id}",
    title = project.title,
    description = renderDescription?.invoke(project) ?: project.workspaceRoot,
    searchTerms = listOf(project.title, project.title, project.workspaceRoot) +
      searchTerms(project),
    icon = CommandPaletteIcon.Project,
    projectId = project.id,
    shortcutCommand = shortcutCommand,
    run = { runProject(project) },
  )
}

/**
 * `buildProjectSearchItems`, CommandPaletteProjectItems.tsx:37: projects as root search results,
 * each searchable by its location, as `buildCommandPaletteProjectMetadata` lists it.
 */
fun buildProjectSearchItems(
  projects: List<Project>,
  locationLabel: String,
  runProject: (Project) -> Unit,
): List<CommandPaletteItem> = buildProjectActionItems(
  projects = projects,
  valuePrefix = "project",
  runProject = runProject,
  searchTerms = { project -> listOf(project.title, project.workspaceRoot, locationLabel) },
  renderDescription = { project -> "$locationLabel · ${project.workspaceRoot}" },
)

/**
 * The thread `openProjectFromSearch` (CommandPalette.tsx:834) opens for a project row: the
 * project's latest thread that isn't archived, settled or snoozed. Null means a new thread.
 */
fun latestOpenableThreadForProject(
  threads: List<Thread>,
  projectId: String,
  now: Instant,
): Thread? = getLatestThreadForProject(
  threads.filter { thread -> !thread.settled && !thread.snoozed(now) && !thread.shownUnderParent },
  projectId,
)

/** `enumerateCommandPaletteItems`, CommandPalette.logic.ts:346: the first nine get ⌘1 to ⌘9. */
fun enumerateCommandPaletteItems(items: List<CommandPaletteItem>): List<CommandPaletteItem> =
  items.mapIndexed { index, item ->
    item.copy(shortcutCommand = THREAD_JUMP_KEYBINDING_COMMANDS.getOrNull(index))
  }

private const val SEARCHED_PULL_REQUEST_TITLES: Int = 3

/**
 * `threadSearchPullRequests`, packages/shared/src/threadPullRequests.ts:26: every pull request
 * matches by number and link, only the newest few by title.
 */
fun threadSearchPullRequests(thread: Thread): List<ThreadSearchPullRequest> {
  fun entry(number: Long, repository: String, url: String, title: String?) =
    ThreadSearchPullRequest(number, title, listOf("$repository#$number", url))
  fun ThreadLinkedPullRequest.entry() = entry(number, repository, url, null)
  val branch: List<ThreadSearchPullRequest> = listOfNotNull(thread.branchPullRequest?.entry())
  val links: List<ThreadPullRequestLink>? = thread.pullRequests
  if (!links.isNullOrEmpty()) {
    val newestFirst: List<ThreadPullRequestLink> =
      visibleThreadPullRequests(links).sortedByDescending(::threadPullRequestUpdatedAtMs)
    return branch + newestFirst.mapIndexed { index, link ->
      val title: String? = if (index < SEARCHED_PULL_REQUEST_TITLES) link.snapshot?.title else null
      entry(link.number, link.repository, link.url, title)
    }
  }
  return branch + listOfNotNull(thread.linkedPullRequest?.entry())
}

/** `threadPullRequestUpdatedAtMs`, threadPullRequests.ts:10. */
private fun threadPullRequestUpdatedAtMs(link: ThreadPullRequestLink): Long =
  (link.snapshot?.updatedAt ?: link.linkedAt).toInstantOrNull()?.toEpochMilli() ?: 0

/**
 * `threadSearchSubject`, packages/client-runtime/src/state/threadSearch.ts:258. Pass the
 * environment label only with two or more environments, which the plugin never has.
 */
fun threadSearchSubject(
  thread: Thread,
  projectTitle: String?,
  environmentLabel: String? = null,
): ThreadSearchSubject {
  val activityAt: Long = getThreadSortTimestamp(thread)
  return ThreadSearchSubject(
    id = thread.id,
    title = thread.title,
    branch = thread.branch,
    projectTitle = projectTitle,
    environmentLabel = environmentLabel,
    pullRequests = threadSearchPullRequests(thread),
    activityAt = activityAt.takeIf { it != Long.MIN_VALUE },
  )
}

/**
 * `buildThreadActionItems`, CommandPalette.logic.ts:439: every thread that isn't archived or
 * shown under its parent, in the order given, described by project, `#branch` and "Current
 * thread". The open thread goes last in its group: picking it does nothing.
 */
fun buildThreadActionItems(
  threads: List<Thread>,
  activeThreadId: String?,
  projectById: Map<String, Project>,
  now: Instant,
  runThread: (Thread) -> Unit,
): List<CommandPaletteItem> = threads
  .filter { thread -> thread.archivedAt == null && !thread.shownUnderParent }
  .map { thread ->
    val projectTitle: String? = projectById[thread.projectId]?.title
    val isCurrent: Boolean = thread.id == activeThreadId
    val description: String = listOfNotNull(
      projectTitle,
      thread.branch?.let { "#$it" },
      "Current thread".takeIf { isCurrent },
    ).joinToString(" · ")
    val at: Instant? = (thread.latestUserMessageAt ?: thread.updatedAt).toInstantOrNull()
      ?: thread.createdAt.toInstantOrNull()
    CommandPaletteItem(
      value = "thread:${thread.id}",
      threadId = thread.id,
      title = thread.title,
      description = description,
      searchTerms = listOf(thread.title),
      threadSearch = threadSearchSubject(thread, projectTitle),
      timestamp = at?.let { relativeTime(it, now) },
      icon = CommandPaletteIcon.Thread,
      secondary = isCurrent,
      run = { runThread(thread) },
    )
  }

/**
 * Recent Threads, CommandPalette.tsx:968: used recently, written in or opened, whichever is
 * later. The open thread would always lead, so it's left out.
 */
fun recentThreadItems(
  threadItems: List<CommandPaletteItem>,
  activeThreadId: String?,
): List<CommandPaletteItem> = threadItems
  .filter { it.value != activeThreadId?.let { id -> "thread:$id" } }
  .sortedByDescending { item -> item.threadSearch?.let(::threadRecentUse) ?: 0 }
  .take(RECENT_THREAD_LIMIT)

/** `buildRootGroups`, CommandPalette.logic.ts:811. */
fun buildRootGroups(
  actionItems: List<CommandPaletteItem>,
  recentThreadItems: List<CommandPaletteItem>,
): List<CommandPaletteGroup> = buildList {
  if (actionItems.isNotEmpty()) add(CommandPaletteGroup("actions", "Actions", actionItems))
  if (recentThreadItems.isNotEmpty()) {
    add(CommandPaletteGroup("recent-threads", "Recent Threads", recentThreadItems))
  }
}

/** What the root actions run. The popup backs them with the IDE. */
interface CommandPaletteActions {
  fun newThread(projectId: String)
  fun findInThread(threadId: String)
  fun copy(actionId: String, threadId: String)
  fun restartAgentSession(threadId: String)
  fun addProject()
  fun openSettings()
  fun projectSettings(projectId: String)

  /** The IDE keymap's shortcut for [actionId], if it has one. */
  fun shortcut(actionId: String): String? = null
}

const val FIND_IN_THREAD_ACTION: String = "T3Code.FindInThread"
const val COPY_THREAD_ID_ACTION: String = "T3Code.CopyThreadId"
const val COPY_BRANCH_ACTION: String = "T3Code.CopyBranch"
const val COPY_PATH_ACTION: String = "T3Code.CopyPath"
const val STOP_THREAD_ACTION: String = "T3Code.StopThread"

/**
 * The root's actions, CommandPalette.tsx:1337 to 1846 in upstream's order, only those the plugin
 * backs: new thread in the [contextualProject] and in a picked one, find in the [activeThread]
 * when its tab can ([canFind]), copy it, restart its agent session, add a project, settings and
 * project settings. The copies of a branch and a path aren't upstream's palette; they're the
 * thread's own Copy menu.
 */
fun buildRootActionItems(
  projects: List<Project>,
  contextualProject: Project?,
  activeThread: Thread?,
  canFind: Boolean,
  connection: ConnectionState,
  newThreadInGroups: List<CommandPaletteGroup>,
  actions: CommandPaletteActions,
  now: Instant,
): List<CommandPaletteItem> = buildList {
  fun reasonFor(kind: ThreadActionKind): String? =
    disabledReason(kind, connection, activeThread, now)

  if (projects.isNotEmpty()) {
    if (contextualProject != null) {
      add(
        CommandPaletteItem(
          value = "action:new-thread",
          searchTerms = listOf("new thread", "chat", "create", "draft"),
          title = "New thread in ${contextualProject.title}",
          icon = CommandPaletteIcon.NewThread,
          run = { actions.newThread(contextualProject.id) },
        ),
      )
    }
    add(
      CommandPaletteItem(
        kind = CommandPaletteItemKind.Submenu,
        value = "action:new-thread-in",
        searchTerms = listOf("new thread", "project", "pick", "choose", "select"),
        title = "New thread in...",
        icon = CommandPaletteIcon.NewThread,
        groups = newThreadInGroups,
      ),
    )
  }
  if (activeThread != null && canFind) {
    add(
      CommandPaletteItem(
        value = "find-current-thread",
        title = "Find in current thread",
        searchTerms = listOf("find", "search", "messages", "plans"),
        icon = CommandPaletteIcon.Find,
        shortcutLabel = actions.shortcut(FIND_IN_THREAD_ACTION),
        run = { actions.findInThread(activeThread.id) },
      ),
    )
  }
  if (activeThread != null) {
    val copyReason: String? = reasonFor(ThreadActionKind.Copy)
    fun copyItem(value: String, title: String, terms: List<String>, actionId: String) =
      CommandPaletteItem(
        value = value,
        searchTerms = terms,
        title = title,
        description = copyReason ?: activeThread.title,
        icon = CommandPaletteIcon.Copy,
        disabled = copyReason != null,
        disabledReason = copyReason,
        shortcutLabel = actions.shortcut(actionId),
        run = { actions.copy(actionId, activeThread.id) },
      )
    add(
      copyItem(
        "action:copy-thread-reference",
        "Copy thread",
        listOf("copy", "thread", "thread id", "reference"),
        COPY_THREAD_ID_ACTION,
      ),
    )
    if (activeThread.branch != null) {
      add(
        copyItem(
          "action:copy-thread-branch",
          "Copy thread branch",
          listOf("copy", "branch", "git"),
          COPY_BRANCH_ACTION,
        ),
      )
    }
    add(
      copyItem(
        "action:copy-thread-path",
        "Copy thread path",
        listOf("copy", "path", "worktree", "folder", "directory"),
        COPY_PATH_ACTION,
      ),
    )
    val restartReason: String? = reasonFor(ThreadActionKind.Stop)
    add(
      CommandPaletteItem(
        value = "action:restart-agent-session",
        searchTerms = listOf(
          "restart", "reset", "reload", "agent", "session", "skills", "plugins", "mcp",
        ),
        title = "Restart agent session",
        description = restartReason,
        icon = CommandPaletteIcon.Restart,
        disabled = restartReason != null,
        disabledReason = restartReason,
        shortcutLabel = actions.shortcut(STOP_THREAD_ACTION),
        run = { actions.restartAgentSession(activeThread.id) },
      ),
    )
  }
  add(
    CommandPaletteItem(
      value = "action:add-project",
      searchTerms = listOf(
        "add project", "folder", "directory", "browse", "clone", "remote", "repository", "repo",
        "git", "url", "environment",
      ),
      title = "Add project",
      icon = CommandPaletteIcon.AddProject,
      run = actions::addProject,
    ),
  )
  add(
    CommandPaletteItem(
      value = "action:settings",
      searchTerms = listOf("settings", "preferences", "configuration", "keybindings"),
      title = "Open settings",
      icon = CommandPaletteIcon.Settings,
      run = actions::openSettings,
    ),
  )
  val settingsProject: Project? = contextualProject ?: projects.firstOrNull()
  if (settingsProject != null) {
    add(
      CommandPaletteItem(
        value = "action:project-settings",
        searchTerms = listOf(
          "project", "settings", "name", "icon", "scripts", "model", "workspace", "grouping",
          "checkout", "remove", "t3.json",
        ),
        title = "Project settings",
        description = settingsProject.title,
        icon = CommandPaletteIcon.Folder,
        run = { actions.projectSettings(settingsProject.id) },
      ),
    )
  }
}

/** `rankPaletteItem`: a secondary row doesn't decide where its group sits. */
private fun rankPaletteItem(
  item: CommandPaletteItem,
  normalizedQuery: String,
  now: Long,
  typos: Boolean,
): PaletteSearchMatch? {
  val match: PaletteSearchMatch = scorePaletteItem(item, normalizedQuery, now, typos)
    ?: return null
  if (!item.secondary) return match
  return when (match) {
    is SearchTermsMatch -> match.copy(groupQuality = 0.0)
    is ThreadSearchMatch -> match.copy(groupQuality = 0.0)
  }
}

/**
 * `scorePaletteItem`: the title names the item, search terms are keywords. Ranges index the
 * first term, so they only highlight a title that is that term.
 */
private fun scorePaletteItem(
  item: CommandPaletteItem,
  normalizedQuery: String,
  now: Long,
  typos: Boolean,
): PaletteSearchMatch? {
  if (item.threadSearch != null) {
    return scoreThreadSearch(normalizedQuery, item.threadSearch, now, typos)
  }
  val name: String = item.searchTitle ?: item.title
  val terms: List<String> =
    if (name != item.searchTerms.firstOrNull()) listOf(name) + item.searchTerms
    else item.searchTerms
  val match: SearchTermsMatch = scoreSearchTerms(normalizedQuery, terms, typos) ?: return null
  return if (item.searchTitle == null && item.title == terms[0]) match
  else match.copy(ranges = emptyList())
}

/** `filterCommandPaletteGroups`' `allOptions`: submenu options join the root search. */
data class CommandPaletteAllOptions(
  val rootGroups: List<CommandPaletteGroup>,
  val nestedItems: List<CommandPaletteItem>,
)

/**
 * `filterCommandPaletteGroups`, CommandPalette.logic.ts:575. A `>` query lists only actions.
 * At the root the query also searches the submenus' options ("Suggestions"), [threadSearchItems]
 * ("Threads") and [projectSearchItems] ("Projects"); on equal match classes commands come
 * before threads, so "new" runs "New thread". A submenu with no match falls back to the root
 * search. Upstream's settings search and server message matches aren't ported: the plugin has
 * no settings index and no message rows.
 */
fun filterCommandPaletteGroups(
  activeGroups: List<CommandPaletteGroup>,
  query: String,
  isInSubmenu: Boolean,
  allOptions: CommandPaletteAllOptions? = null,
  projectSearchItems: List<CommandPaletteItem> = emptyList(),
  threadSearchItems: List<CommandPaletteItem> = emptyList(),
  now: Long = System.currentTimeMillis(),
): List<CommandPaletteGroup> {
  if (allOptions != null && isInSubmenu) {
    val scoped: List<CommandPaletteGroup> = filterCommandPaletteGroups(
      activeGroups, query, isInSubmenu = true, allOptions = null,
      projectSearchItems, threadSearchItems, now,
    )
    if (scoped.isNotEmpty() || query.isBlank()) return scoped
    return filterCommandPaletteGroups(
      allOptions.rootGroups, query, isInSubmenu = false, allOptions,
      projectSearchItems, threadSearchItems, now,
    )
  }

  val isActionsFilter: Boolean = query.startsWith(">")
  val searchQuery: String = if (isActionsFilter) query.drop(1) else query
  val normalizedQuery: String = foldSearchQuery(searchQuery)

  if (normalizedQuery.isEmpty()) {
    return if (isActionsFilter) activeGroups.filter { it.value == "actions" } else activeGroups
  }

  val baseGroups: List<CommandPaletteGroup> = when {
    isActionsFilter -> activeGroups.filter { it.value == "actions" }
    !isInSubmenu -> activeGroups.filter { it.value != "recent-threads" }
    else -> activeGroups
  }

  val searchesEverything: Boolean = !isInSubmenu && !isActionsFilter
  // On equal match classes, groups keep this order: threads, what people search for most, right
  // after commands
  val searchableGroups: List<CommandPaletteGroup> = buildList {
    addAll(baseGroups)
    if (!searchesEverything) return@buildList
    if (allOptions != null && allOptions.nestedItems.isNotEmpty()) {
      add(CommandPaletteGroup("nested-search", "Suggestions", allOptions.nestedItems))
    }
    if (threadSearchItems.isNotEmpty()) {
      add(CommandPaletteGroup("threads-search", "Threads", threadSearchItems))
    }
    if (projectSearchItems.isNotEmpty()) {
      add(CommandPaletteGroup("projects-search", "Projects", projectSearchItems))
    }
  }

  val ranked: List<RankedSearchGroup<CommandPaletteGroup, CommandPaletteItem, PaletteSearchMatch>> =
    rankSearchGroups(searchableGroups.map { group -> group to group.items }) { item, typos, _ ->
      rankPaletteItem(item, normalizedQuery, now, typos)
    }
  val threadsMatch: Boolean = ranked.any { it.group.value == "threads-search" }
  return ranked.map { (group, items) ->
    // Secondary items stay below the rest; the sort is stable, so score order holds
    val limit: Int = when {
      group.value == "threads-search" -> PALETTE_THREAD_LIMIT
      group.value == "nested-search" || (searchesEverything && threadsMatch) ->
        PALETTE_SECONDARY_LIMIT

      else -> items.size
    }
    val shown: List<CommandPaletteItem> = items
      .sortedBy { if (it.item.secondary) 1 else 0 }
      .take(limit)
      .map { (item, match) ->
        if (match.ranges.isNotEmpty()) return@map item
        // Built only for the rows shown
        val hint: SearchMatchHint? = match.explain?.invoke()
        if (hint != null) item.copy(matchHint = hint) else item
      }
    CommandPaletteGroup(group.value, group.label, shown)
  }
}

private val SUBMENU_ELLIPSIS: Regex = Regex("(\\.\\.\\.|…)$")

/**
 * `buildNestedSearchItems`, CommandPalette.logic.ts:704: every option inside a submenu as one
 * row, "New thread in t3code". A query that only names the submenu wants the submenu itself.
 */
fun buildNestedSearchItems(
  items: List<CommandPaletteItem>,
  query: String,
): List<CommandPaletteItem> {
  fun nameOf(item: CommandPaletteItem): String = item.searchTitle ?: item.title
  val topLevelNames: Set<String> = items.map(::nameOf).toSet()
  val foldedQuery: String = foldSearchQuery(query)
  return items.flatMap { parent ->
    if (parent.kind != CommandPaletteItemKind.Submenu || parent.searchTitle != null) {
      return@flatMap emptyList()
    }
    val stem: String = parent.title.replace(SUBMENU_ELLIPSIS, "")
    if (foldSearchQuery(stem).startsWith(foldedQuery)) return@flatMap emptyList()
    val prefix: String = if (stem == parent.title) "$stem: " else "${stem.trimEnd()} "
    parent.groups.flatMap { group ->
      group.items.mapNotNull { child ->
        if (child.kind != CommandPaletteItemKind.Action) return@mapNotNull null
        val title = "$prefix${nameOf(child)}"
        if (title in topLevelNames) return@mapNotNull null
        // Only the combined title: child keywords would list every option
        child.copy(title = title, searchTitle = null, searchTerms = listOf(title))
      }
    }
  }
}

private val MARKS: Regex = Regex("\\p{M}")
private val WHITESPACE: Regex = Regex("\\s+")

/** `normalizeSearchText`, apps/web/src/lib/utils.ts: accents off, lowercase, spaces collapsed. */
fun normalizeSearchText(value: String): String =
  Normalizer.normalize(value, Normalizer.Form.NFKD)
    .replace(MARKS, "")
    .lowercase()
    .replace(WHITESPACE, " ")
    .trim()

/**
 * `buildSidebarProjectPickerEntries`, apps/web/src/sidebarProjectGrouping.ts:219, over
 * CommandPalette.tsx's `pickableProjectGroups(projectGroups)`: one entry per logical project
 * group (ProjectGroupingLogic.kt), the group holding [preferredProjectId] first, the rest in
 * order. Each entry is the group's target project titled with the group's label, upstream's
 * `{ ...targetProject, displayName: group.displayName }`.
 */
fun buildSidebarProjectPickerEntries(
  projects: List<Project>,
  preferredProjectId: String?,
): List<Project> {
  val entries: List<Pair<Project, Boolean>> =
    pickableProjectGroups(buildProjectGroups(projects)).mapNotNull { group ->
      val members: List<Project> = group.members.filter(::isPickableProjectMember)
      val isPreferred: Boolean = preferredProjectId != null &&
        preferredProjectId in group.memberProjectIds
      // Upstream falls back to a member in the preferred environment; there's only one here
      val preferredProject: Project? =
        if (preferredProjectId == null) null
        else members.find { it.id == preferredProjectId } ?: members.firstOrNull()
      val targetProject: Project = preferredProject
        ?: members.find { it.id == group.representative.id }
        ?: members.firstOrNull()
        ?: return@mapNotNull null
      targetProject.copy(title = group.label) to isPreferred
    }
  // The current project leads, even ahead of pinned projects
  val preferred: Pair<Project, Boolean> = entries.find { (_, isPreferred) -> isPreferred }
    ?: return entries.map { (project, _) -> project }
  return (listOf(preferred) + entries.filter { it !== preferred }).map { (project, _) -> project }
}

private val TITLE_ORDER: Collator = Collator.getInstance()

/**
 * `sortLogicalProjectsForSidebar`, apps/web/src/components/Sidebar.logic.ts:1278, on the default
 * "updated_at" order (packages/contracts/src/settings.ts:59): the project with the latest
 * non-archived thread activity first, ties by title then id.
 */
fun sortProjectsForSidebar(projects: List<Project>, threads: List<Thread>): List<Project> {
  val threadsByProjectId: Map<String, List<Thread>> = threads
    .filter { it.archivedAt == null }
    .groupBy { it.projectId }
  return projects
    .map { project -> project to getProjectSortTimestamp(project, threadsByProjectId[project.id]) }
    .sortedWith { (left, leftAt), (right, rightAt) ->
      rightAt.compareTo(leftAt).takeIf { it != 0 }
        ?: TITLE_ORDER.compare(left.title, right.title).takeIf { it != 0 }
        ?: left.id.compareTo(right.id)
    }
    .map { (project, _) -> project }
}

/** `getProjectSortTimestamp`, Sidebar.logic.ts:1211, for "updated_at". */
fun getProjectSortTimestamp(project: Project, projectThreads: List<Thread>?): Long {
  if (!projectThreads.isNullOrEmpty()) return projectThreads.maxOf { getThreadSortTimestamp(it) }
  return toSortableTimestamp(project.updatedAt)
    ?: toSortableTimestamp(project.createdAt)
    ?: Long.MIN_VALUE
}

/**
 * `getThreadSortTimestamp`, packages/client-runtime/src/state/threadSort.ts:104, for
 * "updated_at": the latest user message, else last update, else creation. The shell row has no
 * messages to scan.
 */
fun getThreadSortTimestamp(thread: Thread): Long =
  toSortableTimestamp(thread.latestUserMessageAt)
    ?: toSortableTimestamp(thread.updatedAt)
    ?: toSortableTimestamp(thread.createdAt)
    ?: Long.MIN_VALUE

/** `toSortableTimestamp`, threadSort.ts:17. */
fun toSortableTimestamp(iso: String?): Long? = iso?.toInstantOrNull()?.toEpochMilli()

/** Upstream's `KeybindingShortcut`. [modKey] is ⌘ on macOS and Ctrl elsewhere. */
data class KeybindingShortcut(
  val key: String,
  val metaKey: Boolean = false,
  val ctrlKey: Boolean = false,
  val altKey: Boolean = false,
  val shiftKey: Boolean = false,
  val modKey: Boolean = false,
)

/**
 * The defaults the palette shows, from packages/shared/src/keybindings.ts: `mod+alt+n` (174) and
 * `mod+1` to `mod+9` (193). Upstream lets users rebind these; the plugin doesn't.
 */
val DEFAULT_KEYBINDINGS: Map<String, KeybindingShortcut> =
  THREAD_JUMP_KEYBINDING_COMMANDS.mapIndexed { index, command ->
    command to KeybindingShortcut(key = "${index + 1}", modKey = true)
  }.toMap() +
    (NEW_WITHOUT_PROJECT_COMMAND to KeybindingShortcut(key = "n", modKey = true, altKey = true))

/**
 * Which of [DEFAULT_KEYBINDINGS] a key press is, upstream's `resolveShortcutCommand` without
 * `when` clauses. [key] is lowercase, as a browser's `event.key` compares.
 */
fun resolveShortcutCommand(
  key: String,
  meta: Boolean,
  ctrl: Boolean,
  alt: Boolean,
  shift: Boolean,
  isMac: Boolean,
): String? = DEFAULT_KEYBINDINGS.entries.firstOrNull { (_, shortcut) ->
  val wantsMeta: Boolean = shortcut.metaKey || (shortcut.modKey && isMac)
  val wantsCtrl: Boolean = shortcut.ctrlKey || (shortcut.modKey && !isMac)
  shortcut.key == key && wantsMeta == meta && wantsCtrl == ctrl &&
    shortcut.altKey == alt && shortcut.shiftKey == shift
}?.key

/** `formatShortcutKeyLabel`, apps/web/src/keybindings.ts:188. */
fun formatShortcutKeyLabel(key: String): String = when {
  key == " " -> "Space"
  key.length == 1 -> key.uppercase()
  key == "escape" -> "Esc"
  key == "arrowup" -> "Up"
  key == "arrowdown" -> "Down"
  key == "arrowleft" -> "Left"
  key == "arrowright" -> "Right"
  else -> key.take(1).uppercase() + key.drop(1)
}

/** `formatShortcutLabel`, keybindings.ts:199: "⌥⌘N" on macOS, "Ctrl+Alt+N" elsewhere. */
fun formatShortcutLabel(shortcut: KeybindingShortcut, isMac: Boolean): String {
  val keyLabel: String = formatShortcutKeyLabel(shortcut.key)
  val showMeta: Boolean = shortcut.metaKey || (shortcut.modKey && isMac)
  val showCtrl: Boolean = shortcut.ctrlKey || (shortcut.modKey && !isMac)
  val showAlt: Boolean = shortcut.altKey
  val showShift: Boolean = shortcut.shiftKey

  if (isMac) {
    return buildString {
      if (showCtrl) append("⌃")
      if (showAlt) append("⌥")
      if (showShift) append("⇧")
      if (showMeta) append("⌘")
      append(keyLabel)
    }
  }

  return listOfNotNull(
    "Ctrl".takeIf { showCtrl },
    "Alt".takeIf { showAlt },
    "Shift".takeIf { showShift },
    "Meta".takeIf { showMeta },
    keyLabel,
  ).joinToString("+")
}

/** `shortcutLabelForCommand`, keybindings.ts:226, against [DEFAULT_KEYBINDINGS]. */
fun shortcutLabelForCommand(command: String?, isMac: Boolean): String? {
  if (command == null) return null
  val shortcut: KeybindingShortcut = DEFAULT_KEYBINDINGS[command] ?: return null
  return formatShortcutLabel(shortcut, isMac)
}
