package app.marlboroadvance.mpvex.ui.browser.components

import android.app.Activity
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import app.marlboroadvance.mpvex.ui.theme.orBlackInAmoled
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.node.Ref
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.preferences.PreferenceTopBar

/**
 * M3 Expressive Browser Top Bar
 * Optimized for performance by reducing layout-phase tracking.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowserTopBar(
  title: String,
  isInSelectionMode: Boolean,
  selectedCount: Int,
  totalCount: Int,
  onCancelSelection: () -> Unit,
  modifier: Modifier = Modifier,
  onBackClick: (() -> Unit)? = null,
  onSortClick: (() -> Unit)? = null,
  onSettingsClick: (() -> Unit)? = null,
  onDeleteClick: (() -> Unit)? = null,
  onRenameClick: (() -> Unit)? = null,
  isSingleSelection: Boolean = false,
  onInfoClick: (() -> Unit)? = null,
  onShareClick: (() -> Unit)? = null,
  onPlayClick: (() -> Unit)? = null,
  onBlacklistClick: (() -> Unit)? = null,
  onSelectAll: (() -> Unit)? = null,
  onDeselectAll: (() -> Unit)? = null,
  additionalActions: @Composable RowScope.() -> Unit = { },
  onTitleLongPress: (() -> Unit)? = null,
  useRemoveIcon: Boolean = false,
  onAddToPlaylistClick: (() -> Unit)? = null,
  subtitle: String? = null,
  onMarkAsClick: (() -> Unit)? = null,
  onExtractAudioClick: (() -> Unit)? = null,
  extractAudioEnabled: Boolean = true,
  selectionSummary: String? = null,
  /** No effect: Select all / Deselect all is always shown. Kept so existing callers compile. */
  showSelectAllWithActions: Boolean = false,
  /** Search: the icon shows when [onSearchClick] is set; [searchActive] swaps the bar for the field. */
  onSearchClick: (() -> Unit)? = null,
  searchActive: Boolean = false,
  searchQuery: String = "",
  onSearchQueryChange: (String) -> Unit = {},
  onSearchClose: () -> Unit = {},
  searchPlaceholder: String = "",
  /** Large collapsing title for the normal (non-search, non-selection) bar; used by settings screens. */
  largeTitle: Boolean = false,
  /** Fills the bar when content scrolls under it; the screen connects its nestedScrollConnection. */
  scrollBehavior: TopAppBarScrollBehavior? = null,
  /** Medium flexible bar for folder and playlist names: two lines, collapsing to one on scroll. */
  wrapTitle: Boolean = false,
  /** Links the selected folder or video to a show; [linkShowLabel] is its label. */
  onLinkShowClick: (() -> Unit)? = null,
  linkShowLabel: String = "",
) {
  // The last selection is kept so the selection bar doesn't drop to "0 selected" while it fades out.
  val lastSelection = remember { Ref<SelectionBarState>() }
  if (isInSelectionMode) {
    lastSelection.value =
      SelectionBarState(
        selectedCount = selectedCount,
        totalCount = totalCount,
        isSingleSelection = isSingleSelection,
        summary = selectionSummary,
        onInfo = onInfoClick,
        onExtractAudio = onExtractAudioClick,
        extractAudioEnabled = extractAudioEnabled,
        onLinkShow = onLinkShowClick,
        linkShowLabel = linkShowLabel,
      )
  }
  // The field takes focus only when search is opened, not each time it comes back on screen
  // (after a selection, or returning from another screen), so the keyboard doesn't reappear.
  var searchFocused by rememberSaveable { mutableStateOf(false) }
  SideEffect(searchActive) {
    if (!searchActive) searchFocused = false
  }
  val mode = when {
    isInSelectionMode -> TopBarMode.Selection
    searchActive && onSearchClick != null -> TopBarMode.Search
    else -> TopBarMode.Normal
  }
  val fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
  val fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
  // The large settings title is taller than the selection bar, so the height animates too.
  val sizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()

  AnimatedContent(
    targetState = mode,
    modifier = modifier,
    transitionSpec = {
      fadeIn(fadeInSpec) togetherWith fadeOut(fadeOutSpec) using
        SizeTransform(clip = false) { _, _ -> sizeSpec }
    },
    label = "browserTopBar",
  ) { shownMode ->
    when (shownMode) {
      TopBarMode.Selection -> lastSelection.value?.let { selection ->
        SelectionTopBar(
          selectedCount = selection.selectedCount,
          totalCount = selection.totalCount,
          onCancel = onCancelSelection,
          onDelete = onDeleteClick,
          onRename = onRenameClick,
          isSingleSelection = selection.isSingleSelection,
          onInfo = selection.onInfo,
          onShare = onShareClick,
          onPlay = onPlayClick,
          onBlacklist = onBlacklistClick,
          onSelectAll = onSelectAll,
          onDeselectAll = onDeselectAll,
          useRemoveIcon = useRemoveIcon,
          onAddToPlaylist = onAddToPlaylistClick,
          onMarkAs = onMarkAsClick,
          onExtractAudio = selection.onExtractAudio,
          extractAudioEnabled = selection.extractAudioEnabled,
          onLinkShow = selection.onLinkShow,
          linkShowLabel = selection.linkShowLabel,
          summary = selection.summary,
          scrollBehavior = scrollBehavior,
        )
      }
      TopBarMode.Search ->
        SearchTopBar(
          query = searchQuery,
          onQueryChange = onSearchQueryChange,
          onClose = onSearchClose,
          placeholder = searchPlaceholder,
          autoFocus = !searchFocused,
          onAutoFocused = { searchFocused = true },
        )
      TopBarMode.Normal ->
        NormalTopBar(
          title = title,
          subtitle = subtitle,
          onBackClick = onBackClick,
          onSortClick = onSortClick,
          onSettingsClick = onSettingsClick,
          additionalActions = additionalActions,
          onTitleLongPress = onTitleLongPress,
          onSearchClick = onSearchClick,
          largeTitle = largeTitle,
          scrollBehavior = scrollBehavior,
          wrapTitle = wrapTitle,
        )
    }
  }
}

