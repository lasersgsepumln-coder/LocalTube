package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.PlaylistEntity
import com.example.data.db.SmartCollectionEntity
import com.example.data.db.VideoEntity
import com.example.data.repository.LocalTubeRepository
import com.example.data.repository.PlaylistWithVideos
import com.example.ui.components.GlassCard
import com.example.ui.components.VideoThumbnailBox
import com.example.ui.util.formatDurationMs
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaylistsScreen(
    videos: List<VideoEntity>,
    playlists: List<PlaylistWithVideos>,
    smartCollections: List<SmartCollectionEntity>,
    onCreatePlaylist: (name: String, desc: String, coverUri: Uri?) -> Unit,
    onUpdatePlaylist: (PlaylistEntity, String, String, Uri?) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onAddVideoToPlaylist: (Long, Long) -> Unit,
    onRemoveVideoFromPlaylist: (Long, Long) -> Unit,
    onMoveVideo: (Long, List<VideoEntity>, Int, Int) -> Unit,
    onAddSmartCollection: (String, String, String) -> Unit,
    onDeleteSmartCollection: (SmartCollectionEntity) -> Unit,
    onPlayVideo: (VideoEntity, List<VideoEntity>, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var openedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var showCreateSmartDialog by remember { mutableStateOf(false) }
    var showAddVideoDialogFor by remember { mutableStateOf<Long?>(null) }

    val openedPlaylist = playlists.firstOrNull { it.playlist.id == openedPlaylistId }

    if (openedPlaylist != null) {
        BackHandler { openedPlaylistId = null }
        PlaylistDetailView(
            pwv = openedPlaylist,
            onBack = { openedPlaylistId = null },
            onPlayAll = { shuffle ->
                if (openedPlaylist.videos.isNotEmpty()) {
                    onPlayVideo(openedPlaylist.videos.first(), openedPlaylist.videos, shuffle)
                }
            },
            onPlaySingle = { vid -> onPlayVideo(vid, openedPlaylist.videos, false) },
            onAddVideosClick = { showAddVideoDialogFor = openedPlaylist.playlist.id },
            onEditPlaylist = { editingPlaylist = openedPlaylist.playlist },
            onDeletePlaylist = {
                onDeletePlaylist(openedPlaylist.playlist)
                openedPlaylistId = null
            },
            onRemoveVideo = { vid -> onRemoveVideoFromPlaylist(openedPlaylist.playlist.id, vid.id) },
            onMove = { from, to -> onMoveVideo(openedPlaylist.playlist.id, openedPlaylist.videos, from, to) }
        )
    } else {
        val favorites = videos.filter { it.isFavorite }
        val watchLater = videos.filter { it.isWatchLater }
        val history = videos.filter { it.lastPlayedAtMs != null }.sortedByDescending { it.lastPlayedAtMs }
        val unfinished = videos.filter { it.isUnfinished }

        androidx.compose.foundation.layout.Box(modifier = modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column {
                        Text("Playlists", style = MaterialTheme.typography.headlineLarge)
                        Text("Listas automáticas, personalizadas y colecciones inteligentes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Auto Playlists Grid (2x2)
                item {
                    Text("Listas automáticas", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AutoPlaylistTile(
                                title = "Favoritos",
                                count = favorites.size,
                                icon = Icons.Rounded.Favorite,
                                onClick = { if (favorites.isNotEmpty()) onPlayVideo(favorites.first(), favorites, false) },
                                modifier = Modifier.weight(1f)
                            )
                            AutoPlaylistTile(
                                title = "Ver más tarde",
                                count = watchLater.size,
                                icon = Icons.Rounded.Bookmark,
                                onClick = { if (watchLater.isNotEmpty()) onPlayVideo(watchLater.first(), watchLater, false) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AutoPlaylistTile(
                                title = "Historial",
                                count = history.size,
                                icon = Icons.Rounded.History,
                                onClick = { if (history.isNotEmpty()) onPlayVideo(history.first(), history, false) },
                                modifier = Modifier.weight(1f)
                            )
                            AutoPlaylistTile(
                                title = "Sin terminar",
                                count = unfinished.size,
                                icon = Icons.Rounded.HourglassBottom,
                                onClick = { if (unfinished.isNotEmpty()) onPlayVideo(unfinished.first(), unfinished, false) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Custom Playlists
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tus playlists (${playlists.size})", style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = { showCreateDialog = true }) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Nueva")
                        }
                    }
                }

                if (playlists.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { showCreateDialog = true }) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PlaylistPlay, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                                Spacer(Modifier.width(12.dp))
                                Text("Crea tu primera playlist personalizada o pídeselo a localAI Offline.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                } else {
                    items(playlists, key = { it.playlist.id }) { pwv ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { openedPlaylistId = pwv.playlist.id }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val coverFile = pwv.playlist.coverPath?.let { File(it) }?.takeIf { it.exists() }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(58.dp)
                                ) {
                                    if (coverFile != null) {
                                        AsyncImage(
                                            model = coverFile,
                                            contentDescription = pwv.playlist.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.PlaylistPlay, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pwv.playlist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${pwv.videos.size} video(s)" + if (pwv.playlist.description.isNotBlank()) " · ${pwv.playlist.description}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { if (pwv.videos.isNotEmpty()) onPlayVideo(pwv.videos.first(), pwv.videos, false) },
                                    enabled = pwv.videos.isNotEmpty()
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, "Reproducir lista", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                // Smart Collections
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Colecciones inteligentes", style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = { showCreateSmartDialog = true }) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Regla")
                        }
                    }
                }

                items(smartCollections, key = { "sc_${it.id}" }) { col ->
                    val matched = LocalTubeRepository.evaluateSmartCollection(col, videos)
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { if (matched.isNotEmpty()) onPlayVideo(matched.first(), matched, false) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(col.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${matched.size} video(s) · Regla: ${ruleLabel(col.ruleType, col.ruleValue)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!col.isDefault) {
                                IconButton(onClick = { onDeleteSmartCollection(col) }) {
                                    Icon(Icons.Rounded.DeleteOutline, "Eliminar regla", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 92.dp)
                    .testTag("create_playlist_fab"),
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Rounded.Add, "Crear playlist")
            }
        }
    }

    if (showCreateDialog) {
        PlaylistEditorDialog(
            initialName = "",
            initialDesc = "",
            title = "Crear playlist",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, desc, coverUri ->
                onCreatePlaylist(name, desc, coverUri)
                showCreateDialog = false
            }
        )
    }

    editingPlaylist?.let { pl ->
        PlaylistEditorDialog(
            initialName = pl.name,
            initialDesc = pl.description,
            title = "Editar playlist",
            onDismiss = { editingPlaylist = null },
            onConfirm = { name, desc, coverUri ->
                onUpdatePlaylist(pl, name, desc, coverUri)
                editingPlaylist = null
            }
        )
    }

    if (showCreateSmartDialog) {
        SmartCollectionDialog(
            onDismiss = { showCreateSmartDialog = false },
            onCreate = { name, ruleType, ruleValue ->
                onAddSmartCollection(name, ruleType, ruleValue)
                showCreateSmartDialog = false
            }
        )
    }

    showAddVideoDialogFor?.let { targetPlId ->
        val existingIds = playlists.firstOrNull { it.playlist.id == targetPlId }?.videos?.map { it.id }?.toSet().orEmpty()
        val candidates = videos.filter { it.id !in existingIds }
        AlertDialog(
            onDismissRequest = { showAddVideoDialogFor = null },
            title = { Text("Añadir videos") },
            text = {
                if (candidates.isEmpty()) {
                    Text("No hay más videos disponibles en tu biblioteca.")
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(candidates, key = { it.id }) { vid ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                                    onAddVideoToPlaylist(targetPlId, vid.id)
                                    showAddVideoDialogFor = null
                                }
                            ) {
                                Text(vid.title, modifier = Modifier.padding(12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddVideoDialogFor = null }) { Text("Cerrar") } }
        )
    }
}

@Composable
private fun AutoPlaylistTile(
    title: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text("$count video(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlaylistDetailView(
    pwv: PlaylistWithVideos,
    onBack: () -> Unit,
    onPlayAll: (shuffle: Boolean) -> Unit,
    onPlaySingle: (VideoEntity) -> Unit,
    onAddVideosClick: () -> Unit,
    onEditPlaylist: () -> Unit,
    onDeletePlaylist: () -> Unit,
    onRemoveVideo: (VideoEntity) -> Unit,
    onMove: (from: Int, to: Int) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") }
                Text(pwv.playlist.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = onEditPlaylist) { Icon(Icons.Rounded.Edit, "Editar") }
                IconButton(onClick = onDeletePlaylist) { Icon(Icons.Rounded.DeleteOutline, "Eliminar", tint = MaterialTheme.colorScheme.error) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onPlayAll(false) }, enabled = pwv.videos.isNotEmpty(), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reproducir")
                }
                OutlinedButton(onClick = { onPlayAll(true) }, enabled = pwv.videos.size > 1, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Aleatorio")
                }
            }
        }
        item {
            OutlinedButton(onClick = onAddVideosClick, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Añadir videos de tu biblioteca")
            }
        }
        itemsIndexed(pwv.videos, key = { _, v -> v.id }) { idx, vid ->
            GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onPlaySingle(vid) }) {
                Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    VideoThumbnailBox(video = vid, modifier = Modifier.width(86.dp).height(52.dp), cornerRadius = 8.dp, showProgress = false)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(vid.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(formatDurationMs(vid.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onMove(idx, idx - 1) }, enabled = idx > 0) {
                        Icon(Icons.Rounded.ArrowUpward, "Subir", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onMove(idx, idx + 1) }, enabled = idx < pwv.videos.lastIndex) {
                        Icon(Icons.Rounded.ArrowDownward, "Bajar", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onRemoveVideo(vid) }) {
                        Icon(Icons.Rounded.RemoveCircleOutline, "Quitar", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistEditorDialog(
    initialName: String,
    initialDesc: String,
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Uri?) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var desc by remember { mutableStateOf(initialDesc) }
    var coverUri by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) coverUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Descripción (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Image, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (coverUri != null) "Portada seleccionada" else "Elegir portada")
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onConfirm(name.trim(), desc.trim(), coverUri) }, enabled = name.isNotBlank()) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartCollectionDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var ruleType by remember { mutableStateOf("DURATION_GT_MIN") }
    var ruleValue by remember { mutableStateOf("10") }

    val rules = listOf(
        "DURATION_GT_MIN" to "Más de X min",
        "DURATION_LT_MIN" to "Menos de X min",
        "ADDED_LAST_DAYS" to "Últimos X días",
        "CATEGORY" to "Categoría",
        "TAG" to "Etiqueta",
        "UNWATCHED" to "No vistos"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva colección inteligente") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    rules.forEach { (key, lbl) ->
                        FilterChip(selected = ruleType == key, onClick = { ruleType = key }, label = { Text(lbl) })
                    }
                }
                if (ruleType != "UNWATCHED") {
                    OutlinedTextField(
                        value = ruleValue,
                        onValueChange = { ruleValue = it },
                        label = {
                            Text(
                                when (ruleType) {
                                    "CATEGORY" -> "Nombre de categoría"
                                    "TAG" -> "Etiqueta o palabra clave"
                                    "ADDED_LAST_DAYS" -> "Días"
                                    else -> "Minutos"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onCreate(name.trim(), ruleType, ruleValue.trim()) },
                enabled = name.isNotBlank()
            ) { Text("Crear") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private fun ruleLabel(type: String, value: String): String = when (type) {
    "DURATION_GT_MIN" -> "> $value min"
    "DURATION_LT_MIN" -> "< $value min"
    "ADDED_LAST_DAYS" -> "Últimos $value días"
    "CATEGORY" -> "Categoría $value"
    "TAG" -> "Etiqueta «$value»"
    "UNWATCHED" -> "Sin reproducir"
    else -> value
}
