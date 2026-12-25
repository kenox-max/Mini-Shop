package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AiAssistantStrings
import com.example.core.ai.AiChatRole
import com.example.core.ai.AiConversationSummary
import com.example.core.ai.AiIntentRouter
import com.example.core.ai.AiMessageMode
import com.example.core.ai.AiMessageStatus
import com.example.core.ai.AiQueryIntent
import com.example.core.ai.AiStreamError
import com.example.core.ai.AiSuggestedPrompt
import com.example.core.ai.AiUiMessage
import com.example.core.ai.BiQueryResult
import com.example.core.ai.BusinessIntelligenceGateway
import com.example.core.ai.GeminiAssistantService
import com.example.core.i18n.AppLanguage
import com.example.core.security.AppPermission
import com.example.core.security.PermissionSession
import com.example.data.local.AiConversationRepository
import com.example.data.local.MiniShopDatabase
import com.example.data.local.MiniShopRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AiAssistantViewModel(
    application: Application,
    private val miniShopRepository: MiniShopRepository
) : AndroidViewModel(application) {

    private val conversationRepository = AiConversationRepository(
        MiniShopDatabase.getInstance(application).aiConversationDao()
    )
    private val biGateway = BusinessIntelligenceGateway(miniShopRepository)
    private val geminiService = GeminiAssistantService()

    private data class ScopeKey(val businessId: String, val actorUid: String)

    private val _scopeKey = MutableStateFlow(ScopeKey("local_owner", "local_owner"))
    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _isOffline = MutableStateFlow(!isNetworkConnected(application))
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val _lastMode = MutableStateFlow(AiMessageMode.GENERAL)
    val lastMode: StateFlow<AiMessageMode> = _lastMode.asStateFlow()

    private val _inputDraft = MutableStateFlow("")
    val inputDraft: StateFlow<String> = _inputDraft.asStateFlow()

    private val _transientNotice = MutableStateFlow<String?>(null)
    val transientNotice: StateFlow<String?> = _transientNotice.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var lastSendEpochMs: Long = 0L

    val conversations: StateFlow<List<AiConversationSummary>> = _scopeKey
        .flatMapLatest { scope ->
            conversationRepository.observeConversations(scope.businessId, scope.actorUid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val messages: StateFlow<List<AiUiMessage>> = combine(_scopeKey, _activeConversationId) { scope, convId ->
        scope to convId
    }.flatMapLatest { (scope, convId) ->
        if (convId == null || convId <= 0L) flowOf(emptyList())
        else conversationRepository.observeMessages(convId, scope.businessId, scope.actorUid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun syncAccountScope(session: PermissionSession) {
        val bizId = session.businessId.ifBlank { session.actorUid.ifBlank { "local_owner" } }
        val actor = session.actorUid.ifBlank { if (session.isOwner) bizId else "local_employee" }
        val next = ScopeKey(businessId = bizId, actorUid = actor)
        if (_scopeKey.value != next) {
            stopGeneration()
            _scopeKey.value = next
            _activeConversationId.value = null
            _lastMode.value = AiMessageMode.GENERAL
        }
    }

    fun refreshConnectivity() {
        _isOffline.value = !isNetworkConnected(getApplication())
    }

    fun updateDraft(value: String) {
        _inputDraft.value = value
    }

    fun clearNotice() {
        _transientNotice.value = null
    }

    fun showNotice(msg: String) {
        _transientNotice.value = msg
    }

    fun startNewChat() {
        stopGeneration()
        _activeConversationId.value = null
        _lastMode.value = AiMessageMode.GENERAL
    }

    fun selectConversation(conversationId: Long) {
        stopGeneration()
        _activeConversationId.value = conversationId
    }

    fun deleteConversation(conversationId: Long) {
        val scope = _scopeKey.value
        viewModelScope.launch(Dispatchers.IO) {
            conversationRepository.deleteConversation(conversationId, scope.businessId, scope.actorUid)
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
        }
    }

    fun clearCurrentConversation() {
        val convId = _activeConversationId.value ?: return
        val scope = _scopeKey.value
        stopGeneration()
        viewModelScope.launch(Dispatchers.IO) {
            conversationRepository.clearConversationMessages(convId, scope.businessId, scope.actorUid)
        }
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _isGenerating.value = false
    }

    fun buildSuggestedPrompts(
        language: AppLanguage,
        session: PermissionSession
    ): List<AiSuggestedPrompt> {
        val text = AiAssistantStrings.get(language)
        return buildList {
            if (session.hasAny(AppPermission.SALES_VIEW_HISTORY, AppPermission.REPORTS_SALES, AppPermission.FINANCIAL_VIEW_REVENUE)) {
                add(AiSuggestedPrompt("sales_today", text.suggestedSalesToday, text.suggestedSalesToday, true))
                add(AiSuggestedPrompt("top_products", text.suggestedTopProducts, text.suggestedTopProducts, true))
            }
            if (session.hasAny(AppPermission.FINANCIAL_VIEW_PROFIT, AppPermission.REPORTS_FINANCIAL)) {
                add(AiSuggestedPrompt("profit_month", text.suggestedProfitMonth, text.suggestedProfitMonth, true))
            }
            if (session.hasAny(AppPermission.INVENTORY_VIEW, AppPermission.REPORTS_INVENTORY)) {
                add(AiSuggestedPrompt("low_stock", text.suggestedLowStock, text.suggestedLowStock, true))
            }
            if (session.hasAny(AppPermission.FINANCIAL_VIEW_EXPENSES, AppPermission.REPORTS_FINANCIAL)) {
                add(AiSuggestedPrompt("expenses_month", text.suggestedExpensesMonth, text.suggestedExpensesMonth, true))
            }
            add(AiSuggestedPrompt("marketing", text.suggestedMarketingIdea, text.suggestedMarketingIdea, false))
        }
    }

    fun sendMessage(
        rawPrompt: String,
        language: AppLanguage,
        session: PermissionSession,
        shopName: String,
        shopType: String,
        currency: String,
        calendarMode: ReportCalendarMode
    ) {
        val prompt = rawPrompt.trim()
        if (prompt.isBlank()) return

        // Simple debounce to protect free-tier quota from accidental double taps
        val now = System.currentTimeMillis()
        if (_isGenerating.value || now - lastSendEpochMs < 400L) return
        lastSendEpochMs = now

        _inputDraft.value = ""
        refreshConnectivity()
        val offlineNow = _isOffline.value
        val scope = _scopeKey.value
        val text = AiAssistantStrings.get(language)
        val historySnapshot = messages.value

        activeGenerationJob?.cancel()
        _isGenerating.value = true
        activeGenerationJob = viewModelScope.launch(Dispatchers.IO) {
            var assistantMsgId: Long? = null
            var factPackForFallback: com.example.core.ai.VerifiedBusinessFactPack? = null
            try {
                val convId = conversationRepository.ensureConversationExists(
                    conversationId = _activeConversationId.value,
                    businessId = scope.businessId,
                    actorUid = scope.actorUid,
                    firstPrompt = prompt,
                    languageCode = language.code
                )
                _activeConversationId.value = convId

                conversationRepository.appendMessage(
                    conversationId = convId,
                    role = AiChatRole.USER,
                    mode = AiMessageMode.GENERAL,
                    content = prompt,
                    status = AiMessageStatus.COMPLETED
                )

                val intent = AiIntentRouter.classify(prompt)

                if (intent is AiQueryIntent.GeneralConversation) {
                    _lastMode.value = if (offlineNow) AiMessageMode.OFFLINE_BUSINESS else AiMessageMode.GENERAL
                    if (offlineNow) {
                        conversationRepository.appendMessage(
                            conversationId = convId,
                            role = AiChatRole.ASSISTANT,
                            mode = AiMessageMode.GENERAL,
                            content = "",
                            status = AiMessageStatus.ERROR,
                            errorMessage = text.offlineGeneralError
                        )
                        return@launch
                    }

                    assistantMsgId = conversationRepository.appendMessage(
                        conversationId = convId,
                        role = AiChatRole.ASSISTANT,
                        mode = AiMessageMode.GENERAL,
                        content = "",
                        status = AiMessageStatus.STREAMING
                    )

                    var finalContent = ""
                    geminiService.streamGeneralReply(
                        history = historySnapshot,
                        userPrompt = prompt,
                        language = language,
                        shopName = shopName,
                        shopType = shopType,
                        currency = currency
                    ).collect { partial ->
                        finalContent = partial
                        conversationRepository.updateMessage(
                            messageId = assistantMsgId,
                            content = partial,
                            mode = AiMessageMode.GENERAL,
                            status = AiMessageStatus.STREAMING
                        )
                    }
                    conversationRepository.updateMessage(
                        messageId = assistantMsgId,
                        content = finalContent,
                        mode = AiMessageMode.GENERAL,
                        status = AiMessageStatus.COMPLETED
                    )
                } else {
                    when (
                        val biResult = biGateway.execute(
                            intent = intent,
                            session = session,
                            language = language,
                            currency = currency,
                            calendarMode = calendarMode
                        )
                    ) {
                        is BiQueryResult.Denied -> {
                            _lastMode.value = AiMessageMode.PERMISSION_DENIED
                            val names = biResult.missingPermissions.joinToString(", ") { perm ->
                                when (language) {
                                    AppLanguage.AMHARIC -> perm.titleAm
                                    AppLanguage.AFAAN_OROMO -> perm.titleOm
                                    AppLanguage.ENGLISH -> perm.titleEn
                                }
                            }
                            conversationRepository.appendMessage(
                                conversationId = convId,
                                role = AiChatRole.ASSISTANT,
                                mode = AiMessageMode.PERMISSION_DENIED,
                                content = "${text.permissionDeniedBodyPrefix} $names",
                                status = AiMessageStatus.COMPLETED
                            )
                        }

                        is BiQueryResult.NotFound -> {
                            _lastMode.value = AiMessageMode.BUSINESS
                            conversationRepository.appendMessage(
                                conversationId = convId,
                                role = AiChatRole.ASSISTANT,
                                mode = if (offlineNow) AiMessageMode.OFFLINE_BUSINESS else AiMessageMode.BUSINESS,
                                content = biResult.message,
                                status = AiMessageStatus.COMPLETED
                            )
                        }

                        is BiQueryResult.Success -> {
                            factPackForFallback = biResult.factPack
                            if (offlineNow) {
                                _lastMode.value = AiMessageMode.OFFLINE_BUSINESS
                                conversationRepository.appendMessage(
                                    conversationId = convId,
                                    role = AiChatRole.ASSISTANT,
                                    mode = AiMessageMode.OFFLINE_BUSINESS,
                                    content = text.offlineDataOnlyNote,
                                    factPack = biResult.factPack,
                                    status = AiMessageStatus.COMPLETED
                                )
                            } else {
                                _lastMode.value = AiMessageMode.BUSINESS
                                assistantMsgId = conversationRepository.appendMessage(
                                    conversationId = convId,
                                    role = AiChatRole.ASSISTANT,
                                    mode = AiMessageMode.BUSINESS,
                                    content = "",
                                    factPack = biResult.factPack,
                                    status = AiMessageStatus.STREAMING
                                )
                                var finalContent = ""
                                geminiService.streamBusinessSynthesis(
                                    userPrompt = prompt,
                                    factPack = biResult.factPack,
                                    language = language,
                                    shopName = shopName,
                                    shopType = shopType
                                ).collect { partial ->
                                    finalContent = partial
                                    conversationRepository.updateMessage(
                                        messageId = assistantMsgId,
                                        content = partial,
                                        mode = AiMessageMode.BUSINESS,
                                        factPack = biResult.factPack,
                                        status = AiMessageStatus.STREAMING
                                    )
                                }
                                conversationRepository.updateMessage(
                                    messageId = assistantMsgId,
                                    content = finalContent,
                                    mode = AiMessageMode.BUSINESS,
                                    factPack = biResult.factPack,
                                    status = AiMessageStatus.COMPLETED
                                )
                            }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                val msgId = assistantMsgId
                if (msgId != null) {
                    val existing = messages.value.firstOrNull { it.id == msgId }
                    conversationRepository.updateMessage(
                        messageId = msgId,
                        content = existing?.content.orEmpty(),
                        mode = if (factPackForFallback != null) AiMessageMode.OFFLINE_BUSINESS else AiMessageMode.GENERAL,
                        factPack = factPackForFallback,
                        status = AiMessageStatus.COMPLETED
                    )
                }
                throw ce
            } catch (t: Throwable) {
                val isActualNetworkDrop = isNetworkError(t)
                val userFriendly = if (isActualNetworkDrop) {
                    refreshConnectivity()
                    if (_isOffline.value) text.offlineGeneralError else text.genericAiError
                } else {
                    mapErrorMessage(t, text)
                }
                val msgId = assistantMsgId
                if (msgId != null) {
                    // Always preserve verified Business Fact Pack even if Gemini synthesis fails!
                    // Show the real error + Retry instead of falsely claiming offline mode.
                    conversationRepository.updateMessage(
                        messageId = msgId,
                        content = if (factPackForFallback != null && isActualNetworkDrop && _isOffline.value) {
                            text.offlineDataOnlyNote
                        } else {
                            ""
                        },
                        mode = if (factPackForFallback != null && isActualNetworkDrop && _isOffline.value) {
                            AiMessageMode.OFFLINE_BUSINESS
                        } else if (factPackForFallback != null) {
                            AiMessageMode.BUSINESS
                        } else {
                            AiMessageMode.GENERAL
                        },
                        factPack = factPackForFallback,
                        status = if (factPackForFallback != null && isActualNetworkDrop && _isOffline.value) {
                            AiMessageStatus.COMPLETED
                        } else {
                            AiMessageStatus.ERROR
                        },
                        errorMessage = if (factPackForFallback != null && isActualNetworkDrop && _isOffline.value) {
                            ""
                        } else {
                            userFriendly
                        }
                    )
                } else {
                    val convId = _activeConversationId.value
                    if (convId != null) {
                        conversationRepository.appendMessage(
                            conversationId = convId,
                            role = AiChatRole.ASSISTANT,
                            mode = AiMessageMode.GENERAL,
                            content = "",
                            status = AiMessageStatus.ERROR,
                            errorMessage = userFriendly
                        )
                    } else {
                        _transientNotice.value = userFriendly
                    }
                }
            } finally {
                _isGenerating.value = false
                activeGenerationJob = null
            }
        }
    }

    fun retryLastPrompt(
        language: AppLanguage,
        session: PermissionSession,
        shopName: String,
        shopType: String,
        currency: String,
        calendarMode: ReportCalendarMode
    ) {
        val lastUserPrompt = messages.value.lastOrNull { it.role == AiChatRole.USER }?.content ?: return
        sendMessage(
            rawPrompt = lastUserPrompt,
            language = language,
            session = session,
            shopName = shopName,
            shopType = shopType,
            currency = currency,
            calendarMode = calendarMode
        )
    }

    private fun mapErrorMessage(t: Throwable, text: com.example.core.ai.AiAssistantText): String {
        val err = t as? AiStreamError ?: return text.genericAiError
        val tag = err.message.trim().take(260)
        return when (err.kind) {
            AiStreamError.Kind.TIMEOUT -> text.timeoutError
            AiStreamError.Kind.QUOTA -> text.quotaError
            AiStreamError.Kind.APP_CHECK_OR_AUTH ->
                if (tag.isNotBlank()) "${text.appCheckError} ($tag)" else text.appCheckError
            AiStreamError.Kind.NETWORK_OR_SERVER ->
                if (tag.isNotBlank()) "${text.genericAiError} ($tag)" else text.genericAiError
            AiStreamError.Kind.UNKNOWN ->
                if (tag.isNotBlank()) "${text.genericAiError} ($tag)" else text.genericAiError
        }
    }

    private fun isNetworkError(t: Throwable): Boolean {
        var cur: Throwable? = t
        while (cur != null) {
            if (cur is java.net.UnknownHostException ||
                cur is java.net.ConnectException ||
                cur is java.net.NoRouteToHostException
            ) {
                return true
            }
            cur = cur.cause
        }
        return false
    }

    private fun isNetworkConnected(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return@runCatching true
            val network = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
            // Do NOT require NET_CAPABILITY_VALIDATED: VPNs, private DNS, and some mobile/Wi-Fi
            // networks block Google's connectivity probe even while HTTPS traffic works normally.
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && (
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                )
        }.getOrDefault(true)
    }

    class Factory(
        private val application: Application,
        private val miniShopRepository: MiniShopRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AiAssistantViewModel(application, miniShopRepository) as T
        }
    }
}
