package com.studentbudget.tracker.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.studentbudget.tracker.domain.AdvisorLogic
import com.studentbudget.tracker.model.ChatMessage
import com.studentbudget.tracker.model.ChatRole
import com.studentbudget.tracker.model.GroundingSource
import com.studentbudget.tracker.model.QuickTipsResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.net.URI

sealed interface ChatStreamEvent {
    data class Chunk(val accumulatedText: String) : ChatStreamEvent
    data class Completed(
        val fullText: String,
        val sources: List<GroundingSource>,
        val modelUsed: String
    ) : ChatStreamEvent
}

class BudgetAdvisorService {
    companion object {
        private const val TAG = "BudgetAdvisorService"
        private const val CHAT_MODEL = "gemini-3.8-flash"
        private const val FAST_MODEL = "gemini-3.5-flash-lite"

        private val BASE_SYSTEM_INSTRUCTION = listOf(
            "You are a practical, encouraging Student Budget Advisor inside the Student Budget Tracker app.",
            "Your role is to give clear, actionable, student-friendly financial, budgeting, saving, and everyday spending advice.",
            "All amounts in the app are in Philippine Pesos (₱) unless the user specifies another currency.",
            "Keep advice concise, realistic for students, and formatted with short bullet points or numbered steps when helpful.",
            "Reference the user budget snapshot when answering personal spending or savings questions.",
            "When Web Search grounding is enabled and up-to-date prices, rates, student discounts, scholarships, or current facts are relevant, rely on the grounded web results rather than guessing.",
            "Never ask the user to enter API keys, passwords, or sensitive credentials."
        ).joinToString(" ")
    }

    private val quickTipsSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(
                    description = "One concise sentence summarizing the budget state."
                ),
                "tips" to Schema.array(
                    items = Schema.string(),
                    description = "Exactly 3 short actionable budgeting or saving tips."
                )
            )
        )
    }

    private val quickTipsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FAST_MODEL,
            systemInstruction = content {
                text(
                    "You are a concise Student Budget Coach. Keep tips short (1-2 sentences each), practical, and tailored to the user numbers."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quickTipsSchema
            }
        )
    }

    suspend fun fetchQuickTips(budgetContext: String): QuickTipsResult {
        val prompt = if (budgetContext.isNotBlank()) {
            "Review this student's current budget snapshot and provide a 1-sentence status summary plus 3 short, specific, actionable money tips:\n\n$budgetContext"
        } else {
            "Provide a 1-sentence welcome summary and 3 short, practical student budgeting tips in Philippine Pesos (₱)."
        }

        val response = withTimeout(60_000L) {
            quickTipsModel.generateContent(prompt)
        }

        val rawJson = response.text?.trim()
            ?: throw IllegalStateException("Quick check-in returned an empty response.")

        val json = JSONObject(rawJson)
        val summary = json.optString("summary", "").trim()
        val tipsJson = json.optJSONArray("tips")
        val tips = buildList {
            if (tipsJson != null) {
                for (i in 0 until minOf(tipsJson.length(), 4)) {
                    val item = tipsJson.optString(i, "").trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }

        if (tips.isEmpty()) {
            throw IllegalStateException("Could not parse budget tips from advisor response.")
        }

        return QuickTipsResult(
            summary = summary,
            tips = tips,
            model = FAST_MODEL
        )
    }

    fun streamChatReply(
        priorMessages: List<ChatMessage>,
        latestUserText: String,
        budgetContext: String,
        useSearch: Boolean
    ): Flow<ChatStreamEvent> = flow {
        val systemText = if (budgetContext.isNotBlank()) {
            "$BASE_SYSTEM_INSTRUCTION\n\nCurrent User Budget Snapshot:\n$budgetContext"
        } else {
            BASE_SYSTEM_INSTRUCTION
        }

        val model = Firebase.ai.generativeModel(
            modelName = CHAT_MODEL,
            systemInstruction = content { text(systemText) },
            tools = if (useSearch) listOf(Tool.googleSearch()) else emptyList()
        )

        val history = buildHistory(priorMessages)
        val chat = model.startChat(history = history)

        val accumulated = StringBuilder()
        val sourcesMap = LinkedHashMap<String, GroundingSource>()

        withTimeout(60_000L) {
            chat.sendMessageStream(latestUserText).collect { chunk ->
                val chunkText = chunk.text.orEmpty()
                if (chunkText.isNotEmpty()) {
                    accumulated.append(chunkText)
                    emit(ChatStreamEvent.Chunk(accumulated.toString()))
                }

                val chunks = chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks
                if (!chunks.isNullOrEmpty()) {
                    for (gChunk in chunks) {
                        val web = gChunk.web ?: continue
                        val rawUri = web.uri ?: continue
                        val safeUri = AdvisorLogic.sanitizeSourceUrl(rawUri) ?: continue
                        if (!sourcesMap.containsKey(safeUri) && sourcesMap.size < 6) {
                            val title = web.title?.trim()?.takeIf { it.isNotEmpty() }
                                ?: runCatching { URI(safeUri).host }.getOrNull()
                                ?: safeUri
                            sourcesMap[safeUri] = GroundingSource(title = title, uri = safeUri)
                        }
                    }
                }
            }
        }

        val finalText = accumulated.toString().trim()
        if (finalText.isEmpty()) {
            throw IllegalStateException("Received an empty response from the advisor. Please try again.")
        }

        Log.d(TAG, "Chat completed with ${finalText.length} chars and ${sourcesMap.size} sources")
        emit(
            ChatStreamEvent.Completed(
                fullText = finalText,
                sources = sourcesMap.values.toList(),
                modelUsed = CHAT_MODEL
            )
        )
    }

    private fun buildHistory(priorMessages: List<ChatMessage>): List<Content> {
        val normalized = mutableListOf<Content>()
        for (msg in priorMessages) {
            val role = if (msg.role == ChatRole.ASSISTANT) "model" else "user"
            if (normalized.isEmpty() && role == "model") continue
            normalized.add(
                content(role = role) {
                    text(msg.text)
                }
            )
        }
        return normalized
    }
}
