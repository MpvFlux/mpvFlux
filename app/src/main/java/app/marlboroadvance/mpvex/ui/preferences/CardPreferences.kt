package app.marlboroadvance.mpvex.ui.preferences

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.LocalAmoledMode
import app.marlboroadvance.mpvex.ui.theme.LocalBadgeShape
import app.marlboroadvance.mpvex.ui.theme.SettingsAccent
import app.marlboroadvance.mpvex.ui.theme.orBlackInAmoled
import app.marlboroadvance.mpvex.ui.theme.settingsAccentColors
import app.marlboroadvance.mpvex.ui.theme.spacing

/**
 * Icon badge of a row on the settings home, or of a row that stands for a thing (a folder, a cache): the category's [accent] colors on the user's badge shape.
 * [emphasized] switches to the solid pair, for a badge that needs attention.
 */
@Composable
fun PreferenceIcon(
    imageVector: ImageVector,
    accent: SettingsAccent,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    emphasized: Boolean = false,
) {
    val colors = settingsAccentColors(accent, emphasized)
    Box(
        modifier = modifier
            .size(ComponentSize.container)
            .background(colors.container, LocalBadgeShape.current),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = colors.onContainer,
            modifier = Modifier.size(IconSize.medium),
        )
    }
}

/** Start inset of section headers and notes: the left edge of the row content (card margin + row padding). */
val PreferenceHeaderStartInset = 28.dp

/** Union of one rounded rectangle per tile, so background and ripple clip follow the tiles. */
private class SegmentedTilesShape(
    private val tiles: List<IntRect>,
    private val outerRadius: Float,
    private val innerRadius: Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        tiles.forEachIndexed { index, rect ->
            val top = if (index == 0) outerRadius else innerRadius
            val bottom = if (index == tiles.lastIndex) outerRadius else innerRadius
            path.addRoundRect(
                RoundRect(
                    left = rect.left.toFloat(),
                    top = rect.top.toFloat(),
                    right = rect.right.toFloat(),
                    bottom = rect.bottom.toFloat(),
                    topLeftCornerRadius = CornerRadius(top),
                    topRightCornerRadius = CornerRadius(top),
                    bottomRightCornerRadius = CornerRadius(bottom),
                    bottomLeftCornerRadius = CornerRadius(bottom),
                ),
            )
        }
        return Outline.Generic(path)
    }
}

/** Plain holder for the last reported tile bounds, so the layout pass never reads state. */
private class TileBoundsHolder {
    var last: List<IntRect> = emptyList()
}

/**
 * Fill color for settings cards: pure black in AMOLED mode (see [LocalAmoledMode]), the
 * given tonal [color] otherwise. Cards outside [PreferenceCard] use this so they follow the same
 * AMOLED rule as the tiles.
 */
@Composable
fun preferenceCardColor(color: Color = MaterialTheme.colorScheme.surfaceContainerHigh): Color {
    return color.orBlackInAmoled()
}

/**
 * Section container: every direct child becomes its own rounded `surfaceContainerHigh` tile, inset
 * from the screen edges. Outer corners (`shapes.largeIncreased`) are large, corners between tiles
 * (`shapes.extraSmall`) are small. Rows are
 * clipped to the tiles so ripples follow the corners. In AMOLED mode (see [LocalAmoledMode])
 * the tiles are pure black, with no outline.
 *
 * The tile bounds are measured in the layout pass and read only in the graphics layer, so a
 * change in the rows never triggers a recomposition and the corners are right on the first frame.
 */
