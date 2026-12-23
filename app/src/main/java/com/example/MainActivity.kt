package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.attemptAutoSignIn
import com.example.core.configureAppCheck
import com.example.core.performSignOut
import com.example.data.AssistantRepository
import com.example.ui.MainViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.PhanHoiAiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

private enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    STUDIO("studio", "Trợ lý AI", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    RULES("rules", "Quy tắc", Icons.Rounded.Bolt, Icons.Outlined.Bolt),
    HISTORY("history", "Lịch sử", Icons.Rounded.History, Icons.Outlined.History),
    SETTINGS("settings", "Cài đặt", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    private val sharedIncomingText = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Initialize Firebase App Check with launch intent before Compose UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        captureSharedText(intent)

        setContent {
            PhanHoiAiTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppRoot(
                        sharedIncomingTextFlow = sharedIncomingText.asStateFlow(),
                        onSharedTextConsumed = { sharedIncomingText.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureSharedText(intent)
    }

    private fun captureSharedText(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
            if (!shared.isNullOrEmpty()) {
                sharedIncomingText.value = shared
            }
        }
    }
}

@Composable
private fun AppRoot(
    sharedIncomingTextFlow: kotlinx.coroutines.flow.StateFlow<String?>,
    onSharedTextConsumed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = signedInUser.uid
        key(uid) {
            val vm: MainViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        MainViewModel(
                            repository = AssistantRepository(context),
                            appContext = context.applicationContext
                        )
                    }
                }
            )
            MainAppShell(
                viewModel = vm,
                userEmail = signedInUser.email.orEmpty(),
                userDisplayName = signedInUser.displayName.orEmpty(),
                sharedIncomingTextFlow = sharedIncomingTextFlow,
                onSharedTextConsumed = onSharedTextConsumed,
                onSignOut = {
                    performSignOut(credentialManager = credentialManager, scope = scope)
                }
            )
        }
    }
}

@Composable
private fun MainAppShell(
    viewModel: MainViewModel,
    userEmail: String,
    userDisplayName: String,
    sharedIncomingTextFlow: kotlinx.coroutines.flow.StateFlow<String?>,
    onSharedTextConsumed: () -> Unit,
    onSignOut: () -> Unit
) {
    var activeTab by rememberSaveable { mutableStateOf(AppTab.STUDIO) }
    val snackbarHostState = remember { SnackbarHostState() }

    val draft by viewModel.studioDraft.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val rulesState by viewModel.rulesState.collectAsStateWithLifecycle()
    val repliesState by viewModel.repliesState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val pendingSharedText by sharedIncomingTextFlow.collectAsStateWithLifecycle()

    LaunchedEffect(pendingSharedText) {
        val incoming = pendingSharedText
        if (!incoming.isNullOrBlank()) {
            viewModel.applySharedText(incoming)
            activeTab = AppTab.STUDIO
            onSharedTextConsumed()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = activeTab != AppTab.STUDIO) {
        activeTab = AppTab.STUDIO
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.route}")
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
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Crossfade(targetState = activeTab, label = "tab_crossfade") { tab ->
                        when (tab) {
                            AppTab.STUDIO -> StudioScreen(
                                draft = draft,
                                aiState = aiState,
                                rulesState = rulesState,
                                settingsState = settingsState,
                                onChannelChange = viewModel::updateChannel,
                                onSenderChange = viewModel::updateSenderName,
                                onIncomingChange = viewModel::updateIncomingMessage,
                                onToneChange = viewModel::updateTone,
                                onClearDraft = viewModel::clearStudioDraft,
                                onGenerateAi = viewModel::generateAiSuggestions,
                                onSaveReply = { text, tone, source, pinned ->
                                    viewModel.saveReplyToHistory(text, tone, source, pinned)
                                },
                                onNavigateToRules = { activeTab = AppTab.RULES }
                            )
                            AppTab.RULES -> RulesScreen(
                                rulesState = rulesState,
                                onToggleRule = viewModel::toggleRuleEnabled,
                                onDeleteRule = viewModel::deleteRule,
                                onSaveRule = viewModel::saveRule
                            )
                            AppTab.HISTORY -> HistoryScreen(
                                repliesState = repliesState,
                                onTogglePin = viewModel::toggleReplyPinned,
                                onDeleteReply = viewModel::deleteReply,
                                onNavigateToStudio = { activeTab = AppTab.STUDIO }
                            )
                            AppTab.SETTINGS -> SettingsScreen(
                                userEmail = userEmail,
                                userDisplayName = userDisplayName,
                                settingsState = settingsState,
                                onSaveSettings = viewModel::saveSettings,
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}
