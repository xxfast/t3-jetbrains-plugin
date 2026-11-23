package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.Project
import io.github.xxfast.t3code.protocol.generated.RepositoryIdentity

// Logical project groups: the same repository checked out in several places reads as one
// project. A one-to-one port of packages/client-runtime/src/state/projectGrouping.ts at the pinned
// tag, plus the two `RepositoryIdentity` helpers from packages/contracts/src/environment.ts.
//
// Upstream keys a project by `environmentId` and its workspace root. The plugin talks to one
// server, so every project is in [LOCAL_ENVIRONMENT_ID] until more than one (#20). The shell's
// projects have no `isScratch`, so scratch grouping (`groupScratchProjects`) isn't ported.

/** The one environment the plugin has until it pairs with more than one server (#20). */
const val LOCAL_ENVIRONMENT_ID: String = "local"

/** `SidebarProjectGroupingMode`, packages/contracts/src/settings.ts: the default. */
const val GROUPING_REPOSITORY: String = "repository"

/** Repository plus the folder inside it, for monorepos with several projects. */
const val GROUPING_REPOSITORY_PATH: String = "repository_path"

/** Every checkout on its own. */
const val GROUPING_SEPARATE: String = "separate"

/**
 * `ProjectGroupingSettings`. Upstream also has `sidebarProjectGroupingOverrides`, a mode per
 * physical project from the project's context menu; the plugin has no settings for it yet, so
 * every project uses [mode].
 */
data class ProjectGroupingSettings(val mode: String = GROUPING_REPOSITORY)

/**
 * `ProjectGroup`. [members] are the winners, one project per physical key; [memberProjectIds]
 * is every project in the group, duplicates at the same path included (`memberProjectRefs`).
 */
data class ProjectGroup(
  val key: String,
  val label: String,
  val representative: Project,
  val members: List<Project>,
  val memberProjectIds: List<String>,
  val pinned: Boolean,
  val archived: Boolean,
)

/** `repositoryGroupingKeyOf`, packages/contracts/src/environment.ts:260. */
fun repositoryGroupingKeyOf(identity: RepositoryIdentity): String =
  identity.origin?.canonicalKey ?: identity.canonicalKey

/** `repositoryGroupingDisplayNameOf`, packages/contracts/src/environment.ts:264. */
fun repositoryGroupingDisplayNameOf(identity: RepositoryIdentity): String? {
  val origin = identity.origin ?: return identity.displayName
  return origin.displayName ?: origin.canonicalKey
}

/** `uniqueNonEmptyValues`: trimmed, blanks dropped, first occurrence kept. */
fun uniqueNonEmptyValues(values: List<String?>): List<String> =
  values.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.distinct()

/**
 * `deriveRepositoryRelativeProjectPath`: the project's folder inside its repository, `""` at the
 * root, `null` when it isn't inside the repository's root or there's no root.
 */
fun deriveRepositoryRelativeProjectPath(project: Project): String? {
  val rootPath: String = project.repositoryIdentity?.rootPath?.trim()
    ?.takeIf(String::isNotEmpty) ?: return null
  val projectPath: String = normalizeProjectPathForComparison(project.workspaceRoot)
  val normalizedRootPath: String = normalizeProjectPathForComparison(rootPath)
  if (projectPath.isEmpty() || normalizedRootPath.isEmpty()) return null
  if (projectPath == normalizedRootPath) return ""
  val separator: String = if ("\\" in normalizedRootPath) "\\" else "/"
  val rootPrefix = "$normalizedRootPath$separator"
  if (!projectPath.startsWith(rootPrefix)) return null
  return projectPath.substring(rootPrefix.length).replace("\\", "/")
}

/** `derivePhysicalProjectKeyFromPath`. */
fun derivePhysicalProjectKeyFromPath(environmentId: String, cwd: String): String =
  "$environmentId:${normalizeProjectPathForComparison(cwd)}"

/** `derivePhysicalProjectKey`: one checkout on one machine. */
fun derivePhysicalProjectKey(project: Project): String =
  derivePhysicalProjectKeyFromPath(LOCAL_ENVIRONMENT_ID, project.workspaceRoot)

/** `resolveProjectGroupingMode`, without the per-project overrides. */
private fun resolveProjectGroupingMode(settings: ProjectGroupingSettings): String = settings.mode

/** `deriveRepositoryScopedKey`: the repository key, plus the subfolder for `repository_path`. */
fun deriveRepositoryScopedKey(project: Project, groupingMode: String): String? {
  val canonicalKey: String? = project.repositoryIdentity?.let(::repositoryGroupingKeyOf)
  // A NUL reserves the scratch key namespace outside valid repository identities
  if (canonicalKey.isNullOrEmpty() || '\u0000' in canonicalKey) return null
  if (groupingMode == GROUPING_REPOSITORY) return canonicalKey
  val relativeProjectPath: String = deriveRepositoryRelativeProjectPath(project)
    ?: return canonicalKey
  return if (relativeProjectPath.isEmpty()) canonicalKey else "$canonicalKey::$relativeProjectPath"
}

/**
 * `deriveLogicalProjectKey`: the group a project lands in. Upstream's last fallback,
 * `scopedProjectKey`, is unreachable since the physical key is never null, so it isn't ported.
 */
fun deriveLogicalProjectKey(project: Project, groupingMode: String = GROUPING_REPOSITORY): String {
  if (groupingMode == GROUPING_SEPARATE) return derivePhysicalProjectKey(project)
  return deriveRepositoryScopedKey(project, groupingMode) ?: derivePhysicalProjectKey(project)
}

/** `deriveLogicalProjectKeyFromSettings`. */
fun deriveLogicalProjectKeyFromSettings(
  project: Project,
  settings: ProjectGroupingSettings,
): String = deriveLogicalProjectKey(project, resolveProjectGroupingMode(settings))

