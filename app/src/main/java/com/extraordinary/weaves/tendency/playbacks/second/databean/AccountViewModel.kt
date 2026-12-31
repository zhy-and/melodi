package com.extraordinary.weaves.tendency.playbacks.second.databean

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.extraordinary.weaves.tendency.playbacks.utils.reportException
import com.zionhuang.innertube.MelodiMusicBe
import com.zionhuang.innertube.models.PlaylistItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountViewModel @Inject constructor() : ViewModel() {
    val playlists = MutableStateFlow<List<PlaylistItem>?>(null)

    init {
        viewModelScope.launch {
            MelodiMusicBe.likedPlaylists().onSuccess {
                playlists.value = it
            }.onFailure {
                reportException(it)
            }
        }
    }
}
