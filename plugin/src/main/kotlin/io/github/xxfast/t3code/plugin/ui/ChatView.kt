package io.github.xxfast.t3code.plugin.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.LocalTextContextMenu
import androidx.compose.foundation.text.TextContextMenu
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.intellij.ide.BrowserUtil
import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.openapi.ide.CopyPasteManager
import io.github.xxfast.t3code.plugin.review.checkpointForRun
import io.github.xxfast.t3code.plugin.review.rollbackBlockReason
import io.github.xxfast.t3code.plugin.review.rollbackTooltip
import io.github.xxfast.t3code.protocol.Project
import io.github.xxfast.t3code.protocol.Run
import io.github.xxfast.t3code.protocol.RuntimeRequest
import io.github.xxfast.t3code.protocol.Thread
import io.github.xxfast.t3code.protocol.ThreadView
import io.github.xxfast.t3code.protocol.generated.ChatAttachment
import io.github.xxfast.t3code.protocol.generated.SecretRequestAnswerInput
import io.github.xxfast.t3code.protocol.generated.ServerProviderSkill
import io.github.xxfast.t3code.protocol.generated.TurnItem
import io.github.xxfast.t3code.protocol.generated.WorktreeSetupSnapshot
import java.awt.datatransfer.StringSelection
import java.awt.event.MouseEvent
import java.time.Instant
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.jetbrains.jewel.bridge.toComposeColor
import org.jetbrains.jewel.foundation.GlobalColors
import org.jetbrains.jewel.foundation.code.highlighting.CodeHighlighter
import org.jetbrains.jewel.foundation.code.highlighting.NoOpCodeHighlighter
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.intui.markdown.bridge.ProvideMarkdownStyling
import org.jetbrains.jewel.intui.markdown.bridge.create
import org.jetbrains.jewel.intui.markdown.bridge.styling.create
import org.jetbrains.jewel.intui.markdown.bridge.styling.extensions.github.tables.create
import org.jetbrains.jewel.markdown.InlineMarkdown
import org.jetbrains.jewel.markdown.Markdown
import org.jetbrains.jewel.markdown.MarkdownBlock
import org.jetbrains.jewel.markdown.extensions.autolink.AutolinkProcessorExtension
import org.jetbrains.jewel.markdown.extensions.github.strikethrough.GitHubStrikethroughProcessorExtension
import org.jetbrains.jewel.markdown.extensions.github.strikethrough.GitHubStrikethroughRendererExtension
import org.jetbrains.jewel.markdown.extensions.github.tables.GfmTableColors
import org.jetbrains.jewel.markdown.extensions.github.tables.GfmTableStyling
import org.jetbrains.jewel.markdown.extensions.markdownBlockRenderer
import org.jetbrains.jewel.markdown.processing.MarkdownProcessor
import org.jetbrains.jewel.markdown.rendering.InlinesStyling
import org.jetbrains.jewel.markdown.rendering.MarkdownBlockRenderer
import org.jetbrains.jewel.markdown.rendering.MarkdownStyling
import org.jetbrains.jewel.ui.component.Icon
import org.jetbrains.jewel.ui.component.Link
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.component.Tooltip
import org.jetbrains.jewel.ui.icons.AllIconsKeys
import org.jetbrains.jewel.ui.typography

/** The editor scheme's background, read again whenever the theme changes. */
@Composable
internal fun editorBackground(): Color {
  return remember(JewelTheme.globalColors) {
    EditorColorsManager.getInstance().globalScheme.defaultBackground.toComposeColor()
  }
}

/** `--chat-content-max-width`, 46rem: the timeline and composer lane, centred when wider. */
private val MAX_CONTENT_WIDTH = 736.dp

@Composable
fun ChatView(
  view: ThreadView?, // null until the first snapshot arrives
  error: String?, // why the thread stopped loading, if it did
  project: Project?, // for the breadcrumb
  favicon: ImageBitmap?, // the project's, when ProjectIcons has it
  composer: ComposerState,
  draft: TextFieldState, // what's typed in the composer
  pending: PendingRequest?, // a question that takes over the composer
  pendingActions: PendingActions,
  footer: ComposerFooterState?, // the thread's model and modes, null until the catalog loads
  footerActions: ComposerFooterActions,
  onClearReview: () -> Unit, // drop the review comments going with the next message
  onRollback: (Run) -> Unit, // back to the state after this run, from a prompt's revert
  // The sent message's id to anchor on, null when it queues behind a run or didn't go out
  onSend: (text: String, mode: ComposerDispatchMode) -> String?,
  onInterrupt: () -> Unit, // the composer's stop button, on the newest run
  onRetry: () -> Unit, // resubscribe after an error
  onOpenFile: (path: String) -> Unit, // a changed file's path
  onDiffFile: (TurnItem.FileChange) -> Unit, // "Diff" on a file change's details
  onDiffRun: (Run) -> Unit, // "Open diff" on a turn's changed files
  vcs: VcsSummary? = null, // the checkout's git line under the title, when there's one
  extras: DraftExtras = DraftExtras(), // the draft's attachments and context
  attachmentActions: AttachmentActions = AttachmentActions(),
  contextWindow: ComposerContextWindow = ComposerContextWindow(usage = null),
  worktreeSetup: WorktreeSetupSnapshot? = null, // the first turn's worktree being prepared
  onCancelWorktreeSetup: (() -> Unit)? = null, // the card's Cancel, null when it can't
  onOpenSetupTerminal: ((terminalId: String) -> Unit)? = null, // the setup script's terminal
  header: ChatHeaderActions = ChatHeaderActions(), // the title's menu, rename and new thread
  stashCount: Int = 0, // prompts in the composer's stash
  queue: QueuedRunsState? = null, // the queued messages, last in the timeline's footer
  queueActions: QueuedRunsActions = QueuedRunsActions(),
  backgroundWork: BackgroundWorkState? = null, // the provider's pending work, the timeline's end
  backgroundWorkActions: BackgroundWorkActions = BackgroundWorkActions(),
  branchMismatch: BranchMismatchBannerState? = null, // the checkout moved off the thread's branch
  branchMismatchActions: BranchMismatchBannerActions = BranchMismatchBannerActions(),
  limitRecovery: UsageLimitRecoveryState? = null, // a usage limit stopped the thread
  onLimitRecovery: (LimitRecoveryAction) -> Unit = {}, // its resume and snooze toggles
  threadError: ThreadErrorBannerState? = null, // the thread's last error, over the timeline
  threadErrorActions: ThreadErrorBannerActions = ThreadErrorBannerActions(),
  mentions: ComposerMentions = ComposerMentions(), // what the composer's `@` and `#` menus read
  memory: TimelineMemory = remember { TimelineMemory() }, // where the timeline was left
  linkFavicons: LinkFaviconSource = NoLinkFavicons, // the favicons in front of external links
  chipActions: MessageChipActions = MessageChipActions(), // what a click on a chip does
  threadTitles: Map<String, String> = emptyMap(), // by id, for who sent a folded message
  // A folded agent message's sender, or a subagent row's child thread; the crumb's when null
  onOpenThread: ((threadId: String) -> Unit)? = null,
  onAnswerSecret: (suspend (SecretRequestAnswerInput)
    -> Unit)? = null,
  approvals: List<PendingApproval> = emptyList(), // answered on their timeline rows
  responding: Set<String> = emptySet(), // requests answered that the server hasn't resolved
  onRespondToApproval: ((requestId: String, decision: String) -> Unit)? = null,
  codeHighlighter: CodeHighlighter = NoOpCodeHighlighter, // the IDE's, for code blocks
  subagentLookup: SubagentLookup = SubagentLookup(), // what the subagent rows look up
  citation: AssistantCitationRequest? = null, // a quote to reveal in this thread
  citationActions: AssistantCitationActions = AssistantCitationActions(), // cite, done, toasts
  composerCitations: ComposerCitations = ComposerCitations(), // the composer's citation chips
) {
  val threadId: String? = view?.thread?.id
  val timeline: LazyListState = remember(threadId) { LazyListState(memory.index, memory.offset) }
  val follow: TimelineFollow = remember(threadId) { TimelineFollow(followEnd = memory.atEnd) }
  // How much of the timeline's bottom the composer covers, in pixels, its padding left out.
  // Upstream's `publishComposerOverlayHeight` sets the inset to the overlay's height as is.
  var composerHeight: Int by remember(threadId) { mutableIntStateOf(0) }
  val scope: CoroutineScope = rememberCoroutineScope()

  // The chips' inks, solved for the theme, for the timeline and the composer alike
  val chipVariables: Map<String, String> = rememberContextChipVariables(editorBackground())
  // Upstream's `bg-background` is the page, so the editor's background rather than the panel's
  // Escape bubbles up from wherever focus is in the chat, after the composer's menus had a go.
  // A Sidebar row dragged over it as context doesn't select or press anything on the way.
  CompositionLocalProvider(LocalContextChipVariables provides chipVariables) {
  Column(
    Modifier
      .fillMaxSize()
      .background(editorBackground())
      .ignoresThreadContextDrag()
      .onKeyEvent { event ->
        val escape: Boolean = event.type == KeyEventType.KeyDown && event.key == Key.Escape
        when {
          // Escape dismisses a citation reveal outright, `useAssistantCitationTarget`
          escape && citation != null -> {
            citationActions.onDone()
            true
          }
          escape && memory.find.isOpen -> {
            memory.find.close()
            true
          }
          else -> false
        }
      },
  ) {
    ChatHeader(view, project, favicon, vcs, header)
    ThreadFindBar(memory.find)
    // A stream that fails after rendering keeps the thread and says so on top
    if (error != null && view != null) ErrorLine(error, onRetry)
    // The composer floats over the timeline's bottom, as upstream's overlay does, and the
    // timeline keeps its height clear at the end. The whole pane takes a file drop, as upstream's
    // `ThreadFindCanvas` does; the composer shows it, see `ChatComposer`'s `dropActive`.
    var dropActive: Boolean by remember { mutableStateOf(false) }
    Box(
      Modifier
        .weight(1f)
        .fillMaxWidth()
        .fileDropTarget(
          enabled = view != null && composer.enabled && pending == null,
          onFiles = attachmentActions.onFiles,
          onRefused = attachmentActions.onRefused,
          onDragActive = { active -> dropActive = active },
        ),
    ) {
      when {
        view == null && error != null -> LoadError(error, onRetry)
        view == null -> Unit // upstream draws nothing while a thread loads
        view.items.isEmpty() -> Hint("Send a message to start the conversation.")
        else -> {
          // `timelineSkills` (ChatView.tsx:2694): the provider's skills for the thread's cwd
          val skills: List<ServerProviderSkill> = remember(footer?.provider, footer?.cwd) {
            footer?.provider?.let { resolveProviderSkillsForCwd(it, footer.cwd) }.orEmpty()
          }
          val processor: MarkdownProcessor = remember(skills) { chatMarkdownProcessor(skills) }
          val styling: MarkdownStyling = chatMarkdownStyling()
          val tableStyling: GfmTableStyling = chatMarkdownTableStyling()
          val renderer: MarkdownBlockRenderer = remember(styling, tableStyling, linkFavicons) {
            chatMarkdownRenderer(styling, tableStyling, linkFavicons)
          }
          CompositionLocalProvider(LocalMessageChipActions provides chipActions) {
          ProvideMarkdownStyling(
            markdownStyling = styling,
            markdownProcessor = processor,
            markdownBlockRenderer = renderer,
            codeHighlighter = codeHighlighter,
          ) {
            // `useThreadLifecycle`'s `backgroundWorkNow`, the footer's work line
            val work: ThreadNowItem? = backgroundWork?.let { state ->
              backgroundWorkNowItem(
                threadId = view.thread.id,
                tasks = state.tasks,
                turnItems = view.items,
                stopDisabled = !state.enabled || state.stopping,
                stopping = state.stopping,
                onStop = backgroundWorkActions.onStop,
                onOpenThread = backgroundWorkActions.onOpenThread,
              )
            }
            MessagesTimeline(
              view = view,
              state = timeline,
              follow = follow,
              memory = memory,
              processor = processor,
              operateReason = composer.disabledReason,
              actions = TimelineActions(
                onAnswerSecret = onAnswerSecret,
                onOpenFile = onOpenFile,
                onDiffFile = onDiffFile,
                onDiffRun = onDiffRun,
                onRollback = onRollback,
                onCancelWorktreeSetup = onCancelWorktreeSetup,
                onOpenSetupTerminal = onOpenSetupTerminal,
                // A folded agent message's sender, else a subagent row's child thread
                onOpenThread = onOpenThread ?: header.onOpenThread,
                threadTitles = threadTitles,
                onRespondToApproval = onRespondToApproval,
              ),
              approvals = approvals,
              responding = responding,
              subagentLookup = subagentLookup,
              worktreeSetup = worktreeSetup,
              citation = citation,
              citationActions = AssistantCitationActions(
                environmentId = citationActions.environmentId,
                // `citeAssistantText` (ChatView.tsx:659): the composer has to be able to take it
                onCite = { cited ->
                  if (composer.enabled && pending == null) citationActions.onCite(cited)
                  else citationActions.onNotice(
                    "The composer is not ready",
                    "Try citing the selection after the connection or pending input is resolved.",
                  )
                },
                onDone = citationActions.onDone,
                onNotice = citationActions.onNotice,
              ),
              working = composer.running || composer.sending,
              // `timelineFooter` (ChatView.tsx:3014): what it's doing now, then your queued turns
              footer = if (hasTimelineFooter(work = work, queuedTurns = hasQueuedTurns(queue))) {
                {
                  ThreadNow(work = work)
                  queue?.let { state -> QueuedRunsControl(state, queueActions) }
                }
              } else null,
              bottomInset = with(LocalDensity.current) { composerHeight.toDp() },
              modifier = Modifier.timelineWheel(timeline, follow),
            )
          }
          }
        }
      }
      // `ChatBannerLane`: the thread's last error pinned over the timeline's top
      if (view != null && threadError != null) {
        ThreadErrorBanner(
          state = threadError,
          actions = threadErrorActions,
          modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .widthIn(max = 768.dp),
        )
      }
      // Upstream's `scrollToEndClearance + 4` above the composer
      if (view != null && view.items.isNotEmpty()) {
        val clearance: Dp = with(LocalDensity.current) { composerHeight.toDp() } + 16.dp
        ScrollToEndButton(
          visible = follow.awayFromEnd,
          onScrollToEnd = {
            follow.scrollToEnd()
            val end: Int = (timeline.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            scope.launch { timeline.animateScrollToItem(end) }
          },
          modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = clearance + 4.dp),
        )
      }
      if (view != null) {
        ChatComposer(
          state = composer,
          draft = draft,
          citations = composerCitations,
          pending = pending,
          pendingActions = pendingActions,
          footer = footer,
          footerActions = footerActions,
          onClearReview = onClearReview,
          promptHistory = remember(view?.items) {
            view?.items.orEmpty()
              .filterIsInstance<TurnItem.UserMessage>()
              .map { it.toPromptHistoryMessage() }
          },
          mentions = mentions,
          onSend = { text, mode -> onSend(text, mode)?.let(follow::anchorNewTurn) },
          onInterrupt = onInterrupt,
          onSteerQueued = queue?.let { state -> queuedSteerShortcut(state, queueActions) },
          onEditQueued = queue?.let { state -> queuedEditShortcut(state, queueActions) },
          // `ComposerBannerStack`, the items in `composerBannerItems`' order. The queue and the
          // background work are the timeline's footer now, so nothing rides `attachedAbove`
          attachedAbove = run {
            val banners: List<ComposerBannerItem> = listOfNotNull(
              limitRecovery?.let(ComposerBannerItem::LimitRecovery),
              branchMismatch?.let(ComposerBannerItem::BranchMismatch),
            )
            if (banners.isEmpty()) return@run null
            {
              ComposerBannerStack(items = banners, attachedAbove = null) { item, attached ->
                when (item) {
                  is ComposerBannerItem.LimitRecovery ->
                    UsageLimitRecoveryBanner(item.state, onLimitRecovery, attached)
                  is ComposerBannerItem.BranchMismatch ->
                    BranchMismatchBanner(item.state, branchMismatchActions, attached)
                  is ComposerBannerItem.BackgroundWork -> Unit
                }
              }
            }
          },
          extras = extras,
          attachmentActions = attachmentActions,
          contextWindow = contextWindow,
          stashCount = stashCount,
          dropActive = dropActive,
          onHeightChange = { height -> composerHeight = height },
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .widthIn(max = MAX_CONTENT_WIDTH)
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
        )
      }
    }
  }
  }
}

