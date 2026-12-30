package app.marlboroadvance.mpvex.ui.browser.states

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetGroup
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryBadge
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.sheetRowColor
import app.marlboroadvance.mpvex.ui.browser.cards.MetaTag
import app.marlboroadvance.mpvex.ui.preferences.preferenceCardColor
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.LocalAmoledMode
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.utils.permission.hasStorageAccess

private const val RowCount = 3
private val PinnedButtonsMinHeight = 480.dp

/** What the "File access" row of the welcome screen shows. */
private enum class AccessStatus {
  Off,

  /** Access was asked for and the user came back without it. */
  StillOff,
  On,
}

/**
 * First-run welcome: asks for file access, or lets the user go on with streaming only.
 * Once access is granted the same screen updates in place and its main button becomes Continue.
 *
 * @param onContinue non-null once access is granted.
 */
@Composable
fun PermissionDeniedState(
  onRequestPermission: () -> Unit,
  onContinueWithoutAccess: () -> Unit,
  onContinue: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showWhyDialog by rememberSaveable { mutableStateOf(false) }

  var accessRequested by rememberSaveable { mutableStateOf(false) }
  var accessNotGranted by rememberSaveable { mutableStateOf(false) }
  LifecycleResumeEffect(Unit) {
    if (accessRequested && !hasStorageAccess(context)) accessNotGranted = true
    onPauseOrDispose {}
  }

  WelcomeContent(
    status = when {
      onContinue != null -> AccessStatus.On
      accessNotGranted -> AccessStatus.StillOff
      else -> AccessStatus.Off
    },
    onMainClick = onContinue ?: {
      accessRequested = true
      onRequestPermission()
    },
    onStreamOnlyClick = onContinueWithoutAccess,
    onWhyClick = { showWhyDialog = true },
    modifier = modifier,
  )

  if (showWhyDialog) WhyAccessDialog(onDismiss = { showWhyDialog = false })
}

/**
 * The buttons stay at the bottom while the text above them scrolls. On short windows, such as a
 * phone in landscape, there is no room for that, so everything scrolls together.
 */
@Composable
private fun WelcomeContent(
  status: AccessStatus,
  onMainClick: () -> Unit,
  onStreamOnlyClick: () -> Unit,
  onWhyClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.surface)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    val pinButtons = maxHeight >= PinnedButtonsMinHeight
    val scroll = Modifier.verticalScroll(rememberScrollState())
    Column(
      modifier = Modifier
        .then(if (pinButtons) Modifier.fillMaxHeight() else scroll)
        .readableContentWidth()
        .padding(horizontal = MaterialTheme.spacing.medium)
        .padding(bottom = MaterialTheme.spacing.medium),
    ) {
      Column(
        modifier = Modifier
          .then(if (pinButtons) Modifier.weight(1f).then(scroll) else Modifier)
          .padding(top = MaterialTheme.spacing.extraLarge, bottom = MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
      ) {
        WelcomeHeader(granted = status == AccessStatus.On)
        SheetGroup {
          AccessRow(status)
          SheetRow(
            title = stringResource(R.string.perm_why_privacy_title),
            supporting = stringResource(R.string.welcome_privacy_summary),
            index = 1,
            count = RowCount,
            leading = { SheetBadge(R.drawable.ic_sym_lock_fill) },
            containerColor = preferenceCardColor(),
          )
          SheetRow(
            title = stringResource(R.string.why_is_this_needed),
            supporting = stringResource(R.string.welcome_why_summary),
            index = 2,
            count = RowCount,
            action = SheetRowAction.Click(onWhyClick),
            leading = { SheetBadge(R.drawable.ic_sym_info_fill) },
            containerColor = preferenceCardColor(),
          )
        }
      }
      WelcomeActions(status, onMainClick, onStreamOnlyClick)
    }
  }
}

