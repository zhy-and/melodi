package com.extraordinary.weaves.tendency.online.database.entities

import androidx.compose.runtime.Immutable
import androidx.room.Embedded
import androidx.room.Relation
import com.extraordinary.weaves.tendency.online.database.entities.Song

@Immutable
data class EventWithSong(
    @Embedded
    val event: Event,
    @Relation(
        entity = SongEntity::class,
        parentColumn = "songId",
        entityColumn = "id"
    )
    val song: Song,
)
