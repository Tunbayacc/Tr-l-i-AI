package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiReplyBundle
import com.example.data.AiReplyService
import com.example.data.AssistantRepository
import com.example.data.AssistantSettings
import com.example.data.AutoReplyRule
import com.example.data.MessageChannel
import com.example.data.ReplyHistoryItem
import com.example.data.ReplySource
import com.example.data.ReplyTone
import com.example.data.RuleChannel
import com.example.data.RuleMatchResult
import com.example.data.RuleMatcher
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface AiGenerationState {
    data object Idle : AiGenerationState
    data class Loading(val streamedChars: Int = 0) : AiGenerationState
    data class Success(val bundle: AiReplyBundle, val usedRule: AutoReplyRule?) : AiGenerationState
    data class Error(val message: String) : AiGenerationState
}

data class StudioDraftState(
    val channel: MessageChannel = MessageChannel.ZALO,
    val senderName: String = "",
    val incomingMessage: String = "",
    val selectedTone: ReplyTone = ReplyTone.FRIENDLY,
    val matchedRule: RuleMatchResult? = null
)

class MainViewModel(
    private val repository: AssistantRepository,
    private val aiService: AiReplyService = AiReplyService(),
    private val appContext: android.content.Context? = null
) : ViewModel() {

    val rulesState: StateFlow<DataUiState<List<AutoReplyRule>>> = repository.observeRules()
        .map<List<AutoReplyRule>, DataUiState<List<AutoReplyRule>>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(DataUiState.Error(root.message ?: "Không thể tải danh sách quy tắc."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DataUiState.Loading
        )

    val repliesState: StateFlow<DataUiState<List<ReplyHistoryItem>>> = repository.observeReplies()
        .map<List<ReplyHistoryItem>, DataUiState<List<ReplyHistoryItem>>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(DataUiState.Error(root.message ?: "Không thể tải lịch sử phản hồi."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DataUiState.Loading
        )

    val settingsState: StateFlow<DataUiState<AssistantSettings?>> = repository.observeSettings()
        .map<AssistantSettings?, DataUiState<AssistantSettings?>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(DataUiState.Error(root.message ?: "Không thể tải cài đặt trợ lý."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DataUiState.Loading
        )

    private val _studioDraft = MutableStateFlow(StudioDraftState())
    val studioDraft: StateFlow<StudioDraftState> = _studioDraft.asStateFlow()

    private val _aiState = MutableStateFlow<AiGenerationState>(AiGenerationState.Idle)
    val aiState: StateFlow<AiGenerationState> = _aiState.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private var appliedDefaultSettings = false

    init {
        appContext?.let { com.example.service.AutoReplyConfigStore.load(it) }
        viewModelScope.launch {
            settingsState.collect { state ->
                if (state is DataUiState.Success && state.data != null) {
                    val s = state.data
                    appContext?.let { ctx ->
                        com.example.service.AutoReplyConfigStore.updateConfig(ctx) { cur ->
                            cur.copy(
                                defaultTone = s.defaultToneEnum,
                                businessContext = s.businessContext,
                                signature = s.signature
                            )
                        }
                    }
                    if (!appliedDefaultSettings) {
                        appliedDefaultSettings = true
                        _studioDraft.update { current ->
                            current.copy(
                                channel = if (current.incomingMessage.isBlank()) s.defaultChannelEnum else current.channel,
                                selectedTone = s.defaultToneEnum
                            )
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            rulesState.collect { state ->
                if (state is DataUiState.Success) {
                    appContext?.let { ctx ->
                        com.example.service.AutoReplyConfigStore.syncRules(ctx, state.data)
                    }
                }
                recomputeMatchedRule()
            }
        }
    }

    private fun currentRules(): List<AutoReplyRule> =
        (rulesState.value as? DataUiState.Success)?.data.orEmpty()

    private fun currentSettings(): AssistantSettings? =
        (settingsState.value as? DataUiState.Success)?.data

    private fun recomputeMatchedRule() {
        _studioDraft.update { draft ->
            val match = RuleMatcher.findBestMatch(
                incomingText = draft.incomingMessage,
                channel = draft.channel,
                rules = currentRules()
            )
            draft.copy(matchedRule = match)
        }
    }

    fun updateChannel(channel: MessageChannel) {
        _studioDraft.update { it.copy(channel = channel) }
        recomputeMatchedRule()
    }

    fun updateSenderName(name: String) {
        _studioDraft.update { it.copy(senderName = name.take(60)) }
    }

    fun updateIncomingMessage(text: String) {
        _studioDraft.update { it.copy(incomingMessage = text.take(1000)) }
        recomputeMatchedRule()
    }

    fun applySharedText(sharedText: String) {
        val cleaned = sharedText.trim().take(1000)
        if (cleaned.isNotEmpty()) {
            _studioDraft.update { it.copy(incomingMessage = cleaned) }
            recomputeMatchedRule()
            _aiState.value = AiGenerationState.Idle
            _toastMessages.tryEmit("Đã nhận tin nhắn vừa chia sẻ vào Trợ lý AI")
        }
    }

    fun updateTone(tone: ReplyTone) {
        _studioDraft.update { it.copy(selectedTone = tone) }
    }

    fun clearStudioDraft() {
        _studioDraft.update {
            it.copy(
                senderName = "",
                incomingMessage = "",
                matchedRule = null
            )
        }
        _aiState.value = AiGenerationState.Idle
    }

    fun generateAiSuggestions() {
        val draft = _studioDraft.value
        val msg = draft.incomingMessage.trim()
        if (msg.isEmpty()) {
            _toastMessages.tryEmit("Hãy dán hoặc nhập tin nhắn cần trả lời trước nhé.")
            return
        }
        val settings = currentSettings()
        val matchedRule = draft.matchedRule?.rule

        viewModelScope.launch {
            _aiState.value = AiGenerationState.Loading(streamedChars = 0)
            try {
                val bundle = aiService.generateReplySuggestions(
                    channel = draft.channel,
                    senderName = draft.senderName,
                    incomingMessage = msg,
                    preferredTone = draft.selectedTone,
                    matchedRule = matchedRule,
                    businessContext = settings?.businessContext.orEmpty(),
                    signature = settings?.signature.orEmpty(),
                    onStreamingProgress = { chars ->
                        _aiState.value = AiGenerationState.Loading(streamedChars = chars)
                    }
                )
                _aiState.value = AiGenerationState.Success(bundle = bundle, usedRule = matchedRule)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI suggestion timed out", e)
                _aiState.value = AiGenerationState.Error("Hết thời gian chờ phản hồi AI. Vui lòng thử lại.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI suggestion failed", e)
                _aiState.value = AiGenerationState.Error(
                    e.localizedMessage ?: "Không thể tạo gợi ý AI lúc này."
                )
            }
        }
    }

    fun saveReplyToHistory(
        replyText: String,
        tone: ReplyTone,
        source: ReplySource,
        pinned: Boolean = false,
        showToast: Boolean = true
    ) {
        val draft = _studioDraft.value
        val incoming = draft.incomingMessage.trim()
        if (incoming.isEmpty() || replyText.isBlank()) return

        viewModelScope.launch {
            val result = repository.saveReplyHistory(
                channel = draft.channel,
                senderName = draft.senderName,
                incomingText = incoming,
                replyText = replyText,
                tone = tone,
                matchedRuleTitle = if (source == ReplySource.AI) "" else draft.matchedRule?.rule?.title.orEmpty(),
                source = source,
                pinned = pinned
            )
            result.onSuccess {
                if (showToast) {
                    _toastMessages.tryEmit(if (pinned) "Đã ghim vào mẫu trả lời nhanh" else "Đã lưu vào lịch sử phản hồi")
                }
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Lưu lịch sử thất bại.")
            }
        }
    }

    fun saveRule(
        existingRuleId: String?,
        title: String,
        keywords: List<String>,
        channel: RuleChannel,
        replyText: String,
        tone: ReplyTone,
        enabled: Boolean,
        aiPolish: Boolean,
        priority: Int,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.saveRule(
                existingRuleId = existingRuleId,
                title = title,
                keywords = keywords,
                channel = channel,
                replyText = replyText,
                tone = tone,
                enabled = enabled,
                aiPolish = aiPolish,
                priority = priority
            )
            result.onSuccess {
                _toastMessages.tryEmit(
                    if (existingRuleId.isNullOrBlank()) "Đã tạo quy tắc mới" else "Đã cập nhật quy tắc"
                )
                onComplete(true)
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Không thể lưu quy tắc.")
                onComplete(false)
            }
        }
    }

    fun toggleRuleEnabled(ruleId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleRuleEnabled(ruleId, enabled).onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Không thể cập nhật trạng thái quy tắc.")
            }
        }
    }

    fun deleteRule(ruleId: String) {
        viewModelScope.launch {
            repository.deleteRule(ruleId).onSuccess {
                _toastMessages.tryEmit("Đã xóa quy tắc")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Không thể xóa quy tắc.")
            }
        }
    }

    fun toggleReplyPinned(replyId: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.toggleReplyPinned(replyId, pinned).onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Không thể cập nhật trạng thái ghim.")
            }
        }
    }

    fun deleteReply(replyId: String) {
        viewModelScope.launch {
            repository.deleteReply(replyId).onSuccess {
                _toastMessages.tryEmit("Đã xóa khỏi lịch sử")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Không thể xóa mục lịch sử.")
            }
        }
    }

    fun saveSettings(
        assistantEnabled: Boolean,
        defaultChannel: MessageChannel,
        defaultTone: ReplyTone,
        businessContext: String,
        signature: String,
        onComplete: () -> Unit = {}
    ) {
        val hasExisting = currentSettings() != null
        viewModelScope.launch {
            repository.saveSettings(
                hasExistingDoc = hasExisting,
                assistantEnabled = assistantEnabled,
                defaultChannel = defaultChannel,
                defaultTone = defaultTone,
                businessContext = businessContext,
                signature = signature
            ).onSuccess {
                _toastMessages.tryEmit("Đã lưu cài đặt trợ lý")
                onComplete()
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Không thể lưu cài đặt.")
            }
        }
    }
}
