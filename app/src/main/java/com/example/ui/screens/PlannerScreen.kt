package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.model.AssetType
import com.example.model.StudyAsset
import com.example.model.StudySession
import com.example.model.UserProfile

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen(
    profile: UserProfile,
    sessionsState: UiState<List<StudySession>>,
    assetsState: UiState<List<StudyAsset>>,
    onAddSession: (String, String, String, String, Long, Boolean, String?) -> Unit,
    onToggleCompleted: (String, Boolean) -> Unit,
    onDeleteSession: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val assets = (assetsState as? UiState.Success)?.data.orEmpty()
    val quizResults = assets.filter {
        it.assetType == AssetType.QUIZ.name && it.totalQuestions != null && it.totalQuestions > 0
    }

    var selectedDayFilter by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }

    val days = listOf("All", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    val filteredSessions = sessions.filter { selectedDayFilter == "All" || it.dayOfWeek == selectedDayFilter }
    val completedCount = sessions.count { it.completed }
    val plannedMinutes = sessions.sumOf { it.durationMinutes }
    val completedMinutes = sessions.filter { it.completed }.sumOf { it.durationMinutes }
    val progressRatio = if (sessions.isEmpty()) 0f else completedCount.toFloat() / sessions.size.toFloat()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_study_session_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Schedule Study Session")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Study Planner & Progress", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Plan weekly study blocks, track completion, and monitor quiz growth.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Weekly Study Goal Progress", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "$completedCount of ${sessions.size} sessions completed ($completedMinutes / $plannedMinutes mins)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        LinearProgressIndicator(
                            progress = { progressRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        )
                        if (!profile.learningGoals.isNullOrBlank()) {
                            Text(
                                text = "Goal: ${profile.learningGoals}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Quiz & Subject Performance Canvas Chart
            if (quizResults.isNotEmpty()) {
                item {
                    QuizPerformanceChartCard(quizResults = quizResults.take(8))
                }
            }

            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    days.forEach { day ->
                        FilterChip(
                            selected = selectedDayFilter == day,
                            onClick = { selectedDayFilter = day },
                            label = { Text(if (day == "All") "All Days" else day.take(3)) }
                        )
                    }
                }
            }

            if (filteredSessions.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("No study sessions planned", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap + to schedule a subject revision block with duration and reminder preference.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredSessions, key = { it.id }) { session ->
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = session.completed,
                                onCheckedChange = { checked -> onToggleCompleted(session.id, checked) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        textDecoration = if (session.completed) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${session.subject} • ${session.dayOfWeek} at ${session.timeLabel} • ${session.durationMinutes} min",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                if (!session.goalNote.isNullOrBlank()) {
                                    Text(
                                        text = session.goalNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (session.reminderEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                contentDescription = if (session.reminderEnabled) "Reminder on" else "Reminder off",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            IconButton(onClick = { onDeleteSession(session.id) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete session")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddStudySessionDialog(
            subjects = profile.subjects.ifEmpty { listOf("General Studies") },
            onDismiss = { showAddDialog = false },
            onSave = { title, subject, day, time, duration, reminder, goal ->
                onAddSession(title, subject, day, time, duration, reminder, goal)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun QuizPerformanceChartCard(quizResults: List<StudyAsset>) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val accentColor = MaterialTheme.colorScheme.secondary

    ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Quiz Performance History", style = MaterialTheme.typography.titleMedium)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val count = quizResults.size.coerceAtLeast(1)
                val gap = size.width * 0.04f
                val barWidth = ((size.width - gap * (count + 1)) / count).coerceAtLeast(14f)

                quizResults.forEachIndexed { idx, item ->
                    val total = (item.totalQuestions ?: 1L).coerceAtLeast(1L).toFloat()
                    val ratio = ((item.score ?: 0L).toFloat() / total).coerceIn(0f, 1f)
                    val x = gap + idx * (barWidth + gap)
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    val filledHeight = size.height * ratio
                    drawRoundRect(
                        color = if (ratio >= 0.7f) accentColor else barColor,
                        topLeft = Offset(x, size.height - filledHeight),
                        size = Size(barWidth, filledHeight),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                quizResults.forEach { item ->
                    val pct = (((item.score ?: 0L) * 100L) / (item.totalQuestions ?: 1L).coerceAtLeast(1L))
                    Text(
                        text = "${item.subject.take(4)} $pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddStudySessionDialog(
    subjects: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long, Boolean, String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(subjects.first()) }
    var day by remember { mutableStateOf("Monday") }
    var time by remember { mutableStateOf("16:00") }
    var duration by remember { mutableStateOf("45") }
    var reminder by remember { mutableStateOf(true) }
    var goal by remember { mutableStateOf("") }

    val weekdays = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Study Session") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Topic / Session Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("session_title_input")
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    weekdays.forEach { d ->
                        FilterChip(selected = day == d, onClick = { day = d }, label = { Text(d.take(3)) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = time,
                        onValueChange = { time = it },
                        label = { Text("Time (e.g. 16:00)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = duration,
                        onValueChange = { duration = it.filter(Char::isDigit) },
                        label = { Text("Minutes") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = goal,
                    onValueChange = { goal = it },
                    label = { Text("Session Goal (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Study Reminder", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = reminder, onCheckedChange = { reminder = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            title.trim(),
                            subject.trim().ifBlank { "General" },
                            day,
                            time.trim().ifBlank { "16:00" },
                            duration.toLongOrNull()?.coerceIn(10L, 480L) ?: 45L,
                            reminder,
                            goal.trim().takeIf { it.isNotBlank() }
                        )
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_session_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
