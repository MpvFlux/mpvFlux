package app.marlboroadvance.mpvex.utils.permission

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.net.toUri
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import org.koin.compose.koinInject

/** How the app runs, based on storage access and the user's onboarding choice. */
enum class StorageMode {
  /** Storage access granted: every tab is available. */
  Full,

  /** No storage access, user chose to stream only: Network (and Recents) tabs. */
  StreamingOnly,

  /** No storage access and no choice made yet: show the welcome choice screen. */
  NeedsChoice,
}

/**
 * Whether the app can read the device's storage.
 * Android 11+: All Files Access. Older versions: the runtime storage permission.
 */
fun hasStorageAccess(context: Context): Boolean =
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
    Environment.isExternalStorageManager()
  } else {
    ContextCompat.checkSelfPermission(context, PermissionUtils.getStoragePermission()) ==
      PackageManager.PERMISSION_GRANTED
  }

/** Access always wins; otherwise the onboarding choice decides. */
fun resolveStorageMode(hasAccess: Boolean, choiceMade: Boolean): StorageMode =
  when {
    hasAccess -> StorageMode.Full
    choiceMade -> StorageMode.StreamingOnly
    else -> StorageMode.NeedsChoice
  }

/**
 * Storage access as state, re-checked on every ON_RESUME so returning from the
 * system Settings page (where All Files Access is granted) updates it immediately.
 */
@Composable
fun rememberStorageAccess(): State<Boolean> {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val access = remember { mutableStateOf(hasStorageAccess(context)) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        access.value = hasStorageAccess(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  return access
}

/**
 * Returns an action that asks for storage access: the All Files Access settings page on
 * Android 11+, the runtime permission dialog below that. The result is picked up on resume
 * by [rememberStorageAccess].
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun rememberStorageAccessRequest(): () -> Unit {
  val context = LocalContext.current
  val permissionState = PermissionUtils.rememberStoragePermissionState()
  val browserPreferences = koinInject<BrowserPreferences>()
  return remember(context, permissionState, browserPreferences) {
    {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        try {
          context.startActivity(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
              .setData("package:${context.packageName}".toUri()),
          )
        } catch (_: Exception) {
          context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
      } else {
        val status = permissionState.status
        val permanentlyDenied = browserPreferences.storagePermissionAsked.get() &&
          status is PermissionStatus.Denied && !status.shouldShowRationale
        if (permanentlyDenied) {
          // The system won't show the dialog again; send the user to the app's settings page.
          context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
              .setData("package:${context.packageName}".toUri()),
          )
        } else {
          browserPreferences.storagePermissionAsked.set(true)
          permissionState.launchPermissionRequest()
        }
      }
    }
  }
}

/** The current [StorageMode], combining live storage access with the saved onboarding choice. */
@Composable
fun rememberStorageMode(): StorageMode {
  val browserPreferences = koinInject<BrowserPreferences>()
  val hasAccess by rememberStorageAccess()
  val choiceMade by browserPreferences.storageChoiceMade.collectAsState()
  return resolveStorageMode(hasAccess, choiceMade)
}