/** Round tonal button of the browser top bars, matching the ones on the bottom sheets. */
@Composable
fun TopBarIconButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  contentColor: Color = MaterialTheme.colorScheme.onSurface,
  containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
  FilledTonalIconButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    shapes = IconButtonDefaults.shapes(),
    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = containerColor, contentColor = contentColor),
  ) {
    Icon(icon, contentDescription = contentDescription)
  }
}

private enum class TopBarMode { Normal, Search, Selection }

/** The selection values that change when the selection is cleared. */
private class SelectionBarState(
  val selectedCount: Int,
  val totalCount: Int,
  val isSingleSelection: Boolean,
  val summary: String?,
  val onInfo: (() -> Unit)?,
  val onExtractAudio: (() -> Unit)?,
  val extractAudioEnabled: Boolean,
  val onLinkShow: (() -> Unit)?,
  val linkShowLabel: String,
)

/** Search field that takes over the top bar: back/close, the query, and a clear button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopBar(
  query: String,
  onQueryChange: (String) -> Unit,
  onClose: () -> Unit,
  placeholder: String,
  autoFocus: Boolean,
  onAutoFocused: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val focusRequester = remember { FocusRequester() }
  val focusManager = LocalFocusManager.current
  val keyboard = LocalSoftwareKeyboardController.current
  LaunchedEffect(Unit) {
    if (autoFocus) {
      focusRequester.requestFocus()
      onAutoFocused()
    }
  }
  ResizeForKeyboardEffect()

  val clearEnterEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
  val clearEnterSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

  TopAppBar(
    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
    navigationIcon = {
      TopBarIconButton(
        icon = ImageVector.vectorResource(R.drawable.ic_sym_arrow_back),
        contentDescription = stringResource(R.string.search_close),
        onClick = onClose,
      )
    },
    title = {
      TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(focusRequester),
        // The top bar's title style would otherwise make the query title-sized.
        textStyle = MaterialTheme.typography.bodyLarge,
        placeholder = {
          Text(
            placeholder,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        leadingIcon = {
          Icon(ImageVector.vectorResource(R.drawable.ic_sym_search_fill), contentDescription = null)
        },
        trailingIcon = {
          AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(clearEnterEffects) + scaleIn(clearEnterSpatial),
            exit = fadeOut(clearEnterEffects) + scaleOut(clearEnterEffects),
          ) {
            IconButton(
              onClick = {
                onQueryChange("")
                focusRequester.requestFocus()
                keyboard?.show()
              },
              shapes = IconButtonDefaults.shapes(),
            ) {
              Icon(
                ImageVector.vectorResource(R.drawable.ic_sym_close),
                contentDescription = stringResource(R.string.search_clear),
              )
            }
          }
        },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
          onSearch = {
            keyboard?.hide()
            focusManager.clearFocus()
          },
        ),
        colors = TextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          focusedIndicatorColor = Color.Transparent,
          unfocusedIndicatorColor = Color.Transparent,
          disabledIndicatorColor = Color.Transparent,
        ),
      )
    },
    // Same width cap as the result lists below it.
    modifier = modifier.readableContentWidth(),
  )
}

/**
 * Makes the window report the keyboard as an inset (instead of panning) while a search field is on
 * screen, so the result lists can pad for it. Other screens keep the window's own mode.
 */
