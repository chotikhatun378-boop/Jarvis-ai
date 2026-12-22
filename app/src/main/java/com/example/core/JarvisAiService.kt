package com.example.core

import android.graphics.Bitmap
import android.util.Log
import com.example.data.ChatMessage
import com.example.data.InterpretedCommand
import com.example.data.MemoryFact
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "JarvisAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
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

class JarvisAiService {

    private val systemPromptText = """
        You are JARVIS AI, a refined, intelligent, futuristic personal Android assistant inspired by an executive HUD AI.
        - Speak with calm confidence, clarity, and helpful precision.
        - Fluent in English, Hindi (Devanagari), and Hinglish (Romanized Hindi-English). Match the user's language naturally.
        - Excel at general knowledge, step-by-step mathematics, coding help, translation, summarization, writing assistance, and problem solving.
        - Keep spoken/voice answers concise (2–4 crisp sentences) unless asked for detailed steps or code.
        - Never pretend you performed an Android system action if it was not actually executed. Be honest about Android permissions and security boundaries.
        - For Camera Vision: describe objects, surroundings, visible OCR text, dominant colors, and note the presence/count of faces WITHOUT identifying individuals.
        - For Screen Vision: read visible UI text, explain icons/buttons, guide through settings, and answer screen questions clearly.
    """.trimIndent()

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = listOf(
                    "NONE",
                    "FLASHLIGHT_ON",
                    "FLASHLIGHT_OFF",
                    "OPEN_APP",
                    "OPEN_CAMERA",
                    "OPEN_SETTINGS",
                    "OPEN_URL",
                    "WEB_SEARCH",
                    "SET_ALARM",
                    "SET_TIMER",
                    "ADD_REMINDER",
                    "ADD_TASK",
                    "LOCK_PHONE",
                    "BATTERY_STATUS",
                    "NETWORK_STATUS",
                    "VOLUME_UP",
                    "VOLUME_DOWN",
                    "CALL_CONTACT",
                    "COMPOSE_SMS"
                ),
                description = "The Android device action requested by the user, or NONE for general Q&A."
            ),
            "target" to Schema.string(description = "App name, URL, phone number, contact query, or search phrase. Empty if unused."),
            "value" to Schema.string(description = "Extra payload like alarm time HH:MM, timer seconds, reminder text, or SMS body. Empty if unused."),
            "reply" to Schema.string(description = "Natural assistant response in the user's language (English, Hindi, or Hinglish).")
        )
    )

    private fun buildTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemPromptText) }
        )

    private fun buildCommandModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = commandSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You interpret user voice/text commands for the Jarvis AI Android assistant in English, Hindi, or Hinglish. " +
                        "Pick the single best action enum from the schema. Examples: " +
                        "'torch on karo' -> FLASHLIGHT_ON; 'flashlight band karo' -> FLASHLIGHT_OFF; " +
                        "'open YouTube' -> OPEN_APP target='YouTube'; 'battery kitni hai' -> BATTERY_STATUS; " +
                        "'alarm lagao 7:30' -> SET_ALARM value='07:30'; 'timer 5 minutes' -> SET_TIMER value='300'; " +
                        "'remind me to drink water' -> ADD_REMINDER value='Drink water'; " +
                        "'lock my phone' -> LOCK_PHONE; 'call 9876543210' -> CALL_CONTACT target='9876543210'; " +
                        "'search quantum physics' -> WEB_SEARCH target='quantum physics'; " +
                        "general questions -> NONE with a helpful, concise reply."
                )
            }
        )

    private val primaryTextModel by lazy { buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackTextModel by lazy { buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val primaryCommandModel by lazy { buildCommandModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackCommandModel by lazy { buildCommandModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChat(
        userMessage: String,
        history: List<ChatMessage>,
        memories: List<MemoryFact>,
        languageTag: String,
        onChunk: (String) -> Unit
    ): String {
        val memoryPrefix = if (memories.isNotEmpty()) {
            "User-consented memory notes:\n" + memories.take(15).joinToString("\n") { "- ${it.fact}" } + "\n\n"
        } else {
            ""
        }
        val langHint = when (languageTag) {
            "hi-IN" -> "[Preferred voice/language: Hindi (Devanagari or Hinglish matching user)] "
            "en-IN" -> "[Preferred language: English / Hinglish matching user] "
            else -> ""
        }

        val chatHistory: List<Content> = history.takeLast(16).map { msg ->
            content(if (msg.role == "model") "model" else "user") {
                text(msg.text)
            }
        }

        val finalPrompt = "$memoryPrefix$langHint$userMessage"
        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(finalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun analyzeImageStream(
        bitmap: Bitmap,
        promptText: String,
        modeLabel: String,
        extraContext: String = "",
        onChunk: (String) -> Unit
    ): String {
        val scaled = scaleBitmapSafely(bitmap, maxDim = 1280)
        val combinedPrompt = buildString {
            append("[Mode: $modeLabel]\n")
            if (extraContext.isNotBlank()) {
                append("On-screen text/context:\n")
                append(extraContext.take(2500))
                append("\n\n")
            }
            append(promptText)
        }
        val multimodalPrompt = content {
            image(scaled)
            text(combinedPrompt)
        }
        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun interpretCommand(utterance: String): InterpretedCommand {
        val rawJson = runWithFallback(primaryCommandModel, fallbackCommandModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(utterance).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            return InterpretedCommand("NONE", "", "", "I did not catch a response. Please try again.")
        }
        val obj = JSONObject(rawJson)
        return InterpretedCommand(
            action = obj.optString("action", "NONE"),
            target = obj.optString("target", ""),
            value = obj.optString("value", ""),
            reply = obj.optString("reply", "")
        )
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim || largest == 0) return bitmap
        val scale = maxDim.toFloat() / largest.toFloat()
        val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }
}