@Composable
fun PreferenceCard(
    modifier: Modifier = Modifier,
    horizontalMargin: Dp = MaterialTheme.spacing.small,
    content: @Composable () -> Unit,
) {
    val fillColor = preferenceCardColor()
    val tileGap = ListItemDefaults.SegmentedGap
    val outerShape = MaterialTheme.shapes.largeIncreased
    val innerShape = MaterialTheme.shapes.extraSmall
    val density = LocalDensity.current
    val outerRadius = outerShape.topStart.toPx(Size.Zero, density)
    val innerRadius = innerShape.topStart.toPx(Size.Zero, density)
    val boundsState = remember { mutableStateOf<List<IntRect>>(emptyList()) }
    val holder = remember { TileBoundsHolder() }
    val measurePolicy = remember(tileGap) {
        object : MeasurePolicy {
            override fun MeasureScope.measure(
                measurables: List<Measurable>,
                constraints: Constraints,
            ): MeasureResult {
                val width = constraints.maxWidth
                val childConstraints = Constraints(
                    minWidth = width,
                    maxWidth = width,
                    minHeight = 0,
                    maxHeight = constraints.maxHeight,
                )
                // Zero-height children (for example a dialog emitted inside the card) get no tile.
                val placeables = measurables.map { it.measure(childConstraints) }.filter { it.height > 0 }
                val gap = tileGap.roundToPx()
                val rects = ArrayList<IntRect>(placeables.size)
                var y = 0
                placeables.forEach { placeable ->
                    rects.add(IntRect(0, y, width, y + placeable.height))
                    y += placeable.height + gap
                }
                val totalHeight = if (placeables.isEmpty()) 0 else y - gap
                return layout(width, totalHeight.coerceIn(constraints.minHeight, constraints.maxHeight)) {
                    placeables.forEachIndexed { index, placeable -> placeable.place(0, rects[index].top) }
                    // Write only; the layer block reads it. Compare against a plain holder so the
                    // layout pass never reads (and re-triggers on) the state.
                    if (holder.last != rects) {
                        holder.last = rects
                        boundsState.value = rects
                    }
                }
            }

            override fun IntrinsicMeasureScope.minIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int,
            ): Int = measurables.maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0

            override fun IntrinsicMeasureScope.maxIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int,
            ): Int = measurables.maxOfOrNull { it.maxIntrinsicWidth(height) } ?: 0

            override fun IntrinsicMeasureScope.minIntrinsicHeight(
                measurables: List<IntrinsicMeasurable>,
                width: Int,
            ): Int = stackedHeight(measurables.map { it.minIntrinsicHeight(width) })

            override fun IntrinsicMeasureScope.maxIntrinsicHeight(
                measurables: List<IntrinsicMeasurable>,
                width: Int,
            ): Int = stackedHeight(measurables.map { it.maxIntrinsicHeight(width) })

            private fun IntrinsicMeasureScope.stackedHeight(heights: List<Int>): Int {
                val visible = heights.filter { it > 0 }
                return if (visible.isEmpty()) 0 else visible.sum() + (visible.size - 1) * tileGap.roundToPx()
            }
        }
    }

    Layout(
        content = content,
        measurePolicy = measurePolicy,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMargin)
            .graphicsLayer {
                val tiles = boundsState.value
                shape = if (tiles.isEmpty()) {
                    outerShape
                } else {
                    SegmentedTilesShape(
                        tiles = tiles,
                        outerRadius = outerRadius,
                        innerRadius = innerRadius,
                    )
                }
                clip = true
            }
            .background(fillColor),
    )
}

/**
 * Title slot style shared by every preference row, so call sites can pass a plain `Text`.
 * An explicit `style` on the Text still wins.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PreferenceTitle(content: @Composable () -> Unit) {
    ProvideTextStyle(MaterialTheme.typography.bodyLarge, content)
}

/** Summary slot style of every preference row. */
internal fun preferenceSummary(content: (@Composable () -> Unit)?): (@Composable () -> Unit)? {
    if (content == null) return null
    return { ProvideTextStyle(MaterialTheme.typography.bodyMedium, content) }
}

/**
 * Shapes of a settings row. [PreferenceCard] already rounds the outer corners of the first and
 * last tile, so every row takes the middle-of-a-list shape: small corners at rest, rounding
 * further while pressed. A checked switch row keeps its resting shape.
 */
@Composable
internal fun preferenceRowShapes(): ListItemShapes {
    val shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3)
    return shapes.copy(selectedShape = shapes.shape)
}

