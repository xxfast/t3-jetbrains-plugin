package io.github.xxfast.t3code.plugin.ide

import com.intellij.diff.DiffContentFactory
import com.intellij.diff.DiffDialogHints
import com.intellij.diff.DiffManager
import com.intellij.diff.chains.SimpleDiffRequestChain
import com.intellij.diff.contents.DiffContent
import com.intellij.diff.requests.SimpleDiffRequest
import com.intellij.diff.util.DiffUserDataKeys
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.fileTypes.FileTypeManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.LightVirtualFile
import io.github.xxfast.t3code.plugin.T3
import io.github.xxfast.t3code.plugin.ThreadSelection
import io.github.xxfast.t3code.plugin.review.ADD_REVIEW_COMMENT
import io.github.xxfast.t3code.plugin.review.T3DiffSource
import io.github.xxfast.t3code.plugin.review.T3_DIFF_SOURCE
import io.github.xxfast.t3code.plugin.ui.commentFilePath
import io.github.xxfast.t3code.plugin.ui.turnItemDetailRevision
import io.github.xxfast.t3code.protocol.FileContents
import io.github.xxfast.t3code.protocol.Run
import io.github.xxfast.t3code.protocol.T3Client
import io.github.xxfast.t3code.protocol.ThreadView
import io.github.xxfast.t3code.protocol.TurnItemSource
import io.github.xxfast.t3code.protocol.sourceOf
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffFileContentsInput
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffFileContentsResult
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffInput
import io.github.xxfast.t3code.protocol.generated.PullRequestDiffResult
import io.github.xxfast.t3code.protocol.generated.ThreadPullRequestLink
import io.github.xxfast.t3code.protocol.generated.TurnItem
import java.nio.file.Path
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.xxfast.t3code.protocol.Project as T3Project

/**
 * Opens what a thread points at: files in the editor, changes in the diff viewer. It opens, it
 * never applies; nothing here writes to disk. Files that aren't here come from the server
 * as read-only copies.
 */
@Service(Service.Level.PROJECT)
class T3Opener(private val project: Project, private val scope: CoroutineScope) {
  private val client: T3Client get() = T3.get().client

  /** Opens [path] from [view]'s thread at 1-based [line]. */
  fun openFile(view: ThreadView, path: String, line: Int? = null) {
    launchSafely("Couldn't open $path") {
      val where: Where = where(view, path)
      val local: VirtualFile? = where.local?.let(::findLocal)
      if (local != null) {
        withContext(Dispatchers.EDT) {
          OpenFileDescriptor(project, local, editorLine(line), 0).navigate(true)
        }
        return@launchSafely
      }
      val contents: FileContents = client.readFile(where.cwd, path)
      withContext(Dispatchers.EDT) {
        val file: LightVirtualFile = readOnlyCopy(where, path, contents.contents)
        OpenFileDescriptor(project, file, editorLine(line), 0).navigate(true)
      }
    }
  }

  /** Selects [threadId] and opens it in its editor tab, or focuses the tab it already has. */
  fun openThread(threadId: String) {
    ThreadSelection.getInstance(project).select(threadId)
    val title: String = client.threads.value.find { it.id == threadId }?.title ?: "T3 Chat View"
    scope.launch(Dispatchers.EDT) {
      if (project.isDisposed) return@launch
      val file: ThreadVirtualFile = ThreadSelection.getInstance(project).file(threadId, title)
      FileEditorManager.getInstance(project).openFile(file, true)
    }
  }