private class TimelineActions(
  val onAnswerSecret: (suspend (SecretRequestAnswerInput)
    -> Unit)?,
  val onOpenFile: (String) -> Unit,
  val onDiffFile: (TurnItem.FileChange) -> Unit,
  val onDiffRun: (Run) -> Unit,
  val onRollback: (Run) -> Unit,
  val onCancelWorktreeSetup: (() -> Unit)? = null,
  val onOpenSetupTerminal: ((String) -> Unit)? = null,
  /** An agent sender's or a subagent row's "Open thread", upstream's `onOpenThread`. */
  val onOpenThread: ((threadId: String) -> Unit)? = null,
  /** Thread titles by id, for a folded agent message's sender, `useQuietThreadShell`. */
  val threadTitles: Map<String, String> = emptyMap(),
  val onRespondToApproval: ((requestId: String, decision: String) -> Unit)? = null,
)

@Composable
private fun LoadError(error: String, onRetry: () -> Unit) {
  Column(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = "Couldn't load this thread: $error",
      color = muted(),
      textAlign = TextAlign.Center,
    )
    Link("Retry", onClick = onRetry)
  }
}

@Composable
private fun ErrorLine(error: String, onRetry: () -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = "Stopped updating: $error",
      color = JewelTheme.globalColors.text.error,
      modifier = Modifier.weight(1f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Link("Retry", onClick = onRetry)
  }
}

/** What the ChatView's header can do, `ChatHeader.tsx`'s props. Null means not wired. */
class ChatHeaderActions(
  /** The thread action menu, at a point on screen: a click on the title, a right-click anywhere. */
  val onOpenMenu: ((x: Int, y: Int) -> Unit)? = null,
  /** A double-click on the title, upstream's `handleTitleDoubleClick`. */
  val onRename: (() -> Unit)? = null,
  /** A click on the project, upstream's `onNewThreadInProject`. */
  val onNewThreadInProject: (() -> Unit)? = null,
  /** A subagent's parent, between the project and the title. */
  val parentThreadLink: ParentThreadLink? = null,
  /** A click on the parent crumb, upstream's `onOpenThread`. */
  val onOpenThread: ((threadId: String) -> Unit)? = null,
  /** A click on the pull request badge with one link, upstream's `onOpenPullRequest`. */
  val onOpenPullRequest: ((url: String) -> Unit)? = null,
  /** A click on the badge with several links, upstream's `onOpenList`: the linked items. */
  val onOpenPullRequestList: (() -> Unit)? = null,
)

/**
 * Upstream's `ChatHeader` and `WorkspaceBreadcrumb`: the project, muted, then the thread title,
 * in a flat bar with no border. The title is a button for the thread action menu, with a
 * chevron that shows on hover, and the whole header opens it on right-click.
 */
