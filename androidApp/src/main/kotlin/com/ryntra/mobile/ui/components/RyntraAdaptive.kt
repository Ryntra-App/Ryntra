package com.ryntra.mobile.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton as MaterialFilledTonalButton
import androidx.compose.material3.OutlinedButton as MaterialOutlinedButton
import androidx.compose.material3.OutlinedTextField as MaterialOutlinedTextField
import androidx.compose.material3.TextField as MaterialTextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.CircularProgressIndicator as MaterialCircularProgressIndicator
import androidx.compose.material3.AlertDialog as MaterialAlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton as MaterialExtendedFloatingActionButton
import androidx.compose.material3.FilterChip as MaterialFilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.SuggestionChip as MaterialSuggestionChip
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ryntra.mobile.ui.theme.RyntraDesign

/*
 * Screens call these instead of the Material components of the same name. In the platform
 * style each one is the Material component untouched; in the Ryntra style each draws the
 * Apple-flavoured equivalent, so no screen needs to branch on the theme itself.
 */

/** Press feedback shared by the Ryntra controls: a dip in opacity, never a ripple. */
@Composable
private fun pressedAlpha(interactionSource: MutableInteractionSource, enabled: Boolean): Float {
    val isPressed by interactionSource.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        targetValue = when {
            !enabled -> 0.38f
            isPressed -> 0.55f
            else -> 1f
        },
        animationSpec = tween(RyntraDesign.motion.duration(90)),
        label = "Pressed alpha",
    )
    return alpha
}

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = Color.Unspecified,
    content: @Composable RowScope.() -> Unit,
) {
    if (RyntraDesign.isPlatformNative) {
        val colors = if (contentColor == Color.Unspecified) {
            ButtonDefaults.textButtonColors()
        } else {
            ButtonDefaults.textButtonColors(contentColor = contentColor)
        }
        MaterialTextButton(onClick = onClick, modifier = modifier, enabled = enabled, colors = colors, content = content)
        return
    }
    val interactionSource = remember { MutableInteractionSource() }
    val alpha = pressedAlpha(interactionSource, enabled)
    CompositionLocalProvider(
        LocalContentColor provides if (contentColor == Color.Unspecified) RyntraDesign.colors.accent else contentColor,
        LocalTextStyle provides RyntraDesign.body.copy(fontWeight = FontWeight.SemiBold),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = modifier
                .heightIn(min = 44.dp)
                .graphicsLayer { this.alpha = alpha }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = 12.dp),
            content = content,
        )
    }
}

@Composable
fun CircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    strokeWidth: Dp = 2.dp,
) {
    if (RyntraDesign.isPlatformNative) {
        if (color == Color.Unspecified) {
            MaterialCircularProgressIndicator(modifier = modifier, strokeWidth = strokeWidth)
        } else {
            MaterialCircularProgressIndicator(modifier = modifier, color = color, strokeWidth = strokeWidth)
        }
        return
    }
    RyntraProgressIndicator(
        color = if (color == Color.Unspecified) RyntraDesign.colors.labelSecondary else color,
        modifier = modifier,
    )
}

@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    if (RyntraDesign.isPlatformNative) {
        MaterialFilterChip(
            selected = selected,
            onClick = onClick,
            label = label,
            modifier = modifier,
            enabled = enabled,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
        )
        return
    }
    val colors = RyntraDesign.colors
    val interactionSource = remember { MutableInteractionSource() }
    val alpha = pressedAlpha(interactionSource, enabled)
    val shape = RoundedCornerShape(50)
    CompositionLocalProvider(
        LocalContentColor provides if (selected) colors.accent else colors.labelPrimary,
        LocalTextStyle provides RyntraDesign.body.copy(fontWeight = FontWeight.Medium),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = modifier
                .heightIn(min = 36.dp)
                .graphicsLayer { this.alpha = alpha }
                .background(if (selected) colors.accent.copy(alpha = 0.18f) else colors.surfaceRaised, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = 14.dp),
        ) {
            leadingIcon?.invoke()
            label()
            trailingIcon?.invoke()
        }
    }
}

/** A read-only tag. Material's version is a button; Ryntra's is plain text in a capsule. */
@Composable
fun SuggestionChip(
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (RyntraDesign.isPlatformNative) {
        MaterialSuggestionChip(onClick = onClick, label = label, modifier = modifier)
        return
    }
    val colors = RyntraDesign.colors
    CompositionLocalProvider(
        LocalContentColor provides colors.labelSecondary,
        LocalTextStyle provides RyntraDesign.caption.copy(fontWeight = FontWeight.SemiBold),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .heightIn(min = 28.dp)
                .background(colors.surfaceRaised, RoundedCornerShape(50))
                .padding(horizontal = 12.dp),
        ) {
            label()
        }
    }
}

