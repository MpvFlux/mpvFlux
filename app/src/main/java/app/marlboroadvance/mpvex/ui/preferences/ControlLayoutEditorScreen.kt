package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.theme.Alpha
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.Elevation
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.Stroke
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.PlayerButton
import app.marlboroadvance.mpvex.preferences.icon
import app.marlboroadvance.mpvex.preferences.allPlayerButtons
import app.marlboroadvance.mpvex.preferences.preference.Preference
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.components.ConfirmDialog
import app.marlboroadvance.mpvex.ui.preferences.components.PlayerButtonChip
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import kotlinx.serialization.Serializable
import me.zhanghai.compose.preference.ProvidePreferenceLocals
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

    val prefs: List<Preference<String>> = remember(region) {
        when (region) {
          ControlRegion.TOP_RIGHT ->
            listOf(
              preferences.topRightControls,
              preferences.topLeftControls,
              preferences.bottomRightControls,
              preferences.bottomLeftControls,
            )
          ControlRegion.BOTTOM_RIGHT ->
            listOf(preferences.bottomRightControls, preferences.topLeftControls, preferences.topRightControls, preferences.bottomLeftControls)
          ControlRegion.BOTTOM_LEFT ->
            listOf(preferences.bottomLeftControls, preferences.topLeftControls, preferences.topRightControls, preferences.bottomRightControls)
          ControlRegion.PORTRAIT_BOTTOM -> listOf(preferences.portraitBottomControls)
        }
      }

    val prefToEdit: Preference<String> = prefs[0]

    val disabledButtons by remember {
      mutableStateOf(
        if (region == ControlRegion.PORTRAIT_BOTTOM) {
          emptySet()
        } else {
          val otherPref1 = prefs[1]
          val otherPref2 = prefs[2]
          val otherPref3 = prefs[3]
          (otherPref1.get().split(',') + otherPref2.get().split(',') + otherPref3.get().split(','))
            .filter(String::isNotBlank)
            .mapNotNull {
              try { PlayerButton.valueOf(it) } catch (_: Exception) { null }
            }.toSet()
        },
      )
    }

    var selectedButtons by remember {
      mutableStateOf(
        prefToEdit.get().split(',').filter(String::isNotBlank).mapNotNull {
            try { PlayerButton.valueOf(it) } catch (_: Exception) { null }
          },
      )
    }

    // Save every change right away, so the settings screen behind already shows the final list
    // while the back transition runs instead of the old one.
    SideEffect(selectedButtons) {
      val value = selectedButtons.joinToString(",")
      if (prefToEdit.get() != value) prefToEdit.set(value)
    }

    DisposableEffect(Unit) {
      onDispose { prefToEdit.set(selectedButtons.joinToString(",")) }
    }

    val title = run {
        when (region) {
          ControlRegion.TOP_RIGHT -> stringResource(R.string.edit_region_top_right)
          ControlRegion.BOTTOM_RIGHT -> stringResource(R.string.edit_region_bottom_right)
          ControlRegion.BOTTOM_LEFT -> stringResource(R.string.edit_region_bottom_left)
          ControlRegion.PORTRAIT_BOTTOM -> stringResource(R.string.edit_region_portrait_bottom)
        }
      }

    var showResetDialog by rememberSaveable { mutableStateOf(false) }

    if (showResetDialog) {
      ConfirmDialog(
        title = stringResource(R.string.reset_to_default_question),
        subtitle = stringResource(R.string.reset_region_message),
        confirmLabel = stringResource(R.string.generic_reset),
        onConfirm = {
          prefToEdit.delete()
          selectedButtons = prefToEdit.get().split(',').filter(String::isNotBlank).mapNotNull {
              try { PlayerButton.valueOf(it) } catch (_: Exception) { null }
            }
          showResetDialog = false
        },
        onCancel = { showResetDialog = false },
      )
    }

    PreferenceScreenScaffold(
      title = { Text(text = title) },
      onBack = navigator::goBack,
      large = false,
      actions = {
        IconButton(onClick = { showResetDialog = true }, shapes = IconButtonDefaults.shapes()) {
          Icon(
            ImageVector.vectorResource(R.drawable.ic_sym_history),
            contentDescription = stringResource(R.string.pref_layout_reset_default),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      },
    ) { padding ->
        ProvidePreferenceLocals {
          val gridState = rememberLazyGridState()
          val reorderableState = rememberReorderableLazyGridState(gridState) { from, to ->
              val fromKey = from.key as? PlayerButton
              val toKey = to.key as? PlayerButton
              val fromIndex = selectedButtons.indexOf(fromKey)
              val toIndex = selectedButtons.indexOf(toKey)
              if (fromIndex in selectedButtons.indices && toIndex in selectedButtons.indices && fromIndex != toIndex) {
                  selectedButtons = selectedButtons.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
              }
          }

          val layoutDirection = LocalLayoutDirection.current
          LazyVerticalGrid(
              state = gridState,
              columns = GridCells.Adaptive(minSize = ComponentSize.gridCellMin),
              contentPadding = PaddingValues(
                  top = padding.calculateTopPadding() + MaterialTheme.spacing.medium,
                  bottom = padding.calculateBottomPadding() + MaterialTheme.spacing.larger,
                  start = padding.calculateStartPadding(layoutDirection) + MaterialTheme.spacing.medium,
                  end = padding.calculateEndPadding(layoutDirection) + MaterialTheme.spacing.medium
              ),
              verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
              horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
              modifier = Modifier.fillMaxSize()
          ) {
              item(span = { GridItemSpan(maxLineSpan) }, contentType = "message") {
                Text(
                        text = stringResource(R.string.control_layout_reorder_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = MaterialTheme.spacing.medium, start = MaterialTheme.spacing.extraSmall)
                    )
              }

              if (selectedButtons.isEmpty()) {
                   item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                       Surface(
                           modifier = Modifier.fillMaxWidth().height(ComponentSize.previewHeight),
                           shape = MaterialTheme.shapes.extraLarge,
                           color = preferenceCardColor(),
                           border = BorderStroke(Stroke.thin,MaterialTheme.colorScheme.outlineVariant),
                       ) {
                           Column(
                               modifier = Modifier.fillMaxSize(),
                               horizontalAlignment = Alignment.CenterHorizontally,
                               verticalArrangement = Arrangement.Center
                           ) {
                               Icon(
                                   imageVector = ImageVector.vectorResource(R.drawable.ic_sym_add_circle_fill),
                                   contentDescription = null,
                                   modifier = Modifier.padding(bottom = MaterialTheme.spacing.small).size(IconSize.hero),
                                   tint = MaterialTheme.colorScheme.onSurfaceVariant
                               )
                               Text(
                                    text = stringResource(R.string.region_empty),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                               )
                               Text(
                                    text = stringResource(R.string.region_empty_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                               )
                           }
                       }
                   }
              } else {
                  items(
                      count = selectedButtons.size,
                      key = { selectedButtons[it] },
                      contentType = { "button" },
                      span = { index ->
                          val button = selectedButtons[index]
                          if (button == PlayerButton.CURRENT_CHAPTER || button == PlayerButton.VIDEO_TITLE) GridItemSpan(maxLineSpan) else GridItemSpan(1)
                      }
                  ) { index ->
                      val button = selectedButtons[index]
                      ReorderableItem(reorderableState, key = button) { isDragging ->
                         val elevation = animateDpAsState(
                             targetValue = if (isDragging) Elevation.dragged else 0.dp,
                             animationSpec = spring(stiffness = Spring.StiffnessLow),
                             label = "drag_elevation"
                         )
                         
                         // No clipping wrapper here: a rounded clip around the tile used to cut off
                         // its corners and the red remove badge. The drag shadow is drawn by the
                         // tile itself, in its own shape.
                         Box(
                             modifier = Modifier
                                 .draggableHandle()
                                 .then(if (button == PlayerButton.CURRENT_CHAPTER || button == PlayerButton.VIDEO_TITLE) Modifier.wrapContentWidth(Alignment.Start) else Modifier),
                         ) {
                              PlayerButtonChip(
                                  button = button,
                                  enabled = true,
                                  onClick = { selectedButtons = selectedButtons - button },
                                  badgeIcon = ImageVector.vectorResource(R.drawable.ic_sym_do_not_disturb_on_fill),
                                  badgeColor = MaterialTheme.colorScheme.error,
                                  elevation = { elevation.value },
                              )
                         }
                      }
                  }
              }

              item(span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                  PreferenceSectionHeader(title = stringResource(R.string.available_palette), modifier = Modifier.padding(start = MaterialTheme.spacing.extraSmall))
              }

              item(span = { GridItemSpan(maxLineSpan) }, contentType = "card") {
                   Card(
                       modifier = Modifier.fillMaxWidth(),
                       shape = MaterialTheme.shapes.extraLarge,
                       colors = CardDefaults.cardColors(containerColor = preferenceCardColor()),
                   ) {
                       FlowRow(
                          modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium), 
                          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                      ) {
                          val availableButtons = allPlayerButtons.filter { it !in selectedButtons }
                          availableButtons.forEach { button ->
                              val isEnabled = button !in disabledButtons
                              PlayerButtonChip(
                                  button = button,
                                  enabled = isEnabled,
                                  onClick = { selectedButtons = selectedButtons + button },
                                  badgeIcon = ImageVector.vectorResource(R.drawable.ic_sym_add_circle_fill),
                                  badgeColor = if (isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = Alpha.disabled),
                              )
                          }
                          
                          if (availableButtons.isEmpty()) {
                              Box(modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.large), contentAlignment = Alignment.Center) {
                                  Text(text = stringResource(R.string.all_buttons_in_use), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                              }
                          }
                      }
                   }
              }
              
              item(span = { GridItemSpan(maxLineSpan) }, contentType = "icons_legend") {
                  IconsLegend()
              }
          }
        }
      }
  }
}

@Composable
private fun IconsLegend() {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = preferenceCardColor()),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.large),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
        ) {
            Text(
                text = stringResource(R.string.icons_legend),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
            ) {
                allPlayerButtons.forEach { button ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
                        modifier = Modifier.wrapContentWidth()
                    ) {
                        val iconModifier = if (button == PlayerButton.VERTICAL_FLIP) Modifier.rotate(90f) else Modifier
                        
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.size(IconSize.extraLarge)
                        ) {
                            Icon(
                                imageVector = button.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(MaterialTheme.spacing.extraSmall).then(iconModifier)
                            )
                        }
                        
                        Text(
                            text = app.marlboroadvance.mpvex.preferences.getPlayerButtonLabel(button),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
