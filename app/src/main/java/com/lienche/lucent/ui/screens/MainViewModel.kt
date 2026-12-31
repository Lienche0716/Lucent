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
import com.lienche.lucent.data.MediaPlatform
import com.lienche.lucent.data.MediaType
import com.lienche.lucent.data.SavedMediaResult
import com.lienche.lucent.data.UnifiedMediaParser
import com.lienche.lucent.data.UpdateCheckResult
import com.lienche.lucent.data.VideoQualityOption
import com.lienche.lucent.data.WeChatChannelsParser
import com.lienche.lucent.data.WebViewFallbackExtractor
import com.lienche.lucent.data.XiaohongshuParser
import com.lienche.lucent.ui.theme.ThemeMode
import com.lienche.lucent.ui.theme.WallpaperStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class HistoryFilter(val label: String) {
    ALL("全部"),
    DOUYIN("抖音"),
    XIAOHONGSHU("小红书"),
    BILIBILI("B站"),
    WECHAT_CHANNELS("视频号"),
    SAVED("已存相册"),
}

sealed class ParseUiState {
    data object Idle : ParseUiState()
    data class Parsing(val platformHint: MediaPlatform?) : ParseUiState()
    data class Success(val media: DouyinMedia) : ParseUiState()
    data class AuthRequired(val platform: MediaPlatform, val message: String) : ParseUiState()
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
    data class UpToDate(val latestTag: String?, val channel: String) : UpdateUiState()
    data class Available(val release: GitHubReleaseInfo) : UpdateUiState()
    data class Downloading(val release: GitHubReleaseInfo, val progress: DownloadProgress) : UpdateUiState()
    data class ReadyToInstall(val release: GitHubReleaseInfo, val apkFile: File) : UpdateUiState()
    data class Error(val message: String) : UpdateUiState()
}