@Composable
private fun WelcomeHeader(granted: Boolean) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = MaterialTheme.spacing.small),
  ) {
    Image(
      painter = painterResource(R.drawable.ic_about_logo),
      contentDescription = null,
      modifier = Modifier.size(ComponentSize.illustration),
    )
    Text(
      text = stringResource(R.string.welcome_title),
      style = MaterialTheme.typography.headlineMediumEmphasized,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier
        .padding(top = MaterialTheme.spacing.large, bottom = MaterialTheme.spacing.smaller)
        .semantics { heading() },
    )
    Crossfade(
      targetState = granted,
      animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
      label = "welcome_text",
    ) { isGranted ->
      Text(
        text = stringResource(
          if (isGranted) R.string.welcome_granted_subtitle else R.string.welcome_local_description,
        ),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** Shows whether access is on, and what to do when the user came back without it. */
@Composable
private fun AccessRow(status: AccessStatus) {
  val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
  SheetRow(
    title = stringResource(R.string.welcome_access_title),
    supporting = stringResource(
      when (status) {
        AccessStatus.Off -> R.string.welcome_access_summary
        AccessStatus.On -> R.string.welcome_access_granted
        AccessStatus.StillOff ->
          if (opensSettings) R.string.welcome_access_still_off_settings else R.string.welcome_access_still_off
      },
    ),
    supportingColor = if (status == AccessStatus.StillOff) MaterialTheme.colorScheme.error else Color.Unspecified,
    index = 0,
    count = RowCount,
    // Read out the new status when the user comes back from Settings.
    modifier = Modifier.semantics(mergeDescendants = true) {
      if (status != AccessStatus.Off) liveRegion = LiveRegionMode.Polite
    },
    leading = {
      Crossfade(targetState = status == AccessStatus.On, animationSpec = effectsSpec, label = "welcome_access_icon") {
        if (it) SheetPrimaryBadge(R.drawable.ic_sym_check_fill) else SheetBadge(R.drawable.ic_sym_folder_open_fill)
      }
    },
    trailing = {
      MetaTag(
        text = stringResource(
          if (status == AccessStatus.On) R.string.welcome_access_on else R.string.welcome_access_off,
        ),
        isHighlighted = status == AccessStatus.On,
        isWarning = status == AccessStatus.StillOff,
      )
    },
    containerColor = preferenceCardColor(),
  )
}

/** The hint and the streaming button keep their space once hidden, so the main button doesn't move. */
@Composable
private fun WelcomeActions(status: AccessStatus, onMainClick: () -> Unit, onStreamOnlyClick: () -> Unit) {
  val granted = status == AccessStatus.On
  val secondaryAlpha by animateFloatAsState(
    targetValue = if (granted) 0f else 1f,
    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    label = "welcome_secondary_alpha",
  )
  val secondaryModifier = Modifier
    .graphicsLayer { alpha = secondaryAlpha }
    .then(if (granted) Modifier.clearAndSetSemantics {} else Modifier)
  val buttonModifier = Modifier
    .fillMaxWidth()
    .heightIn(min = ComponentSize.containerHero)

  Column(
    modifier = Modifier.padding(top = MaterialTheme.spacing.smaller),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    // Android 11+ leaves the app for a Settings page, so say so up front.
    if (opensSettings) {
      Row(
        modifier = secondaryModifier
          .fillMaxWidth()
          .padding(horizontal = MaterialTheme.spacing.small)
          .padding(bottom = MaterialTheme.spacing.smaller),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_info_fill),
          contentDescription = null,
          modifier = Modifier.size(IconSize.small),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = stringResource(R.string.welcome_access_settings_hint),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Button(onClick = onMainClick, shapes = ButtonDefaults.shapes(), modifier = buttonModifier) {
      ActionLabel(
        when (status) {
          AccessStatus.Off -> R.string.grant_access
          AccessStatus.StillOff -> R.string.welcome_try_again
          AccessStatus.On -> R.string.welcome_continue
        },
      )
    }
    // Not the sheet button color: in light themes that is the same as the screen behind it.
    val streamColors = ButtonDefaults.filledTonalButtonColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      contentColor = MaterialTheme.colorScheme.onSurface,
    )
    FilledTonalButton(
      onClick = onStreamOnlyClick,
      shapes = ButtonDefaults.shapes(),
      modifier = secondaryModifier.then(buttonModifier),
      enabled = !granted,
      // Same colors when disabled, so it only fades out.
      colors = streamColors.copy(
        disabledContainerColor = streamColors.containerColor,
        disabledContentColor = streamColors.contentColor,
      ),
    ) {
      ActionLabel(R.string.welcome_stream_title)
    }
  }
}

@Composable
private fun ActionLabel(@StringRes text: Int) {
  Text(text = stringResource(text), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
}

/** Explains what file access is used for. */
@Composable
private fun WhyAccessDialog(onDismiss: () -> Unit) {
  val uriHandler = LocalUriHandler.current
  val repositoryUrl = stringResource(R.string.github_repo_url)

  BasicAlertDialog(onDismissRequest = onDismiss) {
    Surface(
      shape = AlertDialogDefaults.shape,
      color = AlertDialogDefaults.containerColor,
      tonalElevation = AlertDialogDefaults.TonalElevation,
    ) {
      Column(
        modifier = Modifier.padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
      ) {
        Text(
          text = stringResource(R.string.perm_why_title),
          style = MaterialTheme.typography.headlineSmallEmphasized,
          color = AlertDialogDefaults.titleContentColor,
          modifier = Modifier
            .padding(horizontal = MaterialTheme.spacing.smaller)
            .padding(top = MaterialTheme.spacing.smaller)
            .semantics { heading() },
        )
        // Only the rows scroll, so the button stays in view on short screens.
        SheetGroup(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
        ) {
          WhyRow(0, R.drawable.ic_sym_folder_open_fill, R.string.perm_why_scope_title, R.string.perm_why_scope)
          WhyRow(1, R.drawable.ic_sym_lock_fill, R.string.perm_why_privacy_title, R.string.perm_why_privacy)
          WhyRow(
            index = 2,
            icon = R.drawable.ic_sym_code_fill,
            title = R.string.perm_why_open_source_title,
            text = R.string.perm_why_open_source,
            onOpen = { uriHandler.openUri(repositoryUrl) },
          )
        }
        SheetPrimaryButton(
          text = stringResource(R.string.got_it),
          onClick = onDismiss,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun WhyRow(index: Int, @DrawableRes icon: Int, @StringRes title: Int, @StringRes text: Int, onOpen: (() -> Unit)? = null) {
  SheetRow(
    title = stringResource(title),
    supporting = stringResource(text),
    index = index,
    count = RowCount,
    action = onOpen?.let { SheetRowAction.Click(it) },
    leading = { SheetBadge(icon) },
    trailing = onOpen?.let {
      {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_open_in_new),
          contentDescription = null,
          modifier = Modifier.size(IconSize.small),
        )
      }
    },
    // The dialog is dark grey in AMOLED mode, so black rows would show as boxes on it.
    containerColor = if (LocalAmoledMode.current) Color.Transparent else sheetRowColor(),
  )
}

/** Android 11+ grants file access on a Settings page, older versions in a system dialog. */
private val opensSettings: Boolean
  get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
