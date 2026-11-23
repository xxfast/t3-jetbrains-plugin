package io.github.xxfast.t3code.plugin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.xxfast.t3code.protocol.Project
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.Orientation
import org.jetbrains.jewel.ui.component.Divider
import org.jetbrains.jewel.ui.component.Icon
import org.jetbrains.jewel.ui.component.IconButton
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.component.TextField
import org.jetbrains.jewel.ui.icon.IconKey
import org.jetbrains.jewel.ui.icons.AllIconsKeys

/** The keys `resolveShortcutCommand` reads, as a browser's lowercase `event.key`. */
private val SHORTCUT_KEYS: Map<Key, String> = mapOf(
  Key.One to "1", Key.Two to "2", Key.Three to "3", Key.Four to "4", Key.Five to "5",
  Key.Six to "6", Key.Seven to "7", Key.Eight to "8", Key.Nine to "9", Key.N to "n",
)

/**
 * The command palette, apps/web/src/components/CommandPalette.tsx: a search field, the groups
 * the query leaves, the legend. [rootGroups] are Actions and Recent Threads; a query at the root
 * also searches [threadSearchItems] and [projectSearchItems]. A submenu pushes its view, and
 * Backspace on an empty query or the back arrow pops it; popping the last one closes, as does
 * Esc. [initialView] opens on a submenu, Back from it lands on the root. [onRun] gets an action
 * to run; the palette closes first unless it's `keepOpen`.
 */
@Composable
fun CommandPalette(
  rootGroups: List<CommandPaletteGroup>,
  projectSearchItems: List<CommandPaletteItem>,
  threadSearchItems: List<CommandPaletteItem>,
  initialView: CommandPaletteView?,
  projects: List<Project>,
  favicons: Map<String, ImageBitmap>,
  isMac: Boolean,
  onRun: (CommandPaletteItem) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val query: TextFieldState = rememberTextFieldState()
  val text: String = query.text.toString()
  var views: List<CommandPaletteViewEntry> by remember {
    val opened: CommandPaletteSearchState = createCommandPaletteSearchState()
    val pushed: CommandPaletteSearchState = initialView
      ?.let { reduceCommandPaletteSearchState(opened, CommandPaletteSearchAction.Push(it)) }
      ?: opened
    mutableStateOf(pushed.views)
  }
  val currentView: CommandPaletteView? = views.lastOrNull()?.view
  val mode: CommandPaletteMode = getCommandPaletteMode(currentView)

  fun dispatch(action: CommandPaletteSearchAction) {
    val state = CommandPaletteSearchState(query.text.toString(), views)
    if (action == CommandPaletteSearchAction.Back && state.views.isEmpty()) {
      onClose()
      return
    }
    val next: CommandPaletteSearchState = reduceCommandPaletteSearchState(state, action)
    views = next.views
    if (next.query != state.query) query.setTextAndPlaceCursorAtEnd(next.query)
  }

  val groups: List<CommandPaletteGroup> =
    remember(rootGroups, projectSearchItems, threadSearchItems, currentView, text) {
      filterCommandPaletteGroups(
        activeGroups = currentView?.groups ?: rootGroups,
        query = text,
        isInSubmenu = currentView != null,
        allOptions = CommandPaletteAllOptions(
          rootGroups = rootGroups,
          nestedItems = buildNestedSearchItems(
            rootGroups.firstOrNull { it.value == "actions" }?.items.orEmpty(),
            text,
          ),
        ),
        projectSearchItems = projectSearchItems,
        threadSearchItems = threadSearchItems,
      )
    }
  val items: List<CommandPaletteItem> = groups.flatMap { it.items }
  // Upstream's `autoHighlight="always"`: a new query or view highlights the first row again.
  // Held by value, so rows refreshing under it (a thread streaming) keep the highlight
  var highlightedValue: String? by remember(text, views) { mutableStateOf(null) }
  val highlighted: Int = items.indexOfFirst { it.value == highlightedValue && !it.disabled }
    .takeIf { it >= 0 }
    ?: nextEnabledIndex(items, from = -1, step = 1)
  // Bumped by arrow keys only, so hovering never scrolls the list
  var revealed: Int by remember { mutableIntStateOf(0) }
  val focus: FocusRequester = remember { FocusRequester() }
  LaunchedEffect(Unit) { focus.requestFocus() }

  // `executeItem`: a submenu pushes its view, an action runs
  fun pick(item: CommandPaletteItem) {
    if (item.disabled) return
    if (item.kind == CommandPaletteItemKind.Submenu) {
      dispatch(CommandPaletteSearchAction.Push(CommandPaletteView(item.groups, item.initialQuery)))
      return
    }
    onRun(item)
  }

  // `handleKeyDown`, CommandPalette.tsx:2894, plus the list's own arrows and Enter
  fun handleKeyDown(event: KeyEvent): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val command: String? = SHORTCUT_KEYS[event.key]?.let { key ->
      resolveShortcutCommand(
        key = key,
        meta = event.isMetaPressed,
        ctrl = event.isCtrlPressed,
        alt = event.isAltPressed,
        shift = event.isShiftPressed,
        isMac = isMac,
      )
    }
    if (command != null) {
      items.firstOrNull { it.shortcutCommand == command && !it.disabled }?.let(::pick)
      return true
    }
    if (event.key == Key.Backspace && query.text.isEmpty()) {
      dispatch(CommandPaletteSearchAction.Back)
      return true
    }
    if (event.isCtrlPressed || event.isShiftPressed || event.isAltPressed || event.isMetaPressed) {
      return false
    }
    when (event.key) {
      Key.DirectionDown, Key.DirectionUp -> {
        val step: Int = if (event.key == Key.DirectionDown) 1 else -1
        highlightedValue = items.getOrNull(nextEnabledIndex(items, highlighted, step))?.value
        revealed++
      }

      Key.Enter, Key.NumPadEnter -> items.getOrNull(highlighted)?.let(::pick)
      Key.Escape -> onClose()
      else -> return false
    }
    return true
  }

  Column(modifier.width(640.dp).heightIn(max = 480.dp)) {
    TextField(
      state = query,
      modifier = Modifier
        .fillMaxWidth()
        .padding(8.dp)
        .focusRequester(focus)
        .onPreviewKeyEvent(::handleKeyDown),
      placeholder = { Text(getCommandPaletteInputPlaceholder(mode)) },
      leadingIcon = {
        if (mode == CommandPaletteMode.Submenu) {
          IconButton(
            onClick = { dispatch(CommandPaletteSearchAction.Back) },
            modifier = Modifier.padding(end = 6.dp).size(20.dp),
          ) {
            Icon(AllIconsKeys.Actions.Back, contentDescription = "Back")
          }
        } else {
          Icon(
            AllIconsKeys.Actions.Search,
            contentDescription = null,
            modifier = Modifier.padding(end = 6.dp).size(16.dp),
          )
        }
      },
    )
    Divider(Orientation.Horizontal, Modifier.fillMaxWidth())
    CommandPaletteContent(
      groups = groups,
      highlighted = items.getOrNull(highlighted)?.value,
      revealed = revealed,
      projects = projects,
      favicons = favicons,
      isMac = isMac,
      onHighlight = { value -> highlightedValue = value },
      onPick = ::pick,
      modifier = Modifier.weight(1f),
    )
    Divider(Orientation.Horizontal, Modifier.fillMaxWidth())
    CommandPaletteFooter(
      inSubmenu = mode == CommandPaletteMode.Submenu,
      highlighted = items.getOrNull(highlighted),
    )
  }
}

