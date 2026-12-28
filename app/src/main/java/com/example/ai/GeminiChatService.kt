package com.example.ai

import android.util.Log
import com.example.data.db.ChatMessageEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiChatService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

object GeminiModels {
    val AVAILABLE = listOf(
        "gemini-4-hydrogen" to "Gemini Hydrogen (Recomendado)",
        "gemini-3.5-flash-lite" to "Gemini Flash-Lite (Ultra rápido)",
        "gemini-3.8-flash" to "Gemini Flash (Equilibrado)"
    )

    fun thinkingLevelFor(modelName: String): ThinkingLevel = when (modelName) {
        "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
        else -> ThinkingLevel.LOW // Required for gemini-4-hydrogen and gemini-3.8-flash
    }
}

/**
 * Real Firebase AI Logic streaming Gemini integration.
 * Uses App Check attestation — no API key is bundled in the APK.
 */
class GeminiChatService {

    private val systemPrompt: Content = content {
        text(
            "Eres localAI, el asistente inteligente integrado dentro de localTube (una aplicación Android " +
                "para reproducir y organizar videos locales sin conexión). Responde siempre en el idioma del usuario " +
                "(principalmente español), con claridad, precisión y utilidad. Puedes responder preguntas generales, " +
                "explicar conceptos, resumir ideas, sugerir estructuras de playlists o ayudarte con temas de video y productividad."
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL
        )
    }

    private val primaryHydrogen: GenerativeModel by lazy {
        createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW
        )
    }

    private val primaryFlash: GenerativeModel by lazy {
        createModel(
            modelName = "gemini-3.8-flash",
            level = ThinkingLevel.LOW
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )
    }

    private fun modelForName(name: String): GenerativeModel = when (name) {
        "gemini-3.5-flash-lite" -> fallbackModel
        "gemini-3.8-flash" -> primaryFlash
        else -> primaryHydrogen
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    suspend fun streamReply(
        selectedModelName: String,
        historyMessages: List<ChatMessageEntity>,
        userPrompt: String,
        onChunk: (accumulatedText: String) -> Unit
    ): String {
        val primary = modelForName(selectedModelName)
        val history = historyMessages
            .filter { it.role == "user" || it.role == "model" }
            .takeLast(20)
            .map { msg ->
                content(role = msg.role) { text(msg.text) }
            }

        suspend fun runAttempt(model: GenerativeModel): String {
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            return buffer.toString()
        }

        if (selectedModelName == "gemini-3.5-flash-lite") {
            return withTimeout(FALLBACK_TIMEOUT_MS) { runAttempt(fallbackModel) }
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { runAttempt(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over to gemini-3.5-flash-lite", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) { runAttempt(fallbackModel) }
    }
}
