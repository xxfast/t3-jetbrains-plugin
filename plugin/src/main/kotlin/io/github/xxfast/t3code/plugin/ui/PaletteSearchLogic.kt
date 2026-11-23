package io.github.xxfast.t3code.plugin.ui

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

// A port of packages/shared/src/paletteSearch.ts: how the command palette ranks commands,
// projects and threads. Message search, highlighting and open history are left out; the
// plugin has no message rows and no record of opens or picks.

/** `SearchField`: [text] folded one UTF-16 unit per source unit, [wordStarts] where words start. */
private class SearchField(val text: String, val wordStarts: BooleanArray) {
  fun startsAt(index: Int): Boolean = wordStarts.getOrElse(index) { false }
}

/** `SearchRange`. */
data class SearchRange(val start: Int, val end: Int)

private const val NONE: Int = -1

private fun isLetter(codePoint: Int): Boolean = codePoint != NONE && Character.isLetter(codePoint)

private fun isNumber(codePoint: Int): Boolean = codePoint != NONE &&
  when (Character.getType(codePoint)) {
    Character.DECIMAL_DIGIT_NUMBER.toInt(),
    Character.LETTER_NUMBER.toInt(),
    Character.OTHER_NUMBER.toInt(),
    -> true

    else -> false
  }

/** `ALPHANUMERIC`, `[\p{L}\p{N}]`. */
private fun isAlphanumeric(codePoint: Int): Boolean = isLetter(codePoint) || isNumber(codePoint)

private fun isLowercase(codePoint: Int): Boolean =
  codePoint != NONE && Character.getType(codePoint) == Character.LOWERCASE_LETTER.toInt()

private fun isUppercase(codePoint: Int): Boolean =
  codePoint != NONE && Character.getType(codePoint) == Character.UPPERCASE_LETTER.toInt()

/** `SYMBOL`, `\p{So}`: emoji and other symbols start words too. */
private fun isSymbol(codePoint: Int): Boolean =
  codePoint != NONE && Character.getType(codePoint) == Character.OTHER_SYMBOL.toInt()

private fun isApostrophe(codePoint: Int): Boolean =
  codePoint == '\''.code || codePoint == '’'.code

private fun isAlphanumeric(char: Char): Boolean = isAlphanumeric(char.code)

private val COMBINING_MARKS: Regex = Regex("\\p{M}")

private fun foldCharacter(character: String): String =
  // A typed straight apostrophe finds a curly one: iOS keyboards type "’"
  Normalizer.normalize(character, Normalizer.Form.NFKD)
    .replace(COMBINING_MARKS, "")
    .lowercase()
    .replaceFirst("ς", "σ")
    .replaceFirst(Regex("[‘’]"), "'")

/**
 * `foldInPlace`: case and accents folded one UTF-16 unit at a time, so offsets and word starts
 * still read from the source. A letter that folds to more or less than one unit stays.
 */
private fun foldInPlace(text: String): String = buildString(text.length) {
  for (char in text) {
    if (char.code < 0x80) {
      append(char)
      continue
    }
    val folded: String = foldCharacter(char.toString())
    if (folded.length == 1) append(folded) else append(char)
  }
}.lowercase()

/** `isCjk`: Chinese and Japanese text has no spaces, so each ideograph or kana starts a word. */
private fun isCjk(codePoint: Int): Boolean =
  codePoint in 0x3040..0x30ff || codePoint in 0x3400..0x4dbf ||
    codePoint in 0x4e00..0x9fff || codePoint in 0xf900..0xfaff

/**
 * `isWordStart`: after a non-letter, at a camelCase or digit boundary, or at any Chinese or
 * Japanese character. [NONE] stands in for upstream's "" at either end.
 */
private fun isWordStart(beforePrevious: Int, previous: Int, character: Int, next: Int): Boolean {
  // "Julius’s": a possessive or contraction does not start a word
  val afterApostrophe: Boolean = isApostrophe(previous) && isAlphanumeric(beforePrevious)
  return (isAlphanumeric(character) || isSymbol(character)) &&
    !afterApostrophe &&
    (
      previous == NONE ||
        !isAlphanumeric(previous) ||
        (isLowercase(previous) && isUppercase(character)) ||
        // The last capital of an acronym starts the next word: "JSONSchema"
        (isUppercase(previous) && isUppercase(character) && isLowercase(next)) ||
        isNumber(previous) != isNumber(character) ||
        isCjk(character)
      )
}

