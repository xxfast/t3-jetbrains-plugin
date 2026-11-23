package io.github.xxfast.t3code.plugin

import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.awt.RelativePoint
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.TextComponentEmptyText
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import io.github.xxfast.t3code.plugin.ui.ASSISTANT_CITATION_MAX_COMMENT_LENGTH
import io.github.xxfast.t3code.plugin.ui.AssistantCitation
import io.github.xxfast.t3code.plugin.ui.AssistantCitationCommentDismissal
import io.github.xxfast.t3code.plugin.ui.resolveAssistantCitationCommentDismissal
import java.awt.BorderLayout
import java.awt.Point
import java.awt.event.ActionEvent
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import java.text.NumberFormat
import java.util.function.Predicate
import javax.swing.AbstractAction
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.KeyStroke
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

private const val EDITOR_WIDTH: Int = 360
private const val EDITOR_ROWS: Int = 2

/**
 * Upstream's `AssistantCitationCommentEditor`, as an IDE popup under a citation chip: a
 * two-row comment field with "Add an optional comment...", Enter saves, Cmd/Ctrl+Enter saves and
 * sends, Shift+Enter breaks the line, Escape cancels. Over the limit the field says so and Save
 * reads "Shorten comment". The editor only yields the comment: [onSubmit] rewrites the link.
 * Closing it another way (a click outside) goes through
 * [resolveAssistantCitationCommentDismissal], so an edited comment is still saved and one over
 * the limit keeps the popup open.
 */
fun showAssistantCitationCommentEditor(
  component: JComponent,
  at: Point,
  citation: AssistantCitation,
  onSubmit: (comment: String) -> Boolean,
  onSubmitAndSend: ((comment: String) -> Boolean)?,
  onCancel: () -> Unit,
) {
  val field = JBTextArea(citation.comment.orEmpty(), EDITOR_ROWS, 0)
  field.lineWrap = true
  field.wrapStyleWord = true
  field.emptyText.text = "Add an optional comment..."
  // The hint hides while the field has focus unless told otherwise, and the editor opens focused
  field.putClientProperty(
    TextComponentEmptyText.STATUS_VISIBLE_FUNCTION,
    Predicate<JBTextArea> { it.text.isEmpty() },
  )
  field.margin = JBUI.insets(4)
  val scroll: JComponent = ScrollPaneFactory.createScrollPane(field, true)
  scroll.preferredSize = JBUI.size(EDITOR_WIDTH, field.preferredSize.height + 12)

  val limit: String =
    NumberFormat.getIntegerInstance().format(ASSISTANT_CITATION_MAX_COMMENT_LENGTH)
  val status = JBLabel("Comments can contain up to $limit characters.")
  status.foreground = UIUtil.getErrorForeground()
  status.font = JBUI.Fonts.smallFont()
  status.isVisible = false
  val cancel = JButton("Cancel")
  val save = JButton("Save")
  val buttons = JPanel()
  buttons.layout = BoxLayout(buttons, BoxLayout.X_AXIS)
  buttons.add(status)
  buttons.add(Box.createHorizontalGlue())
  buttons.add(cancel)
  buttons.add(Box.createHorizontalStrut(JBUI.scale(6)))
  buttons.add(save)
  buttons.border = JBUI.Borders.emptyTop(6)

  val panel = JPanel(BorderLayout())
  panel.border = JBUI.Borders.empty(8)
  panel.add(scroll, BorderLayout.CENTER)
  panel.add(buttons, BorderLayout.SOUTH)

  fun tooLong(): Boolean = field.text.length > ASSISTANT_CITATION_MAX_COMMENT_LENGTH
  fun refresh() {
    val over: Boolean = tooLong()
    status.isVisible = over
    save.text = if (over) "Shorten comment" else "Save"
    save.isEnabled = !over
  }
  refresh()
  field.document.addDocumentListener(object : DocumentListener {
    override fun insertUpdate(e: DocumentEvent) = refresh()
    override fun removeUpdate(e: DocumentEvent) = refresh()
    override fun changedUpdate(e: DocumentEvent) = refresh()
  })

  // Why the popup closes, upstream's `onOpenChange(false, reason)`: ours or the user's
  var closing: Boolean = false
  var popup: JBPopup? = null
  fun close() {
    closing = true
    popup?.cancel()
  }
  fun submit(send: Boolean) {
    if (tooLong()) return
    val text: String = field.text
    val accepted: Boolean = if (send) (onSubmitAndSend ?: onSubmit)(text) else onSubmit(text)
    if (accepted) close()
  }
  fun cancelEditing() {
    close()
    onCancel()
  }

  cancel.addActionListener { cancelEditing() }
  save.addActionListener { submit(send = false) }
  // Escape cancels; keep Tab from the comment on Save so Enter cannot discard a new citation.
  cancel.isFocusable = false
  save.isFocusable = false
  field.bind(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "citation-save") { submit(send = false) }
  field.bind(
    KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.META_DOWN_MASK),
    "citation-save-send",
  ) { submit(send = true) }
  field.bind(
    KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK),
    "citation-save-send-ctrl",
  ) { submit(send = true) }
  field.inputMap.put(
    KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK),
    "insert-break",
  )
  field.bind(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "citation-cancel") { cancelEditing() }

  popup = JBPopupFactory.getInstance()
    .createComponentPopupBuilder(panel, field)
    .setRequestFocus(true)
    .setFocusable(true)
    .setCancelOnClickOutside(true)
    .setCancelKeyEnabled(false)
    .setMovable(false)
    .setResizable(false)
    .setCancelCallback {
      if (closing) return@setCancelCallback true
      when (val dismissal: AssistantCitationCommentDismissal =
        resolveAssistantCitationCommentDismissal("outside-press", field.text, citation.comment)) {
        is AssistantCitationCommentDismissal.Commit -> {
          onSubmit(dismissal.comment)
          true
        }

        AssistantCitationCommentDismissal.KeepOpen -> false
        AssistantCitationCommentDismissal.Close -> true
      }
    }
    .createPopup()
  popup.show(RelativePoint(component, at))
}

private fun JComponent.bind(key: KeyStroke, name: String, action: () -> Unit) {
  inputMap.put(key, name)
  actionMap.put(name, object : AbstractAction() {
    override fun actionPerformed(e: ActionEvent) = action()
  })
}
