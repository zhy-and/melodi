package com.extraordinary.weaves.tendency.playbacks.second.databean

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.extraordinary.weaves.tendency.playbacks.cons.HideExplicitKey
import com.extraordinary.weaves.tendency.playbacks.database.MusicDatabase
import com.extraordinary.weaves.tendency.playbacks.utils.dataStore
import com.extraordinary.weaves.tendency.playbacks.utils.get
import com.extraordinary.weaves.tendency.playbacks.utils.reportException
import com.zionhuang.innertube.MelodiMusicBe
import com.zionhuang.innertube.models.YTItem
import com.zionhuang.innertube.pages.ArtistPage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

class ArtistViewModel  @Inject constructor(
    @ApplicationContext context: Context,
    database: MusicDatabase,
    artistId : String
) : ViewModel() {
    val artistPage = MutableStateFlow<ArtistPage?>(null)
    val itemsData = MutableStateFlow<List<YTItem>>(emptyList())
    val libraryArtist = database.artist(artistId)
        .stateIn(viewModelScope, SharingStarted.Lazily, null)
    val librarySongs = database.artistSongsPreview(artistId)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        viewModelScope.launch {

            MelodiMusicBe.artist(artistId)
                .onSuccess { page ->
//                    artistPage.value = page
                    artistPage.value = page.filterExplicit(context.dataStore.get(HideExplicitKey, false))
                }.onFailure {
                    reportException(it)
                }
        }
    }
}
