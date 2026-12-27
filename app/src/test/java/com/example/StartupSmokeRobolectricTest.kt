package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.core.AppLanguage
import com.example.data.ai.VoiceUiState
import com.example.domain.AccountingEngine
import com.example.domain.AccountingTransaction
import com.example.domain.DemoDataGenerator
import com.example.domain.FinancialSummary
import com.example.domain.PeriodFinancialBreakdown
import com.example.domain.TimePeriodFilter
import com.example.domain.TransactionType
import com.example.ui.components.HishabTopBar
import com.example.ui.screens.AiAccountantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessOnboardingScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.HishabAiTheme
import com.example.viewmodel.ScannerState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupSmokeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @org.junit.Before
    fun ensureFirebaseInitialized() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        if (com.google.firebase.FirebaseApp.getApps(ctx).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(ctx)
        }
    }

    @Test
    fun `TimePeriodFilter allPresets contains no nulls regardless of initialization order`() {
        val firstRef = TimePeriodFilter.Monthly
        assertTrue(firstRef is TimePeriodFilter.Monthly)
        val presets = TimePeriodFilter.allPresets
        assertTrue(presets.size == 16)
        assertFalse(presets.any { @Suppress("SENSELESS_COMPARISON") (it == null) })
    }

    @Test
    fun `launch MainActivity without crashing`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
        controller.setup()
        composeRule.waitForIdle()
    }

    @Test
    fun `render AuthScreen without crashing`() {
        composeRule.setContent {
            HishabAiTheme {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `render BusinessOnboardingScreen without crashing`() {
        composeRule.setContent {
            HishabAiTheme {
                BusinessOnboardingScreen(
                    defaultName = "Test Owner",
                    defaultEmail = "owner@example.com",
                    initialLanguage = AppLanguage.BN,
                    onComplete = { _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `render HomeDashboardScreen inside Scaffold across all period filters and empty or malformed state`() {
        val txs = DemoDataGenerator.demoTransactions("u1") + AccountingTransaction(
            id = "",
            userId = "u1",
            businessId = "demo_bismillah_store",
            clientTxId = "bad_zero",
            txType = TransactionType.EXPENSE.name,
            amount = 0.0,
            paidAmount = 10.0
        )
        val biz = DemoDataGenerator.demoBusiness("u1")
        val prods = DemoDataGenerator.demoProducts("u1")
        val parties = DemoDataGenerator.demoParties("u1")
        val summary = AccountingEngine.computeSummary(biz, txs, prods, parties)

        var showEmpty by mutableStateOf(true)
        var period by mutableStateOf<TimePeriodFilter>(TimePeriodFilter.Monthly)

        composeRule.setContent {
            HishabAiTheme {
                Scaffold(
                    contentWindowInsets = WindowInsets.systemBars,
                    topBar = {
                        HishabTopBar(
                            businessName = biz.businessName,
                            language = AppLanguage.BN,
                            isOnline = true,
                            pendingCount = 0,
                            hasConflict = false,
                            demoMode = false,
                            onToggleLanguage = {},
                            onSyncClick = {},
                            onBusinessClick = {}
                        )
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                            .imePadding()
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            HomeDashboardScreen(
                                summary = if (showEmpty) FinancialSummary() else summary,
                                selectedPeriod = period,
                                periodBreakdown = if (showEmpty) PeriodFinancialBreakdown(period = period) else AccountingEngine.computePeriodBreakdown(txs, period),
                                recentTransactions = if (showEmpty) emptyList() else txs,
                                language = AppLanguage.BN,
                                onSelectPeriod = { period = it },
                                onOpenAiVoice = {},
                                onOpenTransactions = {},
                                onOpenInventory = {},
                                onOpenReports = {}
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        showEmpty = false
        for (preset in TimePeriodFilter.allPresets) {
            period = preset
            composeRule.waitForIdle()
        }
    }

    @Test
    fun `render all secondary screens without crashing`() {
        val txs = DemoDataGenerator.demoTransactions("u1")
        val biz = DemoDataGenerator.demoBusiness("u1")
        val prods = DemoDataGenerator.demoProducts("u1")
        val parties = DemoDataGenerator.demoParties("u1")
        val summary = AccountingEngine.computeSummary(biz, txs, prods, parties)
        val breakdown = AccountingEngine.computePeriodBreakdown(txs, TimePeriodFilter.Yearly)
        var tab by mutableIntStateOf(0)

        composeRule.setContent {
            HishabAiTheme {
                when (tab) {
                    0 -> ReportsScreen(
                        summary = summary,
                        selectedPeriod = TimePeriodFilter.Yearly,
                        periodBreakdown = breakdown,
                        aiReportText = null,
                        aiReportLoading = false,
                        language = AppLanguage.BN,
                        onSelectPeriod = {},
                        onGenerateAiReport = {},
                        onExportPdf = {},
                        onExportCsv = {}
                    )
                    1 -> AiAccountantScreen(
                        messages = emptyList(),
                        aiThinking = false,
                        voiceState = VoiceUiState(),
                        autoSpeak = true,
                        language = AppLanguage.BN,
                        onToggleAutoSpeak = {},
                        onStartListening = {},
                        onStopListening = {},
                        onStopSpeaking = {},
                        onSpeakMessage = {},
                        onSendText = {},
                        onAudioFileSelected = {},
                        onConfirmPending = { _, _ -> },
                        onDismissPending = { _, _ -> }
                    )
                    2 -> TransactionsScreen(
                        transactions = txs,
                        products = prods,
                        parties = parties,
                        auditLogs = emptyList(),
                        businessId = biz.id,
                        language = AppLanguage.BN,
                        onAddTransaction = { _, _, _ -> },
                        onUpdateTransaction = { _, _ -> },
                        onDeleteTransaction = {},
                        onSaveParty = {}
                    )
                    3 -> InventoryScreen(
                        products = prods,
                        scannerState = ScannerState.Idle,
                        businessId = biz.id,
                        language = AppLanguage.BN,
                        onSaveProduct = {},
                        onDeleteProduct = {},
                        onScanCameraBitmap = {},
                        onScanUri = { _, _ -> },
                        onImportScannedItems = {},
                        onResetScanner = {}
                    )
                    else -> SettingsScreen(
                        userProfile = null,
                        businesses = listOf(biz),
                        activeBusiness = biz,
                        language = AppLanguage.BN,
                        autoSpeak = true,
                        demoMode = false,
                        isOnline = true,
                        pendingMutations = emptyList(),
                        onLanguageChange = {},
                        onAutoSpeakChange = {},
                        onDemoModeChange = {},
                        onSwitchBusiness = {},
                        onCreateBusiness = { _, _, _, _, _ -> },
                        onManualSync = {},
                        onResolveKeepLocal = {},
                        onResolveDiscardLocal = {},
                        onSignOut = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        for (i in 1..4) {
            tab = i
            composeRule.waitForIdle()
        }
    }
}