/** `foldSearchField`. Upstream caches these per source; the plugin's lists are small. */
private fun prepareSearchField(source: String): SearchField {
  val wordStarts = BooleanArray(source.length)
  val codePoints: IntArray = source.codePoints().toArray()
  var index = 0
  for ((position, character) in codePoints.withIndex()) {
    val beforePrevious: Int = codePoints.getOrElse(position - 2) { NONE }
    val previous: Int = codePoints.getOrElse(position - 1) { NONE }
    val next: Int = codePoints.getOrElse(position + 1) { NONE }
    if (isWordStart(beforePrevious, previous, character, next)) wordStarts[index] = true
    index += Character.charCount(character)
  }
  return SearchField(foldInPlace(source), wordStarts)
}

// Quotes around a pasted query: "fix sidebar"
private val WRAPPING_QUOTES: Regex = Regex("^\\s*[\"'`“”‘’]+|[\"'`“”‘’]+\\s*$")
private val WHITESPACE: Regex = Regex("(?U)\\s+")

/** `foldSearchQuery`: folded, whitespace collapsed; empty when there's nothing to match. */
fun foldSearchQuery(query: String): String =
  foldInPlace(Normalizer.normalize(query.replace(WRAPPING_QUOTES, ""), Normalizer.Form.NFC))
    .split(WHITESPACE)
    .filter { it.isNotEmpty() }
    .joinToString(" ")

private fun wordEnd(field: SearchField, index: Int): Int {
  var end: Int = index + 1
  while (end < field.text.length && !field.startsAt(end) && isAlphanumeric(field.text[end])) end++
  return end
}

/** `withinOneEdit`: one substitution, insertion, deletion or swap; with [swapOnly], a swap. */
private fun withinOneEdit(left: String, right: String, swapOnly: Boolean): Boolean {
  if (abs(left.length - right.length) > (if (swapOnly) 0 else 1)) return false
  var index = 0
  while (index < left.length && index < right.length && left[index] == right[index]) index++
  val restLeft: String = left.substring(index)
  val restRight: String = right.substring(index)
  val swapped: Boolean = restLeft.length > 1 && restRight.length > 1 &&
    restLeft[0] == restRight[1] &&
    restLeft[1] == restRight[0] &&
    restLeft.substring(2) == restRight.substring(2)
  if (swapOnly) return swapped
  return swapped ||
    restLeft == restRight ||
    restLeft.drop(1) == restRight.drop(1) ||
    restLeft.drop(1) == restRight ||
    restLeft == restRight.drop(1)
}

private const val WHOLE_WORD: Double = 1.0

// The bonus for a field equal to the whole query lifts a whole word to this
private const val WHOLE_NAME: Double = 1.5
private const val MID_WORD: Double = 0.3
private const val TYPO: Double = 0.45

// Whole words typed together are exact, so they rank with typos and above mid-word hits, though
// below a match at a word start
private const val JOINED_WORDS: Double = 0.6

/** `TokenMatch`: [letters] are the separate ranges of words typed together. */
private data class TokenMatch(
  val score: Double,
  val start: Int,
  val end: Int,
  val letters: List<SearchRange>? = null,
)

/**
 * `matchToken`. Mid-word hits need four or more characters and [midWord], so "del" doesn't find
 * "model". Typos keep the first letter except for swaps, and numbers never match with a typo.
 */
