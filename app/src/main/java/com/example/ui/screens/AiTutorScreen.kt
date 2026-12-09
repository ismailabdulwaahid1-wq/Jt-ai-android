package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.DocumentExtractor
import com.example.ai.LevelOverride
import com.example.core.UiState
import com.example.model.AssetType
import com.example.model.EntitlementState
import com.example.model.SupportedLanguage
import com.example.model.TutorConversation
import com.example.model.TutorMessage
import com.example.model.UserProfile
import com.example.ui.components.AiOutputActionBar
import com.example.ui.components.SubscriptionGateCard
import com.example.ui.components.VoiceInputIconButton
import com.example.viewmodel.AiTextState

@Composable
fun AiTutorScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    conversationsState: UiState<List<TutorConversation>>,
    activeConversationId: String?,
    messagesState: UiState<List<TutorMessage>>,
    streamState: AiTextState,
    onSelectConversation: (String?) -> Unit,
    onSendMessage: (String, String, LevelOverride, Bitmap?, String?) -> Unit,
    onSaveMessageAsNote: (AssetType, String, String, String) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var selectedSubject by remember(profile.subjects) {
        mutableStateOf(profile.subjects.firstOrNull() ?: "General")
    }
    var levelOverride by remember { mutableStateOf(LevelOverride.DEFAULT) }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachmentLabel by remember { mutableStateOf<String?>(null) }
    var showHistoryMenu by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = DocumentExtractor.decodeDownscaledBitmap(context, uri, 1280)
            if (bmp != null) {
                attachedBitmap = bmp
                attachmentLabel = "Attached study image"
            } else {
                onFeedback("Unable to load selected image.")
            }
        }
    }

    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val langTag = SupportedLanguage.entries
        .firstOrNull { it.label.equals(profile.preferredLanguage, ignoreCase = true) }?.localeTag ?: "en"

    Column(modifier = modifier.fillMaxSize()) {
        // Top Header & Controls
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AI Personal Tutor", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Adapted to ${profile.educationCategoryEnum().title} (${profile.classOrQualification}) • ${profile.preferredLanguage}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Box {
                        IconButton(onClick = { showHistoryMenu = true }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.History, contentDescription = "Conversation History")
                        }
                        DropdownMenu(expanded = showHistoryMenu, onDismissRequest = { showHistoryMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("+ New Study Conversation") },
                                onClick = {
                                    onSelectConversation(null)
                                    showHistoryMenu = false
                                }
                            )
                            conversations.take(10).forEach { conv ->
                                DropdownMenuItem(
                                    text = { Text("${conv.subject}: ${conv.title.take(32)}") },
                                    onClick = {
                                        onSelectConversation(conv.id)
                                        showHistoryMenu = false
                                    }
                                )
                            }
                        }
                    }
                    FilledTonalIconButton(
                        onClick = { onSelectConversation(null) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "New Chat")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LevelOverride.entries) { mode ->
                        FilterChip(
                            selected = levelOverride == mode,
                            onClick = { levelOverride = mode },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    items(profile.subjects.ifEmpty { listOf("General") }) { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { selectedSubject = subj },
                            label = { Text(subj, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // Chat Message List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && streamState is AiTextState.Idle) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "Ask Anything — Tailored to ${profile.classOrQualification}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap a starter prompt or type/speak your question. You can also attach a photo of a textbook page or handwritten math problem.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            val starters = listOf(
                                "Explain $selectedSubject step by step for my level",
                                "Give me 3 practice questions on $selectedSubject",
                                "Help me understand a difficult concept in $selectedSubject"
                            )
                            starters.forEach { starter ->
                                TextButton(onClick = { inputText = starter }) {
                                    Text("• $starter")
                                }
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role.equals("USER", ignoreCase = true)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Card(
                        modifier = Modifier.widthIn(max = 560.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUser) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            if (msg.attachmentLabel != null) {
                                AssistChip(onClick = {}, label = { Text(msg.attachmentLabel) })
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isUser) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (!isUser) {
                                AiOutputActionBar(
                                    title = "JT AI Tutor ($selectedSubject)",
                                    text = msg.text,
                                    languageTag = langTag,
                                    onSaveToLibrary = {
                                        onSaveMessageAsNote(
                                            AssetType.SUMMARY,
                                            "Tutor Note: $selectedSubject",
                                            selectedSubject,
                                            msg.text
                                        )
                                    },
                                    onFeedback = onFeedback
                                )
                            }
                        }
                    }
                }
            }

            when (streamState) {
                is AiTextState.Loading -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("JT AI is thinking at ${profile.classOrQualification} level...")
                        }
                    }
                }
                is AiTextState.Streaming -> {
                    item {
                        Card(
                            modifier = Modifier.widthIn(max = 560.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Text(
                                text = streamState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                is AiTextState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                        ) {
                            Text(
                                text = streamState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                is AiTextState.SubscriptionLocked -> {
                    item {
                        SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)
                    }
                }
                else -> {}
            }
        }

        // Subscription Locked Notice above composer if expired
        if (entitlement.isReadOnlyMode) {
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Free trial ended — Subscribe to send new AI questions.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onNavigateToSubscription) {
                        Text("Subscribe")
                    }
                }
            }
        }

        // Attached Image Preview
        if (attachedBitmap != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    bitmap = attachedBitmap!!.asImageBitmap(),
                    contentDescription = "Attached study note",
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(attachmentLabel ?: "Image attached", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { attachedBitmap = null; attachmentLabel = null }) {
                    Icon(Icons.Default.Close, contentDescription = "Remove attachment")
                }
            }
        }

        // Bottom Composer
        Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalIconButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = "Attach image")
                }

                VoiceInputIconButton(
                    languageTag = langTag,
                    onResult = { spoken ->
                        inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
                    },
                    onError = onFeedback
                )

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask JT AI...") },
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tutor_message_input")
                )

                FilledTonalIconButton(
                    onClick = {
                        val txt = inputText
                        val bmp = attachedBitmap
                        val lbl = attachmentLabel
                        inputText = ""
                        attachedBitmap = null
                        attachmentLabel = null
                        onSendMessage(txt, selectedSubject, levelOverride, bmp, lbl)
                    },
                    enabled = streamState !is AiTextState.Loading && streamState !is AiTextState.Streaming,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("tutor_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }
}
