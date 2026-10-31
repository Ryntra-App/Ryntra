package com.ryntra.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu as MaterialDropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet as MaterialModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.ryntra.mobile.ui.theme.RyntraDesign

/**
 * Frosted-glass surface: a translucent tinted fill with a bright rim that is strongest at
 * the top-left, the way a lit pane of glass catches light. It cannot blur what is behind it
 * (a dialog or sheet lives in its own window), so the fill stays translucent enough for the
 * scrim and the screen underneath to read through.
 */
@Composable
fun Modifier.ryntraGlass(shape: Shape, fillAlpha: Float = 0.82f): Modifier {
    val tint = RyntraDesign.colors.sheet
    return clip(shape)
        .background(
            Brush.verticalGradient(listOf(tint.copy(alpha = fillAlpha), tint.copy(alpha = fillAlpha - 0.10f))),
            shape,
        )
        .border(ryntraGlassRim(), shape)
}

// In dark mode the rim is light catching the edge; in light mode a white rim vanishes,
// so the edge is a faint shadow line instead.
@Composable
fun ryntraGlassRim(): BorderStroke {
    val rim = if (RyntraDesign.colors.isDark) Color.White else Color.Black
    val strength = if (RyntraDesign.colors.isDark) 1f else 0.35f
    return BorderStroke(
        width = 0.75.dp,
        brush = Brush.linearGradient(
            listOf(
                rim.copy(alpha = 0.34f * strength),
                rim.copy(alpha = 0.06f * strength),
                rim.copy(alpha = 0.16f * strength),
            ),
        ),
    )
}

/** Material's sheet in the platform style; a glass sheet with an iOS grabber in Ryntra's. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (RyntraDesign.isPlatformNative) {
        val resolvedContentColor = if (contentColor == Color.Unspecified) {
            androidx.compose.material3.contentColorFor(containerColor)
        } else {
            contentColor
        }
        MaterialModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            containerColor = containerColor,
            contentColor = resolvedContentColor,
            content = content,
        )
        return
    }
    val colors = RyntraDesign.colors
    MaterialModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        containerColor = colors.sheet.copy(alpha = 0.97f),
        contentColor = colors.labelPrimary,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 5.dp)
                    .background(colors.labelSecondary.copy(alpha = 0.4f), CircleShape),
            )
        },
        content = content,
    )
}

/** A menu that floats as a small glass card rather than a Material elevated sheet. */
@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (RyntraDesign.isPlatformNative) {
        MaterialDropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            content = content,
        )
        return
    }
    MaterialDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        containerColor = RyntraDesign.colors.sheet.copy(alpha = 0.97f),
        tonalElevation = 0.dp,
        shadowElevation = 18.dp,
        border = ryntraGlassRim(),
        content = content,
    )
}
