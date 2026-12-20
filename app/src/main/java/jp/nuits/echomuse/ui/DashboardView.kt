package jp.nuits.echomuse.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Environment
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import java.io.File
import java.io.IOException
import jp.nuits.echomuse.service.EchoMuseRuntime
import org.json.JSONObject

/**
 * Standby background that shows a user-editable HTML page.
 *
 * The page is /sdcard/echo-muse/dashboard/index.html, seeded once from the bundled copy, which is
 * also shown directly while the external file is missing or unreadable. Only these two local pages
 * may be opened, because they run with universal file access (needed to fetch weather and ICS data).
 */
@SuppressLint("ViewConstructor")
internal class DashboardView(context: Context) : FrameLayout(context) {
    private val dir = EchoMuseRuntime.dashboardHtml.dir
    private val index = EchoMuseRuntime.dashboardHtml.index
    private val config = File(dir, "config.js")
    private var web: WebView? = null
    private var loadedUrl = ""
    private var loadedStamp = ""
    private var state = ""
    private var caption = ""
    private var pageReady = false
    private var connected = false
    private var loadedOffline = false
    private var active = true

    init {
        setBackgroundColor(BACKDROP)
        seed()
        attachWeb()
    }

    /** Reloads when the page or its config was replaced. Called periodically by the activity. */
    fun checkForUpdate() {
        val web = web ?: return
        // A page loaded before layout would see a 0 x 0 viewport.
        if (web.width == 0 || web.height == 0) return
        val url = currentUrl()
        val stamp = currentStamp()
        if (url == loadedUrl && stamp == loadedStamp && !(loadedOffline && connected)) return
        Log.i(TAG, "Loading dashboard (external=${url != ASSET_URL})")
        pageReady = false
        loadedOffline = !connected
        loadedUrl = url
        loadedStamp = stamp
        // The old page fades out first, and onPageFinished fades the new one in.
        web.animate().alpha(0f).setDuration(if (web.url == null) 0L else FADE_MS).withEndAction {
            if (web.url == url) web.reload() else web.loadUrl(url)
        }.start()
    }

    /** Reloads even if the new file has the same size and time. onPageFinished resends the state. */
    fun reloadNow() {
        loadedStamp = ""
        checkForUpdate()
    }

    fun setState(pinnedNotice: String, nightDim: Boolean, linkConnected: Boolean) {
        val next = JSONObject()
            .put("pinnedNotice", pinnedNotice)
            .put("nightDim", nightDim)
            .put("linkConnected", linkConnected)
            .toString()
        if (next == state) return
        state = next
        connected = linkConnected
        // After a boot the page loads before Wi-Fi is up, and its next weather fetch may be far off.
        if (loadedOffline && connected) checkForUpdate() else pushState()
    }

    val available: Boolean get() = web != null

    /** Shows the conversation on the page, or fades it out when [active] is false. */
    fun setCaption(active: Boolean, userText: String = "", museText: String = "", speaking: Boolean = false, status: String = "") {
        val next = JSONObject()
            .put("userText", userText)
            .put("museText", museText)
            .put("speaking", speaking)
            .put("active", active)
            .put("status", status)
            .toString()
        if (next == caption) return
        caption = next
        pushCaption()
    }

    fun setActive(value: Boolean) {
        if (active == value) return
        active = value
        if (value) web?.onResume() else web?.onPause()
    }

    fun destroy() {
        val old = web ?: return
        web = null
        removeView(old)
        old.destroy()
    }

    private fun pushState() {
        if (!pageReady || state.isEmpty()) return
        web?.evaluateJavascript("if(typeof window.onEchoState==='function')window.onEchoState($state);", null)
    }

    private fun pushCaption() {
        if (!pageReady || caption.isEmpty()) return
        web?.evaluateJavascript("if(typeof window.onEchoCaption==='function')window.onEchoCaption($caption);", null)
    }

    // Pages may define their own captions; every other page gets the bundled panel.
    private val captionScript by lazy {
        context.assets.open("dashboard/caption.js").bufferedReader().use { it.readText() }
    }

    private fun currentUrl() = if (index.canRead()) "file://${index.absolutePath}" else ASSET_URL

    private fun currentStamp() = listOf(index, config).joinToString("|") { "${it.lastModified()}:${it.length()}" }

    private fun isDashboardFile(path: String): Boolean = try {
        val file = File(path).canonicalPath
        file.startsWith("/android_asset/dashboard/") || file.startsWith(dir.canonicalPath + "/")
    } catch (_: IOException) {
        false
    }

    private fun seed() {
        if (!Environment.isExternalStorageManager() || index.exists()) return
        try {
            dir.mkdirs()
            val temp = File(dir, "index.html.tmp")
            context.assets.open("dashboard/index.html").use { input ->
                temp.outputStream().use { input.copyTo(it) }
            }
            temp.renameTo(index)
        } catch (e: Exception) {
            Log.w(TAG, "Could not seed the dashboard: ${e.javaClass.simpleName}")
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("SetJavaScriptEnabled")
    private fun attachWeb() {
        val view = WebView(context)
        view.setBackgroundColor(BACKDROP)
        view.alpha = 0f
        view.isFocusable = false
        view.isVerticalScrollBarEnabled = false
        view.isHorizontalScrollBarEnabled = false
        view.overScrollMode = OVER_SCROLL_NEVER
        view.setOnLongClickListener { true }
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowFileAccessFromFileURLs = true
            allowUniversalAccessFromFileURLs = true
            allowContentAccess = false
            setGeolocationEnabled(false)
            useWideViewPort = true
            loadWithOverviewMode = true
            textZoom = 100
            setSupportZoom(false)
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest) =
                request.isForMainFrame && request.url.toString() != loadedUrl

            // The page may come from a remote command, so keep the app's own files (tokens) out of reach.
            override fun shouldInterceptRequest(v: WebView, request: WebResourceRequest): WebResourceResponse? {
                if (request.url.scheme != "file" || isDashboardFile(request.url.path.orEmpty())) return null
                return WebResourceResponse("text/plain", "utf-8", 403, "Forbidden", emptyMap(), "".byteInputStream())
            }

            override fun onPageFinished(v: WebView, url: String) {
                if (v !== web) return
                pageReady = true
                pushState()
                v.evaluateJavascript(captionScript, null)
                pushCaption()
                v.animate().alpha(1f).setDuration(FADE_MS).withEndAction(null).start()
            }

            // Without this, a renderer killed for memory would take the voice service down too.
            override fun onRenderProcessGone(v: WebView, detail: RenderProcessGoneDetail): Boolean {
                Log.w(TAG, "Dashboard renderer gone (crash=${detail.didCrash()})")
                if (v === web) {
                    destroy()
                    postDelayed({ if (isAttachedToWindow && web == null) attachWeb() }, 5_000L)
                }
                return true
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            // The calendar address is a secret, so no URL may reach logcat.
            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                val text = message.message().replace(URL_PATTERN, "<url>")
                Log.i(TAG, "console ${message.messageLevel()} line ${message.lineNumber()}: $text")
                return true
            }
        }
        addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        web = view
        loadedUrl = ""
        if (!active) view.onPause()
        view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (loadedUrl.isEmpty()) view.post { checkForUpdate() }
        }
    }

    private companion object {
        const val TAG = "EchoMuseDashboard"
        const val ASSET_URL = "file:///android_asset/dashboard/index.html"
        val BACKDROP = Color.rgb(0x0B, 0x10, 0x20)
        val URL_PATTERN = Regex("""\b[A-Za-z][A-Za-z0-9+.-]*://\S+""")
    }
}