  /**
   * One `file_change`'s patch. The thread stream strips its diff, so the item comes whole from
   * `orchestration.getTurnItem` first, as upstream's diff panel does for a tool call
   * (`apps/web/src/components/DiffPanel.tsx`).
   */
  fun showDiff(view: ThreadView, change: TurnItem.FileChange) {
    launchSafely("Couldn't show the diff for ${change.fileName}") {
      // What resolveToolCallDiffTarget (apps/web/src/diffPanelStore.ts) resolves the row to
      val source: TurnItemSource = view.sourceOf(change)
      val revision: String = turnItemDetailRevision(change)
      val detail: TurnItem.FileChange? =
        client.turnItem(source.threadId, source.itemId, revision) as? TurnItem.FileChange
      if (detail == null) {
        notify("No diff for ${change.fileName}", NotificationType.INFORMATION)
        return@launchSafely
      }
      val diff: ToolCallDiff = detail.toolCallDiff()
      val patch: String? = diff.patch
      val files: List<FilePatch> = patch?.let { parsePatch(it.trim()) }.orEmpty()
      val run: Run? = view.runs.find { it.id == detail.runId }
      val notes: MutableList<String> = mutableListOf()
      if (diff.truncated) {
        notes += "This preview exceeds the size limit. Changes shown are incomplete."
      }
      val recorded: Int = detail.changes?.size ?: 0
      val omitted: Int = if (files.isNotEmpty()) maxOf(0, recorded - files.size) else 0
      if (omitted > 0) {
        notes +=
          "This tool call changed $recorded files. The recorded patch omits $omitted of them."
      }
      when {
        files.isNotEmpty() -> showFiles(view, files, run)
        diff.content.isNotEmpty() -> showContent(view, detail.fileName, diff.content, run)
        !patch.isNullOrBlank() -> {
          notes += "Unsupported diff format. Showing raw patch."
          showRawPatch(detail.fileName, patch)
        }

        else -> notes += "No diff for ${detail.fileName}"
      }
      if (notes.isNotEmpty()) notify(notes.joinToString(" "), NotificationType.INFORMATION)
    }
  }

  /**
   * What the provider recorded without a diff, as two sides. With the file on this disk the
   * edit is put back into it, so the viewer shows the whole file; otherwise just the recorded
   * text.
   */
  private suspend fun showContent(
    view: ThreadView,
    path: String,
    content: List<RecordedContent>,
    run: Run?,
  ) {
    val oldStr: String? = content.find { it.label == RECORDED_CONTENT_BEFORE }?.text
    val newStr: String? = content.find { it.label == RECORDED_CONTENT_AFTER }?.text
    val where: Where = where(view, path)
    val local: VirtualFile? = where.local?.let(::findLocal)
    val current: String? = local?.let { file -> text(file) }
    val before: String? = current?.let { editBefore(it, oldStr, newStr) }
    val sides: Sides = if (before != null) {
      Sides(before.takeIf { oldStr != null }, current, afterIsBase = true)
    } else {
      Sides(oldStr, newStr, excerpt = true)
    }
    val request: SimpleDiffRequest = request(view, path, sides, local, run, where.cwd)
    withContext(Dispatchers.EDT) { DiffManager.getInstance().showDiff(project, request) }
  }

  /** A patch the diff viewer can't read, as text in a read-only editor tab. */
  private suspend fun showRawPatch(path: String, patch: String) {
    withContext(Dispatchers.EDT) {
      val name = "${fileName(path)}.diff"
      val type: FileType = FileTypeManager.getInstance().getFileTypeByFileName(name)
      val file: LightVirtualFile = LightVirtualFile(name, type, patch).apply { isWritable = false }
      OpenFileDescriptor(project, file).navigate(true)
    }
  }

  /** Everything run [run] changed, one file per step in the diff viewer. */
  fun showRunDiff(view: ThreadView, run: Run) {
    launchSafely("Couldn't show the diff for run ${run.ordinal}") {
      val patch: String = client.turnDiff(view.thread.id, run.ordinal - 1, run.ordinal)
      val files: List<FilePatch> = parsePatch(patch)
      if (files.isEmpty()) {
        notify("No changes in run ${run.ordinal}", NotificationType.INFORMATION)
        return@launchSafely
      }
      showFiles(view, files, run)
    }
  }