@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip
@Composable
private fun ChatHeader(
  view: ThreadView?,
  project: Project?,
  favicon: ImageBitmap?,
  vcs: VcsSummary?,
  actions: ChatHeaderActions,
) {
  val menu: ((x: Int, y: Int) -> Unit)? = actions.onOpenMenu?.takeIf { view != null }
  Column(
    Modifier
      .fillMaxWidth()
      .threadMenuGestures(menu, onDoubleClick = null, anchorBelow = false)
      .padding(horizontal = 12.dp, vertical = 10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (project != null) {
        val projectHover: MutableInteractionSource = remember { MutableInteractionSource() }
        val projectHovered: Boolean by projectHover.collectIsHoveredAsState()
        val newThread: (() -> Unit)? = actions.onNewThreadInProject
        Tooltip({ Text("New thread in ${project.title}") }, enabled = newThread != null) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .hoverable(projectHover)
              .then(
                if (newThread != null) {
                  Modifier.clickable(
                    interactionSource = projectHover,
                    indication = null,
                    onClick = newThread,
                  )
                } else {
                  Modifier
                },
              ),
          ) {
            ProjectIcon(project, favicon, 14.dp)
            Text(
              text = project.title,
              // `text-muted-foreground hover:text-foreground`
              color = if (projectHovered && newThread != null) {
                JewelTheme.globalColors.text.normal
              } else {
                muted()
              },
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.widthIn(max = 160.dp),
            )
          }
        }
        Text("/", color = muted())
      }
      val parent: ParentThreadLink? = actions.parentThreadLink
      if (parent != null) {
        ParentCollapsingCrumbs(
          parent = { collapsed -> ParentCrumb(parent, collapsed, actions.onOpenThread) },
          title = { ThreadTitleCrumb(view, menu, actions) },
        )
      } else {
        ThreadTitleCrumb(view, menu, actions)
      }
      view?.thread?.let { thread -> ThreadPullRequestBadgeControl(thread, actions) }
      Spacer(Modifier.weight(1f))
    }
    if (vcs != null) {
      Text(
        text = vcs.text(),
        style = small(),
        color = muted(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Upstream's `ThreadPullRequestBadgeControl` (ThreadStatusIndicators.tsx:397) at the end of the
 * crumbs: one link opens in the browser, several open the linked items.
 */
@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip
@Composable
private fun ThreadPullRequestBadgeControl(thread: Thread, actions: ChatHeaderActions) {
  val presentation: PullRequestBadgePresentation = pullRequestBadgePresentation(
    thread.pullRequests,
    currentPullRequestLink(thread.pullRequests),
  ) ?: return
  val onClick: (() -> Unit)? = if (presentation.opensList) {
    actions.onOpenPullRequestList
  } else {
    actions.onOpenPullRequest?.let { open -> { open(presentation.url) } }
  }
  Tooltip({ Text(presentation.label) }) {
    Box(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier) {
      PullRequestBadgeView(presentation.state, presentation.text, presentation.stack)
    }
  }
}

/**
 * Upstream's `collapseParentTitle` (`ChatHeader.tsx:113`): when the crumbs don't fit, the
 * parent's title gives way to "..." first, so the thread's own title keeps its room.
 */
@Composable
private fun ParentCollapsingCrumbs(
  parent: @Composable (collapsed: Boolean) -> Unit,
  title: @Composable () -> Unit,
) {
  Layout(
    content = {
      parent(false)
      parent(true)
      Text("/", color = muted())
      title()
    },
  ) { measurables, constraints ->
    val (full: Measurable, collapsed: Measurable, separator: Measurable, name: Measurable) =
      measurables
    val gap: Int = 8.dp.roundToPx()
    val loose: Constraints = constraints.copy(minWidth = 0)
    val separatorPlaceable: Placeable = separator.measure(loose)
    val fixed: Int = separatorPlaceable.width + gap * 2
    val fits: Boolean = full.maxIntrinsicWidth(constraints.maxHeight) + fixed +
      name.maxIntrinsicWidth(constraints.maxHeight) <= constraints.maxWidth
    val parentPlaceable: Placeable = (if (fits) full else collapsed)
      .measure(loose.copy(maxWidth = (constraints.maxWidth - fixed).coerceAtLeast(0)))
    val used: Int = parentPlaceable.width + fixed
    val namePlaceable: Placeable =
      name.measure(loose.copy(maxWidth = (constraints.maxWidth - used).coerceAtLeast(0)))
    val height: Int = maxOf(
      parentPlaceable.height,
      separatorPlaceable.height,
      namePlaceable.height,
    )
    layout(used + namePlaceable.width, height) {
      var x = 0
      for (placeable in listOf(parentPlaceable, separatorPlaceable, namePlaceable)) {
        placeable.placeRelative(x, (height - placeable.height) / 2)
        x += placeable.width + gap
      }
    }
  }
}

/** Upstream's parent breadcrumb: muted, opens the parent, its full title in the tooltip. */
@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip
@Composable
private fun ParentCrumb(
  link: ParentThreadLink,
  collapsed: Boolean,
  onOpenThread: ((threadId: String) -> Unit)?,
) {
  val hover: MutableInteractionSource = remember { MutableInteractionSource() }
  val hovered: Boolean by hover.collectIsHoveredAsState()
  Tooltip({ Text(link.title) }) {
    Text(
      text = if (collapsed) "..." else link.title,
      // `text-muted-foreground hover:text-foreground`
      color = if (hovered && onOpenThread != null) {
        JewelTheme.globalColors.text.normal
      } else {
        muted()
      },
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier
        .hoverable(hover)
        .then(
          if (onOpenThread != null) {
            Modifier.clickable(
              interactionSource = hover,
              indication = null,
              onClick = { onOpenThread(link.threadId) },
            )
          } else {
            Modifier
          },
        ),
    )
  }
}

/** The thread's own title: the action menu on click, rename on double-click. */
@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip
@Composable
private fun ThreadTitleCrumb(
  view: ThreadView?,
  menu: ((x: Int, y: Int) -> Unit)?,
  actions: ChatHeaderActions,
) {
  val title: String = view?.thread?.title.orEmpty()
  val titleHover: MutableInteractionSource = remember { MutableInteractionSource() }
  val titleHovered: Boolean by titleHover.collectIsHoveredAsState()
  Tooltip({ Text(title) }, enabled = title.isNotEmpty()) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .hoverable(titleHover)
        .threadMenuGestures(menu, actions.onRename, anchorBelow = true),
    ) {
      Text(
        text = title,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      // `ChevronDownIcon`: opacity 0 until the title is hovered
      if (menu != null) {
        Icon(
          key = AllIconsKeys.General.ChevronDown,
          contentDescription = null,
          modifier = Modifier.size(14.dp).alpha(if (titleHovered) 1f else 0f),
          tint = muted(),
        )
      }
    }
  }
}

/**
 * The header's menu gestures, as `ChatHeader.tsx`: a right-click opens [menu] at the pointer
 * (`handleHeaderContextMenu`), and with [anchorBelow] a click opens it under the element's left
 * edge, 4px down (`openMenuFromTitle`), unless the click doubles into [onDoubleClick]. The
 * platform says which event is the context menu: the press on macOS and Linux, the release on
 * Windows. Screen coordinates come from the AWT event, as the Sidebar's rows take them.
 */
private fun Modifier.threadMenuGestures(
  menu: ((x: Int, y: Int) -> Unit)?,
  onDoubleClick: (() -> Unit)?,
  anchorBelow: Boolean,
): Modifier = if (menu == null) this else pointerInput(menu, onDoubleClick, anchorBelow) {
  awaitEachGesture {
    var menuGesture = false
    do {
      val event: PointerEvent = awaitPointerEvent(PointerEventPass.Initial)
      val mouse: MouseEvent? = event.awtEventOrNull
      val trigger: Boolean = mouse?.isPopupTrigger == true
      val secondary: Boolean =
        event.type == PointerEventType.Press && event.buttons.isSecondaryPressed
      menuGesture = menuGesture || trigger || secondary
      if (menuGesture) event.changes.forEach { change -> change.consume() }
      if (trigger && mouse != null) menu(mouse.xOnScreen, mouse.yOnScreen)
      val released: Boolean = event.type == PointerEventType.Release && !menuGesture
      if (released && anchorBelow && mouse != null) {
        event.changes.forEach { change -> change.consume() }
        when (mouse.clickCount) {
          1 -> {
            // The element's screen position: the pointer's, less where it is in the element
            val local: Offset = event.changes.first().position
            val left: Int = mouse.xOnScreen - local.x.roundToInt()
            val bottom: Int = mouse.yOnScreen - local.y.roundToInt() + size.height
            menu(left, bottom + 4)
          }
          2 -> onDoubleClick?.invoke()
        }
      }
    } while (event.changes.any { change -> change.pressed })
  }
}

/** Upstream's `MessagesTimeline`: rows from `deriveMessagesTimelineRows`, in the content lane. */
@OptIn(ExperimentalFoundationApi::class) // `LocalTextContextMenu`, for Cite on the selection
@Composable
private fun MessagesTimeline(
  view: ThreadView,
  state: LazyListState,
  follow: TimelineFollow,
  memory: TimelineMemory,
  processor: MarkdownProcessor,
  operateReason: String?, // why nothing can change the thread, when it can't
  actions: TimelineActions,
  approvals: List<PendingApproval>,
  responding: Set<String>,
  subagentLookup: SubagentLookup,
  worktreeSetup: WorktreeSetupSnapshot?,
  citation: AssistantCitationRequest?, // the quote to reveal, `useAssistantCitationTarget`
  citationActions: AssistantCitationActions,
  working: Boolean, // the composer's `isWorking`: a run going or a send on its way
  footer: (@Composable () -> Unit)?, // the thread's present, after the last row
  bottomInset: Dp,
  modifier: Modifier = Modifier,
) {
  val running: Run? = activeRun(view.runs)
  // A subagent can keep working after its parent's run settles, and its row counts the seconds
  val ticking: Boolean =
    running != null || view.subagents.any { isOrchestrationV2WorkActive(it.status) }
  val now: Instant by rememberNow(if (ticking) 1_000 else 30_000)
  var expansion: TimelineExpansion by memory::expansion
  val entries: List<TimelineEntry> = remember(view.items) { deriveTimelineEntries(view.items) }
  val find: ThreadFindState = memory.find
  val baseRenderer: MarkdownBlockRenderer = JewelTheme.markdownBlockRenderer
  // A segment's text as rendered, what find indexes and what a citation quotes
  val renderInlines: (List<InlineMarkdown>) -> String = remember(baseRenderer) {
    { content ->
      baseRenderer.inlineRenderer.renderAsAnnotatedString(content,
        baseRenderer.rootStyling.paragraph.inlinesStyling, true, {}).text
    }
  }
  val documents: List<ThreadFindDocument> = remember(find.isOpen, view.items, processor) {
    if (find.isOpen) threadFindDocuments(view.items, processor, renderInlines, find.documents)
    else emptyList()
  }
  SideEffect { if (find.isOpen) find.updateDocuments(documents) }
  val selected: ThreadFindMatch? = find.activeMatch
  // A citation's run unfolds like a find match's, upstream's `expanding` phase
  val citedRunId: String? =
    citation?.let { citedTurnItem(view.items, it.citation.messageId)?.runId }
  val findExpansion: TimelineExpansion = if (selected?.runId != null || citedRunId != null) {
    expansion.copy(runIds = expansion.runIds + listOfNotNull(selected?.runId, citedRunId))
  } else expansion
  val approvalsById: Map<String, PendingApproval> =
    remember(approvals) { approvals.associateBy { it.requestId } }
  val rows: List<TimelineRow> = remember(
    entries,
    view.runs,
    view.checkpoints,
    findExpansion,
    worktreeSetup,
    approvalsById.keys,
  ) {
    deriveMessagesTimelineRows(
      timelineEntries = entries,
      runs = view.runs,
      runningRun = running,
      expansion = findExpansion,
      checkpointFiles = { run -> checkpointForRun(view, run)?.files },
      revertTarget = { run ->
        view.runs
          .firstOrNull { it.ordinal == run.ordinal - 1 }
          ?.takeIf { checkpointForRun(view, it) != null }
      },
      worktreeSetup = worktreeSetup,
      pendingApprovalRequestIds = approvalsById.keys,
    )
  }
  val unmatched: List<PendingApproval> =
    remember(rows, approvals) { unmatchedPendingApprovals(rows, approvals) }
  // Until the match reveals, rows inserted above it move it, so follow its row to its new index
  var revealed: Int by remember { mutableIntStateOf(-1) }
  var scrolled: Int by remember { mutableIntStateOf(-1) }
  LaunchedEffect(selected?.entryId, find.navigation, rows) {
    if (selected == null || revealed == find.navigation) return@LaunchedEffect
    val index: Int = rows.indexOfFirst { it.id == selected.entryId }
    if (index < 0 || index == scrolled && state.layoutInfo.visibleItemsInfo
        .any { it.index == index }) return@LaunchedEffect
    follow.cancelForUserNavigation()
    scrolled = index
    state.scrollToItem(index)
  }
  var viewport: Rect by remember { mutableStateOf(Rect.Zero) }
  val citationTarget: AssistantCitationTarget? = rememberAssistantCitationTarget(
    request = citation,
    view = view,
    rows = rows,
    state = state,
    follow = follow,
    processor = processor,
    renderInlines = renderInlines,
    viewport = { viewport },
    actions = citationActions,
  )
  // `AssistantSelectionToolbar`: Cite on the selection, in the timeline's context menu
  val parentMenu: TextContextMenu = LocalTextContextMenu.current
  val currentCite: (String) -> Unit by rememberUpdatedState { selected ->
    citeSelection(selected, view, processor, renderInlines, citationActions)
  }
  val citeMenu: TextContextMenu = remember(parentMenu) {
    CiteTextContextMenu(parentMenu) { selected -> currentCite(selected) }
  }
  val requests: Map<String, RuntimeRequest> =
    remember(view.runtimeRequests) { view.runtimeRequests.associateBy { it.id } }
  // Which work entries have their details open; survives rows scrolling out of the lazy column
  val open: SnapshotStateMap<String, Boolean> = memory.open
  val context = RowContext(
    now = now,
    processor = processor,
    requests = requests,
    open = open,
    rollbackReason = rollbackBlockReason(operateReason, view),
    secretReason = operateReason,
    approvals = approvalsById,
    responding = responding,
    canOperateThread = operateReason == null,
    itemVisibility = view.itemVisibility,
    threadId = view.thread.id,
    actions = actions,
    onToggleRun = { runId -> expansion = expansion.copy(runIds = expansion.runIds.toggle(runId)) },
    onToggleGroup = { groupId ->
      expansion = expansion.copy(workGroupIds = expansion.workGroupIds.toggle(groupId))
    },
    expandedGroups = expansion.workGroupIds,
    subagents = SubagentRowsContext(
      live = view.subagents,
      parentThread = view.thread,
      lookup = subagentLookup,
      nowMs = now.toEpochMilli(),
      onOpenThread = actions.onOpenThread,
    ),
  )
  val anchored: Int? = anchoredIndex(rows, follow.anchor)
  FollowTail(state, follow, memory, anchored, animated = working)
  AnchorNewTurn(state, follow, anchored)
  // `useTimelineFollow`'s release: once the running run does work, the anchor gives way
  val runningRunId: String? = running?.id
  LaunchedEffect(follow.mode, follow.anchor, runningRunId, entries) {
    if (follow.mode != TimelineScrollMode.AnchoringNewTurn) return@LaunchedEffect
    if (shouldReleaseTimelineAnchor(follow.anchor, follow.following, runningRunId, entries)) {
      follow.scrollToEnd()
    }
  }
  // `TimelineMinimap`'s ticks, and the rows on screen that light them, MessagesTimeline.tsx
  val minimapItems: List<TimelineMinimapItem> = remember(rows) { deriveTimelineMinimapItems(rows) }
  val minimapVisibleRange: TimelineMinimapVisibleRange by remember(state) {
    derivedStateOf {
      val info: LazyListLayoutInfo = state.layoutInfo
      resolveTimelineMinimapVisibleRange(
        buffered = info.visibleItemsInfo,
        viewportStart = info.viewportStartOffset,
        viewportEnd = info.viewportEndOffset,
      )
    }
  }
  val minimapViewOffset: Int = with(LocalDensity.current) { 8.dp.roundToPx() }
  val scope: CoroutineScope = rememberCoroutineScope()

  val bottomCovered: Float = with(LocalDensity.current) { bottomInset.toPx() + 16.dp.toPx() }
  BoxWithConstraints(
    modifier.fillMaxSize().onGloballyPositioned { viewport = it.boundsInWindow() },
  ) {
    // `.messages-timeline-scroll`: 12px a side when narrow, 48px from 640px up
    val side: Dp = if (maxWidth >= 640.dp) 48.dp else 12.dp
    TimelineScrollContainer(
      state = state,
      keys = rows.map { it.id } +
        listOfNotNull(TIMELINE_FOOTER.takeIf { footer != null || unmatched.isNotEmpty() }),
      onScrollUp = follow::cancelForUserNavigation,
      modifier = Modifier.fillMaxSize(),
    ) {
      // The timeline is browser text upstream: drag selects it, Cmd/Ctrl+C and the right-click
      // menu copy it. `SelectionContainer` is that here; its menu is Jewel's `TextContextMenu`
      // (Copy, Select All), which `DefaultComponentStyling` provides. Rows upstream marks
      // `select-none` opt out with `DisableSelection`. The menu gets Cite on top (#84).
      CompositionLocalProvider(LocalTextContextMenu provides citeMenu) {
      SelectionContainer(Modifier.fillMaxSize()) {
        LazyColumn(
          state = state,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp + bottomInset),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          itemsIndexed(rows, key = { _, row -> row.id }) { index, row ->
            val continues: Boolean = row.isWorkLog() && rows.getOrNull(index + 1).isWorkLog()
            Box(
              Modifier
                .widthIn(max = MAX_CONTENT_WIDTH)
                .fillMaxWidth()
                .padding(horizontal = side)
                .padding(bottom = row.bottomPadding(continues)),
            ) {
              val document: ThreadFindDocument? = documents.firstOrNull { it.entryId == row.id }
              val highlight: ThreadFindHighlight? = document?.takeIf { find.query.isNotBlank() }
                ?.let { ThreadFindHighlight(it, find.query.trim(),
                  selected?.takeIf { match -> match.entryId == row.id }, find.navigation,
                  onReveal = { target ->
                    val top: Float = viewport.top + 16f
                    val bottom: Float = (viewport.bottom - bottomCovered).coerceAtLeast(top + 1f)
                    val delta: Float = when {
                      target.top < top -> target.top - top
                      target.bottom > bottom -> target.bottom - bottom
                      else -> 0f
                    }
                    if (delta != 0f) state.scrollBy(delta)
                    revealed = find.navigation
                  },
                ) }
              val cited: AssistantCitationHighlight? =
                citationTarget?.takeIf { it.rowId == row.id }?.highlight
              CompositionLocalProvider(
                LocalThreadFindHighlight provides highlight,
                LocalAssistantCitationHighlight provides cited,
              ) {
                TimelineRowContent(row, context)
              }
            }
          }
          // Approvals no row shows go after the footer, as upstream's list footer has them
          if (footer != null || unmatched.isNotEmpty()) {
            item(key = TIMELINE_FOOTER) {
              TimelineListFooter(side) {
                footer?.invoke()
                unmatched.forEach { approval -> PendingApprovalRow(approval, context) }
              }
            }
          }
        }
      }
      }
    }
    // The lane the rows lay out, upstream's `[data-timeline-root]` width
    val laneWidth: Dp = minOf(maxWidth, MAX_CONTENT_WIDTH) - side * 2
    TimelineMinimap(
      items = minimapItems,
      hasPersistentGutter =
        resolveTimelineMinimapHasPersistentGutter(maxWidth.value, laneWidth.value),
      hitStripWidth = resolveTimelineMinimapHitStripWidth(maxWidth.value, laneWidth.value),
      visibleRange = { minimapVisibleRange },
      viewportHeight = maxHeight,
      onSelect = { item ->
        follow.cancelForUserNavigation()
        // `viewOffset: 24`, of which the list's top padding is 16
        scope.launch { state.animateScrollToItem(item.rowIndex, -minimapViewOffset) }
      },
      modifier = Modifier.align(Alignment.CenterStart),
    )
  }
}

/**
 * The wheel half of `handleNavigation` (useTimelineFollow.ts:361): a step up over the timeline
 * breaks the follow, read before the list scrolls ([PointerEventPass.Initial]) and never
 * consumed.
 */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.timelineWheel(
  state: LazyListState,
  follow: TimelineFollow,
): Modifier = onPointerEvent(PointerEventType.Scroll, PointerEventPass.Initial) { event ->
  if (event.keyboardModifiers.isCtrlPressed) return@onPointerEvent
  val deltaY: Float = event.changes.firstOrNull()?.scrollDelta?.y ?: return@onPointerEvent
  // A step up breaks the follow only when there's somewhere to go
  if (deltaY < 0 && state.canScrollBackward) follow.cancelForUserNavigation()
}

private const val TIMELINE_FOOTER: String = "timeline-footer"

/**
 * `TimelineListFooter`, MessagesTimeline.tsx:153: the last item in the list, so it scrolls with
 * the thread. Upstream's list ignores footer layout and `onTimelineFooterGrow`
 * (useTimelineFollow.ts) follows a growing footer by hand. [FollowTail] follows every layout,
 * the footer's included, so a new line here never lands under the composer without it. The
 * composer's inset and the gap under it are the list's bottom padding.
 */
@Composable
private fun TimelineListFooter(side: Dp, content: @Composable () -> Unit) {
  Column(Modifier.widthIn(max = MAX_CONTENT_WIDTH).fillMaxWidth().padding(horizontal = side)) {
    content()
  }
}

private fun <T> Set<T>.toggle(value: T): Set<T> = if (value in this) this - value else this + value

private class RowContext(
  val now: Instant,
  val processor: MarkdownProcessor,
  val requests: Map<String, RuntimeRequest>, // by id, for the state of approvals and questions
  val open: SnapshotStateMap<String, Boolean>,
  val rollbackReason: String?,
  val secretReason: String?,
  val approvals: Map<String, PendingApproval>, // pending, by request id
  val responding: Set<String>,
  val canOperateThread: Boolean,
  val itemVisibility: Map<String, String>,
  val threadId: String,
  val actions: TimelineActions,
  val onToggleRun: (String) -> Unit,
  val onToggleGroup: (String) -> Unit,
  val expandedGroups: Set<String>,
  val subagents: SubagentRowsContext,
)

private fun TimelineRow?.isWorkLog(): Boolean = this is TimelineRow.Work ||
  this is TimelineRow.WorkToggle || this is TimelineRow.WorkLive || this is TimelineRow.Thinking

/** The pending approval [entry] stands for, upstream's `ctx.pendingApprovals.get(requestId)`. */
private fun RowContext.pendingApproval(entry: WorkLogEntry): PendingApproval? =
  (entry.item as? TurnItem.ApprovalRequest)?.let { approvals[it.requestId] }

@Composable
private fun PendingApprovalRow(approval: PendingApproval, context: RowContext) {
  TimelinePendingApprovalRow(
    approval = approval,
    responding = approval.requestId in context.responding,
    canOperateThread = context.canOperateThread,
    onRespondToApproval = context.actions.onRespondToApproval,
  )
}

/** `TimelineRowContent`'s wrapper padding, MessagesTimeline.tsx:1897, and `WorkLogBlock`'s. */
private fun TimelineRow.bottomPadding(continuesWorkLog: Boolean): Dp = when (this) {
  is TimelineRow.TurnFold, is TimelineRow.Working -> 6.dp
  is TimelineRow.Message -> if (entry.user || showMeta) 16.dp else 8.dp
  is TimelineRow.AssistantMeta, is TimelineRow.Plan, is TimelineRow.ContextCompaction -> 16.dp
  is TimelineRow.Event, is TimelineRow.WorktreeSetup -> 8.dp
  is TimelineRow.HtmlRender, is TimelineRow.McpApp -> 8.dp
  is TimelineRow.Work -> if (continuesWorkLog) 0.dp else if (expandedGroup) 4.dp else 8.dp
  is TimelineRow.WorkToggle, is TimelineRow.WorkLive, TimelineRow.Thinking ->
    if (continuesWorkLog) 0.dp else 8.dp
}

/**
 * Keeps the timeline at its true end, the composer's inset included, while [follow] says so:
 * after every layout, so rows arriving, the last row streaming and the composer growing all
 * follow. Upstream's `maintainScrollAtEnd` with `TIMELINE_MAINTAIN_SCROLL_AT_END`
 * (MessagesTimeline.tsx), and its `_SMOOTH` twin while [animated]: the thread is working.
 * Opening a thread lands at its end without one, as `initialScrollAtEnd` does: only a list that
 * has reached its end once glides. A scroll under way, a glide, "Scroll to end" or the user's,
 * is left to finish and the end is checked again after it. Every layout leaves the position in
 * [memory], for the next time the thread's tab is shown.
 */
@Composable
private fun FollowTail(
  state: LazyListState,
  follow: TimelineFollow,
  memory: TimelineMemory,
  anchored: Int?,
  animated: Boolean,
) {
  val threshold: Int = with(LocalDensity.current) {
    TIMELINE_FOLLOW_REARM_THRESHOLD_DP.dp.roundToPx()
  }
  val currentAnchored: Int? by rememberUpdatedState(anchored)
  val currentAnimated: Boolean by rememberUpdatedState(animated)
  LaunchedEffect(state, follow, threshold) {
    var settled: Boolean = false // reached the end once, so the opening jump is behind it
    snapshotFlow { state.layoutInfo to state.isScrollInProgress }.collect { (info, scrolling) ->
      // Not measured yet, or a hidden tab's: no rows reads as being at the end, which would
      // throw away a remembered place before the list ever got there
      if (info.totalItemsCount == 0 || info.viewportSize.height == 0) return@collect
      val last: LazyListItemInfo? = info.visibleItemsInfo.lastOrNull()
      val gap: Int? = timelineEndGap(
        lastVisibleIndex = last?.index,
        lastVisibleEnd = last?.let { it.offset + it.size } ?: 0,
        totalItems = info.totalItemsCount,
        afterContentPadding = info.afterContentPadding,
        viewportEnd = info.viewportEndOffset,
      )
      if (gap != null && gap <= 0) settled = true
      // `rememberTimelinePosition`, with `liveFollowEnabled && !anchoredEndSpace`
      memory.record(
        index = state.firstVisibleItemIndex,
        offset = state.firstVisibleItemScrollOffset,
        following = follow.following && currentAnchored == null,
        atEnd = isTimelineAtEnd(gap, threshold),
      )
      val follows: Boolean = follow.onLayout(gap, threshold, anchored = currentAnchored != null)
      if (!follows || scrolling) return@collect
      val end: Int = info.totalItemsCount - 1
      if (!currentAnimated || !settled) {
        state.scrollToItem(end, Int.MAX_VALUE)
      } else {
        // the last row on screen glides by its gap, else toward it and the next layout finishes
        launch {
          if (gap != null) state.animateScrollBy(gap.toFloat()) else state.animateScrollToItem(end)
        }
      }
    }
  }
}

/**
 * `onTimelineAnchorReady`: scrolls the anchored row to the top once, then leaves it. Upstream
 * reserves end space below the row so it can sit at the top whatever follows; the first prompt
 * is all but always the plugin's first row, so it goes without and the list clamps otherwise.
 */
@Composable
private fun AnchorNewTurn(state: LazyListState, follow: TimelineFollow, anchored: Int?) {
  val messageId: String? = follow.anchor?.takeIf { anchored != null }
  LaunchedEffect(state, follow, messageId) {
    if (messageId == null || anchored == null || !follow.positionAnchor(messageId)) {
      return@LaunchedEffect
    }
    state.animateScrollToItem(anchored)
  }
}

@Composable
private fun TimelineRowContent(row: TimelineRow, context: RowContext) {
  when (row) {
    is TimelineRow.Working -> WorkingRow(row, context.now)
    is TimelineRow.TurnFold -> TurnFoldRow(row, onToggle = { context.onToggleRun(row.runId) })
    is TimelineRow.Message ->
      if (row.entry.user) UserMessageRow(row, context) else AssistantMessageRow(row, context)
    is TimelineRow.AssistantMeta ->
      AssistantMeta(row.entry, context.now, visible = true, Modifier.padding(horizontal = 4.dp))
    is TimelineRow.Work -> Column {
      row.entries.forEach { entry ->
        val label: String =
          row.displayLabel.takeIf { row.entries.size == 1 } ?: entry.displayLabel()
        WorkEntryRow(entry, label, context)
      }
    }
    is TimelineRow.WorkToggle -> WorkLogLine(
      icon = groupIcon(row.kind),
      label = row.summary,
      failed = row.hasFailure,
      onClick = { context.onToggleGroup(row.groupId) },
    )
    is TimelineRow.WorkLive -> context.pendingApproval(row.entry)
      ?.let { approval -> PendingApprovalRow(approval, context) } ?: WorkLogLine(
      icon = workEntryIcon(row.entry),
      label = row.entry.liveLabel(row.active),
      shimmer = if (row.active) Shimmer.ToolShine else null,
      onClick = { context.onToggleGroup(row.groupId) },
    )
    TimelineRow.Thinking ->
      WorkLogLine(icon = "brain", label = "Thinking", shimmer = Shimmer.ActivityFocus)
    is TimelineRow.ContextCompaction -> ContextCompactionRow(row)
    is TimelineRow.Event -> EventRow(row, context)
    is TimelineRow.HtmlRender -> HtmlRenderRow(row.entry)
    is TimelineRow.McpApp -> McpAppRow(row.entry, context.threadId)
    is TimelineRow.Plan -> PlanCard(row.item, context.processor)
    is TimelineRow.WorktreeSetup -> WorktreeSetupCard(
      snapshot = row.snapshot,
      embedded = row.embedded,
      now = context.now,
      onCancel = if (row.embedded) null else context.actions.onCancelWorktreeSetup,
      onOpenTerminal = context.actions.onOpenSetupTerminal,
    )
  }
}

/**
 * `WorkingTimelineRow`, TimelineWorkGroupRows.tsx:276: "Working for 12s" over a hairline, or
 * upstream's `CompactingLabel` with a shimmer while a compaction owns the row.
 */
@Composable
private fun WorkingRow(row: TimelineRow.Working, now: Instant) {
  val start: Instant? = row.startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
  Box(Modifier.fillMaxWidth().bottomHairline().padding(top = 4.dp, bottom = 8.dp)) {
    if (row.compacting) {
      Row(
        modifier = Modifier.height(24.dp).padding(horizontal = 4.dp)
          .activityShimmer(true, Shimmer.ActivityFocus),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Glyph("minimize-2", muted(), 12.dp)
        Text(
          text = start?.let { "Compacting for ${formatWorkingTimer(it, now)}" } ?: "Compacting…",
          color = muted(),
        )
      }
      return@Box
    }
    Text(
      text = start?.let { "Working for ${formatWorkingTimer(it, now)}" } ?: "Working...",
      color = muted(),
      modifier = Modifier.height(24.dp).padding(horizontal = 4.dp),
    )
  }
}

/**
 * `TurnFoldTimelineRow`, MessagesTimeline.tsx:2544: the label and a chevron over a hairline.
 * The button is `select-none`, so a drag that starts on it selects nothing.
 */
@Composable
private fun TurnFoldRow(row: TimelineRow.TurnFold, onToggle: () -> Unit) {
  val source: MutableInteractionSource = remember { MutableInteractionSource() }
  val hovered: Boolean by source.collectIsHoveredAsState()
  val tint: Color = if (hovered) JewelTheme.globalColors.text.normal else muted()
  DisableSelection {
    Row(
      modifier = Modifier.fillMaxWidth().bottomHairline().padding(top = 4.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .hoverable(source)
          .clickable(onClick = onToggle)
          .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(row.label, color = tint)
        Glyph(if (row.expanded) "chevron-down" else "chevron-right", tint)
      }
    }
  }
}

/**
 * `UserMessageRow`, TimelineUserMessageRow.tsx:131: a right-aligned bubble, its meta on hover.
 * Who sent it decides the rest (`resolveUserMessagePresentation`): an automation's prompt
 * (`AutomationMessageRow`) and another agent's message (`UserTimelineRow`) fold behind a
 * `FoldedMessageHeader`, and one T3 Code sent itself says so above the bubble.
 */
@Composable
private fun UserMessageRow(row: TimelineRow.Message, context: RowContext) {
  val message: TurnItem.UserMessage = row.entry.item as TurnItem.UserMessage
  val presentation: UserMessagePresentation =
    remember(message) { resolveUserMessagePresentation(message) }
  val automation: Boolean = presentation.attribution == "automation"
  // An automation shows its prompt without the legacy prefix, and only its text
  val text: String = if (automation) presentation.text else message.text
  // Context links stay in the text and draw as chips; `copyText` is what the Copy action takes
  val copyText: String = remember(text) { stripContextReferences(text) }
  val records: Map<String, JsonElement> = remember(message.context) {
    messageContextRecords(message.context)
  }
  // Upstream's `userImages` go in the grid; files and unknown types stay names
  val (images: List<ChatAttachment>, others: List<ChatAttachment>) = remember(message) {
    if (automation) emptyList<ChatAttachment>() to emptyList()
    else message.attachments.partition(::isImageAttachment)
  }
  val extras: List<String> = remember(message.context, others, automation) {
    // Records the text doesn't cite would be invisible otherwise
    if (automation) emptyList()
    else uncitedContextLabels(message.context, text) + others.map { it.name }
  }
  val senderThreadId: String? = message.senderThreadId
  val senderTitle: String? = senderThreadId?.let(context.actions.threadTitles::get)
  // Messages from other agents fold to one line so the user's own messages stay easy to find
  val fold: MessageFold? = remember(presentation, text, senderTitle) {
    val plainText: String = replaceComposerContextReferences(text) { it.label }
    sentMessageFold(presentation, plainText, senderTitle)
  }
  val folded: Boolean = fold != null
  var expanded: Boolean by remember(row.id) { mutableStateOf(false) }
  // `findRevealRef`: a match inside a folded message opens it
  val findMatch: ThreadFindMatch? = LocalThreadFindHighlight.current?.match
  LaunchedEffect(findMatch) { if (folded && findMatch != null) expanded = true }
  val collapsible: Boolean = remember(text, folded) { !folded && shouldCollapseUserMessage(text) }
  var showAll: Boolean by remember(row.id) { mutableStateOf(false) }
  val source: MutableInteractionSource = remember { MutableInteractionSource() }
  val hovered: Boolean by source.collectIsHoveredAsState()
  BoxWithConstraints(Modifier.fillMaxWidth().hoverable(source)) {
    val bubbleWidth: Dp = maxWidth * 0.8f
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.End,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (presentation.attribution == "t3code") {
        // `text-2xs text-muted-foreground/70`
        Text(
          text = SENT_BY_T3_CODE,
          style = small(),
          color = muted().copy(alpha = 0.7f),
          modifier = Modifier.padding(end = 4.dp),
        )
      }
      intentLabel(message.inputIntent)?.let { intent ->
        Row(
          modifier = Modifier.padding(end = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Glyph("redo-2", muted(), 12.dp)
          Text(intent, style = small(), color = muted())
        }
      }
      Column(
        modifier = Modifier
          .widthIn(max = bubbleWidth)
          .then(if (folded && expanded) Modifier.fillMaxWidth() else Modifier)
          .background(subtle(0.06f), RoundedCornerShape(18.dp))
          .then(if (folded) Modifier else Modifier.padding(12.dp)),
      ) {
        if (fold != null) {
          FoldedMessageHeader(fold, expanded, onToggle = { expanded = !expanded })
        }
        if (!folded || expanded) {
          Column(
            modifier = if (folded) {
              Modifier
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                .heightIn(max = FOLDED_BODY_MAX_HEIGHT)
                .verticalScroll(rememberScrollState())
            } else {
              Modifier
            },
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            // `mb-2` under the grid, less the column's own spacing
            MessageImages(images, Modifier.padding(bottom = 6.dp))
            extras.forEach { line -> Text(line, style = small(), color = muted()) }
            if (text.isNotEmpty()) {
              val clip: Modifier =
                if (collapsible && !showAll && findMatch == null)
                  Modifier.heightIn(max = 176.dp).clip(RectangleClip)
                else Modifier
              ProvideMessageContextRecords(records) {
                CompositionLocalProvider(LocalUserMessageChips provides true) {
                  Box(clip) { MarkdownText(text, context.processor, fill = false) }
                }
              }
            }
            if (collapsible) {
              Box(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                contentAlignment = Alignment.CenterEnd,
              ) {
                Link(
                  text = if (showAll) "Show less" else "Show full message",
                  onClick = { showAll = !showAll },
                  textStyle = small(),
                )
              }
            }
          }
        }
      }
      if (message.status !in QUIET_USER) {
        StatusPill(message.status, JewelTheme.globalColors.text.error)
      }
      // A folded message has no meta until it's opened
      if (!folded || expanded) {
        Row(
          modifier = Modifier.widthIn(max = bubbleWidth).alpha(if (hovered) 1f else 0f),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val openThread: ((String) -> Unit)? = context.actions.onOpenThread
          if (folded && senderThreadId != null && openThread != null) {
            Link("Open thread", onClick = { openThread(senderThreadId) }, textStyle = small())
          }
          Timestamp(row.entry.createdAt, context.now)
          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            row.revertTo?.let { target ->
              IconAction(
                icon = "undo-2",
                tooltip = rollbackTooltip(target, context.rollbackReason),
                enabled = context.rollbackReason == null,
                onClick = { context.actions.onRollback(target) },
              )
            }
            if (copyText.isNotBlank()) CopyAction(copyText)
          }
        }
      }
    }
  }
}