/**
 * The scrolling results, apps/web/src/components/CommandPaletteResults.tsx: each group's heading
 * then its rows, or the empty state.
 */
@Composable
private fun CommandPaletteContent(
  groups: List<CommandPaletteGroup>,
  highlighted: String?,
  revealed: Int,
  projects: List<Project>,
  favicons: Map<String, ImageBitmap>,
  isMac: Boolean,
  onHighlight: (value: String) -> Unit,
  onPick: (CommandPaletteItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (groups.isEmpty()) {
    Box(modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.TopCenter) {
      Text("No results", color = JewelTheme.globalColors.text.info)
    }
    return
  }
  val byId: Map<String, Project> = remember(projects) { projects.associateBy { it.id } }
  Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(8.dp)) {
    groups.forEach { group ->
      Text(
        group.label,
        style = small(),
        color = JewelTheme.globalColors.text.info,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
      )
      group.items.forEach { item ->
        CommandPaletteResultRow(
          item = item,
          project = item.projectId?.let(byId::get),
          favicon = item.projectId?.let(favicons::get),
          active = item.value == highlighted,
          revealed = revealed,
          shortcutLabel = item.shortcutLabel
            ?: shortcutLabelForCommand(item.shortcutCommand, isMac),
          onHover = { if (!item.disabled) onHighlight(item.value) },
          onClick = { onPick(item) },
        )
      }
    }
  }
}

/**
 * `CommandPaletteResultRow`, CommandPaletteResults.tsx:185: icon, title over a muted
 * description (or why it matched), then the timestamp, the shortcut or a submenu's chevron on
 * the right. The highlighted row scrolls into view on [revealed].
 */
