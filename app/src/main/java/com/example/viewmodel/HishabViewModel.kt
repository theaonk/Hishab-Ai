package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.NetworkMonitor
import com.example.core.PreferenceStore
import com.example.core.bi
import com.example.core.formatTaka
import com.example.data.ai.AiToolExecutionContext
import com.example.data.ai.HishabAiService
import com.example.data.ai.PendingAiTransaction
import com.example.data.ai.ScannedInventoryItem
import com.example.data.ai.VoiceAssistantHelper
import com.example.data.ai.VoiceUiState
import com.example.data.export.ReportExporter
import com.example.data.local.PendingMutationEntity
import com.example.data.remote.HishabRepository
import com.example.domain.AccountingEngine
import com.example.domain.AccountingTransaction
import com.example.domain.AuditLog
import com.example.domain.BusinessProfile
import com.example.domain.DemoDataGenerator
import com.example.domain.FinancialSummary
import com.example.domain.Party
import com.example.domain.PeriodFinancialBreakdown
import com.example.domain.Product
import com.example.domain.TimePeriodFilter
import com.example.domain.UserProfile
import com.google.firebase.ai.type.Content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

private const val TAG = "HishabViewModel"

sealed interface ProfileLoadState {
    data object Loading : ProfileLoadState
    data class Ready(val profile: UserProfile?, val businesses: List<BusinessProfile>) : ProfileLoadState
    data class Error(val message: String) : ProfileLoadState
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val recordedTransactions: List<AccountingTransaction> = emptyList(),
    val pendingConfirmations: List<PendingAiTransaction> = emptyList(),
    val isError: Boolean = false
)

sealed interface ScannerState {
    data object Idle : ScannerState
    data object Scanning : ScannerState
    data class Extracted(val items: List<ScannedInventoryItem>, val previewBitmap: Bitmap? = null) : ScannerState
    data class Error(val message: String) : ScannerState
}

