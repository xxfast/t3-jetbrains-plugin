package io.github.xxfast.t3code.plugin.ui

import androidx.compose.ui.text.TextRange
import io.github.xxfast.t3code.protocol.generated.TurnItem
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

// Assistant citations: a quote of an earlier response, carried in the prompt as a markdown link
// `[Assistant quote](t3-citation://v1/<environment>/<thread>/<message>?text=…&start=…&end=…
// &prefix=…&suffix=…[&comment=…])`. The pure rules are ports of upstream's
// `packages/shared/src/assistantCitations.ts` and the limits in
// `packages/contracts/src/assistantCitations.ts`; the comment editor's dismissal and the
// reveal's phases follow `apps/web/src/components/chat/assistantCitationCommentDismissal.ts`
// and `citationProcedure.ts`. Nothing here touches the IDE.

/** `ASSISTANT_CITATION_MAX_TEXT_LENGTH`. */
const val ASSISTANT_CITATION_MAX_TEXT_LENGTH: Int = 8_000

/** `ASSISTANT_CITATION_MAX_COMMENT_LENGTH`. */
const val ASSISTANT_CITATION_MAX_COMMENT_LENGTH: Int = 8_000

/** `ASSISTANT_CITATION_CONTEXT_LENGTH`, the prefix and suffix saved around the quote. */
const val ASSISTANT_CITATION_CONTEXT_LENGTH: Int = 32

/** `ASSISTANT_CITATION_MAX_ID_LENGTH`: provider message ids nest and re-encode their parents. */
const val ASSISTANT_CITATION_MAX_ID_LENGTH: Int = 4_096

/** `Number.MAX_SAFE_INTEGER`, the schema's ceiling on an offset. */
private const val MAX_SAFE_INTEGER: Long = 9_007_199_254_740_991L

private const val CITATION_PROTOCOL: String = "t3-citation:"
private const val CITATION_HREF_PREFIX: String = "$CITATION_PROTOCOL//v1/"

// Percent encoding needs up to nine characters per UTF-16 code unit; 1k covers keys and offsets.
private const val MAX_CITATION_HREF_LENGTH: Int = 9 *
  (ASSISTANT_CITATION_MAX_TEXT_LENGTH +
    ASSISTANT_CITATION_MAX_COMMENT_LENGTH +
    3 * ASSISTANT_CITATION_MAX_ID_LENGTH +
    2 * ASSISTANT_CITATION_CONTEXT_LENGTH) +
  1_000

// JavaScript's `\s` is `JS_WHITESPACE` (ModelShortName.kt), not Java's ASCII `\s`
private val JS_SPACES: Regex = Regex("[$JS_WHITESPACE]+")
private val JS_WORDS_AND_SPACES: Regex = Regex("[$JS_WHITESPACE]+|[^$JS_WHITESPACE]+")
private val OFFSET_DIGITS: Regex = Regex("^[0-9]{1,16}$")

private val CITATION_LINK: Regex = Regex(
  "\\[Assistant quote\\]\\((${Regex.escape(CITATION_HREF_PREFIX)}" +
    "[^$JS_WHITESPACE)]{1,${MAX_CITATION_HREF_LENGTH - CITATION_HREF_PREFIX.length}})\\)",
)

private fun isJsWhitespace(character: Char): Boolean = JS_SPACES.matches(character.toString())

/** JavaScript's `String.prototype.trim`, which strips the same set `\s` matches. */
internal fun jsTrim(text: String): String {
  var start = 0
  var end: Int = text.length
  while (start < end && isJsWhitespace(text[start])) start += 1
  while (end > start && isJsWhitespace(text[end - 1])) end -= 1
  return text.substring(start, end)
}

/** Upstream's `AssistantCitation`. Positions are UTF-16 offsets, not markdown offsets. */
data class AssistantCitation(
  val environmentId: String,
  val threadId: String,
  val messageId: String,
  val text: String,
  val start: Long,
  val end: Long,
  val prefix: String,
  val suffix: String,
  val comment: String? = null,
) {
  /** `version: Schema.Literal(1)`. */
  val version: Int get() = 1

  /** The part that finds the quote again, `AssistantTextSelector`. */
  val selector: AssistantTextSelector
    get() = AssistantTextSelector(text, start, end, prefix, suffix)
}

