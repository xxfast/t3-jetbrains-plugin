package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.Project
import io.github.xxfast.t3code.protocol.generated.RepositoryIdentity
import io.github.xxfast.t3code.protocol.generated.RepositoryIdentityLocator
import io.github.xxfast.t3code.protocol.generated.RepositoryOrigin
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

// Ports of packages/client-runtime/src/state/projectGrouping.test.ts. Upstream's second
// environment becomes a second path on the one server, and its duplicate ids get their own.
class ProjectGroupingLogicTest {
  @Test
  fun `clones of one repository are one group with every clone a member`() {
    val projects: List<Project> = listOf(
      project("t3code", "/work/t3code"),
      project("t3code-2", "/work/t3code-2"),
      project("t3code-3", "/work/t3code-3"),
    )
    for (mode in listOf(GROUPING_REPOSITORY, GROUPING_REPOSITORY_PATH)) {
      val groups: List<ProjectGroup> = buildProjectGroups(projects, ProjectGroupingSettings(mode))
      assertEquals(1, groups.size, mode)
      assertEquals(listOf("t3code", "t3code-2", "t3code-3"), groups.single().members.map { it.id })
      assertEquals(3, groups.single().memberProjectIds.size)
    }
  }

  @Test
  fun `separate keeps every clone on its own`() {
    val projects: List<Project> =
      listOf(project("t3code", "/work/t3code"), project("t3code-2", "/work/t3code-2"))
    val groups: List<ProjectGroup> =
      buildProjectGroups(projects, ProjectGroupingSettings(GROUPING_SEPARATE))
    assertEquals(listOf("local:/work/t3code", "local:/work/t3code-2"), groups.map { it.key })
  }

  @Test
  fun `origin wins over the canonical key, so a fork stays apart and is labelled by its remote`() {
    val forkIdentity: RepositoryIdentity = IDENTITY.copy(
      origin = RepositoryOrigin(
        canonicalKey = "github.com/julius/t3code-fork",
        displayName = "julius/t3code-fork",
      ),
    )
    val projects: List<Project> = listOf(
      project("t3code", "/work/t3code"),
      project("fork", "/work/t3code-fork", identity = forkIdentity),
      project("fork-2", "/work/t3code-fork-2", identity = forkIdentity),
    )
    val groups: List<ProjectGroup> = buildProjectGroups(projects)
    assertEquals(
      listOf("github.com/t3tools/t3code", "github.com/julius/t3code-fork"),
      groups.map { it.key },
    )
    assertEquals(listOf("fork", "fork-2"), groups[1].members.map { it.id })
    assertEquals("julius/t3code-fork", groups[1].label)
  }

  @Test
  fun `no repository identity falls back to the physical key`() {
    val projects: List<Project> = listOf(
      project("a", "/work/a/", identity = null),
      project("b", "/work/b", identity = null),
    )
    val groups: List<ProjectGroup> = buildProjectGroups(projects)
    assertEquals(listOf("local:/work/a", "local:/work/b"), groups.map { it.key })
    assertEquals(listOf("a", "b"), groups.map { it.label })
  }

  @Test
  fun `repository_path splits a repository by the folder inside it`() {
    val local: RepositoryIdentity = IDENTITY.copy(rootPath = "/work/t3code")
    val projects: List<Project> = listOf(
      project(
        "design", "/work/t3code/design", title = "Design docs", custom = true, identity = local,
      ),
      project(
        "design-laptop", "/laptop/t3code/design",
        identity = IDENTITY.copy(
          rootPath = "/laptop/t3code",
          name = "T3CODE",
          displayName = "t3 code",
        ),
      ),
      project("t3code", "/work/t3code", identity = local),
    )
    val groups: List<ProjectGroup> =
      buildProjectGroups(projects, ProjectGroupingSettings(GROUPING_REPOSITORY_PATH))
    assertEquals(
      listOf("github.com/t3tools/t3code::design", "github.com/t3tools/t3code"),
      groups.map { it.key },
    )
    assertEquals(listOf("Design docs", "t3code"), groups.map { it.label })
  }

  @Test
  fun `a shared display name labels the group over folder titles`() {
    val projects: List<Project> = listOf(
      project("t3code", "/work/t3code", title = "t3code"),
      project("t3code-2", "/work/t3code-2", title = "t3code"),
    )
    assertEquals("T3 Code", buildProjectGroups(projects).single().label)
  }

  @Test
  fun `a custom title labels the group even when it matches the repository name`() {
    val projects: List<Project> = listOf(
      project("t3code", "/work/t3code", title = "t3code", custom = true),
      project("t3code-2", "/work/t3code-2", title = "t3code", custom = true),
    )
    assertEquals("t3code", buildProjectGroups(projects).single().label)
  }

