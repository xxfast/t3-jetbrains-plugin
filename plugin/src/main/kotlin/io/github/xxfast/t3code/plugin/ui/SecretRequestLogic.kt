package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.SecretRequestAnswerInput
import io.github.xxfast.t3code.protocol.generated.TurnItem

const val SECRET_REQUEST_FAILURE: String = "Could not answer the request. Try again."
private const val SECRET_REQUEST_DEFAULT_PLACEHOLDER: String = "Paste the secret"

/**
 * `secretRequestPrivacyNote`, client-runtime/src/secretRequest.ts, at v0.1.16. A `file` request
 * lets the agent's commands read the value, so its card must not promise more.
 */
fun secretRequestPrivacyNote(item: TurnItem.SecretRequest): String = when {
  item.delivery != "file" -> "Stored securely, never shown to the agent"
  item.fields == null ->
    "Kept out of chat, in a private file this agent's commands can read for 24 hours"
  else -> "Kept out of chat, in private files this agent's commands can read for 24 hours"
}

/**
 * `SecretRequestInput`, client-runtime/src/secretRequest.ts. [key] is the field name, or "" for
 * a request without fields. A [secret] input is masked.
 */
data class SecretRequestInput(
  val key: String,
  val label: String,
  val placeholder: String,
  val secret: Boolean,
)

/** `secretRequestInputs`, client-runtime/src/secretRequest.ts, at v0.1.16. */
fun secretRequestInputs(item: TurnItem.SecretRequest): List<SecretRequestInput> {
  val fields = item.fields
    ?: return listOf(
      SecretRequestInput(
        key = "",
        label = item.label,
        placeholder = item.placeholder ?: SECRET_REQUEST_DEFAULT_PLACEHOLDER,
        secret = true,
      ),
    )
  return fields.map { field ->
    SecretRequestInput(
      key = field.name,
      label = field.label,
      placeholder = field.placeholder ?: "",
      secret = field.secret != false,
    )
  }
}

/** `secretRequestDisplay`, client-runtime/src/secretRequest.ts, at v0.1.2. */
fun secretRequestDisplay(item: TurnItem.SecretRequest, visibility: String): String? =
  when (item.secretStatus) {
    "pending" -> if (visibility == "local") null
      else "Waiting for an answer in the original thread"
    "saved" -> "Saved securely and kept private"
    "declined" -> "Declined"
    else -> "Request ended"
  }

/**
 * `secretRequestAnswerInput`, client-runtime/src/secretRequest.ts, at v0.1.16, for the `save` and
 * `decline` replies. [values] is keyed by [SecretRequestInput.key]; null declines. Null until
 * every input has a value. A request with fields answers `values`, one without a `secret`.
 */
fun secretRequestAnswerInput(
  item: TurnItem.SecretRequest,
  values: Map<String, String>?,
): SecretRequestAnswerInput? {
  fun input(answer: SecretRequestAnswerInput.Answer) =
    SecretRequestAnswerInput(threadId = item.threadId, turnItemId = item.id, answer = answer)
  if (values == null) return input(SecretRequestAnswerInput.Answer.Decline())
  val entries: List<Pair<String, String>> = secretRequestInputs(item)
    .map { it.key to values[it.key].orEmpty().trim() }
  if (entries.any { (_, value) -> value.isEmpty() }) return null
  if (item.fields == null) {
    return input(SecretRequestAnswerInput.Answer.SaveSecret(secret = entries.first().second))
  }
  return input(SecretRequestAnswerInput.Answer.SaveValues(values = entries.toMap()))
}