@OptIn(ExperimentalComposeUiApi::class) // onPointerEvent
@Composable
private fun CommandPaletteResultRow(
  item: CommandPaletteItem,
  project: Project?,
  favicon: ImageBitmap?,
  active: Boolean,
  revealed: Int,
  shortcutLabel: String?,
  onHover: () -> Unit,
  onClick: () -> Unit,
) {
  val interactions: MutableInteractionSource = remember { MutableInteractionSource() }
  val requester: BringIntoViewRequester = remember { BringIntoViewRequester() }
  LaunchedEffect(revealed) { if (active && revealed > 0) requester.bringIntoView() }
  val description: String? = item.matchHint?.let { "${it.label}: ${it.text}" } ?: item.description
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(44.dp)
      .bringIntoViewRequester(requester)
      .clip(RoundedCornerShape(6.dp))
      .background(if (active) subtle(0.1f) else Color.Transparent)
      // The pointer moving, not a row sliding under it as the list scrolls to a key press.
      // cmdk highlights on `pointermove` for the same reason
      .onPointerEvent(PointerEventType.Move) { onHover() }
      .clickable(
        interactionSource = interactions,
        indication = null,
        enabled = !item.disabled,
        onClick = onClick,
      )
      .alpha(if (item.disabled) 0.5f else 1f)
      .padding(horizontal = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (item.icon == CommandPaletteIcon.Project && project != null) {
      ProjectIcon(project, favicon)
    } else {
      Icon(
        iconKeyOf(item.icon),
        contentDescription = null,
        modifier = Modifier
          .size(16.dp)
          .alpha(if (item.icon == CommandPaletteIcon.NoProject) 0.5f else 1f),
      )
    }
    Column(Modifier.weight(1f)) {
      Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
      if (!description.isNullOrEmpty()) {
        Text(
          description,
          style = small(),
          color = JewelTheme.globalColors.text.info,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (item.timestamp != null) {
      Text(item.timestamp, style = small(), color = JewelTheme.globalColors.text.info)
    }
    if (shortcutLabel != null) {
      Text(shortcutLabel, style = small(), color = JewelTheme.globalColors.text.info)
    }
    if (item.kind == CommandPaletteItemKind.Submenu) {
      Icon(
        AllIconsKeys.General.ChevronRight,
        contentDescription = null,
        modifier = Modifier.size(16.dp).alpha(0.6f),
      )
    }
  }
}

/** The IDE's nearest to upstream's lucide icon for each row. */
private fun iconKeyOf(icon: CommandPaletteIcon): IconKey = when (icon) {
  CommandPaletteIcon.Project, CommandPaletteIcon.Folder, CommandPaletteIcon.NoProject ->
    AllIconsKeys.Nodes.Folder

  CommandPaletteIcon.Thread -> AllIconsKeys.Toolwindows.ToolWindowMessages
  CommandPaletteIcon.NewThread -> AllIconsKeys.General.Add
  CommandPaletteIcon.Find -> AllIconsKeys.Actions.Search
  CommandPaletteIcon.Copy -> AllIconsKeys.Actions.Copy
  CommandPaletteIcon.Restart -> AllIconsKeys.Actions.Restart
  CommandPaletteIcon.AddProject -> AllIconsKeys.Actions.NewFolder
  CommandPaletteIcon.Settings -> AllIconsKeys.General.Settings
}

/**
 * The legend, CommandPaletteContent.tsx:57. Enter says what the highlighted row does,
 * `footerActionLabel` (CommandPalette.tsx:3229): open a thread or a submenu, run an action.
 * Backspace only in a submenu, where it goes back.
 */
@Composable
private fun CommandPaletteFooter(inSubmenu: Boolean, highlighted: CommandPaletteItem?) {
  val enter: String = when {
    highlighted == null -> "Select"
    highlighted.threadId != null || highlighted.kind == CommandPaletteItemKind.Submenu -> "Open"
    else -> "Run"
  }
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    KbdGroup(listOf("↑", "↓"), "Navigate")
    KbdGroup(listOf("Enter"), enter)
    if (inSubmenu) KbdGroup(listOf("Backspace"), "Back")
    KbdGroup(listOf("Esc"), "Close")
  }
}

/** Upstream's `KbdGroup`: key caps, then what they do. */
@Composable
private fun KbdGroup(keys: List<String>, label: String) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    keys.forEach { key -> Kbd(key) }
    Text(label, style = small(), color = JewelTheme.globalColors.text.info)
  }
}
