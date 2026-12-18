package com.animesfire.app

import android.annotation.SuppressLint
import android.app.ProgressDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Message
import android.provider.Settings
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
import androidx.core.content.FileProvider
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private var fullScreenView: View? = null
    private var fullScreenCallback: WebChromeClient.CustomViewCallback? = null
    private var originalSystemUiVisibility: Int = 0
    private var pendingUpdateApkUrl: String? = null
    private var updateDownloadInProgress = false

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
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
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
                } ?: return@Thread

                if (compareVersions(latestVersion, currentVersion) <= 0) return@Thread
                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("Atualização disponível")
                        .setMessage("Versão $latestVersion disponível. Instalada: $currentVersion.")
                        .setNegativeButton("Depois", null)
                        .setPositiveButton("Baixar") { _, _ ->
                            prepareUpdateInstall(apkUrl)
                        }
                        .show()
                }
            } catch (_: Exception) {
                // Updates are optional; failure must not affect app startup.
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        val apkUrl = pendingUpdateApkUrl ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (packageManager.canRequestPackageInstalls()) {
                pendingUpdateApkUrl = null
                downloadAndInstallUpdate(apkUrl)
            } else {
                pendingUpdateApkUrl = null
                showUpdateError("Permita a instalação de apps desconhecidos para continuar.")
            }
        }
    }

    private fun prepareUpdateInstall(apkUrl: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !packageManager.canRequestPackageInstalls()
        ) {
            pendingUpdateApkUrl = apkUrl
            AlertDialog.Builder(this)
                .setTitle("Permissão necessária")
                .setMessage("Ative “Permitir desta fonte” para baixar e instalar a atualização.")
                .setNegativeButton("Cancelar") { _, _ -> pendingUpdateApkUrl = null }
                .setPositiveButton("Abrir configurações") { _, _ ->
                    try {
                        val settingsIntent = Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:$packageName")
                        )
                        startActivity(settingsIntent)
                    } catch (error: ActivityNotFoundException) {
                        pendingUpdateApkUrl = null
                        showUpdateError("Não foi possível abrir as configurações de instalação.")
                    }
                }
                .show()
            return
        }
        downloadAndInstallUpdate(apkUrl)
    }

    private fun downloadAndInstallUpdate(apkUrl: String) {
        if (updateDownloadInProgress) return
        updateDownloadInProgress = true
        val progress = ProgressDialog(this).apply {
            setMessage("Baixando atualização...")
            setCancelable(false)
            show()
        }

        Thread {
            var downloadedApk: File? = null
            try {
                val updatesDirectory = File(cacheDir, "updates")
                if (!updatesDirectory.exists() && !updatesDirectory.mkdirs()) {
                    throw IOException("Não foi possível preparar o download.")
                }
                downloadedApk = File(updatesDirectory, "animesfire-update.apk")
                val connection = URL(apkUrl).openConnection() as HttpURLConnection
                connection.instanceFollowRedirects = true
                connection.connectTimeout = 20_000
                connection.readTimeout = 30_000
                connection.setRequestProperty("Accept", "application/vnd.android.package-archive")
                try {
                    if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                        throw IOException("O GitHub não conseguiu fornecer o APK.")
                    }
                    connection.inputStream.use { input ->
                        FileOutputStream(downloadedApk).use { output -> input.copyTo(output) }
                    }
                } finally {
                    connection.disconnect()
                }

                if (downloadedApk.length() < 4 ||
                    downloadedApk.inputStream().use { it.read() != 'P'.code || it.read() != 'K'.code }
                ) {
                    throw IOException("O arquivo baixado não é um APK válido.")
                }
                val archive = packageManager.getPackageArchiveInfo(downloadedApk.absolutePath, 0)
                    ?: throw IOException("Não foi possível validar o APK baixado.")
                if (archive.packageName != packageName) {
                    throw IOException("O APK não pertence ao AnimesFire.")
                }
                val installedVersion = packageManager.getPackageInfo(packageName, 0).versionCode
                if (archive.versionCode <= installedVersion) {
                    throw IOException("O APK baixado não é uma versão mais recente.")
                }
                val apkToInstall = downloadedApk
                    ?: throw IOException("O download não gerou um arquivo APK.")
                runOnUiThread {
                    progress.dismiss()
                    updateDownloadInProgress = false
                    launchApkInstaller(apkToInstall)
                }
            } catch (error: Exception) {
                downloadedApk?.delete()
                runOnUiThread {
                    progress.dismiss()
                    updateDownloadInProgress = false
                    showUpdateError(error.message ?: "Não foi possível baixar a atualização.")
                }
            }
        }.start()
    }

    private fun launchApkInstaller(apkFile: File) {
        try {
            val apkUri = FileProvider.getUriForFile(
                this,
                "$packageName.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(installIntent)
        } catch (error: ActivityNotFoundException) {
            showUpdateError("Não foi encontrado um instalador de pacotes neste dispositivo.")
        } catch (error: IllegalArgumentException) {
            showUpdateError(error.message ?: "Não foi possível abrir o APK.")
        }
    }

    private fun showUpdateError(message: String) {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this)
            .setTitle("Falha na atualização")
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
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
      let focusedDialog = null;
      function focusDialog() {
        const ds = dialogs();
        if (!ds.length) { focusedDialog = null; return; }
        const d = ds[ds.length - 1];
        if (d === focusedDialog) return;
        focusedDialog = d;
        const list = items(d);
        if (!list.length) { d.setAttribute('tabindex', '-1'); d.focus(); return; }
        list[0].focus();
      }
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
      const selector = 'a[href], button, [onclick], [role="button"], [role="menuitem"], [role="option"], [role="tab"], input:not([type="hidden"]), select, textarea, summary, iframe, video, [tabindex]:not([tabindex="-1"]), [class*="episode" i], [class*="episodio" i], [class*="ep-item" i], [class*="chapter" i], [class*="capitulo" i], [class*="season" i], [class*="temporada" i], [data-season], [data-episode]';
      const visible = el => !!(el && (el.offsetWidth || el.offsetHeight || el.getClientRects().length) && getComputedStyle(el).visibility !== 'hidden');
      const candidates = root => Array.from(root.querySelectorAll(selector)).filter(el => {
        if (!visible(el) || el.disabled || el.getAttribute('aria-hidden') === 'true') return false;
        if (!el.matches('a, button, input, select, textarea, summary, iframe, video') && el.tabIndex < 0) el.tabIndex = 0;
        return true;
      });
      const menus = () => Array.from(document.querySelectorAll('[aria-expanded="true"], [role="menu"], [role="listbox"], [role="menubar"], .dropdown-menu.show, .dropdown-menu.open, .submenu.show, .submenu.open')).filter(visible);
      function moveFocus(key, root) {
        const all = candidates(root);
        if (!all.length) return false;
        const active = document.activeElement;
        if (!active || active === document.body || !all.includes(active)) return false;
        const current = active.getBoundingClientRect();
        const cx = current.left + current.width / 2;
        const cy = current.top + current.height / 2;
        let best = null, bestScore = Infinity;
        all.forEach(el => {
          if (el === active) return;
          const rect = el.getBoundingClientRect();
          const dx = rect.left + rect.width / 2 - cx;
          const dy = rect.top + rect.height / 2 - cy;
          let primary, secondary;
          if (key === 'ArrowDown' && dy > 2) { primary = dy; secondary = Math.abs(dx); }
          else if (key === 'ArrowUp' && dy < -2) { primary = -dy; secondary = Math.abs(dx); }
          else if (key === 'ArrowRight' && dx > 2) { primary = dx; secondary = Math.abs(dy); }
          else if (key === 'ArrowLeft' && dx < -2) { primary = -dx; secondary = Math.abs(dy); }
          else return;
          const score = primary + secondary * 1.8;
          if (score < bestScore) { best = el; bestScore = score; }
        });
        if (!best) return false;
        best.focus();
        best.scrollIntoView({block:'nearest', inline:'nearest'});
        return true;
      }
      function focusEpisodeAfter(control) {
        const controlRect = control && control.getBoundingClientRect ? control.getBoundingClientRect() : null;
        if (controlRect) {
          const episodeCardSelector = 'a, button, [onclick], [role="button"], li, article, div';
          const episodeTitle = /^(?:ep\.?\s*\d+|epis[oó]dio\s*\d+|episode\s*\d+|cap[ií]tulo\s*\d+|chapter\s*\d+)\b/i;
          const episodeCards = Array.from(document.querySelectorAll(episodeCardSelector)).filter(el => {
            if (!visible(el) || el === control) return false;
            const rect = el.getBoundingClientRect();
            return rect.top >= controlRect.bottom - 8 &&
              rect.width > 100 &&
              episodeTitle.test((el.innerText || '').trim());
          }).filter(el => !Array.from(el.children).some(child =>
            episodeTitle.test((child.innerText || '').trim())
          ));
          if (episodeCards.length) {
            episodeCards.sort((a, b) => {
              const first = a.getBoundingClientRect();
              const second = b.getBoundingClientRect();
              return Math.abs(first.top - second.top) > 20
                ? first.top - second.top
                : first.left - second.left;
            });
            let episode = episodeCards[0];
            const clickTarget = episode.closest('a, button, [onclick], [role="button"]');
            if (clickTarget) episode = clickTarget;
            if (episode.tabIndex < 0) episode.tabIndex = 0;
            episode.focus();
            episode.scrollIntoView({block:'center', inline:'nearest'});
            return true;
          }
        }
        const episodeSelector = 'a[href], button, [onclick], [role="button"], [role="option"], li, [tabindex], [data-episode], [class*="ep-item" i], [class*="episode" i], [class*="episodio" i], [class*="chapter" i], [class*="capitulo" i]';
        const episodeContainers = Array.from(document.querySelectorAll('[id*="episode" i], [class*="episode" i], [id*="episodio" i], [class*="episodio" i], [id*="capitulo" i], [class*="capitulo" i], [id*="chapter" i], [class*="chapter" i], [id*="ep-list" i], [class*="ep-list" i]')).filter(visible);
        const episodeItems = episodeContainers.flatMap(container => Array.from(container.querySelectorAll(episodeSelector)).filter(el => visible(el) && !el.disabled));
        if (episodeItems.length) {
          const first = episodeItems.find(el => !el.matches('li') || !el.querySelector(episodeSelector)) || episodeItems[0];
          if (first.tabIndex < 0) first.tabIndex = 0;
          first.focus();
          first.scrollIntoView({block:'center', inline:'nearest'});
          return true;
        }
        if (!controlRect) return false;
        const nearby = candidates(document).filter(el => {
          const text = (el.innerText || el.getAttribute('aria-label') || '').trim();
          const rect = el.getBoundingClientRect();
          return rect.top >= controlRect.bottom - 8 && /epis[oó]dio|episode|cap[ií]tulo|chapter|^(ep\.?\s*)?\d+\b/i.test(text);
        });
        const fallback = nearby[0] || candidates(document).find(el => {
          const rect = el.getBoundingClientRect();
          return rect.top >= controlRect.bottom - 8 && rect.top < controlRect.bottom + window.innerHeight * 0.75;
        });
        if (!fallback) return false;
        fallback.focus();
        fallback.scrollIntoView({block:'center', inline:'nearest'});
        return true;
      }
      function isSeasonControl(el) {
        if (!el) return false;
        const text = ((el.innerText || el.value || el.getAttribute('aria-label') || '') + ' ' + (el.id || '') + ' ' + (el.className || '')).toLowerCase();
        return /temporada|season/.test(text);
      }
      document.addEventListener('change', function(e) {
        if (e.target && isSeasonControl(e.target)) {
          [250, 600, 1100].forEach(delay => setTimeout(() => focusEpisodeAfter(e.target), delay));
        }
      }, true);
      let seasonMenuControl = null;
      document.addEventListener('click', function(e) {
        const el = e.target && e.target.closest ? e.target.closest(selector) : null;
        if (!el) return;
        if (seasonMenuControl && el !== seasonMenuControl &&
            (menus().some(menu => menu.contains(el)) || isSeasonControl(el))) {
          const control = seasonMenuControl;
          seasonMenuControl = null;
          [250, 600, 1100].forEach(delay => setTimeout(() => focusEpisodeAfter(control), delay));
          return;
        }
        if (isSeasonControl(el)) {
          seasonMenuControl = el;
        }
      }, true);
      document.addEventListener('keydown', function(e) {
        const active = document.activeElement;
        if (active && active.tagName === 'SELECT') {
          if (e.key === 'ArrowDown' && isSeasonControl(active) && focusEpisodeAfter(active)) {
            e.preventDefault();
            e.stopPropagation();
          }
          return;
        }
        if (active && (active.tagName === 'INPUT' || active.tagName === 'TEXTAREA')) return;
        if (e.key === 'Enter' || e.key === ' ') {
          if (active && active.tagName === 'VIDEO') {
            e.preventDefault();
            if (active.paused) active.play().catch(() => {});
            else active.pause();
            return;
          }
          if (active && active.matches && active.matches(selector) && !active.matches('a, button, input, select, textarea, summary')) {
            e.preventDefault();
            e.stopPropagation();
            active.click();
          }
          return;
        }
        if (!['ArrowDown', 'ArrowUp', 'ArrowLeft', 'ArrowRight'].includes(e.key)) return;
        const openMenus = menus();
        if (openMenus.length && openMenus.some(menu => menu.contains(active))) {
          if (moveFocus(e.key, openMenus[openMenus.length - 1])) {
            e.preventDefault();
            e.stopPropagation();
            return;
          }
        }
        if (moveFocus(e.key, document)) {
          e.preventDefault();
          e.stopPropagation();
        }
      }, true);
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
