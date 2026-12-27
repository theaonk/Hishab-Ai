package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.AppLanguage
import com.example.core.NetworkMonitor
import com.example.core.PreferenceStore
import com.example.core.bi
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.data.ai.HishabAiService
import com.example.data.ai.VoiceAssistantHelper
import com.example.data.remote.HishabRepository
import com.example.ui.components.HishabTopBar
import com.example.ui.screens.AiAccountantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessOnboardingScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.HishabAiTheme
import com.example.viewmodel.HishabViewModel
import com.example.viewmodel.ProfileLoadState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

object HishabRoutes {
    const val HOME = "home"
    const val AI = "ai_accountant"
    const val TRANSACTIONS = "transactions"
    const val INVENTORY = "inventory"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val labelBn: String,
    val labelEn: String,
    val icon: ImageVector
)

private val HISHAB_DESTINATIONS = listOf(
    NavDestination(HishabRoutes.HOME, "হোম", "Home", Icons.Rounded.Home),
    NavDestination(HishabRoutes.AI, "AI", "AI", Icons.Rounded.Mic),
    NavDestination(HishabRoutes.TRANSACTIONS, "হিসাব", "Ledger", Icons.Rounded.ReceiptLong),
    NavDestination(HishabRoutes.INVENTORY, "মজুদ", "Stock", Icons.Rounded.Inventory2),
    NavDestination(HishabRoutes.REPORTS, "রিপোর্ট", "Reports", Icons.Rounded.Assessment),
    NavDestination(HishabRoutes.SETTINGS, "সেটিংস", "Settings", Icons.Rounded.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            HishabAiTheme {
                HishabAppRoot()
            }
        }
    }
}

