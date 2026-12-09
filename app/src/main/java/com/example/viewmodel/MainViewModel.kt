package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiToolContext
import com.example.ai.DocumentExtractor
import com.example.ai.JtAiService
import com.example.ai.LevelOverride
import com.example.ai.VideoSearchService
import com.example.core.UiState
import com.example.data.JtAiRepository
import com.example.model.AppConfig
import com.example.model.AssetType
import com.example.model.CurrencyCode
import com.example.model.DocumentFileType
import com.example.model.EntitlementState
import com.example.model.FlashcardItem
import com.example.model.LearningDocument
import com.example.model.PaymentRecord
import com.example.model.PaymentStatus
import com.example.model.QuizQuestion
import com.example.model.StudyAsset
import com.example.model.StudySession
import com.example.model.SubscriptionPlan
import com.example.model.SupportTicket
import com.example.model.TutorConversation
import com.example.model.TutorMessage
import com.example.model.UserProfile
import com.example.model.VideoResource
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

const val TRIAL_EXPIRED_LOCK_MESSAGE =
    "Your free trial has ended. You can continue reading your uploaded books and saved learning materials for free. Subscribe to JT AI to unlock all AI-powered learning features."

sealed interface AiTextState {
    data object Idle : AiTextState
    data object Loading : AiTextState
    data class Streaming(val text: String) : AiTextState
    data class Success(val text: String) : AiTextState
    data class Error(val message: String) : AiTextState
    data object SubscriptionLocked : AiTextState
}

sealed interface VisualGenState {
    data object Idle : VisualGenState
    data object Loading : VisualGenState
    data class Success(val bitmap: Bitmap, val topic: String) : VisualGenState
    data class Error(val message: String) : VisualGenState
    data object SubscriptionLocked : VisualGenState
}

sealed interface QuizGenState {
    data object Idle : QuizGenState
    data object Loading : QuizGenState
    data class Ready(val questions: List<QuizQuestion>, val title: String, val subject: String) : QuizGenState
    data class Error(val message: String) : QuizGenState
    data object SubscriptionLocked : QuizGenState
}

sealed interface FlashcardGenState {
    data object Idle : FlashcardGenState
    data object Loading : FlashcardGenState
    data class Ready(val deckTitle: String, val cards: List<FlashcardItem>) : FlashcardGenState
    data class Error(val message: String) : FlashcardGenState
    data object SubscriptionLocked : FlashcardGenState
}

