package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AppConfig
import com.example.model.CurrencyCode
import com.example.model.DocumentFileType
import com.example.model.LearningDocument
import com.example.model.OPAY_ACCOUNT_NUMBER
import com.example.model.PAYPAL_ACCOUNT_EMAIL
import com.example.model.PaymentRecord
import com.example.model.PaymentStatus
import com.example.model.StudyAsset
import com.example.model.StudySession
import com.example.model.SubscriptionPlan
import com.example.model.SubscriptionStatus
import com.example.model.SupportTicket
import com.example.model.TRIAL_DURATION_DAYS
import com.example.model.TutorConversation
import com.example.model.TutorMessage
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID
import java.util.concurrent.TimeUnit

class JtAiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.guardFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- User Profile & Trial Initialization ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user read refused." }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(uid, OperationType.GET, docRef.path)
        )
    }

    suspend fun createInitialUserProfile(profile: UserProfile): Result<Unit> {
        val path = "users/${profile.userId}"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId) { "Cannot create profile for another user." }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val trialEnd = Timestamp(Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(TRIAL_DURATION_DAYS)))
                val payload = profile.copy(userId = uid, trialEndsAt = trialEnd).toCreateMap()
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        userId: String,
        displayName: String,
        userType: String,
        educationCategory: String,
        classOrQualification: String,
        institution: String?,
        subjects: List<String>,
        preferredLanguage: String,
        learningGoals: String?,
        preferredCurrency: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user profile update refused." }
            val payload = mutableMapOf<String, Any>(
                "displayName" to displayName.trim().take(80).ifBlank { "JT AI Learner" },
                "userType" to userType,
                "educationCategory" to educationCategory,
                "classOrQualification" to classOrQualification.trim().take(80).ifBlank { "General" },
                "subjects" to subjects.take(15),
                "preferredLanguage" to preferredLanguage.trim().take(40).ifBlank { "English" },
                "preferredCurrency" to preferredCurrency,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!institution.isNullOrBlank()) payload["institution"] = institution.trim().take(120)
            if (!learningGoals.isNullOrBlank()) payload["learningGoals"] = learningGoals.trim().take(300)

            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementAiUsage(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "aiRequestsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Book & Document Learning Centre ---
    fun observeDocuments(userId: String): Flow<List<LearningDocument>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/documents"
        emitAll(
            db.collection("users").document(uid).collection("documents")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LearningDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addDocument(
        userId: String,
        title: String,
        fileType: DocumentFileType,
        subject: String,
        contentText: String,
        pageCount: Long
    ): Result<String> {
        val docId = "doc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId/documents/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(160).ifBlank { "Untitled Document" },
                "fileType" to fileType.name,
                "subject" to subject.trim().take(80).ifBlank { "General" },
                "contentText" to contentText.take(250000),
                "pageCount" to pageCount.coerceIn(1L, 10000L),
                "bookmarks" to emptyList<Long>(),
                "highlights" to emptyList<String>(),
                "personalNotes" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("documents").document(docId).set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDocumentAnnotations(
        userId: String,
        docId: String,
        bookmarks: List<Long>,
        highlights: List<String>,
        personalNotes: String,
        lastSummary: String? = null
    ): Result<Unit> {
        val path = "users/$userId/documents/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val payload = mutableMapOf<String, Any>(
                "bookmarks" to bookmarks.distinct().take(100),
                "highlights" to highlights.distinct().take(50),
                "personalNotes" to personalNotes.take(50000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!lastSummary.isNullOrBlank()) {
                payload["lastSummary"] = lastSummary.take(30000)
            }
            db.collection("users").document(uid).collection("documents").document(docId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(userId: String, docId: String): Result<Unit> {
        val path = "users/$userId/documents/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("documents").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI Personal Tutor Conversations ---
    fun observeConversations(userId: String): Flow<List<TutorConversation>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TutorConversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMessages(userId: String, convId: String): Flow<List<TutorMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/conversations/$convId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("conversations").document(convId)
                .collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TutorMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 2, 0) }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createConversation(
        userId: String,
        title: String,
        subject: String,
        educationLevel: String,
        language: String
    ): Result<String> {
        val convId = "conv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId/conversations/$convId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(140).ifBlank { "AI Study Session" },
                "subject" to subject.trim().take(80).ifBlank { "General" },
                "educationLevel" to educationLevel.trim().take(80).ifBlank { "General" },
                "language" to language.trim().take(40).ifBlank { "English" },
                "lastMessagePreview" to "New conversation started",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("conversations").document(convId).set(payload).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTutorMessage(
        userId: String,
        convId: String,
        role: String,
        text: String,
        attachmentLabel: String? = null
    ): Result<Unit> {
        val msgId = "msg_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val path = "users/$userId/conversations/$convId/messages/$msgId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val convRef = db.collection("users").document(uid).collection("conversations").document(convId)
            val msgRef = convRef.collection("messages").document(msgId)
            val msgPayload = mapOf(
                "userId" to uid,
                "role" to role,
                "text" to text.take(60000),
                "attachmentLabel" to attachmentLabel?.take(160),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                convRef,
                mapOf(
                    "lastMessagePreview" to text.replace('\n', ' ').take(180),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Saved Study Assets (Summaries, Quizzes, Flashcards, Lesson Plans, etc.) ---
    fun observeStudyAssets(userId: String): Flow<List<StudyAsset>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/studyAssets"
        emitAll(
            db.collection("users").document(uid).collection("studyAssets")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudyAsset::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveStudyAsset(
        userId: String,
        assetType: String,
        title: String,
        subject: String,
        educationLevel: String,
        content: String,
        structuredJson: String? = null,
        score: Long? = null,
        totalQuestions: Long? = null,
        sourceDocId: String? = null
    ): Result<String> {
        val assetId = "ast_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId/studyAssets/$assetId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val payload = mapOf(
                "userId" to uid,
                "assetType" to assetType,
                "title" to title.trim().take(160).ifBlank { "Saved Study Note" },
                "subject" to subject.trim().take(80).ifBlank { "General" },
                "educationLevel" to educationLevel.trim().take(80).ifBlank { "General" },
                "content" to content.take(120000),
                "structuredJson" to structuredJson?.take(200000),
                "score" to score,
                "totalQuestions" to totalQuestions,
                "sourceDocId" to sourceDocId?.take(128),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("users").document(uid).collection("studyAssets").document(assetId).set(payload).await()
            Result.success(assetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudyAsset(
        userId: String,
        assetId: String,
        title: String,
        content: String,
        structuredJson: String? = null,
        score: Long? = null,
        totalQuestions: Long? = null
    ): Result<Unit> {
        val path = "users/$userId/studyAssets/$assetId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val payload = mutableMapOf<String, Any>(
                "title" to title.trim().take(160).ifBlank { "Study Asset" },
                "content" to content.take(120000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (structuredJson != null) payload["structuredJson"] = structuredJson.take(200000)
            if (score != null) payload["score"] = score
            if (totalQuestions != null) payload["totalQuestions"] = totalQuestions

            db.collection("users").document(uid).collection("studyAssets").document(assetId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudyAsset(userId: String, assetId: String): Result<Unit> {
        val path = "users/$userId/studyAssets/$assetId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("studyAssets").document(assetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Study Planner ---
    fun observeStudySessions(userId: String): Flow<List<StudySession>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/studySessions"
        emitAll(
            db.collection("users").document(uid).collection("studySessions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudySession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveStudySession(
        userId: String,
        title: String,
        subject: String,
        dayOfWeek: String,
        timeLabel: String,
        durationMinutes: Long,
        reminderEnabled: Boolean,
        goalNote: String?
    ): Result<Unit> {
        val sessionId = "ses_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId/studySessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(140).ifBlank { "Study Session" },
                "subject" to subject.trim().take(80).ifBlank { "General" },
                "dayOfWeek" to dayOfWeek.take(20),
                "timeLabel" to timeLabel.take(30),
                "durationMinutes" to durationMinutes.coerceIn(5L, 600L),
                "reminderEnabled" to reminderEnabled,
                "completed" to false,
                "goalNote" to goalNote?.trim()?.take(400)?.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("users").document(uid).collection("studySessions").document(sessionId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStudySessionCompleted(userId: String, sessionId: String, completed: Boolean): Result<Unit> {
        val path = "users/$userId/studySessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("studySessions").document(sessionId).update(
                mapOf("completed" to completed, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudySession(userId: String, sessionId: String): Result<Unit> {
        val path = "users/$userId/studySessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("studySessions").document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Subscription & Payments ---
    fun observePayments(userId: String): Flow<List<PaymentRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/payments"
        emitAll(
            db.collection("users").document(uid).collection("payments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createPendingPayment(
        userId: String,
        userEmail: String?,
        plan: SubscriptionPlan,
        currency: CurrencyCode,
        amount: Double
    ): Result<PaymentRecord> {
        val txRef = "JT_${currency.name}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6).uppercase()}"
        val path = "users/$userId/payments/$txRef"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val existingPayments = db.collection("users").document(uid).collection("payments")
                .whereEqualTo("status", PaymentStatus.AWAITING_CONFIRMATION.name)
                .get()
                .await()
            if (!existingPayments.isEmpty) {
                return Result.failure(
                    IllegalStateException("You already have a payment awaiting confirmation. Please wait for admin confirmation before starting another payment.")
                )
            }

            val gateway = if (currency == CurrencyCode.NGN) "OPAY" else "PAYPAL"
            val destination = if (currency == CurrencyCode.NGN) OPAY_ACCOUNT_NUMBER else PAYPAL_ACCOUNT_EMAIL
            val cleanEmail = userEmail?.trim()?.takeIf { it.length >= 3 }?.take(160)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "transactionRef" to txRef,
                "plan" to plan.name,
                "currency" to currency.name,
                "amount" to amount,
                "gateway" to gateway,
                "destinationAccount" to destination,
                "status" to PaymentStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanEmail != null) {
                payload["userEmail"] = cleanEmail
            }
            db.collection("users").document(uid).collection("payments").document(txRef).set(payload).await()
            Result.success(
                PaymentRecord(
                    id = txRef,
                    userId = uid,
                    userEmail = cleanEmail,
                    transactionRef = txRef,
                    plan = plan.name,
                    currency = currency.name,
                    amount = amount,
                    gateway = gateway,
                    destinationAccount = destination,
                    status = PaymentStatus.PENDING.name
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitPaymentForConfirmation(
        userId: String,
        pendingPayment: PaymentRecord,
        gatewayReference: String,
        payerName: String
    ): Result<Unit> {
        val path = "users/$userId/payments/${pendingPayment.transactionRef}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanRef = gatewayReference.trim().take(160)
            require(cleanRef.length >= 4) {
                "Please enter a valid payment reference (minimum 4 characters)."
            }
            val payRef = db.collection("users").document(uid).collection("payments").document(pendingPayment.transactionRef)
            val existingSnap = payRef.get().await()
            val currentStatus = existingSnap.getString("status")
            if (currentStatus == PaymentStatus.VERIFIED.name) {
                return Result.failure(IllegalStateException("This payment has already been confirmed."))
            }
            if (currentStatus == PaymentStatus.AWAITING_CONFIRMATION.name) {
                return Result.failure(IllegalStateException("This payment proof has already been submitted and is awaiting confirmation."))
            }

            val payload = mutableMapOf<String, Any>(
                "status" to PaymentStatus.AWAITING_CONFIRMATION.name,
                "gatewayReference" to cleanRef,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanPayer = payerName.trim().take(120)
            if (cleanPayer.isNotBlank()) {
                payload["payerName"] = cleanPayer
            }
            payRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markPaymentOutcome(
        userId: String,
        transactionRef: String,
        outcome: PaymentStatus
    ): Result<Unit> {
        val path = "users/$userId/payments/$transactionRef"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("payments").document(transactionRef).update(
                mapOf(
                    "status" to outcome.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelSubscription(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "subscriptionStatus" to SubscriptionStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Customer Support & App Config ---
    fun observeUserTickets(userId: String): Flow<List<SupportTicket>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "supportTickets"
        emitAll(
            db.collection("supportTickets")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun submitSupportTicket(
        userId: String,
        userEmail: String,
        category: String,
        subject: String,
        description: String
    ): Result<Unit> {
        val ticketId = "tkt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "supportTickets/$ticketId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(subject.trim().length >= 2) { "Subject must be at least 2 characters." }
            require(description.trim().length >= 5) { "Description must be at least 5 characters." }
            val payload = mapOf(
                "userId" to uid,
                "userEmail" to userEmail.take(160),
                "category" to category,
                "subject" to subject.trim().take(140),
                "description" to description.trim().take(3000),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("supportTickets").document(ticketId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAppConfig(): Flow<AppConfig> = flow {
        val uid = requireUserId()
        val path = "appConfig/settings"
        emitAll(
            db.collection("appConfig").document("settings")
                .snapshots()
                .map { snap ->
                    snap.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppConfig()
                }
                .guardFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    // --- Privacy: Data Export & Account Deletion ---
    suspend fun exportUserDataJson(userId: String): Result<String> {
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userDoc = db.collection("users").document(uid).get().await().data.orEmpty()
            val docs = db.collection("users").document(uid).collection("documents").get().await().documents.map { it.data }
            val assets = db.collection("users").document(uid).collection("studyAssets").get().await().documents.map { it.data }
            val sessions = db.collection("users").document(uid).collection("studySessions").get().await().documents.map { it.data }
            val export = JSONObject().apply {
                put("exportedAt", Date().toString())
                put("profile", JSONObject(userDoc.mapValues { it.value?.toString() }))
                put("documents", JSONArray(docs.map { JSONObject(it.orEmpty().mapValues { e -> e.value?.toString() }) }))
                put("studyAssets", JSONArray(assets.map { JSONObject(it.orEmpty().mapValues { e -> e.value?.toString() }) }))
                put("studySessions", JSONArray(sessions.map { JSONObject(it.orEmpty().mapValues { e -> e.value?.toString() }) }))
            }
            Result.success(export.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            for (sub in listOf("documents", "studyAssets", "studySessions")) {
                val snap = userRef.collection(sub).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            val convSnap = userRef.collection("conversations").get().await()
            for (conv in convSnap.documents) {
                val msgSnap = conv.reference.collection("messages").get().await()
                for (msg in msgSnap.documents) {
                    msg.reference.delete().await()
                }
                conv.reference.delete().await()
            }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
