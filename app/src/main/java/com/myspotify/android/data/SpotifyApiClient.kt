package com.myspotify.android.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class SpotifyApiClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun searchTracks(query: String, token: String): List<TrackItem> = withContext(Dispatchers.IO) {
        if (query.isBlank() || token.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://api.spotify.com/v1/search?q=$encoded&type=track&limit=25"
        val body = getJson(url, token) ?: return@withContext emptyList()
        val items = body.getAsJsonObject("tracks")?.getAsJsonArray("items") ?: return@withContext emptyList()
        items.mapNotNull { el ->
            val obj = el.asJsonObject
            parseTrack(obj)
        }
    }

    suspend fun getUserPlaylists(token: String): List<PlaylistItem> = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext emptyList()
        val url = "https://api.spotify.com/v1/me/playlists?limit=30"
        val body = getJson(url, token) ?: return@withContext emptyList()
        val items = body.getAsJsonArray("items") ?: return@withContext emptyList()
        items.mapNotNull { el ->
            if (el.isJsonNull) return@mapNotNull null
            val obj = el.asJsonObject
            val images = obj.getAsJsonArray("images")
            val imageUrl = if (images != null && images.size() > 0) {
                images[0].asJsonObject.get("url")?.asString ?: ""
            } else ""
            PlaylistItem(
                id = obj.get("id")?.asString ?: return@mapNotNull null,
                uri = obj.get("uri")?.asString ?: "",
                name = obj.get("name")?.asString ?: "Playlist",
                description = obj.get("description")?.asString ?: "",
                imageUrl = imageUrl,
                trackCount = obj.getAsJsonObject("tracks")?.get("total")?.asInt ?: 0
            )
        }
    }

    suspend fun getSavedTracks(token: String): List<TrackItem> = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext emptyList()
        val url = "https://api.spotify.com/v1/me/tracks?limit=30"
        val body = getJson(url, token) ?: return@withContext emptyList()
        val items = body.getAsJsonArray("items") ?: return@withContext emptyList()
        items.mapNotNull { el ->
            val trackObj = el.asJsonObject.getAsJsonObject("track") ?: return@mapNotNull null
            parseTrack(trackObj)
        }
    }

    private fun parseTrack(obj: JsonObject): TrackItem? {
        val id = obj.get("id")?.asString ?: return null
        val uri = obj.get("uri")?.asString ?: "spotify:track:$id"
        val name = obj.get("name")?.asString ?: return null
        val artistsArr = obj.getAsJsonArray("artists")
        val artists = artistsArr?.mapNotNull { it.asJsonObject.get("name")?.asString }?.joinToString(", ") ?: ""
        val albumObj = obj.getAsJsonObject("album")
        val albumName = albumObj?.get("name")?.asString ?: ""
        val images = albumObj?.getAsJsonArray("images")
        val imageUrl = if (images != null && images.size() > 0) {
            images[0].asJsonObject.get("url")?.asString ?: ""
        } else ""
        val durationMs = obj.get("duration_ms")?.asLong ?: 0L
        return TrackItem(
            id = id,
            uri = uri,
            name = name,
            artists = artists,
            albumName = albumName,
            imageUrl = imageUrl,
            durationMs = durationMs
        )
    }

    private fun getJson(url: String, token: String): JsonObject? {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()
        return try {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val text = res.body?.string() ?: return null
                JsonParser.parseString(text).asJsonObject
            }
        } catch (_: Exception) {
            null
        }
    }
}
