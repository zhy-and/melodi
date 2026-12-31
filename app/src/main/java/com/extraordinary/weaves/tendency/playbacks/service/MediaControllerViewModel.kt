package com.extraordinary.weaves.tendency.playbacks.service

import android.app.Application
import android.content.ComponentName
import android.os.Bundle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.extraordinary.weaves.tendency.playbacks.cons.MediaSessionConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import timber.log.Timber

/** One Media3 browser per visible interval of the playbacks home activity. */
class MediaControllerViewModel(application: Application) : AndroidViewModel(application),
    DefaultLifecycleObserver, MediaBrowser.Listener {
    private val token = SessionToken(application, ComponentName(application, MusicService::class.java))
    private val activeBinder = MutableStateFlow<MusicService.MusicBinder?>(null)
    val binder = activeBinder.asStateFlow()
    private var browser: MediaBrowser? = null
    private var connection: Job? = null

    override fun onStart(owner: LifecycleOwner) {
        connection = viewModelScope.launch {
            val future = MediaBrowser.Builder(getApplication(), token).setListener(this@MediaControllerViewModel)
                .buildAsync()
            try {
                val current = future.await()
                browser = current
                val result = current.sendCustomCommand(MediaSessionConstants.CommandGetBinder, Bundle.EMPTY).await()
                check(result.resultCode == SessionResult.RESULT_SUCCESS)
                activeBinder.value = result.extras.getBinder(MediaSessionConstants.EXTRA_MUSIC_BINDER)
                    as MusicService.MusicBinder
                awaitCancellation()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.e(error, "Could not connect to the playback service")
            } finally {
                activeBinder.value = null
                browser = null
                MediaController.releaseFuture(future)
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        connection?.cancel()
        connection = null
    }

    override fun onDisconnected(controller: MediaController) {
        if (browser === controller) connection?.cancel()
    }
}