data class LucentUiState(
    val selectedTab: Int = 0,
    val inputText: String = "",
    val clipboardSuggestion: String? = null,
    val clipboardPlatform: MediaPlatform? = null,
    val parseState: ParseUiState = ParseUiState.Idle,
    val selectedQualityId: String? = null,
    val downloadState: DownloadUiState = DownloadUiState.Idle,
    val history: List<HistoryRecord> = emptyList(),
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val settings: AppSettings = AppSettings(),
    val updateState: UpdateUiState = UpdateUiState.Idle,
    val showUpdateDialog: Boolean = false,
    val webAuthDialogTarget: WebAuthTarget? = null,
    val previewMedia: DouyinMedia? = null,
    val toastMessage: String? = null,
    val pendingInstallApk: File? = null,
) {
    val activeCoverForAurora: String?
        get() = (parseState as? ParseUiState.Success)?.media?.coverUrl?.takeIf { it.isNotBlank() }

    val selectedQualityOption: VideoQualityOption?
        get() {
            val media = (parseState as? ParseUiState.Success)?.media ?: return null
            val options = media.effectiveQualityOptions
            if (options.isEmpty()) return null
            return options.firstOrNull { it.id == selectedQualityId } ?: options.first()
        }

    val hasAvailableUpdate: Boolean
        get() = updateState is UpdateUiState.Available ||
            updateState is UpdateUiState.Downloading ||
            updateState is UpdateUiState.ReadyToInstall
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LocalStore(application)
    private val webViewExtractor = WebViewFallbackExtractor(application)
    private val parser = UnifiedMediaParser(
        douyinParser = DouyinParser(
            webViewExtractor = { url, ua -> webViewExtractor.extractRouterData(url, ua) },
        ),
        xiaohongshuParser = XiaohongshuParser(
            webViewExtractor = { url, ua -> webViewExtractor.extractInitialState(url, ua) },
        ),
    )
    private val downloader = MediaGalleryDownloader(application)
    val updateManager = GitHubUpdateManager(application)

    private val _uiState = MutableStateFlow(
        LucentUiState(
            history = store.loadHistory(),
            settings = migrateLegacyMirror(store.loadSettings()),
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

    private fun migrateLegacyMirror(settings: AppSettings): AppSettings {
        if (settings.githubMirrorPrefix.contains("ghfast.top")) {
            val fixed = settings.copy(
                useGithubMirror = true,
                githubMirrorPrefix = "https://gh-proxy.com/",
            )
            store.saveSettings(fixed)
            return fixed
        }
        return settings
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index.coerceIn(0, 2)) }
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun selectQuality(option: VideoQualityOption) {
        _uiState.update {
            it.copy(
                selectedQualityId = option.id,
                downloadState = if (it.downloadState is DownloadUiState.Success) DownloadUiState.Idle else it.downloadState,
            )
        }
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
                selectedQualityId = null,
                downloadState = DownloadUiState.Idle,
            )
        }
    }

    fun onClipboardInspected(clipText: String?) {
        val settings = _uiState.value.settings
        if (!settings.autoClipboardDetect) return
        if (clipText.isNullOrBlank()) return
        val detected = parser.detectPlatform(clipText) ?: return
        if (clipText == lastDismissedClipboard || clipText == _uiState.value.inputText) return
        _uiState.update {
            it.copy(
                clipboardSuggestion = clipText,
                clipboardPlatform = detected,
            )
        }
    }

    fun dismissClipboardSuggestion() {
        lastDismissedClipboard = _uiState.value.clipboardSuggestion
        _uiState.update { it.copy(clipboardSuggestion = null, clipboardPlatform = null) }
    }

    fun markCopiedText(text: String) {
        lastDismissedClipboard = text
    }

    fun acceptClipboardSuggestion() {
        val clip = _uiState.value.clipboardSuggestion ?: return
        lastDismissedClipboard = clip
        _uiState.update {
            it.copy(
                selectedTab = 0,
                inputText = clip,
                clipboardSuggestion = null,
                clipboardPlatform = null,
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
                clipboardPlatform = null,
            )
        }
        parseCurrentInput()
    }

    fun parseCurrentInput() {
        val raw = _uiState.value.inputText.trim()
        if (raw.isEmpty()) {
            showToast("请先粘贴抖音、小红书、B站或视频号链接")
            return
        }
        parseJob?.cancel()
        downloadJob?.cancel()

        val settings = _uiState.value.settings
        val platformHint = parser.detectPlatform(raw)
        _uiState.update {
            it.copy(
                parseState = ParseUiState.Parsing(platformHint),
                selectedQualityId = null,
                downloadState = DownloadUiState.Idle,
            )
        }

        parseJob = viewModelScope.launch {
            try {
                val media = parser.parse(
                    rawInput = raw,
                    preferHdStream = settings.preferHdStream,
                    enableFallbackApis = settings.enableFallbackApis,
                    yuanbaoCookie = settings.yuanbaoCookie,
                    bilibiliCookie = settings.bilibiliCookie,
                )
                upsertHistory(media, saved = false)
                val defaultQualityId = media.effectiveQualityOptions.firstOrNull()?.id
                _uiState.update {
                    it.copy(
                        parseState = ParseUiState.Success(media),
                        selectedQualityId = defaultQualityId,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: WeChatChannelsParser.YuanbaoLoginRequiredException) {
                _uiState.update {
                    it.copy(
                        parseState = ParseUiState.AuthRequired(
                            platform = MediaPlatform.WECHAT_CHANNELS,
                            message = e.message ?: "请先登录腾讯元宝以授权解析微信视频号",
                        ),
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(parseState = ParseUiState.Error(e.message ?: "解析失败，请稍后重试"))
                }
            }
        }
    }

    fun saveMediaToGallery(media: DouyinMedia, explicitQuality: VideoQualityOption? = null) {
        if (_uiState.value.downloadState is DownloadUiState.Downloading) return
        downloadJob?.cancel()

        val chosenQuality = explicitQuality
            ?: if ((_uiState.value.parseState as? ParseUiState.Success)?.media?.awemeId == media.awemeId) {
                _uiState.value.selectedQualityOption
            } else {
                media.effectiveQualityOptions.firstOrNull()
            }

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
                    MediaType.VIDEO -> downloader.saveVideoToGallery(
                        media = media,
                        selectedQuality = chosenQuality,
                    ) { progress ->
                        _uiState.update { it.copy(downloadState = DownloadUiState.Downloading(progress)) }
                    }
                    MediaType.IMAGE_SET -> downloader.saveAllImagesToGallery(media) { progress ->
                        _uiState.update { it.copy(downloadState = DownloadUiState.Downloading(progress)) }
                    }
                }
                upsertHistory(media, saved = true, savedPathHint = result.displayLocation)
                _uiState.update { it.copy(downloadState = DownloadUiState.Success(result)) }
                val suffix = chosenQuality?.label?.let { "（$it）" }.orEmpty()
                showToast("已保存无水印作品${suffix}到手机相册")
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

    fun saveSingleImageToGallery(
        imageUrl: String,
        fileBaseName: String,
        media: DouyinMedia,
        backupUrl: String? = null,
    ) {
        viewModelScope.launch {
            try {
                downloader.saveImageToGallery(
                    imageUrl = imageUrl,
                    fileBaseName = fileBaseName,
                    userAgent = media.userAgent.ifBlank { DouyinParser.randomMobileUserAgent() },
                    referer = media.platform.referer,
                    backupUrl = backupUrl,
                )
                showToast("无水印原图已保存到系统相册")
            } catch (e: Exception) {
                showToast("图片保存失败：${e.message ?: "未知错误"}")
            }
        }
    }

    fun saveLivePhotosToGallery(media: DouyinMedia) {
        val liveUrls = media.livePhotoVideoUrls.filter { it.isNotBlank() }
        if (liveUrls.isEmpty()) return
        viewModelScope.launch {
            try {
                liveUrls.forEachIndexed { idx, url ->
                    val tempMedia = media.copy(
                        type = MediaType.VIDEO,
                        videoUrl = url,
                        backupVideoUrls = emptyList(),
                        qualityOptions = emptyList(),
                        safeFileName = "${media.safeFileName}_live_${idx + 1}",
                    )
                    downloader.saveVideoToGallery(tempMedia, null) {}
                }
                showToast("已保存 ${liveUrls.size} 条实况动态视频到相册")
            } catch (e: Exception) {
                showToast("实况保存失败：${e.message ?: "未知错误"}")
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
                selectedQualityId = record.media.effectiveQualityOptions.firstOrNull()?.id,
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

    fun openWebAuth(target: WebAuthTarget) {
        _uiState.update { it.copy(webAuthDialogTarget = target) }
    }

    fun closeWebAuth() {
        _uiState.update { it.copy(webAuthDialogTarget = null) }
    }

    fun onWebAuthCaptured(target: WebAuthTarget, cookie: String) {
        val shouldAutoRetry = _uiState.value.parseState is ParseUiState.AuthRequired &&
            _uiState.value.inputText.isNotBlank()
        updateSettings { s ->
            when (target) {
                WebAuthTarget.YUANBAO -> s.copy(yuanbaoCookie = cookie)
                WebAuthTarget.BILIBILI -> s.copy(bilibiliCookie = cookie)
            }
        }
        _uiState.update { it.copy(webAuthDialogTarget = null) }
        showToast(
            when (target) {
                WebAuthTarget.YUANBAO -> "已保存元宝授权，微信视频号解析已就绪"
                WebAuthTarget.BILIBILI -> "已保存 B站登录态，已解锁 1080P+"
            },
        )
        if (shouldAutoRetry && target == WebAuthTarget.YUANBAO) {
            parseCurrentInput()
        }
    }

    fun clearPlatformAuth(target: WebAuthTarget) {
        updateSettings { s ->
            when (target) {
                WebAuthTarget.YUANBAO -> s.copy(yuanbaoCookie = "")
                WebAuthTarget.BILIBILI -> s.copy(bilibiliCookie = "")
            }
        }
        showToast(
            when (target) {
                WebAuthTarget.YUANBAO -> "已清除元宝本地授权"
                WebAuthTarget.BILIBILI -> "已清除 B站本地登录态"
            },
        )
    }

    // --- Settings ---

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_uiState.value.settings)
        store.saveSettings(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun setThemeMode(mode: ThemeMode) {
        updateSettings {
            val nextWallpaper = when (mode) {
                ThemeMode.LIGHT -> WallpaperStyle.PORCELAIN_MIST.name
                ThemeMode.DARK -> if (it.wallpaperStyle.isLightPalette) WallpaperStyle.ABYSSAL_SILK.name else it.wallpaperStyleName
                ThemeMode.SYSTEM -> it.wallpaperStyleName
            }
            it.copy(themeModeName = mode.name, wallpaperStyleName = nextWallpaper)
        }
    }

    fun setWallpaperStyle(style: WallpaperStyle) {
        updateSettings {
            val nextTheme = if (style.isLightPalette) ThemeMode.LIGHT.name else ThemeMode.DARK.name
            it.copy(wallpaperStyleName = style.name, themeModeName = nextTheme)
        }
    }

    // --- Multi-Route Online Auto-Update ---

    fun checkForUpdates(silent: Boolean = false) {
        val settings = _uiState.value.settings
        _uiState.update { it.copy(updateState = UpdateUiState.Checking) }

        viewModelScope.launch {
            when (
                val res = updateManager.checkForUpdate(
                    owner = settings.githubOwner,
                    repo = settings.githubRepo,
                    currentVersion = BuildConfig.VERSION_NAME,
                    preferMirror = settings.useGithubMirror,
                )
            ) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.update {
                        it.copy(
                            updateState = UpdateUiState.Available(res.release),
                            showUpdateDialog = true,
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(updateState = UpdateUiState.UpToDate(res.latestTag, res.channel))
                    }
                    if (!silent) {
                        showToast("已是最新版本 v${BuildConfig.VERSION_NAME}（${res.channel}）")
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
                    progress = DownloadProgress(statusText = "正在连接加速下载节点..."),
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
