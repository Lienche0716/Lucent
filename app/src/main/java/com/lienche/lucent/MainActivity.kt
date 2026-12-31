package com.lienche.lucent

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lienche.lucent.data.DouyinMedia
import com.lienche.lucent.ui.screens.LucentApp
import com.lienche.lucent.ui.screens.MainViewModel
import com.lienche.lucent.ui.theme.ThemeMode
import java.io.File

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    private var pendingMediaToSave: DouyinMedia? = null
    private var pendingApkToInstall: File? = null

    private val legacyStoragePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val media = pendingMediaToSave
        pendingMediaToSave = null
        if (granted && media != null) {
            viewModel.saveMediaToGallery(media)
        } else if (!granted) {
            viewModel.showToast("需要存储权限才能将视频写入相册")
        }
    }

    private val unknownSourcesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val apk = pendingApkToInstall
        if (apk != null && viewModel.updateManager.canRequestPackageInstalls()) {
            pendingApkToInstall = null
            viewModel.updateManager.launchApkInstaller(apk)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        handleShareIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.DARK -> !uiState.settings.wallpaperStyle.isLightPalette
                ThemeMode.LIGHT -> false
            }

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            // Trigger APK install automatically right after update finishes downloading
            LaunchedEffect(uiState.pendingInstallApk) {
                val apk = uiState.pendingInstallApk ?: return@LaunchedEffect
                viewModel.consumePendingInstallApk()
                installApkWithPermissionCheck(apk)
            }

            LucentApp(
                uiState = uiState,
                viewModel = viewModel,
                onPasteFromClipboard = { pasteClipboardToInput() },
                onCopyDirectUrl = { url ->
                    copyToClipboard("Lucent 无水印链接", url)
                    viewModel.markCopiedText(url)
                    viewModel.showToast("已复制无水印视频直链")
                },
                onCopyCaption = { caption, toastLabel ->
                    copyToClipboard("Lucent 作品文案", caption)
                    viewModel.markCopiedText(caption)
                    viewModel.showToast(toastLabel)
                },
                onShareUrl = { url -> shareText(url) },
                onRequestSaveToGallery = { media -> saveToGalleryWithPermissionCheck(media) },
                onRequestInstallApk = { apk -> installApkWithPermissionCheck(apk) },
                onOpenExternalUrl = { url -> openExternalUrl(url) },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            inspectClipboard()
        }
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!shared.isNullOrBlank()) {
                viewModel.handleIncomingShare(shared)
            }
        }
    }

    private fun readClipboardText(): String? {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        return clip.getItemAt(0)?.coerceToText(this)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun inspectClipboard() {
        val text = readClipboardText()
        if (!text.isNullOrBlank()) {
            viewModel.onClipboardInspected(text)
        }
    }

    private fun pasteClipboardToInput() {
        val text = readClipboardText()
        if (text.isNullOrBlank()) {
            viewModel.showToast("剪贴板暂无内容")
        } else {
            viewModel.onInputChanged(text)
            viewModel.showToast("已从剪贴板粘贴")
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun shareText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "分享无水印链接"))
    }

    private fun openExternalUrl(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            viewModel.showToast("无法打开链接")
        }
    }

    private fun saveToGalleryWithPermissionCheck(media: DouyinMedia) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10–15 MediaStore requires zero storage permissions!
            viewModel.saveMediaToGallery(media)
        } else {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.saveMediaToGallery(media)
            } else {
                pendingMediaToSave = media
                legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }

    private fun installApkWithPermissionCheck(apkFile: File) {
        if (viewModel.updateManager.canRequestPackageInstalls()) {
            runCatching {
                viewModel.updateManager.launchApkInstaller(apkFile)
            }.onFailure {
                viewModel.showToast("调起安装器失败：${it.message ?: "请检查文件权限"}")
            }
        } else {
            pendingApkToInstall = apkFile
            viewModel.showToast("请先开启「允许来自此来源的应用」安装权限")
            unknownSourcesLauncher.launch(viewModel.updateManager.createInstallPermissionIntent())
        }
    }
}