  @Test
  fun `clones that disagree on casing are labelled by the representative's repository`() {
    val projects: List<Project> = listOf(
      project("design-study", "/work/NewCo/reference/design-study"),
      project("NewCo", "/work/NewCo"),
      project(
        "NewCo-laptop", "/laptop/NewCo",
        identity = IDENTITY.copy(name = "T3CODE", displayName = "t3 code"),
      ),
    )
    val groups: List<ProjectGroup> = buildProjectGroups(projects)
    assertEquals(1, groups.size)
    assertEquals("T3 Code", groups.single().label)
  }

  @Test
  fun `stale registrations at one path dedupe to the freshest`() {
    val projects: List<Project> = listOf(
      project("stale", "/work/t3code", identity = null, updatedAt = "2026-07-01T00:00:00.000Z"),
      project("fresh", "/work/t3code/", updatedAt = "2026-07-02T00:00:00.000Z"),
    )
    val group: ProjectGroup = buildProjectGroups(projects).single()
    assertEquals(1, group.members.size)
    assertEquals("fresh", group.representative.id)
    assertEquals(listOf("stale", "fresh"), group.memberProjectIds)
  }

  @Test
  fun `the freshest winner's identity decides when duplicates disagree`() {
    val stale: RepositoryIdentity = IDENTITY.copy(
      canonicalKey = "github.com/t3tools/old-repository",
      name = "old-repository",
      displayName = "Old Repository",
    )
    val projects: List<Project> = listOf(
      project("stale", "/work/t3code", identity = stale, updatedAt = "2026-07-01T00:00:00.000Z"),
      project("fresh", "/work/t3code/", updatedAt = "2026-07-02T00:00:00.000Z"),
      project("sibling", "/work/t3code-2"),
    )
    val groups: List<ProjectGroup> = buildProjectGroups(projects)
    assertEquals(1, groups.size)
    assertEquals(listOf("fresh", "sibling"), groups.single().members.map { it.id })
  }

  @Test
  fun `a winner without identity borrows the freshest duplicate's`() {
    val stale: RepositoryIdentity = IDENTITY.copy(
      canonicalKey = "github.com/t3tools/old-repository",
      name = "old-repository",
      displayName = "Old Repository",
    )
    val projects: List<Project> = listOf(
      project("stale", "/work/t3code", identity = stale, updatedAt = "2026-07-01T00:00:00.000Z"),
      project("fresh", "/work/t3code/", updatedAt = "2026-07-02T00:00:00.000Z"),
      project("winner", "/work/t3code", identity = null, updatedAt = "2026-07-03T00:00:00.000Z"),
      project("sibling", "/work/t3code-2"),
    )
    val groups: List<ProjectGroup> = buildProjectGroups(projects)
    assertEquals(1, groups.size)
    assertEquals(listOf("winner", "sibling"), groups.single().members.map { it.id })
  }

  @Test
  fun `a group stays visible while its checkouts disagree on pins and archives`() {
    val at = "2026-07-02T00:00:00.000Z"
    val partial: ProjectGroup = buildProjectGroups(
      listOf(
        project("local", "/work/t3code").copy(pinnedAt = at, archivedAt = at),
        project("laptop", "/laptop/t3code"),
      ),
    ).single()
    assertTrue(partial.pinned)
    assertFalse(partial.archived)
    val gone: ProjectGroup = buildProjectGroups(
      listOf(
        project("local", "/work/t3code").copy(archivedAt = at),
        project("laptop", "/laptop/t3code").copy(archivedAt = at),
      ),
    ).single()
    assertTrue(gone.archived)
  }

  @Test
  fun `pickable groups are pinned first with archived ones left out`() {
    val base: ProjectGroup = buildProjectGroups(listOf(project("a", "/a"))).single()
    val pickable: List<ProjectGroup> = pickableProjectGroups(
      listOf(
        base.copy(key = "a", pinned = false, archived = false),
        base.copy(key = "b", pinned = true, archived = true),
        base.copy(key = "c", pinned = true, archived = false),
        base.copy(key = "d", pinned = false, archived = true),
      ),
    )
    assertEquals(listOf("c", "a"), pickable.map { it.key })
  }

