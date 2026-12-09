package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date
import java.util.concurrent.TimeUnit

const val ADMIN_BOOTSTRAP_EMAIL = "ismailabdulwaahid1@gmail.com"
const val OPAY_ACCOUNT_NUMBER = "7036161403"
const val PAYPAL_ACCOUNT_EMAIL = "ismailabdulwaahid1@gmail.com"
const val MONTHLY_PRICE_NGN = 3000L
const val ANNUAL_PRICE_NGN = 20000L
const val MONTHLY_PRICE_USD = 3.0
const val ANNUAL_PRICE_USD = 20.0
const val TRIAL_DURATION_DAYS = 7L

enum class UserRole {
    USER, ADMIN;
    companion object {
        fun from(raw: String?): UserRole = entries.firstOrNull { it.name == raw } ?: USER
    }
}

enum class UserType(val label: String, val isEducator: Boolean = false) {
    STUDENT("Student"),
    TEACHER("Teacher", isEducator = true),
    LECTURER("Lecturer", isEducator = true),
    RESEARCHER("Researcher"),
    INDEPENDENT("Independent Learner");

    companion object {
        fun from(raw: String?): UserType = entries.firstOrNull { it.name == raw } ?: STUDENT
    }
}

enum class EducationCategory(
    val title: String,
    val subtitle: String,
    val presets: List<String>,
    val defaultPromptLevel: String
) {
    EARLY_CHILDHOOD(
        title = "Early Childhood",
        subtitle = "Preschool, Nursery, Kindergarten & basic literacy/numeracy",
        presets = listOf("Preschool", "Nursery 1", "Nursery 2", "Kindergarten"),
        defaultPromptLevel = "Very gentle, playful, concrete everyday words, counting/storytelling analogies"
    ),
    PRIMARY(
        title = "Primary Education",
        subtitle = "Primary 1 to Primary 6 foundational subjects",
        presets = listOf("Primary 1", "Primary 2", "Primary 3", "Primary 4", "Primary 5", "Primary 6"),
        defaultPromptLevel = "Warm, clear everyday words, step-by-step relatable examples, basic science & math"
    ),
    JUNIOR_SECONDARY(
        title = "Junior Secondary",
        subtitle = "JSS 1 to JSS 3 & BECE preparation",
        presets = listOf("JSS 1", "JSS 2", "JSS 3"),
        defaultPromptLevel = "Supportive coach, foundational academic terms, clear formulas and cause-and-effect"
    ),
    SENIOR_SECONDARY(
        title = "Senior Secondary",
        subtitle = "SS 1 to SS 3, WAEC, NECO, JAMB, NABTEB & Post-UTME",
        presets = listOf("SS 1", "SS 2", "SS 3 (WAEC/NECO)", "JAMB / UTME Candidate", "NABTEB / Technical"),
        defaultPromptLevel = "Focused exam mentor, formal subject terminology, worked derivations, exam-ready clarity"
    ),
    UNDERGRADUATE(
        title = "Undergraduate",
        subtitle = "University, Polytechnic (ND/HND) & College of Education",
        presets = listOf("100 Level / ND 1", "200 Level / ND 2", "300 Level / HND 1", "400-500 Level / HND 2", "College of Education (NCE)"),
        defaultPromptLevel = "Rigorous university lecturer/peer level, formal mechanisms, equations, and analytical depth"
    ),
    POSTGRADUATE(
        title = "Postgraduate",
        subtitle = "PGD, Master's, MPhil, PhD & research methodology",
        presets = listOf("Postgraduate Diploma (PGD)", "Master's (M.Sc./M.A.)", "MPhil", "PhD / Doctoral Researcher"),
        defaultPromptLevel = "Scholarly research advisor, advanced theoretical frameworks, methodology critique, academic rigor"
    ),
    PROFESSIONAL_VOCATIONAL(
        title = "Professional & Vocational",
        subtitle = "Certifications, technical trades, digital & business skills",
        presets = listOf("Professional Certification (ICAN/ACCA/PMP)", "Digital & Software Skills", "Vocational & Technical Trade", "Business & Entrepreneurship"),
        defaultPromptLevel = "Practical industry mentor, applied standards, real scenarios, troubleshooting"
    ),
    LIFELONG(
        title = "Lifelong & Independent",
        subtitle = "Adult education, languages, skills & personal growth",
        presets = listOf("Adult Education", "Language Learner", "Skill Acquisition", "General Knowledge"),
        defaultPromptLevel = "Respectful adaptable partner, jargon-free clarity with optional depth"
    );

    companion object {
        fun from(raw: String?): EducationCategory = entries.firstOrNull { it.name == raw } ?: SENIOR_SECONDARY
    }
}