/**
 * `deriveProjectGroupLabel`: one title everyone shares wins when it's custom or isn't just the
 * repository's name, then a shared display name, then a shared repository name, then the
 * repository's name for a whole-repository group, else the representative's title.
 */
fun deriveProjectGroupLabel(
  groupKey: String,
  representative: Project,
  members: List<Project>,
): String {
  val sharedTitles: List<String> = uniqueNonEmptyValues(members.map { it.title })
  val sharedDisplayNames: List<String> = uniqueNonEmptyValues(
    members.map { member -> member.repositoryIdentity?.let(::repositoryGroupingDisplayNameOf) },
  )
  val sharedRepositoryNames: List<String> =
    uniqueNonEmptyValues(members.map { it.repositoryIdentity?.name })
  val sharedTitle: String? = sharedTitles.firstOrNull()
  if (
    sharedTitles.size == 1 && sharedTitle != null &&
    (
      members.any { it.hasCustomTitle == true } ||
        (sharedTitle !in sharedDisplayNames && sharedTitle !in sharedRepositoryNames)
      )
  ) {
    return sharedTitle
  }
  if (sharedDisplayNames.size == 1) return sharedDisplayNames.single()
  if (sharedRepositoryNames.size == 1) return sharedRepositoryNames.single()
  // A whole-repository group is named for the repository, not one member's folder: clones can
  // disagree on its casing. A subfolder group keeps its own title.
  val identity: RepositoryIdentity? = representative.repositoryIdentity
  if (identity != null && groupKey == repositoryGroupingKeyOf(identity)) {
    return repositoryGroupingDisplayNameOf(identity) ?: identity.name ?: representative.title
  }
  return representative.title
}

/** `pickableProjectGroups`: the groups a project picker offers, archived out, pinned first. */
fun pickableProjectGroups(groups: List<ProjectGroup>): List<ProjectGroup> {
  val open: List<ProjectGroup> = groups.filter { !it.archived }
  return open.filter { it.pinned } + open.filter { !it.pinned }
}

/** `isPickableProjectMember`. */
fun isPickableProjectMember(member: Project): Boolean = member.archivedAt == null

/** `projectFreshnessTime`: last update, else creation, else the epoch. */
fun projectFreshnessTime(project: Project): Long =
  project.updatedAt.toInstantOrNull()?.toEpochMilli()
    ?: project.createdAt.toInstantOrNull()?.toEpochMilli()
    ?: 0

/** `shouldReplacePhysicalProjectWinner`: the fresher one, ties to the larger id. */
fun shouldReplacePhysicalProjectWinner(existing: Project, candidate: Project): Boolean {
  val freshnessDelta: Long = projectFreshnessTime(candidate) - projectFreshnessTime(existing)
  return freshnessDelta > 0 || (freshnessDelta == 0L && candidate.id > existing.id)
}

/** `selectProjectIdentitySource`: the winner, or the freshest duplicate that knows its repo. */
fun selectProjectIdentitySource(projects: List<Project>, winner: Project): Project {
  if (winner.repositoryIdentity != null) return winner
  var freshest: Project? = null
  for (project in projects) {
    if (project.repositoryIdentity == null) continue
    if (freshest == null || shouldReplacePhysicalProjectWinner(freshest, project)) {
      freshest = project
    }
  }
  return freshest ?: winner
}

/**
 * `buildProjectGroups`: [projects] by physical key, the freshest of each, then those by logical
 * key. Groups come in the order their first project does. Upstream's `preferredEnvironmentId`
 * picks the representative; with one environment it's always the first member.
 */
fun buildProjectGroups(
  projects: List<Project>,
  settings: ProjectGroupingSettings = ProjectGroupingSettings(),
): List<ProjectGroup> {
  val projectsByPhysicalKey: Map<String, List<Project>> =
    projects.groupBy(::derivePhysicalProjectKey)

  val logicalKeyByPhysicalKey: MutableMap<String, String> = mutableMapOf()
  val groupedMembers: LinkedHashMap<String, MutableList<Project>> = LinkedHashMap()
  for ((physicalProjectKey, physicalProjects) in projectsByPhysicalKey) {
    val winner: Project = physicalProjects.reduce { current, candidate ->
      if (shouldReplacePhysicalProjectWinner(current, candidate)) candidate else current
    }
    val identitySource: Project = selectProjectIdentitySource(physicalProjects, winner)
    val logicalKey: String =
      deriveLogicalProjectKey(identitySource, resolveProjectGroupingMode(settings))
    logicalKeyByPhysicalKey[physicalProjectKey] = logicalKey
    groupedMembers.getOrPut(logicalKey) { mutableListOf() } += winner
  }

  val projectIdsByLogicalKey: MutableMap<String, MutableList<String>> = mutableMapOf()
  val seenProjectIds: MutableSet<String> = mutableSetOf()
  for (project in projects) {
    val logicalKey: String = logicalKeyByPhysicalKey[derivePhysicalProjectKey(project)]
      ?: deriveLogicalProjectKeyFromSettings(project, settings)
    if (!seenProjectIds.add(project.id)) continue
    projectIdsByLogicalKey.getOrPut(logicalKey) { mutableListOf() } += project.id
  }

  return groupedMembers.map { (key, members) ->
    val representative: Project = members.first()
    ProjectGroup(
      key = key,
      label = if (members.size > 1) {
        deriveProjectGroupLabel(key, representative, members)
      } else {
        representative.title
      },
      representative = representative,
      members = members,
      memberProjectIds = projectIdsByLogicalKey[key].orEmpty(),
      pinned = members.any { it.pinnedAt != null },
      archived = members.none(::isPickableProjectMember),
    )
  }
}
