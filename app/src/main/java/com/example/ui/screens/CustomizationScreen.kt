package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.preferences.HomeSection
import com.example.data.preferences.LocalTubePreferences
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTubeMark
import com.example.ui.theme.AccentPreset

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizationScreen(
    preferences: LocalTubePreferences,
    onUpdate: ((LocalTubePreferences) -> LocalTubePreferences) -> Unit,
    onToggleHomeSection: (HomeSection) -> Unit,
    onMoveHomeSection: (Int, Int) -> Unit,
    onMoveTab: (Int, Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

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
                    Text("Personalización", style = MaterialTheme.typography.headlineMedium)
                    Text("Todos los ajustes se guardan localmente", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // APARIENCIA
                item { Text("Apariencia", style = MaterialTheme.typography.titleLarge) }
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Tema", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("dark" to "Oscuro", "light" to "Claro", "auto" to "Auto").forEach { (k, lbl) ->
                                    FilterChip(
                                        selected = preferences.themeMode == k,
                                        onClick = { onUpdate { it.copy(themeMode = k) } },
                                        label = { Text(lbl) }
                                    )
                                }
                            }

                            Text("Color de acento", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                AccentPreset.entries.forEach { preset ->
                                    val selected = preferences.accentKey == preset.key
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable { onUpdate { it.copy(accentKey = preset.key) } }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(preset.primaryDark)
                                                .border(
                                                    width = if (selected) 3.dp else 1.dp,
                                                    color = if (selected) Color.White else Color.Transparent,
                                                    shape = CircleShape
                                                )
                                        )
                                        Text(preset.label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            Text("Fondo de inicio", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("obsidian" to "Obsidiana", "nebula" to "Nebulosa", "midnight" to "Medianoche", "minimal" to "Minimal").forEach { (k, lbl) ->
                                    FilterChip(
                                        selected = preferences.backgroundKey == k,
                                        onClick = { onUpdate { it.copy(backgroundKey = k) } },
                                        label = { Text(lbl) }
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Efecto Glass y transparencias", style = MaterialTheme.typography.titleSmall)
                                    Text("Tarjetas translúcidas sobre el fondo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = preferences.glassEnabled, onCheckedChange = { v -> onUpdate { it.copy(glassEnabled = v) } })
                            }

                            Text("Intensidad de desenfoque: ${(preferences.blurIntensity * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                            Slider(
                                value = preferences.blurIntensity,
                                onValueChange = { v -> onUpdate { it.copy(blurIntensity = v) } },
                                valueRange = 0.1f..1.0f
                            )

                            Text("Radio de esquinas: ${preferences.cornerRadiusDp} dp", style = MaterialTheme.typography.bodySmall)
                            Slider(
                                value = preferences.cornerRadiusDp.toFloat(),
                                onValueChange = { v -> onUpdate { it.copy(cornerRadiusDp = v.toInt()) } },
                                valueRange = 8f..28f
                            )
                        }
                    }
                }

                // IDENTIDAD
                item { Text("Identidad", style = MaterialTheme.typography.titleLarge) }
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Logo alternativo", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                listOf("ring_play" to "Anillo", "pulse_disc" to "Disco", "prism_play" to "Prisma").forEach { (key, lbl) ->
                                    val sel = preferences.logoVariant == key
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f).clickable { onUpdate { it.copy(logoVariant = key) } }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            LocalTubeMark(size = 34.dp, variant = key)
                                            Text(lbl, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text("Animaciones suaves", modifier = Modifier.weight(1f))
                                Switch(checked = preferences.animationsEnabled, onCheckedChange = { v -> onUpdate { it.copy(animationsEnabled = v) } })
                            }
                        }
                    }
                }

                // INTERFAZ
                item { Text("Interfaz y secciones de Inicio", style = MaterialTheme.typography.titleLarge) }
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Tamaño de miniaturas", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("compact" to "Compacta", "normal" to "Normal", "large" to "Grande").forEach { (k, lbl) ->
                                    FilterChip(
                                        selected = preferences.thumbnailSize == k,
                                        onClick = { onUpdate { it.copy(thumbnailSize = k) } },
                                        label = { Text(lbl) }
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text("Vista de cuadrícula en Explorar", modifier = Modifier.weight(1f))
                                Switch(checked = preferences.isGridView, onCheckedChange = { v -> onUpdate { it.copy(isGridView = v) } })
                            }
                            Text("Columnas: ${preferences.gridColumns}", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1, 2, 3).forEach { cols ->
                                    FilterChip(
                                        selected = preferences.gridColumns == cols,
                                        onClick = { onUpdate { it.copy(gridColumns = cols) } },
                                        label = { Text("$cols col.") }
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Orden y visibilidad en Inicio", style = MaterialTheme.typography.titleSmall)
                            preferences.homeSectionOrder.forEachIndexed { idx, section ->
                                val visible = section.key !in preferences.hiddenHomeSections
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(section.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    IconButton(onClick = { onToggleHomeSection(section) }) {
                                        Icon(if (visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, "Mostrar/Ocultar")
                                    }
                                    IconButton(onClick = { onMoveHomeSection(idx, idx - 1) }, enabled = idx > 0) {
                                        Icon(Icons.Rounded.ArrowUpward, "Subir")
                                    }
                                    IconButton(onClick = { onMoveHomeSection(idx, idx + 1) }, enabled = idx < preferences.homeSectionOrder.lastIndex) {
                                        Icon(Icons.Rounded.ArrowDownward, "Bajar")
                                    }
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Text("Orden de la barra inferior", style = MaterialTheme.typography.titleSmall)
                            preferences.tabOrder.forEachIndexed { idx, tab ->
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${idx + 1}. ${tab.label}", modifier = Modifier.weight(1f))
                                    IconButton(onClick = { onMoveTab(idx, idx - 1) }, enabled = idx > 0) {
                                        Icon(Icons.Rounded.ArrowUpward, "Subir pestaña")
                                    }
                                    IconButton(onClick = { onMoveTab(idx, idx + 1) }, enabled = idx < preferences.tabOrder.lastIndex) {
                                        Icon(Icons.Rounded.ArrowDownward, "Bajar pestaña")
                                    }
                                }
                            }
                        }
                    }
                }

                // REPRODUCTOR
                item { Text("Reproductor", style = MaterialTheme.typography.titleLarge) }
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Velocidad predeterminada", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                                    FilterChip(
                                        selected = preferences.defaultSpeed == sp,
                                        onClick = { onUpdate { it.copy(defaultSpeed = sp) } },
                                        label = { Text("${sp}x") }
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Reproducción automática del siguiente", modifier = Modifier.weight(1f))
                                Switch(checked = preferences.autoPlayNext, onCheckedChange = { v -> onUpdate { it.copy(autoPlayNext = v) } })
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Subtítulos activados por defecto", modifier = Modifier.weight(1f))
                                Switch(checked = preferences.subtitlesEnabled, onCheckedChange = { v -> onUpdate { it.copy(subtitlesEnabled = v) } })
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Mostrar mini reproductor", modifier = Modifier.weight(1f))
                                Switch(checked = preferences.miniPlayerEnabled, onCheckedChange = { v -> onUpdate { it.copy(miniPlayerEnabled = v) } })
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Reproducción en segundo plano", modifier = Modifier.weight(1f))
                                Switch(checked = preferences.backgroundPlayEnabled, onCheckedChange = { v -> onUpdate { it.copy(backgroundPlayEnabled = v) } })
                            }
                        }
                    }
                }
            }
        }
    }
}