class MainViewModel(
    private val repository: JtAiRepository,
    private val aiService: JtAiService,
    val currentUserId: String,
    val authDisplayName: String,
    val authEmail: String,
    val authPhotoUrl: String?
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("profile")

    val currentProfile: StateFlow<UserProfile?> = profileState
        .map { (it as? UiState.Success)?.data }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val entitlementState: StateFlow<EntitlementState?> = currentProfile
        .map { it?.evaluateEntitlement() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val documentsState: StateFlow<UiState<List<LearningDocument>>> =
        repository.observeDocuments(currentUserId).toUiStateFlow("documents")

    val conversationsState: StateFlow<UiState<List<TutorConversation>>> =
        repository.observeConversations(currentUserId).toUiStateFlow("conversations")

    val studyAssetsState: StateFlow<UiState<List<StudyAsset>>> =
        repository.observeStudyAssets(currentUserId).toUiStateFlow("studyAssets")

    val studySessionsState: StateFlow<UiState<List<StudySession>>> =
        repository.observeStudySessions(currentUserId).toUiStateFlow("studySessions")

    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> =
        repository.observePayments(currentUserId).toUiStateFlow("payments")

    val ticketsState: StateFlow<UiState<List<SupportTicket>>> =
        repository.observeUserTickets(currentUserId).toUiStateFlow("tickets")

    val appConfigState: StateFlow<AppConfig> = repository.observeAppConfig()
        .catch { emit(AppConfig()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppConfig())

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessagesState: StateFlow<UiState<List<TutorMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(currentUserId, convId)
        }
        .toUiStateFlow("messages")

    private val _tutorStreamState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val tutorStreamState: StateFlow<AiTextState> = _tutorStreamState.asStateFlow()

    private val _toolTextState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val toolTextState: StateFlow<AiTextState> = _toolTextState.asStateFlow()

    private val _docAiState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val docAiState: StateFlow<AiTextState> = _docAiState.asStateFlow()

    private val _visualGenState = MutableStateFlow<VisualGenState>(VisualGenState.Idle)
    val visualGenState: StateFlow<VisualGenState> = _visualGenState.asStateFlow()

    private val _quizGenState = MutableStateFlow<QuizGenState>(QuizGenState.Idle)
    val quizGenState: StateFlow<QuizGenState> = _quizGenState.asStateFlow()

    private val _flashcardGenState = MutableStateFlow<FlashcardGenState>(FlashcardGenState.Idle)
    val flashcardGenState: StateFlow<FlashcardGenState> = _flashcardGenState.asStateFlow()

    private val _videoResults = MutableStateFlow<UiState<List<VideoResource>>>(UiState.Success(emptyList()))
    val videoResults: StateFlow<UiState<List<VideoResource>>> = _videoResults.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _pendingCheckout = MutableStateFlow<PaymentRecord?>(null)
    val pendingCheckout: StateFlow<PaymentRecord?> = _pendingCheckout.asStateFlow()

    private val _exportedJson = MutableStateFlow<String?>(null)
    val exportedJson: StateFlow<String?> = _exportedJson.asStateFlow()

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(message: String) {
        _bannerMessage.value = message
    }

    fun resetToolTextState() {
        _toolTextState.value = AiTextState.Idle
    }

    fun resetDocAiState() {
        _docAiState.value = AiTextState.Idle
    }

    fun clearExportedJson() {
        _exportedJson.value = null
    }

    fun selectConversation(convId: String?) {
        _activeConversationId.value = convId
        _tutorStreamState.value = AiTextState.Idle
    }

    private fun requireActiveProfileAndEntitlement(): Pair<UserProfile, Boolean>? {
        val profile = currentProfile.value ?: return null
        val entitlement = profile.evaluateEntitlement()
        return profile to entitlement.hasAiAccess
    }

    // --- Profile Onboarding & Updates ---
    fun completeOnboarding(
        displayName: String,
        userType: String,
        educationCategory: String,
        classOrQualification: String,
        institution: String?,
        subjects: List<String>,
        preferredLanguage: String,
        learningGoals: String?,
        preferredCurrency: String
    ) {
        viewModelScope.launch {
            val profile = UserProfile(
                userId = currentUserId,
                displayName = displayName.ifBlank { authDisplayName.ifBlank { "JT AI Learner" } },
                email = authEmail.ifBlank { "learner@jtai.app" },
                photoUrl = authPhotoUrl,
                userType = userType,
                educationCategory = educationCategory,
                classOrQualification = classOrQualification,
                institution = institution,
                subjects = subjects.ifEmpty { listOf("General Studies") },
                preferredLanguage = preferredLanguage,
                learningGoals = learningGoals,
                preferredCurrency = preferredCurrency
            )
            repository.createInitialUserProfile(profile)
                .onSuccess { _bannerMessage.value = "Welcome to JT AI! Your 7-day free trial is now active." }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to save profile." }
        }
    }

    fun updateProfile(
        displayName: String,
        userType: String,
        educationCategory: String,
        classOrQualification: String,
        institution: String?,
        subjects: List<String>,
        preferredLanguage: String,
        learningGoals: String?,
        preferredCurrency: String
    ) {
        viewModelScope.launch {
            repository.updateProfilePreferences(
                userId = currentUserId,
                displayName = displayName,
                userType = userType,
                educationCategory = educationCategory,
                classOrQualification = classOrQualification,
                institution = institution,
                subjects = subjects,
                preferredLanguage = preferredLanguage,
                learningGoals = learningGoals,
                preferredCurrency = preferredCurrency
            ).onSuccess {
                _bannerMessage.value = "Learning profile updated. AI tools now adapt to $classOrQualification."
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to update profile."
            }
        }
    }

    // --- AI Personal Tutor ---
    fun sendTutorMessage(
        messageText: String,
        subject: String,
        levelOverride: LevelOverride = LevelOverride.DEFAULT,
        attachedImage: Bitmap? = null,
        attachmentLabel: String? = null
    ) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        val (profile, hasAiAccess) = pair
        if (!hasAiAccess) {
            _tutorStreamState.value = AiTextState.SubscriptionLocked
            return
        }
        val cleanText = messageText.trim()
        if (cleanText.isEmpty() && attachedImage == null) return
        val promptToSend = if (cleanText.isEmpty()) "Please examine this attached study image and explain it clearly." else cleanText

        viewModelScope.launch {
            _tutorStreamState.value = AiTextState.Loading
            try {
                var convId = _activeConversationId.value
                if (convId.isNullOrBlank()) {
                    val created = repository.createConversation(
                        userId = currentUserId,
                        title = promptToSend.take(50),
                        subject = subject,
                        educationLevel = "${profile.educationCategoryEnum().title} - ${profile.classOrQualification}",
                        language = profile.preferredLanguage
                    )
                    convId = created.getOrThrow()
                    _activeConversationId.value = convId
                }

                val existingHistory = (activeMessagesState.value as? UiState.Success)?.data
                    ?.map { it.role to it.text } ?: emptyList()

                repository.addTutorMessage(
                    userId = currentUserId,
                    convId = convId,
                    role = "USER",
                    text = promptToSend,
                    attachmentLabel = attachmentLabel
                )

                val reply = aiService.streamChatTurn(
                    profile = profile,
                    historyPairs = existingHistory,
                    userMessage = promptToSend,
                    levelOverride = levelOverride,
                    attachedImage = attachedImage,
                    onPartialUpdate = { partial ->
                        _tutorStreamState.value = AiTextState.Streaming(partial)
                    }
                )

                repository.addTutorMessage(
                    userId = currentUserId,
                    convId = convId,
                    role = "MODEL",
                    text = reply
                )
                repository.incrementAiUsage(currentUserId)
                _tutorStreamState.value = AiTextState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor chat timed out", e)
                _tutorStreamState.value = AiTextState.Error("Request timed out. Please check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor chat failed", e)
                _tutorStreamState.value = AiTextState.Error(e.localizedMessage ?: "Tutor failed to respond.")
            }
        }
    }

    // --- Book & Document Learning Centre ---
    fun importDocumentFromUri(context: Context, uri: Uri, subject: String) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        if (!pair.second) {
            _bannerMessage.value = "Free trial ended. Subscribe to upload new books; existing books remain readable."
            return
        }
        viewModelScope.launch {
            val extracted = DocumentExtractor.extractFromUri(context, uri)
            extracted.onSuccess { res ->
                repository.addDocument(
                    userId = currentUserId,
                    title = res.title,
                    fileType = res.fileType,
                    subject = subject.ifBlank { "General" },
                    contentText = res.extractedText,
                    pageCount = res.pageCount
                ).onSuccess { docId ->
                    _bannerMessage.value = "Imported '${res.title}' (${res.fileType.label}) to your library."
                    // If scanned note/PDF preview bitmap is present and user has AI access, optionally let them OCR via button
                    if (res.previewBitmap != null && res.extractedText.startsWith("[")) {
                        val pair = requireActiveProfileAndEntitlement()
                        if (pair != null && pair.second) {
                            extractTextFromBitmapIntoDocument(docId, res.title, subject, res.previewBitmap, res.extractedText)
                        }
                    }
                }.onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Could not save document."
                }
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Could not open selected file."
            }
        }
    }

    private suspend fun extractTextFromBitmapIntoDocument(
        docId: String,
        title: String,
        subject: String,
        bitmap: Bitmap,
        fallbackText: String
    ) {
        val profile = currentProfile.value ?: return
        try {
            val ocrText = aiService.streamTextResponse(
                profile = profile,
                toolContext = AiToolContext.DOCUMENT_QA,
                promptText = "Transcribe all visible text, headings, equations, and diagrams from this page accurately. Preserve structure.",
                attachedImage = bitmap,
                onPartialUpdate = {}
            )
            if (ocrText.isNotBlank()) {
                repository.updateDocumentAnnotations(
                    userId = currentUserId,
                    docId = docId,
                    bookmarks = emptyList(),
                    highlights = emptyList(),
                    personalNotes = "Auto-transcribed preview:\n$ocrText",
                    lastSummary = null
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Optional OCR transcription skipped for $title: ${e.message}")
        }
    }

    fun addManualNoteDocument(title: String, subject: String, content: String) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        if (!pair.second) {
            _bannerMessage.value = "Free trial ended. Subscribe to create new notes."
            return
        }
        viewModelScope.launch {
            val pages = (content.length / 1800L).coerceAtLeast(1L)
            repository.addDocument(
                userId = currentUserId,
                title = title,
                fileType = DocumentFileType.NOTE,
                subject = subject,
                contentText = content,
                pageCount = pages
            ).onSuccess {
                _bannerMessage.value = "Saved '$title' to your permanent library."
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to save note."
            }
        }
    }

    fun updateDocumentAnnotations(
        doc: LearningDocument,
        bookmarks: List<Long>,
        highlights: List<String>,
        personalNotes: String
    ) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        if (!pair.second) {
            _bannerMessage.value = "Read-only mode active. Subscribe to edit notes or bookmarks."
            return
        }
        viewModelScope.launch {
            repository.updateDocumentAnnotations(
                userId = currentUserId,
                docId = doc.id,
                bookmarks = bookmarks,
                highlights = highlights,
                personalNotes = personalNotes,
                lastSummary = doc.lastSummary
            ).onSuccess {
                _bannerMessage.value = "Annotations saved."
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to save annotations."
            }
        }
    }

    fun deleteDocument(docId: String) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        if (!pair.second) {
            _bannerMessage.value = "Read-only mode active. Subscribe to modify your library."
            return
        }
        viewModelScope.launch {
            repository.deleteDocument(currentUserId, docId)
                .onSuccess { _bannerMessage.value = "Document removed from library." }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to delete document." }
        }
    }

    fun runDocumentAiAction(doc: LearningDocument, promptInstruction: String, saveAsSummary: Boolean = false) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        val (profile, hasAiAccess) = pair
        if (!hasAiAccess) {
            _docAiState.value = AiTextState.SubscriptionLocked
            return
        }

        viewModelScope.launch {
            _docAiState.value = AiTextState.Loading
            try {
                val fullPrompt = """
                    DOCUMENT TITLE: ${doc.title} (${doc.subject})
                    DOCUMENT CONTENT:
                    ${doc.contentText.take(18000)}

                    USER REQUEST: $promptInstruction
                """.trimIndent()

                val result = aiService.streamTextResponse(
                    profile = profile,
                    toolContext = AiToolContext.DOCUMENT_QA,
                    promptText = fullPrompt,
                    onPartialUpdate = { _docAiState.value = AiTextState.Streaming(it) }
                )
                _docAiState.value = AiTextState.Success(result)
                repository.incrementAiUsage(currentUserId)
                if (saveAsSummary) {
                    repository.updateDocumentAnnotations(
                        userId = currentUserId,
                        docId = doc.id,
                        bookmarks = doc.bookmarks,
                        highlights = doc.highlights,
                        personalNotes = doc.personalNotes,
                        lastSummary = result
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _docAiState.value = AiTextState.Error("Document analysis timed out. Try a shorter excerpt.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _docAiState.value = AiTextState.Error(e.localizedMessage ?: "Document AI analysis failed.")
            }
        }
    }

    // --- General Streaming AI Tools (Summariser, Lesson Plan, Assignment, STEM Solver, Translator) ---
    fun runStreamingAiTool(
        toolContext: AiToolContext,
        prompt: String,
        saveAssetType: AssetType? = null,
        saveTitle: String = "",
        saveSubject: String = "General",
        targetLanguageOverride: String? = null,
        levelOverride: LevelOverride = LevelOverride.DEFAULT,
        attachedImage: Bitmap? = null
    ) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        val (profile, hasAiAccess) = pair
        if (!hasAiAccess) {
            _toolTextState.value = AiTextState.SubscriptionLocked
            return
        }

        viewModelScope.launch {
            _toolTextState.value = AiTextState.Loading
            try {
                val result = aiService.streamTextResponse(
                    profile = profile,
                    toolContext = toolContext,
                    promptText = prompt,
                    levelOverride = levelOverride,
                    targetLanguageOverride = targetLanguageOverride,
                    attachedImage = attachedImage,
                    onPartialUpdate = { _toolTextState.value = AiTextState.Streaming(it) }
                )
                _toolTextState.value = AiTextState.Success(result)
                repository.incrementAiUsage(currentUserId)
                if (saveAssetType != null && saveTitle.isNotBlank()) {
                    repository.saveStudyAsset(
                        userId = currentUserId,
                        assetType = saveAssetType.name,
                        title = saveTitle,
                        subject = saveSubject,
                        educationLevel = "${profile.educationCategoryEnum().title} - ${profile.classOrQualification}",
                        content = result
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _toolTextState.value = AiTextState.Error("AI request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _toolTextState.value = AiTextState.Error(e.localizedMessage ?: "AI generation failed.")
            }
        }
    }

    fun saveCustomStudyAsset(
        assetType: AssetType,
        title: String,
        subject: String,
        content: String,
        structuredJson: String? = null,
        score: Long? = null,
        totalQuestions: Long? = null
    ) {
        val profile = currentProfile.value ?: return
        viewModelScope.launch {
            repository.saveStudyAsset(
                userId = currentUserId,
                assetType = assetType.name,
                title = title,
                subject = subject,
                educationLevel = "${profile.educationCategoryEnum().title} - ${profile.classOrQualification}",
                content = content,
                structuredJson = structuredJson,
                score = score,
                totalQuestions = totalQuestions
            ).onSuccess {
                _bannerMessage.value = "Saved '$title' to your Study Library."
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Could not save item."
            }
        }
    }

    fun deleteStudyAsset(assetId: String) {
        viewModelScope.launch {
            repository.deleteStudyAsset(currentUserId, assetId)
                .onSuccess { _bannerMessage.value = "Deleted saved item." }
        }
    }

    // --- Question & Exam Generator ---
    fun generateQuiz(
        subject: String,
        topic: String,
        questionType: String,
        difficulty: String,
        curriculum: String,
        count: Int,
        sourceContext: String? = null
    ) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        val (profile, hasAiAccess) = pair
        if (!hasAiAccess) {
            _quizGenState.value = QuizGenState.SubscriptionLocked
            return
        }

        viewModelScope.launch {
            _quizGenState.value = QuizGenState.Loading
            try {
                val questions = aiService.generateQuizQuestions(
                    profile = profile,
                    subject = subject,
                    topic = topic,
                    questionType = questionType,
                    difficulty = difficulty,
                    curriculum = curriculum,
                    count = count,
                    sourceContext = sourceContext
                )
                repository.incrementAiUsage(currentUserId)
                _quizGenState.value = QuizGenState.Ready(
                    questions = questions,
                    title = "$subject: $topic ($curriculum)",
                    subject = subject
                )
            } catch (e: TimeoutCancellationException) {
                _quizGenState.value = QuizGenState.Error("Quiz generation timed out. Try fewer questions.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _quizGenState.value = QuizGenState.Error(e.localizedMessage ?: "Quiz generation failed.")
            }
        }
    }

    fun saveQuizReport(title: String, subject: String, score: Int, total: Int, summaryText: String) {
        saveCustomStudyAsset(
            assetType = AssetType.QUIZ,
            title = title,
            subject = subject,
            content = summaryText,
            score = score.toLong(),
            totalQuestions = total.toLong()
        )
    }

    // --- Flashcard Generator ---
    fun generateFlashcards(subject: String, topicOrNotes: String, count: Int) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        val (profile, hasAiAccess) = pair
        if (!hasAiAccess) {
            _flashcardGenState.value = FlashcardGenState.SubscriptionLocked
            return
        }

        viewModelScope.launch {
            _flashcardGenState.value = FlashcardGenState.Loading
            try {
                val cards = aiService.generateFlashcards(profile, subject, topicOrNotes, count)
                repository.incrementAiUsage(currentUserId)
                val deckTitle = "$subject Flashcards"
                _flashcardGenState.value = FlashcardGenState.Ready(deckTitle, cards)
                saveFlashcardDeck(deckTitle, subject, cards)
            } catch (e: TimeoutCancellationException) {
                _flashcardGenState.value = FlashcardGenState.Error("Flashcard generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _flashcardGenState.value = FlashcardGenState.Error(e.localizedMessage ?: "Flashcard generation failed.")
            }
        }
    }

    fun saveFlashcardDeck(title: String, subject: String, cards: List<FlashcardItem>, existingAssetId: String? = null) {
        val arr = JSONArray()
        cards.forEach { card ->
            arr.put(
                JSONObject().apply {
                    put("id", card.id)
                    put("front", card.front)
                    put("back", card.back)
                    put("category", card.category)
                    put("mastery", card.mastery)
                }
            )
        }
        val mastered = cards.count { it.mastery >= 2 }.toLong()
        val summary = cards.joinToString("\n") { "Q: ${it.front}\nA: ${it.back}" }
        if (existingAssetId != null) {
            viewModelScope.launch {
                repository.updateStudyAsset(
                    userId = currentUserId,
                    assetId = existingAssetId,
                    title = title,
                    content = summary,
                    structuredJson = arr.toString(),
                    score = mastered,
                    totalQuestions = cards.size.toLong()
                )
            }
        } else {
            saveCustomStudyAsset(
                assetType = AssetType.FLASHCARD_DECK,
                title = title,
                subject = subject,
                content = summary,
                structuredJson = arr.toString(),
                score = mastered,
                totalQuestions = cards.size.toLong()
            )
        }
    }

    // --- AI Educational Visuals ---
    fun generateEducationalVisual(topic: String, visualType: String) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        val (profile, hasAiAccess) = pair
        if (!hasAiAccess) {
            _visualGenState.value = VisualGenState.SubscriptionLocked
            return
        }

        viewModelScope.launch {
            _visualGenState.value = VisualGenState.Loading
            try {
                val bmp = aiService.generateEducationalVisual(profile, topic, visualType)
                repository.incrementAiUsage(currentUserId)
                _visualGenState.value = VisualGenState.Success(bmp, "$visualType: $topic")
            } catch (e: TimeoutCancellationException) {
                _visualGenState.value = VisualGenState.Error("Diagram synthesis timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _visualGenState.value = VisualGenState.Error(e.localizedMessage ?: "Failed to generate diagram.")
            }
        }
    }

    // --- Educational Video Centre ---
    fun searchVideos(topic: String) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        if (!pair.second) {
            _videoResults.value = UiState.Error(TRIAL_EXPIRED_LOCK_MESSAGE)
            return
        }
        viewModelScope.launch {
            _videoResults.value = UiState.Loading
            try {
                val videos = VideoSearchService.searchVerifiedEducationalVideos(topic)
                _videoResults.value = UiState.Success(videos)
            } catch (e: Exception) {
                _videoResults.value = UiState.Error(e.localizedMessage ?: "Failed to verify video sources.")
            }
        }
    }

    // --- Study Planner ---
    fun addStudySession(
        title: String,
        subject: String,
        dayOfWeek: String,
        timeLabel: String,
        durationMinutes: Long,
        reminderEnabled: Boolean,
        goalNote: String?
    ) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        if (!pair.second) {
            _bannerMessage.value = "Free trial ended. Subscribe to access Study Planner."
            return
        }
        viewModelScope.launch {
            repository.saveStudySession(
                userId = currentUserId,
                title = title,
                subject = subject,
                dayOfWeek = dayOfWeek,
                timeLabel = timeLabel,
                durationMinutes = durationMinutes,
                reminderEnabled = reminderEnabled,
                goalNote = goalNote
            ).onSuccess { _bannerMessage.value = "Study session scheduled." }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to schedule session." }
        }
    }

    fun toggleSessionCompleted(sessionId: String, completed: Boolean) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        if (!pair.second) return
        viewModelScope.launch {
            repository.toggleStudySessionCompleted(currentUserId, sessionId, completed)
        }
    }

    fun deleteSession(sessionId: String) {
        val pair = requireActiveProfileAndEntitlement() ?: return
        if (!pair.second) return
        viewModelScope.launch {
            repository.deleteStudySession(currentUserId, sessionId)
        }
    }

    // --- Subscription & Payment Checkout ---
    fun initiateCheckout(plan: SubscriptionPlan, currency: CurrencyCode) {
        val cfg = appConfigState.value
        val amount = when (currency) {
            CurrencyCode.NGN -> if (plan == SubscriptionPlan.ANNUAL) cfg.annualPriceNgn.toDouble() else cfg.monthlyPriceNgn.toDouble()
            CurrencyCode.USD -> if (plan == SubscriptionPlan.ANNUAL) cfg.annualPriceUsd else cfg.monthlyPriceUsd
        }
        viewModelScope.launch {
            repository.createPendingPayment(
                userId = currentUserId,
                userEmail = currentProfile.value?.email ?: authEmail,
                plan = plan,
                currency = currency,
                amount = amount
            )
                .onSuccess { record -> _pendingCheckout.value = record }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Could not initialize checkout." }
        }
    }

    fun submitCheckoutForConfirmation(gatewayReference: String, payerName: String) {
        val pending = _pendingCheckout.value ?: return
        viewModelScope.launch {
            repository.submitPaymentForConfirmation(currentUserId, pending, gatewayReference, payerName)
                .onSuccess {
                    _pendingCheckout.value = null
                    _bannerMessage.value = "Payment submitted for confirmation (Ref: ${pending.transactionRef}). AI features unlock as soon as confirmed."
                }
                .onFailure {
                    _bannerMessage.value = it.localizedMessage ?: "Could not submit payment confirmation."
                }
        }
    }

    fun cancelPendingCheckout(outcome: PaymentStatus) {
        val pending = _pendingCheckout.value ?: return
        viewModelScope.launch {
            repository.markPaymentOutcome(currentUserId, pending.transactionRef, outcome)
            _pendingCheckout.value = null
            _bannerMessage.value = "Transaction ${pending.transactionRef} marked as ${outcome.label}."
        }
    }

    fun cancelActiveSubscription() {
        viewModelScope.launch {
            repository.cancelSubscription(currentUserId)
                .onSuccess {
                    _bannerMessage.value = "Subscription cancelled. Your uploaded books and saved notes remain accessible."
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to cancel subscription." }
        }
    }

    // --- Support & Privacy ---
    fun submitSupportTicket(category: String, subject: String, description: String) {
        viewModelScope.launch {
            repository.submitSupportTicket(
                userId = currentUserId,
                userEmail = authEmail.ifBlank { "learner@jtai.app" },
                category = category,
                subject = subject,
                description = description
            ).onSuccess {
                _bannerMessage.value = "Support ticket submitted. Our team will respond shortly."
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to submit support ticket."
            }
        }
    }

    fun exportMyData() {
        viewModelScope.launch {
            repository.exportUserDataJson(currentUserId)
                .onSuccess { json -> _exportedJson.value = json }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to export data." }
        }
    }

    fun deleteAccountData(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAccountData(currentUserId)
                .onSuccess { onDeleted() }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to delete account data." }
        }
    }

    companion object {
        private const val TAG = "MainViewModel"

        fun provideFactory(
            context: Context,
            userId: String,
            displayName: String,
            email: String,
            photoUrl: String?
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MainViewModel(
                    repository = JtAiRepository(context.applicationContext),
                    aiService = JtAiService(),
                    currentUserId = userId,
                    authDisplayName = displayName,
                    authEmail = email,
                    authPhotoUrl = photoUrl
                )
            }
        }
    }
}
