package com.ryntra.mobile.ui.dashboard.projects

import com.ryntra.mobile.ui.components.expressiveSelectableCard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Star
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.Project
import com.ryntra.shared.model.ProjectBannerStyle

@Composable
internal fun ProjectBannerCard(
    model: ProjectRowModel,
    isFavorite: Boolean,
    isSelected: Boolean = false,
    onFavoriteClick: (() -> Unit)?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val project = model.project
    val shape = RyntraDesign.contentShape
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            RyntraDesign.colors.surface
        },
        animationSpec = tween(RyntraDesign.motion.duration(160)),
        label = "Project selection container",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.outlineVariant
        } else {
            RyntraDesign.colors.separator
        },
        animationSpec = tween(RyntraDesign.motion.duration(160)),
        label = "Project selection border",
    )

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (RyntraDesign.isPlatformNative) {
                        Modifier.expressiveSelectableCard(isSelected)
                    } else {
                        Modifier
                            .clip(shape)
                            .background(containerColor)
                            .border(if (isSelected) 1.dp else 0.75.dp, borderColor, shape)
                    },
                )
                .then(
                    if (onLongClick != null) {
                        Modifier.combinedClickable(
                            onClickLabel = stringResource(R.string.project_action_open),
                            onLongClickLabel = stringResource(R.string.project_action_more),
                            onClick = onClick,
                            onLongClick = onLongClick,
                        )
                    } else {
                        Modifier.clickable(
                            onClickLabel = stringResource(R.string.project_action_open),
                            onClick = onClick,
                        )
                    },
                ),
        ) {
            ProjectBanner(project)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            ) {
                ProjectArtwork(project, Modifier.size(48.dp))
                Column(modifier = Modifier.weight(1f).padding(start = 11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = project.title,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (project.status != "approved") StatusLabel(project.status)
                    }
                    Text(
                        text = model.subtitle,
                        color = RyntraDesign.colors.labelSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 7.dp),
                    ) {
                        ProjectBannerMetric(Lucide.Download, model.downloads, MaterialTheme.colorScheme.primary)
                        ProjectBannerMetric(Lucide.Heart, model.followers, MaterialTheme.colorScheme.tertiary)
                        model.updated?.let { date ->
                            ProjectBannerMetric(
                                Lucide.RefreshCw,
                                stringResource(R.string.project_updated_label) + " " + date,
                                RyntraDesign.colors.labelSecondary,
                            )
                        }
                    }
                }
            }
        }

        if (onFavoriteClick != null) {
            val favoriteContainer by animateColorAsState(
                targetValue = if (isFavorite) {
                    RyntraDesign.colors.accent.copy(alpha = 0.20f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                },
                animationSpec = tween(RyntraDesign.motion.duration(180)),
                label = "Favorite container",
            )
            val favoriteTint by animateColorAsState(
                targetValue = if (isFavorite) RyntraDesign.colors.accent else RyntraDesign.colors.labelSecondary,
                animationSpec = tween(RyntraDesign.motion.duration(180)),
                label = "Favorite tint",
            )
            val favoriteScale by animateFloatAsState(
                targetValue = if (isFavorite && !RyntraDesign.motion.isReduced) 1.08f else 1f,
                animationSpec = tween(RyntraDesign.motion.duration(180)),
                label = "Favorite scale",
            )
            IconButton(
                onClick = onFavoriteClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .zIndex(1f)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(favoriteContainer),
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Star else Lucide.Star,
                    contentDescription = stringResource(
                        if (isFavorite) R.string.projects_remove_favorite else R.string.projects_add_favorite,
                    ),
                    tint = favoriteTint,
                    modifier = Modifier.size(22.dp).graphicsLayer {
                        scaleX = favoriteScale
                        scaleY = favoriteScale
                    },
                )
            }
        }
    }
}

/**
 * The banner as modrinth.com draws it on a project card: 2:1, the featured gallery image,
 * and without one the project-colour gradient under Modrinth's landing artwork.
 */
@Composable
private fun ProjectBanner(project: Project) {
    val gradient = remember(project.color) { ProjectBannerStyle.gradient(project.color) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ProjectBannerStyle.ASPECT_RATIO)
            .clipToBounds()
            .background(
                Brush.linearGradient(listOf(Color(0xFF000000.toInt() or gradient.start), Color(0xFF000000.toInt() or gradient.end))),
            ),
    ) {
        val bannerUrl = project.bannerUrl
        if (bannerUrl != null) {
            AsyncImage(
                model = bannerUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AsyncImage(
                model = ProjectBannerStyle.PLACEHOLDER_URL,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = ProjectBannerStyle.PLACEHOLDER_ALPHA
                        scaleX = ProjectBannerStyle.PLACEHOLDER_SCALE
                        scaleY = ProjectBannerStyle.PLACEHOLDER_SCALE
                    },
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(RyntraDesign.colors.separator),
        )
    }
}

@Composable
private fun ProjectBannerMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    color: androidx.compose.ui.graphics.Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(
            text = value,
            color = RyntraDesign.colors.labelSecondary,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}
