package io.github.xxfast.t3code.plugin

import com.intellij.ide.BrowserUtil
import com.intellij.openapi.application.EDT
import com.intellij.openapi.fileChooser.FileChooserFactory
import com.intellij.openapi.fileChooser.FileSaverDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.vfs.VirtualFileWrapper
import io.github.xxfast.t3code.plugin.ui.AttachmentUrlRequest
import io.github.xxfast.t3code.plugin.ui.McpAppActions
import io.github.xxfast.t3code.plugin.ui.RichOutputHost
import io.github.xxfast.t3code.plugin.web.isJcefSupported
import io.github.xxfast.t3code.plugin.web.openRichFrame
import io.github.xxfast.t3code.plugin.web.openWebViewAddress
import io.github.xxfast.t3code.protocol.T3Client
import io.github.xxfast.t3code.protocol.generated.McpAppCallToolInput
import io.github.xxfast.t3code.protocol.generated.McpAppCallToolResult
import io.github.xxfast.t3code.protocol.generated.McpAppReadResourceInput
import io.github.xxfast.t3code.protocol.generated.McpAppReadResourceResult
import io.github.xxfast.t3code.protocol.generated.McpAppToolInfo
import io.github.xxfast.t3code.protocol.generated.McpAppToolInfoInput
import io.github.xxfast.t3code.protocol.generated.McpAppUpdateModelContextInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * The rich output rows' IDE side (#83): frames open through JCEF when the IDE has it, signed
 * URLs and the MCP bridge's RPCs come from [client], the bridge's questions are IDE dialogs,
 * and `ui/message` goes out through [send], the composer's own path.
 */
fun richOutputHost(
  project: Project,
  client: T3Client,
  mathEnabled: Boolean,
  send: suspend (text: String) -> Unit,
): RichOutputHost = RichOutputHost(
  jcef = isJcefSupported(),
  mathEnabled = mathEnabled,
  hostVersion = pluginVersion(),
  openFrame = ::openRichFrame,
  attachmentUrl = { request: AttachmentUrlRequest ->
    client.attachmentUrl(
      attachmentId = request.attachmentId,
      fileName = request.fileName,
      mimeType = request.mimeType,
      disposition = request.disposition,
      renderIntent = request.renderIntent,
    )
  },
  openFullScreen = { url, title -> openWebViewAddress(project, title, url) },
  openInBrowser = { url -> BrowserUtil.browse(url) },
  mcp = IdeMcpAppActions(project, client, send),
)

/**
 * The plugin's version, what upstream sends as `hostInfo.version`: read off the packaged
 * `plugin.xml`, which the Gradle plugin stamps. Every `PluginManager` lookup is internal API on
 * 262 and fails `verifyPlugin`, see `T3ErrorReportSubmitter`.
 */
private fun pluginVersion(): String {
  val descriptor: String = IdeMcpAppActions::class.java.classLoader
    .getResourceAsStream("META-INF/plugin.xml")
    ?.use { it.readAllBytes().toString(Charsets.UTF_8) }
    ?: return "dev"
  return Regex("<version>([^<]+)</version>").find(descriptor)?.groupValues?.get(1)?.trim() ?: "dev"
}

/** Upstream's `McpAppFrame.tsx` callbacks over the plugin's client and the IDE's dialogs. */
private class IdeMcpAppActions(
  private val project: Project,
  private val client: T3Client,
  private val send: suspend (text: String) -> Unit,
) : McpAppActions {
  override suspend fun toolInfo(threadId: String, itemId: String, name: String): McpAppToolInfo =
    client.mcpAppToolInfo(McpAppToolInfoInput(threadId = threadId, itemId = itemId, name = name))

  override suspend fun callTool(
    threadId: String,
    itemId: String,
    name: String,
    arguments: JsonObject,
  ): McpAppCallToolResult = client.mcpAppCallTool(
    McpAppCallToolInput(threadId = threadId, itemId = itemId, name = name, arguments = arguments),
  )

  override suspend fun readResource(
    threadId: String,
    itemId: String,
    uri: String,
  ): McpAppReadResourceResult = client.mcpAppReadResource(
    McpAppReadResourceInput(threadId = threadId, itemId = itemId, uri = uri),
  )

  override suspend fun updateModelContext(
    threadId: String,
    itemId: String,
    content: JsonArray?,
    structuredContent: JsonObject?,
  ) {
    client.mcpAppUpdateModelContext(
      McpAppUpdateModelContextInput(
        threadId = threadId,
        itemId = itemId,
        conversationThreadId = threadId,
        content = content?.toList(),
        structuredContent = structuredContent,
      ),
    )
  }

  override suspend fun confirm(title: String, message: String): Boolean =
    withContext(Dispatchers.EDT) {
      Messages.showYesNoDialog(
        project,
        message.take(2000),
        title,
        "Allow",
        "Cancel",
        Messages.getQuestionIcon(),
      ) == Messages.YES
    }

  override suspend fun sendMessage(text: String) = send(text)

  override suspend fun saveFile(name: String, bytes: ByteArray): Boolean {
    val wrapper: VirtualFileWrapper? = withContext(Dispatchers.EDT) {
      FileChooserFactory.getInstance()
        .createSaveFileDialog(FileSaverDescriptor("Save File", "Save the app's file"), project)
        .save(name)
    }
    val file: java.io.File = wrapper?.file ?: return false
    withContext(Dispatchers.IO) { file.writeBytes(bytes) }
    return true
  }
}
