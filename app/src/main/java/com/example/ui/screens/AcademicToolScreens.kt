package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.ai.AiToolContext
import com.example.ai.DocumentExtractor
import com.example.ai.LevelOverride
import com.example.core.UiState
import com.example.model.AssetType
import com.example.model.EntitlementState
import com.example.model.LearningDocument
import com.example.model.SupportedLanguage
import com.example.model.UserProfile
import com.example.ui.components.AiOutputActionBar
import com.example.ui.components.SubscriptionGateCard
import com.example.viewmodel.AiTextState

@Composable
fun ToolTopBar(title: String, subtitle: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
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
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@Composable
fun AiTextResultSection(
    title: String,
    subject: String,
    assetType: AssetType,
    state: AiTextState,
    languageTag: String = "en",
    onSaveAsset: (AssetType, String, String, String) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onFeedback: (String) -> Unit
) {
    when (state) {
        is AiTextState.Idle -> {}
        is AiTextState.Loading -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Generating response...")
            }
        }
        is AiTextState.Streaming -> {
            Card(shape = RoundedCornerShape(16.dp)) {
                Text(state.text, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        is AiTextState.Success -> {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(state.text, style = MaterialTheme.typography.bodyMedium)
                    AiOutputActionBar(
                        title = title,
                        text = state.text,
                        languageTag = languageTag,
                        onSaveToLibrary = { onSaveAsset(assetType, title, subject, state.text) },
                        onFeedback = onFeedback
                    )
                }
            }
        }
        is AiTextState.Error -> {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(state.message, modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        is AiTextState.SubscriptionLocked -> {
            SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SummariserToolScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    documentsState: UiState<List<LearningDocument>>,
    state: AiTextState,
    onRunAi: (AiToolContext, String, AssetType?, String, String, String?, LevelOverride, Bitmap?) -> Unit,
    onSaveAsset: (AssetType, String, String, String) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    val styles = listOf(
        "Very Short Summary", "Detailed Summary", "Chapter-by-Chapter",
        "Bullet Points", "Exam Revision", "Important Definitions",
        "Key Facts & Concepts", "Quick Revision Notes", "Simpler Language"
    )
    var selectedStyle by remember { mutableStateOf(styles.first()) }
    var subject by remember { mutableStateOf(profile.subjects.firstOrNull() ?: "General") }
    var sourceText by remember { mutableStateOf("") }
    val docs = (documentsState as? UiState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar("AI Summariser", "9 study summary formats", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (entitlement.isReadOnlyMode) SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)

            Text("Summary Style", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                styles.forEach { st ->
                    FilterChip(selected = selectedStyle == st, onClick = { selectedStyle = st }, label = { Text(st) })
                }
            }

            if (docs.isNotEmpty()) {
                Text("Or load from your Library:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    docs.take(5).forEach { doc ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                subject = doc.subject
                                sourceText = doc.contentText.take(15000)
                            },
                            label = { Text(doc.title.take(24)) }
                        )
                    }
                }
            }

            OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = sourceText,
                onValueChange = { sourceText = it },
                label = { Text("Paste text, chapter, or topic to summarise") },
                minLines = 5,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val prompt = "Create a $selectedStyle for Subject: $subject.\nSource material/topic:\n$sourceText"
                    val override = if (selectedStyle == "Simpler Language") LevelOverride.SIMPLER else LevelOverride.DEFAULT
                    onRunAi(AiToolContext.SUMMARISER, prompt, AssetType.SUMMARY, "$selectedStyle ($subject)", subject, null, override, null)
                },
                enabled = sourceText.isNotBlank() && state !is AiTextState.Loading && state !is AiTextState.Streaming,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Generate $selectedStyle") }

            AiTextResultSection(
                title = "$selectedStyle - $subject",
                subject = subject,
                assetType = AssetType.SUMMARY,
                state = state,
                onSaveAsset = onSaveAsset,
                onNavigateToSubscription = onNavigateToSubscription,
                onFeedback = onFeedback
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonPlanToolScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    state: AiTextState,
    onRunAi: (AiToolContext, String, AssetType?, String, String, String?, LevelOverride, Bitmap?) -> Unit,
    onSaveAsset: (AssetType, String, String, String) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    var subject by remember { mutableStateOf(profile.subjects.firstOrNull() ?: "Mathematics") }
    var topic by remember { mutableStateOf("") }
    var targetLevel by remember { mutableStateOf("${profile.educationCategoryEnum().title} - ${profile.classOrQualification}") }
    var duration by remember { mutableStateOf("45 minutes") }
    var objectives by remember { mutableStateOf("") }
    var resources by remember { mutableStateOf("Textbook, Whiteboard, Visual Chart") }
    var method by remember { mutableStateOf("Interactive Guided Discovery") }
    val methods = listOf("Interactive Guided Discovery", "Direct Instruction", "Inquiry-Based Lab", "Flipped Classroom", "Group Seminar")

    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar("Lesson Plan Generator", "Teacher & Lecturer Studio", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (entitlement.isReadOnlyMode) SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)

            OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topic") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = targetLevel, onValueChange = { targetLevel = it }, label = { Text("Target Educational Level") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Lesson Duration") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = objectives, onValueChange = { objectives = it }, label = { Text("Learning Objectives") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = resources, onValueChange = { resources = it }, label = { Text("Teaching Resources / Materials") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Text("Teaching Method", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                methods.forEach { m -> FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) }) }
            }

            Button(
                onClick = {
                    val prompt = """
                        Create a professional classroom lesson plan with sections:
                        1. Topic & Subject ($subject - $topic)
                        2. Target Level ($targetLevel) & Duration ($duration)
                        3. Learning Objectives ($objectives)
                        4. Instructional Materials ($resources)
                        5. Introduction / Hook
                        6. Step-by-Step Lesson Development (using $method)
                        7. Classroom Activities & Assessment + Marking Guide
                        8. Conclusion & Homework / Follow-Up Activities
                    """.trimIndent()
                    onRunAi(AiToolContext.LESSON_PLANNER, prompt, AssetType.LESSON_PLAN, "Lesson Plan: $topic", subject, null, LevelOverride.DEFAULT, null)
                },
                enabled = topic.isNotBlank() && state !is AiTextState.Loading && state !is AiTextState.Streaming,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Generate Lesson Plan") }

            AiTextResultSection(
                title = "Lesson Plan: $topic",
                subject = subject,
                assetType = AssetType.LESSON_PLAN,
                state = state,
                onSaveAsset = onSaveAsset,
                onNavigateToSubscription = onNavigateToSubscription,
                onFeedback = onFeedback
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssignmentToolScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    state: AiTextState,
    onRunAi: (AiToolContext, String, AssetType?, String, String, String?, LevelOverride, Bitmap?) -> Unit,
    onSaveAsset: (AssetType, String, String, String) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    val modes = listOf("Explain Instructions", "Break Into Steps", "Create Outline", "Check My Attempt", "Improve Grammar & Clarity", "Worked Example")
    var mode by remember { mutableStateOf(modes.first()) }
    var subject by remember { mutableStateOf(profile.subjects.firstOrNull() ?: "English") }
    var assignmentText by remember { mutableStateOf("") }
    var myAttempt by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar("Assignment Assistant", "Responsible step-by-step guidance", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (entitlement.isReadOnlyMode) SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                modes.forEach { m -> FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) }) }
            }
            OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = assignmentText, onValueChange = { assignmentText = it }, label = { Text("Assignment Prompt / Question") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = myAttempt, onValueChange = { myAttempt = it }, label = { Text("Your Attempt / Draft (Optional)") }, minLines = 3, modifier = Modifier.fillMaxWidth())

            Button(
                onClick = {
                    val prompt = "Help Mode: $mode\nSubject: $subject\nAssignment Question:\n$assignmentText\n" +
                        (if (myAttempt.isNotBlank()) "\nStudent's Attempt:\n$myAttempt" else "")
                    onRunAi(AiToolContext.ASSIGNMENT_ASSISTANT, prompt, AssetType.ASSIGNMENT, "Assignment Guide ($subject)", subject, null, LevelOverride.DEFAULT, null)
                },
                enabled = assignmentText.isNotBlank() && state !is AiTextState.Loading && state !is AiTextState.Streaming,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Guide Me ($mode)") }

            AiTextResultSection(
                title = "Assignment Guide ($subject)",
                subject = subject,
                assetType = AssetType.ASSIGNMENT,
                state = state,
                onSaveAsset = onSaveAsset,
                onNavigateToSubscription = onNavigateToSubscription,
                onFeedback = onFeedback
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StemSolverToolScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    state: AiTextState,
    onRunAi: (AiToolContext, String, AssetType?, String, String, String?, LevelOverride, Bitmap?) -> Unit,
    onSaveAsset: (AssetType, String, String, String) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val disciplines = listOf("Algebra", "Geometry", "Calculus", "Statistics", "Physics", "Chemistry", "Biology")
    var discipline by remember { mutableStateOf(disciplines.first()) }
    var problemText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) attachedBitmap = DocumentExtractor.decodeDownscaledBitmap(context, uri, 1280)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar("Math & Science Solver", "Formulas, units & step-by-step proofs", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (entitlement.isReadOnlyMode) SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                disciplines.forEach { d -> FilterChip(selected = discipline == d, onClick = { discipline = d }, label = { Text(d) }) }
            }
            OutlinedTextField(
                value = problemText,
                onValueChange = { problemText = it },
                label = { Text("Enter equation, word problem, or attach photo") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Attach Problem Photo")
                }
                if (attachedBitmap != null) {
                    Image(bitmap = attachedBitmap!!.asImageBitmap(), contentDescription = "Problem image", modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                    IconButton(onClick = { attachedBitmap = null }) { Icon(Icons.Default.Close, contentDescription = "Remove") }
                }
            }

            Button(
                onClick = {
                    val prompt = "Solve this $discipline problem step-by-step. State formulas, show substitutions, preserve SI units, and explain the method:\n${problemText.ifBlank { "Solve the problem shown in the attached image." }}"
                    onRunAi(AiToolContext.MATH_SCIENCE_SOLVER, prompt, AssetType.STEM_SOLUTION, "$discipline Solution", discipline, null, LevelOverride.DEFAULT, attachedBitmap)
                },
                enabled = (problemText.isNotBlank() || attachedBitmap != null) && state !is AiTextState.Loading && state !is AiTextState.Streaming,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Solve Step-by-Step") }

            AiTextResultSection(
                title = "$discipline Solution",
                subject = discipline,
                assetType = AssetType.STEM_SOLUTION,
                state = state,
                onSaveAsset = onSaveAsset,
                onNavigateToSubscription = onNavigateToSubscription,
                onFeedback = onFeedback
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TranslatorToolScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    documentsState: UiState<List<LearningDocument>>,
    state: AiTextState,
    onRunAi: (AiToolContext, String, AssetType?, String, String, String?, LevelOverride, Bitmap?) -> Unit,
    onSaveAsset: (AssetType, String, String, String) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    var targetLanguage by remember { mutableStateOf(SupportedLanguage.YORUBA) }
    var sourceText by remember { mutableStateOf("") }
    val docs = (documentsState as? UiState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar("Language Translator", "Nigerian & International Languages", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (entitlement.isReadOnlyMode) SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)

            Text("Translate To:", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SupportedLanguage.entries.forEach { lang ->
                    FilterChip(selected = targetLanguage == lang, onClick = { targetLanguage = lang }, label = { Text(lang.label) })
                }
            }
            if (docs.isNotEmpty()) {
                Text("Load excerpt from Library:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    docs.take(4).forEach { doc ->
                        FilterChip(selected = false, onClick = { sourceText = doc.contentText.take(4000) }, label = { Text(doc.title.take(22)) })
                    }
                }
            }
            OutlinedTextField(
                value = sourceText,
                onValueChange = { sourceText = it },
                label = { Text("Text or study material to translate") },
                minLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val prompt = "Translate the following educational text accurately into ${targetLanguage.label}, preserving key terms and clarity:\n\n$sourceText"
                    onRunAi(AiToolContext.TRANSLATOR, prompt, AssetType.TRANSLATION, "Translation (${targetLanguage.label})", targetLanguage.label, targetLanguage.label, LevelOverride.DEFAULT, null)
                },
                enabled = sourceText.isNotBlank() && state !is AiTextState.Loading && state !is AiTextState.Streaming,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Translate to ${targetLanguage.label}") }

            AiTextResultSection(
                title = "Translation (${targetLanguage.label})",
                subject = targetLanguage.label,
                assetType = AssetType.TRANSLATION,
                state = state,
                languageTag = targetLanguage.localeTag,
                onSaveAsset = onSaveAsset,
                onNavigateToSubscription = onNavigateToSubscription,
                onFeedback = onFeedback
            )
        }
    }
}