private fun matchToken(
  field: SearchField,
  token: String,
  typos: Boolean,
  isPrimary: Boolean,
  midWord: Boolean,
): TokenMatch? {
  if (token.isEmpty()) return null
  var best: TokenMatch? = null
  // A token that opens with punctuation (".ts") brings its own boundary, as in messages
  val ownBoundary: Boolean = !isAlphanumeric(token[0].code) && !isSymbol(token[0].code)
  var index: Int = field.text.indexOf(token)
  while (index != -1) {
    if (field.startsAt(index) || ownBoundary) {
      // Whole when the match ends where a word ends: "t3c" is a prefix of "t3code", ".ts" whole
      // in "index.ts" but a prefix in "parser.tsx"
      val end: Int = index + token.length
      val whole: Boolean = end >= field.text.length ||
        field.startsAt(end) ||
        !isAlphanumeric(field.text[end])
      var runEnd: Int = end
      while (runEnd < field.text.length && isAlphanumeric(field.text[runEnd])) runEnd++
      val score: Double =
        if (whole) WHOLE_WORD else 0.7 + (0.2 * token.length) / (runEnd - index)
      if (best == null || score > best.score) best = TokenMatch(score, index, index + token.length)
      if (score == WHOLE_WORD) return best
    } else if (midWord && token.length >= 4 && best == null) {
      best = TokenMatch(MID_WORD, index, index + token.length)
    }
    index = field.text.indexOf(token, index + 1)
  }
  // Joined words are exact, so they count without the typo pass: a strong match elsewhere must
  // not hide "VS Code" for "vscode"
  if ((best == null || best.score <= MID_WORD) && isPrimary) {
    matchJoinedWords(field, token)?.let { return it }
  }
  if ((best != null && best.score > MID_WORD) || !typos || token.length < 3) return best
  // Numbers skip typos to keep pull requests distinct. Words with digits ("t3code") don't
  if (token.codePoints().anyMatch(::isLetter)) {
    for (start in field.text.indices) {
      if (!field.startsAt(start)) continue
      // People rarely mistype the first letter, so a typo keeps it, unless it swaps the first
      // two of a longer word ("ing" is not "nig...")
      val first: Char = field.text[start]
      val firstLetterKept: Boolean = first == token[0] ||
        (token.length > 3 && first == token[1] && field.text.getOrNull(start + 1) == token[0])
      if (!firstLetterKept) continue
      // The whole run, across camelCase joins: "githbu" is "GitHub"
      var runEnd: Int = start + 1
      while (runEnd < field.text.length && isAlphanumeric(field.text[runEnd])) runEnd++
      val word: String = field.text.substring(start, runEnd)
      // Short tokens forgive a swapped pair or one missing letter ("srv" for "serv..."); any
      // other edit of a three- or four-letter word matches too much ("cron" finds every "con")
      val short: Boolean = token.length <= 4
      // The same length first, so "githbu" highlights all of "GitHub"
      val lengths: List<Int> =
        if (short) listOf(token.length, token.length + 1)
        else listOf(token.length, token.length - 1, token.length + 1)
      for (length in lengths) {
        if (length > word.length) continue
        val prefix: String = word.substring(0, length)
        if (withinOneEdit(token, prefix, short && length == token.length)) {
          return TokenMatch(TYPO, start, start + length)
        }
      }
    }
  }
  return best
}

/**
 * `matchJoinedWords`. Short words followed by a short prefix are noise inside a title ("inth" in
 * "in thread"); they count at its start ("t3co"), before three letters ("gomod"), or whole
 * ("vscode").
 */
private fun matchJoinedWords(field: SearchField, token: String): TokenMatch? {
  val firstWordStart: Int = field.wordStarts.indexOfFirst { it }
  var start: Int = field.text.indexOf(token[0])
  while (start != -1) {
    if (field.startsAt(start)) {
      val runs: MutableList<SearchRange> = mutableListOf()
      var at: Int = start
      var rest: String = token
      while (rest.isNotEmpty() && at < field.text.length) {
        val end: Int = wordEnd(field, at)
        if (rest.length <= end - at && field.text.startsWith(rest, at)) {
          runs += SearchRange(at, at + rest.length)
          rest = ""
        } else if (rest.startsWith(field.text.substring(at, end))) {
          runs += SearchRange(at, end)
          rest = rest.substring(end - at)
          at = end
          while (at < field.text.length && !field.startsAt(at)) at++
        } else {
          break
        }
      }
      val last: SearchRange? = runs.lastOrNull()
      val joined: Boolean = rest.isEmpty() && last != null && runs.size >= 2 && (
        last.end == wordEnd(field, last.start) ||
          last.end - last.start >= 3 ||
          start == firstWordStart ||
          runs.dropLast(1).all { run -> run.end - run.start >= 3 }
        )
      if (joined) return TokenMatch(JOINED_WORDS, start, last!!.end, runs)
    }
    start = field.text.indexOf(token[0], start + 1)
  }
  return null
}

/**
 * `WeightedSearchField`. [wholeWords]: only a whole word counts. [keyword]: only a word start,
 * without typos. [context]: where the thread lives; it helps but never makes a match strong.
 * [midWord]: a token of four or more letters may match inside a word, thread titles only.
 */
