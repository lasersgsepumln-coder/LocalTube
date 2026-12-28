package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ai.GeminiModels
import com.example.data.db.ChatMessageEntity
import com.example.data.db.ChatSessionEntity
import com.example.ui.components.GlassCard
import com.example.ui.viewmodel.AiStreamState
import org.json.JSONObject

@Composable
fun LocalAiScreen(
    aiMode: String, // "GEMINI" or "OFFLINE"
    selectedModelName: String,
    messages: List<ChatMessageEntity>,
    sessions: List<ChatSessionEntity>,
    streamState: AiStreamState,
    onSwitchMode: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectSession: (ChatSessionEntity) -> Unit,
    onDeleteSession: (ChatSessionEntity) -> Unit,
    onSendMessage: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onConfirmOfflineAction: (ChatMessageEntity) -> Unit,
    onCancelOfflineAction: (ChatMessageEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    val isOffline = aiMode == "OFFLINE"
    val accent by animateColorAsState(
        targetValue = if (isOffline) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
        label = "aiAccent"
    )
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 80.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("localAI", style = MaterialTheme.typography.headlineLarge)
                Text(
                    if (isOffline) "Bot local de órdenes · Sin red" else "Gemini API en tiempo real",
                    style = MaterialTheme.typography.bodySmall,
                    color = accent
                )
            }
            Row {
                IconButton(onClick = { showHistoryDialog = true }) {
                    Icon(Icons.Rounded.History, "Historial de conversaciones")
                }
                IconButton(onClick = onNewChat, modifier = Modifier.testTag("ai_new_chat_button")) {
                    Icon(Icons.Rounded.AddComment, "Nueva conversación")
                }
            }
        }

        // Visible Mode Switch Card: Chat Gemini vs AI Offline
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            borderColor = accent.copy(alpha = 0.55f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ModeTogglePill(
                    selected = !isOffline,
                    title = "Chat Gemini",
                    subtitle = "Online · Streaming",
                    icon = Icons.Rounded.AutoAwesome,
                    activeColor = MaterialTheme.colorScheme.primary,
                    onClick = { onSwitchMode("GEMINI") },
                    modifier = Modifier.weight(1f).testTag("ai_mode_gemini")
                )
                ModeTogglePill(
                    selected = isOffline,
                    title = "AI Offline",
                    subtitle = "Bot local · 0 red",
                    icon = Icons.Rounded.WifiOff,
                    activeColor = MaterialTheme.colorScheme.tertiary,
                    onClick = { onSwitchMode("OFFLINE") },
                    modifier = Modifier.weight(1f).testTag("ai_mode_offline")
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Distinct Banner for Offline Mode vs Model selector for Gemini
        if (isOffline) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Terminal, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                    Text(
                        "Modo AI Offline activado — Ejecuta órdenes locales sin conectarse a Internet ni a Gemini.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        } else {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                FilterChip(
                    selected = true,
                    onClick = { modelMenuExpanded = true },
                    label = {
                        Text(
                            GeminiModels.AVAILABLE.firstOrNull { it.first == selectedModelName }?.second
                                ?: selectedModelName
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp)) }
                )
                DropdownMenu(expanded = modelMenuExpanded, onDismissRequest = { modelMenuExpanded = false }) {
                    GeminiModels.AVAILABLE.forEach { (id, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                onSelectModel(id)
                                modelMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // Conversation Messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && streamState is AiStreamState.Idle) {
                item {
                    AiEmptyState(
                        isOffline = isOffline,
                        onQuickPrompt = { prompt -> onSendMessage(prompt) }
                    )
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    isOffline = isOffline,
                    onConfirmAction = { onConfirmOfflineAction(msg) },
                    onCancelAction = { onCancelOfflineAction(msg) }
                )
            }

            when (streamState) {
                is AiStreamState.Loading -> {
                    item {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
                            Text("Generando respuesta con Gemini...", style = MaterialTheme.typography.bodySmall, color = accent)
                        }
                    }
                }
                is AiStreamState.Streaming -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = streamState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp).widthIn(max = 310.dp)
                            )
                        }
                    }
                }
                is AiStreamState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = streamState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                AiStreamState.Idle -> Unit
            }
        }

        // Quick command chips in Offline mode
        if (isOffline) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Estadísticas",
                    "Videos recientes",
                    "Duplicados",
                    "Ordena por duración",
                    "Ayuda"
                ).forEach { cmd ->
                    FilterChip(
                        selected = false,
                        onClick = { onSendMessage(cmd) },
                        label = { Text(cmd) }
                    )
                }
            }
        }

        // Composer Row
        val isGenerating = streamState is AiStreamState.Loading || streamState is AiStreamState.Streaming
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        if (isOffline) "Escribe una orden local..." else "Pregunta lo que quieras a Gemini..."
                    )
                },
                maxLines = 3,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1f).testTag("ai_prompt_input")
            )
            if (isGenerating && !isOffline) {
                IconButton(
                    onClick = onStopGeneration,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error)
                        .testTag("ai_stop_button")
                ) {
                    Icon(Icons.Rounded.Stop, "Detener generación", tint = Color.White)
                }
            } else {
                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendMessage(inputText)
                            inputText = ""
                        }
                    },
                    enabled = inputText.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (inputText.isNotBlank()) accent else MaterialTheme.colorScheme.surfaceContainerHighest)
                        .testTag("ai_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, "Enviar", tint = if (inputText.isNotBlank()) Color(0xFF0A0614) else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("Historial (${if (isOffline) "AI Offline" else "Gemini"})") },
            text = {
                if (sessions.isEmpty()) {
                    Text("Aún no tienes conversaciones guardadas en este modo.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sessions, key = { it.id }) { s ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                    onSelectSession(s)
                                    showHistoryDialog = false
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(s.title, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    IconButton(onClick = { onDeleteSession(s) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Eliminar chat", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onNewChat(); showHistoryDialog = false }) { Text("Nueva") }
            },
            dismissButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("Cerrar") }
            }
        )
    }
}

@Composable
private fun ModeTogglePill(
    selected: Boolean,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) activeColor.copy(alpha = 0.22f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, activeColor.copy(alpha = 0.65f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, null, tint = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessageEntity,
    isOffline: Boolean,
    onConfirmAction: () -> Unit,
    onCancelAction: () -> Unit
) {
    val isUser = message.role == "user"
    val accent = if (isOffline) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val actionLabel = remember(message.pendingActionJson) {
        message.pendingActionJson?.let {
            runCatching { JSONObject(it).optString("label", "Confirmar") }.getOrNull()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = if (isUser) {
                RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
            } else {
                RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
            },
            color = if (isUser) accent.copy(alpha = 0.26f) else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, if (isUser) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(14.dp).widthIn(max = 310.dp)) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (message.pendingActionJson != null && !actionLabel.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onConfirmAction,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sí, ejecutar")
                        }
                        OutlinedButton(
                            onClick = onCancelAction,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("No")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiEmptyState(
    isOffline: Boolean,
    onQuickPrompt: (String) -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_localai_orb_1798446015138) else null
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AsyncImage(
            model = R.drawable.img_localai_orb_1798446015138,
            contentDescription = "localAI",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(92.dp).clip(CircleShape)
        )
        Text(
            text = if (isOffline) "Bot local listo sin conexión" else "¿En qué te ayudo hoy?",
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = if (isOffline) {
                "Ejecuta órdenes reales sobre tu biblioteca local sin enviar datos a Internet."
            } else {
                "Conversa con Gemini API con respuestas en streaming e historial persistente."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val suggestions = if (isOffline) {
            listOf(
                "Organiza mis videos de música en una playlist",
                "Encuentra archivos duplicados",
                "Estadísticas de mi biblioteca"
            )
        } else {
            listOf(
                "Dame 5 ideas de playlists para organizar mis videos locales",
                "Resume las ventajas de gestionar mi biblioteca sin conexión",
                "Explícame cómo crear una buena rutina de aprendizaje con videos"
            )
        }
        suggestions.forEach { s ->
            GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onQuickPrompt(s) }) {
                Text(s, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
            }
        }
    }
}
