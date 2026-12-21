package app.marlboroadvance.mpvex.ui.browser.states

import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.ui.theme.spacing
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.utils.permission.hasStorageAccess

// ExperimentalMaterial3ExpressiveApi is already opted in project-wide via build.gradle.kts.
@SuppressLint("UseKtx")
@Composable
fun PermissionDeniedState(
  onRequestPermission: () -> Unit,
  modifier: Modifier = Modifier,
  // Non-null turns this into the welcome choice screen with a "Continue without access" option.
  onContinueWithoutAccess: (() -> Unit)? = null,
  // Non-null once access is granted: the welcome screen confirms it and offers Continue.
  onContinue: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  var showExplanationDialog by rememberSaveable { mutableStateOf(false) }

  // Set on the welcome screen once access was asked for and the user came back without it.
  var accessRequested by rememberSaveable { mutableStateOf(false) }
  var accessNotGranted by rememberSaveable { mutableStateOf(false) }
  LifecycleResumeEffect(Unit) {
    if (accessRequested && !hasStorageAccess(context)) accessNotGranted = true
    onPauseOrDispose {}
  }

  // Theme roles, so the first screen a new user sees matches their chosen theme,
  // light/dark mode and dynamic color.
  val colors = MaterialTheme.colorScheme

  if (onContinueWithoutAccess != null) {
    WelcomeChoiceContent(
      onGrantAccess = {
        accessRequested = true
        onRequestPermission()
      },
      accessNotGranted = accessNotGranted,
      onContinueWithoutAccess = onContinueWithoutAccess,
      onWhyClick = { showExplanationDialog = true },
      onContinue = onContinue,
      modifier = modifier,
    )
  } else Box(
    modifier = modifier.fillMaxSize().background(colors.surface)
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(horizontal = MaterialTheme.spacing.larger)
          .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      // Hero: expressive cookie shape with a large icon (static, no decorative motion)
      Box(contentAlignment = Alignment.Center) {
        Box(
          modifier = Modifier
            .size(200.dp)
            .clip(MaterialShapes.Cookie9Sided.toShape())
            .background(colors.primaryContainer)
        )
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_folder_special_fill),
          contentDescription = null,
          modifier = Modifier.size(88.dp),
          tint = colors.onPrimaryContainer,
        )
      }

      Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraLarge))

      // Title
      Text(
        text = stringResource(R.string.storage_access_required_title),
        style = MaterialTheme.typography.headlineLargeEmphasized,
        textAlign = TextAlign.Center,
        color = colors.onSurface
      )

      Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

      // Description
      Text(
        text = stringResource(R.string.storage_access_required_message),
        style = MaterialTheme.typography.bodyLarge,
        color = colors.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraLarge))

      // Grant Access Button (large, shape morphs on press)
      Button(
        onClick = {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
              val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
              intent.data = Uri.parse("package:${context.packageName}")
              context.startActivity(intent)
            } catch (_: Exception) {
              val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
              context.startActivity(intent)
            }
          } else {
            onRequestPermission()
          }
        },
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = ButtonDefaults.LargeContainerHeight),
        shapes = ButtonDefaults.shapes(),
        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.LargeContainerHeight),
      ) {
        Text(
          text = stringResource(R.string.grant_access),
          style = MaterialTheme.typography.titleLargeEmphasized,
        )
      }

      Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))

      // Why is this needed?
      FilledTonalButton(
        onClick = { showExplanationDialog = true },
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = ButtonDefaults.MediumContainerHeight),
        shapes = ButtonDefaults.shapes(),
        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
      ) {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_info_fill),
          contentDescription = null,
          modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)),
        )
        Spacer(modifier = Modifier.size(ButtonDefaults.iconSpacingFor(ButtonDefaults.MediumContainerHeight)))
        Text(
          text = stringResource(R.string.why_is_this_needed),
          style = MaterialTheme.typography.titleMediumEmphasized,
        )
      }

      Spacer(modifier = Modifier.height(MaterialTheme.spacing.larger))
    }
  }

  // Explanation Dialog
  if (showExplanationDialog) {
    val githubUrl = "https://github.com/MpvFlux/mpvFlux"

    AlertDialog(
      onDismissRequest = { showExplanationDialog = false },
      icon = {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_sym_info_fill),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
      },
      title = {
        Text(
          text = stringResource(R.string.perm_why_title),
        )
      },
      text = {
        Column(
          modifier =
            Modifier
              .heightIn(max = 400.dp)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
          Text(
            text = stringResource(R.string.perm_why_scope),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Text(
            text = stringResource(R.string.perm_why_privacy),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Text(
            text = stringResource(R.string.perm_why_open_source),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          // Clickable GitHub link (LinkAnnotation opens via the default UriHandler)
          val linkColor = MaterialTheme.colorScheme.primary
          Text(
            text =
              buildAnnotatedString {
                withLink(
                  LinkAnnotation.Url(
                    url = githubUrl,
                    styles =
                      TextLinkStyles(
                        style =
                          SpanStyle(
                            color = linkColor,
                            fontWeight = FontWeight.Medium,
                            textDecoration = TextDecoration.Underline,
                          ),
                      ),
                  ),
                ) {
                  append(githubUrl)
                }
              },
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      },
      confirmButton = {
        FilledTonalButton(
          onClick = { showExplanationDialog = false },
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(stringResource(R.string.got_it))
        }
      },
      shape = MaterialTheme.shapes.extraLarge,
    )
  }
}

/**
 * First-run welcome: one centred column with a primary and a secondary action, kept to a readable
 * width and clear of the status/navigation bars. Centred on tall screens, scrolls on short ones.
 * Once access is granted the text and icon change in place and the button becomes Continue.
 */
@Composable
private fun WelcomeChoiceContent(
  onGrantAccess: () -> Unit,
  onContinueWithoutAccess: () -> Unit,
  onWhyClick: () -> Unit,
  accessNotGranted: Boolean,
  onContinue: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
  val isGranted = onContinue != null
  // The secondary actions keep their space once hidden, so the main button doesn't move.
  val secondaryAlpha by animateFloatAsState(
    targetValue = if (isGranted) 0f else 1f,
    animationSpec = effectsSpec,
    label = "welcome_secondary_alpha",
  )

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(colors.surface)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    val minHeight = maxHeight
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .heightIn(min = minHeight)
        .padding(MaterialTheme.spacing.large),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Column(
        modifier = Modifier.readableContentWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        // The screen's one expressive shape.
        Box(
          modifier = Modifier
            .size(MaterialTheme.spacing.largest * 2)
            .background(colors.primaryContainer, MaterialShapes.Cookie9Sided.toShape()),
          contentAlignment = Alignment.Center,
        ) {
          Crossfade(targetState = isGranted, animationSpec = effectsSpec, label = "welcome_icon") { granted ->
            Icon(
              imageVector = ImageVector.vectorResource(
                if (granted) R.drawable.ic_sym_check_fill else R.drawable.ic_sym_video_library_fill,
              ),
              contentDescription = null,
              modifier = Modifier.size(MaterialTheme.spacing.largest),
              tint = colors.onPrimaryContainer,
            )
          }
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        Crossfade(targetState = isGranted, animationSpec = effectsSpec, label = "welcome_text") { granted ->
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .semantics(mergeDescendants = true) { if (granted) liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = stringResource(if (granted) R.string.welcome_granted_title else R.string.welcome_title),
              style = MaterialTheme.typography.headlineMediumEmphasized,
              textAlign = TextAlign.Center,
              color = colors.onSurface,
            )
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.smaller))
            Text(
              text = stringResource(
                if (granted) R.string.welcome_granted_subtitle else R.string.welcome_local_description,
              ),
              style = MaterialTheme.typography.bodyLarge,
              textAlign = TextAlign.Center,
              color = colors.onSurfaceVariant,
            )
          }
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.larger))

        Button(
          onClick = onContinue ?: onGrantAccess,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ButtonDefaults.LargeContainerHeight),
          shapes = ButtonDefaults.shapes(),
          contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.LargeContainerHeight),
        ) {
          Text(
            text = stringResource(if (isGranted) R.string.welcome_continue else R.string.grant_access),
            style = MaterialTheme.typography.titleLargeEmphasized,
          )
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = secondaryAlpha }
            .then(if (isGranted) Modifier.clearAndSetSemantics {} else Modifier),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          // Android 11+ leaves the app for a Settings page, so say so up front.
          if (accessNotGranted || Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Text(
              text = stringResource(
                if (accessNotGranted) R.string.welcome_access_denied else R.string.welcome_access_settings_hint,
              ),
              style = MaterialTheme.typography.bodyMedium,
              textAlign = TextAlign.Center,
              color = if (accessNotGranted) colors.error else colors.onSurfaceVariant,
              modifier = Modifier
                .padding(top = MaterialTheme.spacing.smaller)
                .semantics { if (accessNotGranted) liveRegion = LiveRegionMode.Polite },
            )
          }

          Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))

          TextButton(onClick = onContinueWithoutAccess, enabled = !isGranted, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.welcome_stream_title))
          }
          TextButton(onClick = onWhyClick, enabled = !isGranted, shapes = ButtonDefaults.shapes()) {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_sym_info_fill),
              contentDescription = null,
              modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.why_is_this_needed))
          }
        }
      }
    }
  }
}