  /**
   * A linked pull request's changes in the diff viewer, a step per file: the changed files from
   * `POST /api/pull-requests/diff`, every page of it, then each file's whole old and new text
   * from `pullRequests.diffFileContents`, as upstream's code tab reads them. A file whose
   * contents don't come shows its hunks; a patch that doesn't parse opens as text.
   */
  fun showPullRequestDiff(view: ThreadView, link: ThreadPullRequestLink) {
    launchSafely("Couldn't show the diff for #${link.number}") {
      val projectId: String = view.thread.projectId
      var cursor: String? = null
      var truncated = false
      val patch: StringBuilder = StringBuilder()
      var pages = 0
      do {
        val input = PullRequestDiffInput(
          projectId = projectId,
          host = link.host,
          repository = link.repository,
          number = link.number,
          cursor = cursor,
        )
        val page: PullRequestDiffResult = client.pullRequestDiff(input)
        if (patch.isNotEmpty() && !patch.endsWith("\n")) patch.append('\n')
        patch.append(page.patch)
        truncated = truncated || page.truncated || page.omittedFileStats.orEmpty().isNotEmpty()
        cursor = page.nextCursor
        pages++
      } while (cursor != null && pages < PULL_REQUEST_DIFF_MAX_PAGES)
      if (cursor != null) truncated = true
      val text: String = patch.toString()
      val files: List<FilePatch> = parsePatch(text.trim())
      when {
        files.isNotEmpty() -> showPullRequestFiles(view, link, files)
        text.isNotBlank() -> showRawPatch("pull-request-${link.number}", text)
        else -> {
          notify("No changes in #${link.number}", NotificationType.INFORMATION)
          return@launchSafely
        }
      }
      if (truncated) notify("Diff truncated by the server", NotificationType.INFORMATION)
    }
  }

  private suspend fun showPullRequestFiles(
    view: ThreadView,
    link: ThreadPullRequestLink,
    files: List<FilePatch>,
  ) {
    val sides: List<Sides> = coroutineScope {
      files.map { file ->
        async {
          val change: PullRequestFileChange = pullRequestFileChange(file)
          val input = PullRequestDiffFileContentsInput(
            projectId = view.thread.projectId,
            host = link.host,
            repository = link.repository,
            number = link.number,
            changeType = change.changeType,
            oldPath = change.oldPath,
            newPath = change.newPath,
          )
          try {
            val contents: PullRequestDiffFileContentsResult =
              client.pullRequestDiffFileContents(input)
            Sides(
              before = contents.oldContents.takeUnless { file.added },
              after = contents.newContents.takeUnless { file.deleted },
            )
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            LOG.info("No contents for ${file.path} in #${link.number}, showing hunks only", e)
            file.sides(null)
          }
        }
      }.awaitAll()
    }
    val requests: List<SimpleDiffRequest> = files.zip(sides) { file, side ->
      request(view, file.path, side, local = null, run = null, cwd = where(view, file.path).cwd)
    }
    withContext(Dispatchers.EDT) {
      val manager: DiffManager = DiffManager.getInstance()
      if (requests.size == 1) {
        manager.showDiff(project, requests.single())
      } else {
        manager.showDiff(project, SimpleDiffRequestChain(requests), DiffDialogHints.DEFAULT)
      }
    }
  }

  /** One diff viewer step per file. */
  private suspend fun showFiles(view: ThreadView, files: List<FilePatch>, run: Run?) {
    val requests: List<SimpleDiffRequest> = files.map { file ->
      val where: Where = where(view, file.path)
      val local: VirtualFile? = where.local?.let(::findLocal)
      val current: String? = when {
        file.added || file.deleted -> null
        local != null -> text(local)
        else -> serverText(where.cwd, file.path)
      }
      request(view, file.path, file.sides(current), local, run, where.cwd)
    }
    withContext(Dispatchers.EDT) {
      val manager: DiffManager = DiffManager.getInstance()
      if (requests.size == 1) {
        manager.showDiff(project, requests.single())
      } else {
        manager.showDiff(project, SimpleDiffRequestChain(requests), DiffDialogHints.DEFAULT)
      }
    }
  }