/** The schema's checks: id, text, comment and context lengths, a quote with something in it. */
fun isValidAssistantCitation(citation: AssistantCitation): Boolean =
  citation.environmentId.length <= ASSISTANT_CITATION_MAX_ID_LENGTH &&
    citation.threadId.length <= ASSISTANT_CITATION_MAX_ID_LENGTH &&
    citation.messageId.length <= ASSISTANT_CITATION_MAX_ID_LENGTH &&
    citation.text.isNotEmpty() &&
    citation.text.length <= ASSISTANT_CITATION_MAX_TEXT_LENGTH &&
    (citation.comment == null ||
      citation.comment.length <= ASSISTANT_CITATION_MAX_COMMENT_LENGTH) &&
    citation.start in 0..MAX_SAFE_INTEGER &&
    citation.end in 0..MAX_SAFE_INTEGER &&
    citation.prefix.length <= ASSISTANT_CITATION_CONTEXT_LENGTH &&
    citation.suffix.length <= ASSISTANT_CITATION_CONTEXT_LENGTH &&
    citation.end > citation.start &&
    jsTrim(citation.text).isNotEmpty()

/** `encodeURIComponent`, then `!'()*` as well, so only `A-Za-z0-9-_.~` stay as they are. */
private fun encodePathPart(value: String): String = buildString {
  for (byte in value.toByteArray(Charsets.UTF_8)) {
    val character: Int = byte.toInt() and 0xFF
    val plain: Boolean = character in 'A'.code..'Z'.code || character in 'a'.code..'z'.code ||
      character in '0'.code..'9'.code || character == '-'.code || character == '_'.code ||
      character == '.'.code || character == '~'.code
    if (plain) append(character.toChar()) else append("%%%02X".format(character))
  }
}

/** `decodeURIComponent`: strict, so a bad escape or malformed UTF-8 is null (it throws there). */
private fun decodePathPart(value: String): String? = percentDecode(value, plusIsSpace = false)

/** `URLSearchParams`' decoding: `+` is a space, bad escapes stay, bad UTF-8 is U+FFFD. */
private fun decodeQueryValue(value: String): String =
  percentDecode(value, plusIsSpace = true, strict = false) ?: value

private fun percentDecode(value: String, plusIsSpace: Boolean, strict: Boolean = true): String? {
  val bytes = ByteArrayOutputStream()
  var index = 0
  while (index < value.length) {
    val character: Char = value[index]
    when {
      character == '%' -> {
        val high: Int = value.getOrNull(index + 1)?.digitToIntOrNull(16) ?: -1
        val low: Int = value.getOrNull(index + 2)?.digitToIntOrNull(16) ?: -1
        if (high >= 0 && low >= 0) {
          bytes.write(high * 16 + low)
          index += 3
          continue
        }
        if (strict) return null
        bytes.write('%'.code)
        index += 1
      }

      character == '+' && plusIsSpace -> {
        bytes.write(' '.code)
        index += 1
      }

      else -> {
        val length: Int =
          if (character.isHighSurrogate() && value.getOrNull(index + 1)?.isLowSurrogate() == true) 2
          else 1
        bytes.write(value.substring(index, index + length).toByteArray(Charsets.UTF_8))
        index += length
      }
    }
  }
  val decoder = Charsets.UTF_8.newDecoder()
    .onMalformedInput(if (strict) CodingErrorAction.REPORT else CodingErrorAction.REPLACE)
    .onUnmappableCharacter(if (strict) CodingErrorAction.REPORT else CodingErrorAction.REPLACE)
  return try {
    decoder.decode(ByteBuffer.wrap(bytes.toByteArray())).toString()
  } catch (_: CharacterCodingException) {
    null
  }
}

/** `withAssistantCitationComment`: [comment] trimmed on the citation, or none when it's blank. */
fun withAssistantCitationComment(citation: AssistantCitation, comment: String): AssistantCitation {
  val trimmed: String = jsTrim(comment)
  return citation.copy(comment = trimmed.ifEmpty { null })
}

/** `formatAssistantCitationHref`: the path parts and a form-encoded query, comment last. */
fun formatAssistantCitationHref(citation: AssistantCitation): String {
  val path: String = listOf(citation.environmentId, citation.threadId, citation.messageId)
    .joinToString("/", transform = ::encodePathPart)
  val query: MutableList<Pair<String, String>> = mutableListOf(
    "text" to citation.text,
    "start" to citation.start.toString(),
    "end" to citation.end.toString(),
    "prefix" to citation.prefix,
    "suffix" to citation.suffix,
  )
  if (citation.comment != null) query += "comment" to citation.comment
  // `URLEncoder` is `application/x-www-form-urlencoded`, what `URLSearchParams` serialises
  val encoded: String = query.joinToString("&") { (key, value) ->
    "$key=${URLEncoder.encode(value, Charsets.UTF_8)}"
  }
  return "$CITATION_HREF_PREFIX$path?$encoded"
}

