@file:OptIn(
  androidx.compose.material3.ExperimentalMaterial3Api::class,
  androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package app.marlboroadvance.mpvex.ui.mediainfo

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.windowInsetsPadding
import app.marlboroadvance.mpvex.ui.theme.orBlackInAmoled
import app.marlboroadvance.mpvex.ui.utils.horizontalContentInsets
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.components.ActionFeedbackState
import app.marlboroadvance.mpvex.ui.theme.spacing
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Copies to the clipboard and always confirms with the app's own snackbar, so the feedback is
 * the same on every Android version (Android 13+ also shows its system preview).
 */
internal class CopyActions(
  private val context: Context,
  private val feedback: ActionFeedbackState,
) {
  fun copyValue(label: String, value: String) =
    copy(label, value, context.getString(R.string.media_info_copied, label))

  fun copy(clipLabel: String, text: String, message: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(clipLabel, text))
    showMessage(message)
  }

  fun showMessage(message: String, isError: Boolean = false) {
    feedback.show(message, isError = isError)
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MediaInfoScreen(
  viewModel: MediaInfoViewModel,
  onBack: () -> Unit,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val resources = LocalResources.current
  val scope = rememberCoroutineScope()
  val feedback = rememberActionFeedbackState()
  val copyActions = remember(context, feedback) { CopyActions(context, feedback) }
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  // Lives here, above AnimatedContent, so the selected tab survives retry / reload.
  val pagerState = rememberPagerState(pageCount = { 2 })
  val details = (state as? MediaInfoUiState.Loaded)?.details
  val subtitleText = details?.subtitle?.takeIf { it.isNotBlank() }

  val surface = MaterialTheme.colorScheme.surface
  val scrolledSurface = MaterialTheme.colorScheme.surfaceContainer.orBlackInAmoled()

  // Flips only when the bar crosses the halfway point, so scrolling doesn't recompose the title.
  val titleCollapsed by remember { derivedStateOf { scrollBehavior.state.collapsedFraction > 0.5f } }
  val titleFallback = stringResource(R.string.media_info_title_fallback)

  val onShareFailure: (Throwable) -> Unit = { e ->
    val message =
      if (e is ActivityNotFoundException) {
        R.string.media_info_share_no_app
      } else {
        R.string.media_info_share_failed_generic
      }
    copyActions.showMessage(resources.getString(message), isError = true)
  }

  Scaffold(
    modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = surface,
    topBar = {
      LargeFlexibleTopAppBar(
        title = {
          Text(
            text = details?.title?.takeIf { it.isNotBlank() } ?: titleFallback,
            // Emphasized M3 styles instead of the bar's oversized default: a readable
            // two lines while expanded, one compact line once collapsed.
            style =
              if (titleCollapsed) {
                MaterialTheme.typography.titleMediumEmphasized
              } else {
                MaterialTheme.typography.titleLargeEmphasized
              },
            maxLines = if (titleCollapsed) 1 else 2,
            overflow = TextOverflow.Ellipsis,
          )
        },
        subtitle =
          if (subtitleText != null) {
            { Text(text = subtitleText, maxLines = 1, overflow = TextOverflow.Ellipsis) }
          } else {
            null
          },
        navigationIcon = {
          IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) {
            Icon(
              ImageVector.vectorResource(R.drawable.ic_sym_arrow_back),
              contentDescription = stringResource(R.string.media_info_back),
            )
          }
        },
        actions = {
          if (details != null) {
            OverflowMenu(
              contentDescription = stringResource(R.string.media_info_more_options),
              groups =
                listOf(
                  listOf(
                    MenuEntry(stringResource(R.string.media_info_copy_summary), ImageVector.vectorResource(R.drawable.ic_sym_content_copy_fill)) {
                      copyActions.copy(
                        details.title,
                        details.summaryText,
                        resources.getString(R.string.media_info_copied_summary),
                      )
                    },
                    MenuEntry(stringResource(R.string.media_info_copy_report), ImageVector.vectorResource(R.drawable.ic_sym_content_copy_fill)) {
                      copyActions.copy(
                        details.title,
                        details.reportText,
                        resources.getString(R.string.media_info_copied_report),
                      )
                    },
                  ),
                  listOf(
                    MenuEntry(stringResource(R.string.media_info_share_summary), ImageVector.vectorResource(R.drawable.ic_sym_share_fill)) {
                      shareText(context, details.title, details.summaryText).onFailure(onShareFailure)
                    },
                    MenuEntry(stringResource(R.string.media_info_share_report), ImageVector.vectorResource(R.drawable.ic_sym_share_fill)) {
                      scope.launch {
                        shareReportFile(context, details.fileName, details.reportText).onFailure(onShareFailure)
                      }
                    },
                  ),
                ),
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = surface,
            scrolledContainerColor = scrolledSurface,
          ),
        scrollBehavior = scrollBehavior,
      )
    },
  ) { innerPadding ->
    val enterSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val exitSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    AnimatedContent(
      targetState = state,
      modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()),
      transitionSpec = { fadeIn(enterSpec) togetherWith fadeOut(exitSpec) },
      contentKey = { it::class },
      label = "media_info_state",
    ) { current ->
      when (current) {
        MediaInfoUiState.Loading -> MediaInfoLoading()
        is MediaInfoUiState.Error -> MediaInfoError(current.message, onRetry = viewModel::retry)
        is MediaInfoUiState.Loaded ->
          MediaInfoTabs(
            details = current.details,
            copyActions = copyActions,
            pagerState = pagerState,
            // Same colour the large top bar fades to when collapsed, so bar and tabs match.
            tabColor = {
              lerp(surface, scrolledSurface, FastOutLinearInEasing.transform(scrollBehavior.state.collapsedFraction))
            },
          )
      }
    }
  }
}

@Composable
private fun MediaInfoTabs(
  details: MediaInfoDetails,
  copyActions: CopyActions,
  pagerState: PagerState,
  tabColor: () -> androidx.compose.ui.graphics.Color,
) {
  val scope = rememberCoroutineScope()
  val pages =
    listOf(
      R.string.media_info_tab_overview to ImageVector.vectorResource(R.drawable.ic_sym_dashboard_fill),
      R.string.media_info_tab_report to ImageVector.vectorResource(R.drawable.ic_sym_description_fill),
    )

  Column(Modifier.fillMaxSize()) {
    // Connected toggle pair that switches pages and follows swipes.
    Row(
      modifier =
        Modifier
          // The colour follows the top bar while it collapses. It's only read while drawing, so
          // scrolling doesn't recompose the buttons and pager.
          .drawBehind { drawRect(tabColor()) }
          .windowInsetsPadding(horizontalContentInsets)
          .readableContentWidth()
          .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller)
          .selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
      pages.forEachIndexed { index, (titleRes, icon) ->
        val checked = pagerState.currentPage == index
        FilledTonalToggleButton(
          checked = checked,
          onCheckedChange = { scope.launch { pagerState.animateScrollToPage(index) } },
          shapes =
            if (index == 0) {
              ButtonGroupDefaults.connectedLeadingButtonShapes()
            } else {
              ButtonGroupDefaults.connectedTrailingButtonShapes()
            },
          icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize)) },
          modifier =
            Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .semantics {
                role = Role.Tab
                selected = checked
              },
        ) {
          Text(stringResource(titleRes), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }

    HorizontalPager(
      state = pagerState,
      modifier = Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(horizontalContentInsets),
      verticalAlignment = Alignment.Top,
    ) { page ->
      when (page) {
        0 -> MediaInfoOverview(details, copyActions)
        else -> MediaInfoReport(details.reportSections, copyActions)
      }
    }
  }
}

/** One row in the overflow menu. */
private class MenuEntry(
  val label: String,
  val icon: ImageVector,
  val action: () -> Unit,
)

/** A single overflow menu; each inner list is a group, and groups are separated by a divider. */
@Composable
private fun OverflowMenu(
  contentDescription: String,
  groups: List<List<MenuEntry>>,
) {
  var expanded by remember { mutableStateOf(false) }
  Box {
    IconButton(onClick = { expanded = true }, shapes = IconButtonDefaults.shapes()) {
      Icon(ImageVector.vectorResource(R.drawable.ic_sym_more_vert), contentDescription = contentDescription)
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      groups.forEachIndexed { index, group ->
        if (index > 0) HorizontalDivider()
        group.forEach { entry ->
          DropdownMenuItem(
            text = { Text(entry.label) },
            leadingIcon = { Icon(entry.icon, contentDescription = null) },
            onClick = {
              expanded = false
              entry.action()
            },
          )
        }
      }
    }
  }
}

// ── Loading and error ──────────────────────────────────────────────────────

// Placeholder sizes, approximating the loaded content.
private val SkeletonChipWidth = 72.dp
private val SkeletonChipHeight = 32.dp
private val SkeletonSummaryHeight = 96.dp
private val SkeletonTitleWidth = 120.dp
private val SkeletonTitleHeight = 16.dp
private val SkeletonRowHeight = 56.dp
private const val SKELETON_ROWS = 2
private const val SKELETON_COLUMNS = 2

@Composable
private fun MediaInfoLoading() {
  // One animation drives every block, so the shimmer sweeps in sync. It's only read while
  // drawing, so it never recomposes the placeholders.
  val progress =
    rememberInfiniteTransition(label = "media_info_skeleton").animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(durationMillis = 1400, easing = LinearEasing)),
      label = "shimmer",
    )

  // Placeholders shaped like the content that's coming: chips, the phone card, then row groups.
  Column(
    modifier = Modifier.fillMaxSize().windowInsetsPadding(horizontalContentInsets).padding(MaterialTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
      repeat(4) { SkeletonBlock(Modifier.width(SkeletonChipWidth).height(SkeletonChipHeight), CircleShape, progress) }
    }
    SkeletonBlock(Modifier.fillMaxWidth().height(SkeletonSummaryHeight), MaterialTheme.shapes.extraLarge, progress)
    repeat(2) { SkeletonSection(progress) }
  }
}

