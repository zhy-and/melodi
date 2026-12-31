package com.extraordinary.weaves.tendency.playbacks.service.queues

import androidx.media3.common.MediaItem
import com.extraordinary.weaves.tendency.playbacks.bean.MediaMetadata
import com.zionhuang.innertube.MelodiMusicBe
import com.zionhuang.innertube.models.WatchEndpoint
import com.extraordinary.weaves.tendency.playbacks.database.entities.AlbumWithSongs
import com.extraordinary.weaves.tendency.playbacks.extensions.toMediaItem
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext

class LocalAlbumRadio(
    private val albumWithSongs: AlbumWithSongs,
    private val startIndex: Int = 0,
) : Queue {
    override val preloadItem: MediaMetadata? = null

    private lateinit var playlistId: String
    private val endpoint: WatchEndpoint
        get() = WatchEndpoint(
            playlistId = playlistId,
            params = "wAEB"
        )

    private var continuation: String? = null
    private var firstTimeLoaded: Boolean = false

    override suspend fun getInitialStatus(): Queue.Status = withContext(IO) {
        Queue.Status(
            title = albumWithSongs.album.title,
            items = albumWithSongs.songs.map { it.toMediaItem() },
            mediaItemIndex = startIndex
        )
    }

    override fun hasNextPage(): Boolean = !firstTimeLoaded || continuation != null

    override suspend fun nextPage(): List<MediaItem> = withContext(IO) {
        if (!firstTimeLoaded) {
            playlistId = MelodiMusicBe.album(albumWithSongs.album.id).getOrThrow().album.playlistId
            val nextResult = MelodiMusicBe.next(endpoint, continuation).getOrThrow()
            continuation = nextResult.continuation
            firstTimeLoaded = true
            return@withContext nextResult.items.subList(albumWithSongs.songs.size, nextResult.items.size).map { it.toMediaItem() }
        }
        return@withContext emptyList()
//        val nextResult = YouTube.next(endpoint, continuation).getOrThrow()
//        continuation = nextResult.continuation
//        nextResult.items.map { it.toMediaItem() }
    }
}
