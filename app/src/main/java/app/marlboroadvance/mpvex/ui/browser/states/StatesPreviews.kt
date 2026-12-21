package app.marlboroadvance.mpvex.ui.browser.states

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.tooling.preview.Preview
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.PreviewTheme

// Each state is previewed in light and dark; strings are placeholder text for layout only.

private val folderIcon: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.ic_sym_folder_fill)

@Composable
private fun EmptyStatePreview() = PreviewTheme {
  EmptyState(
    icon = folderIcon,
    title = "No videos found",
    message = "Videos on this device will show up here.",
  )
}

@Preview(name = "Empty · light", showBackground = true)
@Composable
private fun EmptyStateLightPreview() = EmptyStatePreview()

@Preview(name = "Empty · dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EmptyStateDarkPreview() = EmptyStatePreview()

@Composable
private fun LoadingStatePreview() = PreviewTheme { LoadingState(title = "Scanning for videos", message = "Looking through your device") }

@Preview(name = "Loading · light", showBackground = true)
@Composable
private fun LoadingStateLightPreview() = LoadingStatePreview()

@Preview(name = "Loading · dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LoadingStateDarkPreview() = LoadingStatePreview()

@Composable
private fun ErrorStatePreview() = PreviewTheme {
  ErrorState(title = "Couldn't load videos", message = "Something went wrong while reading your storage.", onRetry = {})
}

@Preview(name = "Error · light", showBackground = true)
@Composable
private fun ErrorStateLightPreview() = ErrorStatePreview()

@Preview(name = "Error · dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ErrorStateDarkPreview() = ErrorStatePreview()

@Composable
private fun NoSearchResultsPreview() = PreviewTheme { NoSearchResultsState(query = "holiday", onClearSearch = {}) }

@Preview(name = "No results · light", showBackground = true)
@Composable
private fun NoSearchResultsLightPreview() = NoSearchResultsPreview()

@Preview(name = "No results · dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NoSearchResultsDarkPreview() = NoSearchResultsPreview()
