package io.github.xxfast.t3code.plugin

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import io.github.xxfast.t3code.plugin.ui.LinkPullRequestInput
import io.github.xxfast.t3code.plugin.ui.PullRequestLinkProject
import io.github.xxfast.t3code.plugin.ui.ResolvedPullRequestLink
import io.github.xxfast.t3code.plugin.ui.linkPullRequestValidation
import io.github.xxfast.t3code.plugin.ui.resolveLinkPullRequestInput
import java.awt.BorderLayout
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.event.DocumentEvent

/**
 * Upstream's `LinkPullRequestDialog` (apps/web/src/components/pullRequest/
 * LinkPullRequestDialog.tsx): a pull request URL, or a number for the thread's repository
 * ([project]), with the `host/repository #N` it resolves to under the field. [link] is set once
 * the user presses Link.
 */
class LinkPullRequestDialog(
  project: Project,
  private val repository: PullRequestLinkProject?,
) : DialogWrapper(project) {
  private val field = JBTextField().apply { emptyText.text = "Pull request URL or #42" }
  private val preview = JBLabel().apply {
    foreground = UIUtil.getContextHelpForeground()
    componentStyle = UIUtil.ComponentStyle.SMALL
  }
  private var dirty: Boolean = false

  var link: ResolvedPullRequestLink? = null
    private set

  init {
    title = "Link Pull Request"
    setOKButtonText("Link")
    field.document.addDocumentListener(object : DocumentAdapter() {
      override fun textChanged(event: DocumentEvent) {
        dirty = true
        val resolved: LinkPullRequestInput? = resolve()
        preview.text = (resolved as? LinkPullRequestInput.Link)?.link
          ?.let { "${it.host}/${it.repository} #${it.number}" }
          .orEmpty()
      }
    })
    init()
  }

  private fun resolve(): LinkPullRequestInput? = resolveLinkPullRequestInput(field.text, repository)

  override fun createCenterPanel(): JComponent = JPanel(BorderLayout(0, JBUI.scale(6))).apply {
    add(
      JBLabel(
        "Attach a pull request to this thread by its URL, or by its number for this thread's " +
          "repository.",
      ),
      BorderLayout.NORTH,
    )
    add(field, BorderLayout.CENTER)
    add(preview, BorderLayout.SOUTH)
    preferredSize = JBUI.size(480, preferredSize.height)
  }

  override fun getPreferredFocusedComponent(): JComponent = field

  override fun doValidate(): ValidationInfo? {
    if (!dirty) return null
    val message: String = linkPullRequestValidation(field.text, resolve()) ?: return null
    return ValidationInfo(message, field)
  }

  override fun doOKAction() {
    dirty = true
    val resolved: LinkPullRequestInput.Link = resolve() as? LinkPullRequestInput.Link ?: run {
      initValidation()
      return
    }
    link = resolved.link
    super.doOKAction()
  }
}