enum class SupportedLanguage(val label: String, val localeTag: String) {
    ENGLISH("English", "en"),
    YORUBA("Yoruba", "yo"),
    HAUSA("Hausa", "ha"),
    IGBO("Igbo", "ig"),
    FRENCH("French", "fr"),
    ARABIC("Arabic", "ar"),
    SPANISH("Spanish", "es"),
    SWAHILI("Swahili", "sw"),
    PIDGIN("Nigerian Pidgin", "en-NG");

    companion object {
        fun listLabels(): List<String> = entries.map { it.label }
    }
}

enum class CurrencyCode(val symbol: String, val displayName: String) {
    NGN("₦", "Nigerian Naira (NGN)"),
    USD("$", "US Dollar (USD)");

    companion object {
        fun from(raw: String?): CurrencyCode = entries.firstOrNull { it.name == raw } ?: NGN
    }
}

enum class SubscriptionPlan(val label: String, val priceNgn: Long, val priceUsd: Double, val durationDays: Long) {
    FREE_TRIAL("7-Day Free Trial", 0L, 0.0, 7L),
    MONTHLY("Monthly Plan", MONTHLY_PRICE_NGN, MONTHLY_PRICE_USD, 30L),
    ANNUAL("Annual Plan", ANNUAL_PRICE_NGN, ANNUAL_PRICE_USD, 365L),
    NONE("No Active Plan", 0L, 0.0, 0L);

    companion object {
        fun from(raw: String?): SubscriptionPlan = entries.firstOrNull { it.name == raw } ?: FREE_TRIAL
    }
}

enum class SubscriptionStatus(val label: String) {
    TRIAL("Free Trial"),
    ACTIVE("Active"),
    EXPIRED("Expired (Read-Only)"),
    CANCELLED("Cancelled");

