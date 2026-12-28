package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.LinkedFolderEntity
import com.example.data.db.VideoEntity
import com.example.data.preferences.LocalTubePreferences
import com.example.data.repository.DuplicateGroup
import com.example.ui.components.EmptyLibraryCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GridVideoCard
import com.example.ui.components.ListVideoRow
import com.example.ui.util.formatBytes

private enum class LibraryFilter(val label: String) {
    ALL("Todos"),
    FAVORITES("Favoritos"),
    RECENT("Recientes"),
    WATCH_LATER("Ver más tarde"),
    UNFINISHED("Sin terminar"),
    IMPORTED("Importados")
}

private enum class SortOrder(val label: String) {
    DATE("Fecha"),
    NAME("Nombre"),
    DURATION("Duración")
}

@Composable
fun ExploreScreen(
    videos: List<VideoEntity>,
    linkedFolders: List<LinkedFolderEntity>,
    duplicateGroups: List<DuplicateGroup>,
    preferences: LocalTubePreferences,
    onImportVideos: (copyToInternal: Boolean) -> Unit,
    onLinkFolder: () -> Unit,
    onRescanFolder: (LinkedFolderEntity) -> Unit,
    onDeleteFolder: (LinkedFolderEntity) -> Unit,
    onCleanDuplicateGroup: (DuplicateGroup) -> Unit,
    onToggleGridView: () -> Unit,
    onPlayVideo: (VideoEntity, List<VideoEntity>) -> Unit,
    onToggleFavorite: (VideoEntity) -> Unit,
    onToggleWatchLater: (VideoEntity) -> Unit,
    onEditVideo: (VideoEntity) -> Unit,
    onAddToPlaylist: (VideoEntity) -> Unit,
    onDeleteVideo: (VideoEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    var sortOrder by remember { mutableStateOf(SortOrder.DATE) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var copyToInternal by remember { mutableStateOf(false) }
    var showDuplicatesDialog by remember { mutableStateOf(false) }
    var showFoldersDialog by remember { mutableStateOf(false) }

    val duplicateIds = remember(duplicateGroups) {
        duplicateGroups.flatMap { g -> g.videos.map { it.id } }.toSet()
    }

    val filteredVideos = remember(videos, searchQuery, activeFilter, sortOrder) {
        val base = when (activeFilter) {
            LibraryFilter.ALL -> videos
            LibraryFilter.FAVORITES -> videos.filter { it.isFavorite }
            LibraryFilter.RECENT -> videos.sortedByDescending { it.addedAtMs }.take(30)
            LibraryFilter.WATCH_LATER -> videos.filter { it.isWatchLater }
            LibraryFilter.UNFINISHED -> videos.filter { it.isUnfinished }
            LibraryFilter.IMPORTED -> videos.filter { it.isInternalCopy || it.category.equals("Importados", true) }
        }
        val searched = if (searchQuery.isBlank()) base else {
            val q = searchQuery.trim().lowercase()
            base.filter {
                it.title.lowercase().contains(q) ||
                    it.category.lowercase().contains(q) ||
                    it.tagsCsv.lowercase().contains(q) ||
                    it.originalFileName.lowercase().contains(q)
            }
        }
        when (sortOrder) {
            SortOrder.DATE -> searched.sortedByDescending { it.customDateMs }
            SortOrder.NAME -> searched.sortedBy { it.title.lowercase() }
            SortOrder.DURATION -> searched.sortedByDescending { it.durationMs }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Explorar", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "${videos.size} video(s) · ${linkedFolders.size} carpeta(s) vinculada(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = { showFoldersDialog = true }) {
                        Icon(Icons.Rounded.Folder, contentDescription = "Carpetas vinculadas")
                    }
                    IconButton(onClick = onToggleGridView) {
                        Icon(
                            if (preferences.isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = "Cambiar vista"
                        )
                    }
                    IconButton(onClick = { sortMenuExpanded = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Ordenar")
                    }
                    DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                        SortOrder.entries.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text("Ordenar por ${opt.label}${if (sortOrder == opt) " ✓" else ""}") },
                                onClick = { sortOrder = opt; sortMenuExpanded = false }
                            )
                        }
                    }
                }
            }
        }

        // Import & Link quick actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { showImportDialog = true },
                    modifier = Modifier.weight(1f).testTag("explore_import_button")
                ) {
                    Icon(Icons.Rounded.VideoLibrary, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Importar")
                }
                OutlinedButton(
                    onClick = onLinkFolder,
                    modifier = Modifier.weight(1f).testTag("explore_link_folder_button")
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Vincular carpeta")
                }
            }
        }

        // Search box
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar por nombre, etiqueta o categoría...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, "Limpiar búsqueda")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
        }

        // Category filters
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryFilter.entries.forEach { f ->
                    FilterChip(
                        selected = activeFilter == f,
                        onClick = { activeFilter = f },
                        label = { Text(f.label) }
                    )
                }
            }
        }

        // Duplicate warning banner
        if (duplicateGroups.isNotEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
                    onClick = { showDuplicatesDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.FileCopy, null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${duplicateGroups.size} grupo(s) de archivos duplicados detectados",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text("Toca para revisar y limpiar sin borrar tus originales.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (filteredVideos.isEmpty()) {
            item {
                EmptyLibraryCard(
                    title = if (videos.isEmpty()) "Sin videos todavía" else "Sin resultados",
                    subtitle = if (videos.isEmpty()) "Usa «Importar» o «Vincular carpeta» para añadir archivos multimedia locales de tu dispositivo." else "Prueba con otro filtro o búsqueda.",
                    primaryActionLabel = "Importar videos",
                    onPrimaryAction = { showImportDialog = true },
                    secondaryActionLabel = "Vincular carpeta",
                    onSecondaryAction = onLinkFolder
                )
            }
        } else if (preferences.isGridView) {
            val cols = preferences.gridColumns.coerceIn(1, 3)
            val rows = filteredVideos.chunked(cols)
            items(rows.size) { rowIndex ->
                val rowItems = rows[rowIndex]
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { vid ->
                        GridVideoCard(
                            video = vid,
                            isDuplicate = vid.id in duplicateIds,
                            onPlay = { onPlayVideo(vid, filteredVideos) },
                            onToggleFavorite = { onToggleFavorite(vid) },
                            onToggleWatchLater = { onToggleWatchLater(vid) },
                            onAddToPlaylist = { onAddToPlaylist(vid) },
                            onEdit = { onEditVideo(vid) },
                            onDelete = { onDeleteVideo(vid) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(cols - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(filteredVideos, key = { it.id }) { vid ->
                ListVideoRow(
                    video = vid,
                    isDuplicate = vid.id in duplicateIds,
                    onPlay = { onPlayVideo(vid, filteredVideos) },
                    onToggleFavorite = { onToggleFavorite(vid) },
                    onToggleWatchLater = { onToggleWatchLater(vid) },
                    onAddToPlaylist = { onAddToPlaylist(vid) },
                    onEdit = { onEditVideo(vid) },
                    onDelete = { onDeleteVideo(vid) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Importar videos locales") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Selecciona uno o varios videos desde el selector seguro de Android. No necesitamos permisos amplios de almacenamiento.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = copyToInternal, onCheckedChange = { copyToInternal = it })
                        Column {
                            Text("Copiar a la biblioteca interna", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Si lo desactivas, se vincula sin duplicar espacio en tu dispositivo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showImportDialog = false
                    onImportVideos(copyToInternal)
                }) {
                    Text("Elegir videos")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showFoldersDialog) {
        AlertDialog(
            onDismissRequest = { showFoldersDialog = false },
            title = { Text("Carpetas vinculadas") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (linkedFolders.isEmpty()) {
                        Text("No has vinculado carpetas todavía. Vincula una carpeta para indexar sus videos sin duplicarlos.")
                    } else {
                        linkedFolders.forEach { folder ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(folder.displayName, fontWeight = FontWeight.SemiBold)
                                        Text("${folder.videoCount} videos", style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = { onRescanFolder(folder) }) {
                                        Icon(Icons.Rounded.Refresh, "Re-escanear")
                                    }
                                    IconButton(onClick = { onDeleteFolder(folder) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Desvincular", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showFoldersDialog = false; onLinkFolder() }) { Text("Vincular otra") }
            },
            dismissButton = {
                TextButton(onClick = { showFoldersDialog = false }) { Text("Cerrar") }
            }
        )
    }

    if (showDuplicatesDialog) {
        AlertDialog(
            onDismissRequest = { showDuplicatesDialog = false },
            title = { Text("Archivos duplicados detectados") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    duplicateGroups.forEach { group ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(group.videos.first().title, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${group.videos.size} copias · ${formatBytes(group.videos.first().fileSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(Modifier.height(6.dp))
                                TextButton(onClick = { onCleanDuplicateGroup(group) }) {
                                    Text("Conservar solo 1 registro", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDuplicatesDialog = false }) { Text("Cerrar") } }
        )
    }
}
