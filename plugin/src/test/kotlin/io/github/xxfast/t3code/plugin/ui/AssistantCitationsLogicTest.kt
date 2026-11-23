package io.github.xxfast.t3code.plugin.ui

import io.github.xxfast.t3code.protocol.generated.TurnItem
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class AssistantCitationsLogicTest {
  private val citation = AssistantCitation(
    environmentId = "env_fixture",
    threadId = "thr_01JC4A1F0QWMIGRATE",
    messageId = "msg_a1",
    text = "store the codec & the key",
    start = 15,
    end = 40,
    prefix = "The plan is to ",
    suffix = " under one name",
  )

  @Test
  fun `format and parse round trip, with and without a comment`() {
    assertEquals(citation, parseAssistantCitationHref(formatAssistantCitationHref(citation)))
    val commented: AssistantCitation = citation.copy(comment = "why both? 🤔")
    val href: String = formatAssistantCitationHref(commented)
    assertTrue(href.startsWith("t3-citation://v1/env_fixture/thr_01JC4A1F0QWMIGRATE/msg_a1?text="))
    assertEquals(commented, parseAssistantCitationHref(href))
  }

  @Test
  fun `path parts escape what a path would read`() {
    val odd: AssistantCitation = citation.copy(messageId = "a/b?c#d e'(*)")
    val href: String = formatAssistantCitationHref(odd)
    assertTrue(href.contains("/a%2Fb%3Fc%23d%20e%27%28%2A%29?"))
    assertEquals(odd, parseAssistantCitationHref(href))
  }

  @Test
  fun `parse rejects extra keys, repeated keys and non digit offsets`() {
    val href: String = formatAssistantCitationHref(citation)
    assertNull(parseAssistantCitationHref("$href&extra=1"))
    assertNull(parseAssistantCitationHref("$href&text=again"))
    assertNull(parseAssistantCitationHref(href.replace("start=15", "start=1e1")))
    assertNull(parseAssistantCitationHref(href.replace("start=15", "start=-1")))
    assertNull(parseAssistantCitationHref(href.replace("start=15", "")))
    assertNull(parseAssistantCitationHref("$href#fragment"))
    assertNull(parseAssistantCitationHref(href.replace("/msg_a1?", "/msg_a1/more?")))
    assertNull(parseAssistantCitationHref("t3-context://v1/file/abc"))
  }

  @Test
  fun `parse rejects what the schema does`() {
    val href: String = formatAssistantCitationHref(citation)
    // `end > start`
    assertNull(parseAssistantCitationHref(href.replace("end=40", "end=15")))
    // a blank quote
    assertNull(
      parseAssistantCitationHref(href.replace("text=store+the+codec+%26+the+key", "text=+")),
    )
    // context over its length
    val longPrefix: String = "p".repeat(ASSISTANT_CITATION_CONTEXT_LENGTH + 1)
    assertNull(
      parseAssistantCitationHref(href.replace("prefix=The+plan+is+to+", "prefix=$longPrefix")),
    )
    // and a comment over its length
    val longComment: String = "c".repeat(ASSISTANT_CITATION_MAX_COMMENT_LENGTH + 1)
    assertNull(parseAssistantCitationHref("$href&comment=$longComment"))
  }

  @Test
  fun `serialised link is collected and turned back into text`() {
    val link: String = serializeAssistantCitation(citation.copy(comment = "both?"))
    val prompt = "Look at $link and tell me."
    val matches: List<AssistantCitationMatch> = collectAssistantCitations(prompt)
    assertEquals(1, matches.size)
    assertEquals(citation.copy(comment = "both?"), matches[0].citation)
    assertEquals(prompt.indexOf("[Assistant"), matches[0].start)
    assertEquals(matches[0].start + link.length, matches[0].end)
    assertEquals(
      "Look at store the codec & the key\nComment: both? and tell me.",
      assistantCitationsToPlainText(prompt),
    )
    assertEquals("$link ", formatAssistantCitationForComposer(citation, "  both?\n"))
  }

  @Test
  fun `label is the comment or the quote, on one line, 64 units and an ellipsis`() {
    assertEquals("store the codec & the key", assistantCitationLabel(citation))
    assertEquals("why", assistantCitationLabel(citation.copy(comment = "  why  ")))
    assertEquals("a b c", assistantCitationLabel(citation.copy(text = "a \n\t b c")))
    val long: String = "x".repeat(70)
    assertEquals("x".repeat(64) + "…", assistantCitationLabel(citation.copy(text = long)))
    // Never half a surrogate pair at the cut
    val emoji: String = "x".repeat(63) + "😀" + "tail"
    assertEquals("x".repeat(63) + "…", assistantCitationLabel(citation.copy(text = emoji)))
    assertEquals(citation.text, assistantCitationLabel(citation.copy(comment = "   ")))
  }

  @Test
  fun `comment is trimmed on and off the citation`() {
    assertEquals("why", withAssistantCitationComment(citation, " why ").comment)
    assertNull(withAssistantCitationComment(citation.copy(comment = "old"), "  ").comment)
  }

  @Test
  fun `selector carries 32 units of context from the normalised text`() {
    val text = "The   plan is to store the\ncodec & the key under one name, and the rest follows " +
      "after that."
    val rawStart: Int = text.indexOf("store")
    val rawEnd: Int = text.indexOf("key") + 3
    val selector: AssistantTextSelector = createAssistantTextSelector(text, rawStart, rawEnd)!!
    assertEquals("store the\ncodec & the key", selector.text)
    val normalized: String = normalizeWhitespace(text)
    assertEquals(normalized.indexOf("store").toLong(), selector.start)
    assertEquals((normalized.indexOf("key") + 3).toLong(), selector.end)
    assertEquals("The plan is to ", selector.prefix)
    assertEquals(" under one name, and the rest fo", selector.suffix)
    assertEquals(32, selector.suffix.length)
    assertNull(createAssistantTextSelector(text, 3, 6))
  }

  @Test
  fun `selector that starts in a whitespace run counts its one space`() {
    val text = "one   two"
    val selector: AssistantTextSelector = createAssistantTextSelector(text, 4, 9)!!
    assertEquals(3L, selector.start)
    assertEquals(7L, selector.end)
  }

  @Test
  fun `find takes the saved offsets first`() {
    val text = "The plan is to store the codec & the key under one name"
    assertEquals(AssistantCitationRange(15, 40), findAssistantCitationText(text, citation.selector))
  }

  @Test
  fun `find falls back to the one occurrence whose context matches`() {
    val text = "Intro paragraph.\n\nThe plan is to store the codec & the key under one name"
    val found: AssistantCitationRange = findAssistantCitationText(text, citation.selector)!!
    assertEquals(normalizeWhitespace(text).indexOf("store"), found.start)
    assertEquals(found.start + citation.text.length, found.end)
  }

  @Test
  fun `find uses the only occurrence when the context moved too`() {
    val text = "Now we store the codec & the key somewhere else"
    val found: AssistantCitationRange = findAssistantCitationText(text, citation.selector)!!
    assertEquals(text.indexOf("store"), found.start)
  }

  @Test
  fun `find is null when the quote is gone or ambiguous`() {
    assertNull(findAssistantCitationText("Nothing like it here", citation.selector))
    val twice = "We store the codec & the key here, and store the codec & the key there"
    assertNull(findAssistantCitationText(twice, citation.selector))
    assertNull(findAssistantCitationText(twice, citation.selector.copy(text = "  ")))
  }

  @Test
  fun `raw offsets map back through collapsed whitespace`() {
    val text = "a  \n b"
    assertEquals(0, rawTextOffset(text, 0))
    assertEquals(1, rawTextOffset(text, 1))
    assertEquals(5, rawTextOffset(text, 2))
    assertEquals(6, rawTextOffset(text, 3))
    assertEquals(text.length, rawTextOffset(text, 9))
  }

  @Test
  fun `selection locates the one response that holds it once`() {
    val responses: List<AssistantResponseText> = listOf(
      AssistantResponseText("msg_1", "The plan is to\nstore the codec & the key under one name"),
      AssistantResponseText("msg_2", "Something else entirely"),
    )
    val source: AssistantSelectionSource = locateAssistantSelection("store the codec", responses)!!
    assertEquals("msg_1", source.messageId)
    assertEquals("store the codec", source.selector.text)
    assertEquals(15L, source.selector.start)
    assertNull(locateAssistantSelection("the", responses + responses))
    assertNull(locateAssistantSelection("missing", responses))
    assertNull(locateAssistantSelection("   ", responses))
  }

  @Test
  fun `comment edit rewrites the link in place and only when it is still there`() {
    val link: String = serializeAssistantCitation(citation)
    val text = "See $link now"
    val start: Int = text.indexOf('[')
    val edit: ComposerPromptEdit =
      assistantCitationCommentEdit(text, start, start + link.length, citation, " why ")!!
    assertEquals(serializeAssistantCitation(citation.copy(comment = "why")), edit.text)
    assertEquals(start + edit.text.length, edit.selection.start)
    assertNull(assistantCitationCommentEdit(text, start + 1, start + link.length, citation, "why"))
  }

  @Test
  fun `dismissal closes on escape, on no change, keeps open when too long, else commits`() {
    assertEquals(
      AssistantCitationCommentDismissal.Close,
      resolveAssistantCitationCommentDismissal("escape-key", "new", null),
    )
    assertEquals(
      AssistantCitationCommentDismissal.Close,
      resolveAssistantCitationCommentDismissal("outside-press", null, "old"),
    )
    assertEquals(
      AssistantCitationCommentDismissal.Close,
      resolveAssistantCitationCommentDismissal("outside-press", " old ", "old"),
    )
    assertEquals(
      AssistantCitationCommentDismissal.KeepOpen,
      resolveAssistantCitationCommentDismissal(
        "outside-press", "x".repeat(ASSISTANT_CITATION_MAX_COMMENT_LENGTH + 1), null,
      ),
    )
    assertEquals(
      AssistantCitationCommentDismissal.Commit("new"),
      resolveAssistantCitationCommentDismissal("outside-press", "new", "old"),
    )
  }

  private fun assistant(id: String, messageId: String): TurnItem.AssistantMessage =
    TurnItem.AssistantMessage(
      id = id,
      threadId = "thr",
      runId = "run_1",
      nodeId = null,
      providerThreadId = null,
      providerTurnId = null,
      nativeItemRef = null,
      parentItemId = null,
      ordinal = 1,
      status = "completed",
      title = null,
      startedAt = null,
      completedAt = null,
      updatedAt = "2026-01-01T00:00:00.000Z",
      messageId = messageId,
      text = "hello",
      streaming = false,
    )

  private fun user(id: String, messageId: String): TurnItem.UserMessage = TurnItem.UserMessage(
    id = id,
    threadId = "thr",
    runId = "run_1",
    nodeId = null,
    providerThreadId = null,
    providerTurnId = null,
    nativeItemRef = null,
    parentItemId = null,
    ordinal = 1,
    status = "completed",
    title = null,
    startedAt = null,
    completedAt = null,
    updatedAt = "2026-01-01T00:00:00.000Z",
    createdBy = "user",
    creationSource = "web",
    messageId = messageId,
    inputIntent = "turn_start",
    text = "hi",
    attachments = emptyList(),
  )

  @Test
  fun `phase follows the history, the item and its row`() {
    val items: List<TurnItem> = listOf(user("u1", "msg_u1"), assistant("a1", "msg_a1"))
    assertEquals(
      CitationPhase.Failed,
      resolveCitationPhase(CitedHistory.FAILED, "msg_a1", items, listOf("a1")),
    )
    assertEquals(
      CitationPhase.Loading,
      resolveCitationPhase(CitedHistory.LOADING, "msg_x", items, listOf("a1")),
    )
    assertEquals(
      CitationPhase.Failed,
      resolveCitationPhase(CitedHistory.FOUND, "msg_u1", items, listOf("u1")),
    )
    assertEquals(
      CitationPhase.Expanding,
      resolveCitationPhase(CitedHistory.FOUND, "msg_a1", items, listOf("u1")),
    )
    assertEquals(
      CitationPhase.Ready("a1"),
      resolveCitationPhase(CitedHistory.FOUND, "msg_a1", items, listOf("u1", "a1")),
    )
  }

  @Test
  fun `history outcome without paging is found, other or unavailable`() = runTest {
    val items: List<TurnItem> = listOf(user("u1", "msg_u1"), assistant("a1", "msg_a1"))
    suspend fun outcome(messageId: String): CitedHistoryOutcome = loadCitedHistory(
      readThread = { citedThreadSnapshot(items, messageId) },
      loadThrough = { HistoryPageResult.NOOP },
    )
    assertEquals(CitedHistoryOutcome.Found, outcome("msg_a1"))
    assertEquals(
      "The citation does not refer to an assistant response",
      (outcome("msg_u1") as CitedHistoryOutcome.Failed).title,
    )
    assertEquals(
      "The cited response is unavailable",
      (outcome("msg_gone") as CitedHistoryOutcome.Failed).title,
    )
    assertEquals(
      CitedHistoryOutcome.Aborted,
      loadCitedHistory(readThread = { null }, loadThrough = { HistoryPageResult.NOOP }),
    )
    val paged: CitedHistoryOutcome = loadCitedHistory(
      readThread = { CitedThreadSnapshot(message = null, hasMoreHistory = true) },
      loadThrough = { HistoryPageResult.LOADED },
    )
    assertEquals("Could not load the cited response", (paged as CitedHistoryOutcome.Failed).title)
  }
}