data class WeightedSearchField(
  val value: String,
  val weight: Double,
  val wholeWords: Boolean = false,
  val keyword: Boolean = false,
  val context: Boolean = false,
  val midWord: Boolean = false,
)

/**
 * `SearchFieldsMatch`. [quality] runs from about 0.3 (inside a word) to 1.5 (exact title).
 * [wholeWords]: every token of three or more characters matched a whole word at full weight.
 * [strong]: every token matched at a word start, without a typo.
 */
data class SearchFieldsMatch(
  val quality: Double,
  val wholeWords: Boolean,
  val strong: Boolean,
  val primaryRanges: List<SearchRange>,
)

private val FILLER_WORDS: Set<String> =
  setOf("a", "an", "and", "for", "in", "of", "on", "the", "to", "with")

/** `mergeRanges`: sorted, overlapping ranges joined. */
private fun mergeRanges(ranges: List<SearchRange>): List<SearchRange> {
  val merged: MutableList<SearchRange> = mutableListOf()
  for (range in ranges.sortedBy { it.start }) {
    val last: SearchRange? = merged.lastOrNull()
    if (last != null && range.start <= last.end) {
      merged[merged.lastIndex] = SearchRange(last.start, max(last.end, range.end))
    } else {
      merged += range
    }
  }
  return merged
}

/**
 * `matchSearchFields`: every query token must match some field. Quality is the mean of each
 * token's best weighted match, plus a bonus when the first field holds the whole query as a
 * phrase or equals it. Filler words in a phrase-style query count where they match but aren't
 * required.
 */
fun matchSearchFields(
  normalizedQuery: String,
  fields: List<WeightedSearchField>,
  typos: Boolean = false,
): SearchFieldsMatch? {
  if (normalizedQuery.isEmpty()) return null
  val primarySource: String? = fields.firstOrNull()?.value?.takeIf { it.isNotEmpty() }
  // An empty token would match everywhere
  val tokens: List<String> = normalizedQuery.split(" ").filter { it.isNotEmpty() }
  if (tokens.isEmpty()) return null
  val fillerOptional: Boolean = tokens.any { it !in FILLER_WORDS }
  // Upstream's fold cache hands the same field to equal sources, so the primary is by value
  val prepared: Map<String, SearchField> =
    fields.map { it.value }.distinct().associateWith(::prepareSearchField)
  val primary: SearchField? = primarySource?.let(prepared::getValue)
  val primaryRanges: MutableList<SearchRange> = mutableListOf()
  var total = 0.0
  var counted = 0
  var notWhole = false
  var strong = true
  for (token in tokens) {
    var best = 0.0
    var bestPrimary: TokenMatch? = null
    var atWordStart = false
    for (weighted in fields) {
      if (weighted.value.isEmpty()) continue
      val field: SearchField = prepared.getValue(weighted.value)
      val isPrimary: Boolean = field === primary
      if (best >= weighted.weight && !isPrimary && atWordStart) continue
      val fieldTypos: Boolean = typos && !weighted.keyword
      // Joined words only count in the name
      val match: TokenMatch = matchToken(field, token, fieldTypos, isPrimary, weighted.midWord)
        ?: continue
      val minimum: Double = when {
        weighted.wholeWords -> WHOLE_WORD
        weighted.keyword -> 0.7
        else -> 0.0
      }
      if (match.score < minimum) continue
      if (isPrimary) bestPrimary = match
      if (match.score >= 0.7 && !weighted.context) atWordStart = true
      if (match.score * weighted.weight > best) best = match.score * weighted.weight
    }
    if (best == 0.0) {
      if (fillerOptional && token in FILLER_WORDS) continue
      return null
    }
    strong = strong && atWordStart
    if (bestPrimary != null) {
      primaryRanges +=
        bestPrimary.letters ?: listOf(SearchRange(bestPrimary.start, bestPrimary.end))
    }
    total += best
    counted += 1
    // Optional filler never decides the whole-word tier; a query of only filler never earns it
    notWhole = if (token in FILLER_WORDS) {
      notWhole || !fillerOptional
    } else {
      notWhole || token.length < PICK_PREFIX_MIN_LENGTH || best < WHOLE_WORD
    }
  }
  var quality: Double = total / counted
  if (primary != null) {
    if (primary.text == normalizedQuery) {
      quality += WHOLE_NAME - WHOLE_WORD
    } else if (tokens.size > 1 && primary.text.contains(normalizedQuery)) {
      quality += 0.25
    }
  }
  return SearchFieldsMatch(quality, !notWhole, strong, mergeRanges(primaryRanges))
}

