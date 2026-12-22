@file:OptIn(
  androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
  androidx.compose.foundation.ExperimentalFoundationApi::class,
)

package app.marlboroadvance.mpvex.ui.mediainfo

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth

@Composable
internal fun MediaInfoReport(sections: List<ReportSection>, copyActions: CopyActions) {
  var query by rememberSaveable { mutableStateOf("") }
  // Section names that are open. "General" starts open; the rest start collapsed.
  val expanded =
    rememberSaveable(sections, saver = expandedSaver()) {
      sections.take(1).map { it.name }.toMutableStateList()
    }

  val trimmedQuery = query.trim()
  val filtered =
    remember(sections, trimmedQuery) {
      if (trimmedQuery.isEmpty()) {
        sections
      } else {
        sections.mapNotNull { section ->
          val matches =
            section.properties.filter { field ->
              field.label.contains(trimmedQuery, ignoreCase = true) ||
                field.value.contains(trimmedQuery, ignoreCase = true)
            }
          when {
            section.name.contains(trimmedQuery, ignoreCase = true) -> section
            matches.isNotEmpty() -> section.copy(properties = matches)
            else -> null
          }
        }
      }
    }
  val searching = trimmedQuery.isNotEmpty()
  val allExpanded = sections.isNotEmpty() && sections.all { it.name in expanded }
  val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + MaterialTheme.spacing.large

  LazyColumn(
    modifier = Modifier.fillMaxSize().readableContentWidth(),
    contentPadding = PaddingValues(top = MaterialTheme.spacing.small, bottom = bottomPadding),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    item(key = "search", contentType = "search") {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.medium),
        placeholder = { Text(stringResource(R.string.media_info_search_hint)) },
        leadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_search_fill), contentDescription = null) },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { query = "" }, shapes = IconButtonDefaults.shapes()) {
              Icon(ImageVector.vectorResource(R.drawable.ic_sym_close), contentDescription = stringResource(R.string.media_info_clear_search))
            }
          }
        },
        singleLine = true,
        shape = CircleShape,
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          ),
      )
    }

    if (!searching && sections.isNotEmpty()) {
      item(key = "expand_all", contentType = "expand_all") {
        Box(Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.smaller), contentAlignment = Alignment.CenterEnd) {
          TextButton(
            onClick = {
              expanded.clear()
              if (!allExpanded) expanded.addAll(sections.map { it.name })
            },
            shapes = ButtonDefaults.shapes(),
          ) {
            Icon(
              imageVector = if (allExpanded) ImageVector.vectorResource(R.drawable.ic_sym_unfold_less_fill) else ImageVector.vectorResource(R.drawable.ic_sym_unfold_more_fill),
              contentDescription = null,
            )
            Spacer(Modifier.width(MaterialTheme.spacing.smaller))
            Text(
              stringResource(if (allExpanded) R.string.media_info_collapse_all else R.string.media_info_expand_all),
            )
          }
        }
      }
    }

    if (searching && filtered.isEmpty()) {
      item(key = "no_matches", contentType = "no_matches") {
        Text(
          text = stringResource(R.string.media_info_no_matches, trimmedQuery),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.larger),
        )
      }
    }

    // MediaInfo can repeat a section name, so the index is part of the key.
    itemsIndexed(filtered, key = { index, section -> "section_${index}_${section.name}" }, contentType = { _, _ -> "section" }) { _, section ->
      ReportSectionCard(
        section = section,
        // While searching, every section with a match is shown open.
        isExpanded = searching || section.name in expanded,
        onToggle = {
          if (!searching) {
            if (section.name in expanded) expanded.remove(section.name) else expanded.add(section.name)
          }
        },
        copyActions = copyActions,
      )
    }
  }
}

@Composable
private fun ReportSectionCard(
  section: ReportSection,
  isExpanded: Boolean,
  onToggle: () -> Unit,
  copyActions: CopyActions,
) {
  val chevronRotation by animateFloatAsState(
    targetValue = if (isExpanded) 180f else 0f,
    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
    label = "chevron",
  )
  val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntSize>()
  val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

  val expandState =
    stringResource(if (isExpanded) R.string.media_info_expanded else R.string.media_info_collapsed)

  Card(
    modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.medium),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .semantics {
            heading()
            stateDescription = expandState
          }
          .clickable(role = Role.Button, onClick = onToggle)
          .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.medium),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = section.name,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = section.properties.size.toString(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.width(MaterialTheme.spacing.smaller))
      Icon(
        ImageVector.vectorResource(R.drawable.ic_sym_expand_more),
        contentDescription = null,
        modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    AnimatedVisibility(
      visible = isExpanded,
      enter = expandVertically(spatial) + fadeIn(effects),
      exit = shrinkVertically(spatial) + fadeOut(effects),
    ) {
      Column(Modifier.padding(start = MaterialTheme.spacing.small, end = MaterialTheme.spacing.small, bottom = MaterialTheme.spacing.small)) {
        section.properties.forEachIndexed { index, field ->
          if (index > 0) {
            HorizontalDivider(modifier = Modifier.padding(horizontal = MaterialTheme.spacing.smaller))
          }
          ReportRow(field, copyActions)
        }
      }
    }
  }
}

@Composable
private fun ReportRow(field: InfoField, copyActions: CopyActions) {
  val copyLabel = stringResource(R.string.media_info_copy)
  val copy = { copyActions.copyValue(field.label, field.value) }
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .combinedClickable(
          onClickLabel = copyLabel,
          onClick = copy,
          onLongClickLabel = copyLabel,
          onLongClick = copy,
        )
        .padding(horizontal = MaterialTheme.spacing.smaller, vertical = MaterialTheme.spacing.small),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Text(
      text = field.label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.42f),
    )
    Text(
      text = field.value,
      style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(0.58f),
    )
  }
}

/** Saves the open section names across rotation and process death. */
private fun expandedSaver() =
  androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<String>, String>(
    save = { it.toList() },
    restore = { it.toMutableStateList() },
  )