/** Colors of a settings row: see-through, since the card paints the tile. */
@Composable
internal fun preferenceRowColors(): ListItemColors {
    val scheme = MaterialTheme.colorScheme
    return ListItemDefaults.segmentedColors(
        containerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        // A checked switch row looks like any other row; the switch shows the state.
        selectedContainerColor = Color.Transparent,
        selectedContentColor = scheme.onSurface,
        selectedLeadingContentColor = scheme.onSurfaceVariant,
        selectedTrailingContentColor = scheme.onSurfaceVariant,
        selectedSupportingContentColor = scheme.onSurfaceVariant,
    )
}

/**
 * Preference row built on the same M3 [SegmentedListItem] as the switch and dropdown rows, so
 * every row shares one geometry. The summary is styled by [preferenceSummary].
 */
@Composable
fun Preference(
    title: @Composable () -> Unit,
    summary: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = preferenceRowShapes(),
        enabled = enabled,
        leadingContent = icon,
        trailingContent = trailingContent,
        supportingContent = preferenceSummary(summary),
        verticalAlignment = Alignment.CenterVertically,
        colors = if (selected) {
            ListItemDefaults.segmentedColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                leadingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                supportingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                trailingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        } else {
            preferenceRowColors()
        },
        modifier = modifier.semantics { if (selected) this.selected = true },
    ) {
        PreferenceTitle(title)
    }
}

/** Plain leading icon of a row on a settings sub page. */
@Composable
fun PreferenceRowIcon(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        imageVector = ImageVector.vectorResource(icon),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(IconSize.medium),
    )
}

/** What the end of a [PreferenceItem] shows. */
enum class PreferenceTrailing(@DrawableRes val icon: Int) {
    /** Opens another settings page. */
    Page(R.drawable.ic_sym_chevron_right),

    /** Opens the browser. */
    Browser(R.drawable.ic_sym_open_in_new),
}

/**
 * Settings row that does something when tapped. [icon] is the plain icon of a sub page; the home
 * page passes its badge as [leading] instead. [destructive] draws the row in the error color.
 */
@Composable
fun PreferenceItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    @DrawableRes icon: Int? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: PreferenceTrailing? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    destructive: Boolean = false,
    singleLineSummary: Boolean = false,
    titleStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    val accent = if (destructive && enabled) MaterialTheme.colorScheme.error else Color.Unspecified
    Preference(
        title = { Text(text = title, style = titleStyle, color = accent) },
        summary = summary?.let {
            {
                Text(
                    text = it,
                    maxLines = if (singleLineSummary) 1 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        icon = leading ?: icon?.let { { PreferenceRowIcon(it, tint = accent.takeOrElse { LocalContentColor.current }) } },
        enabled = enabled,
        onClick = onClick,
        modifier = modifier,
        selected = selected,
        trailingContent = trailingContent ?: trailing?.let { { PreferenceRowIcon(it.icon) } },
    )
}

/** Section header, for lists that can't use a [PreferenceSection]. */
@Composable
fun PreferenceSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(
                start = PreferenceHeaderStartInset,
                end = PreferenceHeaderStartInset,
                top = SectionGap,
                bottom = MaterialTheme.spacing.smaller,
            )
            .semantics { heading() },
    )
}

/** Room above a section title. */
private val SectionGap = 20.dp

/** Width from which a section shows its title in a left column instead of above the cards. */
private val SectionSideLabelBreakpoint = ComponentSize.sideLabelBreakpoint

/** Width of the left title column of a [PreferenceSection] on wide windows. */
private val SectionSideLabelWidth = ComponentSize.sectionLabelWidth

/**
 * A titled group of [PreferenceCard]s. On narrow windows the title sits above the cards
 * ([PreferenceSectionHeader]). From [SectionSideLabelBreakpoint] up it moves to a column on the
 * left, with the cards on the right. The width is that of the pane the section is in, so it also
 * works in the two-pane settings layout.
 */
