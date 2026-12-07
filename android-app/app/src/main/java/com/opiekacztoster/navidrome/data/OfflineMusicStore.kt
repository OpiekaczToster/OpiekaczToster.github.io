package com.opiekacztoster.navidrome.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

class OfflineMusicStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION,
) {
    private val audioDirectory = File(context.applicationContext.filesDir, AUDIO_DIRECTORY)
        .apply { check(mkdirs() || isDirectory) { "Nie udało się utworzyć katalogu pobranej muzyki." } }

    override fun onCreate(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE $TABLE_SONGS (
                $COLUMN_ID TEXT PRIMARY KEY NOT NULL,
                $COLUMN_TITLE TEXT NOT NULL,
                $COLUMN_ARTIST TEXT NOT NULL,
                $COLUMN_ALBUM TEXT NOT NULL,
                $COLUMN_ALBUM_ID TEXT,
                $COLUMN_COVER_ART_ID TEXT,
                $COLUMN_DURATION INTEGER,
                $COLUMN_BPM INTEGER
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    @Synchronized
    @Throws(IOException::class)
    fun download(song: Song, downloadUri: Uri) {
        val destination = audioFile(song.id)
        val temporary = File(audioDirectory, "${destination.name}.part")
        val connection = URL(downloadUri.toString()).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = NETWORK_TIMEOUT_MS
            connection.readTimeout = NETWORK_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "$CLIENT_NAME/0.1.0")
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                throw IOException("Pobieranie utworu nie powiodło się: HTTP $statusCode.")
            }
            connection.inputStream.use { input ->
                temporary.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            if (temporary.length() == 0L) {
                throw IOException("Serwer zwrócił pusty plik utworu.")
            }
            try {
                Files.move(
                    temporary.toPath(),
                    destination.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            writableDatabase.insertWithOnConflict(
                TABLE_SONGS,
                null,
                song.toContentValues(),
                SQLiteDatabase.CONFLICT_REPLACE,
            ).also { rowId ->
                if (rowId == -1L) throw IOException("Nie udało się zapisać metadanych pobranego utworu.")
            }
        } finally {
            connection.disconnect()
            temporary.delete()
        }
    }

    @Synchronized
    fun songs(): List<Song> {
        val songs = mutableListOf<Song>()
        readableDatabase.query(
            TABLE_SONGS,
            null,
            null,
            null,
            null,
            null,
            "$COLUMN_TITLE COLLATE NOCASE",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val song = Song(
                    id = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ID)),
                    title = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_TITLE)),
                    artist = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ARTIST)),
                    album = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ALBUM)),
                    albumId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ALBUM_ID)),
                    coverArtId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_COVER_ART_ID)),
                    durationSeconds = cursor.getIntOrNull(COLUMN_DURATION),
                    bpm = cursor.getIntOrNull(COLUMN_BPM),
                )
                if (audioFile(song.id).isFile) songs += song
            }
        }
        return songs
    }

    @Synchronized
    fun songUri(songId: String): Uri? {
        val file = audioFile(songId)
        return file.takeIf(File::isFile)?.let(Uri::fromFile)
    }

    @Synchronized
    fun remove(songId: String) {
        val file = audioFile(songId)
        if (file.exists() && !file.delete()) {
            throw IOException("Nie udało się usunąć pobranego pliku.")
        }
        writableDatabase.delete(TABLE_SONGS, "$COLUMN_ID = ?", arrayOf(songId))
    }

    private fun audioFile(songId: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(songId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return File(audioDirectory, "$digest.audio")
    }

    private fun Song.toContentValues() = ContentValues().apply {
        put(COLUMN_ID, id)
        put(COLUMN_TITLE, title)
        put(COLUMN_ARTIST, artist)
        put(COLUMN_ALBUM, album)
        put(COLUMN_ALBUM_ID, albumId)
        put(COLUMN_COVER_ART_ID, coverArtId)
        put(COLUMN_DURATION, durationSeconds)
        put(COLUMN_BPM, bpm)
    }

    private fun android.database.Cursor.getIntOrNull(column: String): Int? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getInt(index)
    }

    private companion object {
        const val DATABASE_NAME = "offline_music.db"
        const val DATABASE_VERSION = 1
        const val TABLE_SONGS = "offline_songs"
        const val COLUMN_ID = "song_id"
        const val COLUMN_TITLE = "title"
        const val COLUMN_ARTIST = "artist"
        const val COLUMN_ALBUM = "album"
        const val COLUMN_ALBUM_ID = "album_id"
        const val COLUMN_COVER_ART_ID = "cover_art_id"
        const val COLUMN_DURATION = "duration_seconds"
        const val COLUMN_BPM = "bpm"
        const val AUDIO_DIRECTORY = "offline_audio"
        const val NETWORK_TIMEOUT_MS = 30_000
        const val CLIENT_NAME = "OpiekaczPlayer"
    }
}
