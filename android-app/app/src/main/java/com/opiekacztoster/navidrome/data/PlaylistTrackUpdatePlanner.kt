package com.opiekacztoster.navidrome.data

data class PlaylistTrackUpdate(
    val songIdsToAdd: List<String>,
    val songIndexesToRemove: List<Int>,
)

object PlaylistTrackUpdatePlanner {
    fun replacement(currentSongIds: List<String>, desiredSongIds: List<String>): PlaylistTrackUpdate {
        if (currentSongIds == desiredSongIds) {
            return PlaylistTrackUpdate(emptyList(), emptyList())
        }
        return PlaylistTrackUpdate(
            songIdsToAdd = desiredSongIds,
            songIndexesToRemove = currentSongIds.indices.toList(),
        )
    }
}
