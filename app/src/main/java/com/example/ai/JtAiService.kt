package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.FlashcardItem
import com.example.model.QuizQuestion
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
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
import java.util.UUID

private const val AI_TAG = "JtAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class JtAiService {

    private val imageGenModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun buildTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstructionText) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun buildJsonModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String,
        schema: Schema
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstructionText) },
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 8192
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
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

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(AI_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamTextResponse(
        profile: UserProfile,
        toolContext: AiToolContext,
        promptText: String,
        levelOverride: LevelOverride = LevelOverride.DEFAULT,
        targetLanguageOverride: String? = null,
        attachedImage: Bitmap? = null,
        onPartialUpdate: (String) -> Unit
    ): String {
        val sysPrompt = SystemPromptBuilder.buildSystemInstruction(
            profile = profile,
            toolContext = toolContext,
            levelOverride = levelOverride,
            targetLanguageOverride = targetLanguageOverride
        )
        val primary = buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysPrompt)
        val fallback = buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysPrompt)

        val requestContent: Content = content {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(promptText)
        }

        val fullText = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialUpdate(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (fullText.isBlank()) {
            error("The AI model returned an empty response. Please try again.")
        }
        return fullText
    }

    suspend fun streamChatTurn(
        profile: UserProfile,
        historyPairs: List<Pair<String, String>>, // ("USER"|"MODEL", text)
        userMessage: String,
        levelOverride: LevelOverride = LevelOverride.DEFAULT,
        attachedImage: Bitmap? = null,
        onPartialUpdate: (String) -> Unit
    ): String {
        val sysPrompt = SystemPromptBuilder.buildSystemInstruction(
            profile = profile,
            toolContext = AiToolContext.PERSONAL_TUTOR,
            levelOverride = levelOverride
        )
        val primary = buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysPrompt)
        val fallback = buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysPrompt)

        val historyContents = historyPairs.takeLast(14).map { (role, msg) ->
            val modelRole = if (role.equals("MODEL", ignoreCase = true)) "model" else "user"
            content(modelRole) { text(msg) }
        }
        val outgoing = content("user") {
            if (attachedImage != null) image(attachedImage)
            text(userMessage)
        }

        val reply = runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = historyContents)
            val buffer = StringBuilder()
            chat.sendMessageStream(outgoing).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialUpdate(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (reply.isBlank()) {
            error("The AI tutor returned an empty response. Please rephrase and try again.")
        }
        return reply
    }

    suspend fun generateQuizQuestions(
        profile: UserProfile,
        subject: String,
        topic: String,
        questionType: String,
        difficulty: String,
        curriculum: String,
        count: Int,
        sourceContext: String? = null
    ): List<QuizQuestion> {
        val sysPrompt = SystemPromptBuilder.buildSystemInstruction(
            profile = profile,
            toolContext = AiToolContext.QUESTION_GENERATOR
        )
        val quizSchema = Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    description = "Generated educational questions",
                    items = Schema.obj(
                        properties = mapOf(
                            "id" to Schema.integer(),
                            "question" to Schema.string(),
                            "type" to Schema.string(),
                            "options" to Schema.array(items = Schema.string()),
                            "correctAnswer" to Schema.string(),
                            "explanation" to Schema.string()
                        )
                    )
                )
            )
        )
        val primary = buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysPrompt, quizSchema)
        val fallback = buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysPrompt, quizSchema)

        val prompt = buildString {
            appendLine("Generate exactly $count $difficulty questions for Subject: $subject, Topic: $topic.")
            appendLine("Question format: $questionType. Curriculum/Exam style: $curriculum.")
            appendLine("For Multiple-Choice or True/False, include 2 to 4 clear choices in 'options' and match 'correctAnswer' verbatim to one option. For Fill-in-the-Gap, Short Answer, Essay, or Oral Practice, leave 'options' empty [] and provide a model answer in 'correctAnswer'.")
            if (!sourceContext.isNullOrBlank()) {
                appendLine("Ground the questions in this study material:\n${sourceContext.take(12000)}")
            }
        }

        val jsonStr = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonStr.isBlank()) error("Empty quiz response from AI model.")

        val root = JSONObject(jsonStr)
        val arr = root.getJSONArray("questions")
        return (0 until arr.length()).map { idx ->
            val item = arr.getJSONObject(idx)
            val optsArr = item.optJSONArray("options")
            val options = if (optsArr != null) {
                (0 until optsArr.length()).map { optsArr.getString(it) }
            } else emptyList()
            QuizQuestion(
                id = item.optInt("id", idx + 1),
                question = item.getString("question"),
                type = item.optString("type", questionType),
                options = options,
                correctAnswer = item.getString("correctAnswer"),
                explanation = item.optString("explanation", "Review the topic concepts carefully.")
            )
        }
    }

    suspend fun generateFlashcards(
        profile: UserProfile,
        subject: String,
        topicOrNotes: String,
        count: Int
    ): List<FlashcardItem> {
        val sysPrompt = SystemPromptBuilder.buildSystemInstruction(
            profile = profile,
            toolContext = AiToolContext.FLASHCARD_GENERATOR
        )
        val flashcardSchema = Schema.obj(
            properties = mapOf(
                "cards" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "front" to Schema.string(description = "Concise question, term, or prompt"),
                            "back" to Schema.string(description = "Clear, memorable answer or definition"),
                            "category" to Schema.string()
                        )
                    )
                )
            )
        )
        val primary = buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysPrompt, flashcardSchema)
        val fallback = buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysPrompt, flashcardSchema)

        val prompt = "Create $count high-yield study flashcards for Subject: $subject based on:\n${topicOrNotes.take(12000)}"
        val jsonStr = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonStr.isBlank()) error("Empty flashcard response from AI model.")

        val root = JSONObject(jsonStr)
        val arr = root.getJSONArray("cards")
        return (0 until arr.length()).map { idx ->
            val item = arr.getJSONObject(idx)
            FlashcardItem(
                id = UUID.randomUUID().toString(),
                front = item.getString("front"),
                back = item.getString("back"),
                category = item.optString("category", subject),
                mastery = 0
            )
        }
    }

    suspend fun generateEducationalVisual(
        profile: UserProfile,
        topic: String,
        visualType: String
    ): Bitmap {
        val levelLabel = "${profile.educationCategoryEnum().title} (${profile.classOrQualification})"
        val prompt = """
            Create a clear, clean, accurate educational $visualType illustration for "$topic" tailored to $levelLabel learners.
            Style: crisp textbook diagram on a clean light background, clear visual structure, high contrast, informative educational labels where helpful, no clutter.
        """.trimIndent()

        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            imageGenModel.generateContent(prompt)
        }
        val bitmap = response.candidates.firstOrNull()
            ?.content?.parts
            ?.filterIsInstance<com.google.firebase.ai.type.ImagePart>()
            ?.firstOrNull()
            ?.image

        return bitmap ?: error("The image model did not return a diagram. Please try a more specific educational prompt.")
    }
}