/** A folded body's `max-h-96`, 24rem, scrolled past that. */
private val FOLDED_BODY_MAX_HEIGHT: Dp = 384.dp

private val QUIET_USER: Set<String> = setOf("completed", "pending", "waiting", "running", "")

private val RectangleClip = RoundedCornerShape(0.dp)

/** `UserMessageIntentMarker`: only prompts that didn't start a turn of their own say so. */
private fun intentLabel(intent: String): String? = when (intent) {
  "steer", "promoted_queued_to_steer" -> "Steer"
  "queued_turn" -> "From queue"
  else -> null
}

/** `AssistantTimelineRow`, MessagesTimeline.tsx:2592: plain markdown, no bubble. */
@Composable
private fun AssistantMessageRow(row: TimelineRow.Message, context: RowContext) {
  val message: TurnItem.AssistantMessage = row.entry.item as TurnItem.AssistantMessage
  val text: String = message.text.ifEmpty {
    if (message.streaming || row.suppressEmptyResponse) "" else "(empty response)"
  }
  val source: MutableInteractionSource = remember { MutableInteractionSource() }
  val hovered: Boolean by source.collectIsHoveredAsState()
  // `AssistantCitationSource`: a cited quote pulses over the text it was taken from
  val cited: AssistantCitationHighlight? = LocalAssistantCitationHighlight.current
  var rowCoordinates: LayoutCoordinates? by remember { mutableStateOf(null) }
  val highlightColor: Color = citationHighlightColor()
  val citationPulse: Modifier = if (cited == null) Modifier else Modifier
    .onGloballyPositioned { rowCoordinates = it }
    .drawWithContent { drawCitationHighlight(cited, rowCoordinates, highlightColor) }
  Column(
    Modifier.fillMaxWidth().hoverable(source).then(citationPulse)
      .padding(horizontal = 4.dp, vertical = 2.dp),
  ) {
    // Cut at mermaid and math fences (#83); a message without them takes the plain path
    if (text.isNotEmpty()) {
      AssistantMarkdown(text, message.streaming) { markdown ->
        MarkdownText(markdown, context.processor)
      }
    }
    row.changedFiles?.let { files -> ChangedFilesCard(files, context.actions) }
    if (row.showMeta) {
      AssistantMeta(row.entry, context.now, visible = hovered, Modifier.padding(top = 6.dp))
    }
  }
}