@OptIn(ExperimentalCoroutinesApi::class)
class HishabViewModel(
    private val currentUserId: String,
    private val repository: HishabRepository,
    private val aiService: HishabAiService,
    private val voiceHelper: VoiceAssistantHelper,
    private val preferenceStore: PreferenceStore,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    val language: StateFlow<AppLanguage> = preferenceStore.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppLanguage.BN)

    val demoMode: StateFlow<Boolean> = preferenceStore.demoModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val autoSpeak: StateFlow<Boolean> = preferenceStore.autoSpeakFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val voiceState: StateFlow<VoiceUiState> = voiceHelper.state

    val pendingMutations: StateFlow<List<PendingMutationEntity>> =
        repository.observePendingMutations(currentUserId)
            .catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Failed observing pending mutations", err)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profileState: StateFlow<ProfileLoadState> = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeBusinesses(currentUserId)
    ) { profile, businesses ->
        ProfileLoadState.Ready(profile, businesses) as ProfileLoadState
    }.catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.e(TAG, "Profile stream error", root)
        emit(ProfileLoadState.Error(root.localizedMessage ?: "Failed to load business profile"))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileLoadState.Loading)

    val activeBusiness: StateFlow<BusinessProfile?> = combine(
        profileState,
        preferenceStore.activeBusinessIdFlow,
        demoMode
    ) { state, prefBizId, isDemo ->
        if (isDemo) {
            DemoDataGenerator.demoBusiness(currentUserId)
        } else if (state is ProfileLoadState.Ready) {
            val targetId = prefBizId ?: state.profile?.activeBusinessId
            state.businesses.firstOrNull { it.id == targetId } ?: state.businesses.firstOrNull()
        } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val liveBusinessId: StateFlow<String?> = combine(
        profileState,
        preferenceStore.activeBusinessIdFlow
    ) { state, prefBizId ->
        if (state is ProfileLoadState.Ready) {
            val targetId = prefBizId ?: state.profile?.activeBusinessId
            state.businesses.firstOrNull { it.id == targetId }?.id ?: state.businesses.firstOrNull()?.id
        } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val products: StateFlow<List<Product>> = combine(liveBusinessId, demoMode) { bizId, isDemo ->
        bizId to isDemo
    }.flatMapLatest { (bizId, isDemo) ->
        if (isDemo) flowOf(DemoDataGenerator.demoProducts(currentUserId))
        else if (bizId.isNullOrBlank()) flowOf(emptyList())
        else repository.observeProducts(currentUserId, bizId)
            .catch { err ->
                unwrapFlowError("products", err)
                emit(emptyList())
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val parties: StateFlow<List<Party>> = combine(liveBusinessId, demoMode) { bizId, isDemo ->
        bizId to isDemo
    }.flatMapLatest { (bizId, isDemo) ->
        if (isDemo) flowOf(DemoDataGenerator.demoParties(currentUserId))
        else if (bizId.isNullOrBlank()) flowOf(emptyList())
        else repository.observeParties(currentUserId, bizId)
            .catch { err ->
                unwrapFlowError("parties", err)
                emit(emptyList())
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<AccountingTransaction>> = combine(liveBusinessId, demoMode, isOnline) { bizId, isDemo, online ->
        Triple(bizId, isDemo, online)
    }.flatMapLatest { (bizId, isDemo, online) ->
        if (isDemo) flowOf(DemoDataGenerator.demoTransactions(currentUserId))
        else if (bizId.isNullOrBlank()) flowOf(emptyList())
        else if (online) {
            combine(
                repository.observeTransactions(currentUserId, bizId),
                repository.observeCachedTransactions(currentUserId, bizId)
            ) { remote, cached ->
                val pending = cached.filter { it.pendingSync || it.hasConflict }
                (pending + remote).distinctBy { it.id.ifBlank { it.clientTxId } }
                    .sortedByDescending { it.txDateMillis }
            }.catch { err ->
                unwrapFlowError("transactions", err)
                emit(emptyList())
            }
        } else {
            repository.observeCachedTransactions(currentUserId, bizId)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> = combine(liveBusinessId, demoMode) { bizId, isDemo ->
        bizId to isDemo
    }.flatMapLatest { (bizId, isDemo) ->
        if (isDemo || bizId.isNullOrBlank()) flowOf(emptyList())
        else repository.observeAuditLogs(currentUserId, bizId)
            .catch { err ->
                unwrapFlowError("auditLogs", err)
                emit(emptyList())
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val financialSummary: StateFlow<FinancialSummary> = combine(
        activeBusiness,
        transactions,
        products,
        parties
    ) { biz, txs, prods, partyList ->
        AccountingEngine.computeSummary(biz, txs, prods, partyList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FinancialSummary())

    private val _selectedPeriod = MutableStateFlow<TimePeriodFilter>(TimePeriodFilter.Monthly)
    val selectedPeriod: StateFlow<TimePeriodFilter> = _selectedPeriod.asStateFlow()

    val periodBreakdown: StateFlow<PeriodFinancialBreakdown> = combine(
        transactions,
        _selectedPeriod
    ) { txs, period ->
        AccountingEngine.computePeriodBreakdown(txs, period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodFinancialBreakdown())

    fun selectTimePeriod(period: TimePeriodFilter) {
        _selectedPeriod.value = period
    }

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _aiThinking = MutableStateFlow(false)
    val aiThinking: StateFlow<Boolean> = _aiThinking.asStateFlow()

    private val _yearEndReportText = MutableStateFlow<String?>(null)
    val yearEndReportText: StateFlow<String?> = _yearEndReportText.asStateFlow()

    private val _yearEndReportLoading = MutableStateFlow(false)
    val yearEndReportLoading: StateFlow<Boolean> = _yearEndReportLoading.asStateFlow()

    private val _scannerState = MutableStateFlow<ScannerState>(ScannerState.Idle)
    val scannerState: StateFlow<ScannerState> = _scannerState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val aiConversationHistory = mutableListOf<Content>()

    init {
        viewModelScope.launch {
            isOnline.collect { online ->
                if (online && !demoMode.value) {
                    val result = repository.syncPendingMutations(currentUserId)
                    val synced = result.getOrDefault(0)
                    if (synced > 0) {
                        preferenceStore.setLastSyncMillis(System.currentTimeMillis())
                        _statusBanner.value = bi(
                            "$synced টি অফলাইন লেনদেন ক্লাউডে সিঙ্ক হয়েছে।",
                            "$synced offline transaction(s) synced to cloud.",
                            language.value
                        )
                    }
                }
            }
        }
    }

    private fun unwrapFlowError(label: String, error: Throwable) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        Log.w(TAG, "Stream warning ($label): ${(fsError ?: error).localizedMessage}")
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            preferenceStore.setLanguage(lang)
            if (!demoMode.value) {
                repository.updateUserLanguageAndActiveBusiness(preferredLanguage = lang.code)
            }
        }
    }

    fun toggleDemoMode(enabled: Boolean) {
        viewModelScope.launch {
            preferenceStore.setDemoMode(enabled)
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            preferenceStore.setAutoSpeak(enabled)
            if (!enabled) voiceHelper.stopSpeaking()
        }
    }

    fun switchBusiness(businessId: String) {
        viewModelScope.launch {
            preferenceStore.setDemoMode(false)
            preferenceStore.setActiveBusinessId(businessId)
            repository.updateUserLanguageAndActiveBusiness(activeBusinessId = businessId)
        }
    }

    fun completeInitialOnboarding(
        ownerName: String,
        phone: String?,
        email: String?,
        businessName: String,
        category: String,
        address: String?,
        openingCash: Double,
        lang: AppLanguage
    ) {
        viewModelScope.launch {
            val res = repository.createInitialProfileAndBusiness(
                name = ownerName,
                phoneNumber = phone,
                email = email,
                businessName = businessName,
                category = category,
                address = address,
                openingCash = openingCash,
                preferredLanguage = lang.code
            )
            res.onSuccess { bizId ->
                preferenceStore.setLanguage(lang)
                preferenceStore.setActiveBusinessId(bizId)
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to create business profile"
            }
        }
    }

    fun createAdditionalBusiness(
        businessName: String,
        category: String,
        address: String?,
        phone: String?,
        openingCash: Double
    ) {
        viewModelScope.launch {
            val res = repository.createBusiness(
                businessName = businessName,
                category = category,
                address = address,
                phoneNumber = phone,
                openingCash = openingCash,
                preferredLanguage = language.value.code
            )
            res.onSuccess { bizId ->
                preferenceStore.setActiveBusinessId(bizId)
                _statusBanner.value = bi("নতুন ব্যবসা তৈরি হয়েছে।", "New business created.", language.value)
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage
            }
        }
    }

    fun recordTransactionManual(
        tx: AccountingTransaction,
        matchedProduct: Product? = null,
        matchedParty: Party? = null
    ) {
        if (demoMode.value) {
            _statusBanner.value = bi(
                "ডেমো মোডে প্রকৃত ডেটা পরিবর্তন হয় না। আসল হিসাব রাখতে সেটিংস থেকে ডেমো মোড বন্ধ করুন।",
                "Demo mode is read-only. Turn off Demo Mode in Settings to save real records.",
                language.value
            )
            return
        }
        val bizId = activeBusiness.value?.id ?: return
        if (AccountingEngine.isDuplicateCandidate(tx, transactions.value)) {
            _statusBanner.value = bi(
                "সতর্কতা: একই ধরনের লেনদেন এইমাত্র রেকর্ড হয়েছে।",
                "Warning: Possible duplicate transaction detected.",
                language.value
            )
            return
        }
        viewModelScope.launch {
            val res = repository.recordTransactionAtomic(bizId, tx, matchedProduct, matchedParty)
            res.onSuccess {
                _statusBanner.value = bi("লেনদেন সংরক্ষিত হয়েছে।", "Transaction saved.", language.value)
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to save transaction"
            }
        }
    }

    fun updateTransaction(original: AccountingTransaction, updated: AccountingTransaction) {
        if (demoMode.value) return
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.updateTransactionWithAudit(bizId, original, updated)
                .onSuccess {
                    _statusBanner.value = bi("লেনদেন আপডেট হয়েছে।", "Transaction updated.", language.value)
                }
                .onFailure { e ->
                    _statusBanner.value = e.localizedMessage
                }
        }
    }

    fun deleteTransaction(tx: AccountingTransaction) {
        if (demoMode.value) return
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.deleteTransactionWithAudit(bizId, tx)
                .onSuccess {
                    _statusBanner.value = bi("লেনদেন মুছে ফেলা হয়েছে।", "Transaction deleted.", language.value)
                }
                .onFailure { e ->
                    _statusBanner.value = e.localizedMessage
                }
        }
    }

    fun saveProduct(product: Product) {
        if (demoMode.value) return
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.upsertProduct(bizId, product)
                .onSuccess {
                    _statusBanner.value = bi("পণ্য সংরক্ষিত হয়েছে।", "Product saved.", language.value)
                }
                .onFailure { e ->
                    _statusBanner.value = e.localizedMessage
                }
        }
    }

    fun deleteProduct(productId: String) {
        if (demoMode.value) return
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.deleteProduct(bizId, productId)
        }
    }

    fun saveParty(party: Party) {
        if (demoMode.value) return
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.upsertParty(bizId, party)
                .onSuccess {
                    _statusBanner.value = bi("ক্রেতা/সাপ্লায়ার সংরক্ষিত হয়েছে।", "Party saved.", language.value)
                }
                .onFailure { e ->
                    _statusBanner.value = e.localizedMessage
                }
        }
    }

    fun startVoiceInput() {
        voiceHelper.startListening(language.value) { spokenText ->
            sendAiMessage(spokenText)
        }
    }

    fun stopVoiceInput() {
        voiceHelper.stopListening()
    }

    fun stopSpeaking() {
        voiceHelper.stopSpeaking()
    }

    fun speakText(text: String) {
        voiceHelper.speak(text, language.value)
    }

    fun sendAiMessage(userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isBlank()) return
        if (!isOnline.value) {
            val offlineMsg = bi(
                "AI ভয়েস ও বিশ্লেষণের জন্য ইন্টারনেট সংযোগ প্রয়োজন। তবে আপনি লেনদেন ট্যাব থেকে অফলাইনেও হিসাব রাখতে পারবেন।",
                "AI accountant requires an internet connection. You can still record offline transactions in the Transactions tab.",
                language.value
            )
            _chatMessages.value = _chatMessages.value +
                ChatMessage(isUser = true, text = trimmed) +
                ChatMessage(isUser = false, text = offlineMsg, isError = true)
            return
        }

        _chatMessages.value = _chatMessages.value + ChatMessage(isUser = true, text = trimmed)
        _aiThinking.value = true

        viewModelScope.launch {
            try {
                val biz = activeBusiness.value
                val ctx = object : AiToolExecutionContext {
                    override val language: AppLanguage = this@HishabViewModel.language.value
                    override val business: BusinessProfile? = biz
                    override val products: List<Product> = this@HishabViewModel.products.value
                    override val parties: List<Party> = this@HishabViewModel.parties.value
                    override val transactions: List<AccountingTransaction> = this@HishabViewModel.transactions.value
                    override val summary: FinancialSummary = this@HishabViewModel.financialSummary.value

                    override suspend fun saveTransaction(
                        tx: AccountingTransaction,
                        matchedProduct: Product?,
                        matchedParty: Party?
                    ): Result<String> {
                        if (demoMode.value) {
                            return Result.failure(IllegalStateException("Demo mode is active; disable Demo Mode in Settings to record real transactions."))
                        }
                        val bizId = biz?.id ?: return Result.failure(IllegalStateException("No active business selected."))
                        return repository.recordTransactionAtomic(bizId, tx, matchedProduct, matchedParty)
                    }

                    override suspend fun saveProduct(product: Product): Result<String> {
                        if (demoMode.value) {
                            return Result.failure(IllegalStateException("Demo mode is active."))
                        }
                        val bizId = biz?.id ?: return Result.failure(IllegalStateException("No active business selected."))
                        return repository.upsertProduct(bizId, product)
                    }
                }

                val outcome = aiService.sendAccountantTurn(trimmed, aiConversationHistory, ctx)
                aiConversationHistory.clear()
                aiConversationHistory.addAll(outcome.updatedHistory)

                _chatMessages.value = _chatMessages.value + ChatMessage(
                    isUser = false,
                    text = outcome.replyText,
                    recordedTransactions = outcome.recordedTransactions,
                    pendingConfirmations = outcome.pendingConfirmations
                )

                if (autoSpeak.value) {
                    voiceHelper.speak(outcome.replyText, language.value)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI turn failed", e)
                val errMsg = e.localizedMessage ?: "AI processing failed"
                _chatMessages.value = _chatMessages.value + ChatMessage(
                    isUser = false,
                    text = errMsg,
                    isError = true
                )
            } finally {
                _aiThinking.value = false
            }
        }
    }

    fun confirmPendingAiTransaction(messageId: String, pending: PendingAiTransaction) {
        if (demoMode.value) {
            _statusBanner.value = bi("ডেমো মোড চালু আছে।", "Demo Mode is active.", language.value)
            return
        }
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            val res = repository.recordTransactionAtomic(
                businessId = bizId,
                transaction = pending.transaction,
                matchedProduct = pending.matchedProduct,
                matchedParty = pending.matchedParty
            )
            res.onSuccess { txId ->
                val savedTx = pending.transaction.copy(id = txId)
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == messageId) {
                        msg.copy(
                            pendingConfirmations = msg.pendingConfirmations.filterNot { it.id == pending.id },
                            recordedTransactions = msg.recordedTransactions + savedTx
                        )
                    } else msg
                }
                val confirmSpeech = bi(
                    "নিশ্চিত করা হয়েছে: ${formatTaka(savedTx.amount, AppLanguage.BN)} রেকর্ড হয়েছে।",
                    "Confirmed and saved: ${formatTaka(savedTx.amount, AppLanguage.EN)}.",
                    language.value
                )
                if (autoSpeak.value) voiceHelper.speak(confirmSpeech, language.value)
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage
            }
        }
    }

    fun dismissPendingAiTransaction(messageId: String, pendingId: String) {
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == messageId) {
                msg.copy(pendingConfirmations = msg.pendingConfirmations.filterNot { it.id == pendingId })
            } else msg
        }
    }

    fun transcribeAndSendAudioUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _aiThinking.value = true
            try {
                val (bytes, mime) = withContext(Dispatchers.IO) {
                    val cr = context.contentResolver
                    val mimeType = cr.getType(uri) ?: "audio/mp4"
                    val data = cr.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                    data to mimeType
                }
                if (bytes.isEmpty() || bytes.size > 18 * 1024 * 1024) {
                    _statusBanner.value = bi("অডিও ফাইলটি খালি বা ১৮ মেগাবাইটের বেশি।", "Audio file is empty or exceeds 18MB.", language.value)
                    _aiThinking.value = false
                    return@launch
                }
                val transcript = aiService.transcribeAudioClip(bytes, mime)
                if (transcript.isNotBlank()) {
                    _aiThinking.value = false
                    sendAiMessage(transcript)
                } else {
                    _statusBanner.value = bi("অডিও থেকে কথা বোঝা যায়নি।", "Could not transcribe audio.", language.value)
                    _aiThinking.value = false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio transcription failed", e)
                _statusBanner.value = e.localizedMessage
                _aiThinking.value = false
            }
        }
    }

    fun scanImageBitmap(bitmap: Bitmap) {
        _scannerState.value = ScannerState.Scanning
        viewModelScope.launch {
            try {
                val items = aiService.extractInventoryFromBitmap(bitmap)
                if (items.isEmpty()) {
                    _scannerState.value = ScannerState.Error(
                        bi("ছবিতে কোনো পণ্যের তালিকা পাওয়া যায়নি।", "No inventory items found in image.", language.value)
                    )
                } else {
                    _scannerState.value = ScannerState.Extracted(items, bitmap)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image scan failed", e)
                _scannerState.value = ScannerState.Error(e.localizedMessage ?: "Scan failed")
            }
        }
    }

    fun scanUri(context: Context, uri: Uri) {
        _scannerState.value = ScannerState.Scanning
        viewModelScope.launch {
            try {
                val cr = context.contentResolver
                val mime = cr.getType(uri) ?: "application/octet-stream"
                val bytes = withContext(Dispatchers.IO) {
                    cr.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                }
                if (bytes.isEmpty() || bytes.size > 18 * 1024 * 1024) {
                    _scannerState.value = ScannerState.Error(
                        bi("ফাইলটি খালি বা ১৮ মেগাবাইটের চেয়ে বড়।", "File empty or over 18MB limit.", language.value)
                    )
                    return@launch
                }
                if (mime.startsWith("image/")) {
                    val bmp = withContext(Dispatchers.Default) {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { scaleBitmapIfNeeded(it) }
                    }
                    if (bmp != null) {
                        val items = aiService.extractInventoryFromBitmap(bmp)
                        _scannerState.value = if (items.isEmpty()) {
                            ScannerState.Error(bi("ছবিতে কোনো পণ্য শনাক্ত করা যায়নি।", "No items detected.", language.value))
                        } else {
                            ScannerState.Extracted(items, bmp)
                        }
                    } else {
                        _scannerState.value = ScannerState.Error("Invalid image format")
                    }
                } else if (mime.contains("csv") || mime.contains("text") || mime.contains("tab-separated")) {
                    val text = bytes.toString(Charsets.UTF_8).take(40_000)
                    val items = aiService.extractInventoryFromDocumentBytes(bytes, mime, textPreview = text)
                    _scannerState.value = if (items.isEmpty()) {
                        ScannerState.Error(bi("ফাইলে পণ্যের তথ্য পাওয়া যায়নি।", "No items parsed from file.", language.value))
                    } else {
                        ScannerState.Extracted(items)
                    }
                } else {
                    val items = aiService.extractInventoryFromDocumentBytes(bytes, mime)
                    _scannerState.value = if (items.isEmpty()) {
                        ScannerState.Error(bi("ডকুমেন্ট থেকে পণ্যের তালিকা বের করা যায়নি।", "No items extracted from document.", language.value))
                    } else {
                        ScannerState.Extracted(items)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Document/File scan failed", e)
                _scannerState.value = ScannerState.Error(e.localizedMessage ?: "Failed to analyze file")
            }
        }
    }

    fun importScannedItems(items: List<ScannedInventoryItem>) {
        if (demoMode.value) {
            _statusBanner.value = bi("ডেমো মোডে পণ্য ইমপোর্ট বন্ধ আছে।", "Cannot import in Demo Mode.", language.value)
            return
        }
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            var count = 0
            for (item in items) {
                val product = Product(
                    businessId = bizId,
                    nameBn = item.nameBn,
                    nameEn = item.nameEn,
                    unit = item.unit,
                    purchasePrice = item.purchasePrice,
                    sellingPrice = item.sellingPrice,
                    stockQuantity = item.stockQuantity,
                    lowStockThreshold = 5.0,
                    openingStock = item.stockQuantity
                )
                if (repository.upsertProduct(bizId, product).isSuccess) count++
            }
            _scannerState.value = ScannerState.Idle
            _statusBanner.value = bi(
                "$count টি পণ্য ইনভেন্টরিতে যোগ হয়েছে।",
                "$count product(s) imported to inventory.",
                language.value
            )
        }
    }

    fun resetScannerState() {
        _scannerState.value = ScannerState.Idle
    }

    fun generateYearEndReport(customQuestion: String? = null) {
        if (!isOnline.value) {
            _statusBanner.value = bi("AI রিপোর্টের জন্য ইন্টারনেট প্রয়োজন।", "Internet required for AI report.", language.value)
            return
        }
        _yearEndReportLoading.value = true
        viewModelScope.launch {
            try {
                val q = customQuestion ?: bi(
                    "এই বছর আমার ব্যবসার হিসাব বিস্তারিত বুঝিয়ে বলো এবং লাভ বাড়ানোর জন্য বাস্তবসম্মত পরামর্শ দাও।",
                    "Explain my annual business accounts and provide evidence-based profit improvement advice.",
                    language.value
                )
                val report = aiService.generateYearEndReportOrAdvice(
                    userQuestion = q,
                    summary = financialSummary.value,
                    business = activeBusiness.value,
                    language = language.value
                )
                _yearEndReportText.value = report
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Year-end report failed", e)
                _statusBanner.value = e.localizedMessage ?: "Failed to generate report"
            } finally {
                _yearEndReportLoading.value = false
            }
        }
    }

    fun exportAndSharePdf(context: Context) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ReportExporter.exportPdfReport(
                    context = context,
                    business = activeBusiness.value,
                    summary = financialSummary.value,
                    products = products.value,
                    parties = parties.value,
                    aiNarrative = _yearEndReportText.value,
                    language = language.value
                )
            }
            res.onSuccess { file ->
                ReportExporter.shareExportedFile(
                    context,
                    file,
                    "application/pdf",
                    bi("হিসাব AI আর্থিক রিপোর্ট (PDF)", "Hishab AI Financial Report (PDF)", language.value)
                )
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage
            }
        }
    }

    fun exportAndShareExcelCsv(context: Context) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ReportExporter.exportCsvSpreadsheet(
                    context = context,
                    business = activeBusiness.value,
                    transactions = transactions.value,
                    language = language.value
                )
            }
            res.onSuccess { file ->
                ReportExporter.shareExportedFile(
                    context,
                    file,
                    "text/csv",
                    bi("হিসাব AI এক্সেল/সিএসভি রিপোর্ট", "Hishab AI Excel CSV Report", language.value)
                )
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage
            }
        }
    }

    fun manualSyncNow() {
        viewModelScope.launch {
            val res = repository.syncPendingMutations(currentUserId)
            res.onSuccess { count ->
                preferenceStore.setLastSyncMillis(System.currentTimeMillis())
                _statusBanner.value = bi(
                    if (count > 0) "$count টি আইটেম সিঙ্ক হয়েছে।" else "সব তথ্য ইতোমধ্যে সিঙ্ক করা আছে।",
                    if (count > 0) "$count item(s) synced." else "All records are already synced.",
                    language.value
                )
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage
            }
        }
    }

    fun resolveConflictKeepLocal(mutationId: String) {
        viewModelScope.launch {
            repository.resolveConflictKeepLocal(currentUserId, mutationId)
        }
    }

    fun resolveConflictDiscardLocal(mutationId: String) {
        viewModelScope.launch {
            repository.resolveConflictDiscardLocal(mutationId)
        }
    }

    private fun scaleBitmapIfNeeded(bmp: Bitmap, maxDim: Int = 1600): Bitmap {
        val w = bmp.width
        val h = bmp.height
        if (w <= maxDim && h <= maxDim) return bmp
        val ratio = maxDim.toFloat() / maxOf(w, h)
        return Bitmap.createScaledBitmap(bmp, (w * ratio).toInt(), (h * ratio).toInt(), true)
    }

    override fun onCleared() {
        super.onCleared()
        voiceHelper.release()
    }
}
