package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ThemeMode
import com.example.core.UiState
import com.example.model.CurrencyCode
import com.example.model.EducationCategory
import com.example.model.SupportedLanguage
import com.example.model.SupportTicket
import com.example.model.UserProfile
import com.example.model.UserType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSupportScreen(
    profile: UserProfile,
    currentThemeMode: ThemeMode,
    ticketsState: UiState<List<SupportTicket>>,
    exportedJson: String?,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onUpdateProfile: (String, String, String, String, String?, List<String>, String, String?, String) -> Unit,
    onSubmitTicket: (String, String, String) -> Unit,
    onExportData: () -> Unit,
    onClearExport: () -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit,
    onOpenAdmin: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var userType by remember(profile.userType) { mutableStateOf(profile.userTypeEnum()) }
    var category by remember(profile.educationCategory) { mutableStateOf(profile.educationCategoryEnum()) }
    var qualification by remember(profile.classOrQualification) { mutableStateOf(profile.classOrQualification) }
    var institution by remember(profile.institution) { mutableStateOf(profile.institution.orEmpty()) }
    var preferredLang by remember(profile.preferredLanguage) { mutableStateOf(profile.preferredLanguage) }
    var preferredCurrency by remember(profile.preferredCurrency) { mutableStateOf(profile.currencyEnum()) }
    var learningGoals by remember(profile.learningGoals) { mutableStateOf(profile.learningGoals.orEmpty()) }
    val subjects = remember(profile.subjects) { mutableStateListOf<String>().apply { addAll(profile.subjects) } }
    var customSubject by remember { mutableStateOf("") }

    var ticketCategory by remember { mutableStateOf("TECHNICAL") }
    var ticketSubject by remember { mutableStateOf("") }
    var ticketDescription by remember { mutableStateOf("") }

    var activePolicyDialog by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val tickets = (ticketsState as? UiState.Success)?.data.orEmpty()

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
                    Text("Profile, Settings & Support", style = MaterialTheme.typography.titleLarge)
                    Text(profile.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (profile.isAdminUser()) {
                Button(
                    onClick = onOpenAdmin,
                    modifier = Modifier.fillMaxWidth().testTag("open_admin_from_settings_button")
                ) { Text("Open JT AI Admin Dashboard") }
            }

            // Appearance Settings
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Appearance (Light / Dark Mode)", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = currentThemeMode == mode,
                                onClick = { onChangeThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }

            // Learning Profile Editor
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Academic Profile & Preferences", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Text("Account Role", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        UserType.entries.forEach { type ->
                            FilterChip(selected = userType == type, onClick = { userType = type }, label = { Text(type.label) })
                        }
                    }

                    Text("Educational Level", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EducationCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = {
                                    category = cat
                                    qualification = cat.presets.first()
                                },
                                label = { Text(cat.title) }
                            )
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        category.presets.forEach { preset ->
                            FilterChip(selected = qualification == preset, onClick = { qualification = preset }, label = { Text(preset) })
                        }
                    }
                    OutlinedTextField(value = qualification, onValueChange = { qualification = it }, label = { Text("Class / Qualification / Course") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = institution, onValueChange = { institution = it }, label = { Text("School / Institution (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Text("Subjects (${subjects.size})", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        subjects.forEach { sub ->
                            FilterChip(
                                selected = true,
                                onClick = { if (subjects.size > 1) subjects.remove(sub) },
                                label = { Text("$sub ×") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = customSubject, onValueChange = { customSubject = it }, label = { Text("Add Subject") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = {
                            val clean = customSubject.trim()
                            if (clean.isNotEmpty() && !subjects.contains(clean)) {
                                subjects.add(clean)
                                customSubject = ""
                            }
                        }) { Text("Add") }
                    }

                    Text("Preferred Language", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SupportedLanguage.listLabels().forEach { lang ->
                            FilterChip(selected = preferredLang == lang, onClick = { preferredLang = lang }, label = { Text(lang) })
                        }
                    }

                    Text("Billing Currency", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CurrencyCode.entries.forEach { cur ->
                            FilterChip(selected = preferredCurrency == cur, onClick = { preferredCurrency = cur }, label = { Text(cur.displayName) })
                        }
                    }

                    OutlinedTextField(value = learningGoals, onValueChange = { learningGoals = it }, label = { Text("Academic / Exam Goals") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                    Button(
                        onClick = {
                            onUpdateProfile(
                                displayName.trim(),
                                userType.name,
                                category.name,
                                qualification.trim(),
                                institution.trim().takeIf { it.isNotBlank() },
                                subjects.toList(),
                                preferredLang,
                                learningGoals.trim().takeIf { it.isNotBlank() },
                                preferredCurrency.name
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_profile_button")
                    ) { Text("Save Profile Changes") }
                }
            }

            // Customer Support & Help Centre
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Customer Support & Help", style = MaterialTheme.typography.titleMedium)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("TECHNICAL", "BILLING", "BUG_REPORT", "SUGGESTION").forEach { cat ->
                            FilterChip(selected = ticketCategory == cat, onClick = { ticketCategory = cat }, label = { Text(cat) })
                        }
                    }
                    OutlinedTextField(value = ticketSubject, onValueChange = { ticketSubject = it }, label = { Text("Ticket Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ticketDescription, onValueChange = { ticketDescription = it }, label = { Text("Describe your issue or feedback") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (ticketSubject.isNotBlank() && ticketDescription.isNotBlank()) {
                                onSubmitTicket(ticketCategory, ticketSubject.trim(), ticketDescription.trim())
                                ticketSubject = ""
                                ticketDescription = ""
                            }
                        },
                        enabled = ticketSubject.isNotBlank() && ticketDescription.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Submit Support Request") }

                    if (tickets.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Your Tickets (${tickets.size})", style = MaterialTheme.typography.titleSmall)
                        tickets.forEach { t ->
                            Surface(tonalElevation = 1.dp, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${t.subject} [${t.status}]", style = MaterialTheme.typography.labelLarge)
                                    Text(t.description, style = MaterialTheme.typography.bodySmall)
                                    if (!t.adminReply.isNullOrBlank()) {
                                        Text("Support Reply: ${t.adminReply}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legal, Cross-Platform & Data Controls
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Legal, Privacy & Platform Information", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { activePolicyDialog = "FAQ" }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Help, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Help Centre & FAQ")
                    }
                    OutlinedButton(onClick = { activePolicyDialog = "PRIVACY" }, modifier = Modifier.fillMaxWidth()) {
                        Text("Privacy Policy & Data Security")
                    }
                    OutlinedButton(onClick = { activePolicyDialog = "TERMS" }, modifier = Modifier.fillMaxWidth()) {
                        Text("Terms & Subscription Conditions")
                    }
                    OutlinedButton(onClick = { activePolicyDialog = "PLATFORMS" }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cross-Platform & Store Readiness Guide")
                    }
                    OutlinedButton(onClick = onExportData, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export My Personal Data (JSON)")
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete My Account & Learning Data")
                    }
                }
            }
        }
    }

    if (exportedJson != null) {
        AlertDialog(
            onDismissRequest = onClearExport,
            title = { Text("Exported Personal Data") },
            text = {
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    item { Text(exportedJson, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, "JT AI Data Export")
                        putExtra(Intent.EXTRA_TEXT, exportedJson)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Exported Data"))
                }) { Text("Share / Save") }
            },
            dismissButton = { TextButton(onClick = onClearExport) { Text("Close") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account Data?") },
            text = { Text("This permanently deletes your profile, documents, tutor history, study sessions, and saved study assets. Immutable billing records remain retained for financial audit compliance.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Permanently") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    if (activePolicyDialog != null) {
        val (title, body) = when (activePolicyDialog) {
            "FAQ" -> "Help Centre & FAQ" to """
                • How does the 7-Day Free Trial work? Every new learner gets 7 full days of AI Tutor, Summariser, Exam Generator, Flashcards, Math Solver, and Visuals.
                • What happens if my trial expires? Your uploaded books, notes, flashcards, saved quizzes, and highlights remain accessible in Read-Only Mode for free. Only new AI generations pause until you subscribe.
                • How do I adjust AI difficulty? Update your educational level in Profile Settings or tap Simpler / Deeper in AI Tutor.
            """.trimIndent()
            "PRIVACY" -> "Privacy Policy" to """
                • Private Isolation: Your files, conversations, notes, and study plans are isolated under your Firebase UID with zero-trust Firestore rules.
                • No Training on Private Uploads: Your uploaded books and scanned notes are used solely to serve your learning requests.
                • Data Portability & Erasure: You may export all personal records as JSON or permanently delete your account data at any time from Settings.
            """.trimIndent()
            "TERMS" -> "Terms & Subscription Conditions" to """
                • Academic Integrity: JT AI provides step-by-step tutoring, outlines, and document-grounded explanations to support genuine understanding.
                • Billing: Monthly (₦3,000 / $3) and Annual (₦20,000 / $20). Nigeria payments settle via OPay ($OPAY_DISPLAY); international payments via PayPal ($PAYPAL_DISPLAY).
                • Cancellation: Cancelling stops future billing cycles while preserving read-only access to all saved study materials.
            """.trimIndent()
            else -> "Cross-Platform & Store Readiness" to """
                This native Jetpack Compose build runs adaptively on Android phones, tablets, foldables, and Chromebooks.
                To distribute across additional platforms:
                • Google Play Store: Build signed AAB (`./gradlew bundleRelease`), configure Play Console Store Listing & Data Safety.
                • Apple App Store (iPhone / iPad): Export shared domain specs to a Kotlin Multiplatform / SwiftUI iOS client with Xcode & Apple Developer membership.
                • Web & Desktop (PWA): Deploy a companion web frontend (e.g., Compose for Web / React + Web App Manifest) connected to this exact Firebase project and Firestore schema.
                • Live Merchant Settlement: Connect OPay Merchant & PayPal Webhook endpoints on Cloud Functions / server backend to mark payments automatically from webhooks.
            """.trimIndent()
        }
        AlertDialog(
            onDismissRequest = { activePolicyDialog = null },
            title = { Text(title) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { activePolicyDialog = null }) { Text("Close") } }
        )
    }
}

private const val OPAY_DISPLAY = "7036161403"
private const val PAYPAL_DISPLAY = "ismailabdulwaahid1@gmail.com"
