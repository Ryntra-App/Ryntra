package com.ryntra.mobile.ui.components

import com.ryntra.mobile.R
import com.ryntra.mobile.strings.stringResource
import com.composables.icons.lucide.X
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.ryntra.mobile.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.ryntra.mobile.ui.components.OutlinedButton
import com.ryntra.mobile.ui.components.OutlinedTextField
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.ryntra.mobile.ui.theme.RyntraDesign
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.contentDescription

@Composable
fun RyntraSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
) {
    val keyboardActions = onSearch?.let { KeyboardActions(onSearch = { it() }) } ?: KeyboardActions.Default
    if (RyntraDesign.isPlatformNative) {
        PlatformSearchField(value, onValueChange, placeholder, leadingIcon, keyboardActions, modifier)
        return
    }
    RyntraTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        leadingIconDescription = null,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = keyboardActions,
        modifier = modifier,
    )
}

/**
 * Material 3's search field: a filled, fully rounded bar rather than an outlined form field,
 * so a search reads as a search and not as one more input in a form. It clears with one tap.
 */
@Composable
private fun PlatformSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    keyboardActions: KeyboardActions,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    TextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(leadingIcon, contentDescription = null) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Lucide.X, contentDescription = stringResource(R.string.common_clear_search))
                }
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = keyboardActions,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainerHigh,
            unfocusedContainerColor = colors.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            focusedLeadingIconColor = colors.onSurfaceVariant,
            unfocusedLeadingIconColor = colors.onSurfaceVariant,
        ),
        modifier = modifier.heightIn(min = 56.dp),
    )
}

