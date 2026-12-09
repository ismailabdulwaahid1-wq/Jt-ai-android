package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.ThemeMode
import com.example.core.ThemePreferences
import com.example.core.UiState
import com.example.core.attemptAutoSignIn
import com.example.core.authStateFlow
import com.example.core.signOut
import com.example.model.UserProfile
import com.example.ui.components.JtAiBrandHeader
import com.example.ui.components.SubscriptionGateCard
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AiTutorScreen
import com.example.ui.screens.AssignmentToolScreen
import com.example.ui.screens.AudioVoiceStudioScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FlashcardStudioScreen
import com.example.ui.screens.LessonPlanToolScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.ProfileSupportScreen
import com.example.ui.screens.QuizExamToolScreen
import com.example.ui.screens.StemSolverToolScreen
import com.example.ui.screens.StudyToolsHubScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.screens.SummariserToolScreen
import com.example.ui.screens.TranslatorToolScreen
import com.example.ui.screens.VideoCentreToolScreen
import com.example.ui.screens.VisualDiagramToolScreen
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class MainTab(val label: String, val icon: ImageVector, val tag: String) {
    HOME("Home", Icons.Default.Home, "nav_home"),
    TUTOR("AI Tutor", Icons.Default.Chat, "nav_tutor"),
    LIBRARY("Library", Icons.Default.MenuBook, "nav_library"),
    TOOLS("Tools", Icons.Default.AutoAwesome, "nav_tools"),
    PLANNER("Planner", Icons.Default.CalendarMonth, "nav_planner")
}

private sealed interface SubRoute {
    data object None : SubRoute
    data class Tool(val key: String) : SubRoute
    data object Subscription : SubRoute
    data object Settings : SubRoute
    data object Admin : SubRoute
}

@Composable
fun JtAiApp(
    themePreferences: ThemePreferences,
    currentThemeMode: ThemeMode
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    var attemptedAutoSignIn by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!attemptedAutoSignIn && Firebase.auth.currentUser == null) {
            attemptedAutoSignIn = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    val user = currentUser!!
    key(user.uid) {
        val mainViewModel: MainViewModel = viewModel(
            key = user.uid,
            factory = MainViewModel.provideFactory(
                context = context,
                userId = user.uid,
                displayName = user.displayName.orEmpty(),
                email = user.email.orEmpty(),
                photoUrl = user.photoUrl?.toString()
            )
        )
        AuthenticatedJtAiContent(
            userUid = user.uid,
            authDisplayName = user.displayName.orEmpty(),
            authEmail = user.email.orEmpty(),
            viewModel = mainViewModel,
            themePreferences = themePreferences,
            currentThemeMode = currentThemeMode,
            onSignOut = {
                signOut(
                    credentialManager = credentialManager,
                    scope = scope
                )
            }
        )
    }
}

