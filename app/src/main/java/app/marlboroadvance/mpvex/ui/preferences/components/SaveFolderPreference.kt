package app.marlboroadvance.mpvex.ui.preferences.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetSmallButton
import app.marlboroadvance.mpvex.ui.preferences.PreferenceItem

/** Folder that files are saved to. [folder] is its readable name, null until one is chosen. */
@Composable
fun SaveFolderPreference(
    folder: String?,
    noFolder: String,
    onPick: () -> Unit,
) {
    PreferenceItem(
        title = stringResource(R.string.pref_save_folder_title),
        summary = folder ?: noFolder,
        icon = R.drawable.ic_sym_folder_fill,
        onClick = onPick,
        trailingContent = {
            SheetSmallButton(
                text = stringResource(if (folder == null) R.string.pref_folder_choose else R.string.pref_folder_change),
                onClick = onPick,
            )
        },
    )
}
