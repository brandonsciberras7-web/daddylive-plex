package com.example.daddylivetv

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import org.json.JSONArray
import java.net.URI

/** TV-first channel browser. Playback uses the website, not a stream extractor. */
class MainActivity : Activity() {
    private val source = "https://daddylive.app/channels"
    private val bg = Color.rgb(11, 17, 29)
    private val panel = Color.rgb(24, 34, 52)
    private val accent = Color.rgb(35, 182, 191)
    private val channels = mutableListOf<Channel>()
    private val prefs by lazy { getSharedPreferences("tv", MODE_PRIVATE) }
    private lateinit var root: FrameLayout
    private lateinit var content: LinearLayout
    private var browser: WebView? = null
    private var scanner: WebView? = null
    private var filter = "Home"
    private var query = ""
    private var scanning = false
    private val categories = listOf("Home", "Favorites", "Sports", "Football", "Basketball", "Motorsport", "News", "Entertainment", "International", "Other")

    data class Channel(val title: String, val url: String, val category: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        root = FrameLayout(this).apply { setBackgroundColor(bg) }
        setContentView(root)
        drawHome()
        discover()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun label(text: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER_VERTICAL
    }
    private fun card(text: String, click: () -> Unit): TextView = label(text, 17f, Color.WHITE, true).apply {
        setBackgroundColor(panel)
        setPadding(dp(18), dp(12), dp(18), dp(12))
        isFocusable = true; isFocusableInTouchMode = false
        setOnFocusChangeListener { _, focused ->
            setBackgroundColor(if (focused) accent else panel)
            scaleX = if (focused) 1.05f else 1f
            scaleY = if (focused) 1.05f else 1f
        }
        setOnClickListener { click() }
    }
    private fun drawHome() {
        browser?.let { root.removeView(it); it.destroy(); browser = null }
        root.removeAllViews()
        val layout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(layout, FrameLayout.LayoutParams(-1, -1))
        val sidebar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(32), dp(14), dp(24)); setBackgroundColor(Color.rgb(15, 23, 38)) }
        layout.addView(sidebar, LinearLayout.LayoutParams(dp(220), -1))
        sidebar.addView(label("◈  DADDYLIVE", 21f, accent, true), LinearLayout.LayoutParams(-1, dp(68)))
        categories.forEach { category ->
            val item = card((if (category == filter) "▸  " else "   ") + category) { filter = category; drawHome() }
            val lp = LinearLayout.LayoutParams(-1, dp(45)).apply { bottomMargin = dp(6) }
            sidebar.addView(item, lp)
        }
        sidebar.addView(card("↻  Refresh channels") { discover() }, LinearLayout.LayoutParams(-1, dp(55)))
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(35), dp(28), dp(35), dp(16)) }
        layout.addView(content, LinearLayout.LayoutParams(0, -1, 1f))
        content.addView(label("LIVE TV  /  $filter", 27f, Color.WHITE, true), LinearLayout.LayoutParams(-1, dp(54)))
        val search = EditText(this).apply {
            hint = "Search channels (select to type)"; setSingleLine(true); setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY); setBackgroundColor(panel); setPadding(dp(15), 0, dp(15), 0)
            setText(query)
            setOnEditorActionListener { _, _, _ -> query = text.toString(); drawHome(); true }
        }
        content.addView(search, LinearLayout.LayoutParams(-1, dp(52)))
        val status = when {
            scanning -> "Loading channel directory…"
            channels.isEmpty() -> "No channel list loaded. Choose Open website below, or Refresh channels."
            else -> "${channels.size} channels discovered  •  OK to play  •  Long press OK to favorite"
        }
        content.addView(label(status, 14f, Color.LTGRAY), LinearLayout.LayoutParams(-1, dp(46)))
        val open = card("▶  Open original channel directory") { play(source) }
        content.addView(open, LinearLayout.LayoutParams(-1, dp(54)))
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val grid = android.widget.GridLayout(this).apply { columnCount = 4; setPadding(dp(3), dp(20), dp(3), dp(20)) }
        scroll.addView(grid)
        content.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val shown = channels.filter {
            (filter == "Home" || (filter == "Favorites" && favorite(it.url)) || it.category == filter) &&
                (query.isBlank() || it.title.contains(query, true))
        }.take(250)
        shown.forEach { ch ->
            val tile = card("◉\n\n${ch.title.take(46)}\n\n${if (favorite(ch.url)) "★  " else ""}${ch.category}") { play(ch.url) }
            tile.gravity = Gravity.CENTER
            tile.setOnLongClickListener { toggleFavorite(ch.url); drawHome(); true }
            val width = (resources.displayMetrics.widthPixels - dp(220 + 70 + 45)) / 4
            grid.addView(tile, android.widget.GridLayout.LayoutParams().apply {
                this.width = width.coerceAtLeast(dp(125)); height = dp(155)
                setMargins(dp(6), dp(6), dp(6), dp(6))
            })
        }
    }

    private fun favorite(url: String) = prefs.getStringSet("favorites", emptySet())?.contains(url) == true
    private fun toggleFavorite(url: String) {
        val saved = prefs.getStringSet("favorites", emptySet())!!.toMutableSet()
        if (!saved.add(url)) saved.remove(url)
        prefs.edit().putStringSet("favorites", saved).apply()
    }

    private fun discover() {
        if (scanning) return
        scanning = true; drawHome()
        scanner?.destroy()
        scanner = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.userAgentString = settings.userAgentString.replace("; wv", "")
            addJavascriptInterface(object {
                @JavascriptInterface fun receive(json: String) = runOnUiThread {
                    try {
                        val list = JSONArray(json)
                        val unique = linkedMapOf<String, Channel>()
                        for (i in 0 until list.length()) {
                            val obj = list.getJSONObject(i)
                            val title = obj.optString("title").trim().replace(Regex("\\s+"), " ")
                            val url = obj.optString("url")
                            if (title.length < 2 || title.length > 100 || !allowed(url)) continue
                            if (url.trimEnd('/') == source.trimEnd('/')) continue
                            if (title.equals("home", true) || title.equals("contact", true)) continue
                            unique[url] = Channel(title, url, classify(title))
                        }
                        if (unique.isNotEmpty()) { channels.clear(); channels.addAll(unique.values.sortedBy { it.title }) }
                    } catch (_: Exception) { }
                    scanning = false; drawHome()
                }
            }, "TVBridge")
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    view.postDelayed({
                        view.evaluateJavascript("""(function(){let a=[...document.querySelectorAll('a[href]')].map(x=>({title:(x.innerText||x.getAttribute('title')||x.querySelector('img')?.alt||'').trim(),url:x.href}));TVBridge.receive(JSON.stringify(a));})();""", null)
                    }, 1800)
                }
                override fun onReceivedError(view: WebView, request: android.webkit.WebResourceRequest, error: android.webkit.WebResourceError) {
                    if (request.isForMainFrame) { scanning = false; runOnUiThread { drawHome() } }
                }
            }
            loadUrl(source)
        }
    }
    private fun allowed(url: String): Boolean = try {
        val uri = URI(url)
        uri.scheme == "https" && (uri.host == "daddylive.app" || uri.host?.endsWith(".daddylive.app") == true)
    } catch (_: Exception) { false }

    private fun classify(title: String): String {
        val t = title.lowercase()
        return when {
            listOf("football", "soccer", "premier league", "laliga", "serie a", "bundesliga", "uefa").any(t::contains) -> "Football"
            listOf("nba", "basketball", "wnba").any(t::contains) -> "Basketball"
            listOf("formula", "f1", "motogp", "nascar", "racing").any(t::contains) -> "Motorsport"
            listOf("espn", "sport", "sky sports", "bein", "dazn", "eurosport", "fox sports").any(t::contains) -> "Sports"
            listOf("news", "cnn", "bbc", "al jazeera", "cnbc", "bloomberg").any(t::contains) -> "News"
            listOf("movie", "cinema", "comedy", "entertainment", "hbo", "mtv").any(t::contains) -> "Entertainment"
            listOf("international", "france", "germany", "italy", "spain", "india", "arabic").any(t::contains) -> "International"
            else -> "Other"
        }
    }
    private fun play(url: String) {
        if (!allowed(url)) { Toast.makeText(this, "Unsupported channel URL", Toast.LENGTH_LONG).show(); return }
        root.removeAllViews()
        val view = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            isFocusable = true; isFocusableInTouchMode = true
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, request: android.webkit.WebResourceRequest): Boolean =
                    !allowed(request.url.toString())
            }
            loadUrl(url)
        }
        browser = view
        root.addView(view, FrameLayout.LayoutParams(-1, -1))
        view.requestFocus()
        Toast.makeText(this, "BACK returns to channels. Use OK to interact with website.", Toast.LENGTH_LONG).show()
    }
    @Deprecated("Legacy key handler for Android TV")
    override fun onBackPressed() {
        if (browser != null) drawHome() else if (filter != "Home") { filter = "Home"; drawHome() } else super.onBackPressed()
    }
    override fun onDestroy() { browser?.destroy(); scanner?.destroy(); super.onDestroy() }
}