@Composable
fun PreferenceSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    // The width is only known while measuring, so the title is placed there. The content is
    // composed once, in one place, whichever side the title is on.
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.smaller)) { content() }
        },
    ) { (titleMeasurable, contentMeasurable), constraints ->
        val width = constraints.maxWidth
        val isWide = width >= SectionSideLabelBreakpoint.roundToPx()
        val gap = spacing.medium.roundToPx()
        val titleX = PreferenceHeaderStartInset.roundToPx()
        val contentX = if (isWide) SectionSideLabelWidth.roundToPx() else 0
        val titleWidth = ((if (isWide) contentX else width - titleX) - titleX).coerceAtLeast(0)
        val contentWidth = (width - contentX).coerceAtLeast(0)

        val titlePlaceable = titleMeasurable.measure(Constraints(maxWidth = titleWidth))
        val contentPlaceable = contentMeasurable.measure(Constraints.fixedWidth(contentWidth))
        // Wide: the cards start one gap down and the title one more, level with the first row.
        val titleY = if (isWide) gap * 2 else SectionGap.roundToPx()
        val titleBottom = titleY + titlePlaceable.height
        val contentY = if (isWide) gap else titleBottom + spacing.smaller.roundToPx()

        layout(width, maxOf(titleBottom, contentY + contentPlaceable.height)) {
            titlePlaceable.placeRelative(titleX, titleY)
            contentPlaceable.placeRelative(contentX, contentY)
        }
    }
}

/**
 * Background color shared by preference screens: the theme surface, same as the library.
 * Pure black comes from the AMOLED option (which sets surface to black), so Settings no
 * longer jumps to black when the user picked the tinted dark theme.
 */
@Composable
fun rememberPreferenceBackgroundColor(): Color = MaterialTheme.colorScheme.surface

/**
 * Shared Material 3 top app bar for preference screens.
 *
 * The bar is opaque at rest ([containerColor] defaults to the screen background) so the
 * scrolling list cannot ghost through it during the scrolled-color crossfade — the root
 * cause of the top-bar flicker. [scrolledContainerColor] keeps the elevation cue on scroll.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreferenceTopBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    containerColor: Color = rememberPreferenceBackgroundColor(),
    scrolledContainerColor: Color = MaterialTheme.colorScheme.surfaceContainer.orBlackInAmoled(),
    actions: @Composable RowScope.() -> Unit = {},
    large: Boolean = false,
) {
    val colors = TopAppBarDefaults.topAppBarColors(
        containerColor = containerColor,
        scrolledContainerColor = scrolledContainerColor,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
    )
    // Flexible collapsing bars: large for the main settings screen, medium for the sub-screens.
    if (large) {
        LargeFlexibleTopAppBar(
            title = title,
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
            colors = colors,
        )
    } else {
        MediumFlexibleTopAppBar(
            title = title,
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
            colors = colors,
        )
    }
}

/**
 * Shared screen shell for every settings screen: theme-surface background, collapsing
 * [PreferenceTopBar] with a back button, and the nested-scroll wiring. [content] gets the
 * scaffold insets; pass them to [preferenceListContentPadding] for the usual list padding.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreferenceScreenScaffold(
    title: @Composable () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    PreferenceScreenScaffold(
        topBar = { scrollBehavior ->
            PreferenceTopBar(
                title = title,
                navigationIcon = {
                    IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ic_sym_arrow_back),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                actions = actions,
                large = large,
            )
        },
        modifier = modifier,
        content = content,
    )
}

/**
 * Same shell as above for screens that bring their own top bar (for example one with a selection
 * mode). The scroll behavior is handed to [topBar].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreferenceScreenScaffold(
    topBar: @Composable (TopAppBarScrollBehavior) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = rememberPreferenceBackgroundColor(),
        topBar = { topBar(scrollBehavior) },
        content = content,
    )
}

/** Content padding for a settings list: the scaffold insets on every side, plus a large gap at the bottom. */
@Composable
fun preferenceListContentPadding(scaffoldPadding: PaddingValues): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(
        start = scaffoldPadding.calculateStartPadding(layoutDirection),
        top = scaffoldPadding.calculateTopPadding(),
        end = scaffoldPadding.calculateEndPadding(layoutDirection),
        bottom = scaffoldPadding.calculateBottomPadding() + MaterialTheme.spacing.large,
    )
}