@Composable
private fun HishabAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedHishabShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedHishabShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: HishabViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                HishabViewModel(
                    currentUserId = currentUserId,
                    repository = HishabRepository(app),
                    aiService = HishabAiService(),
                    voiceHelper = VoiceAssistantHelper(app),
                    preferenceStore = PreferenceStore(app),
                    networkMonitor = NetworkMonitor(app)
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val demoMode by viewModel.demoMode.collectAsStateWithLifecycle()
    val autoSpeak by viewModel.autoSpeak.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val activeBusiness by viewModel.activeBusiness.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val parties by viewModel.parties.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val summary by viewModel.financialSummary.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
    val periodBreakdown by viewModel.periodBreakdown.collectAsStateWithLifecycle()
    val pendingMutations by viewModel.pendingMutations.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val aiThinking by viewModel.aiThinking.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val scannerState by viewModel.scannerState.collectAsStateWithLifecycle()
    val yearEndReportText by viewModel.yearEndReportText.collectAsStateWithLifecycle()
    val yearEndReportLoading by viewModel.yearEndReportLoading.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    when (val pState = profileState) {
        is ProfileLoadState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = DeepNavy)
            }
        }

        is ProfileLoadState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(pState.message, color = MaterialTheme.colorScheme.error)
            }
        }

        is ProfileLoadState.Ready -> {
            if (pState.businesses.isEmpty() && !demoMode) {
                BusinessOnboardingScreen(
                    defaultName = userDisplayName,
                    defaultEmail = userEmail,
                    initialLanguage = language,
                    onComplete = { ownerName, phone, email, bizName, cat, addr, cash, lang ->
                        viewModel.completeInitialOnboarding(
                            ownerName, phone, email, bizName, cat, addr, cash, lang
                        )
                    }
                )
            } else {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route ?: HishabRoutes.HOME

                fun navigateTo(route: String) {
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.systemBars,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            HishabTopBar(
                                businessName = activeBusiness?.businessName.orEmpty(),
                                language = language,
                                isOnline = isOnline,
                                pendingCount = pendingMutations.size,
                                hasConflict = pendingMutations.any { it.hasConflict },
                                demoMode = demoMode,
                                onToggleLanguage = {
                                    viewModel.setLanguage(
                                        if (language == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN
                                    )
                                },
                                onSyncClick = { viewModel.manualSyncNow() },
                                onBusinessClick = { navigateTo(HishabRoutes.SETTINGS) }
                            )
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar(containerColor = CrispWhite) {
                                    HISHAB_DESTINATIONS.forEach { dest ->
                                        val selected = currentRoute == dest.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTo(dest.route) },
                                            icon = {
                                                Icon(dest.icon, contentDescription = bi(dest.labelBn, dest.labelEn, language))
                                            },
                                            label = {
                                                Text(
                                                    text = bi(dest.labelBn, dest.labelEn, language),
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Clip
                                                )
                                            },
                                            alwaysShowLabel = true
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
                                .consumeWindowInsets(innerPadding)
                                .imePadding()
                        ) {
                            if (useNavRail) {
                                NavigationRail(containerColor = CrispWhite) {
                                    HISHAB_DESTINATIONS.forEach { dest ->
                                        NavigationRailItem(
                                            selected = currentRoute == dest.route,
                                            onClick = { navigateTo(dest.route) },
                                            icon = {
                                                Icon(dest.icon, contentDescription = bi(dest.labelBn, dest.labelEn, language))
                                            },
                                            label = {
                                                Text(bi(dest.labelBn, dest.labelEn, language), maxLines = 1)
                                            }
                                        )
                                    }
                                }
                            }

                            NavHost(
                                navController = navController,
                                startDestination = HishabRoutes.HOME,
                                modifier = Modifier.weight(1f)
                            ) {
                                composable(HishabRoutes.HOME) {
                                    HomeDashboardScreen(
                                        summary = summary,
                                        selectedPeriod = selectedPeriod,
                                        periodBreakdown = periodBreakdown,
                                        recentTransactions = transactions,
                                        language = language,
                                        onSelectPeriod = { viewModel.selectTimePeriod(it) },
                                        onOpenAiVoice = { navigateTo(HishabRoutes.AI) },
                                        onOpenTransactions = { navigateTo(HishabRoutes.TRANSACTIONS) },
                                        onOpenInventory = { navigateTo(HishabRoutes.INVENTORY) },
                                        onOpenReports = { navigateTo(HishabRoutes.REPORTS) }
                                    )
                                }

                                composable(HishabRoutes.AI) {
                                    AiAccountantScreen(
                                        messages = chatMessages,
                                        aiThinking = aiThinking,
                                        voiceState = voiceState,
                                        autoSpeak = autoSpeak,
                                        language = language,
                                        onToggleAutoSpeak = { viewModel.setAutoSpeak(it) },
                                        onStartListening = { viewModel.startVoiceInput() },
                                        onStopListening = { viewModel.stopVoiceInput() },
                                        onStopSpeaking = { viewModel.stopSpeaking() },
                                        onSpeakMessage = { viewModel.speakText(it) },
                                        onSendText = { viewModel.sendAiMessage(it) },
                                        onAudioFileSelected = { uri -> viewModel.transcribeAndSendAudioUri(context, uri) },
                                        onConfirmPending = { msgId, pending -> viewModel.confirmPendingAiTransaction(msgId, pending) },
                                        onDismissPending = { msgId, pendingId -> viewModel.dismissPendingAiTransaction(msgId, pendingId) }
                                    )
                                }

                                composable(HishabRoutes.TRANSACTIONS) {
                                    TransactionsScreen(
                                        transactions = transactions,
                                        products = products,
                                        parties = parties,
                                        auditLogs = auditLogs,
                                        businessId = activeBusiness?.id.orEmpty(),
                                        language = language,
                                        onAddTransaction = { tx, prod, party -> viewModel.recordTransactionManual(tx, prod, party) },
                                        onUpdateTransaction = { orig, upd -> viewModel.updateTransaction(orig, upd) },
                                        onDeleteTransaction = { tx -> viewModel.deleteTransaction(tx) },
                                        onSaveParty = { party -> viewModel.saveParty(party) }
                                    )
                                }

                                composable(HishabRoutes.INVENTORY) {
                                    InventoryScreen(
                                        products = products,
                                        scannerState = scannerState,
                                        businessId = activeBusiness?.id.orEmpty(),
                                        language = language,
                                        onSaveProduct = { viewModel.saveProduct(it) },
                                        onDeleteProduct = { viewModel.deleteProduct(it) },
                                        onScanCameraBitmap = { viewModel.scanImageBitmap(it) },
                                        onScanUri = { ctx, uri -> viewModel.scanUri(ctx, uri) },
                                        onImportScannedItems = { viewModel.importScannedItems(it) },
                                        onResetScanner = { viewModel.resetScannerState() }
                                    )
                                }

                                composable(HishabRoutes.REPORTS) {
                                    ReportsScreen(
                                        summary = summary,
                                        selectedPeriod = selectedPeriod,
                                        periodBreakdown = periodBreakdown,
                                        aiReportText = yearEndReportText,
                                        aiReportLoading = yearEndReportLoading,
                                        language = language,
                                        onSelectPeriod = { viewModel.selectTimePeriod(it) },
                                        onGenerateAiReport = { viewModel.generateYearEndReport(it) },
                                        onExportPdf = { viewModel.exportAndSharePdf(context) },
                                        onExportCsv = { viewModel.exportAndShareExcelCsv(context) }
                                    )
                                }

                                composable(HishabRoutes.SETTINGS) {
                                    SettingsScreen(
                                        userProfile = pState.profile,
                                        businesses = pState.businesses,
                                        activeBusiness = activeBusiness,
                                        language = language,
                                        autoSpeak = autoSpeak,
                                        demoMode = demoMode,
                                        isOnline = isOnline,
                                        pendingMutations = pendingMutations,
                                        onLanguageChange = { viewModel.setLanguage(it) },
                                        onAutoSpeakChange = { viewModel.setAutoSpeak(it) },
                                        onDemoModeChange = { viewModel.toggleDemoMode(it) },
                                        onSwitchBusiness = { viewModel.switchBusiness(it) },
                                        onCreateBusiness = { n, c, a, p, cash ->
                                            viewModel.createAdditionalBusiness(n, c, a, p, cash)
                                        },
                                        onManualSync = { viewModel.manualSyncNow() },
                                        onResolveKeepLocal = { viewModel.resolveConflictKeepLocal(it) },
                                        onResolveDiscardLocal = { viewModel.resolveConflictDiscardLocal(it) },
                                        onSignOut = {
                                            signOutUser(credentialManager, scope)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
