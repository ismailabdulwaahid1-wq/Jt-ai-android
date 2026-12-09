package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.UiState
import com.example.data.AdminRepository
import com.example.model.AppConfig
import com.example.model.CurrencyCode
import com.example.model.PaymentRecord
import com.example.model.PaymentStatus
import com.example.model.SubscriptionPlan
import com.example.model.SubscriptionStatus
import com.example.model.SupportTicket
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AdminDashboardStats(
    val totalUsers: Int = 0,
    val activeSubscribers: Int = 0,
    val usersOnTrial: Int = 0,
    val expiredUsers: Int = 0,
    val monthlySubscribers: Int = 0,
    val annualSubscribers: Int = 0,
    val totalAiCalls: Long = 0L,
    val totalRevenueNgn: Double = 0.0,
    val totalRevenueUsd: Double = 0.0,
    val pendingConfirmations: Int = 0,
    val openTickets: Int = 0
)

class AdminViewModel(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private fun <T> Flow<T>.toState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w("AdminViewModel", "Error loading $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val usersState: StateFlow<UiState<List<UserProfile>>> =
        adminRepository.observeAllUsers().toState("users")

    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> =
        adminRepository.observeAllPayments().toState("payments")

    val ticketsState: StateFlow<UiState<List<SupportTicket>>> =
        adminRepository.observeAllSupportTickets().toState("support tickets")

    private val _adminFeedback = MutableStateFlow<String?>(null)
    val adminFeedback: StateFlow<String?> = _adminFeedback.asStateFlow()

    fun clearFeedback() {
        _adminFeedback.value = null
    }

    fun computeStats(
        users: List<UserProfile>,
        payments: List<PaymentRecord>,
        tickets: List<SupportTicket>
    ): AdminDashboardStats {
        val entitlements = users.map { it.evaluateEntitlement() }
        val verifiedPayments = payments.filter { it.status == PaymentStatus.VERIFIED.name }
        val pendingCount = payments.count {
            it.status == PaymentStatus.AWAITING_CONFIRMATION.name || it.status == PaymentStatus.PENDING.name
        }
        return AdminDashboardStats(
            totalUsers = users.size,
            activeSubscribers = entitlements.count { it.effectiveStatus == SubscriptionStatus.ACTIVE },
            usersOnTrial = entitlements.count { it.effectiveStatus == SubscriptionStatus.TRIAL },
            expiredUsers = entitlements.count { it.isReadOnlyMode },
            monthlySubscribers = users.count {
                it.planEnum() == SubscriptionPlan.MONTHLY && it.evaluateEntitlement().effectiveStatus == SubscriptionStatus.ACTIVE
            },
            annualSubscribers = users.count {
                it.planEnum() == SubscriptionPlan.ANNUAL && it.evaluateEntitlement().effectiveStatus == SubscriptionStatus.ACTIVE
            },
            totalAiCalls = users.sumOf { it.aiRequestsCount },
            totalRevenueNgn = verifiedPayments.filter { it.currency == CurrencyCode.NGN.name }.sumOf { it.amount },
            totalRevenueUsd = verifiedPayments.filter { it.currency == CurrencyCode.USD.name }.sumOf { it.amount },
            pendingConfirmations = pendingCount,
            openTickets = tickets.count { it.status != "RESOLVED" }
        )
    }

    fun confirmPayment(payment: PaymentRecord) {
        viewModelScope.launch {
            adminRepository.confirmPaymentAndUnlock(payment)
                .onSuccess {
                    _adminFeedback.value = "Confirmed payment ${payment.transactionRef} and unlocked ${SubscriptionPlan.from(payment.plan).label} for user."
                }
                .onFailure {
                    _adminFeedback.value = it.localizedMessage ?: "Failed to confirm payment."
                }
        }
    }

    fun rejectPayment(payment: PaymentRecord, reason: String) {
        viewModelScope.launch {
            adminRepository.rejectPayment(payment, reason)
                .onSuccess {
                    _adminFeedback.value = "Payment ${payment.transactionRef} marked as Failed / Not Confirmed."
                }
                .onFailure {
                    _adminFeedback.value = it.localizedMessage ?: "Failed to reject payment."
                }
        }
    }

    fun updateUserSubscription(userId: String, plan: SubscriptionPlan, status: SubscriptionStatus) {
        viewModelScope.launch {
            adminRepository.adminUpdateUserSubscription(userId, plan, status)
                .onSuccess { _adminFeedback.value = "Updated user subscription to ${plan.label} (${status.label})." }
                .onFailure { _adminFeedback.value = it.localizedMessage ?: "Failed to update user." }
        }
    }

    fun replyTicket(ticketId: String, status: String, reply: String) {
        viewModelScope.launch {
            adminRepository.adminReplyToTicket(ticketId, status, reply)
                .onSuccess { _adminFeedback.value = "Ticket updated." }
                .onFailure { _adminFeedback.value = it.localizedMessage ?: "Failed to update ticket." }
        }
    }

    fun saveAppConfig(config: AppConfig) {
        viewModelScope.launch {
            adminRepository.updateAppConfig(config)
                .onSuccess { _adminFeedback.value = "Platform configuration saved." }
                .onFailure { _adminFeedback.value = it.localizedMessage ?: "Failed to save config." }
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AdminViewModel(AdminRepository(context.applicationContext))
            }
        }
    }
}
