package io.github.xxfast.t3code.plugin.ide

import io.github.xxfast.t3code.plugin.fixtures.fixturePullRequestDiff
import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

class PullRequestChangeTypeTest {
  private val hunk = Hunk(1, 1, oldLines = listOf("a"), newLines = listOf("b"))

  @Test
  fun `a file with both sides on one path is a change`() {
    val patch = FilePatch("src/Foo.kt", "src/Foo.kt", listOf(hunk))
    assertEquals("change", pullRequestChangeType(patch))
    assertEquals(
      PullRequestFileChange("change", "src/Foo.kt", "src/Foo.kt"),
      pullRequestFileChange(patch),
    )
  }

  @Test
  fun `a file without an old side is new, its path on both sides`() {
    val patch = FilePatch(null, "src/New.kt", listOf(hunk))
    assertEquals(
      PullRequestFileChange("new", "src/New.kt", "src/New.kt"),
      pullRequestFileChange(patch),
    )
  }

  @Test
  fun `a file without a new side is deleted`() {
    val patch = FilePatch("src/Old.kt", null, listOf(hunk))
    assertEquals(
      PullRequestFileChange("deleted", "src/Old.kt", "src/Old.kt"),
      pullRequestFileChange(patch),
    )
  }

  @Test
  fun `a rename is pure without hunks and changed with some`() {
    assertEquals("rename-pure", pullRequestChangeType(FilePatch("a.kt", "b.kt", emptyList())))
    assertEquals("rename-changed", pullRequestChangeType(FilePatch("a.kt", "b.kt", listOf(hunk))))
  }

  @Test
  fun `a pure rename in a git patch parses to rename-pure`() {
    val patch = """
      diff --git a/old/Name.kt b/new/Name.kt
      similarity index 100%
      rename from old/Name.kt
      rename to new/Name.kt
    """.trimIndent() + "\n"
    val file: FilePatch = parsePatch(patch).single()
    assertEquals(
      PullRequestFileChange("rename-pure", "old/Name.kt", "new/Name.kt"),
      pullRequestFileChange(file),
    )
  }

  @Test
  fun `the fixture's patch is one change and one new file`() {
    val files: List<FilePatch> = parsePatch(fixturePullRequestDiff().patch.trim())
    assertEquals(listOf("change", "new"), files.map(::pullRequestChangeType))
    assertEquals(listOf("README.md", "docs/migration-sample.md"), files.map { it.path })
  }
}