  /**
   * One file's before and after, marked with where it came from so review comments can be left
   * on it, and with the review action in the viewer's toolbar.
   */
  private fun request(
    view: ThreadView,
    path: String,
    sides: Sides,
    local: VirtualFile?,
    run: Run?,
    cwd: String,
  ): SimpleDiffRequest {
    val factory: DiffContentFactory = DiffContentFactory.getInstance()
    val type: FileType = FileTypeManager.getInstance().getFileTypeByFileName(fileName(path))
    fun content(text: String?): DiffContent =
      if (text == null) factory.createEmpty() else factory.create(project, text, type)
    val right: DiffContent = if (sides.afterIsBase && local != null) {
      factory.create(project, local)
    } else {
      content(sides.after)
    }
    val request = SimpleDiffRequest(path, content(sides.before), right, "Before", "After")
    // A comment names the file the way the editor selection does: relative to the thread's cwd.
    // Claude's and Codex's file_change items carry absolute paths
    val reviewPath: String = commentFilePath(cwd, resolve(cwd, path))
    val source = T3DiffSource(view.thread.id, reviewPath, run?.id, run?.ordinal, sides.excerpt)
    request.putUserData(T3_DIFF_SOURCE, source)
    ActionManager.getInstance().getAction(ADD_REVIEW_COMMENT)?.let { action ->
      request.putUserData(DiffUserDataKeys.CONTEXT_ACTIONS, listOf(action))
    }
    return request
  }

  /**
   * The thread's cwd, and the file on this disk the path is, by [localPath]: with the server on
   * this machine any existing file, another project's included (the IDE gives it its own "not
   * part of the project" banner); with a remote one, only files inside this IDE project.
   */
  private data class Where(val cwd: String, val local: Path?, val t3Project: T3Project?)

  private fun where(view: ThreadView, path: String): Where {
    val t3Project: T3Project? = client.projects.value.find { it.id == view.thread.projectId }
    val cwd: String = cwdOf(view.thread.worktreePath, t3Project?.workspaceRoot ?: ".")
    val base: Path? = project.basePath?.let { Path.of(it) }
    val local: Path? = localPath(resolve(cwd, path), base, T3.serverIsLocal())
    return Where(cwd, local, t3Project)
  }

  private fun findLocal(path: Path): VirtualFile? =
    LocalFileSystem.getInstance().refreshAndFindFileByNioFile(path)?.takeIf { !it.isDirectory }

  /** The editor's text, unsaved edits included. */
  private suspend fun text(file: VirtualFile): String? =
    readAction { FileDocumentManager.getInstance().getDocument(file)?.text }

  private suspend fun serverText(cwd: String, path: String): String? = try {
    client.readFile(cwd, path).takeIf { !it.truncated }?.contents
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    LOG.info("No server copy of $path, showing hunks only", e)
    null
  }

  private fun readOnlyCopy(where: Where, path: String, text: String): LightVirtualFile {
    val name: String = fileName(path)
    val type: FileType = FileTypeManager.getInstance().getFileTypeByFileName(name)
    val title: String = where.t3Project?.title ?: "unknown"
    return LightVirtualFile(name, type, text).apply {
      isWritable = false
      putUserData(T3_SOURCE, T3Source(title, path))
    }
  }

  private fun launchSafely(failure: String, block: suspend CoroutineScope.() -> Unit) {
    scope.launchReporting(project, failure, block)
  }

  private fun notify(message: String, type: NotificationType) = notify(project, message, type)

  companion object {
    private val LOG: Logger = Logger.getInstance(T3Opener::class.java)

    /** How many pages of a pull request's patch the viewer reads before calling it truncated. */
    private const val PULL_REQUEST_DIFF_MAX_PAGES: Int = 20

    fun getInstance(project: Project): T3Opener = project.service()
  }
}

private fun fileName(path: String): String = path.substringAfterLast('/').ifEmpty { path }
