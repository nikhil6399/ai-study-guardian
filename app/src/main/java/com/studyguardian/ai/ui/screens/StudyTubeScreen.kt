package com.studyguardian.ai.ui.screens

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import android.os.Build
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.studyguardian.ai.ads.findActivity
import com.studyguardian.ai.studytube.StudyTubeCategory
import com.studyguardian.ai.studytube.StudyTubeFilter
import com.studyguardian.ai.studytube.StudyTubeShortcutHelper
import com.studyguardian.ai.ui.components.GuardianCard
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val STUDYTUBE_TAG = "StudyTube"
private const val PREFS_STUDYTUBE = "studytube_local_store"
private const val KEY_WATCH_HISTORY = "watch_history_json"
private const val KEY_DOWNLOADS_SAVED = "downloads_saved_json"
private const val YOUTUBE_SIGN_IN_URL = "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F"
private const val YOUTUBE_LIBRARY_URL = "https://m.youtube.com/feed/library"
private const val YOUTUBE_HOME_URL = "https://m.youtube.com/"

data class StudyTubeHistoryItem(
    val title: String,
    val url: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isDownload: Boolean = false
)

private fun loadStoredItems(context: Context, keyName: String): List<StudyTubeHistoryItem> {
    return runCatching {
        val prefs = context.getSharedPreferences(PREFS_STUDYTUBE, Context.MODE_PRIVATE)
        val raw = prefs.getString(keyName, null) ?: return emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val title = obj.optString("title")
            val url = obj.optString("url")
            if (title.isBlank() || url.isBlank()) null
            else StudyTubeHistoryItem(
                title = title,
                url = url,
                timestampMillis = obj.optLong("ts", System.currentTimeMillis()),
                isDownload = obj.optBoolean("dl", false)
            )
        }
    }.getOrDefault(emptyList())
}

private fun saveStoredItems(context: Context, keyName: String, items: List<StudyTubeHistoryItem>) {
    runCatching {
        val arr = JSONArray()
        items.take(60).forEach { item ->
            arr.put(JSONObject().apply {
                put("title", item.title)
                put("url", item.url)
                put("ts", item.timestampMillis)
                put("dl", item.isDownload)
            })
        }
        context.getSharedPreferences(PREFS_STUDYTUBE, Context.MODE_PRIVATE)
            .edit {
                putString(keyName, arr.toString())
            }
    }
}