/**
 * `parseAssistantCitationHref`: the citation an href carries, or null for anything that isn't
 * exactly one. Strict: three path parts, the five keys once each and `comment` at most once, no
 * other key, digit offsets, the schema's limits.
 */
fun parseAssistantCitationHref(href: String): AssistantCitation? {
  if (!href.startsWith(CITATION_HREF_PREFIX) || href.length > MAX_CITATION_HREF_LENGTH) {
    return null
  }
  val hashAt: Int = href.indexOf('#')
  // `url.hash` is only set when something follows the `#`
  if (hashAt >= 0 && hashAt < href.length - 1) return null
  val rest: String = (if (hashAt >= 0) href.substring(0, hashAt) else href)
    .removePrefix(CITATION_HREF_PREFIX)
  val queryAt: Int = rest.indexOf('?')
  val path: String = if (queryAt >= 0) rest.substring(0, queryAt) else rest
  val query: String = if (queryAt >= 0) rest.substring(queryAt + 1) else ""
  val parts: List<String> = path.split('/')
  if (parts.size != 3) return null
  val params: List<Pair<String, String>> = query.split('&')
    .filter { it.isNotEmpty() }
    .map { pair ->
      val at: Int = pair.indexOf('=')
      if (at < 0) decodeQueryValue(pair) to ""
      else decodeQueryValue(pair.substring(0, at)) to decodeQueryValue(pair.substring(at + 1))
    }
  val requiredKeys: List<String> = listOf("text", "start", "end", "prefix", "suffix")
  val comment: String? = params.firstOrNull { it.first == "comment" }?.second
  if (params.size != requiredKeys.size + (if (comment == null) 0 else 1) ||
    requiredKeys.any { key -> params.count { it.first == key } != 1 }) {
    return null
  }
  fun param(key: String): String = params.first { it.first == key }.second
  val start: String = param("start")
  val end: String = param("end")
  if (!OFFSET_DIGITS.matches(start) || !OFFSET_DIGITS.matches(end)) return null
  val citation = AssistantCitation(
    environmentId = decodePathPart(parts[0]) ?: return null,
    threadId = decodePathPart(parts[1]) ?: return null,
    messageId = decodePathPart(parts[2]) ?: return null,
    text = param("text"),
    start = start.toLong(),
    end = end.toLong(),
    prefix = param("prefix"),
    suffix = param("suffix"),
    comment = comment,
  )
  return citation.takeIf(::isValidAssistantCitation)
}

/** `assistantCitationLabel`: the comment, else the quote, on one line and at most 64 units. */
fun assistantCitationLabel(citation: AssistantCitation): String {
  val preview: String = (citation.comment?.let(::jsTrim)?.ifEmpty { null } ?: citation.text)
    .replace(JS_SPACES, " ")
  if (preview.length <= 64) return preview
  var end = 64
  if (preview[end - 1].isHighSurrogate() && preview[end].isLowSurrogate()) end -= 1
  return preview.substring(0, end) + "…"
}

/** `serializeAssistantCitation`: the link as it sits in the prompt. */
fun serializeAssistantCitation(citation: AssistantCitation): String =
  "[Assistant quote](${formatAssistantCitationHref(citation)})"

/** `formatAssistantCitationForComposer` (composer-logic.ts:53): the link and a space. */
fun formatAssistantCitationForComposer(citation: AssistantCitation, comment: String = ""): String =
  "${serializeAssistantCitation(withAssistantCitationComment(citation, comment))} "

/** One citation link in a text, [start] to [end] in it, `collectAssistantCitations`' entry. */
data class AssistantCitationMatch(
  val citation: AssistantCitation,
  val source: String,
  val start: Int,
  val end: Int,
)

/** `collectAssistantCitations`: every well-formed citation link in [text], in order. */
fun collectAssistantCitations(text: String): List<AssistantCitationMatch> {
  if (!text.contains("](t3-citation:")) return emptyList()
  return CITATION_LINK.findAll(text).mapNotNull { match ->
    val citation: AssistantCitation =
      parseAssistantCitationHref(match.groupValues[1]) ?: return@mapNotNull null
    AssistantCitationMatch(citation, match.value, match.range.first, match.range.last + 1)
  }.toList()
}