    companion object {
        fun from(raw: String?): SubscriptionStatus = entries.firstOrNull { it.name == raw } ?: TRIAL
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = UserRole.USER.name,
    val userType: String = UserType.STUDENT.name,
    val educationCategory: String = EducationCategory.SENIOR_SECONDARY.name,
    val classOrQualification: String = "SS 1",
    val institution: String? = null,
    val subjects: List<String> = listOf("Mathematics", "English"),
    val preferredLanguage: String = "English",
    val learningGoals: String? = null,
    val preferredCurrency: String = CurrencyCode.NGN.name,
    val subscriptionPlan: String = SubscriptionPlan.FREE_TRIAL.name,
    val subscriptionStatus: String = SubscriptionStatus.TRIAL.name,
    @ServerTimestamp val trialStartedAt: Timestamp? = null,
    val trialEndsAt: Timestamp? = null,
    val subscriptionStartedAt: Timestamp? = null,
    val subscriptionEndsAt: Timestamp? = null,
    val lastPaymentRef: String? = null,
    val aiRequestsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun educationCategoryEnum(): EducationCategory = EducationCategory.from(educationCategory)
    fun userTypeEnum(): UserType = UserType.from(userType)
    fun currencyEnum(): CurrencyCode = CurrencyCode.from(preferredCurrency)
    fun planEnum(): SubscriptionPlan = SubscriptionPlan.from(subscriptionPlan)
    fun statusEnum(): SubscriptionStatus = SubscriptionStatus.from(subscriptionStatus)
    fun isAdminUser(): Boolean =
        role == UserRole.ADMIN.name || email.equals(ADMIN_BOOTSTRAP_EMAIL, ignoreCase = true)

    fun evaluateEntitlement(nowMillis: Long = System.currentTimeMillis()): EntitlementState {
        val trialEndMs = trialEndsAt?.toDate()?.time
        val subEndMs = subscriptionEndsAt?.toDate()?.time
        val status = statusEnum()

        val isTrialActive = status == SubscriptionStatus.TRIAL && trialEndMs != null && nowMillis <= trialEndMs
        val isPaidActive = status == SubscriptionStatus.ACTIVE && subEndMs != null && nowMillis <= subEndMs
        val hasAiAccess = isTrialActive || isPaidActive

        val activeExpiryMs = when {
            isPaidActive -> subEndMs
            isTrialActive -> trialEndMs
            else -> subEndMs ?: trialEndMs
        }

        val daysRemaining = if (activeExpiryMs != null && activeExpiryMs > nowMillis) {
            TimeUnit.MILLISECONDS.toDays(activeExpiryMs - nowMillis) + 1L
        } else {
            0L
        }

        val effectiveStatus = when {
            isPaidActive -> SubscriptionStatus.ACTIVE
            isTrialActive -> SubscriptionStatus.TRIAL
            status == SubscriptionStatus.CANCELLED -> SubscriptionStatus.CANCELLED
            else -> SubscriptionStatus.EXPIRED
        }

        return EntitlementState(
            effectiveStatus = effectiveStatus,
            plan = planEnum(),
            hasAiAccess = hasAiAccess,
            isReadOnlyMode = !hasAiAccess,
            isTrial = isTrialActive,
            daysRemaining = daysRemaining,
            trialStartDate = trialStartedAt?.toDate(),
            trialEndDate = trialEndsAt?.toDate(),
            subscriptionStartDate = subscriptionStartedAt?.toDate(),
            subscriptionEndDate = subscriptionEndsAt?.toDate()
        )
    }

    fun toCreateMap(): Map<String, Any> {
        val nowMs = System.currentTimeMillis()
        val trialEndTimestamp = trialEndsAt ?: Timestamp(Date(nowMs + TimeUnit.DAYS.toMillis(TRIAL_DURATION_DAYS)))
        return mapOf(
            "userId" to userId,
            "displayName" to displayName.take(80).ifBlank { "JT AI Learner" },
            "email" to email.take(160).ifBlank { "learner@jtai.app" },
            "photoUrl" to photoUrl?.take(500),
            "role" to UserRole.USER.name,
            "userType" to userType,
            "educationCategory" to educationCategory,
            "classOrQualification" to classOrQualification.take(80).ifBlank { "General" },
            "institution" to institution?.take(120)?.takeIf { it.isNotBlank() },
            "subjects" to subjects.take(15),
            "preferredLanguage" to preferredLanguage.take(40).ifBlank { "English" },
            "learningGoals" to learningGoals?.take(300)?.takeIf { it.isNotBlank() },
            "preferredCurrency" to preferredCurrency,
            "subscriptionPlan" to SubscriptionPlan.FREE_TRIAL.name,
            "subscriptionStatus" to SubscriptionStatus.TRIAL.name,
            "trialStartedAt" to FieldValue.serverTimestamp(),
            "trialEndsAt" to trialEndTimestamp,
            "aiRequestsCount" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

data class EntitlementState(
    val effectiveStatus: SubscriptionStatus,
    val plan: SubscriptionPlan,
    val hasAiAccess: Boolean,
    val isReadOnlyMode: Boolean,
    val isTrial: Boolean,
    val daysRemaining: Long,
    val trialStartDate: Date?,
    val trialEndDate: Date?,
    val subscriptionStartDate: Date?,
    val subscriptionEndDate: Date?
)
