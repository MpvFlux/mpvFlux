package app.marlboroadvance.mpvex.ui.preferences

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AdvancedPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.components.SheetSmallButton
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.theme.orBlackInAmoled
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import java.io.File
import kotlin.io.path.createTempFile
import kotlin.io.path.deleteIfExists
import kotlin.io.path.outputStream
import kotlin.io.path.readLines
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data class ConfigEditorScreen(
  val configType: ConfigType
) : Screen {

  enum class ConfigType(val fileName: String) {
    MPV_CONF("mpv.conf"),
    INPUT_CONF("input.conf"),
  }

  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val navigator = rememberNavigator()
    val preferences = koinInject<AdvancedPreferences>()
    val scope = rememberCoroutineScope()
    // Errors use the app snackbar (themed) instead of a Toast.
    val feedback = rememberActionFeedbackState()

    val fileName = configType.fileName
    val initialValue = when (configType) {
      ConfigType.MPV_CONF -> preferences.mpvConf.get()
      ConfigType.INPUT_CONF -> preferences.inputConf.get()
    }

    // Not saveable, like the unsaved-changes flag below. The cursor starts at the top.
    val textState = remember { TextFieldState(initialValue, TextRange.Zero) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    val mpvConfStorageLocation by preferences.mpvConfStorageUri.collectAsState()

    LaunchedEffect(mpvConfStorageLocation) {
      if (mpvConfStorageLocation.isBlank()) return@LaunchedEffect
      withContext(Dispatchers.IO) {
        val tempFile = createTempFile()
        val _ = runCatching {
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
            feedback.show(context.getString(R.string.file_saved, fileName))
            navigator.close(this@ConfigEditorScreen)
          }
        } catch (e: Exception) {
          withContext(Dispatchers.Main) {
            feedback.show(context.getString(R.string.failed_to_save, e.message.orEmpty()), isError = true)
          }
        }
      }
    }

    // Leaving with edits asks first, from both the back gesture and the top-bar arrow.
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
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
              navigator.close(this@ConfigEditorScreen)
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
      onBack = { if (hasUnsavedChanges) showDiscardDialog = true else navigator.goBack() },
      large = false,
      title = {
        Column {
          Text(text = fileName)
          if (hasUnsavedChanges) {
            Text(
              text = stringResource(R.string.unsaved_changes),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      },
      actions = {
        if (hasUnsavedChanges) {
          SheetSmallButton(
            text = stringResource(R.string.save),
            icon = R.drawable.ic_sym_check_fill,
            onClick = { saveConfig() },
            colors = ButtonDefaults.buttonColors(),
            modifier = Modifier.padding(end = MaterialTheme.spacing.small),
          )
        }
      },
    ) { padding ->
      Surface(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .imePadding()
          .padding(horizontal = MaterialTheme.spacing.small)
          .padding(bottom = MaterialTheme.spacing.small),
        shape = MaterialTheme.shapes.largeIncreased,
        color = preferenceCardColor(),
      ) {
        ConfigTextEditor(
          state = textState,
          onUserEdit = { hasUnsavedChanges = true },
        )
      }
    }
  }
}

/** Code field with line numbers, muted comments and highlighted names. Always left to right. */
@Composable
private fun ConfigTextEditor(state: TextFieldState, onUserEdit: () -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val scrollState = rememberScrollState()
  val textStyle = TextStyle(
    fontSize = MaterialTheme.typography.bodyMedium.fontSize,
    lineHeight = MaterialTheme.typography.bodyMedium.lineHeight,
    fontFamily = FontFamily.Monospace,
    color = scheme.onSurface,
  )
  val numberStyle = textStyle.copy(color = scheme.outline)
  val gutterColor = scheme.surfaceContainerLow.orBlackInAmoled()
  val measurer = rememberTextMeasurer()
  var layout by remember { mutableStateOf<(() -> TextLayoutResult?)?>(null) }
  val verticalPadding = MaterialTheme.spacing.medium
  val gutterPadding = MaterialTheme.spacing.small

  val lineCount by remember { derivedStateOf { state.text.count { it == '\n' } + 1 } }
  val gutterWidth = with(LocalDensity.current) {
    remember(measurer, numberStyle) { measurer.measure("0", numberStyle).size.width }.toDp()
  } * lineCount.toString().length.coerceAtLeast(2) + gutterPadding * 2

  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(Modifier.fillMaxSize()) {
      Spacer(
        Modifier
          .width(gutterWidth)
          .fillMaxHeight()
          .background(gutterColor)
          .padding(vertical = verticalPadding)
          .clipToBounds()
          .drawBehind {
            val result = layout?.invoke() ?: return@drawBehind
            val text = result.layoutInput.text
            val scroll = scrollState.value.toFloat()
            var number = 1
            var start = 0
            // One number per line of the file; a wrapped line keeps its number on the first row.
            while (true) {
              val line = result.getLineForOffset(start)
              val y = result.getLineTop(line) - scroll
              if (y > size.height) break
              if (y > -numberStyle.lineHeight.toPx() * 2) {
                val label = measurer.measure(number.toString(), numberStyle)
                // Shares the baseline of its line, since the first line of a text is laid out taller.
                val top = result.getLineBaseline(line) - scroll - label.firstBaseline
                drawText(label, topLeft = Offset(size.width - gutterPadding.toPx() - label.size.width, top))
              }
              val next = text.indexOf('\n', start)
              if (next < 0) break
              start = next + 1
              number++
            }
          },
      )
      BasicTextField(
        state = state,
        // Runs for user input only, so loading the file doesn't count as a change.
        inputTransformation = InputTransformation {
          if (!originalText.contentEquals(asCharSequence())) onUserEdit()
        },
        outputTransformation = OutputTransformation {
          var start = 0
          while (start < length) {
            var end = start
            while (end < length && charAt(end) != '\n') end++
            var first = start
            while (first < end && charAt(first).isWhitespace()) first++
            if (first < end) {
              if (charAt(first) == '#') {
                addStyle(SpanStyle(color = scheme.outline), first, end)
              } else {
                // The option name in mpv.conf, the key in input.conf.
                var nameEnd = first
                while (nameEnd < end && charAt(nameEnd) != '=' && !charAt(nameEnd).isWhitespace()) nameEnd++
                if (nameEnd > first) addStyle(SpanStyle(color = scheme.primary), first, nameEnd)
              }
            }
            start = end + 1
          }
        },
        onTextLayout = { layout = it },
        scrollState = scrollState,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .padding(horizontal = MaterialTheme.spacing.small, vertical = verticalPadding),
        textStyle = textStyle,
        cursorBrush = SolidColor(scheme.primary),
      )
    }
  }
}
