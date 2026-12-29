package com.lienche.lucent.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lienche.lucent.BuildConfig
import com.lienche.lucent.data.AppSettings
import com.lienche.lucent.data.DouyinMedia
import com.lienche.lucent.data.DouyinParser
import com.lienche.lucent.data.DownloadProgress
import com.lienche.lucent.data.GitHubReleaseInfo
import com.lienche.lucent.data.GitHubUpdateManager
import com.lienche.lucent.data.HistoryRecord
import com.lienche.lucent.data.LocalStore
import com.lienche.lucent.data.MediaGalleryDownloader
import com.lienche.lucent.data.MediaType
import com.lienche.lucent.data.SavedMediaResult
import com.lienche.lucent.data.UpdateCheckResult
import com.lienche.lucent.data.WebViewFallbackExtractor
import com.lienche.lucent.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed class ParseUiState {
    data object Idle : ParseUiState()
    data object Parsing : ParseUiState()
    data class Success(val media: DouyinMedia) : ParseUiState()
    data class Error(val message: String) : ParseUiState()
}

sealed class DownloadUiState {
    data object Idle : DownloadUiState()
    data class Downloading(val progress: DownloadProgress) : DownloadUiState()
    data class Success(val result: SavedMediaResult) : DownloadUiState()
    data class Error(val message: String) : DownloadUiState()
}

sealed class UpdateUiState {
    data object Idle : UpdateUiState()
    data object Checking : UpdateUiState()
    data class UpToDate(val latestTag: String?) : UpdateUiState()
    data class Available(val release: GitHubReleaseInfo) : UpdateUiState()
    data class Downloading(val release: GitHubReleaseInfo, val progress: DownloadProgress) : UpdateUiState()
    data class ReadyToInstall(val release: GitHubReleaseInfo, val apkFile: File) : UpdateUiState()
    data class Error(val message: String) : UpdateUiState()
}

