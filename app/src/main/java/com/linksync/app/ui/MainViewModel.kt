package com.linksync.app.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.linksync.app.data.LinkRepository
import com.linksync.app.data.local.AppDatabase
import com.linksync.app.data.model.LinkRecord
import com.linksync.app.data.model.SyncStatus
import com.linksync.app.data.prefs.AppSettings
import com.linksync.app.data.prefs.SettingsRepository
import com.linksync.app.network.GeminiVisionClient
import com.linksync.app.network.ProfileExtractResult
import com.linksync.app.network.SyncApiClient
import com.linksync.app.network.SyncResult
import com.linksync.app.network.TitleExtractResult
import com.linksync.app.util.LinkParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CurrentCaptureState(
    val platform: String = "",
    val url: String = "",
    val statusText: String = "等待采集剪贴板链接...",
    val status: SyncStatus? = null
)

data class MainUiState(
    val manualInput: String = "",
    val selectedTags: Set<String> = emptySet(),
    val noteInput: String = "",
    val currentCapture: CurrentCaptureState = CurrentCaptureState(),
    val isSyncing: Boolean = false,
    val bannerMessage: String? = null,
    val testConnectionResult: String? = null,
    val isTestingConnection: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: LinkRepository
    private val visionClient = GeminiVisionClient()

    val records: StateFlow<List<LinkRecord>>
    val settings: StateFlow<AppSettings>

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val availableTags = listOf("素材", "教程", "灵感", "待看")

    init {
        val db = AppDatabase.getInstance(application)
        val settingsRepo = SettingsRepository(application)
        val apiClient = SyncApiClient()
        repository = LinkRepository(db.linkDao(), settingsRepo, apiClient)

        records = repository.allRecords.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
        settings = repository.settingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )
    }

    fun onClipboardTextDetected(rawText: String?) {
        if (rawText.isNullOrBlank()) return
        viewModelScope.launch {
            val currentSettings = repository.getSettings()
            if (!currentSettings.autoCaptureEnabled) return@launch

            val parsed = LinkParser.parse(rawText) ?: return@launch
            if (parsed.url == currentSettings.lastCapturedUrl) {
                return@launch
            }

            repository.setLastCapturedUrl(parsed.url)
            _uiState.update {
                it.copy(
                    currentCapture = CurrentCaptureState(
                        platform = parsed.platform,
                        url = parsed.url,
                        statusText = "正在同步...",
                        status = SyncStatus.PENDING
                    ),
                    isSyncing = true
                )
            }

            val (record, result) = repository.saveAndSync(
                platform = parsed.platform,
                url = parsed.url,
                title = parsed.title,
                author = parsed.author
            )

            _uiState.update {
                it.copy(
                    isSyncing = false,
                    currentCapture = CurrentCaptureState(
                        platform = record.platform,
                        url = record.url,
                        statusText = when (result) {
                            is SyncResult.Success -> "已自动同步到表格"
                            is SyncResult.Failure -> "同步失败: ${result.message}"
                        },
                        status = record.status
                    )
                )
            }
        }
    }

    fun onSharedTextReceived(rawText: String?) {
        val parsed = LinkParser.parse(rawText)
        if (parsed != null) {
            _uiState.update { it.copy(manualInput = rawText.orEmpty()) }
            submitManualLink(rawText.orEmpty())
        }
    }

    fun updateManualInput(text: String) {
        _uiState.update { it.copy(manualInput = text) }
    }

    fun updateNoteInput(text: String) {
        _uiState.update { it.copy(noteInput = text) }
    }

    fun toggleTag(tag: String) {
        _uiState.update { state ->
            val updated = if (tag in state.selectedTags) {
                state.selectedTags - tag
            } else {
                state.selectedTags + tag
            }
            state.copy(selectedTags = updated)
        }
    }

    fun submitManualLink(
        rawTextOverride: String? = null,
        onSynced: ((LinkRecord) -> Unit)? = null
    ) {
        val input = rawTextOverride ?: _uiState.value.manualInput
        val parsed = LinkParser.parse(input)
        if (parsed == null) {
            _uiState.update { it.copy(bannerMessage = "未识别到有效的 http/https 视频链接") }
            return
        }

        viewModelScope.launch {
            repository.setLastCapturedUrl(parsed.url)
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    currentCapture = CurrentCaptureState(
                        platform = parsed.platform,
                        url = parsed.url,
                        statusText = "正在同步...",
                        status = SyncStatus.PENDING
                    )
                )
            }

            val (record, result) = repository.saveAndSync(
                platform = parsed.platform,
                url = parsed.url,
                title = parsed.title,
                author = parsed.author
            )

            _uiState.update {
                it.copy(
                    isSyncing = false,
                    manualInput = "",
                    currentCapture = CurrentCaptureState(
                        platform = record.platform,
                        url = record.url,
                        statusText = when (result) {
                            is SyncResult.Success -> "同步成功"
                            is SyncResult.Failure -> "已存本地队列 (${result.message})"
                        },
                        status = record.status
                    )
                )
            }

            if (result is SyncResult.Success) {
                onSynced?.invoke(record)
            }
        }
    }

    fun syncAllPending() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val (success, fail) = repository.syncAllPending()
            val msg = when {
                success == 0 && fail == 0 -> "没有待同步的记录"
                fail == 0 -> "已成功补传 $success 条记录"
                else -> "补传完成: 成功 $success 条，失败 $fail 条"
            }
            _uiState.update { it.copy(isSyncing = false, bannerMessage = msg) }
        }
    }

    fun deleteRecord(
        record: LinkRecord,
        deleteFromCloud: Boolean = false,
        onDone: ((Boolean, String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val result = repository.deleteRecord(record, deleteFromCloud)
            _uiState.update { it.copy(isSyncing = false) }
            when (result) {
                is SyncResult.Success -> {
                    _uiState.update { it.copy(bannerMessage = "已删除记录") }
                    onDone?.invoke(true, "已删除记录")
                }
                is SyncResult.Failure -> {
                    val msg = "云端删除失败: ${result.message}"
                    _uiState.update { it.copy(bannerMessage = msg) }
                    onDone?.invoke(false, msg)
                }
            }
        }
    }

    fun clearAllRecords() {
        viewModelScope.launch {
            repository.clearAllRecords()
            _uiState.update { it.copy(bannerMessage = "已清空本地历史记录") }
        }
    }

    fun setAutoCaptureEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoCaptureEnabled(enabled)
        }
    }

    fun saveConnectionSettings(webAppUrl: String, token: String, geminiApiKey: String) {
        viewModelScope.launch {
            repository.saveConnectionSettings(webAppUrl, token, geminiApiKey)
            _uiState.update { it.copy(testConnectionResult = "设置已保存") }
        }
    }

    fun recognizeProfileScreenshot(
        bitmap: Bitmap,
        onResult: (Result<ProfileExtractResult>) -> Unit
    ) {
        viewModelScope.launch {
            val apiKey = repository.getSettings().geminiApiKey
            val result = visionClient.recognizeProfile(apiKey, bitmap)
            onResult(result)
        }
    }

    fun recognizeFullTitleScreenshot(
        bitmap: Bitmap,
        onResult: (Result<TitleExtractResult>) -> Unit
    ) {
        viewModelScope.launch {
            val apiKey = repository.getSettings().geminiApiKey
            val result = visionClient.recognizeFullTitle(apiKey, bitmap)
            onResult(result)
        }
    }

    fun updateRecordAndSync(
        record: LinkRecord,
        onDone: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val (_, result) = repository.updateAndSync(record)
            _uiState.update { it.copy(isSyncing = false) }
            when (result) {
                is SyncResult.Success -> onDone(true, "已更新并同步到表格")
                is SyncResult.Failure -> onDone(false, "同步失败: ${result.message}")
            }
        }
    }

    fun uploadRecordImage(
        recordId: String,
        bitmap: Bitmap,
        onDone: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val result = repository.uploadImage(recordId, bitmap)
            _uiState.update { it.copy(isSyncing = false) }
            onDone(result)
        }
    }

    fun deleteRecordImage(
        imageUrl: String,
        onDone: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            when (val res = repository.deleteImage(imageUrl)) {
                is SyncResult.Success -> onDone(true, "云端图片已删除")
                is SyncResult.Failure -> onDone(false, "云端图片删除失败: ${res.message}")
            }
        }
    }

    fun toggleFavorite(record: LinkRecord) {
        viewModelScope.launch {
            repository.toggleFavorite(record)
        }
    }

    fun pullAllFromCloud(onDone: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val res = repository.pullAllFromCloud()
            _uiState.update { it.copy(isSyncing = false) }
            res.onSuccess { count ->
                onDone("已从云端拉取 $count 条记录")
            }.onFailure { err ->
                onDone("拉取失败: ${err.localizedMessage ?: "未知错误"}")
            }
        }
    }

    fun testConnection(webAppUrl: String, token: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, testConnectionResult = null) }
            val result = repository.testConnection(webAppUrl, token)
            _uiState.update {
                it.copy(
                    isTestingConnection = false,
                    testConnectionResult = when (result) {
                        is SyncResult.Success -> "连接成功！Apps Script 接口响应正常"
                        is SyncResult.Failure -> "连接失败: ${result.message}"
                    }
                )
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }
}
