package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.VideoEntity
import com.example.ui.theme.LocalStyleConfig
import com.example.ui.util.formatDurationMs
import java.io.File

@Composable
fun LocalTubeBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val style = LocalStyleConfig.current
    val bg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary

    val brush = when (style.backgroundKey) {
        "nebula" -> Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = if (style.isDark) 0.16f else 0.08f),
                bg,
                MaterialTheme.colorScheme.tertiary.copy(alpha = if (style.isDark) 0.08f else 0.04f)
            )
        )
        "midnight" -> Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0E1630).copy(alpha = if (style.isDark) 0.85f else 0.06f),
                bg,
                bg
            )
        )
        "minimal" -> Brush.verticalGradient(colors = listOf(bg, bg))
        else -> Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = if (style.isDark) 0.10f else 0.05f),
                bg,
                bg
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .background(brush)
    ) {
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalStyleConfig.current
    val alpha = if (style.glassEnabled) {
        (0.55f + (1f - style.blurIntensity) * 0.25f).coerceIn(0.45f, 0.85f)
    } else {
        1f
    }
    val baseColor = containerColor ?: MaterialTheme.colorScheme.surfaceContainer
    val effectiveColor = if (style.glassEnabled) baseColor.copy(alpha = alpha) else baseColor
    val effectiveBorder = borderColor ?: MaterialTheme.colorScheme.outline.copy(
        alpha = if (style.glassEnabled) 0.55f else 0.35f
    )
    val shape = RoundedCornerShape(style.cornerRadius)

    Surface(
        modifier = if (onClick != null) modifier.clip(shape).clickable(onClick = onClick) else modifier,
        shape = shape,
        color = effectiveColor,
        border = BorderStroke(1.dp, effectiveBorder),
        tonalElevation = if (style.glassEnabled) 0.dp else 2.dp
    ) {
        Column(content = content)
    }
}

@Composable
fun VideoThumbnailBox(
    video: VideoEntity,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LocalStyleConfig.current.cornerRadius * 0.8f,
    showProgress: Boolean = true,
    showDurationBadge: Boolean = true
) {
    val shape = RoundedCornerShape(cornerRadius.coerceAtLeast(6.dp))
    val thumbFile = video.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
    val primary = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    )
                )
            )
    ) {
        if (thumbFile != null) {
            AsyncImage(
                model = thumbFile,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = video.title,
                    tint = primary.copy(alpha = 0.85f),
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        // Subtle dark bottom scrim for badge legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                    )
                )
        )

        if (showDurationBadge && video.durationMs > 0L) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp),
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.78f)
            ) {
                Text(
                    text = formatDurationMs(video.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        if (showProgress && video.progressFraction > 0.02f) {
            LinearProgressIndicator(
                progress = { video.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.BottomCenter),
                color = primary,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    onActionClick: (() -> Unit)? = null,
    actionLabel: String = "Ver todo",
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (onActionClick != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyLibraryCard(
    title: String,
    subtitle: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_library_1798446014347) else null
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            AsyncImage(
                model = R.drawable.img_empty_library_1798446014347,
                contentDescription = "Biblioteca local vacía",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onPrimaryAction,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(primaryActionLabel)
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onSecondaryAction,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}
