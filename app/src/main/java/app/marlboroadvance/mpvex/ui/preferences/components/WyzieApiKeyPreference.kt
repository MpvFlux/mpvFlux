package app.marlboroadvance.mpvex.ui.preferences.components

import android.content.Intent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.net.toUri
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.preferences.WyzieKeyStatus
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetButtonPair
import app.marlboroadvance.mpvex.presentation.components.SheetContent
import app.marlboroadvance.mpvex.presentation.components.SheetMessage
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryBadge
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetSecondaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetSmallButton
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.presentation.components.sheetTextFieldColors
import app.marlboroadvance.mpvex.presentation.components.sheetTonalColors
import app.marlboroadvance.mpvex.repository.wyzie.WyzieKeyException
import app.marlboroadvance.mpvex.repository.wyzie.WyzieSearchRepository
import app.marlboroadvance.mpvex.repository.wyzie.wyzieKeyErrorMessage
import app.marlboroadvance.mpvex.ui.browser.components.ActionFeedbackSheetHost
import app.marlboroadvance.mpvex.ui.browser.components.ActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.components.rememberSheetActionFeedbackState
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** How many trailing characters of a saved key the row shows. */
private const val VisibleKeyChars = 4

/** Every Wyzie key starts with this; the field shows it fixed so the user types only the rest. */
private const val KeyPrefix = "wyzie-"

private fun String.withoutKeyPrefix(): String = trim().removePrefix(KeyPrefix)

/**
 * Settings row for the user's own Wyzie API key. The sheet adds, replaces or removes it.
 */
@Composable
fun WyzieApiKeyPreference() {
  val preferences = koinInject<SubtitlesPreferences>()
  val savedKey by preferences.wyzieApiKey.collectAsState()
  var showSheet by rememberSaveable { mutableStateOf(false) }

  val hasKey = savedKey.isNotBlank()
  ValuePreference(
    title = stringResource(R.string.pref_wyzie_key_title),
    value = stringResource(if (hasKey) R.string.pref_wyzie_key_value_added else R.string.pref_wyzie_key_add),
    summary = if (hasKey) {
      stringResource(R.string.pref_wyzie_key_summary_set, savedKey.takeLast(VisibleKeyChars))
    } else {
      stringResource(R.string.pref_wyzie_key_summary_none)
    },
    icon = R.drawable.ic_sym_key_fill,
    onClick = { showSheet = true },
  )

  if (showSheet) {
    WyzieApiKeySheet(onDismiss = { showSheet = false })
  }
}

