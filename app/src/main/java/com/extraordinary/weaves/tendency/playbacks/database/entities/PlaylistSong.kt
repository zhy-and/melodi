package com.extraordinary.weaves.tendency.playbacks.database.entities

import androidx.room.Embedded
import androidx.room.Relation
import com.extraordinary.weaves.tendency.playbacks.database.entities.Song

data class PlaylistSong(
    @Embedded val map: PlaylistSongMap,
    @Relation(
        parentColumn = "songId",
        entityColumn = "id",
        entity = SongEntity::class
    )
    val song: Song,
)