private const val DAY_MS: Long = 24L * 60 * 60 * 1000

/** `SEARCH_RECENCY_HALF_LIFE_MS`: activity recency halves every two weeks. */
const val SEARCH_RECENCY_HALF_LIFE_MS: Long = 14 * DAY_MS

private fun decay(ageMs: Long): Double =
  2.0.pow(-max(0L, ageMs).toDouble() / SEARCH_RECENCY_HALF_LIFE_MS)

/** `ThreadSearchSubject`'s pull requests: [references] match only by the whole query. */
data class ThreadSearchPullRequest(
  val number: Long,
  val title: String? = null,
  val references: List<String> = emptyList(),
)

/**
 * `ThreadSearchSubject`. [activityAt] is the latest user activity in epoch ms. Upstream also
 * carries `opens`, the server's open and pick history; the plugin records none, so it's absent.
 */
data class ThreadSearchSubject(
  val id: String? = null,
  val title: String,
  val branch: String? = null,
  val projectTitle: String? = null,
  val environmentLabel: String? = null,
  val pullRequests: List<ThreadSearchPullRequest> = emptyList(),
  val activityAt: Long? = null,
)

// Use reorders matches of about the same quality but never turns a mid-word hit on a busy
// thread into a better result than a whole word on a quiet one
private const val USE_BOOST_LIMIT: Double = 2.5

/**
 * `threadUsageBoost`: 1 for a stale thread, about 2 for one active today. Upstream adds up to
 * 0.5 more for opens; without open history that term is always zero.
 */
private fun threadUsageBoost(thread: ThreadSearchSubject, now: Long): Double {
  val recency: Double = thread.activityAt?.let { decay(now - it) } ?: 0.0
  val opens = 0.0
  return min(USE_BOOST_LIMIT, 1 + recency + 0.5 * log2(1 + opens))
}

private const val REFERENCE_PREFIX_MIN: Int = 8

// A number is never cut short: ".../pull/2288" is not pull request 22889
private fun notCut(text: String, end: Int): Boolean = !isNumber(text.getOrNull(end)?.code ?: NONE)

/**
 * `matchReference`: ids and URLs have many word starts, so they need a long prefix of the query,
 * or any long part holding a digit.
 */
private fun matchReference(
  normalizedQuery: String,
  thread: ThreadSearchSubject,
): SearchFieldsMatch? {
  if (normalizedQuery.length < REFERENCE_PREFIX_MIN) return null
  val anywhere: Boolean = normalizedQuery.codePoints().anyMatch(::isNumber)
  fun matches(reference: String): Boolean {
    val folded: String = reference.lowercase()
    val at: Int = folded.indexOf(normalizedQuery)
    // A pasted link may go on past the reference: ".../pull/22889/files"
    return if (anywhere) {
      (at != -1 && notCut(folded, at + normalizedQuery.length)) ||
        (normalizedQuery.startsWith(folded) && notCut(normalizedQuery, folded.length))
    } else {
      at == 0
    }
  }
  val matched: Boolean = (thread.id != null && thread.id.isNotEmpty() && matches(thread.id)) ||
    thread.pullRequests.any { pullRequest -> pullRequest.references.any(::matches) }
  if (!matched) return null
  return SearchFieldsMatch(0.6, wholeWords = false, strong = true, emptyList())
}

// The start of a picked query counts from three letters
private const val PICK_PREFIX_MIN_LENGTH: Int = 3

/** A match [rankSearchGroups] can sort: `rankSearchGroups`' `M`. */
sealed interface PaletteSearchMatch {
  /** Match quality times use; what results sort by. */
  val score: Double
  val quality: Double
  val strong: Boolean
  val wholeWords: Boolean?
  val groupQuality: Double?
  val pickedAt: Long?
  val pickedExactly: Boolean
  val ranges: List<SearchRange>
  val explain: (() -> SearchMatchHint?)?
}

/** `ThreadSearchMatch`. Never picked: the plugin has no pick history. */
data class ThreadSearchMatch(
  override val score: Double,
  override val quality: Double,
  override val wholeWords: Boolean,
  override val strong: Boolean,
  override val ranges: List<SearchRange>,
  override val explain: (() -> SearchMatchHint?)? = null,
  override val groupQuality: Double,
  override val pickedAt: Long? = null,
  override val pickedExactly: Boolean = false,
) : PaletteSearchMatch