data class LucentUiState(
    val selectedTab: Int = 0,
    val inputText: String = "",
    val clipboardSuggestion: String? = null,
    val parseState: ParseUiState = ParseUiState.Idle,
    val downloadState: DownloadUiState = DownloadUiState.Idle,
    val history: List<HistoryRecord> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val updateState: UpdateUiState = UpdateUiState.Idle,
    val showUpdateDialog: Boolean = false,
    val previewMedia: DouyinMedia? = null,
    val toastMessage: String? = null,
    val pendingInstallApk: File? = null,
) {
    val activeCoverForAurora: String?
        get() = (parseState as? ParseUiState.Success)?.media?.coverUrl?.takeIf { it.isNotBlank() }

    val hasAvailableUpdate: Boolean
        get() = updateState is UpdateUiState.Available ||
            updateState is UpdateUiState.Downloading ||
            updateState is UpdateUiState.ReadyToInstall
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LocalStore(application)
    private val webViewExtractor = WebViewFallbackExtractor(application)
    private val parser = DouyinParser(
        webViewExtractor = { url, ua -> webViewExtractor.extractRouterData(url, ua) },
    )
    private val downloader = MediaGalleryDownloader(application)
    val updateManager = GitHubUpdateManager(application)

    private val _uiState = MutableStateFlow(
        LucentUiState(
            history = store.loadHistory(),
            settings = store.loadSettings(),
        ),
    )
    val uiState: StateFlow<LucentUiState> = _uiState.asStateFlow()

    private var parseJob: Job? = null
    private var downloadJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var toastJob: Job? = null
    private var lastDismissedClipboard: String? = null

    init {
        if (_uiState.value.settings.autoCheckUpdates) {
            checkForUpdates(silent = true)
        }
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index.coerceIn(0, 2)) }
    }

    fun onInputChanged(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun clearInput() {
        parseJob?.cancel()
        downloadJob?.cancel()
        _uiState.update {
            it.copy(
                inputText = "",
                parseState = ParseUiState.Idle,
                downloadState = DownloadUiState.Idle,
            )
        }
    }

    fun onClipboardInspected(clipText: String?) {
        val settings = _uiState.value.settings
        if (!settings.autoClipboardDetect) return
        if (clipText.isNullOrBlank()) return
        if (!parser.containsDouyinLink(clipText)) return
        if (clipText == lastDismissedClipboard || clipText == _uiState.value.inputText) return
        _uiState.update { it.copy(clipboardSuggestion = clipText) }
    }

    fun dismissClipboardSuggestion() {
        lastDismissedClipboard = _uiState.value.clipboardSuggestion
        _uiState.update { it.copy(clipboardSuggestion = null) }
    }

    fun acceptClipboardSuggestion() {
        val clip = _uiState.value.clipboardSuggestion ?: return
        lastDismissedClipboard = clip
        _uiState.update {
            it.copy(
                selectedTab = 0,
                inputText = clip,
                clipboardSuggestion = null,
            )
        }
        parseCurrentInput()
    }

    fun handleIncomingShare(sharedText: String) {
        if (sharedText.isBlank()) return
        _uiState.update {
            it.copy(
                selectedTab = 0,
                inputText = sharedText,
                clipboardSuggestion = null,
            )
        }
        parseCurrentInput()
    }

    fun parseCurrentInput() {
        val raw = _uiState.value.inputText.trim()
        if (raw.isEmpty()) {
            showToast("请先粘贴抖音分享口令或视频链接")
            return
        }
        parseJob?.cancel()
        downloadJob?.cancel()

        val settings = _uiState.value.settings
        _uiState.update {
            it.copy(
                parseState = ParseUiState.Parsing,
                downloadState = DownloadUiState.Idle,
            )
        }

        parseJob = viewModelScope.launch {
            try {
                val media = parser.parse(
                    rawInput = raw,
                    preferHdStream = settings.preferHdStream,
                    enableFallbackApis = settings.enableFallbackApis,
                )
                upsertHistory(media, saved = false)
                _uiState.update {
                    it.copy(parseState = ParseUiState.Success(media))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(parseState = ParseUiState.Error(e.message ?: "解析失败，请稍后重试"))
                }
            }
        }
    }

    fun saveCurrentMediaToGallery() {
        val media = (_uiState.value.parseState as? ParseUiState.Success)?.media ?: return
        saveMediaToGallery(media)
    }

    fun saveMediaToGallery(media: DouyinMedia) {
        if (_uiState.value.downloadState is DownloadUiState.Downloading) return
        downloadJob?.cancel()

        _uiState.update {
            it.copy(
                downloadState = DownloadUiState.Downloading(
                    DownloadProgress(statusText = "准备写入系统相册..."),
                ),
            )
        }

        downloadJob = viewModelScope.launch {
            try {
                val result = when (media.type) {
                    MediaType.VIDEO -> downloader.saveVideoToGallery(media) { progress ->
                        _uiState.update { it.copy(downloadState = DownloadUiState.Downloading(progress)) }
                    }
                    MediaType.IMAGE_SET -> downloader.saveAllImagesToGallery(media) { progress ->
                        _uiState.update { it.copy(downloadState = DownloadUiState.Downloading(progress)) }
                    }
                }
                upsertHistory(media, saved = true, savedPathHint = result.displayLocation)
                _uiState.update { it.copy(downloadState = DownloadUiState.Success(result)) }
                showToast("已保存无水印作品到手机相册")
            } catch (e: CancellationException) {
                _uiState.update { it.copy(downloadState = DownloadUiState.Idle) }
                showToast("已取消下载")
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(downloadState = DownloadUiState.Error(e.message ?: "保存失败，请稍后重试"))
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        _uiState.update { it.copy(downloadState = DownloadUiState.Idle) }
    }

    fun saveSingleImageToGallery(imageUrl: String, fileBaseName: String, userAgent: String) {
        viewModelScope.launch {
            try {
                downloader.saveImageToGallery(imageUrl, fileBaseName, userAgent)
                showToast("无水印原图已保存到系统相册")
            } catch (e: Exception) {
                showToast("图片保存失败：${e.message ?: "未知错误"}")
            }
        }
    }

    fun loadFromHistory(record: HistoryRecord) {
        downloadJob?.cancel()
        _uiState.update {
            it.copy(
                selectedTab = 0,
                inputText = record.media.originalUrl,
                parseState = ParseUiState.Success(record.media),
                downloadState = DownloadUiState.Idle,
            )
        }
    }

    fun deleteHistoryRecord(awemeId: String) {
        val updated = _uiState.value.history.filterNot { it.media.awemeId == awemeId }
        store.saveHistory(updated)
        _uiState.update { it.copy(history = updated) }
    }

    fun clearAllHistory() {
        store.saveHistory(emptyList())
        _uiState.update { it.copy(history = emptyList()) }
        showToast("已清空解析记录")
    }

    fun openVideoPreview(media: DouyinMedia) {
        _uiState.update { it.copy(previewMedia = media) }
    }

    fun closeVideoPreview() {
        _uiState.update { it.copy(previewMedia = null) }
    }

    // --- Settings ---

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_uiState.value.settings)
        store.saveSettings(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun setThemeMode(mode: ThemeMode) {
        updateSettings { it.copy(themeModeName = mode.name) }
    }

    // --- Online Auto-Update via GitHub Releases ---

    fun checkForUpdates(silent: Boolean = false) {
        val settings = _uiState.value.settings
        _uiState.update { it.copy(updateState = UpdateUiState.Checking) }

        viewModelScope.launch {
            when (val res = updateManager.checkForUpdate(settings.githubOwner, settings.githubRepo, BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.update {
                        it.copy(
                            updateState = UpdateUiState.Available(res.release),
                            showUpdateDialog = true,
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    _uiState.update { it.copy(updateState = UpdateUiState.UpToDate(res.latestTag)) }
                    if (!silent) {
                        showToast("当前已是最新版本 v${BuildConfig.VERSION_NAME}")
                    }
                }
                is UpdateCheckResult.Error -> {
                    _uiState.update { it.copy(updateState = UpdateUiState.Error(res.message)) }
                    if (!silent) {
                        showToast(res.message)
                    }
                }
            }
        }
    }

    fun openUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = true) }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun startUpdateDownload(release: GitHubReleaseInfo) {
        val settings = _uiState.value.settings
        updateDownloadJob?.cancel()

        _uiState.update {
            it.copy(
                updateState = UpdateUiState.Downloading(
                    release = release,
                    progress = DownloadProgress(statusText = "正在连接 GitHub Release..."),
                ),
            )
        }

        updateDownloadJob = viewModelScope.launch {
            try {
                val apkFile = updateManager.downloadApk(
                    release = release,
                    useMirror = settings.useGithubMirror,
                    mirrorPrefix = settings.githubMirrorPrefix,
                ) { progress ->
                    _uiState.update {
                        it.copy(updateState = UpdateUiState.Downloading(release, progress))
                    }
                }
                _uiState.update {
                    it.copy(
                        updateState = UpdateUiState.ReadyToInstall(release, apkFile),
                        pendingInstallApk = apkFile,
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(updateState = UpdateUiState.Available(release)) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(updateState = UpdateUiState.Error(e.message ?: "APK 下载失败"))
                }
            }
        }
    }

    fun cancelUpdateDownload(release: GitHubReleaseInfo) {
        updateDownloadJob?.cancel()
        _uiState.update { it.copy(updateState = UpdateUiState.Available(release)) }
    }

    fun consumePendingInstallApk() {
        _uiState.update { it.copy(pendingInstallApk = null) }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(2600L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    private fun upsertHistory(media: DouyinMedia, saved: Boolean, savedPathHint: String = "") {
        val current = _uiState.value.history.toMutableList()
        val existing = current.firstOrNull { it.media.awemeId == media.awemeId }
        current.removeAll { it.media.awemeId == media.awemeId }
        val record = HistoryRecord(
            media = media,
            savedToGallery = saved || (existing?.savedToGallery == true),
            savedPathHint = savedPathHint.ifBlank { existing?.savedPathHint.orEmpty() },
            savedAtMillis = if (saved) System.currentTimeMillis() else (existing?.savedAtMillis ?: 0L),
        )
        current.add(0, record)
        store.saveHistory(current)
        _uiState.update { it.copy(history = current) }
    }
}
