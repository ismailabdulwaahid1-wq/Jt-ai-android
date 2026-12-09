package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.model.EntitlementState
import com.example.model.LearningDocument
import com.example.model.UserProfile
import com.example.ui.components.AiOutputActionBar
import com.example.ui.components.EmptyLibraryIllustrationCard
import com.example.ui.components.SubscriptionGateCard
import com.example.viewmodel.AiTextState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    profile: UserProfile,
    entitlement: EntitlementState,
    documentsState: UiState<List<LearningDocument>>,
    docAiState: AiTextState,
    onImportUri: (Uri, String) -> Unit,
    onAddManualNote: (String, String, String) -> Unit,
    onSaveAnnotations: (LearningDocument, List<Long>, List<String>, String) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onRunDocumentAi: (LearningDocument, String, Boolean) -> Unit,
    onResetDocAi: () -> Unit,
    onNavigateToSubscription: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAdmin: () -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var importSubject by remember(profile.subjects) { mutableStateOf(profile.subjects.firstOrNull() ?: "General") }
    var selectedDocId by remember { mutableStateOf<String?>(null) }
    var showNewNoteDialog by remember { mutableStateOf(false) }

    val docs = (documentsState as? UiState.Success)?.data.orEmpty()
    val activeDoc = docs.firstOrNull { it.id == selectedDocId }

    val docPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportUri(uri, importSubject)
        }
    }

    val scanPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportUri(uri, importSubject)
        }
    }

    if (activeDoc != null) {
        DocumentReaderView(
            doc = activeDoc,
            entitlement = entitlement,
            docAiState = docAiState,
            onBack = {
                onResetDocAi()
                selectedDocId = null
            },
            onSaveAnnotations = { bms, hls, notes -> onSaveAnnotations(activeDoc, bms, hls, notes) },
            onRunDocumentAi = { prompt, saveSummary -> onRunDocumentAi(activeDoc, prompt, saveSummary) },
            onNavigateToSubscription = onNavigateToSubscription,
            onFeedback = onFeedback,
            modifier = modifier
        )
        return
    }

    val filtered = docs.filter {
        searchQuery.isBlank() ||
            it.title.contains(searchQuery, ignoreCase = true) ||
            it.subject.contains(searchQuery, ignoreCase = true) ||
            it.contentText.contains(searchQuery, ignoreCase = true)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (entitlement.isReadOnlyMode) "My Books (Read-Only)" else "Book & Document Learning Centre",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = if (entitlement.isReadOnlyMode) {
                            "Free trial ended. You can read your uploaded books below. Subscribe to unlock AI tools & uploads."
                        } else {
                            "Upload PDFs, Word docs, PowerPoint slides, text files, or scanned notes."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    if (profile.isAdminUser()) {
                        IconButton(onClick = onNavigateToAdmin, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = "Admin Console", tint = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                    IconButton(onClick = onNavigateToSubscription, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.CreditCard, contentDescription = "Subscription & Billing")
                    }
                    IconButton(onClick = onNavigateToSettings, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Settings, contentDescription = "Profile & Settings")
                    }
                }
            }
        }

        if (entitlement.isReadOnlyMode) {
            item {
                SubscriptionGateCard(
                    title = "Books Read-Only Mode",
                    onSubscribeClick = onNavigateToSubscription
                )
            }
        } else {
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Import Learning Material", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = importSubject,
                            onValueChange = { importSubject = it },
                            label = { Text("Subject / Course Tag") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    docPicker.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                            "text/plain",
                                            "text/*"
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("upload_document_button")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PDF / Word / Slides / TXT")
                            }
                            FilledTonalButton(
                                onClick = {
                                    scanPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("upload_scanned_note_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scanned Notes")
                            }
                            OutlinedButton(
                                onClick = { showNewNoteDialog = true },
                                modifier = Modifier.testTag("write_note_button")
                            ) {
                                Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Write Note")
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search your books & topics") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        when (documentsState) {
            is UiState.Loading -> {
                item { CircularProgressIndicator() }
            }
            is UiState.Error -> {
                item { Text(documentsState.message, color = MaterialTheme.colorScheme.error) }
            }
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    item {
                        EmptyLibraryIllustrationCard(
                            title = if (docs.isEmpty()) "No Books in Library" else "No Matching Books",
                            subtitle = if (entitlement.isReadOnlyMode) {
                                "Subscribe to JT AI to upload new books, write notes, and use all AI tools."
                            } else {
                                "Import a PDF textbook, Word handout, PowerPoint deck, or write study notes to read, highlight, bookmark, and analyze with JT AI."
                            }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { doc ->
                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDocId = doc.id },
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        AssistChip(onClick = { selectedDocId = doc.id }, label = { Text(doc.fileType) })
                                        Text(doc.subject, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(doc.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${doc.pageCount} page(s) • ${doc.bookmarks.size} bookmark(s) • ${doc.highlights.size} highlight(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!entitlement.isReadOnlyMode) {
                                    IconButton(onClick = { onDeleteDocument(doc.id) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete document")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewNoteDialog) {
        var noteTitle by remember { mutableStateOf("") }
        var noteSubject by remember { mutableStateOf(importSubject) }
        var noteBody by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewNoteDialog = false },
            title = { Text("Create Study Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = noteTitle, onValueChange = { noteTitle = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = noteSubject, onValueChange = { noteSubject = it }, label = { Text("Subject") }, singleLine = true)
                    OutlinedTextField(
                        value = noteBody,
                        onValueChange = { noteBody = it },
                        label = { Text("Content") },
                        minLines = 4,
                        maxLines = 8
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (noteTitle.isNotBlank() && noteBody.isNotBlank()) {
                        onAddManualNote(noteTitle, noteSubject, noteBody)
                        showNewNoteDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNewNoteDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentReaderView(
    doc: LearningDocument,
    entitlement: EntitlementState,
    docAiState: AiTextState,
    onBack: () -> Unit,
    onSaveAnnotations: (List<Long>, List<String>, String) -> Unit,
    onRunDocumentAi: (String, Boolean) -> Unit,
    onNavigateToSubscription: () -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pages = remember(doc.id, doc.contentText) { doc.pages() }
    var currentPageIdx by remember(doc.id) { mutableIntStateOf(0) }
    var searchInDoc by remember { mutableStateOf("") }
    var personalNotes by remember(doc.id, doc.personalNotes) { mutableStateOf(doc.personalNotes) }
    var highlightInput by remember { mutableStateOf("") }
    var docQuestion by remember { mutableStateOf("") }

    val pageNumber = (currentPageIdx + 1).toLong()
    val isBookmarked = pageNumber in doc.bookmarks

    Column(modifier = modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to library")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(doc.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${doc.subject} • Page $pageNumber of ${pages.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
                if (!entitlement.isReadOnlyMode) {
                    IconButton(
                        onClick = {
                            val updated = if (isBookmarked) doc.bookmarks - pageNumber else doc.bookmarks + pageNumber
                            onSaveAnnotations(updated, doc.highlights, personalNotes)
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Bookmark page",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                        )
                    }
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
            OutlinedTextField(
                value = searchInDoc,
                onValueChange = { searchInDoc = it },
                label = { Text("Search topic or word in this book") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (searchInDoc.isNotBlank()) {
                val matchingPages = pages.mapIndexedNotNull { idx, txt ->
                    if (txt.contains(searchInDoc, ignoreCase = true)) idx + 1 else null
                }
                Text(
                    text = if (matchingPages.isEmpty()) "No matches for '$searchInDoc'." else "Found on page(s): ${matchingPages.joinToString(", ")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Book Page Content
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = pages.getOrElse(currentPageIdx) { "" },
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (currentPageIdx > 0) currentPageIdx-- },
                            enabled = currentPageIdx > 0
                        ) {
                            Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = null)
                            Text("Prev")
                        }
                        Text("Page $pageNumber / ${pages.size}", style = MaterialTheme.typography.labelMedium)
                        OutlinedButton(
                            onClick = { if (currentPageIdx < pages.lastIndex) currentPageIdx++ },
                            enabled = currentPageIdx < pages.lastIndex
                        ) {
                            Text("Next")
                            Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = null)
                        }
                    }
                }
            }

            // Highlights & Saved Personal Notes (Editable with active plan; Read-Only after expiry)
            if (doc.highlights.isNotEmpty() || doc.personalNotes.isNotBlank() || !entitlement.isReadOnlyMode) {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (entitlement.isReadOnlyMode) "Saved Highlights & Notes (Read-Only)" else "Highlights & Personal Notes",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (!entitlement.isReadOnlyMode) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = highlightInput,
                                    onValueChange = { highlightInput = it },
                                    label = { Text("Save important passage / highlight") },
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    if (highlightInput.isNotBlank()) {
                                        onSaveAnnotations(doc.bookmarks, doc.highlights + highlightInput.trim(), personalNotes)
                                        highlightInput = ""
                                    }
                                }) { Text("Pin") }
                            }
                        }
                        doc.highlights.forEach { hl ->
                            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(10.dp)) {
                                Text("“$hl”", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                            }
                        }
                        if (entitlement.isReadOnlyMode) {
                            if (doc.personalNotes.isNotBlank()) {
                                Text(doc.personalNotes, style = MaterialTheme.typography.bodyMedium)
                            }
                        } else {
                            OutlinedTextField(
                                value = personalNotes,
                                onValueChange = { personalNotes = it },
                                label = { Text("My Personal Study Notes") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(onClick = { onSaveAnnotations(doc.bookmarks, doc.highlights, personalNotes) }) {
                                Text("Save Notes & Bookmarks")
                            }
                        }
                    }
                }
            }

            // AI Document Learning Centre Tools (Gated if expired)
            Text("AI Document Analysis", style = MaterialTheme.typography.titleMedium)
            if (entitlement.isReadOnlyMode) {
                SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = false, onClick = {
                        onRunDocumentAi("Provide a structured chapter-by-chapter summary of this material.", true)
                    }, label = { Text("Summarize") })
                    FilterChip(selected = false, onClick = {
                        onRunDocumentAi("Extract the most important definitions, terms, and key points from this material.", false)
                    }, label = { Text("Key Definitions") })
                    FilterChip(selected = false, onClick = {
                        onRunDocumentAi("Create concise revision notes and 5 practice questions with answers based ONLY on this document.", false)
                    }, label = { Text("Revision & Questions") })
                    FilterChip(selected = false, onClick = {
                        onRunDocumentAi("Generate 8 study flashcards (Question and Answer pairs) from this material.", false)
                    }, label = { Text("Flashcard Pairs") })
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = docQuestion,
                        onValueChange = { docQuestion = it },
                        label = { Text("Ask a question about this book") },
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        if (docQuestion.isNotBlank()) {
                            onRunDocumentAi(docQuestion, false)
                            docQuestion = ""
                        }
                    }) { Text("Ask") }
                }

                when (docAiState) {
                    is AiTextState.Loading -> CircularProgressIndicator()
                    is AiTextState.Streaming -> Card { Text(docAiState.text, modifier = Modifier.padding(14.dp)) }
                    is AiTextState.Success -> {
                        Card {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(docAiState.text)
                                AiOutputActionBar(
                                    title = doc.title,
                                    text = docAiState.text,
                                    onFeedback = onFeedback
                                )
                            }
                        }
                    }
                    is AiTextState.Error -> Text(docAiState.message, color = MaterialTheme.colorScheme.error)
                    is AiTextState.SubscriptionLocked -> SubscriptionGateCard(onSubscribeClick = onNavigateToSubscription)
                    else -> {}
                }
            }
        }
    }
}