/** `SearchMatchHint`: why a thread matched when its title shows no match. */
data class SearchMatchHint(
  val field: String,
  val label: String,
  val text: String,
  val ranges: List<SearchRange>,
)

private data class HintCandidate(val field: String, val label: String, val text: String?)

// Most threads' branches start with the app's worktree prefix ("t3/", and "t3code/" before it,
// "t3-<hex>" when a "t3" branch blocks nested refs), so "t3 connect" would match nearly every
// thread. Only before more text, so typing "t3/" doesn't empty the list for a keystroke
private const val WORKTREE_BRANCH_PREFIX: String = "t3"
private val WORKTREE_BRANCH_PREFIX_PATTERN: Regex = Regex(
  "^(?:(?:$WORKTREE_BRANCH_PREFIX|t3code)/(?=\\S)|$WORKTREE_BRANCH_PREFIX-(?=[0-9a-f]{8}$))",
)

// The flat prefix anywhere in a query, while its hex is still being typed
private val FLAT_BRANCH_QUERY_PREFIX_PATTERN: Regex =
  Regex("(^| )$WORKTREE_BRANCH_PREFIX-(?=[0-9a-f]{1,8}(?: |$))")

/** `searchableBranch`: the branch without the app's worktree prefix. */
fun searchableBranch(branch: String?): String? =
  if (branch.isNullOrEmpty()) null else branch.replaceFirst(WORKTREE_BRANCH_PREFIX_PATTERN, "")

/**
 * `matchHint`: the first field that holds the whole query, else, past the words the project or
 * environment holds, the first that holds the rest.
 */
private fun matchHint(
  normalizedQuery: String,
  thread: ThreadSearchSubject,
  typos: Boolean,
): SearchMatchHint? {
  val candidates: List<HintCandidate> = thread.pullRequests.map { pullRequest ->
    val title: String = pullRequest.title?.takeIf { it.isNotEmpty() }?.let { " $it" }.orEmpty()
    HintCandidate("pull-request", "PR", "#${pullRequest.number}$title")
  } + listOf(
    HintCandidate("branch", "Branch", searchableBranch(thread.branch)),
    HintCandidate("project", "Project", thread.projectTitle),
    HintCandidate("environment", "Environment", thread.environmentLabel),
  )
  fun holds(text: String, query: String): List<SearchRange>? =
    matchSearchFields(query, listOf(WeightedSearchField(text, 1.0)), typos)?.primaryRanges
  fun hintFor(query: String): SearchMatchHint? {
    for ((field, label, text) in candidates) {
      if (text.isNullOrEmpty()) continue
      val ranges: List<SearchRange> = holds(text, query) ?: continue
      return SearchMatchHint(field, label, text, ranges)
    }
    return null
  }
  hintFor(normalizedQuery)?.let { return it }
  val contexts: List<String> =
    listOfNotNull(thread.projectTitle, thread.environmentLabel).filter { it.isNotEmpty() }
  val rest: String = normalizedQuery.split(" ")
    .filter { token -> contexts.none { text -> holds(text, token) != null } }
    .joinToString(" ")
  return if (rest.isNotEmpty() && rest != normalizedQuery) hintFor(rest) else null
}

/**
 * `threadSearchFields`: titles and pull request numbers count fully, pull request titles and
 * branches less, project and environment names least.
 */
fun threadSearchFields(thread: ThreadSearchSubject): List<WeightedSearchField> {
  val fields: MutableList<WeightedSearchField> =
    mutableListOf(WeightedSearchField(thread.title, 1.0, midWord = true))
  for (pullRequest in thread.pullRequests) {
    fields += WeightedSearchField("#${pullRequest.number}", 1.0)
    if (!pullRequest.title.isNullOrEmpty()) fields += WeightedSearchField(pullRequest.title, 0.5)
  }
  searchableBranch(thread.branch)?.takeIf { it.isNotEmpty() }?.let { branch ->
    fields += WeightedSearchField(branch, 0.6)
  }
  if (!thread.projectTitle.isNullOrEmpty()) {
    fields += WeightedSearchField(thread.projectTitle, 0.25, context = true)
  }
  if (!thread.environmentLabel.isNullOrEmpty()) {
    fields += WeightedSearchField(thread.environmentLabel, 0.25, context = true)
  }
  return fields
}

