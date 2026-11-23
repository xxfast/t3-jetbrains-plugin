package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.ArchivedShellSnapshot
import io.github.xxfast.t3code.protocol.Project
import io.github.xxfast.t3code.protocol.Thread
import java.time.Instant

/** One archived thread: the row and its "Archived 3d ago · Created 5d ago" line. */
data class ArchivedThreadRow(val thread: Thread, val description: String)

/** A project's section in the Archived tab: [title] over its [threads], newest archive first. */
data class ArchivedThreadGroup(
  val key: String,
  val project: Project,
  val title: String,
  val threads: List<ArchivedThreadRow>,
)

/**
 * The Archived tab's sections, upstream's `archivedGroups` in
 * apps/web/src/components/settings/ArchivedThreadsPanel.tsx: the snapshot's projects in order,
 * each with its archived threads, projects without any left out, threads whose project isn't in
 * the snapshot dropped. Two projects in one logical group (`buildProjectGroups` over the live
 * [projects] and the snapshot's) share a section titled with the group's label.
 *
 * Upstream merges by logical group only across environments (`hasMultipleEnvironments`). The
 * plugin has one server until #20, where another machine's checkout is another project on it,
 * so it always merges. A [query] keeps the threads whose title matches, the Sidebar picker's
 * fold (ours, upstream's panel has no search).
 */
fun archivedThreadGroups(
  snapshot: ArchivedShellSnapshot,
  projects: List<Project>,
  query: String,
  now: Instant,
): List<ArchivedThreadGroup> {
  val archivedProjects: List<Project> = snapshot.projects.distinctBy { it.id }
  val projectGroups: List<ProjectGroup> =
    buildProjectGroups((projects + archivedProjects).distinctBy { it.id })
  val logicalGroupsByProjectId: Map<String, ProjectGroup> = projectGroups
    .flatMap { group -> group.memberProjectIds.map { id -> id to group } }
    .toMap()
  val searching: Boolean = query.isNotBlank()
  val groups: LinkedHashMap<String, ArchivedThreadGroup> = LinkedHashMap()
  for (project in archivedProjects) {
    val projectThreads: List<Thread> = snapshot.threads.filter { thread ->
      thread.projectId == project.id && (!searching || projectScopeMatches(thread.title, query))
    }
    if (projectThreads.isEmpty()) continue
    val logicalGroup: ProjectGroup? = logicalGroupsByProjectId[project.id]
    val groupKey: String = logicalGroup?.key ?: "$LOCAL_ENVIRONMENT_ID:${project.id}"
    val rows: List<ArchivedThreadRow> = projectThreads.map { thread ->
      ArchivedThreadRow(thread, archivedThreadDescription(thread, now))
    }
    val existing: ArchivedThreadGroup? = groups[groupKey]
    groups[groupKey] = existing?.copy(threads = existing.threads + rows)
      ?: ArchivedThreadGroup(groupKey, project, logicalGroup?.label ?: project.title, rows)
  }
  return groups.values.map { group -> group.copy(threads = sortArchivedThreads(group.threads)) }
}

/**
 * The panel's thread order: `archivedAt ?? createdAt` newest first, then id descending. Upstream
 * compares with `localeCompare`; ISO timestamps and ids sort the same by code unit.
 */
fun sortArchivedThreads(rows: List<ArchivedThreadRow>): List<ArchivedThreadRow> =
  rows.sortedWith { left, right ->
    val leftKey: String = left.thread.archivedAt ?: left.thread.createdAt
    val rightKey: String = right.thread.archivedAt ?: right.thread.createdAt
    rightKey.compareTo(leftKey).takeIf { it != 0 } ?: right.thread.id.compareTo(left.thread.id)
  }

/** "Archived <relative> · Created <relative>", the panel's row description. */
fun archivedThreadDescription(thread: Thread, now: Instant): String {
  val archived: String = agoLabel(thread.archivedAt ?: thread.createdAt, now)
  return "Archived $archived · Created ${agoLabel(thread.createdAt, now)}"
}

/** `RelativeTime`'s label: "just now", "5m ago", "3d ago". */
private fun agoLabel(iso: String, now: Instant): String {
  val at: Instant = iso.toInstantOrNull() ?: return iso
  val relative: String = relativeTime(at, now)
  return if (relative == "just now") relative else "$relative ago"
}
