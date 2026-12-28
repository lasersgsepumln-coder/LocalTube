package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.backup.BackupOptions
import com.example.backup.IntegrityCheckResult
import com.example.data.db.BackupRecordEntity
import com.example.ui.components.GlassCard
import com.example.ui.util.formatBytes
import com.example.ui.util.formatShortDate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(
    backups: List<BackupRecordEntity>,
    onCreateBackup: (destUri: Uri, options: BackupOptions, mediaTreeUri: Uri?) -> Unit,
    onRestoreBackup: (sourceUri: Uri) -> Unit,
    onVerifyIntegrity: (BackupRecordEntity, (IntegrityCheckResult) -> Unit) -> Unit,
    onDeleteRecord: (BackupRecordEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var includePlaylists by remember { mutableStateOf(true) }
    var includeHistory by remember { mutableStateOf(true) }
    var includeFavorites by remember { mutableStateOf(true) }
    var includeSettings by remember { mutableStateOf(true) }
    var includeMetadata by remember { mutableStateOf(true) }
    var includeSmartCollections by remember { mutableStateOf(true) }
    var includeMediaFiles by remember { mutableStateOf(false) }

    var pendingMediaTreeUri by remember { mutableStateOf<Uri?>(null) }
    var verifyBanner by remember { mutableStateOf<String?>(null) }

    val currentOptions = BackupOptions(
        includePlaylists = includePlaylists,
        includeHistory = includeHistory,
        includeFavorites = includeFavorites,
        includeSettings = includeSettings,
        includeMetadata = includeMetadata,
        includeSmartCollections = includeSmartCollections,
        includeMediaFiles = includeMediaFiles
    )

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { destUri ->
        if (destUri != null) {
            onCreateBackup(destUri, currentOptions, if (includeMediaFiles) pendingMediaTreeUri else null)
        }
    }

    val mediaFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            pendingMediaTreeUri = treeUri
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
            createDocLauncher.launch("localtube_backup_full_$stamp.json")
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { srcUri ->
        if (srcUri != null) onRestoreBackup(srcUri)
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
                Column {
                    Text("localBackup", style = MaterialTheme.typography.headlineMedium)
                    Text("Respaldos locales y USB mediante SAF · Sin nube", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Usb, null, tint = MaterialTheme.colorScheme.tertiary)
                                Text("Almacenamiento interno, externo o USB-C", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                "• Respaldo de biblioteca: guarda playlists, historial, favoritos, configuraciones y metadatos en un archivo JSON ligero con firma SHA-256 (sin duplicar videos).\n" +
                                    "• Respaldo completo con archivos multimedia: además copia tus archivos de video a la carpeta elegida (por ejemplo un pendrive USB-C a USB-A).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Contenido del respaldo", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            BackupCheckRow("Metadatos de videos (títulos, etiquetas, categorías)", includeMetadata) { includeMetadata = it }
                            BackupCheckRow("Playlists y orden de videos", includePlaylists) { includePlaylists = it }
                            BackupCheckRow("Historial y progreso de reproducción", includeHistory) { includeHistory = it }
                            BackupCheckRow("Favoritos y Ver más tarde", includeFavorites) { includeFavorites = it }
                            BackupCheckRow("Colecciones inteligentes", includeSmartCollections) { includeSmartCollections = it }
                            BackupCheckRow("Configuraciones y personalización", includeSettings) { includeSettings = it }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            BackupCheckRow("Incluir archivos de video (copia completa)", includeMediaFiles) { includeMediaFiles = it }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (includeMediaFiles) {
                                    mediaFolderLauncher.launch(null)
                                } else {
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                    createDocLauncher.launch("localtube_backup_$stamp.json")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Backup, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Crear respaldo")
                        }
                        OutlinedButton(
                            onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Importar")
                        }
                    }
                }

                if (verifyBanner != null) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                verifyBanner!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                            )
                        }
                    }
                }

                item {
                    Text("Respaldos registrados (${backups.size})", style = MaterialTheme.typography.titleLarge)
                }

                if (backups.isEmpty()) {
                    item {
                        Text(
                            "Aún no has creado respaldos. Guarda uno en tu dispositivo o en una memoria USB.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(backups, key = { it.id }) { rec ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rec.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${formatShortDate(rec.createdAtMs)} · ${formatBytes(rec.sizeBytes)} · ${if (rec.includesMedia) "Completo" else "Biblioteca"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteRecord(rec) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Eliminar registro", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = {
                                        onVerifyIntegrity(rec) { res ->
                                            verifyBanner = "${rec.name}: ${res.summary}"
                                        }
                                    }) {
                                        Icon(Icons.Rounded.VerifiedUser, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Comprobar integridad")
                                    }
                                    TextButton(onClick = { onRestoreBackup(Uri.parse(rec.destinationUri)) }) {
                                        Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Restaurar")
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
private fun BackupCheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
