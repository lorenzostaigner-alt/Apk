package com.myspotify.android.data

data class PlaybackState(
    val title: String = "",
    val artist: String = "",
    val coverUrl: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

data class SpotifySession(
    val accessToken: String = "",
    val clientToken: String = "",
    val isAnonymous: Boolean = true
) {
    val isLoggedIn: Boolean get() = accessToken.isNotBlank() && !isAnonymous
}

data class TrackItem(
    val id: String,
    val uri: String,
    val name: String,
    val artists: String,
    val albumName: String,
    val imageUrl: String,
    val durationMs: Long
)

data class PlaylistItem(
    val id: String,
    val uri: String,
    val name: String,
    val description: String,
    val imageUrl: String,
    val trackCount: Int
)

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class LyricsResult(
    val synced: List<LyricLine> = emptyList(),
    val plain: String = ""
) {
    val hasLyrics: Boolean get() = synced.isNotEmpty() || plain.isNotBlank()
}
