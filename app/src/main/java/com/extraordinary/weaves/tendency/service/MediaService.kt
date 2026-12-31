package com.extraordinary.weaves.tendency.service

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.util.Log
import com.extraordinary.weaves.tendency.AppStart
import com.extraordinary.weaves.tendency.global.AppConfig
import com.extraordinary.weaves.tendency.widget.MusicPlayerAppWidgetProvider
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.RemoteException
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.extraordinary.weaves.tendency.global.AppConfig.Companion.ACTION_CANCEL
import com.extraordinary.weaves.tendency.global.AppConfig.Companion.ACTION_NEXT
import com.extraordinary.weaves.tendency.global.AppConfig.Companion.ACTION_PAUSE_RESUME
import com.extraordinary.weaves.tendency.global.AppConfig.Companion.ACTION_PREV
import com.extraordinary.weaves.tendency.core.MusicControl
import com.extraordinary.weaves.tendency.PreferencesManager
import com.extraordinary.weaves.tendency.R
import com.extraordinary.weaves.tendency.core.SimpleAudioPlayer
import com.extraordinary.weaves.tendency.bean.IMediaService
import com.extraordinary.weaves.tendency.bean.Music


/**
 * 这个服务单独开启一个进程，用来在Android系统后台播放音乐。
 */
class MediaService : Service(){

    /**
     * 音乐播放流程控制。
     */
    private lateinit var mc: MusicControl
    private var binder: IBinder? = null

    /**
     * 更新通知栏。
     */
    private lateinit var notificationManager: NotificationManager
    private lateinit var session: MediaSession
    private var foreground = false
    private val refreshPlayback = Runnable { updatePlayback() }
    private var controlBroadcast: ControlBroadcast? = null
    private var prefsManager: PreferencesManager? = null
    private var simplePlayer: SimpleAudioPlayer? = null
    private val playbackBridgeHandler = Handler(Looper.getMainLooper())
    private val playbackBridgeTicker = object : Runnable {
        override fun run() {
            if (::mc.isInitialized && mc.isPlaying) {
                mc.publishPlaybackBridgeSnapshot()
            }
            playbackBridgeHandler.postDelayed(this, 15_000L)
        }
    }

    override fun onBind(intent: Intent): IBinder? {
        binder = MediaServiceImpl()
        return binder
    }



