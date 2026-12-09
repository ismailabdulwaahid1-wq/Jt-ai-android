package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.model.AppConfig
import com.example.model.CurrencyCode
import com.example.model.EntitlementState
import com.example.model.PaymentRecord
import com.example.model.PaymentStatus
import com.example.model.SubscriptionPlan
import com.example.model.SubscriptionStatus
import com.example.model.UserProfile
import com.example.viewmodel.TRIAL_EXPIRED_LOCK_MESSAGE
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubscriptionScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    appConfig: AppConfig,
    paymentsState: UiState<List<PaymentRecord>>,
    pendingCheckout: PaymentRecord?,
    onInitiateCheckout: (SubscriptionPlan, CurrencyCode) -> Unit,
    onSubmitForConfirmation: (String, String) -> Unit,
    onMarkCheckoutOutcome: (PaymentStatus) -> Unit,
    onCancelSubscription: () -> Unit,
    onFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    var selectedCurrency by remember(profile.preferredCurrency) {
        mutableStateOf(profile.currencyEnum())
    }
    var inspectedReceipt by remember { mutableStateOf<PaymentRecord?>(null) }
    var showCancelConfirm by remember { mutableStateOf(false) }

    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Subscription & Billing", style = MaterialTheme.typography.titleLarge)
                    Text("Transparent plans & read-only protection", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Account Entitlement Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (entitlement.hasAiAccess) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Verified, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Status: ${entitlement.effectiveStatus.label} (${entitlement.plan.label})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (entitlement.trialStartDate != null) {
                        Text("Free Trial Started: ${dateFmt.format(entitlement.trialStartDate)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (entitlement.trialEndDate != null) {
                        Text("Free Trial Expiry: ${dateFmt.format(entitlement.trialEndDate)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (entitlement.subscriptionStartDate != null) {
                        Text("Paid Plan Start: ${dateFmt.format(entitlement.subscriptionStartDate)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (entitlement.subscriptionEndDate != null) {
                        Text("Next Renewal / Expiry: ${dateFmt.format(entitlement.subscriptionEndDate)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (entitlement.isReadOnlyMode) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(TRIAL_EXPIRED_LOCK_MESSAGE, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    } else {
                        Text("Days remaining in current cycle: ${entitlement.daysRemaining}", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Currency Selector
            Text("Select Billing Currency & Gateway", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = selectedCurrency == CurrencyCode.NGN,
                    onClick = { selectedCurrency = CurrencyCode.NGN },
                    label = { Text("Nigeria (NGN ₦ • OPay)") },
                    modifier = Modifier.testTag("currency_ngn_chip")
                )
                FilterChip(
                    selected = selectedCurrency == CurrencyCode.USD,
                    onClick = { selectedCurrency = CurrencyCode.USD },
                    label = { Text("International (USD $ • PayPal)") },
                    modifier = Modifier.testTag("currency_usd_chip")
                )
            }

            // Payment Destination Details
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedCurrency == CurrencyCode.NGN) "OPay Merchant Account (NGN)" else "PayPal Merchant Account (USD)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = if (selectedCurrency == CurrencyCode.NGN) appConfig.opayAccount else appConfig.paypalEmail,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = {
                            val value = if (selectedCurrency == CurrencyCode.NGN) appConfig.opayAccount else appConfig.paypalEmail
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("JT AI Payment Account", value))
                            onFeedback("Copied payment account: $value")
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy account")
                    }
                }
            }

            val awaitingConfirmation = payments.firstOrNull {
                it.status == PaymentStatus.AWAITING_CONFIRMATION.name
            }
            if (awaitingConfirmation != null) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth().testTag("awaiting_confirmation_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Payment Awaiting Confirmation",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "We received your ${awaitingConfirmation.gateway} payment reference (${awaitingConfirmation.gatewayReference ?: "Submitted"}) for ${awaitingConfirmation.currency} ${awaitingConfirmation.amount}.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Order Ref: ${awaitingConfirmation.transactionRef} • Your subscription unlocks automatically once confirmed by JT AI Admin.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Monthly & Annual Plan Cards
            val formatUsd = { amt: Double ->
                if (amt % 1.0 == 0.0) "$${amt.toLong()}" else "$${String.format(Locale.US, "%.2f", amt)}"
            }
            val monthlyLabel = if (selectedCurrency == CurrencyCode.NGN) "₦${appConfig.monthlyPriceNgn}" else formatUsd(appConfig.monthlyPriceUsd)
            val annualLabel = if (selectedCurrency == CurrencyCode.NGN) "₦${appConfig.annualPriceNgn}" else formatUsd(appConfig.annualPriceUsd)

            PlanOptionCard(
                title = "Monthly Plan",
                price = "$monthlyLabel / month",
                description = "Full AI Tutor, Book Q&A, Summariser, Exams & Quizzes, Flashcards, Math & Science Solver, AI Diagrams & Translator.",
                badge = "Flexible",
                testTag = "subscribe_monthly_button",
                enabled = awaitingConfirmation == null,
                onSelect = { onInitiateCheckout(SubscriptionPlan.MONTHLY, selectedCurrency) }
            )

            PlanOptionCard(
                title = "Annual Plan",
                price = "$annualLabel / year",
                description = "365 days uninterrupted access to every JT AI academic & educator tool + priority support.",
                badge = "Save 44% vs Monthly",
                testTag = "subscribe_annual_button",
                enabled = awaitingConfirmation == null,
                onSelect = { onInitiateCheckout(SubscriptionPlan.ANNUAL, selectedCurrency) }
            )

            if (entitlement.effectiveStatus == SubscriptionStatus.ACTIVE) {
                OutlinedButton(
                    onClick = { showCancelConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Cancel Subscription (Keep Library Free)") }
            }

            // Payment History
            Text("Payment History & Receipts (${payments.size})", style = MaterialTheme.typography.titleLarge)
            if (payments.isEmpty()) {
                Text("No payment transactions recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                payments.forEach { pay ->
                    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${SubscriptionPlan.from(pay.plan).label} • ${pay.currency} ${pay.amount}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Ref: ${pay.transactionRef} • ${pay.gateway}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "Status: ${PaymentStatus.from(pay.status).label}" + (pay.createdAt?.toDate()?.let { " • ${dateFmt.format(it)}" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            IconButton(onClick = { inspectedReceipt = pay }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.ReceiptLong, contentDescription = "View Receipt")
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingCheckout != null) {
        CheckoutConfirmationDialog(
            record = pendingCheckout,
            defaultPayerName = profile.displayName,
            onSubmitForConfirmation = onSubmitForConfirmation,
            onMarkOutcome = onMarkCheckoutOutcome,
            onFeedback = onFeedback
        )
    }

    if (inspectedReceipt != null) {
        val rec = inspectedReceipt!!
        AlertDialog(
            onDismissRequest = { inspectedReceipt = null },
            title = { Text("JT AI Payment Receipt") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Transaction Ref: ${rec.transactionRef}")
                    Text("Plan: ${SubscriptionPlan.from(rec.plan).label}")
                    Text("Amount: ${rec.currency} ${rec.amount}")
                    Text("Gateway: ${rec.gateway} (${rec.destinationAccount})")
                    Text("Payer Name: ${rec.payerName ?: profile.displayName}")
                    Text("Payment Ref: ${rec.gatewayReference ?: "Not submitted"}")
                    Text("Status: ${PaymentStatus.from(rec.status).label}")
                    if (!rec.confirmedBy.isNullOrBlank()) {
                        Text("Reviewed By: ${rec.confirmedBy}")
                    }
                    if (!rec.adminNote.isNullOrBlank()) {
                        Text("Note: ${rec.adminNote}")
                    }
                    rec.createdAt?.toDate()?.let { Text("Timestamp: ${dateFmt.format(it)}") }
                }
            },
            confirmButton = { TextButton(onClick = { inspectedReceipt = null }) { Text("Close") } }
        )
    }

    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text("Cancel Subscription?") },
            text = {
                Text("Cancelling ends AI generator renewal. Your uploaded books, highlights, summaries, quizzes, and study notes remain accessible for free.")
            },
            confirmButton = {
                Button(onClick = {
                    showCancelConfirm = false
                    onCancelSubscription()
                }) { Text("Confirm Cancellation") }
            },
            dismissButton = { TextButton(onClick = { showCancelConfirm = false }) { Text("Keep Plan") } }
        )
    }
}

@Composable
private fun PlanOptionCard(
    title: String,
    price: String,
    description: String,
    badge: String,
    testTag: String,
    enabled: Boolean = true,
    onSelect: () -> Unit
) {
    ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                AssistChip(onClick = { if (enabled) onSelect() }, label = { Text(badge) })
            }
            Text(price, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = onSelect,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().testTag(testTag)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (enabled) "Choose $title" else "Confirmation Pending")
            }
        }
    }
}