@Composable
private fun AuthenticatedJtAiContent(
    userUid: String,
    authDisplayName: String,
    authEmail: String,
    viewModel: MainViewModel,
    themePreferences: ThemePreferences,
    currentThemeMode: ThemeMode,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val documentsState by viewModel.documentsState.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val tutorStreamState by viewModel.tutorStreamState.collectAsStateWithLifecycle()
    val toolTextState by viewModel.toolTextState.collectAsStateWithLifecycle()
    val docAiState by viewModel.docAiState.collectAsStateWithLifecycle()
    val visualGenState by viewModel.visualGenState.collectAsStateWithLifecycle()
    val quizGenState by viewModel.quizGenState.collectAsStateWithLifecycle()
    val flashcardGenState by viewModel.flashcardGenState.collectAsStateWithLifecycle()
    val videoResults by viewModel.videoResults.collectAsStateWithLifecycle()
    val studyAssetsState by viewModel.studyAssetsState.collectAsStateWithLifecycle()
    val studySessionsState by viewModel.studySessionsState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
    val ticketsState by viewModel.ticketsState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()
    val pendingCheckout by viewModel.pendingCheckout.collectAsStateWithLifecycle()
    val exportedJson by viewModel.exportedJson.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("Loading JT AI Learning Workspace...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Unable to load profile", style = MaterialTheme.typography.titleLarge)
                    Text(pState.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = onSignOut) { Text("Sign Out & Switch Account") }
                }
            }
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    OnboardingScreen(
                        initialName = authDisplayName,
                        initialEmail = authEmail,
                        onComplete = { name, uType, cat, qual, inst, subs, lang, goals, curr ->
                            viewModel.completeOnboarding(name, uType, cat, qual, inst, subs, lang, goals, curr)
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            } else {
                MainWorkspaceShell(
                    userUid = userUid,
                    profile = profile,
                    viewModel = viewModel,
                    documentsState = documentsState,
                    conversationsState = conversationsState,
                    activeConversationId = activeConversationId,
                    activeMessagesState = activeMessagesState,
                    tutorStreamState = tutorStreamState,
                    toolTextState = toolTextState,
                    docAiState = docAiState,
                    visualGenState = visualGenState,
                    quizGenState = quizGenState,
                    flashcardGenState = flashcardGenState,
                    videoResults = videoResults,
                    studyAssetsState = studyAssetsState,
                    studySessionsState = studySessionsState,
                    paymentsState = paymentsState,
                    ticketsState = ticketsState,
                    appConfig = appConfig,
                    pendingCheckout = pendingCheckout,
                    exportedJson = exportedJson,
                    snackbarHostState = snackbarHostState,
                    currentThemeMode = currentThemeMode,
                    onChangeThemeMode = { mode -> scope.launch { themePreferences.setThemeMode(mode) } },
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Composable
private fun MainWorkspaceShell(
    userUid: String,
    profile: UserProfile,
    viewModel: MainViewModel,
    documentsState: UiState<List<com.example.model.LearningDocument>>,
    conversationsState: UiState<List<com.example.model.TutorConversation>>,
    activeConversationId: String?,
    activeMessagesState: UiState<List<com.example.model.TutorMessage>>,
    tutorStreamState: com.example.viewmodel.AiTextState,
    toolTextState: com.example.viewmodel.AiTextState,
    docAiState: com.example.viewmodel.AiTextState,
    visualGenState: com.example.viewmodel.VisualGenState,
    quizGenState: com.example.viewmodel.QuizGenState,
    flashcardGenState: com.example.viewmodel.FlashcardGenState,
    videoResults: UiState<List<com.example.model.VideoResource>>,
    studyAssetsState: UiState<List<com.example.model.StudyAsset>>,
    studySessionsState: UiState<List<com.example.model.StudySession>>,
    paymentsState: UiState<List<com.example.model.PaymentRecord>>,
    ticketsState: UiState<List<com.example.model.SupportTicket>>,
    appConfig: com.example.model.AppConfig,
    pendingCheckout: com.example.model.PaymentRecord?,
    exportedJson: String?,
    snackbarHostState: SnackbarHostState,
    currentThemeMode: ThemeMode,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val entitlement = remember(profile) { profile.evaluateEntitlement() }
    var selectedTab by remember { mutableStateOf(if (entitlement.isReadOnlyMode) MainTab.LIBRARY else MainTab.HOME) }
    var subRoute by remember { mutableStateOf<SubRoute>(SubRoute.None) }

    LaunchedEffect(entitlement.isReadOnlyMode) {
        if (entitlement.isReadOnlyMode) {
            selectedTab = MainTab.LIBRARY
            if (subRoute is SubRoute.Tool) {
                subRoute = SubRoute.None
            }
        }
    }

    val openTool: (String) -> Unit = { key ->
        if (entitlement.isReadOnlyMode) {
            subRoute = SubRoute.Subscription
        } else {
            viewModel.resetToolTextState()
            subRoute = SubRoute.Tool(key)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && subRoute == SubRoute.None) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        MainTab.entries.forEach { tab ->
                            val isLockedTab = entitlement.isReadOnlyMode && tab != MainTab.LIBRARY
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (isLockedTab) Icons.Default.Lock else tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(if (tab == MainTab.LIBRARY && entitlement.isReadOnlyMode) "My Books" else tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && subRoute == SubRoute.None) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        MainTab.entries.forEach { tab ->
                            val isLockedTab = entitlement.isReadOnlyMode && tab != MainTab.LIBRARY
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (isLockedTab) Icons.Default.Lock else tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(if (tab == MainTab.LIBRARY && entitlement.isReadOnlyMode) "My Books" else tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 960.dp).fillMaxSize()) {
                        when (val route = subRoute) {
                            is SubRoute.None -> {
                                when {
                                    selectedTab == MainTab.LIBRARY -> LibraryScreen(
                                        profile = profile,
                                        entitlement = entitlement,
                                        documentsState = documentsState,
                                        docAiState = docAiState,
                                        onImportUri = { uri, subject -> viewModel.importDocumentFromUri(context, uri, subject) },
                                        onAddManualNote = viewModel::addManualNoteDocument,
                                        onSaveAnnotations = viewModel::updateDocumentAnnotations,
                                        onDeleteDocument = viewModel::deleteDocument,
                                        onRunDocumentAi = viewModel::runDocumentAiAction,
                                        onResetDocAi = viewModel::resetDocAiState,
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onNavigateToSettings = { subRoute = SubRoute.Settings },
                                        onNavigateToAdmin = { subRoute = SubRoute.Admin },
                                        onFeedback = viewModel::showBanner
                                    )
                                    entitlement.isReadOnlyMode -> BooksOnlyLockedScreen(
                                        profile = profile,
                                        featureName = selectedTab.label,
                                        onOpenMyBooks = { selectedTab = MainTab.LIBRARY },
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onNavigateToSettings = { subRoute = SubRoute.Settings },
                                        onNavigateToAdmin = { subRoute = SubRoute.Admin }
                                    )
                                    selectedTab == MainTab.HOME -> DashboardScreen(
                                        profile = profile,
                                        entitlement = entitlement,
                                        documentsState = documentsState,
                                        conversationsState = conversationsState,
                                        assetsState = studyAssetsState,
                                        sessionsState = studySessionsState,
                                        onNavigateToTutor = { convId ->
                                            viewModel.selectConversation(convId)
                                            selectedTab = MainTab.TUTOR
                                        },
                                        onNavigateToLibrary = { selectedTab = MainTab.LIBRARY },
                                        onNavigateToTool = openTool,
                                        onNavigateToPlanner = { selectedTab = MainTab.PLANNER },
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onNavigateToSettings = { subRoute = SubRoute.Settings },
                                        onNavigateToAdmin = { subRoute = SubRoute.Admin }
                                    )
                                    selectedTab == MainTab.TUTOR -> AiTutorScreen(
                                        profile = profile,
                                        entitlement = entitlement,
                                        conversationsState = conversationsState,
                                        activeConversationId = activeConversationId,
                                        messagesState = activeMessagesState,
                                        streamState = tutorStreamState,
                                        onSelectConversation = viewModel::selectConversation,
                                        onSendMessage = viewModel::sendTutorMessage,
                                        onSaveMessageAsNote = { type, title, subj, content ->
                                            viewModel.saveCustomStudyAsset(type, title, subj, content)
                                        },
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onFeedback = viewModel::showBanner
                                    )
                                    selectedTab == MainTab.TOOLS -> StudyToolsHubScreen(
                                        profile = profile,
                                        entitlement = entitlement,
                                        assetsState = studyAssetsState,
                                        onOpenTool = openTool,
                                        onDeleteAsset = viewModel::deleteStudyAsset,
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onFeedback = viewModel::showBanner
                                    )
                                    else -> PlannerScreen(
                                        profile = profile,
                                        sessionsState = studySessionsState,
                                        assetsState = studyAssetsState,
                                        onAddSession = viewModel::addStudySession,
                                        onToggleCompleted = viewModel::toggleSessionCompleted,
                                        onDeleteSession = viewModel::deleteSession
                                    )
                                }
                            }

                            is SubRoute.Tool -> {
                                if (entitlement.isReadOnlyMode) {
                                    BackHandler { subRoute = SubRoute.None }
                                    BooksOnlyLockedScreen(
                                        profile = profile,
                                        featureName = "AI Tools",
                                        onOpenMyBooks = {
                                            subRoute = SubRoute.None
                                            selectedTab = MainTab.LIBRARY
                                        },
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onNavigateToSettings = { subRoute = SubRoute.Settings },
                                        onNavigateToAdmin = { subRoute = SubRoute.Admin }
                                    )
                                } else when (route.key) {
                                    "SUMMARY" -> SummariserToolScreen(
                                        profile = profile,
                                        entitlement = entitlement,
                                        documentsState = documentsState,
                                        state = toolTextState,
                                        onRunAi = viewModel::runStreamingAiTool,
                                        onSaveAsset = { type, title, subj, content -> viewModel.saveCustomStudyAsset(type, title, subj, content) },
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onFeedback = viewModel::showBanner,
                                        onBack = { subRoute = SubRoute.None }
                                    )
                                    "LESSON_PLAN" -> LessonPlanToolScreen(
                                        profile = profile,
                                        entitlement = entitlement,
                                        state = toolTextState,
                                        onRunAi = viewModel::runStreamingAiTool,
                                        onSaveAsset = { type, title, subj, content -> viewModel.saveCustomStudyAsset(type, title, subj, content) },
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onFeedback = viewModel::showBanner,
                                        onBack = { subRoute = SubRoute.None }
                                    )
                                    "ASSIGNMENT" -> AssignmentToolScreen(
                                        profile = profile,
                                        entitlement = entitlement,
                                        state = toolTextState,
                                        onRunAi = viewModel::runStreamingAiTool,
                                        onSaveAsset = { type, title, subj, content -> viewModel.saveCustomStudyAsset(type, title, subj, content) },
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onFeedback = viewModel::showBanner,
                                        onBack = { subRoute = SubRoute.None }
                                    )
                                    "STEM" -> StemSolverToolScreen(
                                        profile = profile,
                                        entitlement = entitlement,
                                        state = toolTextState,
                                        onRunAi = viewModel::runStreamingAiTool,
                                        onSaveAsset = { type, title, subj, content -> viewModel.saveCustomStudyAsset(type, title, subj, content) },
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onFeedback = viewModel::showBanner,
                                        onBack = { subRoute = SubRoute.None }
                                    )
                                    "TRANSLATE" -> TranslatorToolScreen(
                                        profile = profile,
                                        entitlement = entitlement,
                                        documentsState = documentsState,
                                        state = toolTextState,
                                        onRunAi = viewModel::runStreamingAiTool,
                                        onSaveAsset = { type, title, subj, content -> viewModel.saveCustomStudyAsset(type, title, subj, content) },
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onFeedback = viewModel::showBanner,
                                        onBack = { subRoute = SubRoute.None }
                                    )
                                    "QUIZ" -> QuizExamToolScreen(
                                        profile = profile,
                                        entitlement = entitlement,
                                        quizState = quizGenState,
                                        onGenerateQuiz = { subj, topic, type, diff, curr, cnt ->
                                            viewModel.generateQuiz(subj, topic, type, diff, curr, cnt)
                                        },
                                        onSaveQuizReport = viewModel::saveQuizReport,
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onBack = { subRoute = SubRoute.None }
                                    )
                                    "FLASHCARDS" -> FlashcardStudioScreen(
                                        profile = profile,
                                        entitlement = entitlement,
                                        flashcardState = flashcardGenState,
                                        onGenerateFlashcards = viewModel::generateFlashcards,
                                        onSaveDeck = { title, subj, cards -> viewModel.saveFlashcardDeck(title, subj, cards) },
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onBack = { subRoute = SubRoute.None }
                                    )
                                    "VISUAL" -> VisualDiagramToolScreen(
                                        entitlement = entitlement,
                                        visualState = visualGenState,
                                        onGenerateVisual = viewModel::generateEducationalVisual,
                                        onNavigateToSubscription = { subRoute = SubRoute.Subscription },
                                        onBack = { subRoute = SubRoute.None }
                                    )
                                    "VIDEO" -> VideoCentreToolScreen(
                                        profile = profile,
                                        videoResults = videoResults,
                                        onSearchVideos = viewModel::searchVideos,
                                        onBack = { subRoute = SubRoute.None }
                                    )
                                    "AUDIO" -> AudioVoiceStudioScreen(
                                        onFeedback = viewModel::showBanner,
                                        onBack = { subRoute = SubRoute.None }
                                    )
                                    else -> {
                                        subRoute = SubRoute.None
                                    }
                                }
                            }

                            is SubRoute.Subscription -> SubscriptionScreen(
                                profile = profile,
                                entitlement = entitlement,
                                appConfig = appConfig,
                                paymentsState = paymentsState,
                                pendingCheckout = pendingCheckout,
                                onInitiateCheckout = viewModel::initiateCheckout,
                                onSubmitForConfirmation = viewModel::submitCheckoutForConfirmation,
                                onMarkCheckoutOutcome = viewModel::cancelPendingCheckout,
                                onCancelSubscription = viewModel::cancelActiveSubscription,
                                onFeedback = viewModel::showBanner,
                                onBack = { subRoute = SubRoute.None }
                            )

                            is SubRoute.Settings -> ProfileSupportScreen(
                                profile = profile,
                                currentThemeMode = currentThemeMode,
                                ticketsState = ticketsState,
                                exportedJson = exportedJson,
                                onChangeThemeMode = onChangeThemeMode,
                                onUpdateProfile = viewModel::updateProfile,
                                onSubmitTicket = viewModel::submitSupportTicket,
                                onExportData = viewModel::exportMyData,
                                onClearExport = viewModel::clearExportedJson,
                                onDeleteAccount = {
                                    viewModel.deleteAccountData { onSignOut() }
                                },
                                onSignOut = onSignOut,
                                onOpenAdmin = { subRoute = SubRoute.Admin },
                                onBack = { subRoute = SubRoute.None }
                            )

                            is SubRoute.Admin -> {
                                val adminViewModel: AdminViewModel = viewModel(
                                    key = "admin_$userUid",
                                    factory = AdminViewModel.provideFactory(context)
                                )
                                val adminUsersState by adminViewModel.usersState.collectAsStateWithLifecycle()
                                val adminPaymentsState by adminViewModel.paymentsState.collectAsStateWithLifecycle()
                                val adminTicketsState by adminViewModel.ticketsState.collectAsStateWithLifecycle()
                                val adminFeedback by adminViewModel.adminFeedback.collectAsStateWithLifecycle()

                                AdminDashboardScreen(
                                    currentProfile = profile,
                                    usersState = adminUsersState,
                                    paymentsState = adminPaymentsState,
                                    ticketsState = adminTicketsState,
                                    appConfig = appConfig,
                                    adminFeedback = adminFeedback,
                                    computeStats = adminViewModel::computeStats,
                                    onConfirmPayment = adminViewModel::confirmPayment,
                                    onRejectPayment = adminViewModel::rejectPayment,
                                    onUpdateUserSubscription = adminViewModel::updateUserSubscription,
                                    onReplyTicket = adminViewModel::replyTicket,
                                    onSaveAppConfig = adminViewModel::saveAppConfig,
                                    onClearFeedback = adminViewModel::clearFeedback,
                                    onBack = { subRoute = SubRoute.None }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BooksOnlyLockedScreen(
    profile: UserProfile,
    featureName: String,
    onOpenMyBooks: () -> Unit,
    onNavigateToSubscription: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAdmin: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            JtAiBrandHeader(modifier = Modifier.weight(1f))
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

        Spacer(modifier = Modifier.height(12.dp))

        SubscriptionGateCard(
            title = "$featureName Locked — Books Read-Only Mode",
            onSubscribeClick = onNavigateToSubscription
        )

        Text(
            text = "After your 7-day free trial ends without a confirmed subscription, you can still open and read your uploaded books in My Books, while all other features remain locked.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedButton(
            onClick = onOpenMyBooks,
            modifier = Modifier.fillMaxWidth().testTag("go_to_my_books_button")
        ) {
            Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Read My Books")
        }
    }
}