private class StudyTubeJsBridge(
    private val onShortsDetected: (String) -> Unit,
    private val onWatchTitle: (String, String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onShortsBlocked(url: String) {
        mainHandler.post { onShortsDetected(url) }
    }

    @JavascriptInterface
    fun onWatchTitleDetected(title: String, url: String) {
        mainHandler.post { onWatchTitle(title, url) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyTubeScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val rootView = LocalView.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var blockedBannerMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadingProgress by remember { mutableIntStateOf(0) }
    var isLandscapeMode by rememberSaveable { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var historyDialogTab by remember { mutableIntStateOf(0) }
    var showMoreMenu by remember { mutableStateOf(false) }

    var watchHistory by remember {
        mutableStateOf(loadStoredItems(context, KEY_WATCH_HISTORY))
    }
    var savedDownloads by remember {
        mutableStateOf(loadStoredItems(context, KEY_DOWNLOADS_SAVED))
    }

    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customFullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    var currentUrl by rememberSaveable {
        mutableStateOf(StudyTubeFilter.buildStudySearchUrl("", StudyTubeCategory.ALL_STUDY))
    }
    val hasDri = remember {
        runCatching {
            java.io.File("/dev/dri").exists() && (java.io.File("/dev/dri").listFiles()?.isNotEmpty() == true)
        }.getOrDefault(false)
    }
    val isEmulatorDevice = remember {
        Build.FINGERPRINT.contains("generic", ignoreCase = true)
            || Build.MODEL.contains("google_sdk", ignoreCase = true)
            || Build.MODEL.contains("Emulator", ignoreCase = true)
            || Build.HARDWARE.contains("goldfish", ignoreCase = true)
            || Build.HARDWARE.contains("ranchu", ignoreCase = true)
    }
    var useSoftwareRendering by rememberSaveable { mutableStateOf(!hasDri || isEmulatorDevice) }
    var webViewRecoveryKey by remember { mutableIntStateOf(0) }
    var renderCrashCount by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Request media focus after the user's first player interaction. This fixes silent
    // WebView playback on devices where the embedded player has not acquired audio focus.
    // YouTube's own mute and volume controls remain untouched.
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val studyTubeAudioFocus = remember(audioManager) {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build()
            )
            .setOnAudioFocusChangeListener { /* Embedded player manages pause/resume. */ }
            .build()
    }

    fun setImmersiveSystemBars(hidden: Boolean) {
        val window = activity?.window ?: return
        val controller = WindowCompat.getInsetsController(window, rootView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hidden) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    fun applyOrientation(landscape: Boolean) {
        isLandscapeMode = landscape
        activity?.requestedOrientation = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    fun exitVideoFullscreen() {
        runCatching {
            customFullscreenCallback?.onCustomViewHidden()
        }
        customFullscreenView = null
        customFullscreenCallback = null
        setImmersiveSystemBars(false)
        applyOrientation(false)
    }

    fun safelyDetachAndDestroy(wv: WebView?) {
        if (wv == null) return
        runCatching {
            CookieManager.getInstance().flush()
            wv.stopLoading()
            wv.removeJavascriptInterface("StudyTubeBridge")
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
    }

    BackHandler {
        if (customFullscreenView != null) {
            exitVideoFullscreen()
            return@BackHandler
        }
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            applyOrientation(false)
            setImmersiveSystemBars(false)
            onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exitVideoFullscreen()
            runCatching { audioManager.abandonAudioFocusRequest(studyTubeAudioFocus) }
            safelyDetachAndDestroy(webViewRef)
            webViewRef = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (customFullscreenView == null) {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayCircle,
                                    contentDescription = null,
                                    tint = CyberMint,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "StudyTube",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    applyOrientation(false)
                                    setImmersiveSystemBars(false)
                                    onBack()
                                },
                                modifier = Modifier.testTag("studytube_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showHistoryDialog = true },
                                modifier = Modifier.testTag("studytube_history_button")
                            ) {
                                Icon(
                                    Icons.Filled.History,
                                    contentDescription = "History & Downloads",
                                    tint = CyberMint
                                )
                            }
                            IconButton(
                                onClick = { applyOrientation(!isLandscapeMode) },
                                modifier = Modifier.testTag("studytube_rotate_button")
                            ) {
                                Icon(
                                    Icons.Filled.ScreenRotation,
                                    contentDescription = "Rotate Screen",
                                    tint = ElectricCyan
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showMoreMenu = true },
                                    modifier = Modifier.testTag("studytube_more_button")
                                ) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Study Feed") },
                                        leadingIcon = { Icon(Icons.Filled.Home, contentDescription = null, tint = CyberMint) },
                                        onClick = {
                                            showMoreMenu = false
                                            val studyUrl = StudyTubeFilter.buildStudySearchUrl("", StudyTubeCategory.ALL_STUDY)
                                            currentUrl = studyUrl
                                            webViewRef?.loadUrl(studyUrl)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("YouTube Home") },
                                        leadingIcon = { Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = ElectricCyan) },
                                        onClick = {
                                            showMoreMenu = false
                                            currentUrl = YOUTUBE_HOME_URL
                                            webViewRef?.loadUrl(YOUTUBE_HOME_URL)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Library / Downloads") },
                                        leadingIcon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = CyberMint) },
                                        onClick = {
                                            showMoreMenu = false
                                            currentUrl = YOUTUBE_LIBRARY_URL
                                            webViewRef?.loadUrl(YOUTUBE_LIBRARY_URL)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("YouTube Account Sign-In") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, tint = ElectricCyan) },
                                        onClick = {
                                            showMoreMenu = false
                                            currentUrl = YOUTUBE_SIGN_IN_URL
                                            webViewRef?.loadUrl(YOUTUBE_SIGN_IN_URL)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Save Current Video Offline") },
                                        leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null, tint = CyberMint) },
                                        onClick = {
                                            showMoreMenu = false
                                            val activeUrl = webViewRef?.url ?: currentUrl
                                            val activeTitle = webViewRef?.title?.takeIf { it.isNotBlank() && !it.equals("YouTube", ignoreCase = true) }
                                                ?: "Saved Study Video"
                                            val entry = StudyTubeHistoryItem(
                                                title = activeTitle,
                                                url = activeUrl,
                                                isDownload = true
                                            )
                                            val updated = listOf(entry) + savedDownloads.filterNot { it.url == activeUrl }
                                            savedDownloads = updated
                                            saveStoredItems(context, KEY_DOWNLOADS_SAVED, updated)
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Saved to StudyTube Library & Downloads!")
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Reload Page") },
                                        leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            if (renderCrashCount >= 2) {
                                                renderCrashCount = 0
                                                webViewRecoveryKey++
                                            } else {
                                                webViewRef?.reload()
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (useSoftwareRendering) "Rendering: Software (Safe)" else "Rendering: Hardware (Fast)") },
                                        leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            useSoftwareRendering = !useSoftwareRendering
                                            webViewRecoveryKey++
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(
                                                    if (useSoftwareRendering) "Switched to Software rendering (prevents GPU rendernode errors)"
                                                    else "Switched to Hardware rendering"
                                                )
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add to Home Screen") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null, tint = CyberMint) },
                                        onClick = {
                                            showMoreMenu = false
                                            val pinned = StudyTubeShortcutHelper.requestPinStudyTubeShortcut(context)
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(
                                                    if (pinned) "StudyTube shortcut requested!" else "Auto-pinning unavailable on this launcher."
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyVoid)
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(NavyVoid)
            ) {
                if (blockedBannerMessage != null && customFullscreenView == null) {
                    Surface(
                        color = AlertCoral.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("studytube_blocked_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, tint = AlertCoral, modifier = Modifier.size(16.dp))
                            Text(
                                text = blockedBannerMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = AlertCoral,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { blockedBannerMessage = null }) {
                                Text("OK", color = AlertCoral)
                            }
                        }
                    }
                }

                if (isLoading && loadingProgress in 1..99 && renderCrashCount < 2 && customFullscreenView == null) {
                    LinearProgressIndicator(
                        progress = { loadingProgress / 100f },
                        color = CyberMint,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 2000.dp)
                        .align(Alignment.CenterHorizontally)
                ) {
                    if (renderCrashCount >= 2) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GuardianCard(glowAccent = AmberPulse) {
                                Text(
                                    text = "StudyTube Player Recovery",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmberPulse
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "The embedded video renderer stopped unexpectedly. Tap below to restore playback.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Start
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = {
                                        renderCrashCount = 0
                                        useSoftwareRendering = true
                                        webViewRecoveryKey++
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Restore StudyTube Player", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        key(webViewRecoveryKey) {
                            AndroidView(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("studytube_webview"),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        if (useSoftwareRendering || renderCrashCount > 0) {
                                            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                        }
                                        isSaveEnabled = true
                                        setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)

                                        val cookieManager = CookieManager.getInstance()
                                        cookieManager.setAcceptCookie(true)
                                        cookieManager.setAcceptThirdPartyCookies(this, true)

                                        // Acquire audio focus on a real player tap without consuming the touch.
                                        setOnTouchListener { _, event ->
                                            if (event.action == MotionEvent.ACTION_UP) {
                                                audioManager.requestAudioFocus(studyTubeAudioFocus)
                                            }
                                            false
                                        }

                                        settings.apply {
                                            javaScriptEnabled = true
                                            domStorageEnabled = true
                                            mediaPlaybackRequiresUserGesture = false
                                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                            javaScriptCanOpenWindowsAutomatically = true
                                            setSupportMultipleWindows(false)
                                            loadsImagesAutomatically = true
                                            allowContentAccess = true
                                            loadWithOverviewMode = true
                                            useWideViewPort = true
                                            builtInZoomControls = false
                                            displayZoomControls = false
                                            cacheMode = WebSettings.LOAD_DEFAULT
                                            val defaultUa = WebSettings.getDefaultUserAgent(ctx)
                                            userAgentString = defaultUa.replace("; wv)", ")").replace("; wv", "")
                                        }

                                        setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                                            runCatching {
                                                val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                                                val req = DownloadManager.Request(url.toUri()).apply {
                                                    setMimeType(mimeType)
                                                    addRequestHeader("User-Agent", userAgent)
                                                    CookieManager.getInstance().getCookie(url)?.let { ck ->
                                                        addRequestHeader("Cookie", ck)
                                                    }
                                                    setTitle(fileName)
                                                    setDescription("Downloaded from StudyTube")
                                                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                                                }
                                                val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                                                dm?.enqueue(req)
                                                val dlItem = StudyTubeHistoryItem(
                                                    title = fileName,
                                                    url = url,
                                                    isDownload = true
                                                )
                                                val updated = listOf(dlItem) + savedDownloads.filterNot { it.url == url }
                                                savedDownloads = updated
                                                saveStoredItems(ctx, KEY_DOWNLOADS_SAVED, updated)
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar("Downloading $fileName to Downloads folder")
                                                }
                                            }.onFailure { err ->
                                                Log.w(STUDYTUBE_TAG, "Download enqueue failed", err)
                                            }
                                        }

                                        val bridge = StudyTubeJsBridge(
                                            onShortsDetected = {
                                                blockedBannerMessage = "YouTube Shorts are blocked in StudyTube."
                                                loadUrl(StudyTubeFilter.buildStudySearchUrl("", StudyTubeCategory.ALL_STUDY))
                                            },
                                            onWatchTitle = { title, watchedUrl ->
                                                val resolvedUrl = watchedUrl.takeIf { it.startsWith("http") } ?: currentUrl
                                                currentUrl = resolvedUrl
                                                if (!StudyTubeFilter.isAllowedTitle(title)) {
                                                    blockedBannerMessage = "Blocked non-study video: \"${title.take(60)}\"."
                                                    stopLoading()
                                                    loadUrl(StudyTubeFilter.buildStudySearchUrl("", StudyTubeCategory.ALL_STUDY))
                                                } else {
                                                    blockedBannerMessage = null
                                                    val item = StudyTubeHistoryItem(title = title, url = resolvedUrl)
                                                    val updated = listOf(item) + watchHistory.filterNot { it.url == resolvedUrl }
                                                    watchHistory = updated.take(60)
                                                    saveStoredItems(ctx, KEY_WATCH_HISTORY, watchHistory)
                                                }
                                            }
                                        )
                                        addJavascriptInterface(bridge, "StudyTubeBridge")

                                        webChromeClient = object : WebChromeClient() {
                                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                loadingProgress = newProgress
                                                isLoading = newProgress < 100
                                            }

                                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                                if (view == null) {
                                                    callback?.onCustomViewHidden()
                                                    return
                                                }
                                                if (customFullscreenView != null) {
                                                    callback?.onCustomViewHidden()
                                                    return
                                                }
                                                customFullscreenView = view
                                                customFullscreenCallback = callback
                                                setImmersiveSystemBars(true)
                                                applyOrientation(true)
                                            }

                                            override fun onHideCustomView() {
                                                exitVideoFullscreen()
                                            }
                                        }

                                        webViewClient = object : WebViewClient() {
                                            override fun onRenderProcessGone(
                                                view: WebView?,
                                                detail: RenderProcessGoneDetail?
                                            ): Boolean {
                                                Log.w(
                                                    STUDYTUBE_TAG,
                                                    "WebView renderer exited (didCrash=${detail?.didCrash()}); recovering."
                                                )
                                                useSoftwareRendering = true
                                                safelyDetachAndDestroy(view)
                                                if (webViewRef === view) {
                                                    webViewRef = null
                                                }
                                                isLoading = false
                                                renderCrashCount += 1
                                                webViewRecoveryKey += 1
                                                return true
                                            }

                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean {
                                                val reqUrl = request?.url?.toString().orEmpty()
                                                if (reqUrl.isBlank()) return false
                                                if (!StudyTubeFilter.isAllowedNavigationUrl(reqUrl)) {
                                                    blockedBannerMessage = if (StudyTubeFilter.isShortsUrl(reqUrl)) {
                                                        "Shorts links are blocked in StudyTube."
                                                    } else {
                                                        "External app redirect blocked to keep playback inside StudyTube."
                                                    }
                                                    return true
                                                }
                                                return false
                                            }

                                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                                super.onPageStarted(view, url, favicon)
                                                val safeUrl = url.orEmpty()
                                                if (safeUrl.isNotBlank()) {
                                                    if (!StudyTubeFilter.isAllowedNavigationUrl(safeUrl)) {
                                                        blockedBannerMessage = "Blocked Shorts or external redirect in StudyTube."
                                                        view?.stopLoading()
                                                        view?.loadUrl(StudyTubeFilter.buildStudySearchUrl("", StudyTubeCategory.ALL_STUDY))
                                                    } else {
                                                        currentUrl = safeUrl
                                                    }
                                                }
                                            }

                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                super.onPageFinished(view, url)
                                                view?.evaluateJavascript(StudyTubeFilter.YOUTUBE_STUDY_INJECTION_JS, null)
                                            }

                                            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                                super.doUpdateVisitedHistory(view, url, isReload)
                                                val safeUrl = url.orEmpty()
                                                if (safeUrl.isNotBlank()) {
                                                    if (!StudyTubeFilter.isAllowedNavigationUrl(safeUrl)) {
                                                        blockedBannerMessage = "Blocked Shorts in StudyTube."
                                                        view?.loadUrl(StudyTubeFilter.buildStudySearchUrl("", StudyTubeCategory.ALL_STUDY))
                                                    } else {
                                                        currentUrl = safeUrl
                                                        view?.evaluateJavascript(StudyTubeFilter.YOUTUBE_STUDY_INJECTION_JS, null)
                                                    }
                                                }
                                            }
                                        }

                                        loadUrl(currentUrl)
                                        webViewRef = this
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Fullscreen Native YouTube Video Overlay (Underlying WebView stays alive — never reloads on rotate)
        customFullscreenView?.let { fsView ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            (fsView.parent as? ViewGroup)?.removeView(fsView)
                            if (useSoftwareRendering || renderCrashCount > 0) {
                                fsView.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                            }
                            addView(
                                fsView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    }
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = NavyVoid.copy(alpha = 0.65f)
                    ) {
                        IconButton(
                            onClick = { applyOrientation(!isLandscapeMode) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.ScreenRotation, contentDescription = "Rotate Video", tint = ElectricCyan)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = NavyVoid.copy(alpha = 0.65f)
                    ) {
                        IconButton(
                            onClick = { exitVideoFullscreen() },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.FullscreenExit, contentDescription = "Exit Fullscreen", tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    // Watch History & Downloads / Saved Lectures Dialog
    if (showHistoryDialog) {
        val formatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }
        val activeList = if (historyDialogTab == 0) watchHistory else savedDownloads
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "StudyTube Library",
                        style = MaterialTheme.typography.titleMedium,
                        color = CyberMint
                    )
                    TextButton(
                        onClick = {
                            if (historyDialogTab == 0) {
                                watchHistory = emptyList()
                                saveStoredItems(context, KEY_WATCH_HISTORY, emptyList())
                            } else {
                                savedDownloads = emptyList()
                                saveStoredItems(context, KEY_DOWNLOADS_SAVED, emptyList())
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = AlertCoral, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Clear", color = AlertCoral)
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TabRow(
                        selectedTabIndex = historyDialogTab,
                        containerColor = NavyVoid,
                        contentColor = CyberMint
                    ) {
                        Tab(
                            selected = historyDialogTab == 0,
                            onClick = { historyDialogTab = 0 },
                            text = { Text("Watch History (${watchHistory.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                        Tab(
                            selected = historyDialogTab == 1,
                            onClick = { historyDialogTab = 1 },
                            text = { Text("Downloads (${savedDownloads.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }

                    if (activeList.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (historyDialogTab == 0) {
                                    "No watch history yet. Lectures you open in StudyTube appear here automatically."
                                } else {
                                    "No saved videos or downloads yet. Tap Save Video in the menu or download a study resource."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(4.dp)
                        ) {
                            items(activeList) { item ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showHistoryDialog = false
                                            currentUrl = item.url
                                            webViewRef?.loadUrl(item.url)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = (if (item.isDownload) "Saved / Downloaded • " else "Watched • ") +
                                                    formatter.format(Date(item.timestampMillis)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (item.isDownload) CyberMint else ElectricCyan
                                            )
                                        }
                                        if (historyDialogTab == 0) {
                                            IconButton(
                                                onClick = {
                                                    val dlItem = item.copy(isDownload = true)
                                                    val updated = listOf(dlItem) + savedDownloads.filterNot { it.url == item.url }
                                                    savedDownloads = updated
                                                    saveStoredItems(context, KEY_DOWNLOADS_SAVED, updated)
                                                    coroutineScope.launch {
                                                        snackbarHostState.showSnackbar("Added to Saved & Downloads")
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Filled.Download, contentDescription = "Save offline link", tint = CyberMint)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showHistoryDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
