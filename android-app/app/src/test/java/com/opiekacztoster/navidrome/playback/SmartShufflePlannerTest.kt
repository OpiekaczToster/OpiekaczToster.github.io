package com.opiekacztoster.navidrome.playback

import com.opiekacztoster.navidrome.data.Song
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartShufflePlannerTest {
    @Test
    fun regularShuffleKeepsSelectedTrackFirstAndIncludesEveryUniqueSong() {
        val selected = song("selected", "Artist", "Album")
        val songs = listOf(selected, song("one", "Artist", "Album"), song("two", "Other", "Album"), selected)

        val result = ShuffleQueuePlanner.order(songs, selected.id, Random(4))

        assertEquals(selected.id, result.first().id)
        assertEquals(setOf("selected", "one", "two"), result.map(Song::id).toSet())
        assertEquals(3, result.size)
    }

    @Test
    fun preservesSelectedSongFirstAndRemovesDuplicateIds() {
        val selected = song("selected", "Artist", "Album", 120)
        val songs = listOf(selected, song("other", "Other", "Elsewhere"), selected)

        val result = SmartShufflePlanner.order(songs, selected.id, Random(1))

        assertEquals(selected.id, result.first().id)
        assertEquals(listOf("selected", "other"), result.map(Song::id))
    }

    @Test
    fun prefersArtistAndAlbumVarietyBeforeRepeatingCurrentArtist() {
        val current = song("current", "Artist", "Album", 120)
        val sameArtist = song("same", "Artist", "Album", 121)
        val differentArtist = song("different", "Another Artist", "Another Album", 120)

        val result = SmartShufflePlanner.order(
            listOf(current, sameArtist, differentArtist),
            current.id,
            Random(2),
        )

        assertEquals(differentArtist.id, result[1].id)
    }

    @Test
    fun prefersSimilarTempoWhenDiversityIsEqual() {
        val current = song("current", "Artist", "Album", 120)
        val distantTempo = song("distant", "Artist", "Album", 180)
        val similarTempo = song("similar", "Artist", "Album", 123)

        val result = SmartShufflePlanner.order(
            listOf(current, distantTempo, similarTempo),
            current.id,
            Random(3),
        )

        assertEquals(similarTempo.id, result[1].id)
        assertTrue(result.map(Song::id).toSet().size == result.size)
    }

    private fun song(id: String, artist: String, album: String, bpm: Int? = null) = Song(
        id = id,
        title = id,
        artist = artist,
        album = album,
        albumId = null,
        coverArtId = null,
        durationSeconds = null,
        bpm = bpm,
    )
}
