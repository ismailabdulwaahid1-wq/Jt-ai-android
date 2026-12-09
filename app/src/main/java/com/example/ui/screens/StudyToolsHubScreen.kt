package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.model.AssetType
import com.example.model.EntitlementState
import com.example.model.StudyAsset
import com.example.model.UserProfile
import com.example.ui.components.AiOutputActionBar
import com.example.ui.components.SubscriptionGateCard

private data class ToolTile(val key: String, val title: String, val subtitle: String, val icon: ImageVector)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyToolsHubScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    assetsState: UiState<List<StudyAsset>>,
    onOpenTool: (String) -> Unit,
    onDeleteAsset: (String) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tools = remember {
        listOf(
            ToolTile("SUMMARY", "AI Summariser", "9 styles: Short, Detailed, Chapter, Exam Revision, Simpler", Icons.Default.Summarize),
            ToolTile("QUIZ", "Exams & Questions", "MCQ, True/False, Gap-fill, Essay, WAEC/NECO/JAMB & Timed Mode", Icons.Default.Quiz),
            ToolTile("FLASHCARDS", "Flashcard Studio", "Flip cards, Spaced Repetition & Auto-generation", Icons.Default.Style),
            ToolTile("LESSON_PLAN", "Lesson Plans", "Teacher & Lecturer structured lesson & marking guide builder", Icons.Default.Book),
            ToolTile("ASSIGNMENT", "Assignment Helper", "Step-by-step outlines, answer check & grammar polish", Icons.Default.Assignment),
            ToolTile("STEM", "Math & Science Solver", "Algebra, Calculus, Geometry, Physics, Chemistry & Biology", Icons.Default.Calculate),
            ToolTile("VISUAL", "AI Visuals & Diagrams", "Anatomy, Physics, Chemistry, Maps & Educational Flowcharts", Icons.Default.Image),
            ToolTile("VIDEO", "Video Centre", "Verified YouTube educational videos & topic search", Icons.Default.PlayCircle),
            ToolTile("AUDIO", "Audio & Voice Studio", "Speech-to-Text transcription & multi-language TTS", Icons.Default.RecordVoiceOver),
            ToolTile("TRANSLATE", "Language Translator", "English, Yoruba, Hausa, Igbo, French, Arabic, Spanish+", Icons.Default.Translate)
        )
    }

    var selectedAssetFilter by remember { mutableStateOf<String?>(null) }
    var inspectedAsset by remember { mutableStateOf<StudyAsset?>(null) }
    val assets = (assetsState as? UiState.Success)?.data.orEmpty()
    val filteredAssets = assets.filter { selectedAssetFilter == null || it.assetType == selectedAssetFilter }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("JT AI Educational Tools", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Every generator adapts to ${profile.educationCategoryEnum().title} (${profile.classOrQualification}).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        if (entitlement.isReadOnlyMode) {
            item {
                SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)
            }
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2
            ) {
                tools.forEach { tool ->
                    ElevatedCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenTool(tool.key) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Icon(tool.icon, contentDescription = tool.title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(tool.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(tool.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Saved Study Library (${assets.size})", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Saved summaries, quizzes, flashcards, lesson plans, and solutions stay readable for free.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = selectedAssetFilter == null, onClick = { selectedAssetFilter = null }, label = { Text("All") })
                AssetType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedAssetFilter == type.name,
                        onClick = { selectedAssetFilter = type.name },
                        label = { Text(type.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        items(filteredAssets, key = { it.id }) { asset ->
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { inspectedAsset = asset },
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AssistChip(onClick = { inspectedAsset = asset }, label = { Text(AssetType.from(asset.assetType).label) })
                            Text(asset.subject, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Text(asset.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (asset.score != null && asset.totalQuestions != null && asset.totalQuestions > 0) {
                            Text("Score: ${asset.score} / ${asset.totalQuestions}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(onClick = { onDeleteAsset(asset.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete saved item")
                    }
                }
            }
        }
    }

    if (inspectedAsset != null) {
        val asset = inspectedAsset!!
        AlertDialog(
            onDismissRequest = { inspectedAsset = null },
            title = { Text(asset.title) },
            text = {
                Column {
                    Text("${AssetType.from(asset.assetType).label} • ${asset.subject}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.height(280.dp)) {
                        item { Text(asset.content, style = MaterialTheme.typography.bodyMedium) }
                    }
                    AiOutputActionBar(title = asset.title, text = asset.content, onFeedback = onFeedback)
                }
            },
            confirmButton = { TextButton(onClick = { inspectedAsset = null }) { Text("Close") } }
        )
    }
}
