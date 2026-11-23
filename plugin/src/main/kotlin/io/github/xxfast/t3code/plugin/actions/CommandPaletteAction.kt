package io.github.xxfast.t3code.plugin.actions

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import io.github.xxfast.t3code.plugin.CommandPaletteOpenIntent
import io.github.xxfast.t3code.plugin.showCommandPalette

/**
 * Upstream's `commandPalette.toggle`: the T3 command palette at its root. Open on a read-only
 * pairing too; the rows that need operate say so themselves.
 */
class CommandPaletteAction : AnAction(), DumbAware {
  override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

  override fun update(e: AnActionEvent) {
    e.presentation.isEnabledAndVisible = e.project != null
  }

  override fun actionPerformed(e: AnActionEvent) {
    val project: Project = e.project ?: return
    showCommandPalette(project, CommandPaletteOpenIntent.Root)
  }
}