  @Test
  fun `the Sidebar picker offers a group once and scopes to every member`() {
    val desktop: Project = project("desktop", "/work/t3code", title = "t3code")
    val laptop: Project = project("laptop", "/laptop/t3code", title = "t3code (laptop)")
    val other: Project = project("other", "/work/other", title = "Other", identity = null)
    val projects: List<Project> = listOf(desktop, other, laptop)
    val all: FilterChoices = filterChoices(projects, ProjectFilter.All)
    assertEquals(listOf(ALL_PROJECTS, "T3 Code", "Other"), all.entries.map { it.label })
    val group: FilterChoice = all.entries[1]
    assertEquals(desktop, group.project)
    assertEquals(ProjectFilter.Only(setOf("desktop", "laptop")), group.picks)
    assertEquals(ProjectFilter.Only(setOf("desktop", "laptop")), group.toggles)
    // Every member in the filter badges the group; the trigger shows it once
    val scoped: FilterChoices = filterChoices(projects, group.picks)
    assertEquals(listOf("T3 Code"), scoped.entries.filter { it.selected }.map { it.label })
    assertEquals(listOf("desktop"), scoped.scoped.map { it.id })
    assertEquals("$FILTER_BY_PROJECT: T3 Code", scoped.tooltip)
    assertEquals(ProjectFilter.All, scoped.entries[1].toggles, "Toggling the group out")
    // One member scoped lists the group but doesn't badge it
    val partial: FilterChoices = filterChoices(projects, ProjectFilter.Only(setOf("laptop")))
    assertEquals(emptyList(), partial.entries.filter { it.selected }.map { it.label })
    assertEquals(listOf("desktop"), partial.scoped.map { it.id })
    val widened: ProjectFilter = partial.entries[1].toggles
    assertEquals(ProjectFilter.Only(setOf("desktop", "laptop")), widened)
    // A window with either checkout open puts the group first
    val open: FilterChoices = filterChoices(projects, ProjectFilter.All, setOf("laptop"))
    assertEquals(listOf(ALL_PROJECTS, "T3 Code", "Other"), open.entries.map { it.label })
    assertEquals(2, open.divider)
  }

  @Test
  fun `new thread in lists a group once, its preferred checkout as the target`() {
    val desktop: Project = project("desktop", "/work/t3code", title = "t3code")
    val other: Project = project("other", "/work/other", title = "Other", identity = null)
    val laptop: Project = project("laptop", "/laptop/t3code", title = "t3code (laptop)")
    val projects: List<Project> = listOf(desktop, other, laptop)
    val plain: List<Project> = buildSidebarProjectPickerEntries(projects, null)
    assertEquals(listOf("desktop", "other"), plain.map { it.id })
    assertEquals(listOf("T3 Code", "Other"), plain.map { it.title })
    val preferred: List<Project> = buildSidebarProjectPickerEntries(projects, "laptop")
    assertEquals(listOf("laptop", "other"), preferred.map { it.id })
    val archived: List<Project> = buildSidebarProjectPickerEntries(
      listOf(desktop.copy(archivedAt = "2026-07-02T00:00:00.000Z"), other),
      null,
    )
    assertEquals(listOf("other"), archived.map { it.id })
  }

  @Test
  fun `a relative path needs the project inside the repository's root`() {
    val identity: RepositoryIdentity = IDENTITY.copy(rootPath = "/work/t3code/")
    val rooted: RepositoryIdentity = IDENTITY.copy(rootPath = "/work/t3code/")
    fun relative(root: String, identity: RepositoryIdentity = rooted): String? =
      deriveRepositoryRelativeProjectPath(project("p", root, identity = identity))
    assertEquals("", relative("/work/t3code"))
    assertEquals("apps/web", relative("/work/t3code/apps/web"))
    assertNull(relative("/elsewhere"))
    assertNull(relative("/work/t3code", identity = IDENTITY), "No root path")
    val reserved: Project =
      project("x", "/x", identity = IDENTITY.copy(canonicalKey = "\u0000no-project"))
    assertNull(deriveRepositoryScopedKey(reserved, GROUPING_REPOSITORY))
  }
}

private val IDENTITY: RepositoryIdentity = RepositoryIdentity(
  canonicalKey = "github.com/t3tools/t3code",
  locator = RepositoryIdentityLocator(
    source = "git-remote",
    remoteName = "upstream",
    remoteUrl = "https://github.com/t3tools/t3code.git",
  ),
  provider = "github",
  owner = "t3tools",
  name = "t3code",
  displayName = "T3 Code",
)

/** Upstream's `makeProject`: titled by its id, in the t3code repository unless told otherwise. */
private fun project(
  id: String,
  workspaceRoot: String,
  title: String = id,
  custom: Boolean? = null,
  identity: RepositoryIdentity? = IDENTITY,
  updatedAt: String = "2026-07-01T00:00:00.000Z",
): Project = Project(
  id = id,
  title = title,
  hasCustomTitle = custom,
  workspaceRoot = workspaceRoot,
  repositoryIdentity = identity,
  defaultModelSelection = null,
  scripts = emptyList(),
  createdAt = "2026-07-01T00:00:00.000Z",
  updatedAt = updatedAt,
)
