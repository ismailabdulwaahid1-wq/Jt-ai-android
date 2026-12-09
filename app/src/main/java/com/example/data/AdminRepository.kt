package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AppConfig
import com.example.model.PaymentRecord
import com.example.model.SubscriptionPlan
import com.example.model.SubscriptionStatus
import com.example.model.SupportTicket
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
import java.util.Date
import java.util.concurrent.TimeUnit

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun <T> Flow<T>.guardErrors(op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser != null) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .guardErrors(OperationType.LIST, "users")
        )
    }

    fun observeAllPayments(): Flow<List<PaymentRecord>> = flow {
        emitAll(
            db.collectionGroup("payments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .guardErrors(OperationType.LIST, "payments")
        )
    }

    fun observeAllSupportTickets(): Flow<List<SupportTicket>> = flow {
        emitAll(
            db.collection("supportTickets")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .guardErrors(OperationType.LIST, "supportTickets")
        )
    }

    suspend fun confirmPaymentAndUnlock(payment: PaymentRecord): Result<Unit> {
        val txRef = payment.transactionRef.ifBlank { payment.id }
        val path = "users/${payment.userId}/payments/$txRef"
        return try {
            val adminEmail = auth.currentUser?.email ?: "admin@jtai.app"
            val payRef = db.collection("users").document(payment.userId)
                .collection("payments").document(txRef)
            val existingSnap = payRef.get().await()
            if (existingSnap.getString("status") == com.example.model.PaymentStatus.VERIFIED.name) {
                return Result.failure(IllegalStateException("Payment $txRef is already confirmed."))
            }

            val plan = SubscriptionPlan.from(payment.plan)
            val subEnd = Timestamp(Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(plan.durationDays.coerceAtLeast(30L))))
            val userRef = db.collection("users").document(payment.userId)

            val batch = db.batch()
            batch.update(
                payRef,
                mapOf(
                    "status" to com.example.model.PaymentStatus.VERIFIED.name,
                    "confirmedBy" to adminEmail.take(160),
                    "confirmedAt" to FieldValue.serverTimestamp(),
                    "adminNote" to "Payment confirmed & subscription unlocked",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "subscriptionPlan" to plan.name,
                    "subscriptionStatus" to SubscriptionStatus.ACTIVE.name,
                    "subscriptionStartedAt" to FieldValue.serverTimestamp(),
                    "subscriptionEndsAt" to subEnd,
                    "lastPaymentRef" to txRef,
                    "preferredCurrency" to payment.currency,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectPayment(payment: PaymentRecord, reason: String): Result<Unit> {
        val txRef = payment.transactionRef.ifBlank { payment.id }
        val path = "users/${payment.userId}/payments/$txRef"
        return try {
            val adminEmail = auth.currentUser?.email ?: "admin@jtai.app"
            db.collection("users").document(payment.userId)
                .collection("payments").document(txRef)
                .update(
                    mapOf(
                        "status" to com.example.model.PaymentStatus.FAILED.name,
                        "confirmedBy" to adminEmail.take(160),
                        "adminNote" to reason.trim().ifBlank { "Payment not confirmed / reference not found" }.take(400),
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

    suspend fun adminUpdateUserSubscription(
        targetUserId: String,
        plan: SubscriptionPlan,
        status: SubscriptionStatus
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            val endDate = if (status == SubscriptionStatus.ACTIVE) {
                Timestamp(Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(plan.durationDays.coerceAtLeast(30L))))
            } else null

            val payload = mutableMapOf<String, Any>(
                "subscriptionPlan" to plan.name,
                "subscriptionStatus" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status == SubscriptionStatus.ACTIVE && endDate != null) {
                payload["subscriptionStartedAt"] = FieldValue.serverTimestamp()
                payload["subscriptionEndsAt"] = endDate
            }
            db.collection("users").document(targetUserId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminReplyToTicket(
        ticketId: String,
        status: String,
        adminReply: String
    ): Result<Unit> {
        val path = "supportTickets/$ticketId"
        return try {
            db.collection("supportTickets").document(ticketId).update(
                mapOf(
                    "status" to status,
                    "adminReply" to adminReply.trim().take(2000),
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

    suspend fun updateAppConfig(config: AppConfig): Result<Unit> {
        val path = "appConfig/settings"
        return try {
            val payload = mapOf(
                "monthlyPriceNgn" to config.monthlyPriceNgn,
                "annualPriceNgn" to config.annualPriceNgn,
                "monthlyPriceUsd" to config.monthlyPriceUsd,
                "annualPriceUsd" to config.annualPriceUsd,
                "trialDays" to config.trialDays,
                "opayAccount" to config.opayAccount,
                "paypalEmail" to config.paypalEmail,
                "maintenanceMode" to config.maintenanceMode,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("appConfig").document("settings").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