/** `AssistantMessageMeta`, MessagesTimeline.tsx:2701: status, copy, then the time. */
@Composable
private fun AssistantMeta(
  entry: TimelineEntry.Message,
  now: Instant,
  visible: Boolean,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.alpha(if (visible) 1f else 0f),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (entry.item.status != "completed") StatusPill(entry.item.status, muted())
    if (entry.text.isNotBlank() && !entry.streaming) CopyAction(entry.text)
    if (!entry.streaming) Timestamp(entry.item.updatedAt, now)
  }
}

/** `ChangedFilesCard`, ChangedFilesTree.tsx: the turn's checkpoint files under its reply. */
@Composable
private fun ChangedFilesCard(changed: ChangedFiles, actions: TimelineActions) {
  val count: Int = changed.files.size
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 16.dp)
      .background(subtle(0.04f), RoundedCornerShape(10.dp))
      .padding(bottom = 6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "$count changed file${if (count == 1) "" else "s"}",
        style = small(),
        fontWeight = FontWeight.Medium,
      )
      DiffStatLabel(changed.files.sumOf { it.additions }, changed.files.sumOf { it.deletions })
      Spacer(Modifier.weight(1f))
      Row(
        modifier = Modifier.clickable { actions.onDiffRun(changed.run) },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Glyph("file-diff", muted(), 12.dp)
        Text("Open diff", style = small(), color = muted())
      }
    }
    changed.files.forEach { file ->
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { actions.onOpenFile(file.path) }
          .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = file.path,
          style = small(),
          modifier = Modifier.weight(1f),
          maxLines = 1,
          overflow = TextOverflow.StartEllipsis,
        )
        DiffStatLabel(file.additions, file.deletions)
      }
    }
  }
}