@Composable
fun RyntraTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    leadingIconDescription: String?,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    if (RyntraDesign.isPlatformNative) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            isError = isError,
            label = label?.let { fieldLabel -> { Text(fieldLabel) } },
            // Material floats the label to the top of the field and then shows the
            // placeholder inside it, so the same text in both would read twice.
            placeholder = if (placeholder == label) {
                null
            } else {
                { Text(placeholder, maxLines = if (singleLine) 1 else minLines) }
            },
            // Multi-line fields keep icons top-aligned; Material centers leadingIcon by default.
            leadingIcon = if (singleLine) {
                {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = leadingIconDescription,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                null
            },
            prefix = if (!singleLine) {
                {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = leadingIconDescription,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 8.dp, top = 2.dp)
                            .size(20.dp),
                    )
                }
            } else {
                null
            },
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = modifier,
        )
        return
    }
    // An iOS field: a borderless rounded fill with a grey glyph. iOS shows no focus ring,
    // only the caret, so the edge appears for an error alone.
    val colors = RyntraDesign.colors
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        textStyle = RyntraDesign.body.merge(TextStyle(color = colors.labelPrimary)),
        cursorBrush = SolidColor(colors.accent),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        decorationBox = { innerTextField ->
            Row(
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (singleLine) 44.dp else 96.dp)
                    .alpha(if (enabled) 1f else 0.5f)
                    .background(colors.fill, shape)
                    .then(if (isError) Modifier.border(1.dp, colors.destructive, shape) else Modifier)
                    .padding(horizontal = 12.dp, vertical = if (singleLine) 0.dp else 11.dp),
            ) {
                RyntraIcon(
                    icon = leadingIcon,
                    contentDescription = leadingIconDescription,
                    tint = colors.labelSecondary,
                    modifier = Modifier
                        .padding(top = if (singleLine) 0.dp else 2.dp)
                        .size(18.dp),
                )
                Box(
                    contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                ) {
                    if (value.isEmpty()) {
                        BasicText(
                            text = placeholder,
                            style = RyntraDesign.body.copy(color = colors.labelSecondary),
                            maxLines = if (singleLine) 1 else minLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
fun RyntraPrimaryButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
) {
    if (RyntraDesign.isPlatformNative) {
        Button(
            onClick = onClick,
            enabled = enabled && !isLoading,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
        return
    }
    // iOS 26's prominent button: an accent capsule whose label dims while pressed.
    val colors = RyntraDesign.colors
    val isActive = enabled && !isLoading
    val background by animateColorAsState(
        targetValue = if (enabled) colors.accent else colors.fill,
        animationSpec = RyntraDesign.effectsSpec(),
        label = "Primary button background",
    )
    val contentColor = if (enabled) colors.onAccent else colors.labelSecondary
    RyntraCapsuleButton(
        background = background,
        isActive = isActive,
        onClick = onClick,
        modifier = modifier.then(if (isActive) Modifier else Modifier.semantics { disabled() }),
    ) {
        if (isLoading) {
            RyntraProgressIndicator(color = contentColor, modifier = Modifier.size(20.dp))
        } else {
            ButtonLabel(text = text, icon = icon, color = contentColor)
        }
    }
}

@Composable
fun RyntraSecondaryButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
) {
    if (RyntraDesign.isPlatformNative) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            ),
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    // iOS's tinted button: the label colour washed under it, no outline.
    val colors = RyntraDesign.colors
    val color = if (isDestructive) colors.destructive else colors.accent
    RyntraCapsuleButton(
        background = if (enabled) color.copy(alpha = 0.15f) else colors.fill,
        isActive = enabled,
        onClick = onClick,
        modifier = modifier,
    ) {
        ButtonLabel(text = text, icon = icon, color = if (enabled) color else colors.labelSecondary)
    }
}

@Composable
private fun RyntraCapsuleButton(
    background: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressedAlpha by animateFloatAsState(
        targetValue = if (isPressed && isActive) 0.6f else 1f,
        animationSpec = tween(RyntraDesign.motion.duration(if (isPressed) 60 else 200)),
        label = "Button press",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = isActive,
                role = Role.Button,
                onClick = onClick,
            )
            .graphicsLayer { alpha = pressedAlpha }
            .padding(horizontal = 20.dp),
    ) {
        content()
    }
}

@Composable
fun RyntraSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
    enabled: Boolean = true,
) {
    if (RyntraDesign.isPlatformNative) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            // Material's own switch-with-icon: the check makes "on" legible without
            // relying on the track colour alone.
            thumbContent = if (checked) {
                {
                    Icon(
                        imageVector = Lucide.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            } else {
                null
            },
            modifier = Modifier.semantics { this.contentDescription = contentDescription },
        )
        return
    }
    // UISwitch's geometry: a 51x31 track, a 27pt white thumb with a soft shadow, and an
    // off track in the system fill rather than a surface tone.
    val colors = RyntraDesign.colors
    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> colors.accent
            colors.isDark -> SwitchOffDark
            else -> SwitchOffLight
        },
        animationSpec = RyntraDesign.effectsSpec(),
        label = "Switch track",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = RyntraDesign.spatialSpec(),
        label = "Switch thumb",
    )
    Box(
        modifier = Modifier
            .size(width = 51.dp, height = 31.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(CircleShape)
            .background(trackColor)
            .semantics { this.contentDescription = contentDescription }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = null,
                indication = null,
                onValueChange = onCheckedChange,
            ),
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset, y = 2.dp)
                .size(27.dp)
                .shadow(elevation = 2.dp, shape = CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

private val SwitchOffDark = Color(0xFF303034)
private val SwitchOffLight = Color(0xFFE9E9EA)

// Material's own roles for a segmented button: a secondaryContainer active segment
// on an outline border. Anything else drifts away from the rest of the app under
// dynamic colour, where primary and secondary are deliberately different hues.
@Composable
fun ryntraSegmentedButtonColors(): SegmentedButtonColors = SegmentedButtonDefaults.colors()

@Composable
private fun ButtonLabel(text: String, icon: ImageVector, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RyntraIcon(icon = icon, contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
        BasicText(
            text = text,
            style = RyntraDesign.headline.copy(color = color),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/**
 * Colours for an option in a connected choice group.
 *
 * Material's default unchecked container is surfaceContainer — the very tone the platform
 * style fills its settings tiles and cards with — so on those surfaces an unchecked option
 * vanished into the tile and read as bare text. One tone higher keeps every option visible
 * as a button wherever the group sits.
 */
@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun ryntraChoiceToggleColors(): ToggleButtonColors = ToggleButtonDefaults.toggleButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor = MaterialTheme.colorScheme.onSurface,
)
