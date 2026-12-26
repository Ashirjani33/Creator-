package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.findActivity
import com.example.auth.signOutUser
import com.example.model.ScheduledPost
import com.example.model.UiState
import com.example.notifications.ReminderScheduler
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.AdvisorChatScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.ElectricCrimson
import com.example.ui.theme.ElectricCrimsonContainer
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.CreatorPilotViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class StudioDest(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    AI("AI Manager", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    STUDIO("Studio", Icons.Rounded.Movie, Icons.Outlined.Movie),
    QUEUE("Queue", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    ACCOUNTS("Accounts", Icons.Rounded.AccountCircle, Icons.Outlined.AccountCircle)
}

@Composable
fun CreatorPilotApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Attempt silent auto sign-in once on startup if unauthenticated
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

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val vm: CreatorPilotViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        CreatorPilotViewModel.create(
                            context = context,
                            currentUserId = user.uid,
                            userDisplayName = user.displayName
                        )
                    }
                }
            )
            AuthenticatedStudioShell(
                viewModel = vm,
                userEmail = user.email,
                onSignOut = {
                    signOutUser(credentialManager, scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(
    viewModel: CreatorPilotViewModel,
    userEmail: String?,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var currentDest by remember { mutableStateOf(StudioDest.HOME) }
    var chatInitialTab by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val workspacesState by viewModel.workspacesState.collectAsStateWithLifecycle()
    val accountsState by viewModel.accountsState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val auditsState by viewModel.auditsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefsState.collectAsStateWithLifecycle()

    val liveStatsState by viewModel.liveStatsState.collectAsStateWithLifecycle()
    val youTubeAuthBusy by viewModel.youTubeAuthBusy.collectAsStateWithLifecycle()
    val youTubeAuthError by viewModel.youTubeAuthError.collectAsStateWithLifecycle()
    val youTubeChannelChoices by viewModel.youTubeChannelChoices.collectAsStateWithLifecycle()
    val chatBusy by viewModel.chatBusy.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val chatAttachedVideo by viewModel.chatAttachedVideo.collectAsStateWithLifecycle()
    val auditBusy by viewModel.auditBusy.collectAsStateWithLifecycle()
    val isMonitoring by viewModel.isMonitoring.collectAsStateWithLifecycle()

    val studioVideo by viewModel.studioVideo.collectAsStateWithLifecycle()
    val scorecardState by viewModel.scorecardState.collectAsStateWithLifecycle()
    val seoPackState by viewModel.seoPackState.collectAsStateWithLifecycle()
    val thumbnailState by viewModel.thumbnailState.collectAsStateWithLifecycle()
    val scriptState by viewModel.scriptState.collectAsStateWithLifecycle()
    val abState by viewModel.abState.collectAsStateWithLifecycle()
    val commentRepliesState by viewModel.commentRepliesState.collectAsStateWithLifecycle()
    val ideasState by viewModel.ideasState.collectAsStateWithLifecycle()
    val digestState by viewModel.digestState.collectAsStateWithLifecycle()

    var connectSocialPlatform by remember { mutableStateOf<String?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val ytAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val act = context.findActivity()
        if (act == null) {
            viewModel.setYouTubeAuthBusy(false)
            viewModel.setYouTubeAuthError("Could not resume YouTube sign-in activity.")
            return@rememberLauncherForActivityResult
        }
        com.example.auth.handleYouTubeAuthorizationResult(
            activity = act,
            resultCode = result.resultCode,
            data = result.data,
            onTokenReady = { token ->
                viewModel.connectYouTubeWithToken(
                    accessToken = token,
                    context = context,
                    onTokenExpired = { expired ->
                        com.example.auth.clearCachedYouTubeToken(act, expired)
                    }
                )
            },
            onCancelled = {
                viewModel.setYouTubeAuthBusy(false)
            },
            onError = { err ->
                viewModel.setYouTubeAuthBusy(false)
                viewModel.setYouTubeAuthError(err)
            }
        )
    }

    val startYouTubeConnect: () -> Unit = {
        val act = context.findActivity()
        if (act == null) {
            viewModel.setYouTubeAuthError("Unable to open YouTube account picker without an Activity.")
        } else {
            viewModel.setYouTubeAuthError(null)
            viewModel.setYouTubeAuthBusy(true)
            com.example.auth.requestYouTubeAuthorization(
                activity = act,
                onTokenReady = { token ->
                    viewModel.connectYouTubeWithToken(
                        accessToken = token,
                        context = context,
                        onTokenExpired = { expired ->
                            com.example.auth.clearCachedYouTubeToken(act, expired)
                        }
                    )
                },
                onResolutionNeeded = { intentSenderRequest ->
                    ytAuthLauncher.launch(intentSenderRequest)
                },
                onError = { err ->
                    viewModel.setYouTubeAuthBusy(false)
                    viewModel.setYouTubeAuthError(err)
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        ReminderScheduler.ensureChannels(context)
        ReminderScheduler.schedulePeriodicMonitor(context, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvent.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = currentDest != StudioDest.HOME) {
        currentDest = StudioDest.HOME
    }

    val profile = (profileState as? UiState.Success)?.data
    val workspaces = (workspacesState as? UiState.Success)?.data.orEmpty()
    val accounts = (accountsState as? UiState.Success)?.data.orEmpty()
    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val audits = (auditsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = SlateSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        StudioDest.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCrimson,
                                    selectedTextColor = ElectricCrimson,
                                    indicatorColor = ElectricCrimsonContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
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
                        containerColor = SlateSurface,
                        modifier = Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        StudioDest.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCrimson,
                                    selectedTextColor = ElectricCrimson,
                                    indicatorColor = ElectricCrimsonContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (profileState is UiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = ElectricCrimson
                        )
                    } else {
                        Crossfade(targetState = currentDest, label = "tab_crossfade") { dest ->
                            when (dest) {
                                StudioDest.HOME -> HomeScreen(
                                    profile = profile,
                                    workspaces = workspaces,
                                    accounts = accounts,
                                    posts = posts,
                                    audits = audits,
                                    isMonitoring = isMonitoring,
                                    youTubeAuthBusy = youTubeAuthBusy,
                                    youTubeAuthError = youTubeAuthError,
                                    liveStatsState = liveStatsState,
                                    hasCustomGeminiKey = localPrefs.geminiApiKey.isNotBlank(),
                                    onConnectYouTube = startYouTubeConnect,
                                    onConnectTikTok = { connectSocialPlatform = "TIKTOK" },
                                    onConnectInstagram = { connectSocialPlatform = "INSTAGRAM" },
                                    onScanNow = { viewModel.runProactiveMonitorScan(context, true) },
                                    onSwitchWorkspace = { viewModel.switchWorkspace(it) },
                                    onNavigateToChat = { openAudit ->
                                        chatInitialTab = if (openAudit) 1 else 0
                                        currentDest = StudioDest.AI
                                    },
                                    onNavigateToStudio = { currentDest = StudioDest.STUDIO },
                                    onNavigateToQueue = { currentDest = StudioDest.QUEUE },
                                    onNavigateToAccounts = { currentDest = StudioDest.ACCOUNTS }
                                )

                                StudioDest.AI -> AdvisorChatScreen(
                                    initialTab = chatInitialTab,
                                    profile = profile,
                                    messages = messages,
                                    audits = audits,
                                    chatBusy = chatBusy,
                                    chatError = chatError,
                                    attachedVideo = chatAttachedVideo,
                                    auditBusy = auditBusy,
                                    onAttachVideo = { uri -> viewModel.attachVideoToChat(context, uri) },
                                    onClearVideo = { viewModel.clearChatVideo() },
                                    onSendMessage = { viewModel.sendChatMessage(it, context) },
                                    onApproveAction = { viewModel.approveChatAction(it, context) },
                                    onCancelAction = { viewModel.cancelChatAction(it) },
                                    onClearChat = { viewModel.clearChatHistory() },
                                    onRunAiAudit = { viewModel.runAiChannelAudit(context) },
                                    onScanLiveMonitor = { viewModel.runProactiveMonitorScan(context, true) },
                                    onApplyAuditFix = { viewModel.applyAuditFix(it) },
                                    onDismissAuditFix = { viewModel.dismissAuditFix(it) },
                                    onShareFromAction = { title, desc, plat, uri ->
                                        viewModel.launchPostShare(
                                            context,
                                            ScheduledPost(
                                                platform = plat,
                                                title = title,
                                                description = desc,
                                                videoUri = uri
                                            )
                                        )
                                    }
                                )

                                StudioDest.STUDIO -> StudioScreen(
                                    studioVideo = studioVideo,
                                    scorecardState = scorecardState,
                                    seoPackState = seoPackState,
                                    thumbnailState = thumbnailState,
                                    scriptState = scriptState,
                                    abState = abState,
                                    commentRepliesState = commentRepliesState,
                                    ideasState = ideasState,
                                    onPickVideo = { viewModel.selectStudioVideo(context, it) },
                                    onAnalyzeVideo = { viewModel.analyzeStudioVideo(it) },
                                    onGenerateSeoPack = { viewModel.generateSeoPack(it) },
                                    onGenerateThumbnail = { viewModel.generateThumbnail(it) },
                                    onGenerateScript = { t, s -> viewModel.generateScript(t, s) },
                                    onCompareAb = { a, b -> viewModel.compareAbTitles(a, b) },
                                    onGenerateReplies = { viewModel.generateCommentReplies(it) },
                                    onLoadIdeas = { viewModel.loadNicheIdeas() },
                                    onScheduleFromPack = { post ->
                                        viewModel.savePost(post, context)
                                        currentDest = StudioDest.QUEUE
                                    }
                                )

                                StudioDest.QUEUE -> ScheduleScreen(
                                    posts = posts,
                                    digestState = digestState,
                                    onSavePost = { viewModel.savePost(it, context) },
                                    onDeletePost = { viewModel.deletePost(it, context) },
                                    onSharePost = { viewModel.launchPostShare(context, it) },
                                    onGenerateDigest = { viewModel.generateWeeklyDigest() }
                                )

                                StudioDest.ACCOUNTS -> AccountsScreen(
                                    profile = profile,
                                    workspaces = workspaces,
                                    accounts = accounts,
                                    localPrefs = localPrefs,
                                    liveStatsState = liveStatsState,
                                    youTubeAuthBusy = youTubeAuthBusy,
                                    youTubeAuthError = youTubeAuthError,
                                    userEmail = userEmail,
                                    onConnectYouTube = startYouTubeConnect,
                                    onConnectTikTok = { connectSocialPlatform = "TIKTOK" },
                                    onConnectInstagram = { connectSocialPlatform = "INSTAGRAM" },
                                    onSaveGeminiApiKey = { viewModel.saveGeminiApiKey(it) },
                                    onUpdateLanguage = { viewModel.updateLanguage(it) },
                                    onUpdateAutonomy = { viewModel.updateAutonomy(it) },
                                    onToggleMonitor = { viewModel.updateMonitorEnabled(it, context) },
                                    onUpdateStudioDetails = { n, ni, w, s, st ->
                                        viewModel.updateStudioDetails(n, ni, w, s, st)
                                    },
                                    onCreateWorkspace = { n, ni, v, p ->
                                        viewModel.createWorkspace(n, ni, v, p)
                                    },
                                    onSwitchWorkspace = { viewModel.switchWorkspace(it) },
                                    onSaveAccount = { viewModel.saveAccount(it) },
                                    onSyncYouTube = { k, h -> viewModel.saveAndSyncYouTube(k, h, context) },
                                    onSaveOAuthUrl = { viewModel.saveOAuthServerUrl(it) },
                                    onSignOut = onSignOut
                                )
                            }
                        }
                    }
                }
            }
        }

        // Multi-Channel YouTube Picker Dialog (when a Google account manages 2+ YouTube channels)
        if (youTubeChannelChoices.isNotEmpty()) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { viewModel.dismissYouTubeChannelPicker() },
                title = { Text("Select Your YouTube Channel") },
                text = {
                    androidx.compose.foundation.layout.Column(
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Multiple YouTube channels found on your Google account. Pick the one to sync:",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        youTubeChannelChoices.forEach { ch ->
                            androidx.compose.material3.Surface(
                                onClick = { viewModel.selectYouTubeChannel(ch, context) },
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                color = com.example.ui.theme.SlateElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                androidx.compose.foundation.layout.Column(modifier = Modifier.padding(12.dp)) {
                                    Text(ch.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${ch.handle} • ${com.example.util.VideoHelper.formatCount(ch.subscribers)} subs • ${ch.videoCount} videos",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { viewModel.dismissYouTubeChannelPicker() }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // TikTok / Instagram Direct Connect Dialog (opens installed app + saves @handle transparently)
        connectSocialPlatform?.let { platform ->
            val existing = accounts.firstOrNull { it.platform == platform }
            var handle by remember(platform) { mutableStateOf(existing?.handle.orEmpty()) }
            var displayName by remember(platform) { mutableStateOf(existing?.displayName.orEmpty()) }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { connectSocialPlatform = null },
                title = { Text("Connect $platform App") },
                text = {
                    androidx.compose.foundation.layout.Column(
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
                    ) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                if (platform == "TIKTOK") {
                                    com.example.util.SocialAppLauncher.openTikTokApp(context, handle)
                                } else {
                                    com.example.util.SocialAppLauncher.openInstagramApp(context, handle)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open $platform App")
                        }
                        androidx.compose.material3.OutlinedTextField(
                            value = handle,
                            onValueChange = { handle = it },
                            label = { Text("$platform @handle") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Display Name (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.example.R.string.social_oauth_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = {
                            viewModel.connectSocialHandle(platform, handle, displayName)
                            connectSocialPlatform = null
                        }
                    ) { Text("Connect") }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { connectSocialPlatform = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
