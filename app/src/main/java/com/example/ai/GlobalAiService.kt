package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

enum class MessageVibe(val label: String, val emoji: String, val instruction: String) {
    FORMAL("Formal", "💼", "Rewrite politely and professionally while keeping the exact meaning."),
    FRIENDLY("Warm", "😊", "Rewrite in a warm, friendly, natural conversational tone."),
    FUNNY("Funny", "😂", "Rewrite with witty, lighthearted humor without changing the core point."),
    POETIC("Poetic", "✨", "Rewrite gracefully with vivid poetic imagery in 1-2 short sentences."),
    CONCISE("Short", "⚡", "Rewrite as crisp and concise as possible without losing meaning."),
    CONFIDENT("Bold", "🔥", "Rewrite with calm, charismatic confidence."),
    PIRATE("Pirate", "🏴‍☠️", "Rewrite like a playful friendly sea captain for fun.")
}

/**
 * Powered by Firebase AI Logic (`Firebase.ai`) with App Check attestation.
 * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) as primary and
 * `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) for automatic transient failover.
 */
class GlobalAiService {

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createTextModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createTextModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val smartReplySchema by lazy {
        Schema.obj(
            properties = mapOf(
                "replies" to Schema.array(
                    items = Schema.string(description = "A concise, natural reply under 8 words"),
                    description = "Exactly 3 distinct contextual quick-reply suggestions"
                )
            )
        )
    }

    private fun smartReplyConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = smartReplySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySmartReplyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = smartReplyConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackSmartReplyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = smartReplyConfig(ThinkingLevel.MINIMAL)
        )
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
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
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
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun translateMessage(text: String, targetLanguage: String): Result<String> {
        val prompt = """
            Translate the following chat message accurately and naturally into $targetLanguage.
            Preserve emojis, tone, names, and formatting.
            Return ONLY the translated text with no quotes, explanations, or language labels.

            Message:
            $text
        """.trimIndent()
        return executeStreamingText(prompt)
    }

    suspend fun rewriteDraftWithVibe(
        draft: String,
        vibe: MessageVibe,
        languageHint: String
    ): Result<String> {
        val prompt = """
            ${vibe.instruction}
            Keep the response in the same language as the input (or $languageHint if unclear).
            Return ONLY the rewritten message text with no quotes or preamble.

            Draft:
            $draft
        """.trimIndent()
        return executeStreamingText(prompt)
    }

    fun summarizeConversationStream(
        recentLines: List<String>,
        targetLanguage: String
    ): Flow<String> = flow {
        val transcript = recentLines.takeLast(24).joinToString("\n")
        val prompt = """
            Summarize this recent chat conversation in $targetLanguage.
            Give exactly 3 short, scannable bullet points (using •) highlighting key updates, questions, or plans.
            Keep it concise and helpful.

            Transcript:
            $transcript
        """.trimIndent()

        var emittedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val acc = StringBuilder()
                primaryModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        acc.append(delta)
                        emit(acc.toString())
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedAny) throw e
            Log.w(TAG, "Summary primary timed out; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val acc = StringBuilder()
                fallbackModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        emit(acc.toString())
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAny || !isTransientAiFailure(e)) throw e
            Log.w(TAG, "Summary primary transient failure; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val acc = StringBuilder()
                fallbackModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        emit(acc.toString())
                    }
                }
            }
        }
    }

    suspend fun generateSmartReplies(
        recentLines: List<String>,
        targetLanguage: String
    ): Result<List<String>> {
        if (recentLines.isEmpty()) return Result.success(emptyList())
        val transcript = recentLines.takeLast(8).joinToString("\n")
        val prompt = """
            Based on this recent chat excerpt, suggest 3 short, natural reply messages in $targetLanguage.
            Each reply should be 1 to 7 words and ready to send directly.

            Chat:
            $transcript
        """.trimIndent()

        return try {
            val jsonString = runWithFallback(
                primary = primarySmartReplyModel,
                fallback = fallbackSmartReplyModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Model returned an empty response."))
            }
            val json = JSONObject(jsonString)
            val arr = json.getJSONArray("replies")
            val replies = (0 until arr.length())
                .mapNotNull { arr.optString(it)?.trim()?.takeIf(String::isNotEmpty) }
                .take(3)
            Result.success(replies)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Smart replies timed out", e)
            Result.failure(IllegalStateException("AI suggestion timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Smart replies failed", e)
            Result.failure(e)
        }
    }

    private suspend fun executeStreamingText(prompt: String): Result<String> = try {
        val text = runWithFallback { model ->
            val acc = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                }
            }
            acc.toString().trim()
        }
        if (text.isBlank()) {
            Result.failure(IllegalStateException("Model returned an empty response."))
        } else {
            Result.success(text)
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI text generation timed out", e)
        Result.failure(IllegalStateException("AI request timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "AI text generation failed", e)
        Result.failure(e)
    }

    private companion object {
        const val TAG = "GlobalAiService"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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
    }
}
