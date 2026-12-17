package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.Stroke
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AdvancedPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject
import java.io.File
import kotlin.io.path.createTempFile
import kotlin.io.path.deleteIfExists
import kotlin.io.path.outputStream
import kotlin.io.path.readLines

@Serializable
data class ConfigEditorScreen(
  val configType: ConfigType
) : Screen {

  enum class ConfigType {
    MPV_CONF,
    INPUT_CONF
  }

  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val backStack = LocalBackStack.current
    val preferences = koinInject<AdvancedPreferences>()
    val scope = rememberCoroutineScope()
    // Errors use the app snackbar (themed) instead of a Toast.
    val feedback = rememberActionFeedbackState()

    val (fileName, initialValue) = when (configType) {
      ConfigType.MPV_CONF   -> "mpv.conf"   to preferences.mpvConf.get()
      ConfigType.INPUT_CONF -> "input.conf" to preferences.inputConf.get()
    }
    val screenTitle = when (configType) {
      ConfigType.MPV_CONF   -> stringResource(R.string.pref_advanced_mpv_conf)
      ConfigType.INPUT_CONF -> stringResource(R.string.pref_advanced_input_conf)
    }

    // Not saveable, like the unsaved-changes flag below. The cursor starts at the top.
    val textState = remember { TextFieldState(initialValue, TextRange.Zero) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    val mpvConfStorageLocation by preferences.mpvConfStorageUri.collectAsState()

    LaunchedEffect(mpvConfStorageLocation) {
      if (mpvConfStorageLocation.isBlank()) return@LaunchedEffect
      withContext(Dispatchers.IO) {
        val tempFile = createTempFile()
        runCatching {
          val tree = DocumentFile.fromTreeUri(context, mpvConfStorageLocation.toUri())
          val configFile = tree?.findFile(fileName)
          if (configFile != null && configFile.exists()) {
            context.contentResolver.openInputStream(configFile.uri)?.copyTo(tempFile.outputStream())
            val content = tempFile.readLines().joinToString("\n")
            withContext(Dispatchers.Main) {
              textState.edit {
                replace(0, length, content)
                selection = TextRange.Zero
              }
            }
          }
        }
        tempFile.deleteIfExists()
      }
    }

    // Read in composition: drawables cannot be loaded from a coroutine.
    val errorIcon = ImageVector.vectorResource(R.drawable.ic_sym_error_fill)

    fun saveConfig() {
      val configText = textState.text.toString()
      scope.launch(Dispatchers.IO) {
        try {
          when (configType) {
            ConfigType.MPV_CONF   -> preferences.mpvConf.set(configText)
            ConfigType.INPUT_CONF -> preferences.inputConf.set(configText)
          }
          File(context.filesDir, fileName).writeText(configText)

          if (mpvConfStorageLocation.isNotBlank()) {
            val tree = DocumentFile.fromTreeUri(context, mpvConfStorageLocation.toUri())
            if (tree != null) {
                val existing = tree.findFile(fileName)
                val confFile = existing ?: tree.createFile("text/plain", fileName)?.also { it.renameTo(fileName) }
                confFile?.uri?.let { uri ->
                    context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                      out.write(configText.toByteArray())
                      out.flush()
                    }
                }
            }
          }

          withContext(Dispatchers.Main) {
            hasUnsavedChanges = false
            Toast.makeText(context, context.getString(R.string.file_saved, fileName), Toast.LENGTH_SHORT).show()
            backStack.removeLastOrNull()
          }
        } catch (e: Exception) {
          withContext(Dispatchers.Main) {
            feedback.show(context.getString(R.string.failed_to_save, e.message.orEmpty()), errorIcon, isError = true)
          }
        }
      }
    }

// Leaving with edits asks first, from both the back gesture and the top-bar arrow.
var showDiscardDialog by remember { mutableStateOf(false) }
BackHandler(enabled = hasUnsavedChanges) { showDiscardDialog = true }
if (showDiscardDialog) {
  AlertDialog(
    onDismissRequest = { showDiscardDialog = false },
    title = { Text(stringResource(R.string.unsaved_changes)) },
    text = { Text(stringResource(R.string.config_discard_message, fileName)) },
    confirmButton = {
      TextButton(
        onClick = {
          showDiscardDialog = false
          backStack.removeLastOrNull()
        },
        shapes = ButtonDefaults.shapes(),
      ) {
        Text(stringResource(R.string.config_discard), color = MaterialTheme.colorScheme.error)
      }
    },
    dismissButton = {
      TextButton(onClick = { showDiscardDialog = false }, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(R.string.generic_cancel))
      }
    },
  )
}

PreferenceScreenScaffold(
  onBack = { if (hasUnsavedChanges) showDiscardDialog = true else backStack.removeLastOrNull() },
      large = false,
      title = {
        Column {
          Text(text = screenTitle)
          if (hasUnsavedChanges) {
            Text(
              text = stringResource(R.string.unsaved_changes),
              style = MaterialTheme.typography.labelSmallEmphasized,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      },
      actions = {
        if (hasUnsavedChanges) {
          val saveScale by animateFloatAsState(
            targetValue = 1.1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            label = "save_scale",
          )
          IconButton(
            onClick = { saveConfig() },
            modifier = Modifier.scale(saveScale).padding(end = MaterialTheme.spacing.smaller),
            shapes = IconButtonDefaults.shapes(),
          ) {
            Icon(
              ImageVector.vectorResource(R.drawable.ic_sym_check_fill),
              contentDescription = stringResource(R.string.save),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(IconSize.large),
            )
          }
        }
      },
    ) { padding ->
      val scrollState = rememberScrollState()
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .imePadding()
      ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(MaterialTheme.spacing.small),
            shape = MaterialTheme.shapes.extraLarge,
            color = preferenceCardColor(),
            border = BorderStroke(Stroke.thin,MaterialTheme.colorScheme.outlineVariant)
        ) {
            BasicTextField(
              state = textState,
              // Runs for user input only, so loading the file doesn't count as a change.
              inputTransformation = InputTransformation {
                if (!originalText.contentEquals(asCharSequence())) hasUnsavedChanges = true
              },
              scrollState = scrollState,
              modifier = Modifier
                .fillMaxSize()
                .padding(MaterialTheme.spacing.medium),
              textStyle = TextStyle(
                fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
              ),
              cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            )
        }
      }
    }
  }
}
