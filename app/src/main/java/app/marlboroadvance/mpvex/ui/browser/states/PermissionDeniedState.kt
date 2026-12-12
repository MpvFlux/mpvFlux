package app.marlboroadvance.mpvex.ui.browser.states

import app.marlboroadvance.mpvex.ui.theme.spacing
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.toPath
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Surface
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
  granted: AccessGranted? = null,
) {
  val context = LocalContext.current
  var showExplanationDialog by remember { mutableStateOf(false) }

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
      granted = granted,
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
          imageVector = Icons.Filled.FolderSpecial,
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
          imageVector = Icons.Outlined.Info,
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
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
      },
      title = {
        Text(
          text = stringResource(R.string.perm_why_title),
          style = MaterialTheme.typography.titleLarge,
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
            text = stringResource(R.string.perm_why_history),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Text(
            text = stringResource(R.string.perm_why_policy),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Text(
            text = stringResource(R.string.perm_why_scope),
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

          Text(
            text = stringResource(R.string.perm_why_privacy),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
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

/** What the welcome screen shows once storage access has been granted. */
data class AccessGranted(
  val isSearching: Boolean,
  // Null when the count isn't known (the scan failed).
  val folderCount: Int?,
  val onContinue: () -> Unit,
)

/**
 * First-run welcome: a compact header and two tappable option cards, kept to a readable width
 * and clear of the status/navigation bars. Centered on tall screens, scrolls on short ones.
 * Once access is granted the cards give way to a confirmation and a Continue button.
 */
@Composable
private fun WelcomeChoiceContent(
  onGrantAccess: () -> Unit,
  onContinueWithoutAccess: () -> Unit,
  onWhyClick: () -> Unit,
  accessNotGranted: Boolean,
  granted: AccessGranted?,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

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
        .padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.large),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      // Weighted spacers only once granted: they centre the message and pin Continue to the bottom.
      if (granted != null) Spacer(modifier = Modifier.weight(1f))

      Column(
        modifier = Modifier.readableContentWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        WelcomeHero(granted = granted != null)

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        AnimatedContent(
          targetState = granted != null,
          transitionSpec = { fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec) },
          label = "welcome_content",
        ) { isGranted ->
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            if (isGranted) {
              // Still set while this content fades out, since access isn't lost on Continue.
              granted?.let { AccessGrantedDetails(it) }
            } else {
              WelcomeChoices(
                onGrantAccess = onGrantAccess,
                onContinueWithoutAccess = onContinueWithoutAccess,
                onWhyClick = onWhyClick,
                accessNotGranted = accessNotGranted,
              )
            }
          }
        }
      }

      if (granted != null) {
        Spacer(modifier = Modifier.weight(1f))
        Button(
          onClick = granted.onContinue,
          modifier = Modifier
            .readableContentWidth()
            .heightIn(min = ButtonDefaults.LargeContainerHeight),
          shapes = ButtonDefaults.shapes(),
          contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.LargeContainerHeight),
        ) {
          Text(
            text = stringResource(R.string.welcome_continue),
            style = MaterialTheme.typography.titleLargeEmphasized,
          )
        }
      }
    }
  }
}

/** The screen's one expressive shape. It morphs and swaps its icon when access is granted. */
@Composable
private fun WelcomeHero(granted: Boolean) {
  val colors = MaterialTheme.colorScheme
  val morph = remember { Morph(MaterialShapes.Cookie9Sided, MaterialShapes.Cookie12Sided) }
  val progress by animateFloatAsState(
    targetValue = if (granted) 1f else 0f,
    animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
    label = "welcome_hero_morph",
  )

  Box(contentAlignment = Alignment.Center) {
    Box(
      modifier = Modifier
        .size(MaterialTheme.spacing.largest * 2)
        .background(colors.primaryContainer, MorphShape(morph, progress)),
    )
    Crossfade(
      targetState = granted,
      animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
      label = "welcome_hero_icon",
    ) { isGranted ->
      Icon(
        imageVector = if (isGranted) Icons.Rounded.Check else Icons.Rounded.VideoLibrary,
        contentDescription = null,
        modifier = Modifier.size(MaterialTheme.spacing.largest),
        tint = colors.onPrimaryContainer,
      )
    }
  }
}

/** Draws [morph] at [progress] (0 = start shape, 1 = end shape), scaled to the layout size. */
private class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
  override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
    val path = morph.toPath(progress = progress, path = Path())
    path.transform(Matrix().apply { scale(size.width, size.height) })
    return Outline.Generic(path)
  }
}