/** `DiffStatLabel`: `+12 -3` in success and destructive. */
@Composable
private fun DiffStatLabel(additions: Long?, deletions: Long?) {
  Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    additions?.let { Text("+$it", style = small(), color = Color(0xFF10B981)) }
    deletions?.let { Text("-$it", style = small(), color = Color(0xFFEF4444)) }
  }
}

/** One work log entry: its line, and its details underneath when open. */
@Composable
private fun WorkEntryRow(entry: WorkLogEntry, label: String, context: RowContext) {
  context.pendingApproval(entry)?.let { approval -> return PendingApprovalRow(approval, context) }
  val failedError: Boolean = entry.item is TurnItem.Error && entry.status == ToolStatus.Failed
  if (failedError) return FailedErrorRow(entry, label, context.now)
  val expandable: Boolean = entry.hasDetails()
  val expanded: Boolean = context.open[entry.id] ?: false
  Column(Modifier.fillMaxWidth()) {
    val tone: LabelTone = entry.labelTone()
    WorkLogLine(
      // MessagesTimeline.tsx:5323: warnings and destructive failures trade their icon for an alert
      icon = if (tone == LabelTone.Warning || tone == LabelTone.Error) "circle-alert"
      else workEntryIcon(entry),
      label = label,
      tone = tone,
      failed = entry.isToolLike() && entry.indicatesFailure(),
      timestamp = entry.createdAt,
      now = context.now,
      expanded = expanded.takeIf { expandable },
      onClick = if (expandable) ({ context.open[entry.id] = !expanded }) else null,
    )
    if (expanded) WorkEntryDetails(entry, context)
  }
}

private enum class LabelTone { Tool, Info, Warning, Error }

/** `headingClass`, MessagesTimeline.tsx:5410. */
private fun WorkLogEntry.labelTone(): LabelTone = when {
  sourceActivityKind == "runtime.warning" -> LabelTone.Warning
  indicatesFailure() && !isToolLike() -> LabelTone.Error
  isToolLike() -> LabelTone.Tool
  else -> LabelTone.Info
}

/** Notifications without a detail, created threads and empty todo lists have nothing to open. */
private fun WorkLogEntry.hasDetails(): Boolean = when (val item = item) {
  is TurnItem.TurnItemNotification -> item.detail != null
  is TurnItem.ThreadCreated -> false
  is TurnItem.Reasoning -> item.text.isNotBlank()
  is TurnItem.TodoList -> item.steps.isNotEmpty()
  else -> true
}

/**
 * `WorkLogLine`, WorkLog.tsx:53: a 16px icon in a 24px slot, the muted label, the time on hover
 * and a chevron that turns when the details are open. A [shimmer] is `LiveActivityRow`'s
 * (TimelineWorkGroupRows.tsx:381): the tool shine on the label, the focus on icon and label,
 * the two `w-fit` so the band crosses the text rather than the row.
 */
@Composable
private fun WorkLogLine(
  icon: String,
  label: String,
  tone: LabelTone = LabelTone.Tool,
  failed: Boolean = false,
  timestamp: String? = null,
  now: Instant? = null,
  expanded: Boolean? = null, // null when there's nothing to open
  shimmer: Shimmer? = null,
  onClick: (() -> Unit)? = null,
) {
  val source: MutableInteractionSource = remember { MutableInteractionSource() }
  val hovered: Boolean by source.collectIsHoveredAsState()
  val labelColor: Color = when (tone) {
    LabelTone.Tool -> muted()
    LabelTone.Info -> JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
    LabelTone.Warning -> JewelTheme.globalColors.text.warning
    LabelTone.Error -> JewelTheme.globalColors.text.error
  }
  // `select-none` on the line (WorkLog.tsx:57); the details it opens stay `select-text`
  DisableSelection {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 24.dp)
        .clip(RoundedCornerShape(8.dp))
        .hoverable(source)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 2.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier
          .weight(1f, fill = shimmer == null)
          .activityShimmer(shimmer == Shimmer.ActivityFocus, Shimmer.ActivityFocus),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
          val tint: Color =
            if (tone == LabelTone.Error || tone == LabelTone.Warning) labelColor else muted()
          Glyph(icon, tint, 16.dp)
        }
        Text(
          text = label,
          color = labelColor,
          fontWeight = if (tone == LabelTone.Warning || tone == LabelTone.Error) FontWeight.Medium
          else null,
          modifier = Modifier
            .weight(1f, fill = false)
            .activityShimmer(shimmer == Shimmer.ToolShine, Shimmer.ToolShine),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (failed) Glyph("x", JewelTheme.globalColors.text.error.copy(alpha = 0.4f), 12.dp)
      if (hovered && timestamp != null && now != null) Timestamp(timestamp, now)
      if (expanded != null) {
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
          Glyph(
            name = "chevron-right",
            tint = muted().copy(alpha = 0.7f),
            size = 12.dp,
            modifier = Modifier.rotate(if (expanded) 90f else 0f),
          )
        }
      }
    }
  }
}

