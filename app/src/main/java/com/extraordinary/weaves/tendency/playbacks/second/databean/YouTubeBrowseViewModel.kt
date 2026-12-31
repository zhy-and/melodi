package com.extraordinary.weaves.tendency.playbacks.second.databean

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.extraordinary.weaves.tendency.playbacks.cons.HideExplicitKey
import com.extraordinary.weaves.tendency.playbacks.utils.dataStore
import com.extraordinary.weaves.tendency.playbacks.utils.get
import com.extraordinary.weaves.tendency.playbacks.utils.reportException
import com.zionhuang.innertube.MelodiMusicBe
import com.zionhuang.innertube.pages.BrowseResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

class YouTubeBrowseViewModel @Inject constructor(
    @ApplicationContext context: Context,
    browseId : String,
    params : String,
) : ViewModel() {

    val result = MutableStateFlow<BrowseResult?>(null)
    val isError = MutableStateFlow(false)
    init {
        viewModelScope.launch {
            MelodiMusicBe.browse(browseId, params).onSuccess {
                result.value = it.filterExplicit(context.dataStore.get(HideExplicitKey, false))
            }.onFailure {
                isError.value = true
                reportException(it)
            }
        }
    }
}
