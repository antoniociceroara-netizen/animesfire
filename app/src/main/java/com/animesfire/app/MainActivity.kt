package com.animesfire.app

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import java.io.ByteArrayInputStream

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private var fullScreenView: View? = null
    private var fullScreenCallback: WebChromeClient.CustomViewCallback? = null
    private var originalSystemUiVisibility: Int = 0

    private val siteHost = "animefire.one"
    private val blockedAdHosts = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "adservice.google.com",
        "popads.net",
        "propellerads.com",
        "exoclick.com",
        "juicyads.com",
        "hilltopads.net",
        "mgid.com",
        "taboola.com",
        "outbrain.com"
    )

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            // Keep the WebView eligible to receive focus from Android TV remotes.
            isFocusable = true
            isFocusableInTouchMode = true
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = true
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                setSupportMultipleWindows(false)
                javaScriptCanOpenWindowsAutomatically = false
                loadsImagesAutomatically = true
                userAgentString = userAgentString.replace("; wv", "")
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest
                ): Boolean {
                    val uri = request.url
                    val host = uri.host?.lowercase() ?: return true

                    // Do not interfere with iframe/player resources.
                    if (!request.isForMainFrame) return false
                    if (isBlockedAdHost(host)) return true
                    if (isSiteHost(host) && uri.scheme == "https") return false

                    // External links are opened outside the app, not trapped in the wrapper.
                    openExternal(uri)
                    return true
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest
                ): WebResourceResponse? {
                    val host = request.url.host?.lowercase() ?: return null
                    return if (isBlockedAdHost(host)) {
                        WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            204,
                            "No Content",
                            emptyMap(),
                            ByteArrayInputStream(ByteArray(0))
                        )
                    } else {
                        super.shouldInterceptRequest(view, request)
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                    if (fullScreenView != null) {
                        callback.onCustomViewHidden()
                        return
                    }
                    fullScreenView = view
                    fullScreenCallback = callback
                    originalSystemUiVisibility = window.decorView.systemUiVisibility
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    setContentView(view)
                    window.decorView.systemUiVisibility = (
                        View.SYSTEM_UI_FLAG_FULLSCREEN
                            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        )
                }

                override fun onHideCustomView() {
                    hideFullScreen()
                }
            }
        }

        setContentView(webView)
        webView.requestFocus(View.FOCUS_DOWN)
        if (savedInstanceState == null) {
            webView.loadUrl("https://animefire.one/")
        } else {
            webView.restoreState(savedInstanceState)
        }
    }

    private fun isSiteHost(host: String): Boolean =
        host == siteHost || host.endsWith(".$siteHost")

    private fun isBlockedAdHost(host: String): Boolean =
        blockedAdHosts.any { blocked -> host == blocked || host.endsWith(".$blocked") }

    private fun openExternal(uri: Uri) {
        if (uri.scheme !in setOf("http", "https", "mailto", "tel")) return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            // No compatible app installed; keep the wrapper open.
        }
    }

    private fun hideFullScreen() {
        val view = fullScreenView ?: return
        fullScreenView = null
        (view.parent as? ViewGroup)?.removeView(view)
        setContentView(webView)
        window.decorView.systemUiVisibility = originalSystemUiVisibility
        fullScreenCallback?.onCustomViewHidden()
        fullScreenCallback = null
    }

    @Deprecated("Deprecated in Android API; retained for compatibility with API 24+")
    override fun onBackPressed() {
        if (fullScreenView != null) {
            hideFullScreen()
        } else if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::webView.isInitialized) webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.apply {
                stopLoading()
                webChromeClient = null
                webViewClient = WebViewClient()
                destroy()
            }
        }
        super.onDestroy()
    }
}
