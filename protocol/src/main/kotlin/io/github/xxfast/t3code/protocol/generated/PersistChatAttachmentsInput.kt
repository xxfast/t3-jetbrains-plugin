// Generated from v0.1.16 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.Serializable

@Serializable
public data class PersistChatAttachmentsInput(
  val threadId: String,
  val messageId: String,
  val attachments: List<UploadChatImageAttachment>,
)
