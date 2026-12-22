package app.marlboroadvance.mpvex.presentation.components

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import android.annotation.SuppressLint
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.theme.spacing

@SuppressLint("UnrememberedMutableState")
@Composable
fun ExpandableCard(
  isExpanded: Boolean,
  title: @Composable (Boolean) -> Unit,
  onExpand: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  colors: CardColors = CardDefaults.cardColors(),
  shape: Shape = MaterialTheme.shapes.large,
  border: BorderStroke? = null,
  elevation: CardElevation = CardDefaults.cardElevation(
    defaultElevation = 0.dp,
    pressedElevation = 0.dp,
    focusedElevation = 0.dp,
    hoveredElevation = 0.dp,
    draggedElevation = 0.dp,
    disabledElevation = 0.dp,
  ),
  content: @Composable () -> Unit,
) {
  val rotationState = animateFloatAsState(if (isExpanded) 180f else 0f, label = "card_rotation")
  val expandState =
    stringResource(if (isExpanded) R.string.media_info_expanded else R.string.media_info_collapsed)
  Card(
    modifier = modifier.animateContentSize(),
    colors = colors,
    shape = shape,
    border = border,
    elevation = elevation,
  ) {
    Row(
      modifier =
        Modifier
          .semantics { stateDescription = expandState }
          .clickable(role = Role.Button, onClick = { onExpand(!isExpanded) })
          .padding(
            start = MaterialTheme.spacing.medium,
            top = MaterialTheme.spacing.medium,
            end = MaterialTheme.spacing.extraSmall,
          ),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      title(isExpanded)
      Spacer(Modifier.weight(1f))
      IconButton(
        modifier = Modifier.graphicsLayer { rotationZ = rotationState.value },
        onClick = { onExpand(!isExpanded) },
        shapes = IconButtonDefaults.shapes(),
      ) {
        Icon(
          ImageVector.vectorResource(R.drawable.ic_sym_arrow_drop_down_fill),
          contentDescription = stringResource(if (isExpanded) R.string.cd_collapse else R.string.cd_expand),
        )
      }
    }
    Box(
      Modifier
        .animateContentSize()
        .padding(
          start = MaterialTheme.spacing.medium,
          end = MaterialTheme.spacing.medium,
          bottom = MaterialTheme.spacing.medium,
        ),
    ) {
      if (isExpanded) content()
    }
  }
}

@Composable
@Preview
private fun PreviewExpandableCard() {
  var isExpanded by remember { mutableStateOf(true) }

  ExpandableCard(
    isExpanded,
    title = { Text("Hello World") },
    content = { Text("SPOjao;sjd") },
    onExpand = { isExpanded = it },
  )
}
