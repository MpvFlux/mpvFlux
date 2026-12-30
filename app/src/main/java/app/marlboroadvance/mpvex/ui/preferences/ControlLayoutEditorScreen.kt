package app.marlboroadvance.mpvex.ui.preferences

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.PlayerButton
import app.marlboroadvance.mpvex.preferences.allPlayerButtons
import app.marlboroadvance.mpvex.preferences.getPlayerButtonLabel
import app.marlboroadvance.mpvex.preferences.icon
import app.marlboroadvance.mpvex.preferences.preference.Preference
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.components.ConfirmDialog
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.preferences.components.PlayerButtonIcon
import app.marlboroadvance.mpvex.ui.theme.Alpha
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.Elevation
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

@Serializable
data class ControlLayoutEditorScreen(
  val region: ControlRegion,
) : Screen {
  @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val preferences = koinInject<AppearancePreferences>()

    val prefToEdit = preferences.controlsOf(region)

    // Buttons that already sit in another corner, with that corner. Portrait has one bar only.
    val usedElsewhere = remember(region) {
      if (region == ControlRegion.PORTRAIT_BOTTOM) {
        emptyMap()
      } else {
        listOf(ControlRegion.TOP_RIGHT, ControlRegion.BOTTOM_LEFT, ControlRegion.BOTTOM_RIGHT)
          .filter { it != region }
          .flatMap { other -> parseButtons(preferences.controlsOf(other).get()).map { it to other } }
          .toMap()
      }
    }

    var selectedButtons by remember { mutableStateOf(parseButtons(prefToEdit.get())) }

    // Save every change right away, so the settings screen behind already shows the final list
    // while the back transition runs instead of the old one.
    SideEffect(selectedButtons) {
      val value = selectedButtons.joinToString(",")
      if (prefToEdit.get() != value) prefToEdit.set(value)
    }

    DisposableEffect(Unit) {
      onDispose { prefToEdit.set(selectedButtons.joinToString(",")) }
    }

    var showResetDialog by rememberSaveable { mutableStateOf(false) }

    if (showResetDialog) {
      ConfirmDialog(
        title = stringResource(R.string.reset_to_default_question),
        subtitle = stringResource(R.string.reset_region_message),
        confirmLabel = stringResource(R.string.generic_reset),
        onConfirm = {
          prefToEdit.delete()
          selectedButtons = parseButtons(prefToEdit.get())
          showResetDialog = false
        },
        onCancel = { showResetDialog = false },
      )
    }

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(region.editTitle)) },
      onBack = navigator::goBack,
      large = false,
      actions = {
        IconButton(onClick = { showResetDialog = true }, shapes = IconButtonDefaults.shapes()) {
          Icon(
            ImageVector.vectorResource(R.drawable.ic_sym_restart_alt_fill),
            contentDescription = stringResource(R.string.pref_layout_reset_default),
          )
        }
      },
    ) { padding ->
      val gridState = rememberLazyGridState()
      val reorderableState = rememberReorderableLazyGridState(gridState) { from, to ->
        val fromIndex = selectedButtons.indexOf(from.key as? PlayerButton)
        val toIndex = selectedButtons.indexOf(to.key as? PlayerButton)
        if (fromIndex >= 0 && toIndex >= 0) selectedButtons = selectedButtons.move(fromIndex, toIndex)
      }
      val unused = allPlayerButtons.filter { it !in selectedButtons }
      val available = unused.filter { it !in usedElsewhere }
      val taken = unused.filter { it in usedElsewhere }

      LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(Columns),
        contentPadding = preferenceListContentPadding(padding),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        modifier = Modifier
          .fillMaxSize()
          .readableContentWidth()
          .padding(horizontal = MaterialTheme.spacing.small),
      ) {
        header(R.string.control_layout_shown)
        if (selectedButtons.isEmpty()) {
          item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
            Surface(shape = MaterialTheme.shapes.largeIncreased, color = preferenceCardColor()) {
              EmptyState(
                icon = ImageVector.vectorResource(R.drawable.ic_sym_add_circle_fill),
                title = stringResource(R.string.region_empty),
                message = stringResource(R.string.region_empty_hint),
                // EmptyState scrolls by itself, so it needs a fixed height inside a list.
                modifier = Modifier.fillMaxWidth().height(ComponentSize.sheetListHeight),
              )
            }
          }
        }
        itemsIndexed(
          items = selectedButtons,
          key = { _, button -> button },
          span = { _, _ -> GridItemSpan(maxLineSpan) },
          contentType = { _, _ -> "button" },
        ) { index, button ->
          ReorderableItem(reorderableState, key = button) { isDragging ->
            val elevation by animateDpAsState(
              targetValue = if (isDragging) Elevation.dragged else 0.dp,
              animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
              label = "drag_elevation",
            )
            val moveUp = stringResource(R.string.cd_move_up)
            val moveDown = stringResource(R.string.cd_move_down)
            SelectedButtonRow(
              button = button,
              shape = ListItemDefaults.segmentedShapes(index, selectedButtons.size).shape,
              elevation = elevation,
              onRemove = { selectedButtons = selectedButtons - button },
              handleModifier = Modifier.draggableHandle(),
              modifier = Modifier.semantics {
                customActions = buildList {
                  if (index > 0) {
                    add(CustomAccessibilityAction(moveUp) { selectedButtons = selectedButtons.move(index, index - 1); true })
                  }
                  if (index < selectedButtons.lastIndex) {
                    add(CustomAccessibilityAction(moveDown) { selectedButtons = selectedButtons.move(index, index + 1); true })
                  }
                }
              },
            )
          }
        }

        if (available.isNotEmpty()) {
          header(R.string.control_layout_available)
          itemsIndexed(available, key = { _, it -> it }, contentType = { _, _ -> "tile" }) { index, button ->
            ButtonTile(button, index, available.size, onClick = { selectedButtons = selectedButtons + button })
          }
        }
        if (taken.isNotEmpty()) {
          header(R.string.control_layout_used_elsewhere)
          itemsIndexed(taken, key = { _, it -> it }, contentType = { _, _ -> "tile" }) { index, button ->
            ButtonTile(button, index, taken.size, usedIn = usedElsewhere[button])
          }
        }
        if (unused.isEmpty()) {
          item(span = { GridItemSpan(maxLineSpan) }, contentType = "message") {
            Text(
              text = stringResource(R.string.all_buttons_in_use),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(MaterialTheme.spacing.large),
            )
          }
        }
      }
    }
  }
}

