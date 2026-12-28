package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.SmartCollectionEntity
import com.example.data.db.VideoEntity
import com.example.data.preferences.HomeSection
import com.example.data.preferences.LocalTubePreferences
import com.example.data.repository.LocalTubeRepository
import com.example.data.repository.PlaylistWithVideos
import com.example.ui.components.EmptyLibraryCard
import com.example.ui.components.GlassCard
import com.example.ui.components.HorizontalVideoCard
import com.example.ui.components.LocalTubeWordmark
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalStyleConfig

@Composable
fun HomeScreen(
    videos: List<VideoEntity>,
    recommendations: List<VideoEntity>,
    playlists: List<PlaylistWithVideos>,
    smartCollections: List<SmartCollectionEntity>,
    preferences: LocalTubePreferences,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onImportVideos: () -> Unit,
    onLinkFolder: () -> Unit,
    onGoToExplore: () -> Unit,
    onGoToPlaylists: () -> Unit,
    onPlayVideo: (VideoEntity, List<VideoEntity>) -> Unit,
    onToggleFavorite: (VideoEntity) -> Unit,
    onToggleWatchLater: (VideoEntity) -> Unit,
    onEditVideo: (VideoEntity) -> Unit,
    onAddToPlaylist: (VideoEntity) -> Unit,
    onDeleteVideo: (VideoEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val cardWidth = when (preferences.thumbnailSize) {
        "compact" -> 188.dp
        "large" -> 286.dp
        else -> 236.dp
    }

    val continueWatching = videos.filter { it.isUnfinished }.sortedByDescending { it.lastPlayedAtMs ?: 0L }
    val recentVideos = videos.sortedByDescending { it.addedAtMs }.take(12)
    val favoriteVideos = videos.filter { it.isFavorite }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Sleek Streaming Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LocalTubeWordmark(logoSize = 32.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("home_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Buscar",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Configuración y personalización",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Hero Atmosphere Banner
        item {
            HomeHeroBanner(
                videoCount = videos.size,
                featuredVideo = continueWatching.firstOrNull() ?: recentVideos.firstOrNull(),
                onPlayFeatured = { vid -> onPlayVideo(vid, videos) },
                onImportVideos = onImportVideos,
                onLinkFolder = onLinkFolder
            )
        }

        if (videos.isEmpty()) {
            item {
                EmptyLibraryCard(
                    title = "Tu biblioteca está lista",
                    subtitle = "Importa videos desde tu dispositivo o vincula carpetas locales sin duplicar archivos. Todo funciona 100 % sin conexión.",
                    primaryActionLabel = "Importar videos",
                    onPrimaryAction = onImportVideos,
                    secondaryActionLabel = "Vincular carpeta",
                    onSecondaryAction = onLinkFolder
                )
            }
        } else {
            // Render Home Sections strictly in the user's configured order & visibility!
            val visibleSections = preferences.homeSectionOrder.filter { it.key !in preferences.hiddenHomeSections }
            items(visibleSections, key = { it.key }) { section ->
                when (section) {
                    HomeSection.CONTINUE_WATCHING -> {
                        if (continueWatching.isNotEmpty()) {
                            Column {
                                SectionHeader(
                                    title = "Continuar viendo",
                                    subtitle = "Retoma exactamente donde te quedaste",
                                    onActionClick = onGoToExplore
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(continueWatching, key = { "cw_${it.id}" }) { vid ->
                                        HorizontalVideoCard(
                                            video = vid,
                                            cardWidth = cardWidth,
                                            onPlay = { onPlayVideo(vid, continueWatching) },
                                            onToggleFavorite = { onToggleFavorite(vid) },
                                            onToggleWatchLater = { onToggleWatchLater(vid) },
                                            onEdit = { onEditVideo(vid) },
                                            onAddToPlaylist = { onAddToPlaylist(vid) },
                                            onDelete = { onDeleteVideo(vid) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HomeSection.RECENT -> {
                        Column {
                            SectionHeader(
                                title = "Añadidos recientemente",
                                subtitle = "${recentVideos.size} en tu biblioteca local",
                                onActionClick = onGoToExplore
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recentVideos, key = { "rec_${it.id}" }) { vid ->
                                    HorizontalVideoCard(
                                        video = vid,
                                        cardWidth = cardWidth,
                                        onPlay = { onPlayVideo(vid, recentVideos) },
                                        onToggleFavorite = { onToggleFavorite(vid) },
                                        onToggleWatchLater = { onToggleWatchLater(vid) },
                                        onEdit = { onEditVideo(vid) },
                                        onAddToPlaylist = { onAddToPlaylist(vid) },
                                        onDelete = { onDeleteVideo(vid) }
                                    )
                                }
                            }
                        }
                    }

                    HomeSection.FAVORITES -> {
                        if (favoriteVideos.isNotEmpty()) {
                            Column {
                                SectionHeader(
                                    title = "Favoritos",
                                    subtitle = "Tus videos destacados",
                                    onActionClick = onGoToPlaylists
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(favoriteVideos, key = { "fav_${it.id}" }) { vid ->
                                        HorizontalVideoCard(
                                            video = vid,
                                            cardWidth = cardWidth,
                                            onPlay = { onPlayVideo(vid, favoriteVideos) },
                                            onToggleFavorite = { onToggleFavorite(vid) },
                                            onToggleWatchLater = { onToggleWatchLater(vid) },
                                            onEdit = { onEditVideo(vid) },
                                            onAddToPlaylist = { onAddToPlaylist(vid) },
                                            onDelete = { onDeleteVideo(vid) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HomeSection.RECOMMENDATIONS -> {
                        if (recommendations.isNotEmpty()) {
                            Column {
                                SectionHeader(
                                    title = "Recomendaciones locales",
                                    subtitle = "Calculadas solo con tus etiquetas, categorías e historial"
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(recommendations, key = { "rlocal_${it.id}" }) { vid ->
                                        HorizontalVideoCard(
                                            video = vid,
                                            cardWidth = cardWidth,
                                            onPlay = { onPlayVideo(vid, recommendations) },
                                            onToggleFavorite = { onToggleFavorite(vid) },
                                            onToggleWatchLater = { onToggleWatchLater(vid) },
                                            onEdit = { onEditVideo(vid) },
                                            onAddToPlaylist = { onAddToPlaylist(vid) },
                                            onDelete = { onDeleteVideo(vid) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HomeSection.SMART_COLLECTIONS -> {
                        if (smartCollections.isNotEmpty()) {
                            Column {
                                SectionHeader(
                                    title = "Colecciones inteligentes",
                                    subtitle = "Se actualizan automáticamente según tus reglas",
                                    onActionClick = onGoToPlaylists
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(smartCollections, key = { "sc_${it.id}" }) { col ->
                                        val matched = LocalTubeRepository.evaluateSmartCollection(col, videos)
                                        GlassCard(
                                            modifier = Modifier.width(176.dp),
                                            onClick = {
                                                if (matched.isNotEmpty()) onPlayVideo(matched.first(), matched)
                                                else onGoToPlaylists()
                                            }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(8.dp).size(18.dp)
                                                    )
                                                }
                                                Text(
                                                    col.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${matched.size} video(s)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HomeSection.PLAYLISTS -> {
                        Column {
                            SectionHeader(
                                title = "Tus playlists",
                                subtitle = if (playlists.isEmpty()) "Crea listas personalizadas" else "${playlists.size} listas guardadas",
                                onActionClick = onGoToPlaylists
                            )
                            if (playlists.isEmpty()) {
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    onClick = onGoToPlaylists
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.PlaylistPlay, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            "Crea tu primera playlist en el apartado Playlists",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(playlists, key = { "pl_${it.playlist.id}" }) { pwv ->
                                        GlassCard(
                                            modifier = Modifier.width(190.dp),
                                            onClick = {
                                                if (pwv.videos.isNotEmpty()) onPlayVideo(pwv.videos.first(), pwv.videos)
                                                else onGoToPlaylists()
                                            }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.PlaylistPlay,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                                Text(
                                                    pwv.playlist.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${pwv.videos.size} video(s)",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeroBanner(
    videoCount: Int,
    featuredVideo: VideoEntity?,
    onPlayFeatured: (VideoEntity) -> Unit,
    onImportVideos: () -> Unit,
    onLinkFolder: () -> Unit
) {
    val style = LocalStyleConfig.current
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.localtube_hero_banner_1798445999152) else null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(style.cornerRadius.coerceAtLeast(16.dp)))
            .aspectRatio(16f / 8.2f)
            .clickable {
                if (featuredVideo != null) onPlayFeatured(featuredVideo) else onImportVideos()
            }
    ) {
        AsyncImage(
            model = R.drawable.localtube_hero_banner_1798445999152,
            contentDescription = "localTube banner",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xE806040A), Color(0x880B0714), Color.Transparent)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(18.dp)
                .fillMaxWidth(0.76f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            ) {
                Text(
                    text = if (videoCount == 0) "100% LOCAL · SIN ANUNCIOS" else "$videoCount VIDEOS LOCALES",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
            Text(
                text = featuredVideo?.title ?: "Tu YouTube. A tu manera.",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (featuredVideo != null) onPlayFeatured(featuredVideo) else onImportVideos()
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        if (featuredVideo != null) Icons.Rounded.PlayArrow else Icons.Rounded.VideoLibrary,
                        null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(if (featuredVideo != null) "Reproducir" else "Importar")
                }
                if (featuredVideo == null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onLinkFolder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Carpeta", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
