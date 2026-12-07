package com.opiekacztoster.navidrome.playback

import com.opiekacztoster.navidrome.data.Song
import kotlin.random.Random

object ShuffleQueuePlanner {
    fun order(
        songs: List<Song>,
        selectedSongId: String,
        random: Random = Random.Default,
    ): List<Song> {
        val uniqueSongs = songs.distinctBy(Song::id)
        val selected = uniqueSongs.firstOrNull { it.id == selectedSongId }
            ?: return uniqueSongs.shuffled(random)
        return listOf(selected) + uniqueSongs
            .filterNot { it.id == selectedSongId }
            .shuffled(random)
    }
}

object SmartShufflePlanner {
    fun order(
        songs: List<Song>,
        selectedSongId: String,
        random: Random = Random.Default,
    ): List<Song> {
        val uniqueSongs = songs.distinctBy(Song::id)
        val selected = uniqueSongs.firstOrNull { it.id == selectedSongId }
            ?: return uniqueSongs
        val remaining = uniqueSongs.filterNot { it.id == selectedSongId }.toMutableList()
        val ordered = mutableListOf(selected)

        while (remaining.isNotEmpty()) {
            val previous = ordered.last()
            val scores = remaining.map { it to score(previous, it) }
            val bestScore = scores.maxOf { it.second }
            val closeCandidates = scores
                .filter { bestScore - it.second <= SCORE_TIE_MARGIN }
                .map { it.first }
            val next = closeCandidates[random.nextInt(closeCandidates.size)]
            ordered += next
            remaining.remove(next)
        }

        return ordered
    }

    private fun score(previous: Song, candidate: Song): Double {
        val sameArtist = previous.artist.trim().equals(candidate.artist.trim(), ignoreCase = true)
        val sameAlbum = previous.album.trim().equals(candidate.album.trim(), ignoreCase = true)
        val diversityScore = (if (sameArtist) -3.0 else 3.0) + (if (sameAlbum) -2.0 else 1.0)
        val previousBpm = previous.bpm?.takeIf { it in MIN_BPM..MAX_BPM } ?: return diversityScore
        val candidateBpm = candidate.bpm?.takeIf { it in MIN_BPM..MAX_BPM } ?: return diversityScore
        val bpmDistance = minOf(
            kotlin.math.abs(previousBpm - candidateBpm),
            kotlin.math.abs(previousBpm * 2 - candidateBpm),
            kotlin.math.abs(previousBpm - candidateBpm * 2),
        )
        val bpmScore = 2.0 * (1.0 - (bpmDistance / MAX_BPM_DISTANCE).coerceIn(0.0, 1.0))
        return diversityScore + bpmScore
    }

    private const val SCORE_TIE_MARGIN = 0.25
    private const val MIN_BPM = 30
    private const val MAX_BPM = 300
    private const val MAX_BPM_DISTANCE = 120.0
}
