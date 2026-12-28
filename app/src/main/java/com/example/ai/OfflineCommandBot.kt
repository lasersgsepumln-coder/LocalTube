package com.example.ai

import com.example.data.db.VideoEntity
import com.example.data.repository.LocalTubeRepository
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

data class OfflineBotResponse(
    val replyText: String,
    val pendingActionJson: String? = null,
    val sortRequest: String? = null, // Optional UI signal
    val navigateToTab: String? = null
)

/**
 * 100% local, offline command interpreter for localTube.
 * NEVER accesses the internet and NEVER calls Gemini API.
 */
class OfflineCommandBot(
    private val repository: LocalTubeRepository
) {
    private fun normalize(text: String): String {
        val noAccents = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return noAccents.trim()
    }

    suspend fun handleCommand(input: String, pendingActionJson: String?): OfflineBotResponse {
        val norm = normalize(input)
        val videos = repository.getAllVideosOnce()

        // 1. Handle confirmation / cancellation of a previous pending action
        if (pendingActionJson != null) {
            val isYes = norm in setOf("si", "yes", "ok", "dale", "hazlo", "confirmo", "confirmar", "aceptar", "claro", "por supuesto")
            val isNo = norm in setOf("no", "cancelar", "cancel", "mejor no", "olvidalo", "detener")
            if (isYes) {
                return executePendingAction(pendingActionJson)
            }
            if (isNo) {
                return OfflineBotResponse("Operación cancelada. No se realizó ningún cambio en tu biblioteca.")
            }
        }

        // 2. Help / greeting
        if (norm in setOf("hola", "ayuda", "help", "comandos", "que puedes hacer", "hi")) {
            return OfflineBotResponse(
                "Soy el bot local de órdenes de localTube (sin conexión a Internet).\n\n" +
                    "Puedes escribir órdenes como:\n" +
                    "• «Organiza mis videos de Minecraft en una playlist»\n" +
                    "• «Crea una playlist llamada Favoritos Nocturnos»\n" +
                    "• «Busca videos de cocina»\n" +
                    "• «Ordena mis videos por duración»\n" +
                    "• «Muestra videos recientes» o «sin terminar»\n" +
                    "• «Marca como favoritos los videos de música»\n" +
                    "• «Encuentra archivos duplicados»\n" +
                    "• «Crea una colección de más de 15 minutos»\n" +
                    "• «Estadísticas de mi biblioteca»\n" +
                    "• «Elimina los videos duplicados» (te pediré confirmación antes)"
            )
        }

        // 3. Stats / library info
        if (norm.contains("estadistica") || norm.contains("resumen") || norm.contains("cuantos videos") || norm.contains("espacio") || norm.contains("info de la biblioteca")) {
            val playlists = repository.getPlaylistsOnce()
            val favCount = videos.count { it.isFavorite }
            val totalSizeMb = videos.sumOf { it.fileSizeBytes } / (1024.0 * 1024.0)
            val totalDurMin = videos.sumOf { it.durationMs } / 60000L
            val dupGroups = LocalTubeRepository.findDuplicates(videos)
            return OfflineBotResponse(
                "Resumen local de tu biblioteca:\n" +
                    "• Videos totales: ${videos.size}\n" +
                    "• Playlists creadas: ${playlists.size}\n" +
                    "• Favoritos: $favCount\n" +
                    "• Duración acumulada: ${totalDurMin} min\n" +
                    "• Espacio indexado: ${"%.1f".format(totalSizeMb)} MB\n" +
                    "• Grupos duplicados detectados: ${dupGroups.size}"
            )
        }

        // 4. Find duplicates
        if (norm.contains("duplicad") || norm.contains("repetid")) {
            val dupGroups = LocalTubeRepository.findDuplicates(videos)
            if (dupGroups.isEmpty()) {
                return OfflineBotResponse("Excelente: no he encontrado archivos duplicados en tu biblioteca local.")
            }
            val extraIds = dupGroups.flatMap { it.videos.drop(1).map { v -> v.id } }
            val listText = dupGroups.take(5).joinToString("\n") { g ->
                "• ${g.videos.first().title} (${g.videos.size} copias)"
            }
            val isDeleteRequest = norm.contains("elimin") || norm.contains("borr") || norm.contains("quit")
            return if (isDeleteRequest) {
                val action = JSONObject().apply {
                    put("type", "DELETE_VIDEOS")
                    put("videoIds", JSONArray(extraIds))
                    put("label", "Eliminar ${extraIds.size} copias duplicadas")
                }.toString()
                OfflineBotResponse(
                    "He encontrado ${dupGroups.size} grupos duplicados (${extraIds.size} copias extra):\n$listText\n\n" +
                        "Esta es una acción destructiva (solo quita el registro interno, no toca tus archivos originales si están vinculados). ¿Confirmas eliminar las copias duplicadas?",
                    pendingActionJson = action
                )
            } else {
                OfflineBotResponse(
                    "He encontrado ${dupGroups.size} grupos de archivos repetidos:\n$listText\n\n" +
                        "Puedes decirme «Elimina los videos duplicados» o gestionarlos desde la pestaña Explorar."
                )
            }
        }

        // 5. Smart collection creation
        if (norm.contains("coleccion")) {
            val minMatch = Regex("(\\d+)\\s*(?:min|minuto)").find(norm)
            if (minMatch != null) {
                val minutes = minMatch.groupValues[1].toIntOrNull() ?: 10
                val isLess = norm.contains("menos") || norm.contains("corto")
                val ruleType = if (isLess) "DURATION_LT_MIN" else "DURATION_GT_MIN"
                val name = if (isLess) "Menos de $minutes min" else "Más de $minutes min"
                repository.addSmartCollection(name, ruleType, minutes.toString(), if (isLess) "bolt" else "schedule")
                return OfflineBotResponse("Colección inteligente «$name» creada correctamente. Se actualizará automáticamente según tu biblioteca.")
            }
            val tagMatch = Regex("(?:de|con|sobre|etiqueta)\\s+([a-z0-9 ]{2,24})").find(norm)
            val keyword = tagMatch?.groupValues?.get(1)?.trim()
            if (!keyword.isNullOrBlank()) {
                val cleanName = keyword.replaceFirstChar { it.uppercase() }
                repository.addSmartCollection(cleanName, "TAG", keyword, "label")
                return OfflineBotResponse("Colección inteligente «$cleanName» creada para agrupar videos relacionados con «$keyword».")
            }
        }

        // 6. Organize keyword videos into a playlist (classic example from prompt!)
        val organizeMatch = Regex("(?:organiza|agrupa|mete|pon|agrega|anade).*?(?:videos de|sobre|con|de)\\s+([a-z0-9 _-]{2,28})\\s+(?:en|a)\\s+(?:una )?playlist").find(norm)
        if (organizeMatch != null) {
            val keyword = organizeMatch.groupValues[1].trim()
            val matches = filterVideosByKeyword(videos, keyword)
            if (matches.isEmpty()) {
                return OfflineBotResponse("He buscado videos relacionados con «$keyword», pero no encontré coincidencias en tu biblioteca local.")
            }
            val plName = keyword.replaceFirstChar { it.uppercase() }
            val action = JSONObject().apply {
                put("type", "CREATE_PLAYLIST_WITH_VIDEOS")
                put("name", plName)
                put("videoIds", JSONArray(matches.map { it.id }))
                put("label", "Crear playlist «$plName» (${matches.size} videos)")
            }.toString()
            return OfflineBotResponse(
                "He encontrado ${matches.size} ${if (matches.size == 1) "video relacionado" else "videos relacionados"} con «$plName». ¿Quieres que cree una playlist con ellos?",
                pendingActionJson = action
            )
        }

        // 7. Explicit playlist creation
        val createPlMatch = Regex("(?:crea|crear|nueva).*?playlist\\s+(?:llamada\\s+|de\\s+)?([a-z0-9 _-]{2,32})").find(norm)
        if (createPlMatch != null) {
            val rawName = createPlMatch.groupValues[1].trim()
            val plName = rawName.replaceFirstChar { it.uppercase() }
            val matches = filterVideosByKeyword(videos, rawName)
            if (matches.isNotEmpty()) {
                val action = JSONObject().apply {
                    put("type", "CREATE_PLAYLIST_WITH_VIDEOS")
                    put("name", plName)
                    put("videoIds", JSONArray(matches.map { it.id }))
                    put("label", "Crear «$plName» con ${matches.size} videos")
                }.toString()
                return OfflineBotResponse(
                    "Encontré ${matches.size} videos relacionados con «$plName». ¿Quieres que cree la playlist y los añada automáticamente?",
                    pendingActionJson = action
                )
            } else {
                repository.createPlaylist(plName)
                return OfflineBotResponse("Playlist «$plName» creada correctamente (vacía, lista para añadir videos).")
            }
        }

        // 8. Mark as favorite
        if (norm.contains("favorit")) {
            if (norm.contains("marca") || norm.contains("pon") || norm.contains("agrega") || norm.contains("anade")) {
                val kwMatch = Regex("(?:de|sobre|llamado|con)\\s+([a-z0-9 _-]{2,24})").find(norm)
                val kw = kwMatch?.groupValues?.get(1)?.trim()
                if (!kw.isNullOrBlank()) {
                    val matches = filterVideosByKeyword(videos, kw)
                    if (matches.isEmpty()) {
                        return OfflineBotResponse("No encontré videos que coincidan con «$kw» para marcar como favoritos.")
                    }
                    matches.forEach { repository.setFavorite(it.id, true) }
                    return OfflineBotResponse("Listo: he marcado ${matches.size} video(s) relacionados con «$kw» como favoritos.")
                }
            } else {
                val favs = videos.filter { it.isFavorite }
                return if (favs.isEmpty()) {
                    OfflineBotResponse("Todavía no tienes videos marcados como favoritos.")
                } else {
                    OfflineBotResponse(
                        "Tienes ${favs.size} video(s) favoritos:\n" +
                            favs.take(8).joinToString("\n") { "• ${it.title}" }
                    )
                }
            }
        }

        // 9. Change category
        val catMatch = Regex("(?:categoria|cambia categoria).*?([a-z0-9 _-]{2,24})\\s+(?:a|como)\\s+([a-z0-9 _-]{2,24})").find(norm)
        if (catMatch != null) {
            val kw = catMatch.groupValues[1].trim()
            val targetCat = catMatch.groupValues[2].trim().replaceFirstChar { it.uppercase() }
            val matches = filterVideosByKeyword(videos, kw)
            if (matches.isEmpty()) {
                return OfflineBotResponse("No encontré videos relacionados con «$kw».")
            }
            matches.forEach { repository.setCategory(it.id, targetCat) }
            return OfflineBotResponse("Categoría actualizada a «$targetCat» en ${matches.size} video(s).")
        }

        // 10. Sort requests
        if (norm.contains("ordena") || norm.contains("ordenar")) {
            return when {
                norm.contains("duracion") || norm.contains("largo") || norm.contains("corto") -> {
                    val sorted = videos.sortedByDescending { it.durationMs }.take(6)
                    val summary = if (sorted.isEmpty()) "Tu biblioteca está vacía." else sorted.joinToString("\n") { "• ${it.title} (${formatDuration(it.durationMs)})" }
                    OfflineBotResponse("Videos ordenados por duración (mayor a menor):\n$summary", sortRequest = "DURATION")
                }
                norm.contains("nombre") || norm.contains("alfabetic") || norm.contains("a-z") -> {
                    val sorted = videos.sortedBy { it.title.lowercase() }.take(6)
                    val summary = if (sorted.isEmpty()) "Tu biblioteca está vacía." else sorted.joinToString("\n") { "• ${it.title}" }
                    OfflineBotResponse("Videos ordenados por nombre:\n$summary", sortRequest = "NAME")
                }
                else -> {
                    val sorted = videos.sortedByDescending { it.addedAtMs }.take(6)
                    val summary = if (sorted.isEmpty()) "Tu biblioteca está vacía." else sorted.joinToString("\n") { "• ${it.title}" }
                    OfflineBotResponse("Videos ordenados por fecha más reciente:\n$summary", sortRequest = "DATE")
                }
            }
        }

        // 11. Recent or unfinished
        if (norm.contains("reciente") || norm.contains("ultimos") || norm.contains("nuevos")) {
            val recent = videos.sortedByDescending { it.addedAtMs }.take(8)
            return if (recent.isEmpty()) {
                OfflineBotResponse("Aún no has importado videos locales. Ve a Explorar para añadir videos desde tu dispositivo.")
            } else {
                OfflineBotResponse("Videos añadidos recientemente:\n" + recent.joinToString("\n") { "• ${it.title} (${it.category})" })
            }
        }

        if (norm.contains("sin terminar") || norm.contains("pendiente") || norm.contains("continuar")) {
            val unfinished = videos.filter { it.isUnfinished }
            return if (unfinished.isEmpty()) {
                OfflineBotResponse("No tienes videos sin terminar en este momento.")
            } else {
                OfflineBotResponse("Videos sin terminar:\n" + unfinished.take(8).joinToString("\n") { "• ${it.title} (${(it.progressFraction * 100).toInt()}%)" })
            }
        }

        // 12. Search videos
        val searchMatch = Regex("(?:busca|buscar|encuentra|muestra|lista).*?(?:videos de|video|videos|sobre|llamado)?\\s+([a-z0-9 _-]{2,28})").find(norm)
        if (searchMatch != null && (norm.startsWith("busca") || norm.startsWith("encuentra") || norm.startsWith("muestra"))) {
            val kw = searchMatch.groupValues[1].trim()
            val matches = filterVideosByKeyword(videos, kw)
            return if (matches.isEmpty()) {
                OfflineBotResponse("No encontré videos locales que coincidan con «$kw».")
            } else {
                OfflineBotResponse(
                    "Encontré ${matches.size} video(s) para «$kw»:\n" +
                        matches.take(8).joinToString("\n") { "• ${it.title} — ${formatDuration(it.durationMs)} (${it.category})" }
                )
            }
        }

        // 13. Destructive delete command always asks confirmation
        if (norm.contains("elimina") || norm.contains("borra")) {
            val kwMatch = Regex("(?:elimina|borra).*?(?:videos? de|el video|video)?\\s+([a-z0-9 _-]{2,28})").find(norm)
            val kw = kwMatch?.groupValues?.get(1)?.trim()
            if (!kw.isNullOrBlank()) {
                val matches = filterVideosByKeyword(videos, kw)
                if (matches.isEmpty()) {
                    return OfflineBotResponse("No encontré ningún video que coincida con «$kw» para eliminar.")
                }
                val action = JSONObject().apply {
                    put("type", "DELETE_VIDEOS")
                    put("videoIds", JSONArray(matches.map { it.id }))
                    put("label", "Eliminar ${matches.size} video(s) de la biblioteca")
                }.toString()
                return OfflineBotResponse(
                    "Confirmación requerida: se eliminarán ${matches.size} registro(s) de la biblioteca local:\n" +
                        matches.take(5).joinToString("\n") { "• ${it.title}" } +
                        "\n\n¿Deseas continuar?",
                    pendingActionJson = action
                )
            }
        }

        // Fallback helpful response (strictly honest offline bot)
        val matchingFallback = filterVideosByKeyword(videos, norm)
        return if (norm.length >= 3 && matchingFallback.isNotEmpty()) {
            OfflineBotResponse(
                "Encontré ${matchingFallback.size} video(s) que coinciden con «$input»:\n" +
                    matchingFallback.take(6).joinToString("\n") { "• ${it.title}" }
            )
        } else {
            OfflineBotResponse(
                "No reconocí esa orden local. Recuerda que estoy en Modo AI Offline (sin conexión a Internet).\n" +
                    "Escribe «ayuda» para ver ejemplos de órdenes que puedo ejecutar directamente sobre tu biblioteca."
            )
        }
    }

    suspend fun executePendingAction(actionJson: String): OfflineBotResponse {
        return try {
            val obj = JSONObject(actionJson)
            when (obj.optString("type")) {
                "CREATE_PLAYLIST_WITH_VIDEOS" -> {
                    val name = obj.getString("name")
                    val idsArr = obj.getJSONArray("videoIds")
                    val ids = (0 until idsArr.length()).map { idsArr.getLong(it) }
                    val plId = repository.createPlaylist(name, "Creada por localAI Offline")
                    repository.addVideosToPlaylist(plId, ids)
                    OfflineBotResponse("Playlist «$name» creada correctamente con ${ids.size} video(s).")
                }
                "DELETE_VIDEOS" -> {
                    val idsArr = obj.getJSONArray("videoIds")
                    val ids = (0 until idsArr.length()).map { idsArr.getLong(it) }
                    repository.deleteVideosByIds(ids)
                    OfflineBotResponse("Listo: se han eliminado ${ids.size} video(s) de la base de datos local.")
                }
                else -> OfflineBotResponse("Acción no reconocida.")
            }
        } catch (e: Exception) {
            OfflineBotResponse("No se pudo ejecutar la orden: ${e.localizedMessage}")
        }
    }

    private fun filterVideosByKeyword(videos: List<VideoEntity>, rawKeyword: String): List<VideoEntity> {
        val kw = normalize(rawKeyword)
        if (kw.isBlank()) return emptyList()
        return videos.filter { v ->
            normalize(v.title).contains(kw) ||
                normalize(v.description).contains(kw) ||
                normalize(v.category).contains(kw) ||
                normalize(v.tagsCsv).contains(kw) ||
                normalize(v.originalFileName).contains(kw)
        }
    }

    private fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSec = ms / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}
