package com.opiekacztoster.navidrome.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistTrackUpdatePlannerTest {
    @Test
    fun replacementRemovesOriginalIndexesThenAddsDesiredOrder() {
        val update = PlaylistTrackUpdatePlanner.replacement(
            currentSongIds = listOf("first", "removed", "last"),
            desiredSongIds = listOf("last", "new", "last"),
        )

        assertEquals(listOf("last", "new", "last"), update.songIdsToAdd)
        assertEquals(listOf(0, 1, 2), update.songIndexesToRemove)
    }

    @Test
    fun unchangedTracksProduceNoMutations() {
        val update = PlaylistTrackUpdatePlanner.replacement(
            currentSongIds = listOf("first", "second"),
            desiredSongIds = listOf("first", "second"),
        )

        assertEquals(emptyList<String>(), update.songIdsToAdd)
        assertEquals(emptyList<Int>(), update.songIndexesToRemove)
    }

    @Test
    fun emptyPlaylistReplacementRemovesEveryExistingTrack() {
        val update = PlaylistTrackUpdatePlanner.replacement(
            currentSongIds = listOf("first", "second"),
            desiredSongIds = emptyList(),
        )

        assertEquals(emptyList<String>(), update.songIdsToAdd)
        assertEquals(listOf(0, 1), update.songIndexesToRemove)
    }
}
