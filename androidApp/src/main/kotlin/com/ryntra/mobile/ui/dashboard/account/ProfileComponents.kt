package com.ryntra.mobile.ui.dashboard.account

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.ryntra.mobile.ui.components.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.composables.icons.lucide.Camera
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Package
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Save
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.User
import com.composables.icons.lucide.UsersRound
import com.ryntra.mobile.ProfileUpdateState
import com.ryntra.mobile.R
import com.ryntra.mobile.media.ImageUploadReader
import com.ryntra.mobile.ui.components.RyntraIcon
import com.ryntra.mobile.ui.components.RyntraPrimaryButton
import com.ryntra.mobile.ui.components.RyntraSecondaryButton
import com.ryntra.mobile.ui.components.RyntraTextField
import com.ryntra.mobile.ui.components.ryntraCard
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.ProjectUploadLimits
import com.ryntra.shared.model.Account
import com.ryntra.shared.model.ProjectFileUpload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.ryntra.mobile.ui.components.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Surface
import androidx.compose.material3.toShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextAlign
import com.ryntra.mobile.ui.components.ExpressiveStatTile
import com.ryntra.mobile.ui.components.StatTone

@Composable
internal fun ProfileHeader(
    account: Account,
    isEditing: Boolean,
    isAvatarBusy: Boolean,
    onEditClick: () -> Unit,
    onChangeAvatar: (ProjectFileUpload) -> Unit,
    onDeleteAvatar: () -> Unit,
    onAvatarError: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = RyntraDesign.motion
    val showAvatarChrome = isEditing || isAvatarBusy
    val avatarOverlayAlpha by animateFloatAsState(
        targetValue = if (showAvatarChrome) 1f else 0f,
        animationSpec = tween(motion.duration(180)),
        label = "avatar overlay",
    )
    val tooLarge = stringResource(R.string.profile_avatar_too_large)
    val notImage = stringResource(R.string.profile_avatar_not_image)
    val unread = stringResource(R.string.profile_avatar_unreadable)

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val upload = withContext(Dispatchers.IO) {
                ImageUploadReader.read(
                    context = context,
                    uri = uri,
                    fallbackName = "avatar.png",
                    maxBytes = ProjectUploadLimits.USER_AVATAR_BYTES,
                )
            }
            when {
                upload == null -> onAvatarError(unread)
                !upload.contentType.startsWith("image/") -> onAvatarError(notImage)
                upload.bytes.size > ProjectUploadLimits.USER_AVATAR_BYTES -> onAvatarError(tooLarge)
                else -> onChangeAvatar(upload)
            }
        }
    }

    val pickAvatar = { picker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/gif")) }
    if (RyntraDesign.isPlatformNative) {
        PlatformProfileHero(
            account = account,
            isEditing = isEditing,
            isAvatarBusy = isAvatarBusy,
            avatarOverlayAlpha = avatarOverlayAlpha,
            onPickAvatar = pickAvatar,
            onEditClick = onEditClick,
        )
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(RyntraDesign.colors.surface)
                    .border(1.dp, RyntraDesign.colors.accent.copy(alpha = 0.38f), CircleShape)
                    .then(
                        if (isEditing) {
                            Modifier.clickable(enabled = !isAvatarBusy) {
                                picker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/gif"))
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                AsyncImage(
                    model = account.avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Camera overlay only while profile edit is open (matches name/bio editor).
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = avatarOverlayAlpha }
                        .background(RyntraDesign.colors.surface.copy(alpha = 0.42f)),
                ) {
                    if (isAvatarBusy) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = RyntraDesign.colors.accent,
                            modifier = Modifier.size(22.dp),
                        )
                    } else if (isEditing) {
                        RyntraIcon(
                            Lucide.Camera,
                            contentDescription = stringResource(R.string.profile_avatar_change),
                            tint = RyntraDesign.colors.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f).padding(start = 15.dp, end = 10.dp)) {
                Text(
                    text = account.username,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = account.role.replaceFirstChar(Char::uppercase),
                    color = RyntraDesign.colors.accent,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = account.id,
                    color = RyntraDesign.colors.labelSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
                AnimatedVisibility(
                    visible = isEditing,
                    enter = fadeIn(tween(motion.duration(180))),
                    exit = fadeOut(tween(motion.duration(130))),
                ) {
                    Text(
                        text = stringResource(R.string.profile_avatar_hint),
                        color = RyntraDesign.colors.labelSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(RyntraDesign.colors.surfaceRaised)
                    .border(0.75.dp, RyntraDesign.colors.separator, CircleShape)
                    .clickable(onClick = onEditClick),
            ) {
                RyntraIcon(
                    icon = Lucide.Pencil,
                    contentDescription = stringResource(R.string.profile_edit),
                    tint = RyntraDesign.colors.accent,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
    AnimatedVisibility(
        visible = isEditing && !account.avatarUrl.isNullOrBlank(),
        enter = fadeIn(tween(motion.duration(180))),
        exit = fadeOut(tween(motion.duration(130))),
    ) {
        RyntraSecondaryButton(
            text = stringResource(R.string.profile_avatar_remove),
            icon = Lucide.Trash2,
            onClick = onDeleteAvatar,
            enabled = !isAvatarBusy,
            isDestructive = true,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
    if (!isEditing) {
        account.bio?.takeIf(String::isNotBlank)?.let { bio ->
            Text(
                text = bio,
                color = RyntraDesign.colors.labelSecondary,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 17.dp),
            )
        }
    }
}

@Composable
internal fun ProfileEditor(
    account: Account,
    updateState: ProfileUpdateState,
    onUpdateProfile: (String, String, String) -> Unit,
) {
    var username by rememberSaveable(account.id) { mutableStateOf(account.username) }
    var bio by rememberSaveable(account.id) { mutableStateOf(account.bio.orEmpty()) }
    var syncedUsername by rememberSaveable(account.id) { mutableStateOf(account.username) }
    var syncedBio by rememberSaveable(account.id) { mutableStateOf(account.bio.orEmpty()) }

    LaunchedEffect(account.username, account.bio) {
        if (username == syncedUsername) username = account.username
        if (bio == syncedBio) bio = account.bio.orEmpty()
        syncedUsername = account.username
        syncedBio = account.bio.orEmpty()
    }

    val normalizedUsername = username.trim()
    val normalizedBio = bio.trim()
    val hasChanges = normalizedUsername != account.username || normalizedBio != account.bio.orEmpty()
    val canSave = normalizedUsername.isNotBlank() && hasChanges && !updateState.isSaving

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
    ) {
        RyntraTextField(
            value = username,
            onValueChange = { username = it },
            placeholder = stringResource(R.string.profile_username),
            label = stringResource(R.string.profile_username),
            leadingIcon = Lucide.User,
            leadingIconDescription = null,
            enabled = !updateState.isSaving,
            modifier = Modifier.fillMaxWidth(),
        )
        RyntraTextField(
            value = bio,
            onValueChange = { bio = it },
            placeholder = stringResource(R.string.profile_bio_hint),
            label = stringResource(R.string.profile_bio_hint),
            leadingIcon = Lucide.FileText,
            leadingIconDescription = null,
            enabled = !updateState.isSaving,
            singleLine = false,
            minLines = 4,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        )
        AnimatedVisibility(
            visible = updateState.errorMessage != null,
            enter = fadeIn(tween(RyntraDesign.motion.duration(150))),
            exit = fadeOut(tween(RyntraDesign.motion.duration(110))),
        ) {
            Text(
                text = updateState.errorMessage.orEmpty(),
                color = RyntraDesign.colors.destructive,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .padding(top = 9.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        RyntraPrimaryButton(
            text = stringResource(R.string.profile_save),
            icon = Lucide.Save,
            onClick = { onUpdateProfile(account.id, normalizedUsername, normalizedBio) },
            enabled = canSave,
            isLoading = updateState.isSaving,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
internal fun WorkspaceMetrics(projectCount: Int, organizationCount: Int) {
    if (RyntraDesign.isPlatformNative) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ExpressiveStatTile(
                icon = Lucide.Package,
                label = stringResource(R.string.analytics_projects),
                value = projectCount.toString(),
                tone = StatTone.Primary,
                modifier = Modifier.weight(1f),
            )
            ExpressiveStatTile(
                icon = Lucide.UsersRound,
                label = stringResource(R.string.profile_teams),
                value = organizationCount.toString(),
                tone = StatTone.Tertiary,
                modifier = Modifier.weight(1f),
            )
        }
        return
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        AccountMetric(Lucide.Package, stringResource(R.string.analytics_projects), projectCount.toString(), Modifier.weight(1f))
        AccountMetric(Lucide.UsersRound, stringResource(R.string.profile_teams), organizationCount.toString(), Modifier.weight(1f))
    }
}

@Composable
private fun AccountMetric(icon: ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .ryntraCard(shape)
            .padding(horizontal = 13.dp, vertical = 14.dp),
    ) {
        RyntraIcon(icon, contentDescription = null, tint = RyntraDesign.colors.accent, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.padding(start = 10.dp)) {
            Text(value, fontWeight = FontWeight.Bold)
            Text(label, color = RyntraDesign.colors.labelSecondary, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/**
 * The account as Pixel's own profile screens present it: the avatar cut into one of
 * Material's expressive shapes and centred over the name, with the role as a tonal chip.
 */
@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun PlatformProfileHero(
    account: Account,
    isEditing: Boolean,
    isAvatarBusy: Boolean,
    avatarOverlayAlpha: Float,
    onPickAvatar: () -> Unit,
    onEditClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val motion = RyntraDesign.motion
    val avatarShape = MaterialShapes.Cookie9Sided.toShape()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(colors.surfaceContainer)
            .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(112.dp)
                .clip(avatarShape)
                .background(colors.primaryContainer)
                .then(
                    if (isEditing) Modifier.clickable(enabled = !isAvatarBusy, onClick = onPickAvatar) else Modifier,
                ),
        ) {
            AsyncImage(
                model = account.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = avatarOverlayAlpha }
                    .background(colors.scrim.copy(alpha = 0.36f)),
            ) {
                if (isAvatarBusy) {
                    LoadingIndicator(color = colors.inversePrimary)
                } else if (isEditing) {
                    Icon(
                        imageVector = Lucide.Camera,
                        contentDescription = stringResource(R.string.profile_avatar_change),
                        tint = colors.inverseOnSurface,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
        Text(
            text = account.username,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 18.dp),
        )
        Surface(
            shape = CircleShape,
            color = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer,
            modifier = Modifier.padding(top = 10.dp),
        ) {
            Text(
                text = account.role.replaceFirstChar(Char::uppercase),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
        Text(
            text = account.id,
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
        AnimatedVisibility(
            visible = isEditing,
            enter = fadeIn(tween(motion.duration(180))),
            exit = fadeOut(tween(motion.duration(130))),
        ) {
            Text(
                text = stringResource(R.string.profile_avatar_hint),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        FilledTonalButton(
            onClick = onEditClick,
            modifier = Modifier.padding(top = 18.dp),
        ) {
            Icon(Lucide.Pencil, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.profile_edit))
        }
    }
}
