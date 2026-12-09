package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.model.AppConfig
import com.example.model.PaymentRecord
import com.example.model.PaymentStatus
import com.example.model.SubscriptionPlan
import com.example.model.SubscriptionStatus
import com.example.model.SupportTicket
import com.example.model.UserProfile
import com.example.viewmodel.AdminDashboardStats

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    currentProfile: UserProfile,
    usersState: UiState<List<UserProfile>>,
    paymentsState: UiState<List<PaymentRecord>>,
    ticketsState: UiState<List<SupportTicket>>,
    appConfig: AppConfig,
    adminFeedback: String?,
    computeStats: (List<UserProfile>, List<PaymentRecord>, List<SupportTicket>) -> AdminDashboardStats,
    onConfirmPayment: (PaymentRecord) -> Unit,
    onRejectPayment: (PaymentRecord, String) -> Unit,
    onUpdateUserSubscription: (String, SubscriptionPlan, SubscriptionStatus) -> Unit,
    onReplyTicket: (String, String, String) -> Unit,
    onSaveAppConfig: (AppConfig) -> Unit,
    onClearFeedback: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    if (!currentProfile.isAdminUser()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Admin Access Required", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Only authorized JT AI administrators may access this panel.")
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onBack) { Text("Return") }
        }
        return
    }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val tickets = (ticketsState as? UiState.Success)?.data.orEmpty()
    val stats = remember(users, payments, tickets) { computeStats(users, payments, tickets) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }
    var replyingTicket by remember { mutableStateOf<SupportTicket?>(null) }
    var rejectingPayment by remember { mutableStateOf<PaymentRecord?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("JT AI Admin Console", style = MaterialTheme.typography.titleLarge)
                    Text("Subscribers, Revenue, Support & Config", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        if (adminFeedback != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(adminFeedback, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClearFeedback) { Text("OK") }
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Overview") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Users (${users.size})") })
            val payLabel = if (stats.pendingConfirmations > 0) "Pay (${stats.pendingConfirmations}!)" else "Pay (${payments.size})"
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(payLabel) })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Tickets (${stats.openTickets})") })
        }

        when (selectedTab) {
            0 -> AdminOverviewAndConfigTab(
                stats = stats,
                appConfig = appConfig,
                onSaveAppConfig = onSaveAppConfig
            )
            1 -> {
                if (usersState is UiState.Loading) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator() }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
                    ) {
                        items(users, key = { it.id }) { u ->
                            val ent = u.evaluateEntitlement()
                            ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(u.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(u.email, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = "${u.educationCategoryEnum().title} • ${ent.effectiveStatus.label} (${ent.plan.label}) • AI Calls: ${u.aiRequestsCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    OutlinedButton(onClick = { editingUser = u }) { Text("Manage") }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                val sortedPayments = remember(payments) {
                    payments.sortedBy {
                        when (it.status) {
                            PaymentStatus.AWAITING_CONFIRMATION.name -> 0
                            PaymentStatus.PENDING.name -> 1
                            else -> 2
                        }
                    }
                }
                val usersById = remember(users) { users.associateBy { it.userId } }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
                ) {
                    items(sortedPayments, key = { "${it.userId}_${it.transactionRef}" }) { p ->
                        val owner = usersById[p.userId]
                        val needsAction = p.status == PaymentStatus.AWAITING_CONFIRMATION.name || p.status == PaymentStatus.PENDING.name
                        ElevatedCard(
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${p.currency} ${p.amount} • ${SubscriptionPlan.from(p.plan).label} • ${PaymentStatus.from(p.status).label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (needsAction) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "User: ${owner?.displayName ?: p.payerName ?: "Learner"} (${p.userEmail ?: owner?.email ?: p.userId})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (!p.payerName.isNullOrBlank()) {
                                    Text("Sender Name: ${p.payerName}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    text = "Gateway: ${p.gateway} • Submitted Ref: ${p.gatewayReference ?: "Not submitted yet"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Order Ref: ${p.transactionRef}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!p.adminNote.isNullOrBlank()) {
                                    Text("Admin Note: ${p.adminNote}", style = MaterialTheme.typography.labelSmall)
                                }
                                if (needsAction) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onConfirmPayment(p) },
                                            modifier = Modifier.weight(1f).testTag("confirm_payment_${p.transactionRef}")
                                        ) { Text("Confirm & Unlock") }
                                        OutlinedButton(
                                            onClick = { rejectingPayment = p },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Reject") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            3 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
                ) {
                    items(tickets, key = { it.id }) { t ->
                        ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${t.subject} [${t.status}]", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${t.userEmail} • ${t.category}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Text(t.description, style = MaterialTheme.typography.bodySmall)
                                if (!t.adminReply.isNullOrBlank()) {
                                    Text("Reply: ${t.adminReply}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                OutlinedButton(onClick = { replyingTicket = t }) { Text("Reply / Update Status") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingUser != null) {
        val target = editingUser!!
        var plan by remember { mutableStateOf(target.planEnum()) }
        var status by remember { mutableStateOf(target.statusEnum()) }
        AlertDialog(
            onDismissRequest = { editingUser = null },
            title = { Text("Manage ${target.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select Plan", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SubscriptionPlan.entries.forEach { p ->
                            FilterChip(selected = plan == p, onClick = { plan = p }, label = { Text(p.label) })
                        }
                    }
                    Text("Select Status", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SubscriptionStatus.entries.forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateUserSubscription(target.id, plan, status)
                    editingUser = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingUser = null }) { Text("Cancel") } }
        )
    }

    if (replyingTicket != null) {
        val t = replyingTicket!!
        var replyText by remember { mutableStateOf(t.adminReply.orEmpty()) }
        var status by remember { mutableStateOf(t.status) }
        AlertDialog(
            onDismissRequest = { replyingTicket = null },
            title = { Text("Ticket: ${t.subject}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("OPEN", "IN_PROGRESS", "RESOLVED").forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s) })
                        }
                    }
                    OutlinedTextField(value = replyText, onValueChange = { replyText = it }, label = { Text("Admin Response") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onReplyTicket(t.id, status, replyText.trim())
                    replyingTicket = null
                }) { Text("Save Reply") }
            },
            dismissButton = { TextButton(onClick = { replyingTicket = null }) { Text("Cancel") } }
        )
    }

    if (rejectingPayment != null) {
        val targetPay = rejectingPayment!!
        var reason by remember { mutableStateOf("Payment transfer not found in ${targetPay.gateway} account.") }
        AlertDialog(
            onDismissRequest = { rejectingPayment = null },
            title = { Text("Reject Payment ${targetPay.transactionRef}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This will mark the payment as Failed and keep the user's AI features locked.")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason shown on receipt") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRejectPayment(targetPay, reason)
                    rejectingPayment = null
                }) { Text("Reject Payment") }
            },
            dismissButton = { TextButton(onClick = { rejectingPayment = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOverviewAndConfigTab(
    stats: AdminDashboardStats,
    appConfig: AppConfig,
    onSaveAppConfig: (AppConfig) -> Unit
) {
    var monthlyNgn by remember(appConfig.monthlyPriceNgn) { mutableStateOf(appConfig.monthlyPriceNgn.toString()) }
    var annualNgn by remember(appConfig.annualPriceNgn) { mutableStateOf(appConfig.annualPriceNgn.toString()) }
    var monthlyUsd by remember(appConfig.monthlyPriceUsd) { mutableStateOf(appConfig.monthlyPriceUsd.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }) }
    var annualUsd by remember(appConfig.annualPriceUsd) { mutableStateOf(appConfig.annualPriceUsd.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }) }
    var opayAcct by remember(appConfig.opayAccount) { mutableStateOf(appConfig.opayAccount) }
    var paypalEmail by remember(appConfig.paypalEmail) { mutableStateOf(appConfig.paypalEmail) }
    var maintenance by remember(appConfig.maintenanceMode) { mutableStateOf(appConfig.maintenanceMode) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
    ) {
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2
            ) {
                AdminStatCard("Pending Payments", "${stats.pendingConfirmations}", Modifier.weight(1f))
                AdminStatCard("Active Paid", "${stats.activeSubscribers}", Modifier.weight(1f))
                AdminStatCard("Total Users", "${stats.totalUsers}", Modifier.weight(1f))
                AdminStatCard("On Free Trial", "${stats.usersOnTrial}", Modifier.weight(1f))
                AdminStatCard("Expired (Read-Only)", "${stats.expiredUsers}", Modifier.weight(1f))
                AdminStatCard("Monthly / Annual", "${stats.monthlySubscribers} / ${stats.annualSubscribers}", Modifier.weight(1f))
                AdminStatCard("NGN Revenue", "₦${stats.totalRevenueNgn.toLong()}", Modifier.weight(1f))
                AdminStatCard("USD Revenue", "$${stats.totalRevenueUsd}", Modifier.weight(1f))
            }
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Platform Pricing & Payment Config", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = monthlyNgn, onValueChange = { monthlyNgn = it.filter(Char::isDigit) }, label = { Text("Monthly Price (NGN)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = annualNgn, onValueChange = { annualNgn = it.filter(Char::isDigit) }, label = { Text("Annual Price (NGN)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = monthlyUsd, onValueChange = { monthlyUsd = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monthly Price (USD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = annualUsd, onValueChange = { annualUsd = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Annual Price (USD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = opayAcct, onValueChange = { opayAcct = it }, label = { Text("OPay Account Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = paypalEmail, onValueChange = { paypalEmail = it }, label = { Text("PayPal Account Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Maintenance Mode", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                    }
                    Button(
                        onClick = {
                            onSaveAppConfig(
                                appConfig.copy(
                                    monthlyPriceNgn = monthlyNgn.toLongOrNull() ?: appConfig.monthlyPriceNgn,
                                    annualPriceNgn = annualNgn.toLongOrNull() ?: appConfig.annualPriceNgn,
                                    monthlyPriceUsd = monthlyUsd.toDoubleOrNull() ?: appConfig.monthlyPriceUsd,
                                    annualPriceUsd = annualUsd.toDoubleOrNull() ?: appConfig.annualPriceUsd,
                                    opayAccount = opayAcct.trim().ifBlank { appConfig.opayAccount },
                                    paypalEmail = paypalEmail.trim().ifBlank { appConfig.paypalEmail },
                                    maintenanceMode = maintenance
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_admin_config_button")
                    ) { Text("Update Platform Config") }
                }
            }
        }
    }
}

@Composable
private fun AdminStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
