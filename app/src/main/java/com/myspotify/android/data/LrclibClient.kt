package com.myspotify.android.data

import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Port of MySpotify/internal/spotify/lrclib.go to Kotlin.
 * Fetches synced (.lrc) or plain lyrics from LRCLIB.
 */
class LrclibClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val lrcLineRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]\s*(.*)""")

    suspend fun fetchLyrics(
        trackName: String,
        artistName: String,
        durationMs: Long
    ): LyricsResult = withContext(Dispatchers.IO) {
        if (trackName.isBlank() || artistName.isBlank()) return@withContext LyricsResult()
        val firstArtist = artistName.split(",").first().trim()
        val durationSec = durationMs / 1000.0

        // 1. Exact lookup
        val exact = fetchExact(trackName.trim(), firstArtist, durationSec)
        if (exact.synced.isNotEmpty()) return@withContext exact

        // 2. Search fallback for timed lyrics within 2s of track duration
        val searched = searchSynced(trackName.trim(), firstArtist, durationSec)
        if (searched.synced.isNotEmpty()) return@withContext searched

        exact
    }

    private fun fetchExact(track: String, artist: String, durationSec: Double): LyricsResult {
        val qTrack = URLEncoder.encode(track, "UTF-8")
        val qArtist = URLEncoder.encode(artist, "UTF-8")
        val durParam = if (durationSec > 0) "&duration=${"%.3f".format(durationSec)}" else ""
        val url = "https://lrclib.net/api/get?track_name=$qTrack&artist_name=$qArtist$durParam"

        val text = get(url) ?: return LyricsResult()
        return try {
            val obj = JsonParser.parseString(text).asJsonObject
            if (obj.get("instrumental")?.asBoolean == true) return LyricsResult()
            val syncedRaw = obj.get("syncedLyrics")?.takeIf { !it.isJsonNull }?.asString ?: ""
            val plainRaw = obj.get("plainLyrics")?.takeIf { !it.isJsonNull }?.asString ?: ""
            LyricsResult(
                synced = parseLrc(syncedRaw),
                plain = plainRaw
            )
        } catch (_: Exception) {
            LyricsResult()
        }
    }

    private fun searchSynced(track: String, artist: String, durationSec: Double): LyricsResult {
        val qTrack = URLEncoder.encode(track, "UTF-8")
        val qArtist = URLEncoder.encode(artist, "UTF-8")
        val url = "https://lrclib.net/api/search?track_name=$qTrack&artist_name=$qArtist"

        val text = get(url) ?: return LyricsResult()
        return try {
            val arr = JsonParser.parseString(text).asJsonArray
            var bestSynced = ""
            var bestDiff = 3.0
            for (el in arr) {
                val obj = el.asJsonObject
                if (obj.get("instrumental")?.asBoolean == true) continue
                val syncedRaw = obj.get("syncedLyrics")?.takeIf { !it.isJsonNull }?.asString ?: ""
                if (syncedRaw.isBlank()) continue
                val dur = obj.get("duration")?.takeIf { !it.isJsonNull }?.asDouble ?: 0.0
                val diff = if (durationSec > 0) abs(dur - durationSec) else 0.0
                if (diff <= bestDiff) {
                    bestDiff = diff
                    bestSynced = syncedRaw
                }
            }
            LyricsResult(synced = parseLrc(bestSynced))
        } catch (_: Exception) {
            LyricsResult()
        }
    }

    private fun parseLrc(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val match = lrcLineRegex.matchEntire(line.trim()) ?: return@mapNotNull null
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val fracStr = match.groupValues[3]
            val ms = when (fracStr.length) {
                1 -> (fracStr.toLongOrNull() ?: 0L) * 100
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10
                3 -> fracStr.toLongOrNull() ?: 0L
                else -> 0L
            }
            val lyricText = match.groupValues[4].trim()
            if (lyricText.isBlank()) return@mapNotNull null
            LyricLine(timeMs = (min * 60 + sec) * 1000 + ms, text = lyricText)
        }.sortedBy { it.timeMs }
    }

    private fun get(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "MySpotifyAndroid/1.0 (lyrics)")
            .build()
        return try {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) null else res.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }
}
