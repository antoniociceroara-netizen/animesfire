package com.animesfire.app

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private var fullScreenView: View? = null
    private var fullScreenCallback: WebChromeClient.CustomViewCallback? = null
    private var originalSystemUiVisibility: Int = 0

    private val blockedAdHosts = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "adservice.google.com",
        "googleadservices.com",
        "googletagmanager.com",
        "googletagservices.com",
        "adnxs.com",
        "adsrvr.org",
        "adform.net",
        "adroll.com",
        "advertising.com",
        "adcolony.com",
        "appnexus.com",
        "criteo.com",
        "moatads.com",
        "pubmatic.com",
        "rubiconproject.com",
        "casalemedia.com",
        "contextweb.com",
        "openx.net",
        "adskeeper.co",
        "adcash.com",
        "exoclick.com",
        "juicyads.com",
        "popads.net",
        "propellerads.com",
        "hilltopads.net",
        "mgid.com",
        "taboola.com",
        "outbrain.com",
        "revcontent.com",
        "vidoomy.com",
        "betweendigital.com",
        "smartadserver.com",
        "serving-sys.com",
        "scorecardresearch.com",
        "doubleverify.com",
        "3lift.com",
        "sovrn.com"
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
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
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

                    // Keep all web navigation inside the app, including external websites.
                    if (isBlockedAdUrl(uri)) return true
                    return uri.scheme !in setOf("http", "https")
                }

                @Suppress("DEPRECATION")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                    val uri = Uri.parse(url ?: return true)
                    val host = uri.host?.lowercase()
                    if (host != null && isBlockedAdHost(host)) return true
                    if (isBlockedAdUrl(uri)) return true
                    return uri.scheme !in setOf("http", "https")
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(tvDialogFocusScript, null)
                    view?.evaluateJavascript(adBlockScript, null)
                    view?.evaluateJavascript(tvDpadScript, null)
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest
                ): WebResourceResponse? {
                    val uri = request.url
                    val host = uri.host?.lowercase() ?: return null
                    return if (isBlockedAdHost(host) || isBlockedAdUrl(uri)) {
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
                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?
                ): Boolean {
                    if (!isUserGesture) return false
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    val popup = WebView(this@MainActivity).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.setSupportMultipleWindows(false)
                        webViewClient = object : WebViewClient() {
                            private fun forward(view: WebView?, uri: Uri): Boolean {
                                val host = uri.host?.lowercase()
                                if ((host != null && isBlockedAdHost(host)) || isBlockedAdUrl(uri)) {
                                    view?.post { view.destroy() }
                                    return true
                                }
                                if (uri.scheme == "http" || uri.scheme == "https") {
                                    webView.loadUrl(uri.toString())
                                }
                                view?.post { view.destroy() }
                                return true
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest
                            ): Boolean = forward(view, request.url)

                            @Suppress("DEPRECATION")
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                url: String?
                            ): Boolean {
                                val target = url ?: return true
                                return forward(view, Uri.parse(target))
                            }

                            override fun onPageStarted(
                                view: WebView?,
                                url: String?,
                                favicon: android.graphics.Bitmap?
                            ) {
                                super.onPageStarted(view, url, favicon)
                                val uri = Uri.parse(url ?: return)
                                if (uri.scheme == "http" || uri.scheme == "https") {
                                    webView.loadUrl(uri.toString())
                                    view?.stopLoading()
                                    view?.post { view.destroy() }
                                }
                            }
                        }
                    }
                    transport.webView = popup
                    resultMsg.sendToTarget()
                    return true
                }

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

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        setContentView(webView)
        webView.requestFocus(View.FOCUS_DOWN)
        if (savedInstanceState == null) {
            webView.loadUrl("https://animefire.one/")
        } else {
            webView.restoreState(savedInstanceState)
        }
        checkForUpdate()
    }

    private fun checkForUpdate() {
        Thread {
            try {
                val connection = URL(
                    "https://api.github.com/repos/antoniociceroara-netizen/animesfire/releases/latest"
                ).openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000

                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@Thread
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val release = JSONObject(response)
                val latestVersion = release.optString("tag_name").removePrefix("v")
                val currentVersion = packageManager.getPackageInfo(packageName, 0).versionName ?: "0"
                val apkUrl = release.optJSONArray("assets")?.let { assets ->
                    (0 until assets.length())
                        .mapNotNull { assets.optJSONObject(it) }
                        .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
                        ?.optString("browser_download_url")
                        ?.takeIf { it.isNotBlank() }
                } ?: release.optString("html_url")

                if (compareVersions(latestVersion, currentVersion) <= 0) return@Thread
                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("Atualização disponível")
                        .setMessage("Versão $latestVersion disponível. Instalada: $currentVersion.")
                        .setNegativeButton("Depois", null)
                        .setPositiveButton("Baixar") { _, _ ->
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)))
                        }
                        .show()
                }
            } catch (_: Exception) {
                // Updates are optional; failure must not affect app startup.
            }
        }.start()
    }

    private fun compareVersions(left: String, right: String): Int {
        val leftParts = left.split('.', '-', '_').mapNotNull { it.toIntOrNull() }
        val rightParts = right.split('.', '-', '_').mapNotNull { it.toIntOrNull() }
        val size = maxOf(leftParts.size, rightParts.size)
        for (index in 0 until size) {
            val difference = leftParts.getOrElse(index) { 0 } - rightParts.getOrElse(index) { 0 }
            if (difference != 0) return difference
        }
        return 0
    }

    private val tvDialogFocusScript = """(function() {
      if (window.__animeFireTvFocusInstalled) return;
      window.__animeFireTvFocusInstalled = true;
      const selector = 'button, [role="button"], a[href], input:not([type="hidden"]), select, textarea, [tabindex]:not([tabindex="-1"])';
      const visible = el => !!(el && (el.offsetWidth || el.offsetHeight || el.getClientRects().length) && getComputedStyle(el).visibility !== 'hidden');
      const dialogs = () => Array.from(document.querySelectorAll('[role="dialog"], [aria-modal="true"], dialog[open], .modal.show, .modal[style*="display: block"]')).filter(visible);
      const items = dialog => Array.from(dialog.querySelectorAll(selector)).filter(el => visible(el) && !el.disabled && el.getAttribute('aria-hidden') !== 'true');
      function focusDialog() {
        const ds = dialogs();
        if (!ds.length) return;
        const d = ds[ds.length - 1];
        const list = items(d);
        if (!list.length) { d.setAttribute('tabindex', '-1'); d.focus(); return; }
        if (!d.contains(document.activeElement)) list[0].focus();
      }
      document.addEventListener('keydown', function(e) {
        const ds = dialogs();
        if (!ds.length) return;
        const d = ds[ds.length - 1], list = items(d);
        if (!list.length) return;
        let i = list.indexOf(document.activeElement);
        if (e.key === 'ArrowDown' || e.key === 'ArrowRight') {
          e.preventDefault(); e.stopPropagation(); list[(i + 1 + list.length) % list.length].focus();
        } else if (e.key === 'ArrowUp' || e.key === 'ArrowLeft') {
          e.preventDefault(); e.stopPropagation(); list[(i <= 0 ? list.length : i) - 1].focus();
        } else if (e.key === 'Enter' || e.key === ' ') {
          if (i >= 0) { e.preventDefault(); e.stopPropagation(); list[i].click(); }
        }
      }, true);
      new MutationObserver(focusDialog).observe(document.documentElement, {subtree:true, childList:true, attributes:true, attributeFilter:['class','style','open','aria-hidden','aria-modal']});
      setTimeout(focusDialog, 250);
      setTimeout(focusDialog, 1000);
    })();"""

    private val adBlockScript = """(function() {
      if (window.__animeFireAdBlockInstalled) return;
      window.__animeFireAdBlockInstalled = true;
      const blocked = /(doubleclick|googlesyndication|googleadservices|adservice|adnxs|adsrvr|adform|adroll|advertising|adcolony|appnexus|criteo|moatads|pubmatic|rubiconproject|casalemedia|contextweb|openx|adskeeper|adcash|exoclick|juicyads|popads|propellerads|hilltopads|mgid|taboola|outbrain|revcontent|vidoomy|betweendigital|smartadserver|serving-sys|scorecardresearch|doubleverify|3lift|sovrn)/i;
      window.open = function(url) {
        if (!url) return null;
        try {
          const u = new URL(url, location.href);
          if (blocked.test(u.hostname) || blocked.test(u.pathname)) return null;
        } catch (_) {}
        return null;
      };
      function removeAds() {
        document.querySelectorAll('iframe, [class], [id]').forEach(el => {
          const text = ((el.id || '') + ' ' + (el.className && el.className.baseVal ? el.className.baseVal : el.className || '')).toLowerCase();
          if (/(^|[-_])(ad|ads|adsbox|advert|banner|sponsor|pop(ad)?)([-_]|$)/i.test(text)) {
            if (el.tagName !== 'IFRAME' || el.src === '' || blocked.test(el.src)) el.remove();
          }
        });
        document.querySelectorAll('a[href]').forEach(a => {
          try {
            const u = new URL(a.href, location.href);
            if (blocked.test(u.hostname) || blocked.test(u.pathname)) {
              a.addEventListener('click', e => { e.preventDefault(); e.stopPropagation(); }, true);
            }
          } catch (_) {}
        });
      }
      removeAds();
      new MutationObserver(removeAds).observe(document.documentElement, {subtree:true, childList:true});
    })();"""

    private val tvDpadScript = """(function() {
      if (window.__animeFireDpadInstalled) return;
      window.__animeFireDpadInstalled = true;
      const selector = 'a[href], button, [role="button"], [role="menuitem"], [role="option"], input:not([type="hidden"]), select, textarea, summary, [tabindex]:not([tabindex="-1"])';
      const visible = el => !!(el && (el.offsetWidth || el.offsetHeight || el.getClientRects().length) && getComputedStyle(el).visibility !== 'hidden');
      window.__animeFireHandleDpad = function(action) {
        const menuRoots = Array.from(document.querySelectorAll('[role="menu"], [role="listbox"], [role="menubar"], .dropdown-menu.show, .dropdown-menu.open, .menu.open, .submenu.open')).filter(visible);
        const dialogRoots = Array.from(document.querySelectorAll('[role="dialog"], [aria-modal="true"], dialog[open], .modal.show, .modal[style*="display: block"]')).filter(visible);
        let root = menuRoots.length ? menuRoots[menuRoots.length - 1] : (dialogRoots.length ? dialogRoots[dialogRoots.length - 1] : document);
        let items = Array.from(root.querySelectorAll(selector)).filter(el => visible(el) && !el.disabled && el.getAttribute('aria-hidden') !== 'true');
        if (!items.length && root !== document) {
          items = Array.from(document.querySelectorAll(selector)).filter(el => visible(el) && !el.disabled);
        }
        if (!items.length) return;
        let index = items.indexOf(document.activeElement);
        if (action === 'activate') {
          if (index >= 0) {
            items[index].click();
          } else {
            items[0].focus();
          }
          return;
        }
        if (action === 'next') index = (index + 1 + items.length) % items.length;
        if (action === 'previous') index = (index <= 0 ? items.length : index) - 1;
        items[index].focus();
        items[index].scrollIntoView({block:'center', inline:'nearest'});
      };
      const focusObserver = new MutationObserver(() => {
        const roots = Array.from(document.querySelectorAll('[role="menu"], [role="listbox"], [role="dialog"], [aria-modal="true"], dialog[open], .dropdown-menu.show, .modal.show')).filter(visible);
        if (!roots.length) return;
        const root = roots[roots.length - 1];
        const items = Array.from(root.querySelectorAll('[role="menuitem"], [role="option"], a[href], button, [tabindex]:not([tabindex="-1"])')).filter(visible);
        if (items.length && !root.contains(document.activeElement)) items[0].focus();
      });
      focusObserver.observe(document.documentElement, {subtree:true, childList:true, attributes:true, attributeFilter:['class','style','open','aria-hidden','aria-modal','role']});
    })();"""

    private fun isBlockedAdUrl(uri: Uri): Boolean {
        val path = uri.path?.lowercase().orEmpty()
        val query = uri.encodedQuery?.lowercase().orEmpty()
        val adPathPattern = Regex("(?:^|/)(?:ad[sx]?|advert|ads-banner|popunder|popup)(?:[-_/]|$)")
        return adPathPattern.containsMatchIn(path) || adPathPattern.containsMatchIn(query)
    }

    private fun isBlockedAdHost(host: String): Boolean =
        blockedAdHosts.any { blocked -> host == blocked || host.endsWith(".$blocked") }

    private fun hideFullScreen() {
        val view = fullScreenView ?: return
        fullScreenView = null
        (view.parent as? ViewGroup)?.removeView(view)
        setContentView(webView)
        window.decorView.systemUiVisibility = originalSystemUiVisibility
        fullScreenCallback?.onCustomViewHidden()
        fullScreenCallback = null
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!::webView.isInitialized || fullScreenView != null) {
            return super.dispatchKeyEvent(event)
        }
        if (event.action != KeyEvent.ACTION_DOWN) return true

        val action = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_LEFT -> "previous"
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_RIGHT -> "next"
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER -> "activate"
            else -> null
        }
        if (action != null) {
            webView.evaluateJavascript("__animeFireHandleDpad('$action')", null)
            return true
        }
        return super.dispatchKeyEvent(event)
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