    inner class ControlBroadcast : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_PAUSE_RESUME -> {
                    if (mc.isPlaying) {
                        mc.pause()
                    } else {
                        mc.replay()
                    }
                }
                ACTION_NEXT -> mc.next()
                ACTION_PREV -> mc.prev()
                ACTION_CANCEL -> mc.stop()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.CUPCAKE)
    fun killAllOtherProcess(context: Context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val appProcessList = am.runningAppProcesses ?: return
        for (ai in appProcessList) {
            if (ai.uid == android.os.Process.myUid() && ai.pid != android.os.Process.myPid()) {
                android.os.Process.killProcess(ai.pid)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        controlBroadcast = ControlBroadcast()
        val filter = IntentFilter()
        filter.addAction(ACTION_PAUSE_RESUME)
        filter.addAction(ACTION_PREV)
        filter.addAction(ACTION_NEXT)
        filter.addAction(ACTION_CANCEL)
        ContextCompat.registerReceiver(this, controlBroadcast, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        prefsManager = PreferencesManager(this)
        simplePlayer = SimpleAudioPlayer(this)
        mc = MusicControl(this)
        session = MediaSession(this, "LocalPlayback").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { if (!mc.isPlaying) mc.replay() }
                override fun onPause() { mc.pause() }
                override fun onSkipToNext() { mc.next() }
                override fun onSkipToPrevious() { mc.prev() }
                override fun onStop() { mc.stop() }
            })
            setSessionActivity(PendingIntent.getActivity(this@MediaService, NOTIFICATION_ID,
                AppStart.shortcut(this@MediaService).putExtra(MusicPlayerAppWidgetProvider.EXTRA_OPEN_PLAYER, true),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
        if (Build.VERSION.SDK_INT >= 26) {
            notificationManager.createNotificationChannel(NotificationChannel(
                CHANNEL_ID, getString(R.string.widget_label), NotificationManager.IMPORTANCE_LOW))
        }
        // AIDL calls arrive on Binder threads. Collapse prepare/play into one main-thread update.
        mc.setPlaybackChangedListener {
            playbackBridgeHandler.removeCallbacks(refreshPlayback)
            if (mc.playState == AppConfig.MPS_PREPARE) {
                playbackBridgeHandler.postDelayed(refreshPlayback, 150L)
            } else {
                playbackBridgeHandler.post(refreshPlayback)
            }
        }
        playbackBridgeHandler.postDelayed(playbackBridgeTicker, 15_000L)
    }

    override fun onDestroy() {
        super.onDestroy()
        mc.setPlaybackChangedListener(null)
        playbackBridgeHandler.removeCallbacksAndMessages(null)
        session.release()
        notificationManager.cancel(NOTIFICATION_ID)
        unregisterReceiver(controlBroadcast)
        mc.exit()
        simplePlayer?.exit()
    }

    private inner class MediaServiceImpl : IMediaService.Stub(), IBinder {

        @Throws(RemoteException::class)
        override fun play(pos: Int): Boolean {
            return mc.play(pos)
        }

        @Throws(RemoteException::class)
        override fun playById(id: Int): Boolean {
            return mc.playById(id)
        }

        @Throws(RemoteException::class)
        override fun playByPath(path: String) {
            mc.play(path)
        }

        @Throws(RemoteException::class)
        override fun playByUrl(music: Music, url: String) {
            mc.playByUrl(music, url)
        }

        @Throws(RemoteException::class)
        override fun replay(): Boolean {
            return mc.replay()
        }

        @Throws(RemoteException::class)
        override fun pause(): Boolean {
            return mc.pause()
        }

        @Throws(RemoteException::class)
        override fun prev(): Boolean {
            return mc.prev()
        }

        @Throws(RemoteException::class)
        override fun next(): Boolean {
            return mc.next()
        }

        @Throws(RemoteException::class)
        override fun stop() {
            mc.stop()
        }

        @Throws(RemoteException::class)
        override fun duration(): Int {
            return mc.duration()
        }

        @Throws(RemoteException::class)
        override fun setCurMusic(music: Music) {
            return mc.setCurMusic(music)
        }

        @Throws(RemoteException::class)
        override fun position(): Int {
            return mc.position()
        }

        @Throws(RemoteException::class)
        override fun pendingProgress(): Int {
            return mc.pendingProgress()
        }

        @Throws(RemoteException::class)
        override fun seekTo(progress: Int): Boolean {
            return mc.seekTo(progress)
        }

        @Throws(RemoteException::class)
        override fun refreshPlaylist(playlist: List<Music>) {
            mc.refreshPlaylist(playlist)
        }

        @Throws(RemoteException::class)
        override fun setBassBoost(strength: Int) {
            mc.setBassBoost(strength)
        }

        @Throws(RemoteException::class)
        override fun setEqualizer(bandLevels: IntArray) {
            mc.setEqualizer(bandLevels)
        }

        @Throws(RemoteException::class)
        override fun getEqualizerFreq(): IntArray {
            return mc.equalizerFreq
        }

        @Throws(RemoteException::class)
        override fun getPlayState(): Int {
            return mc.playState
        }

        @Throws(RemoteException::class)
        override fun getPlayMode(): Int {
            return mc.playMode
        }

        @Throws(RemoteException::class)
        override fun setPlayMode(mode: Int) {
            mc.playMode = mode
        }

        @Throws(RemoteException::class)
        override fun getCurMusicId(): Int {
            // 获取的是歌曲的id，而非数据库主键id
            return mc.curMusic?.songId ?: -1
        }
        @Throws(RemoteException::class)
        override fun getCurrentIndex(): Int {
            // 获取的是当前播放位置index
            return mc.curMusic?.songId ?: -1
        }

        @Throws(RemoteException::class)
        override fun loadCurMusic(music: Music): Boolean {
            return mc.loadCurMusic(music)
        }

        @Throws(RemoteException::class)
        override fun getCurMusic(): Music? {
            return mc.curMusic
        }

        @Throws(RemoteException::class)
        override fun getPlaylist(): List<Music> {
            return mc.playlist
        }
    }


    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    private fun updatePlayback() {
        val state = mc.playState
        val playing = state == AppConfig.MPS_PLAYING
        val song = mc.curMusic
        if (song == null || (!playing && state != AppConfig.MPS_PAUSE)) {
            if (session.isActive) {
                session.isActive = false
                session.setPlaybackState(null)
                stopForeground(STOP_FOREGROUND_REMOVE)
                notificationManager.cancel(NOTIFICATION_ID)
                foreground = false
                stopSelf()
            }
            return
        }

        session.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, song.musicName)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, song.artist)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, song.duration.toLong())
            .build())
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_STOP)
            .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                mc.position().toLong(), if (playing) 1f else 0f)
            .build())
        session.isActive = true

        val notification = playbackNotification(song, playing)
        if (playing && !foreground) {
            try {
                // The existing application binding alone does not give the service a started lifetime.
                startService(Intent(this, MediaService::class.java))
                startForeground(NOTIFICATION_ID, notification)
                foreground = true
            } catch (e: IllegalStateException) {
                Log.w("MediaService", "Playback foreground start rejected", e)
                stopSelf()
                mc.pause()
            }
        } else {
            if (!playing && foreground) {
                stopForeground(STOP_FOREGROUND_DETACH)
                foreground = false
                stopSelf()
            }
            notificationManager.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun playbackNotification(song: Music, playing: Boolean): Notification {
        fun control(icon: Int, label: Int, action: String): Notification.Action {
            val intent = PendingIntent.getBroadcast(this, 0, Intent(action).setPackage(packageName),
                PendingIntent.FLAG_IMMUTABLE)
            return Notification.Action.Builder(Icon.createWithResource(this, icon), getString(label), intent).build()
        }
        val toggle = if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID)
            else Notification.Builder(this)
        if (Build.VERSION.SDK_INT >= 31) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return builder
            .setSmallIcon(R.drawable.ic_notif_toolbar_note)
            .setContentTitle(song.musicName)
            .setContentText(song.artist)
            .setContentIntent(session.controller.sessionActivity)
            .setOnlyAlertOnce(true)
            .setOngoing(playing)
            .setShowWhen(false)
            .addAction(control(android.R.drawable.ic_media_previous, R.string.widget_prev, ACTION_PREV))
            .addAction(control(toggle, R.string.widget_play_pause, ACTION_PAUSE_RESUME))
            .addAction(control(android.R.drawable.ic_media_next, R.string.widget_next, ACTION_NEXT))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken)
                .setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "local_music_playback"
        private const val NOTIFICATION_ID = 0x100
    }
}
