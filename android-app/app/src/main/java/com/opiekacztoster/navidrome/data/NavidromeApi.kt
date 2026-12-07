package com.opiekacztoster.navidrome.data

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class NavidromeApi(private val credentials: ServerCredentials) {
    fun ping() {
        request("ping")
    }

    fun newestAlbums(): List<Album> {
        val response = request(
            endpoint = "getAlbumList2",
            parameters = mapOf("type" to "newest", "size" to "500"),
        )
        return response.optJSONObject("albumList2")
            .objects("album")
            .map(::toAlbum)
    }

    fun albumSongs(albumId: String): List<Song> {
        val response = request("getAlbum", mapOf("id" to albumId))
        val album = response.optJSONObject("album") ?: return emptyList()
        return album.objects("song")
            .map { toSong(it, album) }
    }

    fun searchSongs(query: String): List<Song> {
        val response = request(
            endpoint = "search3",
            parameters = mapOf(
                "query" to query,
                "songCount" to "50",
                "albumCount" to "0",
                "artistCount" to "0",
            ),
        )
        return response.optJSONObject("searchResult3")
            .objects("song")
            .map(::toSong)
    }

    fun getPlaylists(): List<Playlist> {
        val response = request("getPlaylists")
        return response.optJSONObject("playlists")
            .objects("playlist")
            .map(::toPlaylist)
    }

    fun getPlaylist(playlistId: String): Playlist {
        val response = request("getPlaylist", mapOf("id" to playlistId))
        val playlist = response.optJSONObject("playlist")
            ?: throw IOException("Serwer nie zwrócił playlisty.")
        return toPlaylist(playlist)
    }

    fun createPlaylist(name: String): Playlist {
        val response = request("createPlaylist", mapOf("name" to name))
        val playlist = response.optJSONObject("playlist")
            ?: throw IOException("Serwer nie zwrócił utworzonej playlisty.")
        return toPlaylist(playlist)
    }

    fun updatePlaylist(
        playlistId: String,
        name: String? = null,
        songIdsToAdd: List<String> = emptyList(),
        songIndicesToRemove: List<Int> = emptyList(),
    ) {
        if (name == null && songIdsToAdd.isEmpty() && songIndicesToRemove.isEmpty()) return
        val parameters = buildList {
            add("playlistId" to playlistId)
            name?.let { add("name" to it) }
            songIdsToAdd.forEach { add("songIdToAdd" to it) }
            songIndicesToRemove.forEach { add("songIndexToRemove" to it.toString()) }
        }
        request("updatePlaylist", parameters)
    }

    fun deletePlaylist(playlistId: String) {
        request("deletePlaylist", mapOf("id" to playlistId))
    }

    fun streamUri(songId: String): Uri = endpointUri("stream")
        .appendQueryParameter("id", songId)
        .appendQueryParameter("apiKey", credentials.apiKey)
        .appendQueryParameter("v", API_VERSION)
        .appendQueryParameter("c", CLIENT_NAME)
        .build()

    fun coverArtUri(coverArtId: String?, size: Int = 512): Uri? {
        if (coverArtId.isNullOrBlank()) return null
        return endpointUri("getCoverArt")
            .appendQueryParameter("id", coverArtId)
            .appendQueryParameter("size", size.toString())
            .appendQueryParameter("apiKey", credentials.apiKey)
            .appendQueryParameter("v", API_VERSION)
            .appendQueryParameter("c", CLIENT_NAME)
            .build()
    }

    private fun request(
        endpoint: String,
        parameters: Map<String, String> = emptyMap(),
    ): JSONObject = request(endpoint, parameters.toList())

    private fun request(
        endpoint: String,
        parameters: List<Pair<String, String>>,
    ): JSONObject {
        val uri = endpointUri(endpoint)
            .appendQueryParameter("apiKey", credentials.apiKey)
            .appendQueryParameter("v", API_VERSION)
            .appendQueryParameter("c", CLIENT_NAME)
            .appendQueryParameter("f", "json")
        parameters.forEach { (key, value) -> uri.appendQueryParameter(key, value) }

        val connection = URL(uri.build().toString()).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = NETWORK_TIMEOUT_MS
            connection.readTimeout = NETWORK_TIMEOUT_MS
            connection.setRequestProperty("User-Agent", "$CLIENT_NAME/0.1.0")
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                throw IOException("Serwer Navidrome zwrócił HTTP $statusCode.")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val response = JSONObject(body).optJSONObject("subsonic-response")
                ?: throw IOException("Serwer zwrócił nieprawidłową odpowiedź API.")
            if (response.optString("status") != "ok") {
                val error = response.optJSONObject("error")
                throw IOException(
                    error?.optString("message")
                        ?.takeIf(String::isNotBlank)
                        ?: "Żądanie do Navidrome nie powiodło się.",
                )
            }
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun endpointUri(endpoint: String): Uri.Builder {
        val base = credentials.baseUrl.trimEnd('/')
        return Uri.parse("$base/rest/$endpoint.view").buildUpon()
    }

    private fun toAlbum(json: JSONObject) = Album(
        id = json.optString("id"),
        name = json.optString("name", "Nieznany album"),
        artist = json.optString("artist", "Nieznany wykonawca"),
        coverArtId = json.optString("coverArt").takeIf(String::isNotBlank),
        songCount = json.optInt("songCount").takeIf { json.has("songCount") },
        year = json.optInt("year").takeIf { json.has("year") },
    )

    private fun toSong(json: JSONObject, album: JSONObject? = null) = Song(
        id = json.optString("id"),
        title = json.optString("title", "Nieznany utwór"),
        artist = json.optString("artist", album?.optString("artist") ?: "Nieznany wykonawca"),
        album = json.optString("album", album?.optString("name") ?: ""),
        albumId = json.optString("albumId").takeIf(String::isNotBlank)
            ?: album?.optString("id")?.takeIf(String::isNotBlank),
        coverArtId = json.optString("coverArt").takeIf(String::isNotBlank)
            ?: album?.optString("coverArt")?.takeIf(String::isNotBlank),
        durationSeconds = json.optInt("duration").takeIf { json.has("duration") },
        bpm = json.optInt("bpm").takeIf { json.has("bpm") && it > 0 },
    )

    private fun toPlaylist(json: JSONObject) = Playlist(
        id = json.optString("id"),
        name = json.optString("name", "Nieznana playlista"),
        owner = json.optString("owner").takeIf(String::isNotBlank),
        isPublic = if (json.has("public") && !json.isNull("public")) json.optBoolean("public") else null,
        songCount = json.optInt("songCount").takeIf { json.has("songCount") },
        durationSeconds = json.optInt("duration").takeIf { json.has("duration") },
        coverArtId = json.optString("coverArt").takeIf(String::isNotBlank),
        songs = json.objects("entry").map { toSong(it) },
    )

    private fun JSONObject?.objects(key: String): List<JSONObject> {
        return when (val value = this?.opt(key)) {
            is JSONObject -> listOf(value)
            is JSONArray -> buildList {
                for (index in 0 until value.length()) {
                    value.optJSONObject(index)?.let(::add)
                }
            }
            else -> emptyList()
        }
    }

    private companion object {
        const val API_VERSION = "1.16.1"
        const val CLIENT_NAME = "OpiekaczPlayer"
        const val NETWORK_TIMEOUT_MS = 15_000
    }
}