@Composable
private fun CheckoutConfirmationDialog(
    record: PaymentRecord,
    defaultPayerName: String,
    onSubmitForConfirmation: (String, String) -> Unit,
    onMarkOutcome: (PaymentStatus) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var gatewayRef by remember { mutableStateOf("") }
    var payerName by remember(defaultPayerName) { mutableStateOf(defaultPayerName) }

    AlertDialog(
        onDismissRequest = { onMarkOutcome(PaymentStatus.CANCELLED) },
        title = { Text("Pay via ${record.gateway} & Submit Proof") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Order Reference: ${record.transactionRef}", style = MaterialTheme.typography.labelLarge)
                Text("Amount Due: ${record.currency} ${record.amount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Transfer to ${record.gateway}: ${record.destinationAccount}", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Account", record.destinationAccount))
                        onFeedback("Copied ${record.destinationAccount}")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Copy ${record.gateway} Account") }

                OutlinedTextField(
                    value = payerName,
                    onValueChange = { payerName = it },
                    label = { Text("Sender / Account Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payer_name_input")
                )
                OutlinedTextField(
                    value = gatewayRef,
                    onValueChange = { gatewayRef = it },
                    label = { Text("${record.gateway} Receipt / Transaction ID") },
                    placeholder = { Text("Enter transfer/PayPal reference") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("gateway_reference_input")
                )
                Text(
                    text = "Your payment will be confirmed before AI access is unlocked for your account.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Medium
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmitForConfirmation(gatewayRef, payerName) },
                enabled = gatewayRef.trim().length >= 4,
                modifier = Modifier.testTag("submit_payment_confirmation_button")
            ) { Text("Submit for Confirmation") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onMarkOutcome(PaymentStatus.FAILED) }) { Text("Failed") }
                TextButton(onClick = { onMarkOutcome(PaymentStatus.CANCELLED) }) { Text("Cancel") }
            }
        }
    )
}
