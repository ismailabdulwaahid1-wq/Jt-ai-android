package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ai.VideoSearchService
import com.example.core.UiState
import com.example.model.EntitlementState
import com.example.model.FlashcardItem
import com.example.model.SupportedLanguage
import com.example.model.UserProfile
import com.example.model.VideoResource
import com.example.ui.components.SubscriptionGateCard
import com.example.ui.components.VoiceInputIconButton
import com.example.ui.components.rememberTtsController
import com.example.viewmodel.FlashcardGenState
import com.example.viewmodel.QuizGenState
import com.example.viewmodel.VisualGenState
import kotlinx.coroutines.delay
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizExamToolScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    quizState: QuizGenState,
    onGenerateQuiz: (String, String, String, String, String, Int) -> Unit,
    onSaveQuizReport: (String, String, Int, Int, String) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onBack: () -> Unit
) {
    val types = listOf("Multiple-Choice", "True or False", "Fill-in-the-Gap", "Short Answer", "Essay", "Oral Practice", "Past-Question Style")
    val difficulties = listOf("Foundation", "Standard", "Challenging")
    val curricula = listOf("WAEC", "NECO", "JAMB / UTME", "NABTEB", "Post-UTME", "University / Polytechnic", "International (IGCSE/SAT)")

    var subject by remember { mutableStateOf(profile.subjects.firstOrNull() ?: "Mathematics") }
    var topic by remember { mutableStateOf("") }
    var questionType by remember { mutableStateOf(types.first()) }
    var difficulty by remember { mutableStateOf(difficulties[1]) }
    var curriculum by remember { mutableStateOf(curricula.first()) }
    var count by remember { mutableIntStateOf(5) }
    var timedMode by remember { mutableStateOf(false) }

    val answers = remember { mutableStateMapOf<Int, String>() }
    var submitted by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(0) }

    LaunchedEffect(quizState, timedMode) {
        if (quizState is QuizGenState.Ready && timedMode && !submitted) {
            secondsLeft = quizState.questions.size * 60
            while (secondsLeft > 0 && !submitted) {
                delay(1000L)
                secondsLeft--
            }
            if (secondsLeft == 0 && !submitted) submitted = true
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar("Question & Exam Generator", "Interactive Quizzes, Timed Exams & Reports", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (entitlement.isReadOnlyMode) SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)

            OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topic (e.g., Photosynthesis, Quadratic Equations)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Text("Question Format", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                types.forEach { t -> FilterChip(selected = questionType == t, onClick = { questionType = t }, label = { Text(t) }) }
            }

            Text("Curriculum / Examination System", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                curricula.forEach { c -> FilterChip(selected = curriculum == c, onClick = { curriculum = c }, label = { Text(c) }) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                difficulties.forEach { d -> FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d) }) }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 10).forEach { n ->
                        FilterChip(selected = count == n, onClick = { count = n }, label = { Text("$n Qs") })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Timed", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(checked = timedMode, onCheckedChange = { timedMode = it })
                }
            }

            Button(
                onClick = {
                    answers.clear()
                    submitted = false
                    onGenerateQuiz(subject, topic, questionType, difficulty, curriculum, count)
                },
                enabled = topic.isNotBlank() && quizState !is QuizGenState.Loading,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Generate Practice Exam") }

            when (quizState) {
                is QuizGenState.Loading -> CircularProgressIndicator()
                is QuizGenState.Error -> Text(quizState.message, color = MaterialTheme.colorScheme.error)
                is QuizGenState.SubscriptionLocked -> SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)
                is QuizGenState.Ready -> {
                    if (timedMode && !submitted) {
                        AssistChip(onClick = {}, label = { Text("Time Left: ${secondsLeft / 60}m ${secondsLeft % 60}s") })
                    }
                    Text(quizState.title, style = MaterialTheme.typography.titleMedium)

                    quizState.questions.forEachIndexed { idx, q ->
                        ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Q${idx + 1}. ${q.question}", style = MaterialTheme.typography.titleSmall)
                                if (q.options.isNotEmpty()) {
                                    q.options.forEach { opt ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = !submitted) { answers[q.id] = opt }
                                        ) {
                                            RadioButton(selected = answers[q.id] == opt, onClick = { if (!submitted) answers[q.id] = opt })
                                            Text(opt, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = answers[q.id].orEmpty(),
                                        onValueChange = { if (!submitted) answers[q.id] = it },
                                        label = { Text("Your answer") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (submitted) {
                                    val userAns = answers[q.id].orEmpty().trim()
                                    val isCorrect = userAns.equals(q.correctAnswer.trim(), ignoreCase = true)
                                    Text(
                                        text = if (q.options.isEmpty()) "Model Answer: ${q.correctAnswer}"
                                        else if (isCorrect) "Correct!" else "Correct Answer: ${q.correctAnswer}",
                                        color = if (isCorrect || q.options.isEmpty()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("Explanation: ${q.explanation}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    if (!submitted) {
                        Button(
                            onClick = {
                                submitted = true
                                val autoGradable = quizState.questions.filter { it.options.isNotEmpty() }
                                val score = autoGradable.count { q ->
                                    answers[q.id].orEmpty().trim().equals(q.correctAnswer.trim(), ignoreCase = true)
                                }
                                val report = quizState.questions.mapIndexed { i, q ->
                                    "Q${i + 1}: ${q.question}\nYour Answer: ${answers[q.id] ?: "--"}\nCorrect: ${q.correctAnswer}\n${q.explanation}"
                                }.joinToString("\n\n")
                                onSaveQuizReport(quizState.title, quizState.subject, score, quizState.questions.size, report)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Submit & Grade Exam") }
                    } else {
                        val score = quizState.questions.count { q ->
                            answers[q.id].orEmpty().trim().equals(q.correctAnswer.trim(), ignoreCase = true)
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Score: $score / ${quizState.questions.size}", style = MaterialTheme.typography.titleMedium)
                                OutlinedButton(onClick = { answers.clear(); submitted = false }) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retake")
                                }
                            }
                        }
                    }
                }
                else -> {}
            }
        }
    }
}

@Composable
fun FlashcardStudioScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    flashcardState: FlashcardGenState,
    onGenerateFlashcards: (String, String, Int) -> Unit,
    onSaveDeck: (String, String, List<FlashcardItem>) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onBack: () -> Unit
) {
    var subject by remember { mutableStateOf(profile.subjects.firstOrNull() ?: "Biology") }
    var topicOrNotes by remember { mutableStateOf("") }
    val cards = remember { mutableStateListOf<FlashcardItem>() }
    var currentIndex by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    var manualFront by remember { mutableStateOf("") }
    var manualBack by remember { mutableStateOf("") }

    LaunchedEffect(flashcardState) {
        if (flashcardState is FlashcardGenState.Ready) {
            cards.clear()
            cards.addAll(flashcardState.cards)
            currentIndex = 0
            flipped = false
        }
    }

    val rotation by animateFloatAsState(targetValue = if (flipped) 180f else 0f, label = "flip")

    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar("Flashcard Studio", "Flip Cards & Spaced Repetition", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (entitlement.isReadOnlyMode) SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)

            OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Category / Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = topicOrNotes, onValueChange = { topicOrNotes = it }, label = { Text("Topic or pasted notes for AI Flashcards") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = { onGenerateFlashcards(subject, topicOrNotes, 8) },
                enabled = topicOrNotes.isNotBlank() && flashcardState !is FlashcardGenState.Loading,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Generate 8 AI Flashcards") }

            if (flashcardState is FlashcardGenState.Loading) CircularProgressIndicator()
            if (flashcardState is FlashcardGenState.Error) Text(flashcardState.message, color = MaterialTheme.colorScheme.error)
            if (flashcardState is FlashcardGenState.SubscriptionLocked) SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)

            // Interactive Flip Card Deck
            if (cards.isNotEmpty()) {
                val safeIdx = currentIndex.coerceIn(0, cards.lastIndex)
                val card = cards[safeIdx]
                Text("Card ${safeIdx + 1} of ${cards.size} • Mastered: ${cards.count { it.mastery >= 2 }}", style = MaterialTheme.typography.labelLarge)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .graphicsLayer {
                            rotationY = rotation
                            cameraDistance = 12f * density
                        }
                        .clickable { flipped = !flipped },
                    colors = CardDefaults.cardColors(
                        containerColor = if (flipped) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                            .graphicsLayer { if (rotation > 90f) rotationY = 180f },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (flipped) "ANSWER (Tap to flip)" else "QUESTION (Tap to reveal)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (flipped) card.back else card.front,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }

                // Spaced-Repetition Controls
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            cards[safeIdx] = card.copy(mastery = 0)
                            flipped = false
                            currentIndex = (safeIdx + 1) % cards.size
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Review Again") }
                    Button(
                        onClick = {
                            cards[safeIdx] = card.copy(mastery = 2)
                            flipped = false
                            currentIndex = (safeIdx + 1) % cards.size
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Mastered") }
                    IconButton(onClick = {
                        cards.removeAt(safeIdx)
                        currentIndex = 0
                        flipped = false
                    }) { Icon(Icons.Default.Delete, contentDescription = "Delete card") }
                }

                OutlinedButton(
                    onClick = { onSaveDeck("$subject Flashcards", subject, cards.toList()) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Deck Progress") }
            }

            // Manual Card Creator (Always Free)
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add Manual Flashcard", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(value = manualFront, onValueChange = { manualFront = it }, label = { Text("Front (Question / Term)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = manualBack, onValueChange = { manualBack = it }, label = { Text("Back (Answer / Definition)") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (manualFront.isNotBlank() && manualBack.isNotBlank()) {
                                cards.add(FlashcardItem(UUID.randomUUID().toString(), manualFront.trim(), manualBack.trim(), subject, 0))
                                manualFront = ""
                                manualBack = ""
                            }
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Card")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualDiagramToolScreen(
    entitlement: EntitlementState,
    visualState: VisualGenState,
    onGenerateVisual: (String, String) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onBack: () -> Unit
) {
    val types = listOf("Human Anatomy Diagram", "Biological Structure", "Chemical Structure", "Physics Diagram", "Mathematical Graph", "Geography Map", "Historical Illustration", "Scientific Process", "Educational Flowchart")
    var selectedType by remember { mutableStateOf(types.first()) }
    var topic by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar("AI Educational Visuals", "Diagrams, Structures & Flowcharts", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (entitlement.isReadOnlyMode) SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                types.forEach { t -> FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t) }) }
            }
            OutlinedTextField(
                value = topic,
                onValueChange = { topic = it },
                label = { Text("Describe the educational topic (e.g., Heart Chambers, Plant Cell, Water Cycle)") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onGenerateVisual(topic, selectedType) },
                enabled = topic.isNotBlank() && visualState !is VisualGenState.Loading,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Generate Educational Diagram") }

            when (visualState) {
                is VisualGenState.Loading -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Synthesizing labeled diagram (may take 30–60s)...")
                    }
                }
                is VisualGenState.Success -> {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(visualState.topic, style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.height(8.dp))
                            Image(
                                bitmap = visualState.bitmap.asImageBitmap(),
                                contentDescription = visualState.topic,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
                is VisualGenState.Error -> Text(visualState.message, color = MaterialTheme.colorScheme.error)
                is VisualGenState.SubscriptionLocked -> SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)
                else -> {}
            }
        }
    }
}

@Composable
fun VideoCentreToolScreen(
    profile: UserProfile,
    videoResults: UiState<List<VideoResource>>,
    onSearchVideos: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var topic by remember { mutableStateOf(profile.subjects.firstOrNull() ?: "Photosynthesis") }
    var embeddedVideo by remember { mutableStateOf<VideoResource?>(null) }

    LaunchedEffect(Unit) {
        onSearchVideos(topic)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar("Educational Video Centre", "Verified YouTube Learning Resources", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Search video topic") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = { onSearchVideos(topic) }) { Text("Find") }
            }

            OutlinedButton(
                onClick = {
                    val url = VideoSearchService.buildYouTubeTopicSearchUrl(topic, profile.classOrQualification)
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Search '$topic' on YouTube")
            }

            when (videoResults) {
                is UiState.Loading -> CircularProgressIndicator()
                is UiState.Error -> Text(videoResults.message, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    if (videoResults.data.isEmpty()) {
                        Text("No verified videos loaded right now. Check internet connectivity or use 'Search on YouTube' above.")
                    } else {
                        videoResults.data.forEach { vid ->
                            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(vid.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${vid.author} • ${vid.source}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { embeddedVideo = vid }) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Watch in App")
                                        }
                                        OutlinedButton(onClick = {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(vid.watchUrl)))
                                        }) { Text("Open YouTube") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (embeddedVideo != null) {
        val vid = embeddedVideo!!
        AlertDialog(
            onDismissRequest = { embeddedVideo = null },
            title = { Text(vid.title) },
            text = {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            webViewClient = WebViewClient()
                            loadUrl(vid.embedUrl)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(230.dp)
                )
            },
            confirmButton = { TextButton(onClick = { embeddedVideo = null }) { Text("Close") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioVoiceStudioScreen(
    onFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    var transcript by remember { mutableStateOf("") }
    var selectedLang by remember { mutableStateOf(SupportedLanguage.ENGLISH) }
    val (isSpeaking, toggleSpeak) = rememberTtsController()

    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar("Audio & Voice Studio", "Speech-to-Text & Multi-Language Read Aloud", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Voice & Playback Language", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SupportedLanguage.entries.forEach { lang ->
                    FilterChip(selected = selectedLang == lang, onClick = { selectedLang = lang }, label = { Text(lang.label) })
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VoiceInputIconButton(
                    languageTag = selectedLang.localeTag,
                    onResult = { spoken -> transcript = if (transcript.isBlank()) spoken else "$transcript\n$spoken" },
                    onError = onFeedback
                )
                Text("Tap microphone to transcribe spoken notes or voice questions into text.", style = MaterialTheme.typography.bodySmall)
            }

            OutlinedTextField(
                value = transcript,
                onValueChange = { transcript = it },
                label = { Text("Transcript / Study text for audio playback") },
                minLines = 6,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { toggleSpeak(transcript, selectedLang.localeTag) },
                enabled = transcript.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(if (isSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isSpeaking) "Stop Spoken Playback" else "Listen with Text-to-Speech")
            }
        }
    }
}
