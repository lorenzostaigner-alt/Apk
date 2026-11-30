package com.myspotify.android.ui.screens

import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.myspotify.android.player.SpotifyWebEngine

@Composable
fun WebPlayerScreen(engine: SpotifyWebEngine) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = {
            val wv = engine.webView
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv
        }
    )
}
