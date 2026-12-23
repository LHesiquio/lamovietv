package com.lamovie.tv

import android.annotation.SuppressLint
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.io.ByteArrayInputStream
import java.io.File

class PlayerActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private lateinit var loading: ProgressBar
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var message: TextView
    private lateinit var playerView: PlayerView
    private lateinit var api: Api
    private var embeds: List<EmbedItem> = emptyList()
    private var index = 0
    private var exo: ExoPlayer? = null
    private var resumePosMs = 0L
    private var mediaId = -1
    private var mediaType = "movies"
    private var episodes: List<EpisodeItem> = emptyList()
    private var episodeIndex = -1
    private var ended = false

    private enum class Mode { RESOLVING, NATIVE, WEB, FAILED }
    @Volatile private var mode = Mode.RESOLVING

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private val handler = Handler(Looper.getMainLooper())

    private val saveProgressRunnable = object : Runnable {
        override fun run() {
            if (mode == Mode.NATIVE) {
                saveCurrentProgress()
                handler.postDelayed(this, SAVE_INTERVAL_MS)
            }
        }
    }

    // web-fallback state (old WebView player kept as safety net)
    @Volatile private var webAttempt = 0
    @Volatile private var webAlive = false
    private val webFailRunnable = Runnable { if (!webAlive) webFailCurrent() }

    // hidden-WebView resolver state (written on WebView IO thread, read on main)
    private data class Candidate(val url: String, val headers: Map<String, String>)
    @Volatile private var capturedPlaylist: Candidate? = null
    @Volatile private var capturedProgressive: Candidate? = null
    private var resolveTimeout: Runnable? = null
    private var pendingResolve: Runnable? = null

    companion object {
        private const val TAG = "LaMovie"
        private const val FIRST_TIMEOUT_MS = 20_000L
        private const val PAGE_TIMEOUT_MS = 12_000L
        private const val RESOLVE_TIMEOUT_MS = 15_000L
        private const val PROGRESSIVE_GRACE_MS = 1_200L
        private const val SAVE_INTERVAL_MS = 5_000L
        private const val MIN_RESUME_MS = 10_000L
        private const val END_MARGIN_MS = 30_000L

        // urls matching these are usually ads/pre-rolls, not the movie
        private val AD_MARKERS = listOf(
            "/ad/", "/ads/", "/adv/", "preroll", "pre-roll", "midroll", "vast", "vpaid",
            "doubleclick", "googlesyndication", "aniview", "spotx", "trailer", "teaser"
        )
        private val DROP_HEADERS = setOf(
            "range", "host", "connection", "content-length", "accept-encoding", "cookie"
        )

        // heuristics for web fallback: a real player eventually requests media segments/files
        private fun looksLikeMedia(url: String): Boolean {
            val u = url.lowercase()
            if (u.startsWith("data:") || u.startsWith("blob:")) return false
            return u.contains(".m3u8") || u.contains(".mp4") || u.contains(".mpd") ||
                u.contains(".m4s") || u.contains(".webm") || u.contains(".mkv") ||
                u.contains(".ts?") || u.endsWith(".ts") || u.contains("videoplayback") ||
                u.contains("mime=video")
        }
    }

    private val autoPlayRunnable = object : Runnable {
        override fun run() {
            if (mode != Mode.RESOLVING) return
            webView.evaluateJavascript(AUTOPLAY_JS, null)
            handler.postDelayed(this, 900L)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        api = Api(this)

        val postId = intent.getIntExtra("postId", -1)
        val type = intent.getStringExtra("type") ?: "movies"
        mediaId = postId
        mediaType = type
        episodes = readEpisodes()
        episodeIndex = intent.getIntExtra("episodeIndex", -1)

        loading = findViewById(R.id.loading)
        message = findViewById(R.id.playerMessage)
        webView = findViewById(R.id.webview)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)
        playerView = findViewById(R.id.playerView)

        val s = webView.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.mediaPlaybackRequiresUserGesture = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        s.cacheMode = WebSettings.LOAD_DEFAULT
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (mode != Mode.WEB || customView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                fullscreenContainer.removeAllViews()
                fullscreenContainer.addView(
                    view,
                    FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                )
                fullscreenContainer.visibility = View.VISIBLE
                webMarkAlive()
                enterImmersive()
            }

            override fun onHideCustomView() {
                hideCustomView()
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                if (mode == Mode.RESOLVING) {
                    webView.evaluateJavascript(AUTOPLAY_JS, null)
                } else if (mode == Mode.WEB) {
                    if (customView == null) loading.visibility = View.GONE
                    injectAutoplay()
                    if (!webAlive) {
                        handler.removeCallbacks(webFailRunnable)
                        handler.postDelayed(webFailRunnable, PAGE_TIMEOUT_MS)
                    }
                }
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val url = request?.url?.toString() ?: return null
                if (mode == Mode.RESOLVING) {
                    // ignore CORS preflights; we want the real media GET request
                    if (request.method != null && !request.method.equals("GET", true)) return null
                    val kind = mediaKind(url)
                    if (kind != 0 && !isAdUrl(url)) {
                        val headers = HashMap<String, String>()
                        request.requestHeaders?.forEach { (k, v) -> headers[k] = v }
                        val cand = Candidate(url, headers)
                        if (kind == 1) {
                            // capture playlist and block WebView's own fetch (avoids consuming a one-time token)
                            if (capturedPlaylist == null) {
                                capturedPlaylist = cand
                                Log.d(TAG, "captured playlist host=${Uri.parse(url).host} headers=$headers")
                                handler.post { onPlaylistCaptured() }
                            }
                            return emptyResponse("application/vnd.apple.mpegurl")
                        } else {
                            if (capturedProgressive == null) {
                                capturedProgressive = cand
                                Log.d(TAG, "captured progressive host=${Uri.parse(url).host} headers=${headers.keys}")
                                handler.post { onProgressiveCandidate() }
                            }
                            return emptyResponse("video/mp4")
                        }
                    }
                } else if (mode == Mode.WEB && looksLikeMedia(url)) {
                    val fromAttempt = webAttempt
                    runOnUiThread { if (fromAttempt == webAttempt && !webAlive) webMarkAlive() }
                }
                return null
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame != true) return
                if (error?.errorCode == -3) return // ERR_ABORTED (load replaced)
                if (mode == Mode.RESOLVING) {
                    handler.post { if (mode == Mode.RESOLVING) advanceEmbed() }
                } else if (mode == Mode.WEB) {
                    runOnUiThread { if (!webAlive) webFailCurrent() }
                }
            }

            override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
                if (request?.isForMainFrame != true || (errorResponse?.statusCode ?: 200) < 400) return
                if (mode == Mode.RESOLVING) {
                    handler.post { if (mode == Mode.RESOLVING) advanceEmbed() }
                } else if (mode == Mode.WEB) {
                    runOnUiThread { if (!webAlive) webFailCurrent() }
                }
            }
        }

        enterImmersive()
        loadEmbeds(postId, type)
    }

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun readEpisodes(): List<EpisodeItem> =
        (intent.getSerializableExtra("episodes") as? ArrayList<EpisodeItem>) ?: emptyList()

    private fun emptyResponse(mime: String): WebResourceResponse =
        WebResourceResponse(mime, null, 200, "OK", mapOf("Access-Control-Allow-Origin" to "*"), ByteArrayInputStream(ByteArray(0)))

    private fun enterImmersive() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersive()
    }

    private fun loadEmbeds(postId: Int, type: String) {
        mediaId = postId
        mediaType = type
        ended = false
        resumePosMs = loadResume(type, postId)
        // any episode opened (clicked or auto-next) counts as watched
        if (type != "movies" && type != "movie") Watched.markWatched(this, postId)
        loading.visibility = View.VISIBLE
        message.visibility = View.GONE
        lifecycleScope.launch {
            try {
                val list = api.embeds(postId, type)
                if (list.isEmpty()) {
                    showAllFailed("No hay fuentes disponibles\nPulsa Atrás para salir")
                    return@launch
                }
                // wrappers (videoapp/voe) resolve more reliably than raw vimeos links, try them first
                embeds = list.sortedBy { hostOf(it.url).contains("vimeos.net") }
                index = 0
                resolveCurrent()
            } catch (e: Exception) {
                showAllFailed("Error al cargar fuentes: ${e.message?.take(60)}\nPulsa Atrás para salir")
            }
        }
    }

    // ---------- native resolution + ExoPlayer ----------

    private fun resolveCurrent() {
        mode = Mode.RESOLVING
        clearResolverCallbacks()
        releaseNative()
        message.visibility = View.GONE
        loading.visibility = View.VISIBLE

        // keep WebView attached but tiny/invisible so JS challenges and players still run
        val lp = webView.layoutParams as FrameLayout.LayoutParams
        lp.width = 1
        lp.height = 1
        webView.layoutParams = lp
        webView.alpha = 0f
        webView.visibility = View.VISIBLE
        webView.isFocusable = false
        webView.loadUrl(embeds[index].url)

        val t = Runnable { if (mode == Mode.RESOLVING) advanceEmbed() }
        resolveTimeout = t
        handler.postDelayed(t, RESOLVE_TIMEOUT_MS)
        handler.postDelayed(autoPlayRunnable, 700L)
    }

    private fun clearResolverCallbacks() {
        handler.removeCallbacks(autoPlayRunnable)
        resolveTimeout?.let { handler.removeCallbacks(it) }
        pendingResolve?.let { handler.removeCallbacks(it) }
        resolveTimeout = null
        pendingResolve = null
        capturedPlaylist = null
        capturedProgressive = null
    }

    private fun onPlaylistCaptured() {
        if (mode != Mode.RESOLVING) return
        val c = capturedPlaylist ?: return
        resolveStream(c.url, c.headers, MimeTypes.APPLICATION_M3U8)
    }

    private fun onProgressiveCandidate() {
        if (mode != Mode.RESOLVING || pendingResolve != null) return
        // give playlists a short window to show up (usually better quality)
        val r = Runnable {
            if (mode != Mode.RESOLVING) return@Runnable
            val c = capturedProgressive ?: return@Runnable
            val l = c.url.lowercase()
            val mime = when {
                l.contains(".webm") -> MimeTypes.VIDEO_WEBM
                l.contains(".mkv") -> "video/x-matroska"
                else -> MimeTypes.VIDEO_MP4
            }
            resolveStream(c.url, c.headers, mime)
        }
        pendingResolve = r
        handler.postDelayed(r, PROGRESSIVE_GRACE_MS)
    }

    private fun advanceEmbed() {
        clearResolverCallbacks()
        // keep position if native playback fails mid-movie and we switch source
        if (mode == Mode.NATIVE) exo?.let { if (it.currentPosition > 0) resumePosMs = it.currentPosition }
        releaseNative()
        index++
        if (index < embeds.size) {
            resolveCurrent()
        } else {
            index = 0
            startWebFallback()
        }
    }

    private fun mediaKind(url: String): Int {
        val lower = url.lowercase()
        if (!lower.startsWith("http")) return 0
        return when {
            lower.contains(".m3u8") -> 1
            lower.contains(".mp4") || lower.contains(".m4v") || lower.contains(".webm") ||
                lower.contains(".mkv") || lower.contains(".mov") -> 2
            else -> 0
        }
    }

    private fun isAdUrl(url: String): Boolean {
        val u = Uri.parse(url)
        val host = (u.host ?: "").lowercase()
        if (host.startsWith("ads.") || host.startsWith("ad.") || host.contains(".ads.")) return true
        val hay = "$host ${(u.path ?: "").lowercase()}"
        return AD_MARKERS.any { hay.contains(it) }
    }

    private fun resolveStream(url: String, reqHeaders: Map<String, String>, mime: String?) {
        if (mode != Mode.RESOLVING) return
        clearResolverCallbacks()
        val headers = HashMap<String, String>()
        reqHeaders.forEach { (k, v) ->
            if (k.lowercase() !in DROP_HEADERS) headers[k] = v
        }
        if (headers.keys.none { it.equals("user-agent", true) }) {
            headers["User-Agent"] = webView.settings.userAgentString
        }
        Log.d(TAG, "playing native host=${Uri.parse(url).host} mime=$mime")
        webView.stopLoading()
        webView.loadUrl("about:blank")
        startNative(url, headers, mime)
    }

    private fun webViewCookieJar(): CookieJar = object : CookieJar {
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val raw = CookieManager.getInstance().getCookie(url.toString()) ?: return emptyList()
            return raw.split(';').mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                try {
                    Cookie.Builder()
                        .domain(url.host)
                        .path("/")
                        .name(part.substring(0, idx).trim())
                        .value(part.substring(idx + 1).trim())
                        .build()
                } catch (e: Exception) {
                    null
                }
            }
        }

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            cookies.forEach { c ->
                CookieManager.getInstance().setCookie(url.toString(), "${c.name}=${c.value}")
            }
        }
    }

    private fun buildHttpClient(): OkHttpClient {
        return (application as App).http.newBuilder()
            .cache(null)
            .cookieJar(webViewCookieJar())
            .followRedirects(true)
            .followSslRedirects(true)
            .addNetworkInterceptor { chain ->
                val resp = chain.proceed(chain.request())
                if (!resp.isSuccessful) {
                    val req = resp.request
                    Log.w(TAG, "native http ${resp.code} ${req.url.host}${req.url.encodedPath} reqHdrs=${req.headers.names()} respBody=${resp.body?.string()?.take(120)}")
                }
                resp
            }
            .build()
    }

    private fun startNative(url: String, headers: Map<String, String>, mime: String?) {
        mode = Mode.NATIVE
        loading.visibility = View.GONE
        message.visibility = View.GONE
        webView.visibility = View.GONE
        playerView.visibility = View.VISIBLE
        playerView.requestFocus()

        val client = buildHttpClient()
        val httpFactory = OkHttpDataSource.Factory(client)
            .setDefaultRequestProperties(headers)

        // force the highest bitrate/resolution variant available in the stream
        val trackSelector = DefaultTrackSelector(this).apply {
            parameters = buildUponParameters().setForceHighestSupportedBitrate(true).build()
        }

        val player = ExoPlayer.Builder(this)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(httpFactory))
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .build()
        exo = player
        playerView.player = player
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Log.w(TAG, "native playback error: ${error.errorCodeName} ${error.cause?.javaClass?.simpleName}")
                if (mode == Mode.NATIVE) handler.post { if (mode == Mode.NATIVE) advanceEmbed() }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (mode != Mode.NATIVE) return
                when (playbackState) {
                    Player.STATE_READY -> {
                        if (resumePosMs > 0) {
                            val dur = player.duration
                            if (dur > 0 && resumePosMs >= dur - END_MARGIN_MS) {
                                // saved position is basically the end: treat as finished, start over
                                PlaybackProgress.clear(this@PlayerActivity, mediaType, mediaId)
                                player.seekTo(0L)
                            }
                            resumePosMs = 0L
                        }
                    }
                    Player.STATE_ENDED -> onMediaEnded()
                }
            }
        })

        val item = MediaItem.Builder().setUri(url).apply {
            if (mime != null) setMimeType(mime)
        }.build()
        player.setMediaItem(item)
        if (resumePosMs > 0) player.seekTo(resumePosMs)
        player.prepare()
        player.playWhenReady = true

        handler.removeCallbacks(saveProgressRunnable)
        handler.postDelayed(saveProgressRunnable, SAVE_INTERVAL_MS)
    }

    private fun loadResume(type: String, id: Int): Long {
        val pos = PlaybackProgress.get(this, type, id)
        return if (pos >= MIN_RESUME_MS) pos else 0L
    }

    private fun saveCurrentProgress() {
        if (mode != Mode.NATIVE) return
        val player = exo ?: return
        if (mediaId <= 0) return
        val pos = player.currentPosition
        val dur = player.duration
        if (pos < MIN_RESUME_MS) return
        if (dur > 0 && pos >= dur - END_MARGIN_MS) {
            PlaybackProgress.clear(this, mediaType, mediaId)
        } else {
            PlaybackProgress.save(this, mediaType, mediaId, pos)
        }
    }

    private fun onMediaEnded() {
        if (ended) return
        ended = true
        PlaybackProgress.clear(this, mediaType, mediaId)
        if (mediaType == "episodes" && episodeIndex >= 0 && episodeIndex + 1 < episodes.size) {
            episodeIndex++
            val next = episodes[episodeIndex]
            Log.d(TAG, "auto-playing next episode id=${next.id} (${episodeIndex + 1}/${episodes.size})")
            releaseNative()
            mode = Mode.RESOLVING
            loadEmbeds(next.id, "episodes")
        } else if (mediaType == "episodes") {
            finish()
        }
    }

    private fun releaseNative() {
        handler.removeCallbacks(saveProgressRunnable)
        exo?.let { p ->
            playerView.player = null
            p.release()
        }
        exo = null
        playerView.visibility = View.GONE
    }

    // ---------- WebView fallback (safety net when no direct stream is found) ----------

    private fun startWebFallback() {
        mode = Mode.WEB
        clearResolverCallbacks()
        releaseNative()
        val lp = webView.layoutParams as FrameLayout.LayoutParams
        lp.width = FrameLayout.LayoutParams.MATCH_PARENT
        lp.height = FrameLayout.LayoutParams.MATCH_PARENT
        webView.layoutParams = lp
        webView.alpha = 1f
        webView.visibility = View.VISIBLE
        webView.isFocusable = true
        webView.isFocusableInTouchMode = true
        webPlayCurrent()
    }

    private fun webPlayCurrent() {
        if (embeds.isEmpty()) return
        handler.removeCallbacks(webFailRunnable)
        webAttempt++
        webAlive = false
        hideCustomView()
        message.visibility = View.GONE
        loading.visibility = View.VISIBLE
        webView.loadUrl(embeds[index].url)
        webView.requestFocus()
        handler.postDelayed(webFailRunnable, FIRST_TIMEOUT_MS)
    }

    private fun webMarkAlive() {
        if (webAlive) return
        webAlive = true
        handler.removeCallbacks(webFailRunnable)
        loading.visibility = View.GONE
    }

    private fun webFailCurrent() {
        if (webAlive) return
        webAlive = true
        handler.removeCallbacks(webFailRunnable)
        if (index + 1 < embeds.size) {
            index++
            webPlayCurrent()
        } else {
            showAllFailed("No se pudo reproducir en ninguna fuente\nPulsa Atrás para salir")
        }
    }

    private fun showAllFailed(text: String) {
        mode = Mode.FAILED
        handler.removeCallbacksAndMessages(null)
        webView.visibility = View.GONE
        closeExoQuietly()
        loading.visibility = View.GONE
        playerView.visibility = View.GONE
        message.text = text
        message.visibility = View.VISIBLE
    }

    private fun closeExoQuietly() {
        exo?.let { p ->
            playerView.player = null
            p.release()
        }
        exo = null
    }

    private fun injectAutoplay() {
        val js = "(function(){try{var vs=document.querySelectorAll('video');" +
            "for(var i=0;i<vs.length;i++){var v=vs[i];if(v.paused){var p=v.play();" +
            "if(p&&p.catch)p.catch(function(){});}}}catch(e){}})();"
        webView.evaluateJavascript(js, null)
    }

    private fun hideCustomView() {
        val v = customView ?: return
        customView = null
        fullscreenContainer.removeView(v)
        fullscreenContainer.visibility = View.GONE
        val cb = customViewCallback
        customViewCallback = null
        cb?.onCustomViewHidden()
        enterImmersive()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // web fallback: D-pad center toggles play/pause since embed HTML controls aren't focusable on TV
        if (mode == Mode.WEB && event.action == KeyEvent.ACTION_DOWN &&
            (event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER || event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        ) {
            webView.evaluateJavascript(WEB_TOGGLE_JS, null)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        super.onPause()
        saveCurrentProgress()
        webView.onPause()
        exo?.pause()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onDestroy() {
        saveCurrentProgress()
        handler.removeCallbacksAndMessages(null)
        releaseNative()
        // cap cache growth: clear webview cache when leaving player
        webView.stopLoading()
        webView.loadUrl("about:blank")
        webView.clearHistory()
        webView.clearCache(true)
        webView.removeAllViews()
        webView.destroy()
        clearWebViewDiskCache()
        super.onDestroy()
    }

    private fun clearWebViewDiskCache() {
        // best-effort: drop WebView cache dirs; keep capped okhttp/image caches
        listOf("app_webview", "code_cache").forEach { name ->
            val f = File(cacheDir.parentFile, name)
            if (f.exists()) f.deleteRecursively()
        }
        cacheDir.listFiles()?.forEach { f ->
            val n = f.name
            if (n != "http_cache" && n != "image_cache") f.deleteRecursively()
        }
    }

    @Deprecated("Back pressed")
    override fun onBackPressed() {
        if (customView != null) {
            hideCustomView()
            return
        }
        if (mode == Mode.NATIVE && playerView.isControllerFullyVisible) {
            playerView.hideController()
            return
        }
        finish()
    }
}

private const val AUTOPLAY_JS = "(function(){try{" +
    "var vids=document.querySelectorAll('video');" +
    "for(var i=0;i<vids.length;i++){var v=vids[i];try{if(v.paused){v.muted=true;var p=v.play();if(p&&p.catch)p.catch(function(){});}}catch(e){}}" +
    "var sel=['.jw-display-icon-display','.jw-display-icon-container','.vjs-big-play-button','.fp-play','.play-button','.playButton','[class*=\"play-button\"]','[class*=\"playButton\"]','button[aria-label*=\"play\" i]','button[aria-label*=\"reproducir\" i]'];" +
    "for(var j=0;j<sel.length;j++){var els=document.querySelectorAll(sel[j]);for(var k=0;k<els.length;k++){try{els[k].click();}catch(e){}}}" +
    "var frames=document.querySelectorAll('iframe');" +
    "for(var f=0;f<frames.length;f++){try{var d=frames[f].contentDocument;if(!d)continue;var fv=d.querySelectorAll('video');for(var g=0;g<fv.length;g++){try{if(fv[g].paused){fv[g].muted=true;var fp=fv[g].play();if(fp&&fp.catch)fp.catch(function(){});}}catch(e){}}}catch(e){}}" +
    "}catch(e){}})();"

private const val WEB_TOGGLE_JS = "(function(){try{" +
    "var docs=[document];var frames=document.querySelectorAll('iframe');" +
    "for(var f=0;f<frames.length;f++){try{var d=frames[f].contentDocument;if(d)docs.push(d);}catch(e){}}" +
    "for(var i=0;i<docs.length;i++){var v=docs[i].querySelector('video');if(v){if(v.paused){var p=v.play();if(p&&p.catch)p.catch(function(){});}else{v.pause();}return;}}" +
    "var sel=['.jw-display-icon-display','.jw-display-icon-container','.vjs-big-play-button','.fp-play','.play-button','.playButton','[class*=\"play-button\"]','button[aria-label*=\"play\" i]'];" +
    "for(var j=0;j<sel.length;j++){var el=document.querySelector(sel[j]);if(el){el.click();return;}}" +
    "}catch(e){}})();"

private fun hostOf(url: String): String = (Uri.parse(url).host ?: "").lowercase()