/** A failed `error` item: red, its time always shown, the message underneath. */
@Composable
private fun FailedErrorRow(entry: WorkLogEntry, label: String, now: Instant) {
  Column(Modifier.fillMaxWidth()) {
    WorkLogLine(icon = "circle-alert", label = label, tone = LabelTone.Error)
    entry.detail?.let { message ->
      Text(
        text = message,
        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f),
        modifier = Modifier.padding(start = 28.dp, top = 4.dp, bottom = 4.dp),
      )
    }
    Box(Modifier.padding(start = 28.dp)) { Timestamp(entry.createdAt, now) }
  }
}

/** `WorkLogDetails` and `V2ItemInspector`: what an open entry shows. */
@Composable
private fun WorkEntryDetails(entry: WorkLogEntry, context: RowContext) {
  val indent = Modifier.fillMaxWidth().padding(start = 28.dp, top = 2.dp, bottom = 6.dp)
  val gap: (Int) -> Arrangement.Vertical = { Arrangement.spacedBy(it.dp) }
  when (val item = entry.item) {
    is TurnItem.Reasoning -> Column(indent) { MarkdownText(item.text, context.processor) }

    is TurnItem.CommandExecution -> Column(indent, verticalArrangement = gap(6)) {
      Mono(commandDisplayText(item.input), JewelTheme.globalColors.text.normal.copy(alpha = 0.85f))
      item.output?.trimEnd()?.takeIf { it.isNotEmpty() }?.let { Mono(it.takeLast(20_000), muted()) }
      if (item.outputOmitted == true) Text("Output omitted", style = small(), color = muted())
      item.exitCode?.takeIf { it != 0L }?.let { code ->
        Mono("exit $code", JewelTheme.globalColors.text.error)
      }
    }

    is TurnItem.FileChange -> Column(indent, verticalArrangement = gap(2)) {
      entry.changedFiles.forEach { path ->
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = path,
            style = small(),
            modifier = Modifier
              .weight(1f, fill = false)
              .clickable { context.actions.onOpenFile(path) },
            maxLines = 1,
            overflow = TextOverflow.StartEllipsis,
          )
          DiffStatLabel(item.additions, item.deletions)
        }
      }
      Link("Diff", onClick = { context.actions.onDiffFile(item) }, textStyle = small())
    }

    // Pending, it's a `TimelinePendingApprovalRow`; answered, the row keeps the record
    is TurnItem.ApprovalRequest -> Column(indent, verticalArrangement = gap(4)) {
      Text(approvalPresentation(item.requestKind).label, style = small(), color = muted())
      item.appName?.let { Text(it, style = small(), color = muted()) }
      item.prompt?.let { Text(it, color = muted()) }
      if (awaitingResponse(item.requestId, item.status, context.requests)) {
        Text("Waiting on you", style = small(), color = JewelTheme.globalColors.text.warning)
      } else {
        Text(
          text = decisionLabel(context.requests[item.requestId]?.decision, item.options),
          style = small(),
          color = JewelTheme.globalColors.text.normal,
        )
      }
    }

    is TurnItem.UserInputRequest -> Column(indent, verticalArrangement = gap(8)) {
      item.questions.forEach { question -> Text(question.question, color = muted()) }
      if (awaitingResponse(item.requestId, item.status, context.requests)) {
        Text("Waiting on you", style = small(), color = JewelTheme.globalColors.text.warning)
      } else {
        val answers: JsonObject? =
          context.requests[item.requestId]?.answers ?: item.questionAnswer?.answers
        answerLines(item.questions, answers).forEach { line ->
          Text(line, modifier = Modifier.padding(start = 12.dp))
        }
      }
    }

    is TurnItem.TurnItemNotification -> Column(indent) {
      item.detail?.let { Text(it, color = muted()) }
    }

    is TurnItem.TodoList -> Column(indent) { Mono(todoListSteps(item), muted()) }

    is TurnItem.Error, is TurnItem.SystemNotice, is TurnItem.FileSearch, is TurnItem.WebSearch,
    is TurnItem.Compaction -> Column(indent) {
      entry.detail?.let { Mono(it, muted()) }
    }

    // Anything this build doesn't draw: the raw JSON
    else -> Column(indent) {
      val json: String = remember(item) { prettyJson(item.json()) }
      Mono(json, muted())
    }
  }
}

/** `workEntryIconName`, MessagesTimeline.tsx:5102, as lucide names. */
private fun workEntryIcon(entry: WorkLogEntry): String {
  val item: TurnItem = entry.item
  if (item is TurnItem.TurnItemNotification) {
    if (item.outcome == "failed") return "circle-alert"
    return when (item.source.kind) {
      "subagent", "delegated_task" -> "bot"
      "command" -> "terminal"
      "monitor" -> "eye"
      else -> "zap"
    }
  }
  if (item is TurnItem.UserInputRequest || item is TurnItem.ApprovalRequest) {
    return "message-circle"
  }
  if (item is TurnItem.TodoList) return "list-todo"
  return when (entry.action()) {
    ToolAction.Read -> "eye"
    ToolAction.Edit -> "square-pen"
    ToolAction.Command -> "terminal"
    ToolAction.Search -> "globe"
    ToolAction.CodeSearch -> "search"
    ToolAction.ThreadCreate -> "zap"
    ToolAction.Update -> "hammer"
    ToolAction.Other -> when {
      item is TurnItem.DynamicTool -> "wrench"
      item.type == "subagent" -> "bot"
      entry.tone == WorkTone.Error -> "circle-alert"
      entry.tone == WorkTone.Thinking -> "brain"
      entry.tone == WorkTone.Info -> "check"
      else -> "zap"
    }
  }
}

/** `toolGroupSummaryIconName`, MessagesTimeline.tsx:3853. */
private fun groupIcon(kind: Pair<ToolGroupKind, ToolAction?>): String = when (kind.first) {
  ToolGroupKind.Action -> when (kind.second) {
    ToolAction.Read -> "eye"
    ToolAction.Edit -> "square-pen"
    ToolAction.Command -> "terminal"
    ToolAction.Search -> "globe"
    ToolAction.CodeSearch -> "search"
    ToolAction.Other -> "wrench"
    else -> "hammer"
  }
  ToolGroupKind.DynamicTool, ToolGroupKind.Mixed -> "hammer"
  ToolGroupKind.Reasoning -> "brain"
  ToolGroupKind.AgentTool -> "bot"
  ToolGroupKind.ToneTool -> "zap"
  ToolGroupKind.Other -> "wrench"
}

/**
 * `ContextCompactionTimelineRow`, MessagesTimeline.tsx:1522: a label between two hairlines. A
 * title (T3 Code compacted on its own) leads in place of "Context compacted"; a failed one is
 * in the error colour with its reason after it.
 */
@Composable
private fun ContextCompactionRow(row: TimelineRow.ContextCompaction) {
  val label: String = row.title?.takeIf { row.label.startsWith(CONTEXT_COMPACTED) }
    ?.let { title -> title + row.label.removePrefix(CONTEXT_COMPACTED) }
    ?: row.label
  val tint: Color = if (row.failed) JewelTheme.globalColors.text.error else muted()
  val line: Color? = if (row.failed) JewelTheme.globalColors.text.error.copy(alpha = 0.3f) else null
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Hairline(Modifier.weight(1f), line)
    Row(
      modifier = Modifier.activityShimmer(row.active, Shimmer.ActivityFocus),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Glyph(if (row.failed) "circle-alert" else "minimize-2", tint, 12.dp)
      val tokens: CompactionTokenCounts? = row.tokenCounts
      Text(
        text = if (tokens != null) {
          "${row.title ?: CONTEXT_COMPACTED} ${tokens.before} → ${tokens.after} tokens"
        } else label,
        style = small(),
        color = tint,
      )
      row.failure?.let { failure ->
        Text(
          text = "· $failure",
          style = small(),
          color = tint.copy(alpha = 0.8f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
      }
    }
    Hairline(Modifier.weight(1f), line)
  }
}

private const val CONTEXT_COMPACTED: String = "Context compacted"

/**
 * `V2EventTimelineRow`: secret requests and subagents as their cards, links or a group,
 * lifecycle events as dividers, the rest as a card.
 */
@Composable
private fun EventRow(row: TimelineRow.Event, context: RowContext) {
  val item: TurnItem = row.item
  val subagents: List<TurnItem.TurnItemSubagent>? = row.subagents
  if (item is TurnItem.SecretRequest) {
    SecretRequestCard(
      item = item,
      visibility = context.itemVisibility[item.id]
        ?: if (item.threadId == context.threadId) "local" else "inherited",
      disabledReason = context.secretReason,
      onAnswer = context.actions.onAnswerSecret,
    )
    return
  }
  if (item is TurnItem.TurnItemSubagent) {
    if (subagents != null && subagents.size > 1) {
      val groupId: String = subagentGroupId(row.id)
      V2SubagentGroup(
        items = subagents,
        context = context.subagents,
        expanded = groupId in context.expandedGroups,
        onToggle = { context.onToggleGroup(groupId) },
      )
    } else {
      SubagentTimelineLink(item, context.subagents)
    }
    return
  }
  when (item.type) {
    // V2LifecycleRow.tsx: a stop is something you did, so it's muted, not an error.
    "run_interrupt_result" -> SystemDivider(
      icon = "circle-stop",
      label = "Run interrupted",
      tint = muted(),
      detail = (item as? TurnItem.RunInterruptResult)?.message,
    )
    "fork" -> SystemDivider("git-fork", item.title ?: "Forked from conversation", muted())
    "handoff" -> SystemDivider("arrow-right-left", item.title ?: "Handoff", muted())
    else -> EventCard(item, context)
  }
}

/** `TimelineSystemDivider`: icon, label and an optional detail in a pill between two hairlines. */
@Composable
private fun SystemDivider(icon: String, label: String, tint: Color, detail: String? = null) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Hairline(Modifier.weight(1f))
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Glyph(icon, tint, 12.dp)
      Text(label, style = small(), color = tint, fontWeight = FontWeight.Medium)
      if (!detail.isNullOrEmpty()) {
        Text(
          text = "·\u00a0$detail",
          modifier = Modifier.widthIn(max = 320.dp).alpha(0.7f),
          style = small(),
          color = tint,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Hairline(Modifier.weight(1f))
  }
}

/** The generic event card: its title, and the raw JSON on demand. */
@Composable
private fun EventCard(item: TurnItem, context: RowContext) {
  val expanded: Boolean = context.open[item.id] ?: false
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, JewelTheme.globalColors.borders.normal, RoundedCornerShape(10.dp))
      .clip(RoundedCornerShape(10.dp))
      .clickable { context.open[item.id] = !expanded }
      .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = item.title ?: item.type.replace("_", " ").replaceFirstChar { it.uppercase() },
      style = small(),
      fontWeight = FontWeight.Medium,
    )
    if (expanded) {
      val json: String = remember(item) { prettyJson(item.json()) }
      Mono(json, muted())
    }
  }
}