private val PULL_REQUEST_PREFIX: Regex = Regex("^(?:pr|pull request|pull)\\s*(?=#?\\d)")
private val HASH_PREFIX: Regex = Regex("^#\\s*")

/** `threadFieldQuery`: pull request prefixes and the worktree prefix off, to match the fields. */
fun threadFieldQuery(normalizedQuery: String): String = normalizedQuery
  .replaceFirst(PULL_REQUEST_PREFIX, "")
  .replaceFirst(HASH_PREFIX, "")
  .replaceFirst(WORKTREE_BRANCH_PREFIX_PATTERN, "")
  .replace(FLAT_BRANCH_QUERY_PREFIX_PATTERN, "$1")

/**
 * `scoreThreadSearch`: a thread for a normalized query, or null when it doesn't match. A row whose
 * title shows no match must say why, so a multi-word match spread over unrelated fields is left
 * out. Upstream's `picks` option has nothing to act on here.
 */
fun scoreThreadSearch(
  normalizedQuery: String,
  thread: ThreadSearchSubject,
  now: Long,
  typos: Boolean = false,
): ThreadSearchMatch? {
  val fields: List<WeightedSearchField> = threadSearchFields(thread)
  val fieldQuery: String = threadFieldQuery(normalizedQuery)
  val fieldMatch: SearchFieldsMatch? = matchSearchFields(fieldQuery, fields, typos)
  val referenceMatch: SearchFieldsMatch? =
    if (fieldMatch == null) matchReference(normalizedQuery, thread) else null
  val match: SearchFieldsMatch = fieldMatch ?: referenceMatch ?: return null
  val titleShowsMatch: Boolean = match.primaryRanges.isNotEmpty()
  val checkHint: Boolean = !titleShowsMatch && referenceMatch == null && fieldQuery.contains(" ")
  val checkedHint: SearchMatchHint? = if (checkHint) matchHint(fieldQuery, thread, typos) else null
  if (checkHint && checkedHint == null) return null
  val explain: (() -> SearchMatchHint?)? = if (titleShowsMatch) null else {
    {
      if (referenceMatch != null) {
        SearchMatchHint("reference", "ID or link", normalizedQuery, emptyList())
      } else {
        checkedHint ?: matchHint(fieldQuery, thread, typos)
      }
    }
  }
  return ThreadSearchMatch(
    score = match.quality * threadUsageBoost(thread, now),
    quality = match.quality,
    wholeWords = match.wholeWords,
    // A thread's whole title never lifts its group over a command or project of that name:
    // every new thread is titled "New thread" for a while
    groupQuality = min(match.quality, WHOLE_NAME - 0.01),
    strong = match.strong,
    ranges = match.primaryRanges,
    explain = explain,
  )
}

/** `threadRecentUse`: the user's last message; upstream also counts their last open. */
fun threadRecentUse(thread: ThreadSearchSubject): Long = thread.activityAt ?: 0

/** `PALETTE_THREAD_LIMIT`. */
const val PALETTE_THREAD_LIMIT: Int = 20

/** `PALETTE_SECONDARY_LIMIT`: next to matching threads, other groups show their best few. */
const val PALETTE_SECONDARY_LIMIT: Int = 3

/** `matchClass`: whole words and prefixes share a class, so "Compact" keeps "Compaction". */
private fun matchClass(quality: Double): Int = when {
  quality >= WHOLE_NAME -> 3
  quality >= 0.7 -> 2
  quality >= 0.4 -> 1
  else -> 0
}

/** `RankedSearchItem`. */
data class RankedSearchItem<T, M : PaletteSearchMatch>(val item: T, val match: M)

/** One group of `rankSearchGroups`' answer. */
data class RankedSearchGroup<G, T, M : PaletteSearchMatch>(
  val group: G,
  val ranked: List<RankedSearchItem<T, M>>,
)

/**
 * `rankSearchGroups`: groups by match class, so typing stays stable and use doesn't outweigh an
 * equal command. Typos are tried only when nothing matched strongly.
 */
