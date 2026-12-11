package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.AiAccountEntity

private data class AiBookmark(val label: String, val url: String, val subtitle: String)

private val BUILT_IN_BOOKMARKS = listOf(
    AiBookmark("Claude", "https://claude.ai", "Anthropic Claude Web"),
    AiBookmark("Gemini", "https://gemini.google.com", "Google Gemini Web"),
    AiBookmark("ChatGPT", "https://chatgpt.com", "OpenAI ChatGPT Web"),
    AiBookmark("Doubao", "https://www.doubao.com", "Xiaodou / Doubao Web"),
    AiBookmark("Meta AI", "https://www.meta.ai", "Muse / Meta AI Web"),
    AiBookmark("DeepSeek", "https://chat.deepseek.com", "DeepSeek Chat")
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    targetUrl: String,
    activeAccount: AiAccountEntity?,
    cachedWebView: WebView?,
    onCacheWebView: (WebView?) -> Unit,
    onUrlChange: (String) -> Unit,
    onCloseBrowser: () -> Unit,
    onShowStatus: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var addressText by remember(targetUrl) { mutableStateOf(targetUrl) }
    var canGoBack by remember { mutableStateOf(cachedWebView?.canGoBack() == true) }
    var canGoForward by remember { mutableStateOf(cachedWebView?.canGoForward() == true) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var rendererCrashed by remember { mutableStateOf(false) }
    var webViewSessionKey by remember { mutableIntStateOf(0) }
    var lastLoadedUrl by remember(webViewSessionKey) { mutableStateOf(cachedWebView?.url.orEmpty()) }

    fun openInExternalBrowser(url: String) {
        if (url.isBlank()) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }.onFailure {
            onShowStatus("Tidak ada browser eksternal tersedia untuk membuka URL ini.")
        }
    }

    LaunchedEffect(targetUrl, activeAccount?.id, cachedWebView) {
        val view = cachedWebView ?: return@LaunchedEffect
        if (targetUrl.isBlank() || rendererCrashed) return@LaunchedEffect
        view.onResume()
        if (activeAccount != null && activeAccount.cookieData.isNotBlank() && targetUrl.startsWith("http")) {
            val cm = CookieManager.getInstance()
            activeAccount.cookieData.split(";").forEach { cookiePair ->
                if (cookiePair.isNotBlank()) {
                    cm.setCookie(targetUrl, cookiePair.trim())
                }
            }
            cm.flush()
        }
        if (lastLoadedUrl != targetUrl && view.url != targetUrl) {
            lastLoadedUrl = targetUrl
            view.loadUrl(targetUrl)
        }
    }

    BackHandler(enabled = canGoBack || targetUrl.isNotBlank()) {
        val view = cachedWebView
        if (view != null && view.canGoBack()) {
            view.goBack()
        } else if (targetUrl.isNotBlank()) {
            onUrlChange("")
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { cachedWebView?.let { if (it.canGoBack()) it.goBack() } },
                        enabled = canGoBack && !rendererCrashed && targetUrl.isNotBlank(),
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("browser_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                    IconButton(
                        onClick = { cachedWebView?.let { if (it.canGoForward()) it.goForward() } },
                        enabled = canGoForward && !rendererCrashed && targetUrl.isNotBlank(),
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("browser_forward_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Maju")
                    }
                    IconButton(
                        onClick = {
                            if (rendererCrashed) {
                                rendererCrashed = false
                                lastLoadedUrl = ""
                                webViewSessionKey++
                            } else {
                                cachedWebView?.reload()
                            }
                        },
                        enabled = targetUrl.isNotBlank(),
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("browser_reload_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Muat Ulang Halaman")
                    }

                    OutlinedTextField(
                        value = addressText,
                        onValueChange = { addressText = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        placeholder = { Text("Masukkan URL situs AI (https://...)") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                val trimmed = addressText.trim()
                                if (trimmed.isNotEmpty()) {
                                    val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                                        trimmed
                                    } else {
                                        "https://$trimmed"
                                    }
                                    rendererCrashed = false
                                    onUrlChange(normalized)
                                }
                            }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("browser_address_input")
                    )

                    if (targetUrl.isNotBlank()) {
                        IconButton(
                            onClick = { openInExternalBrowser(targetUrl) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Buka di Browser Eksternal")
                        }
                    }

                    IconButton(
                        onClick = {
                            cachedWebView?.apply {
                                stopLoading()
                                onPause()
                                loadUrl("about:blank")
                            }
                            rendererCrashed = false
                            lastLoadedUrl = ""
                            onUrlChange("")
                            onCloseBrowser()
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("browser_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup Browser")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeAccount != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Sesi: ${activeAccount.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(end = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(BUILT_IN_BOOKMARKS) { bm ->
                            AssistChip(
                                onClick = {
                                    addressText = bm.url
                                    rendererCrashed = false
                                    onUrlChange(bm.url)
                                },
                                label = { Text(bm.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        if (isLoading && loadProgress in 1..99 && targetUrl.isNotBlank()) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                targetUrl.isBlank() -> {
                    BrowserHomeGrid(
                        activeAccount = activeAccount,
                        onOpenUrl = { url ->
                            addressText = url
                            rendererCrashed = false
                            onUrlChange(url)
                        }
                    )
                }

                rendererCrashed -> {
                    BrowserCrashRecoveryCard(
                        url = targetUrl,
                        onReload = {
                            rendererCrashed = false
                            lastLoadedUrl = ""
                            webViewSessionKey++
                        },
                        onOpenExternal = { openInExternalBrowser(targetUrl) },
                        onResetHome = {
                            rendererCrashed = false
                            lastLoadedUrl = ""
                            onUrlChange("")
                        }
                    )
                }

                else -> {
                    key(webViewSessionKey) {
                        AndroidView(
                            factory = { ctx ->
                                val existing = cachedWebView
                                if (existing != null) {
                                    (existing.parent as? ViewGroup)?.removeView(existing)
                                    existing.onResume()
                                    existing
                                } else {
                                    WebView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                                            settings.safeBrowsingEnabled = false
                                        }
                                        settings.javaScriptEnabled = true
                                        settings.javaScriptCanOpenWindowsAutomatically = false
                                        settings.domStorageEnabled = true
                                        settings.databaseEnabled = false
                                        settings.allowFileAccess = false
                                        settings.allowContentAccess = false
                                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                                        settings.mediaPlaybackRequiresUserGesture = true
                                        settings.useWideViewPort = true
                                        settings.loadWithOverviewMode = true
                                        settings.setSupportZoom(true)
                                        settings.builtInZoomControls = true
                                        settings.displayZoomControls = false

                                        val cookieManager = CookieManager.getInstance()
                                        cookieManager.setAcceptCookie(true)
                                        cookieManager.setAcceptThirdPartyCookies(this, true)

                                        webViewClient = object : WebViewClient() {
                                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                                isLoading = true
                                                if (!url.isNullOrBlank() && url != "about:blank") {
                                                    addressText = url
                                                }
                                                canGoBack = view?.canGoBack() == true
                                                canGoForward = view?.canGoForward() == true
                                            }

                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                isLoading = false
                                                canGoBack = view?.canGoBack() == true
                                                canGoForward = view?.canGoForward() == true
                                                CookieManager.getInstance().flush()
                                            }

                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean = false

                                            override fun onRenderProcessGone(
                                                view: WebView?,
                                                detail: RenderProcessGoneDetail?
                                            ): Boolean {
                                                isLoading = false
                                                if (view != null) {
                                                    view.stopLoading()
                                                    (view.parent as? ViewGroup)?.removeView(view)
                                                    view.destroy()
                                                }
                                                onCacheWebView(null)
                                                rendererCrashed = true
                                                onShowStatus("Renderer WebView terhenti. Gunakan Muat Ulang atau Browser Eksternal.")
                                                return true
                                            }
                                        }

                                        webChromeClient = object : WebChromeClient() {
                                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                loadProgress = newProgress
                                            }
                                        }

                                        setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                                            runCatching {
                                                val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                                                val request = DownloadManager.Request(Uri.parse(url)).apply {
                                                    setMimeType(mimetype)
                                                    addRequestHeader("User-Agent", userAgent)
                                                    val cookies = CookieManager.getInstance().getCookie(url)
                                                    if (!cookies.isNullOrBlank()) {
                                                        addRequestHeader("Cookie", cookies)
                                                    }
                                                    setTitle(fileName)
                                                    setDescription("Mengunduh melalui Browser Internal DL Ruang Manager")
                                                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                                                    } else {
                                                        setDestinationInExternalFilesDir(ctx, Environment.DIRECTORY_DOWNLOADS, fileName)
                                                    }
                                                }
                                                val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                                dm.enqueue(request)
                                                onShowStatus("Mengunduh \"$fileName\" ke folder Download.")
                                            }.onFailure { err ->
                                                onShowStatus("Unduhan gagal: ${err.localizedMessage}")
                                            }
                                        }

                                        onCacheWebView(this)
                                    }
                                }
                            },
                            onRelease = { view ->
                                // Keep WebView instance cached across tab switches instead of destroying mid-flight
                                view.onPause()
                                (view.parent as? ViewGroup)?.removeView(view)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserHomeGrid(
    activeAccount: AiAccountEntity?,
    onOpenUrl: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Browser Internal DL Ruang", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Buka situs AI langsung dengan isolasi cookie sesi dan dukungan unduhan ke folder Download Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (activeAccount != null && activeAccount.provider.supportsWebView) {
                        Button(
                            onClick = {
                                onOpenUrl(activeAccount.endpointOrUrl.ifBlank { activeAccount.provider.defaultUrl })
                            }
                        ) {
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Buka Sesi ${activeAccount.name}")
                        }
                    }
                }
            }
        }

        item {
            Text("Pintasan Situs AI Populer", style = MaterialTheme.typography.titleSmall)
        }

        items(BUILT_IN_BOOKMARKS) { bm ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenUrl(bm.url) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(bm.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${bm.subtitle} • ${bm.url}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.OpenInBrowser, contentDescription = "Buka ${bm.label}", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun BrowserCrashRecoveryCard(
    url: String,
    onReload: () -> Unit,
    onOpenExternal: () -> Unit,
    onResetHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "Proses Renderer WebView Terhenti",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Halaman \"$url\" melebihi batas memori atau akselerasi grafis emulator tidak tersedia. Aplikasi tetap aktif dan dapat memuat ulang atau membuka di browser sistem.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onReload) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Muat Ulang")
                    }
                    OutlinedButton(onClick = onOpenExternal) {
                        Text("Browser Sistem")
                    }
                }
                OutlinedButton(onClick = onResetHome) {
                    Text("Beranda Browser")
                }
            }
        }
    }
}
