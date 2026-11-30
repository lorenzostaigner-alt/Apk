package com.myspotify.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.myspotify.android.data.LrclibClient
import com.myspotify.android.data.LyricsResult
import com.myspotify.android.data.PlaylistItem
import com.myspotify.android.data.SpotifyApiClient
import com.myspotify.android.data.TrackItem
import com.myspotify.android.player.PlaybackService
import com.myspotify.android.player.SpotifyWebEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val engine = SpotifyWebEngine(application)
    private val api = SpotifyApiClient()
    private val lrclib = LrclibClient()

    val session = engine.session
    val playbackState = engine.playbackState

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<TrackItem>>(emptyList())
    val searchResults: StateFlow<List<TrackItem>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _playlists = MutableStateFlow<List<PlaylistItem>>(emptyList())
    val playlists: StateFlow<List<PlaylistItem>> = _playlists.asStateFlow()

    private val _savedTracks = MutableStateFlow<List<TrackItem>>(emptyList())
    val savedTracks: StateFlow<List<TrackItem>> = _savedTracks.asStateFlow()

    private val _lyrics = MutableStateFlow(LyricsResult())
    val lyrics: StateFlow<LyricsResult> = _lyrics.asStateFlow()

    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading.asStateFlow()

    init {
        PlaybackService.onMediaAction = { action ->
            when (action) {
                PlaybackService.ACTION_PLAY_PAUSE -> engine.togglePlayPause()
                PlaybackService.ACTION_NEXT -> engine.nextTrack()
                PlaybackService.ACTION_PREV -> engine.previousTrack()
            }
        }

        // Keep notification synced with playback state
        viewModelScope.launch {
            playbackState
                .map { Triple(it.title, it.artist, it.isPlaying) }
                .distinctUntilChanged()
                .collectLatest { (title, artist, isPlaying) ->
                    if (title.isNotBlank()) {
                        PlaybackService.updateNotification(
                            getApplication(),
                            title,
                            artist,
                            isPlaying
                        )
                    }
                }
        }

        // Auto-fetch lyrics whenever the playing track changes
        viewModelScope.launch {
            playbackState
                .map { Triple(it.title, it.artist, it.durationMs) }
                .distinctUntilChanged { old, new -> old.first == new.first && old.second == new.second }
                .collectLatest { (title, artist, durationMs) ->
                    if (title.isNotBlank() && artist.isNotBlank()) {
                        _lyricsLoading.value = true
                        _lyrics.value = lrclib.fetchLyrics(title, artist, durationMs)
                        _lyricsLoading.value = false
                    }
                }
        }

        // Auto-load library when logged-in token is captured
        viewModelScope.launch {
            session.collectLatest { s ->
                if (s.isLoggedIn) {
                    refreshLibrary()
                }
            }
        }
    }

    fun onSearchQueryChange(q: String) {
        _searchQuery.value = q
    }

    fun performSearch() {
        val q = _searchQuery.value.trim()
        val token = session.value.accessToken
        if (q.isBlank() || token.isBlank()) return
        viewModelScope.launch {
            _isSearching.value = true
            _searchResults.value = api.searchTracks(q, token)
            _isSearching.value = false
        }
    }

    fun refreshLibrary() {
        val token = session.value.accessToken
        if (token.isBlank()) return
        viewModelScope.launch {
            _playlists.value = api.getUserPlaylists(token)
            _savedTracks.value = api.getSavedTracks(token)
        }
    }
}
