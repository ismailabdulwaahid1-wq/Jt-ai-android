package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class DocumentFileType(val label: String) {
    PDF("PDF Book"),
    DOCX("Word Document"),
    PPTX("PowerPoint Slides"),
    TXT("Text File"),
    IMAGE("Scanned Notes"),
    NOTE("Written Notes");

    companion object {
        fun from(raw: String?): DocumentFileType = entries.firstOrNull { it.name == raw } ?: NOTE
    }
}

@Keep
@IgnoreExtraProperties
data class LearningDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val fileType: String = DocumentFileType.NOTE.name,
    val subject: String = "General",
    val contentText: String = "",
    val pageCount: Long = 1L,
    val bookmarks: List<Long> = emptyList(),
    val highlights: List<String> = emptyList(),
    val personalNotes: String = "",
    val lastSummary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun pages(): List<String> {
        val text = contentText.trim()
        if (text.isEmpty()) return listOf("No text extracted yet.")
        val explicitPages = text.split("\n--- Page ").filter { it.isNotBlank() }
        if (explicitPages.size > 1) {
            return explicitPages.mapIndexed { idx, chunk ->
                if (idx == 0) chunk else "--- Page $chunk"
            }
        }
        val chunkSize = 1800
        return text.chunked(chunkSize)
    }
}

@Keep
@IgnoreExtraProperties
data class TutorConversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "General",
    val educationLevel: String = "",
    val language: String = "English",
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TutorMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val text: String = "",
    val attachmentLabel: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class AssetType(val label: String) {
    SUMMARY("Summary"),
    QUIZ("Quiz & Exam"),
    FLASHCARD_DECK("Flashcards"),
    LESSON_PLAN("Lesson Plan"),
    ASSIGNMENT("Assignment Guide"),
    STEM_SOLUTION("Math & Science"),
    TRANSLATION("Translation"),
    VISUAL_NOTE("Visual Diagram");

    companion object {
        fun from(raw: String?): AssetType = entries.firstOrNull { it.name == raw } ?: SUMMARY
    }
}

@Keep
@IgnoreExtraProperties
data class StudyAsset(
    @DocumentId val id: String = "",
    val userId: String = "",
    val assetType: String = AssetType.SUMMARY.name,
    val title: String = "",
    val subject: String = "General",
    val educationLevel: String = "",
    val content: String = "",
    val structuredJson: String? = null,
    val score: Long? = null,
    val totalQuestions: Long? = null,
    val sourceDocId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "General",
    val dayOfWeek: String = "Monday",
    val timeLabel: String = "16:00",
    val durationMinutes: Long = 45L,
    val reminderEnabled: Boolean = true,
    val completed: Boolean = false,
    val goalNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class PaymentStatus(val label: String) {
    PENDING("Pending"),
    AWAITING_CONFIRMATION("Awaiting Confirmation"),
    VERIFIED("Confirmed"),
    FAILED("Failed"),
    CANCELLED("Cancelled"),
    REFUNDED("Refunded");

    companion object {
        fun from(raw: String?): PaymentStatus = entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String? = null,
    val payerName: String? = null,
    val transactionRef: String = "",
    val plan: String = SubscriptionPlan.MONTHLY.name,
    val currency: String = CurrencyCode.NGN.name,
    val amount: Double = 3000.0,
    val gateway: String = "OPAY",
    val destinationAccount: String = OPAY_ACCOUNT_NUMBER,
    val gatewayReference: String? = null,
    val adminNote: String? = null,
    val confirmedBy: String? = null,
    val confirmedAt: Timestamp? = null,
    val status: String = PaymentStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val category: String = "TECHNICAL",
    val subject: String = "",
    val description: String = "",
    val status: String = "OPEN",
    val adminReply: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "settings",
    val monthlyPriceNgn: Long = MONTHLY_PRICE_NGN,
    val annualPriceNgn: Long = ANNUAL_PRICE_NGN,
    val monthlyPriceUsd: Double = MONTHLY_PRICE_USD,
    val annualPriceUsd: Double = ANNUAL_PRICE_USD,
    val trialDays: Long = TRIAL_DURATION_DAYS,
    val opayAccount: String = OPAY_ACCOUNT_NUMBER,
    val paypalEmail: String = PAYPAL_ACCOUNT_EMAIL,
    val maintenanceMode: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class QuizQuestion(
    val id: Int,
    val question: String,
    val type: String,
    val options: List<String>,
    val correctAnswer: String,
    val explanation: String
)

data class FlashcardItem(
    val id: String,
    val front: String,
    val back: String,
    val category: String = "General",
    val mastery: Int = 0 // 0 = New, 1 = Learning, 2 = Mastered
)

data class VideoResource(
    val videoId: String,
    val title: String,
    val author: String,
    val watchUrl: String,
    val embedUrl: String,
    val source: String = "YouTube",
    val verified: Boolean = true
)