/**
 * Ryntra's alert follows the iOS layout: a narrow centred card, title over message, and a
 * hairline-separated button row along the bottom instead of right-aligned text buttons.
 */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    if (RyntraDesign.isPlatformNative) {
        MaterialAlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            modifier = modifier,
            dismissButton = dismissButton,
            title = title,
            text = text,
        )
        return
    }
    val colors = RyntraDesign.colors
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = modifier
                .padding(horizontal = 40.dp)
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .ryntraGlass(RoundedCornerShape(22.dp), fillAlpha = 0.9f),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 18.dp),
            ) {
                if (title != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides colors.labelPrimary,
                        LocalTextStyle provides RyntraDesign.body.copy(
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        ),
                        content = title,
                    )
                }
                if (text != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides colors.labelSecondary,
                        LocalTextStyle provides RyntraDesign.sectionLabel.copy(
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center,
                        ),
                        content = text,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.separator))
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                if (dismissButton != null) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { dismissButton() }
                    Box(Modifier.width(0.5.dp).fillMaxHeight().background(colors.separator))
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { confirmButton() }
            }
        }
    }
}

/** Ryntra's create button: an accent capsule that folds down to its icon once the list scrolls. */
@Composable
fun ExtendedFloatingActionButton(
    text: @Composable () -> Unit,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
) {
    if (RyntraDesign.isPlatformNative) {
        MaterialExtendedFloatingActionButton(
            text = text,
            icon = icon,
            onClick = onClick,
            expanded = expanded,
            modifier = modifier,
        )
        return
    }
    val colors = RyntraDesign.colors
    val interactionSource = remember { MutableInteractionSource() }
    val alpha = pressedAlpha(interactionSource, enabled = true)
    CompositionLocalProvider(
        LocalContentColor provides Color.Black,
        LocalTextStyle provides RyntraDesign.body.copy(fontWeight = FontWeight.SemiBold),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = modifier
                .graphicsLayer { this.alpha = alpha }
                .background(colors.accent, RoundedCornerShape(50))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .animateContentSize()
                .heightIn(min = 52.dp)
                .padding(horizontal = if (expanded) 18.dp else 15.dp),
        ) {
            icon()
            if (expanded) text()
        }
    }
}

private val RyntraButtonShape = RoundedCornerShape(14.dp)

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    if (RyntraDesign.isPlatformNative) {
        MaterialButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
    } else {
        MaterialButton(onClick = onClick, modifier = modifier, enabled = enabled, shape = RyntraButtonShape, content = content)
    }
}

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    content: @Composable RowScope.() -> Unit,
) {
    if (RyntraDesign.isPlatformNative) {
        MaterialFilledTonalButton(onClick = onClick, modifier = modifier, enabled = enabled, colors = colors, content = content)
    } else {
        MaterialFilledTonalButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = RyntraButtonShape,
            colors = colors,
            content = content,
        )
    }
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    content: @Composable RowScope.() -> Unit,
) {
    if (RyntraDesign.isPlatformNative) {
        MaterialOutlinedButton(onClick = onClick, modifier = modifier, enabled = enabled, colors = colors, content = content)
    } else {
        MaterialOutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = RyntraButtonShape,
            colors = colors,
            content = content,
        )
    }
}

/**
 * Material's outlined field in the platform style. Ryntra's is a filled, borderless field
 * on a raised surface, the way iOS draws text inputs inside grouped forms.
 */
@Composable
fun OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
) {
    if (RyntraDesign.isPlatformNative) {
        MaterialOutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            label = label,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            prefix = prefix,
            supportingText = supportingText,
            isError = isError,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
        )
        return
    }
    val colors = RyntraDesign.colors
    MaterialTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        prefix = prefix,
        supportingText = supportingText,
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        shape = RoundedCornerShape(12.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceRaised,
            unfocusedContainerColor = colors.surfaceRaised,
            disabledContainerColor = colors.surfaceRaised,
            errorContainerColor = colors.surfaceRaised,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = colors.destructive,
            cursorColor = colors.accent,
            focusedLabelColor = colors.accent,
            focusedLeadingIconColor = colors.accent,
            unfocusedLeadingIconColor = colors.labelSecondary,
        ),
    )
}
