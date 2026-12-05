package com.ryntra.mobile.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ryntra.mobile.ui.theme.RyntraDesign

/**
 * The Ryntra style's UISegmentedControl: a capsule track in the system fill with one raised
 * thumb that slides to the chosen segment. With [segmentWidth] set, segments keep that
 * width and the track scrolls sideways instead of squeezing labels.
 */
@Composable
internal fun <T> RyntraSegmentedControl(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: ((T) -> ImageVector)? = null,
    segmentWidth: Dp? = null,
) {
    val colors = RyntraDesign.colors
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val width = segmentWidth ?: ((maxWidth - TrackPadding * 2) / options.size.coerceAtLeast(1))
        val thumbOffset by animateDpAsState(
            targetValue = width * selectedIndex,
            animationSpec = RyntraDesign.spatialSpec(),
            label = "Segment thumb",
        )
        Box(
            modifier = Modifier
                .then(if (segmentWidth != null) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                .clip(CircleShape)
                .background(colors.fill)
                .padding(TrackPadding),
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(width = width, height = SegmentHeight)
                    .shadow(elevation = if (colors.isDark) 0.dp else 2.dp, shape = CircleShape)
                    .background(if (colors.isDark) ThumbDark else Color.White, CircleShape),
            )
            Row {
                options.forEach { option ->
                    val isSelected = option == selected
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .width(width)
                            .height(SegmentHeight)
                            .clip(CircleShape)
                            .clickable(indication = null, interactionSource = null, role = Role.Tab) { onSelect(option) }
                            .semantics { this.selected = isSelected }
                            .padding(horizontal = 6.dp),
                    ) {
                        icon?.let { optionIcon ->
                            RyntraIcon(
                                icon = optionIcon(option),
                                contentDescription = null,
                                tint = colors.labelPrimary,
                                modifier = Modifier.padding(end = 5.dp).size(15.dp),
                            )
                        }
                        BasicText(
                            text = label(option),
                            style = RyntraDesign.sectionLabel.copy(
                                color = colors.labelPrimary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private val TrackPadding = 2.dp
private val SegmentHeight = 32.dp

// The selected segment in dark mode, raised over the fill; a step below UIKit's
// systemGray3 to match the darker cells.
private val ThumbDark = Color(0xFF48484C)