/**
 * Two views: a field with a single "add" action (tests in the background, then saves) while there is no key (or it is being
 * replaced), and the saved key's status once there is one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WyzieApiKeySheet(onDismiss: () -> Unit) {
  val context = LocalContext.current
  val preferences = koinInject<SubtitlesPreferences>()
  val repository = koinInject<WyzieSearchRepository>()
  val scope = rememberCoroutineScope()
  // The sheet draws above the app snackbar, so messages are shown inside the sheet.
  val feedback = rememberSheetActionFeedbackState()
  val savedKey by preferences.wyzieApiKey.collectAsState()
  val status by preferences.wyzieKeyStatus.collectAsState()

  var replacing by remember { mutableStateOf(false) }
  var input by rememberSaveable { mutableStateOf("") }
  var testing by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<Throwable?>(null) }

  fun save(key: String, newStatus: WyzieKeyStatus) {
    preferences.wyzieKeyStatus.set(newStatus)
    preferences.wyzieApiKey.set(key)
    replacing = false
    input = ""
    error = null
  }

  /** Tests [key] and saves it if Wyzie accepts it. A key over its daily limit is still valid. */
  fun testAndSave(key: String) {
    testing = true
    error = null
    scope.launch {
      val failure = repository.testKey(key).exceptionOrNull()
      testing = false
      when {
        failure == null -> {
          save(key, WyzieKeyStatus.Working)
          feedback.show(context.getString(R.string.pref_wyzie_key_added))
        }
        (failure as? WyzieKeyException)?.kind == WyzieKeyException.Kind.DailyLimit -> {
          save(key, WyzieKeyStatus.LimitReached)
          feedback.show(context.getString(R.string.pref_wyzie_key_added_limit))
        }
        else -> error = failure
      }
    }
  }

  val errorText = error?.let {
    if (it is WyzieKeyException) {
      wyzieKeyErrorMessage(context, it.kind)
    } else {
      stringResource(R.string.pref_wyzie_key_test_failed)
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberBottomSheetState(
      initialValue = SheetValue.Hidden,
      enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
    containerColor = sheetContainerColor(),
  ) {
    SheetContent {
      SheetTitleBar(title = stringResource(R.string.pref_wyzie_key_title))

      if (savedKey.isBlank() || replacing) {
        KeyEntry(
          input = input,
          onInputChange = {
            input = it.withoutKeyPrefix()
            error = null
          },
          testing = testing,
          errorText = errorText,
          // A rejected key can't be saved; one that simply couldn't be checked can.
          canSaveAnyway = error != null &&
            (error as? WyzieKeyException)?.kind != WyzieKeyException.Kind.Invalid,
          onTestAndSave = { testAndSave(KeyPrefix + input) },
          onSaveAnyway = { save(KeyPrefix + input, WyzieKeyStatus.Unchecked) },
          feedback = feedback,
        )
      } else {
        SavedKey(
          lastChars = savedKey.takeLast(VisibleKeyChars),
          status = status,
          testing = testing,
          errorText = errorText,
          onReplace = {
            replacing = true
            error = null
          },
          onRemove = {
            preferences.wyzieApiKey.delete()
            preferences.wyzieKeyStatus.delete()
            onDismiss()
          },
        )
      }
      ActionFeedbackSheetHost(feedback)
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KeyEntry(
  input: String,
  onInputChange: (String) -> Unit,
  testing: Boolean,
  errorText: String?,
  canSaveAnyway: Boolean,
  onTestAndSave: () -> Unit,
  onSaveAnyway: () -> Unit,
  feedback: ActionFeedbackState,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboard.current
  val scope = rememberCoroutineScope()

  Text(
    text = stringResource(R.string.pref_wyzie_key_description),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
  SheetRow(
    title = stringResource(R.string.pref_wyzie_key_get),
    modifier = Modifier.padding(vertical = MaterialTheme.spacing.medium),
    leading = { SheetBadge(R.drawable.ic_sym_key_fill) },
    trailing = {
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_sym_open_in_new),
        contentDescription = null,
        modifier = Modifier.size(IconSize.small),
      )
    },
    action = SheetRowAction.Click {
      val intent = Intent(Intent.ACTION_VIEW, context.getString(R.string.wyzie_key_url).toUri())
      runCatching { context.startActivity(intent) }.onFailure {
        feedback.show(context.getString(R.string.about_no_browser), isError = true)
      }
    },
  )
  TextField(
    value = input,
    shape = MaterialTheme.shapes.large,
    colors = sheetTextFieldColors(),
    onValueChange = onInputChange,
    enabled = !testing,
    label = { Text(stringResource(R.string.pref_wyzie_key_title)) },
    prefix = { Text(KeyPrefix) },
    singleLine = true,
    isError = errorText != null,
    supportingText = errorText?.let { { Text(it) } },
    // Password type keeps the keyboard from learning or suggesting the key.
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
    trailingIcon = {
      SheetSmallButton(
        text = stringResource(R.string.pref_wyzie_key_paste),
        icon = R.drawable.ic_sym_content_paste_fill,
        enabled = !testing,
        onClick = {
          scope.launch {
            val clip = clipboard.getClipEntry()?.clipData
            if (clip != null && clip.itemCount > 0) {
              clip.getItemAt(0).text?.let { onInputChange(it.toString()) }
            }
          }
        },
        modifier = Modifier.padding(end = MaterialTheme.spacing.smaller),
      )
    },
    modifier = Modifier.fillMaxWidth(),
  )
  Button(
    onClick = onTestAndSave,
    enabled = input.isNotEmpty() && !testing,
    modifier = Modifier
      .padding(top = MaterialTheme.spacing.medium)
      .fillMaxWidth()
      .heightIn(min = ComponentSize.containerLarge),
    shapes = ButtonDefaults.shapes(),
  ) {
    if (testing) {
      LoadingIndicator(modifier = Modifier.size(IconSize.medium))
    } else {
      Text(stringResource(R.string.pref_wyzie_key_add))
    }
  }
  if (canSaveAnyway) {
    SheetSecondaryButton(
      text = stringResource(R.string.pref_wyzie_key_save_anyway),
      onClick = onSaveAnyway,
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = MaterialTheme.spacing.smaller),
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SavedKey(
  lastChars: String,
  status: WyzieKeyStatus,
  testing: Boolean,
  errorText: String?,
  onReplace: () -> Unit,
  onRemove: () -> Unit,
) {
  val works = status == WyzieKeyStatus.Working
  val titleRes = when (status) {
    WyzieKeyStatus.Working -> R.string.pref_wyzie_key_works
    WyzieKeyStatus.LimitReached -> R.string.pref_wyzie_key_limit
    WyzieKeyStatus.Unchecked -> R.string.pref_wyzie_key_saved
  }
  SheetRow(
    title = stringResource(titleRes),
    supporting = "•••• $lastChars",
    highlighted = works,
    leading = {
      when (status) {
        WyzieKeyStatus.Working -> SheetPrimaryBadge(R.drawable.ic_sym_check_fill)
        WyzieKeyStatus.LimitReached -> SheetBadge(
          icon = R.drawable.ic_sym_schedule_fill,
          containerColor = MaterialTheme.colorScheme.tertiaryContainer,
          contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        WyzieKeyStatus.Unchecked -> SheetBadge(R.drawable.ic_sym_key_fill)
      }
    },
  )

  errorText?.let { SheetMessage(text = it, isError = true) }

  SheetButtonPair(
    modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
    start = {
      SheetSecondaryButton(
        text = stringResource(R.string.remove),
        onClick = onRemove,
        enabled = !testing,
        colors = sheetTonalColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = it,
      )
    },
    end = {
      SheetPrimaryButton(
        text = stringResource(R.string.pref_wyzie_key_replace),
        onClick = onReplace,
        enabled = !testing,
        modifier = it,
      )
    },
  )
}
