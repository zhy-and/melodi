package com.extraordinary.weaves.tendency.playbacks.second.databean

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.extraordinary.weaves.tendency.playbacks.utils.reportException
import com.zionhuang.innertube.MelodiMusicBe
import com.zionhuang.innertube.models.PlaylistItem
import com.zionhuang.innertube.models.SongItem
import com.zionhuang.innertube.utils.completed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class PlaybacksPlaylistViewModel  constructor(
  playlistid : String,
) : ViewModel() {

    val playlist = MutableStateFlow<PlaylistItem?>(null)
    val isError = MutableStateFlow(false)
    val playlistSongs = MutableStateFlow<List<SongItem>>(emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            MelodiMusicBe.playlist(playlistid).completed()
                .onSuccess { playlistPage ->
                    playlist.value = playlistPage.playlist
                    playlistSongs.value = playlistPage.songs
                }.onFailure {
                    isError.value = true
                    reportException(it)
                }
        }
    }
}