/** Confirmation text and the progress of the first library scan. */
@Composable
private fun AccessGrantedDetails(granted: AccessGranted) {
  val colors = MaterialTheme.colorScheme

  Text(
    text = stringResource(R.string.welcome_granted_title),
    style = MaterialTheme.typography.headlineMediumEmphasized,
    textAlign = TextAlign.Center,
    color = colors.onSurface,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
  )
  Spacer(modifier = Modifier.height(MaterialTheme.spacing.smaller))
  Text(
    text = stringResource(R.string.welcome_granted_subtitle),
    style = MaterialTheme.typography.bodyLarge,
    textAlign = TextAlign.Center,
    color = colors.onSurfaceVariant,
  )

  Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

  val count = granted.folderCount
  Row(
    modifier = Modifier.heightIn(min = MaterialTheme.spacing.extraLarge),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    if (granted.isSearching) {
      LoadingIndicator(modifier = Modifier.size(MaterialTheme.spacing.extraLarge))
    }
    val status = when {
      granted.isSearching -> stringResource(R.string.welcome_searching)
      count == null -> null
      count == 0 -> stringResource(R.string.welcome_no_videos)
      else -> pluralStringResource(R.plurals.welcome_found_folders, count, count)
    }
    if (status != null) {
      Text(
        text = status,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurfaceVariant,
      )
    }
  }
}

/** The first-run header and the two ways to start. */
@Composable
private fun WelcomeChoices(
  onGrantAccess: () -> Unit,
  onContinueWithoutAccess: () -> Unit,
  onWhyClick: () -> Unit,
  accessNotGranted: Boolean,
) {
  val colors = MaterialTheme.colorScheme

  Column(
    modifier = Modifier.semantics(mergeDescendants = true) {},
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = stringResource(R.string.welcome_title),
      style = MaterialTheme.typography.headlineMediumEmphasized,
      textAlign = TextAlign.Center,
      color = colors.onSurface,
    )
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.smaller))
    Text(
      text = stringResource(R.string.welcome_subtitle),
      style = MaterialTheme.typography.bodyLarge,
      textAlign = TextAlign.Center,
      color = colors.onSurfaceVariant,
    )
  }

  Spacer(modifier = Modifier.height(MaterialTheme.spacing.larger))

  WelcomeOption(
    icon = Icons.Rounded.FolderOpen,
    title = stringResource(R.string.welcome_local_title),
    description = stringResource(R.string.welcome_local_description),
    badge = stringResource(R.string.welcome_recommended),
    emphasized = true,
    onClick = onGrantAccess,
  )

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

  WelcomeOption(
    icon = Icons.Rounded.Language,
    title = stringResource(R.string.welcome_stream_title),
    description = stringResource(R.string.welcome_stream_description),
    badge = null,
    emphasized = false,
    onClick = onContinueWithoutAccess,
  )

  Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

  TextButton(onClick = onWhyClick, shapes = ButtonDefaults.shapes()) {
    Icon(
      imageVector = Icons.Outlined.Info,
      contentDescription = null,
      modifier = Modifier.size(ButtonDefaults.IconSize),
    )
    Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
    Text(stringResource(R.string.why_is_this_needed))
  }
}

/** A tappable welcome choice: icon, title (+ optional badge), description and a chevron. */
@Composable
private fun WelcomeOption(
  icon: ImageVector,
  title: String,
  description: String,
  badge: String?,
  emphasized: Boolean,
  onClick: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val containerColor = if (emphasized) colors.primaryContainer else colors.surfaceContainerHigh
  val contentColor = if (emphasized) colors.onPrimaryContainer else colors.onSurface
  val secondaryColor = if (emphasized) colors.onPrimaryContainer else colors.onSurfaceVariant

  Surface(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = containerColor,
    contentColor = contentColor,
  ) {
    Row(
      modifier = Modifier.padding(MaterialTheme.spacing.medium),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      Surface(
        modifier = Modifier.size(MaterialTheme.spacing.extraLarge),
        shape = CircleShape,
        color = if (emphasized) colors.primary else colors.secondaryContainer,
        contentColor = if (emphasized) colors.onPrimary else colors.onSecondaryContainer,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(imageVector = icon, contentDescription = null)
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        if (badge != null) {
          Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = colors.primary,
            contentColor = colors.onPrimary,
          ) {
            Text(
              text = badge,
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.padding(horizontal = MaterialTheme.spacing.smaller),
            )
          }
        }
        Text(text = description, style = MaterialTheme.typography.bodyMedium, color = secondaryColor)
      }

      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = secondaryColor,
      )
    }
  }
}
