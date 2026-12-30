package app.marlboroadvance.mpvex.ui.preferences

import androidx.annotation.StringRes
import app.marlboroadvance.mpvex.R
import kotlinx.serialization.Serializable

/** A corner of the player whose buttons can be chosen. */
@Serializable
enum class ControlRegion(@StringRes val title: Int, @StringRes val editTitle: Int) {
    TOP_RIGHT(R.string.pref_layout_top_right_controls, R.string.edit_region_top_right),
    BOTTOM_RIGHT(R.string.pref_layout_bottom_right_controls, R.string.edit_region_bottom_right),
    BOTTOM_LEFT(R.string.pref_layout_bottom_left_controls, R.string.edit_region_bottom_left),
    PORTRAIT_BOTTOM(R.string.pref_layout_portrait_bottom_controls, R.string.edit_region_portrait_bottom),
}
