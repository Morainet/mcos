package com.morainet.mcos.android.demo.chat

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import com.morainet.mcos.android.demo.McosTheme
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.webHost
import com.morainet.mcos.android.demo.ui.McosToolbar
import com.morainet.mcos.android.demo.ui.McosToolbarBack
import com.morainet.mcos.android.demo.ui.McosToolbarButton

@Composable
internal fun rememberWebHandler(): UriHandler {
    val context = LocalContext.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return remember(context, dark) {
        object : UriHandler {
            override fun openUri(uri: String) {
                val target = if (uri.startsWith("http://", true)) "https://" + uri.substring(7) else uri
                if (webHost(target) == null) {
                    Toast.makeText(context, R.string.web_open_error, Toast.LENGTH_SHORT).show()
                    return
                }
                context.startActivity(Intent(context, WebPageActivity::class.java)
                    .putExtra("url", target).putExtra("dark", dark))
            }
        }
    }
}

/** Private reader in the current task. No browser intent or bridge to the agent. */
class WebPageActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra("url").orEmpty()
        if (webHost(url) == null) {
            finish()
            return
        }
        val dark = intent.getBooleanExtra("dark", false)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        setContent { McosTheme(dark) { WebPage(url, ::finish) } }
    }
}

@Composable
private fun WebPage(initial: String, close: () -> Unit) {
    var current by remember { mutableStateOf(initial) }
    var progress by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var browser by remember { mutableStateOf<WebView?>(null) }
    val back = {
        val view = browser
        if (view != null && view.canGoBack()) {
            failed = false
            view.goBack()
        } else close()
    }
    BackHandler(onBack = back)
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            McosToolbar(
                title = webHost(current),
                navigation = { McosToolbarBack(back) },
                actions = { McosToolbarButton(Icons.Default.Close, stringResource(R.string.dialog_close), close) },
            )
            Box(Modifier.fillMaxWidth().weight(1f)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            browser = this
                            settings.apply {
                                allowFileAccess = false
                                allowContentAccess = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                javaScriptEnabled = false
                                builtInZoomControls = true
                                displayZoomControls = false
                                useWideViewPort = true
                                loadWithOverviewMode = true
                            }
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                                    webHost(request.url.toString()) == null

                                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                    if (webHost(url) == null) {
                                        view.stopLoading()
                                        failed = true
                                    } else {
                                        current = url
                                        failed = false
                                    }
                                }

                                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                    if (request.isForMainFrame) failed = true
                                }

                                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, error: WebResourceResponse) {
                                    if (request.isForMainFrame) failed = true
                                }
                            }
                            loadUrl(initial)
                        }
                    },
                    onRelease = {
                        it.stopLoading()
                        it.webChromeClient = null
                        it.webViewClient = WebViewClient()
                        it.destroy()
                    },
                )
                if (failed) {
                    Surface(Modifier.fillMaxSize()) {
                        Box(contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(R.string.web_open_error))
                                TextButton(onClick = { failed = false; browser?.loadUrl(current) }) {
                                    Text(stringResource(R.string.web_reload))
                                }
                            }
                        }
                    }
                } else if (progress < 100) {
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
