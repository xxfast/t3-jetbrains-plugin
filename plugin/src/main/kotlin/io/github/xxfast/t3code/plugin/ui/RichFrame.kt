package io.github.xxfast.t3code.plugin.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import javax.swing.JComponent
import kotlinx.serialization.json.JsonObject

/**
 * One rich output frame: a browser showing the plugin's host page (`web/rich-frame.html`).
 * The row talks to the page in JSON, [send] for Kotlin to page and the session's callback for
 * page to Kotlin; what the messages are is the page's protocol, see `rich-frame.js`. No JCEF
 * type appears here, so a row class loads where JCEF doesn't (CLAUDE.md on 262).
 */
interface RichFrameSession {
  val component: JComponent

  fun send(message: JsonObject)

  fun dispose()
}

/**
 * A frame for [key], from the host's [open], disposed with the composition or when the key
 * changes, as #83 asks. [onMessage] hears the page on a browser thread; the latest one is used.
 */
@Composable
fun rememberRichFrame(
  key: Any?,
  open: ((onMessage: (JsonObject) -> Unit) -> RichFrameSession?)?,
  onMessage: (JsonObject) -> Unit,
): RichFrameSession? {
  val handler: (JsonObject) -> Unit by rememberUpdatedState(onMessage)
  val session: RichFrameSession? = remember(key, open) {
    if (key == null) null else open?.invoke { handler(it) }
  }
  DisposableEffect(session) {
    onDispose { session?.dispose() }
  }
  return session
}

/** The frame's browser, embedded. The caller sizes it: the browser fills what it's given. */
@Composable
fun RichFrame(session: RichFrameSession, modifier: Modifier = Modifier) {
  // A new session is a new component: the factory runs once per key
  key(session) { SwingPanel(factory = { session.component }, modifier = modifier) }
}
