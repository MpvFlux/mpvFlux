package app.marlboroadvance.mpvex.ui.theme

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import org.koin.compose.koinInject

/** True while the pure black (AMOLED) variant is applied: the setting is on and the theme is dark. */
val LocalAmoledMode = staticCompositionLocalOf { false }

/**
 * This background, or pure black in AMOLED mode, so cards, rows and bars don't show as grey boxes.
 * Not for things that must stand out: buttons, text fields, menus, dialogs and selected items.
 */
@Composable
@ReadOnlyComposable
fun Color.orBlackInAmoled(): Color = if (LocalAmoledMode.current) Color.Black else this

// ============================================================================
// Main Theme
// ============================================================================

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MpvexTheme(
    // Standard motion keeps dense lists and preferences calm; the player passes true.
    useExpressiveMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val preferences = koinInject<AppearancePreferences>()
    val darkMode by preferences.darkMode.collectAsState()
    val amoledMode by preferences.amoledMode.collectAsState()
    val appTheme by preferences.appTheme.collectAsState()
    val useSystemFont by preferences.useSystemFont.collectAsState()
    val badgeShape by preferences.settingsBadgeShape.collectAsState()
    val controlShape by preferences.playerControlShape.collectAsState()
    val darkTheme = isSystemInDarkTheme()
    val context = LocalContext.current

    val useDarkTheme = darkMode.isDark(darkTheme)

    val colorScheme = when {
        appTheme.isDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            when {
                useDarkTheme && amoledMode -> {
                    dynamicDarkColorScheme(context).copy(
                        background = backgroundPureBlack,
                        surface = surfacePureBlack,
                        surfaceDim = surfaceDimPureBlack,
                        surfaceBright = surfaceBrightPureBlack,
                        surfaceContainerLowest = surfaceContainerLowestPureBlack,
                        surfaceContainerLow = surfaceContainerLowPureBlack,
                        surfaceContainer = surfaceContainerPureBlack,
                        surfaceContainerHigh = surfaceContainerHighPureBlack,
                        surfaceContainerHighest = surfaceContainerHighestPureBlack,
                    )
                }
                useDarkTheme -> dynamicDarkColorScheme(context)
                else -> dynamicLightColorScheme(context)
            }
        }
        else -> {
            // Dynamic needs Android 12+; older devices get Default, which the theme picker shows as selected.
            val staticTheme = if (appTheme.isDynamic) AppTheme.Default else appTheme
            staticTheme.getColorScheme(dark = useDarkTheme, amoled = amoledMode)
        }
    }

    CompositionLocalProvider(
        LocalSpacing provides Spacing.Default,
        LocalAmoledMode provides (useDarkTheme && amoledMode),
        LocalBadgeShape provides badgeShape.shape,
        LocalPlayerControlShape provides controlShape,
        // Keyboard and D-pad focus draws a ring instead of a faint tint.
        LocalRippleThemeConfiguration provides RippleDefaults.InsetFocusRingThemeConfiguration,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            typography = remember(useSystemFont) { appTypography(useSystemFont) },
            shapes = AppShapes, // Apply M3 Expressive Shapes
            motionScheme = if (useExpressiveMotion) MotionScheme.expressive() else MotionScheme.standard(),
            content = content,
        )
    }
}

enum class DarkMode(
    @StringRes val titleRes: Int,
) {
    Dark(R.string.pref_appearance_darkmode_dark),
    Light(R.string.pref_appearance_darkmode_light),
    System(R.string.pref_appearance_darkmode_system),
    ;

    /** Whether this mode resolves to dark, given the system setting. */
    fun isDark(systemDark: Boolean): Boolean = this == Dark || (this == System && systemDark)
}

private const val RIPPLE_DRAGGED_ALPHA = .5f
private const val RIPPLE_FOCUSED_ALPHA = .6f
private const val RIPPLE_HOVERED_ALPHA = .4f
private const val RIPPLE_PRESSED_ALPHA = .6f

// material3 1.5.0 deprecates rippleAlpha but offers no other way to set these strengths on
// RippleConfiguration, so the call is kept to leave the player ripple looking the same.
@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
val playerRippleConfiguration
    @Composable get() =
        RippleConfiguration(
            color = MaterialTheme.colorScheme.primaryContainer,
            rippleAlpha =
            RippleAlpha(
                draggedAlpha = RIPPLE_DRAGGED_ALPHA,
                focusedAlpha = RIPPLE_FOCUSED_ALPHA,
                hoveredAlpha = RIPPLE_HOVERED_ALPHA,
                pressedAlpha = RIPPLE_PRESSED_ALPHA,
            ),
        )