fun <G, T, M : PaletteSearchMatch> rankSearchGroups(
  groups: List<Pair<G, List<T>>>,
  score: (item: T, typos: Boolean, group: G) -> M?,
): List<RankedSearchGroup<G, T, M>> {
  fun rank(typos: Boolean): List<RankedSearchGroup<G, T, M>> = groups.map { (group, items) ->
    RankedSearchGroup(
      group,
      items.mapNotNull { item -> score(item, typos, group)?.let { RankedSearchItem(item, it) } },
    )
  }
  var ranked: List<RankedSearchGroup<G, T, M>> = rank(typos = false)
  if (ranked.none { entry -> entry.ranked.any { it.match.strong } }) ranked = rank(typos = true)
  // Use can't lift a project-only match above a title match or cross match classes. Picks
  // reorder word matches, keeping typos and mid-word hits below them
  fun wordMatch(match: M): Int = min(matchClass(match.quality), 2)
  fun exactPickAt(match: M): Long = if (match.pickedExactly) match.pickedAt ?: 0 else 0
  // Use reorders whole words or prefixes among themselves, never a prefix above a whole word
  fun wholeWord(match: M): Int = if (match.wholeWords ?: (match.quality >= WHOLE_WORD)) 1 else 0
  val order: Comparator<RankedSearchItem<T, M>> = compareByDescending<RankedSearchItem<T, M>> {
    wordMatch(it.match)
  }
    .thenByDescending { exactPickAt(it.match) }
    .thenByDescending { matchClass(it.match.quality) }
    .thenByDescending { it.match.pickedAt ?: 0 }
    .thenByDescending { wholeWord(it.match) }
    .thenByDescending { it.match.score }
  return ranked
    .mapIndexedNotNull { index, entry ->
      if (entry.ranked.isEmpty()) return@mapIndexedNotNull null
      val best: Int = entry.ranked.maxOf { matchClass(it.match.groupQuality ?: it.match.quality) }
      Triple(entry.copy(ranked = entry.ranked.sortedWith(order)), best, index)
    }
    .sortedWith(compareByDescending<Triple<RankedSearchGroup<G, T, M>, Int, Int>> { it.second }
      .thenBy { it.third })
    .map { it.first }
}

/** `SearchTermsMatch`: [groupQuality] is what its group ranks by, when lower. */
data class SearchTermsMatch(
  override val score: Double,
  override val quality: Double,
  override val groupQuality: Double? = null,
  override val strong: Boolean,
  override val ranges: List<SearchRange>,
) : PaletteSearchMatch {
  override val wholeWords: Boolean? get() = null
  override val pickedAt: Long? get() = null
  override val pickedExactly: Boolean get() = false
  override val explain: (() -> SearchMatchHint?)? get() = null
}

private const val KEYWORD_QUALITY: Double = 0.65

// Below this, keyword prefixes match too much: "co" or "pro" would list most settings. A short
// query still matches a keyword it equals ("pr")
private const val KEYWORD_QUERY_MIN_LENGTH: Int = 4

/**
 * `scoreSearchTerms`: the first term is the name, the rest keywords that count less, so hidden
 * terms can't lift a group above a matching name. Short queries need whole keywords.
 */
fun scoreSearchTerms(
  normalizedQuery: String,
  terms: List<String>,
  typos: Boolean = false,
): SearchTermsMatch? {
  // Filler words ("the ci") don't make a short query long
  val meaningful: String =
    normalizedQuery.split(" ").filter { it !in FILLER_WORDS }.joinToString(" ")
  val short: Boolean = meaningful.ifEmpty { normalizedQuery }.length < KEYWORD_QUERY_MIN_LENGTH
  val fields: List<WeightedSearchField> = terms.mapIndexed { index, value ->
    if (index == 0) {
      WeightedSearchField(value, 1.0)
    } else {
      // An alias typed in full ("pr") is deliberate, above a mere name prefix
      WeightedSearchField(value, if (short) 0.8 else 0.6, wholeWords = short, keyword = true)
    }
  }
  val match: SearchFieldsMatch = matchSearchFields(normalizedQuery, fields, typos) ?: return null
  return SearchTermsMatch(
    score = match.quality,
    quality = match.quality,
    // Below the word-start class: a match only in hidden keywords must not put its group above a
    // result whose name matches
    groupQuality =
      if (match.primaryRanges.isNotEmpty()) null else min(match.quality, KEYWORD_QUALITY),
    strong = match.strong,
    ranges = match.primaryRanges,
  )
}