private const val Columns = 2

private fun parseButtons(stored: String): List<PlayerButton> =
  stored.split(',').mapNotNull { name -> PlayerButton.entries.firstOrNull { it.name == name } }

/** The stored button list of [region]. */
private fun AppearancePreferences.controlsOf(region: ControlRegion): Preference<String> = when (region) {
  ControlRegion.TOP_RIGHT -> topRightControls
  ControlRegion.BOTTOM_RIGHT -> bottomRightControls
  ControlRegion.BOTTOM_LEFT -> bottomLeftControls
  ControlRegion.PORTRAIT_BOTTOM -> portraitBottomControls
}

private fun <T> List<T>.move(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

private fun LazyGridScope.header(@StringRes title: Int) {
  item(span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
    Text(
      text = stringResource(title),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier
        .padding(horizontal = MaterialTheme.spacing.medium)
        .padding(top = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.smaller)
        .semantics { heading() },
    )
  }
}

/** A button shown in this corner. The handle at the start moves it. */
@Composable
private fun SelectedButtonRow(
  button: PlayerButton,
  shape: Shape,
  elevation: Dp,
  onRemove: () -> Unit,
  handleModifier: Modifier,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = shape,
    color = preferenceCardColor(),
    shadowElevation = elevation,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall, vertical = MaterialTheme.spacing.extraSmall),
    ) {
      Box(
        // The drag target is the whole square, not just the lines.
        modifier = handleModifier.size(ComponentSize.containerLarge),
        contentAlignment = Alignment.Center,
      ) {
        PreferenceRowIcon(R.drawable.ic_sym_drag_handle_fill, tint = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      PlayerButtonIcon(button, modifier = Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall))
      Text(
        text = getPlayerButtonLabel(button),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.weight(1f).padding(start = MaterialTheme.spacing.small),
      )
      IconButton(onClick = onRemove, shapes = IconButtonDefaults.shapes()) {
        Icon(
          ImageVector.vectorResource(R.drawable.ic_sym_remove_fill),
          contentDescription = stringResource(R.string.remove),
        )
      }
    }
  }
}

/** A button that can be added, or, with [usedIn], one that another corner already has. */
@Composable
private fun ButtonTile(
  button: PlayerButton,
  index: Int,
  count: Int,
  onClick: () -> Unit = {},
  usedIn: ControlRegion? = null,
) {
  val large = MaterialTheme.shapes.largeIncreased.topStart
  val small = MaterialTheme.shapes.extraSmall.topStart
  val lastRowStart = (count - 1) / Columns * Columns
  // Rounded where the tile is a corner of the whole block.
  val shape = RoundedCornerShape(
    topStart = if (index == 0) large else small,
    topEnd = if (index == Columns - 1 || count == 1) large else small,
    bottomStart = if (index == lastRowStart) large else small,
    bottomEnd = if (index == count - 1 || (index == lastRowStart - 1 && count % Columns != 0)) large else small,
  )
  Surface(
    onClick = onClick,
    enabled = usedIn == null,
    shape = shape,
    color = preferenceCardColor(),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .heightIn(min = ComponentSize.containerHero)
        .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.smaller)
        .alpha(if (usedIn == null) 1f else Alpha.disabled),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      PlayerButtonIcon(button, tint = MaterialTheme.colorScheme.onSurfaceVariant)
      Column(Modifier.weight(1f)) {
        Text(text = getPlayerButtonLabel(button), style = MaterialTheme.typography.titleSmall)
        if (usedIn != null) {
          Text(
            text = stringResource(usedIn.title),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      if (usedIn == null) {
        PreferenceRowIcon(R.drawable.ic_sym_add_fill, tint = MaterialTheme.colorScheme.primary)
      }
    }
  }
}
