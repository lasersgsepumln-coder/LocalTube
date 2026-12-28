package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.db.SmartCollectionEntity
import com.example.data.db.VideoEntity
import com.example.data.repository.LocalTubeRepository
import com.example.data.repository.PlaylistWithVideos
import com.example.ui.components.GlassCard
import com.example.ui.components.ListVideoRow

private enum class GlobalSearchFilter(val label: String) {
    ALL("Todo"),
    VIDEOS("Videos"),
    PLAYLISTS("Playlists"),
    CATEGORIES("Categorías"),
    COLLECTIONS("Colecciones"),
    TAGS("Etiquetas")
}

@Composable
fun GlobalSearchScreen(
    videos: List<VideoEntity>,
    playlists: List<PlaylistWithVideos>,
    smartCollections: List<SmartCollectionEntity>,
    onBack: () -> Unit,
    onPlayVideo: (VideoEntity, List<VideoEntity>) -> Unit,
    onToggleFavorite: (VideoEntity) -> Unit,
    onToggleWatchLater: (VideoEntity) -> Unit,
    onEditVideo: (VideoEntity) -> Unit,
    onAddToPlaylist: (VideoEntity) -> Unit,
    onDeleteVideo: (VideoEntity) -> Unit
) {
    BackHandler(onBack = onBack)

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(GlobalSearchFilter.ALL) }
    val q = query.trim().lowercase()

    val matchedVideos = remember(videos, q) {
        if (q.isBlank()) videos.take(8)
        else videos.filter {
            it.title.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.tagsCsv.lowercase().contains(q)
        }
    }
    val matchedPlaylists = remember(playlists, q) {
        if (q.isBlank()) playlists else playlists.filter {
            it.playlist.name.lowercase().contains(q) || it.playlist.description.lowercase().contains(q)
        }
    }
    val matchedCategories = remember(videos, q) {
        videos.map { it.category }.distinct().filter { q.isBlank() || it.lowercase().contains(q) }
    }
    val matchedTags = remember(videos, q) {
        videos.flatMap { it.tagsList }.distinct().filter { q.isBlank() || it.lowercase().contains(q) }.take(20)
    }
    val matchedCollections = remember(smartCollections, q) {
        smartCollections.filter { q.isBlank() || it.name.lowercase().contains(q) }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar videos, playlists, etiquetas...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Limpiar") }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlobalSearchFilter.entries.forEach { f ->
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if ((filter == GlobalSearchFilter.ALL || filter == GlobalSearchFilter.VIDEOS) && matchedVideos.isNotEmpty()) {
                    item { Text("Videos (${matchedVideos.size})", style = MaterialTheme.typography.titleMedium) }
                    items(matchedVideos, key = { "sv_${it.id}" }) { vid ->
                        ListVideoRow(
                            video = vid,
                            onPlay = { onPlayVideo(vid, matchedVideos) },
                            onToggleFavorite = { onToggleFavorite(vid) },
                            onToggleWatchLater = { onToggleWatchLater(vid) },
                            onEdit = { onEditVideo(vid) },
                            onAddToPlaylist = { onAddToPlaylist(vid) },
                            onDelete = { onDeleteVideo(vid) }
                        )
                    }
                }
                if ((filter == GlobalSearchFilter.ALL || filter == GlobalSearchFilter.PLAYLISTS) && matchedPlaylists.isNotEmpty()) {
                    item { Text("Playlists (${matchedPlaylists.size})", style = MaterialTheme.typography.titleMedium) }
                    items(matchedPlaylists, key = { "sp_${it.playlist.id}" }) { pwv ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { if (pwv.videos.isNotEmpty()) onPlayVideo(pwv.videos.first(), pwv.videos) }
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PlaylistPlay, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Text("${pwv.playlist.name} (${pwv.videos.size})")
                            }
                        }
                    }
                }
                if ((filter == GlobalSearchFilter.ALL || filter == GlobalSearchFilter.COLLECTIONS) && matchedCollections.isNotEmpty()) {
                    item { Text("Colecciones inteligentes (${matchedCollections.size})", style = MaterialTheme.typography.titleMedium) }
                    items(matchedCollections, key = { "sc_${it.id}" }) { col ->
                        val items = LocalTubeRepository.evaluateSmartCollection(col, videos)
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { if (items.isNotEmpty()) onPlayVideo(items.first(), items) }
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text("${col.name} (${items.size})")
                            }
                        }
                    }
                }
                if (filter == GlobalSearchFilter.CATEGORIES || (filter == GlobalSearchFilter.ALL && matchedCategories.isNotEmpty())) {
                    item { Text("Categorías", style = MaterialTheme.typography.titleMedium) }
                    item {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            matchedCategories.forEach { cat ->
                                FilterChip(selected = false, onClick = { query = cat; filter = GlobalSearchFilter.VIDEOS }, label = { Text(cat) })
                            }
                        }
                    }
                }
                if (filter == GlobalSearchFilter.TAGS || (filter == GlobalSearchFilter.ALL && matchedTags.isNotEmpty())) {
                    item { Text("Etiquetas", style = MaterialTheme.typography.titleMedium) }
                    item {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            matchedTags.forEach { t ->
                                FilterChip(selected = false, onClick = { query = t; filter = GlobalSearchFilter.VIDEOS }, label = { Text("#$t") })
                            }
                        }
                    }
                }
            }
        }
    }
}
