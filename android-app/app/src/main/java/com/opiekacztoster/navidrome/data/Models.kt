package com.opiekacztoster.navidrome.data

data class ServerCredentials(
    val baseUrl: String,
    val apiKey: String,
)

data class Album(
    val id: String,
    val name: String,
    val artist: String,
    val coverArtId: String?,
    val songCount: Int?,
    val year: Int?,
)

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: String?,
    val coverArtId: String?,
    val durationSeconds: Int?,
    val bpm: Int?,
)