@Composable
private fun ResizeForKeyboardEffect() {
  val window = (LocalContext.current as? Activity)?.window ?: return
  DisposableEffect(window) {
    KeyboardResizeMode.acquire(window)
    onDispose { KeyboardResizeMode.release(window) }
  }
}

/** Counted, because two search bars overlap for a moment during a screen transition. */
private object KeyboardResizeMode {
  private var users = 0
  private var previousMode = 0

  fun acquire(window: Window) {
    if (users++ == 0) {
      previousMode = window.attributes.softInputMode
      @Suppress("DEPRECATION")
      window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }
  }

  fun release(window: Window) {
    if (--users == 0) window.setSoftInputMode(previousMode)
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NormalTopBar(
  title: String,
  subtitle: String?,
  onBackClick: (() -> Unit)?,
  onSortClick: (() -> Unit)?,
  onSettingsClick: (() -> Unit)?,
  additionalActions: @Composable RowScope.() -> Unit,
  modifier: Modifier = Modifier,
  onTitleLongPress: (() -> Unit)?,
  onSearchClick: (() -> Unit)? = null,
  largeTitle: Boolean = false,
  scrollBehavior: TopAppBarScrollBehavior? = null,
  wrapTitle: Boolean = false,
) {
  val colors = TopAppBarDefaults.topAppBarColors(
    // Opaque when the bar reacts to scroll, so the list can't show through the colour fade.
    containerColor = if (scrollBehavior != null) MaterialTheme.colorScheme.surface else Color.Transparent,
    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.orBlackInAmoled(),
    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
    actionIconContentColor = MaterialTheme.colorScheme.onSurface,
  )
  // [expanded] is only true in the lower row of the medium flexible bar.
  val titleText: @Composable (expanded: Boolean, modifier: Modifier) -> Unit = { expanded, textModifier ->
    Text(
      text = title,
      // Expressive emphasized styles replace the manual ExtraBold on the base style.
      style = when {
        expanded -> MaterialTheme.typography.headlineMediumEmphasized
        onBackClick == null -> MaterialTheme.typography.headlineSmallEmphasized
        else -> MaterialTheme.typography.titleLargeEmphasized
      },
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = if (expanded) 2 else 1,
      // A folder name in the small bar keeps its end too, so "Season 1" and "Season 2" stay apart.
      overflow = if (!wrapTitle && onBackClick != null) TextOverflow.MiddleEllipsis else TextOverflow.Ellipsis,
      // A plain tap on the title does nothing (it used to silently toggle dark mode).
      modifier = if (onTitleLongPress != null) {
        textModifier.pointerInput(onTitleLongPress) {
          detectTapGestures(onLongPress = { onTitleLongPress() })
        }
      } else {
        textModifier
      },
    )
  }
  val titleContent: @Composable () -> Unit = { titleText(false, Modifier) }
  val navigationIconContent: @Composable () -> Unit = {
      if (onBackClick != null) {
        val backIcon = ImageVector.vectorResource(R.drawable.ic_sym_arrow_back)
        val backLabel = stringResource(R.string.back)
        if (largeTitle) {
          // Settings screens keep the plain back arrow of the other preference screens.
          IconButton(onClick = onBackClick, shapes = IconButtonDefaults.shapes()) {
            Icon(backIcon, contentDescription = backLabel)
          }
        } else {
          TopBarIconButton(backIcon, backLabel, onBackClick)
        }
      }
    }
  val actionsContent: @Composable RowScope.() -> Unit = {
      additionalActions()
      if (onSearchClick != null) {
        TopBarIconButton(
          icon = ImageVector.vectorResource(R.drawable.ic_sym_search_fill),
          contentDescription = stringResource(R.string.search),
          onClick = onSearchClick,
        )
      }
      if (onSortClick != null) {
        TopBarIconButton(
          icon = ImageVector.vectorResource(R.drawable.ic_sym_sort_by_alpha_fill),
          contentDescription = stringResource(R.string.sort),
          onClick = onSortClick,
        )
      }
      if (onSettingsClick != null) {
        // Small dot when an app update is waiting. Outside the button, whose circle would clip it.
        app.marlboroadvance.mpvex.ui.update.SettingsIconWithUpdateDot {
          TopBarIconButton(
            icon = ImageVector.vectorResource(R.drawable.ic_sym_settings_fill),
            contentDescription = stringResource(R.string.settings),
            onClick = onSettingsClick,
          )
        }
      }
    }

  if (largeTitle && scrollBehavior != null) {
    // Settings screens: the same large flexible bar as the other preference screens.
    PreferenceTopBar(
      title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
      navigationIcon = navigationIconContent,
      actions = actionsContent,
      scrollBehavior = scrollBehavior,
      modifier = modifier,
      large = true,
    )
  } else if (wrapTitle) {
    // TwoRowsTopAppBar is the medium flexible bar with a separate title per row, so the name can
    // take two lines when expanded and one when collapsed. It adds no bottom padding of its own.
    val bottomPadding = Modifier.padding(bottom = MaterialTheme.spacing.medium)
    val hasSubtitle = !subtitle.isNullOrBlank()
    TwoRowsTopAppBar(
      title = { expanded -> titleText(expanded, if (expanded && !hasSubtitle) bottomPadding else Modifier) },
      subtitle = if (hasSubtitle) {
        { expanded ->
          Text(
            text = subtitle.orEmpty(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (expanded) bottomPadding else Modifier,
          )
        }
      } else {
        null
      },
      navigationIcon = navigationIconContent,
      actions = actionsContent,
      colors = colors,
      scrollBehavior = scrollBehavior,
      modifier = modifier,
    )
  } else if (subtitle.isNullOrBlank()) {
    TopAppBar(
      title = titleContent,
      navigationIcon = navigationIconContent,
      actions = actionsContent,
      colors = colors,
      scrollBehavior = scrollBehavior,
      modifier = modifier,
    )
  } else {
    // M3 Expressive top app bar with a subtitle line (e.g. "12 videos · 4.2 GB").
    TopAppBar(
      title = titleContent,
      subtitle = {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      navigationIcon = navigationIconContent,
      actions = actionsContent,
      colors = colors,
      scrollBehavior = scrollBehavior,
      modifier = modifier,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SelectionTopBar(
  selectedCount: Int,
  totalCount: Int,
  onCancel: () -> Unit,
  onDelete: (() -> Unit)?,
  onRename: (() -> Unit)?,
  isSingleSelection: Boolean,
  onInfo: (() -> Unit)?,
  onShare: (() -> Unit)?,
  onPlay: (() -> Unit)?,
  onBlacklist: (() -> Unit)?,
  onSelectAll: (() -> Unit)?,
  onDeselectAll: (() -> Unit)?,
  modifier: Modifier = Modifier,
  useRemoveIcon: Boolean = false,
  onAddToPlaylist: (() -> Unit)? = null,
  onMarkAs: (() -> Unit)? = null,
  onExtractAudio: (() -> Unit)? = null,
  extractAudioEnabled: Boolean = true,
  summary: String? = null,
  onLinkShow: (() -> Unit)? = null,
  linkShowLabel: String = "",
  scrollBehavior: TopAppBarScrollBehavior? = null,
) {
  val countSpatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
  val countEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

  // A collapsing bar's behaviour would also slide this small bar away, so only its state is read;
  // a pinned one is passed on and fills the bar itself.
  val isUnderContent by remember(scrollBehavior) {
    derivedStateOf {
      scrollBehavior != null && !scrollBehavior.isPinned &&
        (scrollBehavior.state.collapsedFraction > 0.5f || scrollBehavior.state.overlappedFraction > 0.01f)
    }
  }
  TopAppBar(
    scrollBehavior = scrollBehavior?.takeIf { it.isPinned },
    colors = TopAppBarDefaults.topAppBarColors(
      containerColor = if (isUnderContent) MaterialTheme.colorScheme.surfaceContainer.orBlackInAmoled() else MaterialTheme.colorScheme.surface,
      scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.orBlackInAmoled(),
    ),
    title = {
      val countText = stringResource(R.string.selected_items, selectedCount, totalCount)
      val announcement = if (summary.isNullOrBlank()) countText else "$countText, $summary"
      // The count rolls up when items are added and down when they are removed.
      AnimatedContent(
        targetState = selectedCount,
        transitionSpec = {
          val up = targetState > initialState
          (slideInVertically(countSpatialSpec) { if (up) it else -it } + fadeIn(countEffectsSpec)) togetherWith
            (slideOutVertically(countSpatialSpec) { if (up) -it else it } + fadeOut(countEffectsSpec)) using
            SizeTransform(clip = false)
        },
        // TalkBack reads the new count (and size/duration) whenever the selection changes.
        modifier =
          Modifier.semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
            contentDescription = announcement
          },
        label = "selectionCount",
      ) { count ->
        Text(
          stringResource(R.string.selected_items, count, totalCount),
          style = MaterialTheme.typography.titleLargeEmphasized,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    // Total size and duration of the selection, e.g. "3.2 GB · 4h 12m".
    subtitle = {
      if (!summary.isNullOrBlank()) {
        Text(
          text = summary,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          // Already part of the count's announcement.
          modifier = Modifier.clearAndSetSemantics { },
        )
      }
    },
    navigationIcon = {
      TopBarIconButton(
        icon = ImageVector.vectorResource(R.drawable.ic_sym_close),
        contentDescription = stringResource(R.string.generic_cancel),
        onClick = onCancel,
      )
    },
    actions = {
      val actions = buildList {
        onPlay?.let { add(SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_play_arrow_fill), stringResource(R.string.cd_play), it)) }
        // Extract audio sits before Info; both act on a single video only.
        if (onExtractAudio != null && isSingleSelection) {
          add(
            SelectionAction(
              ImageVector.vectorResource(R.drawable.ic_sym_music_note),
              stringResource(R.string.extract_audio),
              onExtractAudio,
              enabled = extractAudioEnabled,
            ),
          )
        }
        if (onLinkShow != null && isSingleSelection) {
          add(SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_link_fill), linkShowLabel, onLinkShow))
        }
        if (onInfo != null && isSingleSelection) {
          add(SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_info_fill), stringResource(R.string.info), onInfo))
        }
        onMarkAs?.let {
          add(SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_done_all), stringResource(R.string.mark_as_title), it))
        }
        onRename?.let {
          add(SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_drive_file_rename_outline_fill), stringResource(R.string.rename), it, enabled = isSingleSelection))
        }
        onShare?.let { add(SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_share_fill), stringResource(R.string.generic_share), it)) }
        onDelete?.let {
          add(
            SelectionAction(
              icon = if (useRemoveIcon) ImageVector.vectorResource(R.drawable.ic_sym_do_not_disturb_on_fill) else ImageVector.vectorResource(R.drawable.ic_sym_delete_fill),
              label = stringResource(if (useRemoveIcon) R.string.remove else R.string.delete),
              onClick = it,
              destructive = true,
            ),
          )
        }
      }
      // One Select all / Deselect all toggle, the same on every screen.
      val allSelected = totalCount > 0 && selectedCount >= totalCount
      val toggle = if (allSelected) onDeselectAll else onSelectAll
      actions.forEach { action ->
        ToolbarTooltip(action.label, TooltipAnchorPosition.Below) {
          // Same errorContainer pair as SelectionToolbar for destructive actions.
          val scheme = MaterialTheme.colorScheme
          TopBarIconButton(
            icon = action.icon,
            contentDescription = action.label,
            onClick = action.onClick,
            enabled = action.enabled,
            containerColor = if (action.destructive) scheme.errorContainer else scheme.surfaceContainerHighest,
            contentColor = if (action.destructive) scheme.onErrorContainer else scheme.onSurface,
          )
        }
      }
      if (toggle != null) {
        val toggleLabel = stringResource(if (allSelected) R.string.deselect_all else R.string.select_all)
        ToolbarTooltip(toggleLabel, TooltipAnchorPosition.Below) {
          TopBarIconButton(
            icon = ImageVector.vectorResource(if (allSelected) R.drawable.ic_sym_deselect_fill else R.drawable.ic_sym_select_all_fill),
            contentDescription = toggleLabel,
            onClick = toggle,
          )
        }
      }
    },
    modifier = modifier,
  )
}
