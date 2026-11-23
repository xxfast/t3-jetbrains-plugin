package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.ArchivedShellSnapshot
import io.github.xxfast.t3code.protocol.Project
import io.github.xxfast.t3code.protocol.Thread
import io.github.xxfast.t3code.protocol.generated.RepositoryIdentity
import io.github.xxfast.t3code.protocol.generated.RepositoryIdentityLocator
import java.time.Instant
import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

class ArchivedThreadsLogicTest {
  @Test
  fun `threads sort by archive time newest first, then creation, then id`() {
    val snapshot: ArchivedShellSnapshot = snapshot(
      projects = listOf(DESKTOP),
      threads = listOf(
        archived("old", DESKTOP, archivedAt = "2026-10-01T00:00:00.000Z"),
        archived("new", DESKTOP, archivedAt = "2026-10-20T00:00:00.000Z"),
        archived("a", DESKTOP, archivedAt = "2026-10-10T00:00:00.000Z"),
        archived("b", DESKTOP, archivedAt = "2026-10-10T00:00:00.000Z"),
        // No archive time: its creation stands in
        archived("unstamped", DESKTOP, archivedAt = null, createdAt = "2026-10-15T00:00:00.000Z"),
      ),
    )
    val group: ArchivedThreadGroup = archivedThreadGroups(snapshot, emptyList(), "", NOW).single()
    assertEquals(listOf("new", "unstamped", "b", "a", "old"), group.threads.map { it.thread.id })
  }

  @Test
  fun `projects keep the snapshot's order and ones without archives are left out`() {
    val snapshot: ArchivedShellSnapshot = snapshot(
      projects = listOf(ROUTER, EMPTY, DESKTOP),
      threads = listOf(
        archived("k", DESKTOP),
        archived("r", ROUTER),
        archived("orphan", project("gone", "Gone", "/gone")),
      ),
    )
    val groups: List<ArchivedThreadGroup> = archivedThreadGroups(snapshot, emptyList(), "", NOW)
    assertEquals(listOf("Decompose-Router", "KStore"), groups.map { it.title })
    val ids: List<List<String>> = groups.map { group -> group.threads.map { it.thread.id } }
    assertEquals(listOf(listOf("r"), listOf("k")), ids)
  }

  @Test
  fun `two checkouts of one repository share a section titled by the group`() {
    val snapshot: ArchivedShellSnapshot = snapshot(
      projects = listOf(DESKTOP, LAPTOP),
      threads = listOf(
        archived("desk", DESKTOP, archivedAt = "2026-10-01T00:00:00.000Z"),
        archived("lap", LAPTOP, archivedAt = "2026-10-05T00:00:00.000Z"),
      ),
    )
    val groups: List<ArchivedThreadGroup> =
      archivedThreadGroups(snapshot, listOf(DESKTOP, ROUTER), "", NOW)
    val group: ArchivedThreadGroup = groups.single()
    assertEquals("xxfast/KStore", group.title)
    assertEquals("github.com/xxfast/kstore", group.key)
    assertEquals(DESKTOP, group.project)
    assertEquals(listOf("lap", "desk"), group.threads.map { it.thread.id })
  }

  @Test
  fun `a search keeps the threads whose title matches, ignoring case and accents`() {
    val snapshot: ArchivedShellSnapshot = snapshot(
      projects = listOf(DESKTOP, ROUTER),
      threads = listOf(
        archived("k", DESKTOP, title = "Café codec spike"),
        archived("r", ROUTER, title = "Release notes"),
      ),
    )
    val matched: List<ArchivedThreadGroup> =
      archivedThreadGroups(snapshot, emptyList(), " CAFE ", NOW)
    assertEquals(listOf("k"), matched.flatMap { g -> g.threads.map { it.thread.id } })
    assertEquals(emptyList(), archivedThreadGroups(snapshot, emptyList(), "zzz", NOW))
  }

  @Test
  fun `the description says when it was archived and created`() {
    val thread: Thread = archived(
      "t", DESKTOP,
      archivedAt = "2026-10-20T09:00:00.000Z",
      createdAt = "2026-10-17T12:00:00.000Z",
    )
    assertEquals("Archived 3h ago · Created 3d ago", archivedThreadDescription(thread, NOW))
    val fresh: Thread = thread.copy(archivedAt = "2026-10-20T11:59:30.000Z")
    assertEquals("Archived just now · Created 3d ago", archivedThreadDescription(fresh, NOW))
  }
}

private val NOW: Instant = Instant.parse("2026-10-20T12:00:00Z")

private val KSTORE: RepositoryIdentity = RepositoryIdentity(
  canonicalKey = "github.com/xxfast/kstore",
  locator = RepositoryIdentityLocator(
    source = "git-remote",
    remoteName = "origin",
    remoteUrl = "git@github.com:xxfast/KStore.git",
  ),
  displayName = "xxfast/KStore",
  name = "KStore",
)

private val DESKTOP: Project = project("kstore", "KStore", "/desktop/KStore", KSTORE)
private val LAPTOP: Project = project("kstore-laptop", "KStore (laptop)", "/laptop/kstore", KSTORE)
private val ROUTER: Project = project("router", "Decompose-Router", "/desktop/Decompose-Router")
private val EMPTY: Project = project("empty", "Empty", "/desktop/Empty")

private fun project(
  id: String,
  title: String,
  root: String,
  identity: RepositoryIdentity? = null,
): Project = Project(
  id = id,
  title = title,
  workspaceRoot = root,
  repositoryIdentity = identity,
  defaultModelSelection = null,
  scripts = emptyList(),
  createdAt = "2026-07-01T00:00:00.000Z",
  updatedAt = "2026-07-01T00:00:00.000Z",
)

private fun archived(
  id: String,
  project: Project,
  title: String = id,
  archivedAt: String? = "2026-10-10T00:00:00.000Z",
  createdAt: String = "2026-10-01T00:00:00.000Z",
): Thread = BASE_THREAD.copy(
  id = id,
  projectId = project.id,
  title = title,
  archivedAt = archivedAt,
  createdAt = createdAt,
)

private fun snapshot(projects: List<Project>, threads: List<Thread>): ArchivedShellSnapshot =
  ArchivedShellSnapshot(
    schemaVersion = 2,
    snapshotSequence = 1,
    projects = projects,
    threads = threads,
  )