/** `ProposedPlanCard`, a rounded card around the plan's markdown. */
@Composable
private fun PlanCard(plan: TurnItem.ProposedPlan, processor: MarkdownProcessor) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, JewelTheme.globalColors.borders.normal, RoundedCornerShape(22.dp))
      .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // The title is the plan's first find segment, see `threadFindDocuments`
    ThreadFindSegmentText(plan.title ?: "Plan", segment = 0, fontWeight = FontWeight.Medium)
    MarkdownText(plan.markdown, processor)
  }
}

@Composable
private fun StatusPill(status: String, tint: Color) {
  Text(
    text = status,
    style = small(),
    color = tint,
    modifier = Modifier
      .border(1.dp, tint.copy(alpha = 0.25f), RoundedCornerShape(50))
      .padding(horizontal = 6.dp, vertical = 2.dp),
  )
}

/** `TimelineRowTimestamp`: day-aware time, muted. */
@Composable
private fun Timestamp(at: String, now: Instant) {
  val instant: Instant = runCatching { Instant.parse(at) }.getOrNull() ?: return
  Text(formatDayAwareTimestamp(instant, now), style = small(), color = muted())
}

/** A 24px ghost icon button with a tooltip. */
@OptIn(ExperimentalFoundationApi::class) // Jewel's Tooltip
@Composable
private fun IconAction(
  icon: String,
  tooltip: String,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  Tooltip(tooltip = { Text(tooltip) }) {
    Box(
      modifier = Modifier
        .size(24.dp)
        .clip(RoundedCornerShape(8.dp))
        .clickable(enabled = enabled, onClick = onClick),
      contentAlignment = Alignment.Center,
    ) {
      Glyph(icon, muted().copy(alpha = if (enabled) 1f else 0.4f), 12.dp)
    }
  }
}

/** `MessageCopyButton`: copies, then shows a check for a moment. */
@Composable
private fun CopyAction(text: String) {
  var copied: Boolean by remember { mutableStateOf(false) }
  LaunchedEffect(copied) {
    if (copied) {
      kotlinx.coroutines.delay(1_500)
      copied = false
    }
  }
  IconAction(icon = if (copied) "check" else "copy", tooltip = "Copy") {
    CopyPasteManager.getInstance().setContents(StringSelection(text))
    copied = true
  }
}

@Composable
private fun Hairline(modifier: Modifier = Modifier, color: Color? = null) {
  Box(
    modifier.height(1.dp)
      .background(color ?: JewelTheme.globalColors.borders.normal.copy(alpha = 0.7f)),
  )
}

/** `border-b border-border/60`. */
@Composable
private fun Modifier.bottomHairline(): Modifier {
  val color: Color = JewelTheme.globalColors.borders.normal.copy(alpha = 0.6f)
  return drawBehind {
    drawLine(color, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1f)
  }
}


// GFM, as upstream's ChatMarkdown.tsx renders with remark-gfm: tables, strikethrough, autolinks
private fun chatMarkdownProcessor(
  skills: List<ServerProviderSkill>,
): MarkdownProcessor = MarkdownProcessor(
  listOf(
    // Our own table block, so its columns size the browser's way (`ChatMarkdownTable.kt`)
    ChatTableProcessorExtension,
    GitHubStrikethroughProcessorExtension(),
    AutolinkProcessorExtension,
    // Chips first: the favicon processor turns the images it doesn't know into text
    MessageChipsProcessorExtension(skills),
    ExternalLinkFaviconProcessorExtension,
  ),
  // The fence's language as written, for the IDE to resolve (`chatCodeLanguage`)
  languageRecognizer = ::fenceMimeType,
)

private fun chatMarkdownRenderer(
  styling: MarkdownStyling,
  tableStyling: GfmTableStyling,
  linkFavicons: LinkFaviconSource,
): MarkdownBlockRenderer =
  MarkdownBlockRenderer.create(
    styling,
    listOf(
      ChatTableRendererExtension(tableStyling, styling),
      GitHubStrikethroughRendererExtension,
      // Jewel asks the first image renderer only, so the chips' one wraps the favicons'
      MessageChipsRendererExtension(
        ExternalLinkFaviconRendererExtension(linkFavicons).imageRendererExtension,
      ),
    ),
  )

// On 2025.3 `GfmTableColors.create()` defaults read Jewel's `isLightTheme`, a static `val`
// captured once at class-load (`JBColor.isBright()`), so switching from dark to light leaves
// alternate rows dark (`#151B23`). Pass the colours from the live theme instead.
@Composable
private fun chatMarkdownTableStyling(): GfmTableStyling {
  val colors: GlobalColors = JewelTheme.globalColors
  val dark: Boolean = JewelTheme.isDark
  return remember(colors, dark) {
    GfmTableStyling.create(
      colors = GfmTableColors.create(
        borderColor = colors.borders.normal,
        alternateRowBackgroundColor = if (dark) Color(0xFF151B23) else Color(0xFFF6F8FA),
      ),
    )
  }
}

// The bridge's BlockQuote defaults are GitHub's light colours, fixed, so a quote is grey on grey
// in a dark theme. Upstream's index.css draws it with a 2px `--contrast-border` line and
// `--contrast-muted-foreground` text. Keyed on the theme's colours so a theme switch restyles.
// The bridge's default base is the IDE's label font; the composition's text style carries the
// editor size (`EditorSizedText`), so it's passed in.
@Composable
private fun chatMarkdownStyling(): MarkdownStyling {
  val colors: GlobalColors = JewelTheme.globalColors
  val base: TextStyle = JewelTheme.defaultTextStyle
  return remember(colors, base) {
    MarkdownStyling.create(
      baseTextStyle = base,
      heading = chatMarkdownHeading(base, colors),
      blockQuote = MarkdownStyling.BlockQuote.create(
        lineWidth = 2.dp,
        lineColor = colors.borders.normal,
        textColor = colors.text.info,
      ),
    )
  }
}

// The bridge's headings are GitHub's README sizes (h1 2em, h2 1.5em) with a rule under h1 and h2,
// which swamp a short reply. Upstream's index.css sizes them over a `text-sm` (0.875rem) body:
// h1 1.25rem, h2 1.125rem, h3 1rem, h4 to h6 0.875rem, all semibold at line-height 1.3, no rule.
// Same ratios over [base] here; spacing stays the bridge's. Its h6 is GitHub's fixed light grey,
// upstream's is `--contrast-muted-foreground`, so it takes the quote's info colour.
private fun chatMarkdownHeading(base: TextStyle, colors: GlobalColors): MarkdownStyling.Heading {
  fun inlines(rem: Float, color: Color = base.color): InlinesStyling = InlinesStyling.create(
    base.copy(
      color = color,
      fontSize = base.fontSize * (rem / 0.875f),
      lineHeight = base.fontSize * (rem / 0.875f) * 1.3f,
      fontWeight = FontWeight.SemiBold,
    ),
  )
  return MarkdownStyling.Heading.create(
    baseTextStyle = base,
    h1 = MarkdownStyling.Heading.H1.create(base, inlines(1.25f), underlineWidth = 0.dp),
    h2 = MarkdownStyling.Heading.H2.create(base, inlines(1.125f), underlineWidth = 0.dp),
    h3 = MarkdownStyling.Heading.H3.create(base, inlines(1f)),
    h4 = MarkdownStyling.Heading.H4.create(base, inlines(0.875f)),
    h5 = MarkdownStyling.Heading.H5.create(base, inlines(0.875f)),
    h6 = MarkdownStyling.Heading.H6.create(base, inlines(0.875f, colors.text.info)),
  )
}

@Composable
private fun MarkdownText(text: String, processor: MarkdownProcessor, fill: Boolean = true) {
  // Find binds segments to the document's own blocks, so other markdown in the row stays plain
  val find: ThreadFindHighlight? =
    LocalThreadFindHighlight.current?.takeIf { it.document.source == text }
  // A cited quote binds the same way, to the document the row's highlight was built from
  val cited: AssistantCitationHighlight? = LocalAssistantCitationHighlight.current
    ?.takeIf { find == null && it.document.source == text }
  val blocks: List<MarkdownBlock> = find?.document?.blocks ?: cited?.document?.blocks
    ?: remember(text) { processor.processMarkdownDocument(text) }
  val renderer: MarkdownBlockRenderer = when {
    find != null -> threadFindRenderer(JewelTheme.markdownBlockRenderer, find)
    cited != null -> assistantCitationRenderer(JewelTheme.markdownBlockRenderer, cited)
    else -> JewelTheme.markdownBlockRenderer
  }
  val modifier: Modifier = if (fill) Modifier.fillMaxWidth() else Modifier
  // Jewel's default `onUrlClick` is a no-op, so a link does nothing until it's told where to go.
  // Upstream's markdown anchors open in the system browser; the IDE's `BrowserUtil` is that here.
  // The renderer goes in by hand: on 2025.3 this overload's default is a bare
  // `DefaultMarkdownBlockRenderer(styling)` with no extensions, not the one
  // `ProvideMarkdownStyling` set, so chips and favicons rendered as their markdown there. 263
  // reads `JewelTheme.markdownBlockRenderer` for the default, which hid it under `runHarness`.
  // Jewel caches rendered inline spans by block, without including the inline renderer.
  // Recreate that composition for a new query/selection so old highlights can't survive it.
  key(find?.query, find?.match, find?.navigation, cited) {
    Markdown(
      markdownBlocks = blocks,
      markdown = text,
      modifier = modifier,
      onUrlClick = { url -> BrowserUtil.browse(url) },
      blockRenderer = renderer,
    )
  }
}

@Composable
private fun Mono(text: String, color: Color) {
  Text(text = text, style = JewelTheme.editorTextStyle, color = color)
}

// `hasQueuedTurns` (ChatView.tsx:2998): the queue joins the footer only while it shows something
private fun hasQueuedTurns(queue: QueuedRunsState?): Boolean =
  queue?.workflow?.queuedRuns?.isNotEmpty() == true

// `thread.steerQueuedMessage`, `steerNext` (QueuedRunsControl.tsx:183): Send now on the first
// queued message, live under the row's rule. Null when it isn't, so the action is disabled.
private fun queuedSteerShortcut(
  state: QueuedRunsState,
  actions: QueuedRunsActions,
): (() -> Boolean)? {
  val first: QueuedThreadRun = state.workflow.queuedRuns.firstOrNull() ?: return null
  if (!canSendQueuedRun(state.workflow) || !state.enabled || state.busy) return null
  return {
    actions.onSendNow(first.run.id)
    true
  }
}

// `thread.editQueuedMessage` (ChatView.tsx:5890): the last queued message into the composer, live
// under the strip's Edit rule and not while one is already being edited.
private fun queuedEditShortcut(
  state: QueuedRunsState,
  actions: QueuedRunsActions,
): (() -> Boolean)? {
  val latest: QueuedThreadRun = state.workflow.queuedRuns.lastOrNull() ?: return null
  if (!isQueuedRunEditable(latest)) return null
  if (!canEditQueuedRun(state.enabled && !state.busy, state.editingRunId)) return null
  return {
    actions.onEdit(latest)
    true
  }
}
