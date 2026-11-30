package com.myspotify.android.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.myspotify.android.data.PlaybackState
import com.myspotify.android.data.SpotifySession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistent WebView engine configured for Spotify Web Player + Android Widevine DRM (EME).
 * Grants PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID so Widevine decrypts audio natively.
 */
class SpotifyWebEngine(private val context: Context) {

    private val _session = MutableStateFlow(SpotifySession())
    val session: StateFlow<SpotifySession> = _session.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val captureScript: String by lazy {
        context.assets.open("capture.js").bufferedReader().use { it.readText() }
    }

    val webView: WebView by lazy { createWebView() }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView {
        val wv = WebView(context)
        val settings = wv.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        // Desktop Chrome User-Agent so Spotify serves the full Web Player with whole-song playback
        settings.userAgentString =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, true)
        }

        wv.addJavascriptInterface(AndroidBridge(), "AndroidBridge")

        wv.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                // Grant Widevine Protected Media ID for Spotify DRM audio playback
                val protectedMedia = PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                if (request.resources.contains(protectedMedia)) {
                    request.grant(arrayOf(protectedMedia))
                } else {
                    request.deny()
                }
            }
        }

        wv.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                view?.evaluateJavascript(captureScript, null)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.evaluateJavascript(captureScript, null)
                CookieManager.getInstance().flush()
            }
        }

        wv.loadUrl("https://open.spotify.com/")
        return wv
    }

    fun openUrl(url: String) {
        webView.post { webView.loadUrl(url) }
    }

    fun openTrack(trackId: String) {
        openUrl("https://open.spotify.com/track/$trackId")
    }

    fun openPlaylist(playlistId: String) {
        openUrl("https://open.spotify.com/playlist/$playlistId")
    }

    fun openLogin() {
        openUrl("https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F")
    }

    fun togglePlayPause() {
        webView.post {
            webView.evaluateJavascript("window.__myspotify_controls?.togglePlayPause();", null)
        }
    }

    fun nextTrack() {
        webView.post {
            webView.evaluateJavascript("window.__myspotify_controls?.next();", null)
        }
    }

    fun previousTrack() {
        webView.post {
            webView.evaluateJavascript("window.__myspotify_controls?.previous();", null)
        }
    }

    private inner class AndroidBridge {
        @JavascriptInterface
        fun onTokenCaptured(accessToken: String, clientToken: String, isAnonymous: Boolean) {
            if (accessToken.isNotBlank()) {
                _session.value = SpotifySession(
                    accessToken = accessToken,
                    clientToken = clientToken,
                    isAnonymous = isAnonymous
                )
            }
        }

        @JavascriptInterface
        fun onPlaybackState(
            title: String,
            artist: String,
            coverUrl: String,
            isPlaying: Boolean,
            positionMs: Long,
            durationMs: Long
        ) {
            _playbackState.value = PlaybackState(
                title = title,
                artist = artist,
                coverUrl = coverUrl,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs
            )
        }
    }
}