/** `assistantCitationsToPlainText`: each link as its quote, and its comment on a line under. */
fun assistantCitationsToPlainText(prompt: String): String =
  CITATION_LINK.replace(prompt) { match ->
    val citation: AssistantCitation =
      parseAssistantCitationHref(match.groupValues[1]) ?: return@replace match.value
    if (citation.comment == null) citation.text
    else "${citation.text}\nComment: ${citation.comment}"
  }

/** `AssistantTextSelector`: the quote, its offsets in the normalised text and its context. */
data class AssistantTextSelector(
  val text: String,
  val start: Long,
  val end: Long,
  val prefix: String,
  val suffix: String,
)

/** `normalizeWhitespace`: every run of whitespace as one space. */
fun normalizeWhitespace(text: String): String = text.replace(JS_SPACES, " ")

/** `splitsSurrogatePair`: whether [offset] falls between a pair's two units. */
fun splitsSurrogatePair(text: String, offset: Int): Boolean =
  offset in 1..text.lastIndex && text[offset - 1].isHighSurrogate() && text[offset].isLowSurrogate()

/**
 * `createAssistantTextSelector`: the selector for [text]'s [rawStart] to [rawEnd], or null when
 * nothing but whitespace is selected. Offsets and context are in the normalised text.
 */
fun createAssistantTextSelector(text: String, rawStart: Int, rawEnd: Int): AssistantTextSelector? {
  val quote: String = text.substring(rawStart, rawEnd)
  if (jsTrim(quote).isEmpty()) return null

  val normalized: String = normalizeWhitespace(text)
  var start: Int = normalizeWhitespace(text.substring(0, rawStart)).length
  if (rawStart > 0 && rawStart < text.length && isJsWhitespace(text[rawStart - 1]) &&
    isJsWhitespace(text[rawStart])) {
    start -= 1
  }
  val end: Int = normalizeWhitespace(text.substring(0, rawEnd)).length
  var prefixStart: Int = maxOf(0, start - ASSISTANT_CITATION_CONTEXT_LENGTH)
  var suffixEnd: Int = minOf(normalized.length, end + ASSISTANT_CITATION_CONTEXT_LENGTH)
  // A split pair becomes a replacement character when the context enters a URL.
  if (splitsSurrogatePair(normalized, prefixStart)) prefixStart += 1
  if (splitsSurrogatePair(normalized, suffixEnd)) suffixEnd -= 1
  return AssistantTextSelector(
    text = quote,
    start = start.toLong(),
    end = end.toLong(),
    prefix = normalized.substring(prefixStart, start),
    suffix = normalized.substring(end, maxOf(end, suffixEnd)),
  )
}

/** A found quote, [start] to [end] in the normalised text. */
data class AssistantCitationRange(val start: Int, val end: Int)

/**
 * `findAssistantCitationText`: where [selector]'s quote is in [text]. The saved offsets count
 * when the quote and its context are still there; otherwise the one occurrence whose context
 * matches, else the only occurrence; null when none or ambiguous.
 */
fun findAssistantCitationText(
  text: String,
  selector: AssistantTextSelector,
): AssistantCitationRange? {
  val normalized: String = normalizeWhitespace(text)
  val quote: String = normalizeWhitespace(selector.text)
  if (jsTrim(quote).isEmpty()) return null

  val prefix: String = normalizeWhitespace(selector.prefix)
  val suffix: String = normalizeWhitespace(selector.suffix)
  fun matchesContext(start: Int, end: Int): Boolean =
    normalized.substring(maxOf(0, start - prefix.length), start) == prefix &&
      normalized.substring(end, minOf(normalized.length, end + suffix.length)) == suffix

  val savedStart: Long = selector.start
  val savedEnd: Long = selector.end
  var match: AssistantCitationRange? = if (
    savedStart in 0..MAX_SAFE_INTEGER && savedEnd in 0..MAX_SAFE_INTEGER &&
    savedEnd - savedStart == quote.length.toLong() &&
    savedEnd <= normalized.length &&
    normalized.substring(savedStart.toInt(), savedEnd.toInt()) == quote &&
    matchesContext(savedStart.toInt(), savedEnd.toInt())
  ) AssistantCitationRange(savedStart.toInt(), savedEnd.toInt()) else null
  var onlyQuote: AssistantCitationRange? = null
  var quoteCount = 0

  var start: Int = normalized.indexOf(quote)
  while (start != -1) {
    val end: Int = start + quote.length
    quoteCount += 1
    onlyQuote = AssistantCitationRange(start, end)
    if (matchesContext(start, end)) {
      if (match != null && match.start != start) return null
      match = AssistantCitationRange(start, end)
    }
    start = normalized.indexOf(quote, start + 1)
  }

  return match ?: if (quoteCount == 1) onlyQuote else null
}