@Composable
private fun SkeletonSection(progress: State<Float>) {
  Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
    SkeletonBlock(Modifier.width(SkeletonTitleWidth).height(SkeletonTitleHeight), MaterialTheme.shapes.small, progress)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
      repeat(SKELETON_ROWS) { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
          repeat(SKELETON_COLUMNS) { column ->
            SkeletonBlock(
              Modifier.weight(1f).height(SkeletonRowHeight),
              // Same corners as the loaded tile grid.
              gridTileShape(
                top = row == 0,
                bottom = row == SKELETON_ROWS - 1,
                start = column == 0,
                end = column == SKELETON_COLUMNS - 1,
              ),
              progress,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SkeletonBlock(modifier: Modifier, shape: Shape, progress: State<Float>) {
  val base = MaterialTheme.colorScheme.surfaceContainerHigh
  val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
  Box(
    modifier
      .clip(shape)
      // The gradient is made once per size; each frame only moves it.
      .drawWithCache {
        val width = size.width
        val brush = Brush.linearGradient(
          colors = listOf(base, highlight, base),
          start = Offset.Zero,
          end = Offset(width, 0f),
        )
        onDrawBehind {
          val shift = (progress.value * 2f - 1.5f) * width
          translate(left = shift) { drawRect(brush, topLeft = Offset(-shift, 0f)) }
        }
      },
  )
}

@Composable
private fun MediaInfoError(message: String?, onRetry: () -> Unit) {
  Column(
    modifier = Modifier.fillMaxSize().windowInsetsPadding(horizontalContentInsets).padding(MaterialTheme.spacing.larger),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier =
        Modifier
          .size(ComponentSize.illustration)
          .clip(MaterialShapes.Cookie9Sided.toShape())
          .background(MaterialTheme.colorScheme.errorContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        ImageVector.vectorResource(R.drawable.ic_sym_error_fill),
        contentDescription = null,
        modifier = Modifier.size(IconSize.hero),
        tint = MaterialTheme.colorScheme.onErrorContainer,
      )
    }
    Spacer(Modifier.height(MaterialTheme.spacing.large))
    Text(
      text = stringResource(R.string.media_info_error_title),
      style = MaterialTheme.typography.titleLargeEmphasized,
      textAlign = TextAlign.Center,
    )
    if (!message.isNullOrBlank()) {
      Spacer(Modifier.height(MaterialTheme.spacing.smaller))
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
    Spacer(Modifier.height(MaterialTheme.spacing.large))
    Button(onClick = onRetry, shapes = ButtonDefaults.shapes()) {
      Icon(ImageVector.vectorResource(R.drawable.ic_sym_refresh_fill), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
      Spacer(Modifier.size(ButtonDefaults.IconSpacing))
      Text(stringResource(R.string.media_info_retry))
    }
  }
}

// ── Sharing ────────────────────────────────────────────────────────────────

/** Fails with [ActivityNotFoundException] when no app can handle the share. */
private fun shareText(context: Context, subject: String, text: String): Result<Unit> =
  runCatching {
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
      }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.media_info_share_chooser)))
  }

/** The full report is shared as a .txt file: it can be long, and keeps its column layout. */
private suspend fun shareReportFile(context: Context, fileName: String, report: String): Result<Unit> =
  runCatching {
    val safeName = fileName.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
    val file =
      withContext(Dispatchers.IO) {
        File(context.cacheDir, "mediainfo_$safeName.txt").apply { writeText(report) }
      }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.media_info_share_chooser)))
  }
