package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.model.AssetType
import com.example.model.EntitlementState
import com.example.model.LearningDocument
import com.example.model.StudyAsset
import com.example.model.StudySession
import com.example.model.TutorConversation
import com.example.model.UserProfile
import com.example.ui.components.JtAiBrandHeader
import com.example.ui.components.SubscriptionGateCard
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    documentsState: UiState<List<LearningDocument>>,
    conversationsState: UiState<List<TutorConversation>>,
    assetsState: UiState<List<StudyAsset>>,
    sessionsState: UiState<List<StudySession>>,
    onNavigateToTutor: (String?) -> Unit,
    onNavigateToLibrary: () -> Unit,
    onNavigateToTool: (String) -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToSubscription: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val docs = (documentsState as? UiState.Success)?.data.orEmpty()
    val convs = (conversationsState as? UiState.Success)?.data.orEmpty()
    val assets = (assetsState as? UiState.Success)?.data.orEmpty()
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val quizScores = assets.filter { it.assetType == AssetType.QUIZ.name && it.totalQuestions != null && it.totalQuestions > 0 }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                JtAiBrandHeader(modifier = Modifier.weight(1f))
                Row {
                    if (profile.isAdminUser()) {
                        IconButton(
                            onClick = onNavigateToAdmin,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("admin_dashboard_button")
                        ) {
                            Icon(
                                Icons.Default.AdminPanelSettings,
                                contentDescription = "Admin Dashboard",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                    IconButton(
                        onClick = onNavigateToSubscription,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("subscription_shortcut_button")
                    ) {
                        Icon(Icons.Default.CreditCard, contentDescription = "Subscription & Billing")
                    }
                    IconButton(
                        onClick = onNavigateToSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Profile & Settings")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_jtai_hero),
                        contentDescription = null,
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(22.dp)),
                        contentScale = ContentScale.Crop,
                        alpha = 0.28f
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Welcome back, ${profile.displayName.substringBefore(" ")}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${profile.userTypeEnum().label} • ${profile.educationCategoryEnum().title} (${profile.classOrQualification})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = if (entitlement.hasAiAccess) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable { onNavigateToSubscription() }
                        ) {
                            val badgeText = when {
                                entitlement.isTrial -> "7-Day Free Trial • ${entitlement.daysRemaining} day(s) left (Ends ${entitlement.trialEndDate?.let { dateFmt.format(it) } ?: "--"})"
                                entitlement.hasAiAccess -> "${entitlement.plan.label} Active • ${entitlement.daysRemaining} day(s) left"
                                else -> "Free Trial Ended • Read-Only Library Mode (Tap to Subscribe)"
                            }
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (entitlement.isReadOnlyMode) {
            item {
                SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricMiniCard("Books", "${docs.size}", Icons.Default.MenuBook, Modifier.weight(1f), onNavigateToLibrary)
                MetricMiniCard("Saved Notes", "${assets.size}", Icons.Default.BookmarkStatIcon, Modifier.weight(1f)) {
                    onNavigateToTool("SUMMARY")
                }
                MetricMiniCard("Study Plans", "${sessions.count { !it.completed }}", Icons.Default.CalendarMonth, Modifier.weight(1f), onNavigateToPlanner)
                val avgPct = if (quizScores.isEmpty()) "--" else {
                    val pct = quizScores.map { ((it.score ?: 0L) * 100L / (it.totalQuestions ?: 1L)) }.average().toInt()
                    "$pct%"
                }
                MetricMiniCard("Quiz Avg", avgPct, Icons.Default.Quiz, Modifier.weight(1f)) {
                    onNavigateToTool("QUIZ")
                }
            }
        }

        item {
            Text(
                text = if (profile.userTypeEnum().isEducator) "AI Teaching & Learning Suite" else "AI Learning Studio",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 3
            ) {
                QuickToolCard("AI Tutor", Icons.Default.Chat, Modifier.weight(1f)) { onNavigateToTutor(null) }
                QuickToolCard("Summariser", Icons.Default.Summarize, Modifier.weight(1f)) { onNavigateToTool("SUMMARY") }
                QuickToolCard("Exams & Quiz", Icons.Default.Quiz, Modifier.weight(1f)) { onNavigateToTool("QUIZ") }
                QuickToolCard("Flashcards", Icons.Default.Style, Modifier.weight(1f)) { onNavigateToTool("FLASHCARDS") }
                QuickToolCard("Math & Science", Icons.Default.Calculate, Modifier.weight(1f)) { onNavigateToTool("STEM") }
                QuickToolCard("Assignments", Icons.Default.Assignment, Modifier.weight(1f)) { onNavigateToTool("ASSIGNMENT") }
                QuickToolCard("Lesson Plans", Icons.Default.Book, Modifier.weight(1f)) { onNavigateToTool("LESSON_PLAN") }
                QuickToolCard("AI Diagrams", Icons.Default.Image, Modifier.weight(1f)) { onNavigateToTool("VISUAL") }
                QuickToolCard("Videos", Icons.Default.PlayCircle, Modifier.weight(1f)) { onNavigateToTool("VIDEO") }
                QuickToolCard("Audio & Voice", Icons.Default.RecordVoiceOver, Modifier.weight(1f)) { onNavigateToTool("AUDIO") }
                QuickToolCard("Translate", Icons.Default.Translate, Modifier.weight(1f)) { onNavigateToTool("TRANSLATE") }
            }
        }

        item {
            SectionTitleRow("Recent Books & Documents", "Open Library", onNavigateToLibrary)
            if (docs.isEmpty()) {
                Text(
                    text = "No uploaded books yet. Import PDFs, Word docs, slides, or scanned notes in the Library tab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(docs.take(6), key = { it.id }) { doc ->
                        ElevatedCard(
                            modifier = Modifier
                                .width(200.dp)
                                .clickable { onNavigateToLibrary() },
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                AssistChip(onClick = onNavigateToLibrary, label = { Text(doc.fileType) })
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(doc.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${doc.subject} • ${doc.pageCount} pg(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionTitleRow("Recent AI Tutor Sessions", "New Chat") { onNavigateToTutor(null) }
            if (convs.isEmpty()) {
                Text(
                    text = "Start a personalized tutoring conversation adapted to ${profile.classOrQualification}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    convs.take(3).forEach { conv ->
                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToTutor(conv.id) },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(conv.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(conv.lastMessagePreview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionTitleRow("Upcoming Study Timetable", "Planner", onNavigateToPlanner)
            val upcoming = sessions.filter { !it.completed }.take(3)
            if (upcoming.isEmpty()) {
                Text(
                    text = "No upcoming study sessions scheduled. Plan your weekly study goals in Planner.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    upcoming.forEach { ses ->
                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToPlanner() },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ses.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${ses.dayOfWeek} at ${ses.timeLabel} • ${ses.durationMinutes} min • ${ses.subject}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val Icons.Filled.BookmarkStatIcon: ImageVector
    get() = Icons.Default.AutoAwesome

@Composable
private fun MetricMiniCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QuickToolCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(92.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionTitleRow(title: String, actionLabel: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clickable(onClick = onAction)
                .padding(6.dp)
        )
    }
}