/**
 * `rawTextOffset` (apps/web/src/lib/assistantTextSelection.ts): the offset in [text] for
 * [normalizedOffset] in its normalised form; a run of whitespace ends where its space does.
 */
fun rawTextOffset(text: String, normalizedOffset: Int): Int {
  var offset = 0
  for (match in JS_WORDS_AND_SPACES.findAll(text)) {
    val whitespace: Boolean = isJsWhitespace(match.value[0])
    val length: Int = if (whitespace) 1 else match.value.length
    if (normalizedOffset <= offset + length) {
      return match.range.first +
        (if (whitespace && normalizedOffset > offset) match.value.length
        else normalizedOffset - offset)
    }
    offset += length
  }
  return text.length
}

/** What a response's text looks like to a citation: its id and the text as rendered. */
data class AssistantResponseText(val messageId: String, val text: String)

/** Where a selection came from: the response and the selector that finds it again. */
data class AssistantSelectionSource(val messageId: String, val selector: AssistantTextSelector)

/**
 * The response [selected] was taken from, when exactly one of [responses] contains it exactly
 * once (whitespace collapsed, as the quote is matched later). Upstream reads the selection's
 * DOM range for this; Compose only tells which text is selected, so the text has to say.
 */
fun locateAssistantSelection(
  selected: String,
  responses: List<AssistantResponseText>,
): AssistantSelectionSource? {
  val needle: String = jsTrim(normalizeWhitespace(selected))
  if (needle.isEmpty()) return null
  var found: AssistantSelectionSource? = null
  var occurrences = 0
  for (response in responses) {
    val normalized: String = normalizeWhitespace(response.text)
    var at: Int = normalized.indexOf(needle)
    while (at != -1) {
      occurrences += 1
      if (occurrences > 1) return null
      val rawStart: Int = rawTextOffset(response.text, at)
      val rawEnd: Int = rawTextOffset(response.text, at + needle.length)
      found = createAssistantTextSelector(response.text, rawStart, rawEnd)
        ?.let { AssistantSelectionSource(response.messageId, it) }
      at = normalized.indexOf(needle, at + 1)
    }
  }
  return found
}

/**
 * The edit that saves [comment] on the chip at [start] to [end] of [text], or null when the
 * chip isn't [citation]'s link any more. The caret lands after the rewritten link.
 */
fun assistantCitationCommentEdit(
  text: String,
  start: Int,
  end: Int,
  citation: AssistantCitation,
  comment: String,
): ComposerPromptEdit? {
  if (start < 0 || end > text.length || start >= end) return null
  if (text.substring(start, end) != serializeAssistantCitation(citation)) return null
  val replacement: String =
    serializeAssistantCitation(withAssistantCitationComment(citation, comment))
  return ComposerPromptEdit(start, end, replacement, TextRange(start + replacement.length))
}

/** What closing the comment editor does, `AssistantCitationCommentDismissal`. */
sealed interface AssistantCitationCommentDismissal {
  data class Commit(val comment: String) : AssistantCitationCommentDismissal

  data object Close : AssistantCitationCommentDismissal

  data object KeepOpen : AssistantCitationCommentDismissal
}

/**
 * `resolveAssistantCitationCommentDismissal`: Escape and no draft close; an unchanged draft
 * closes; one over the limit keeps the editor open; anything else is saved.
 */
fun resolveAssistantCitationCommentDismissal(
  reason: String,
  draft: String?,
  savedComment: String?,
): AssistantCitationCommentDismissal {
  if (reason == "escape-key" || draft == null) return AssistantCitationCommentDismissal.Close
  if (jsTrim(draft) == jsTrim(savedComment ?: "")) return AssistantCitationCommentDismissal.Close
  if (draft.length > ASSISTANT_CITATION_MAX_COMMENT_LENGTH) {
    return AssistantCitationCommentDismissal.KeepOpen
  }
  return AssistantCitationCommentDismissal.Commit(draft)
}

/** Whether the cited response is in the loaded history, `CitedHistory`. */
enum class CitedHistory { LOADING, FOUND, FAILED }

/** `CitationPhase`: where the citation stands for the rows the timeline shows. */
sealed interface CitationPhase {
  data object Loading : CitationPhase

  data object Expanding : CitationPhase

  data class Ready(val rowId: String) : CitationPhase

  data object Failed : CitationPhase
}

/** `CitedThreadSnapshot.message`: what the cited id names in the thread. */
enum class CitedMessage { ASSISTANT, OTHER }

/** `CitedThreadSnapshot`: the cited thread as `loadCitedHistory` reads it. */
data class CitedThreadSnapshot(
  val message: CitedMessage?,
  val hasMoreHistory: Boolean,
  val loadFailed: Boolean = false,
)

/** `CitedHistoryOutcome`. */
sealed interface CitedHistoryOutcome {
  data object Found : CitedHistoryOutcome

  data class Failed(val title: String, val description: String) : CitedHistoryOutcome

  data object Aborted : CitedHistoryOutcome
}

/** What one page of history did, `loadEarlierHistory`'s answer. */
enum class HistoryPageResult { LOADED, NOOP, ERROR }

private const val MAX_CITATION_PAGES: Int = 20

private val COULD_NOT_LOAD = CitedHistoryOutcome.Failed(
  title = "Could not load the cited response",
  description = "Load earlier turns, then click the citation to try again. Your saved quote " +
    "is unchanged.",
)

private val UNAVAILABLE = CitedHistoryOutcome.Failed(
  title = "The cited response is unavailable",
  description = "It may have been removed. The selected text is still saved in your citation.",
)

/** The item [messageId] names, `citedThreadSnapshot`'s find over the visible turn items. */
fun citedTurnItem(items: List<TurnItem>, messageId: String): TurnItem? = items.firstOrNull { item ->
  (item is TurnItem.AssistantMessage && item.messageId == messageId) ||
    (item is TurnItem.UserMessage && item.messageId == messageId)
}

/** `citedThreadSnapshot`'s `message` for a loaded thread, with no history to page. */
fun citedThreadSnapshot(items: List<TurnItem>, messageId: String): CitedThreadSnapshot {
  val item: TurnItem? = citedTurnItem(items, messageId)
  return CitedThreadSnapshot(
    message = when (item) {
      null -> null
      is TurnItem.UserMessage -> CitedMessage.OTHER
      else -> CitedMessage.ASSISTANT
    },
    hasMoreHistory = false,
  )
}

/**
 * `loadCitedHistory`: pages history toward the cited message until it is loaded, the thread
 * runs out of history, or loading fails. [readThread] answers once the thread detail settles,
 * or null when the activation is abandoned.
 */
suspend fun loadCitedHistory(
  readThread: suspend () -> CitedThreadSnapshot?,
  loadThrough: suspend () -> HistoryPageResult,
): CitedHistoryOutcome {
  var attempts = 0
  while (true) {
    val thread: CitedThreadSnapshot = readThread() ?: return CitedHistoryOutcome.Aborted
    if (thread.loadFailed) return COULD_NOT_LOAD
    if (thread.message == CitedMessage.ASSISTANT) return CitedHistoryOutcome.Found
    if (thread.message == CitedMessage.OTHER) {
      return CitedHistoryOutcome.Failed(
        title = "The citation does not refer to an assistant response",
        description = "The selected text is still saved in your citation.",
      )
    }
    if (!thread.hasMoreHistory) return UNAVAILABLE
    if (attempts >= MAX_CITATION_PAGES) return COULD_NOT_LOAD
    when (loadThrough()) {
      HistoryPageResult.ERROR -> return COULD_NOT_LOAD
      // A noop page means the store has nothing older to load (no cursor, or the thread is
      // gone), so re-reading would only spin on the same snapshot.
      HistoryPageResult.NOOP -> return UNAVAILABLE
      HistoryPageResult.LOADED -> attempts += 1
    }
  }
}

/** `resolveCitationPhase`: the cited item among [items], then its row among [rowIds]. */
fun resolveCitationPhase(
  history: CitedHistory,
  messageId: String,
  items: List<TurnItem>,
  rowIds: Collection<String>,
): CitationPhase {
  if (history == CitedHistory.FAILED) return CitationPhase.Failed
  // The history store can hold the message a render before the entries do.
  val source: TurnItem = citedTurnItem(items, messageId) ?: return CitationPhase.Loading
  if (source is TurnItem.UserMessage) return CitationPhase.Failed
  return if (source.id in rowIds) CitationPhase.Ready(source.id) else CitationPhase.Expanding
}
