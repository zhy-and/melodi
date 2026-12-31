package com.extraordinary.weaves.tendency.playbacks.second

import com.extraordinary.weaves.tendency.playbacks.ads.PlaybacksAd
import com.extraordinary.weaves.tendency.playbacks.second.transformer.AdvancedBannerTransformer
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.SeekBar
import android.widget.SeekBar.OnSeekBarChangeListener
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Timeline
import androidx.viewpager2.widget.ViewPager2
import com.blankj.utilcode.util.LogUtils
import com.blankj.utilcode.util.SizeUtils
import com.extraordinary.weaves.tendency.application.GlobalMusApp.Companion.isNextPlay
import com.extraordinary.weaves.tendency.playbacks.CustomViewsInfo
import com.extraordinary.weaves.tendency.R
import com.extraordinary.weaves.tendency.playbacks.base.MelodiBaseActivity
import com.extraordinary.interstings.studios.utils.MUSIC_CONSTANT_APP_REFRESH
import com.extraordinary.weaves.tendency.playbacks.ads.PlayerBannerLoader
import com.extraordinary.weaves.tendency.playbacks.database.InternalDatabase
import com.extraordinary.weaves.tendency.databinding.MelodiEiPlaysBinding
import com.extraordinary.weaves.tendency.playbacks.ei.BindingAdapter
import com.extraordinary.weaves.tendency.playbacks.extensions.firebaseLog
import com.extraordinary.weaves.tendency.playbacks.extensions.mediaItems
import com.extraordinary.weaves.tendency.playbacks.extensions.metadata
import com.extraordinary.weaves.tendency.playbacks.extensions.toggleRepeatMode
import com.extraordinary.weaves.tendency.playbacks.second.view.MelodiSecMainPage.Companion.secPlayConnect
import com.extraordinary.weaves.tendency.playbacks.second.view.favorite.MelodiSecFavPage
import com.tencent.mmkv.MMKV
import com.zhpan.bannerview.annotation.APageStyle
import com.zhpan.bannerview.constants.PageStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.extraordinary.interstings.studios.goodads.CommonWeavesStyle
import com.extraordinary.interstings.studios.goodads.MainHomeStudy
import com.extraordinary.interstings.studios.utils.CommonStudyUtils
import java.util.concurrent.TimeUnit
import kotlin.random.Random


class SecPlayer : MelodiBaseActivity() {
    private var playerResumed = false
    private val playerBanner = PlayerBannerLoader(
        canShow = {
            playerResumed && !isFinishing && !isDestroyed &&
                !CommonStudyUtils.interWeavesIsShowing &&
                !CommonStudyUtils.posIsCanShow(PlaybacksAd.PLAYER_BANNER.requestId)
        },
        showCached = ::showCachedBanner,
        request = { MainHomeStudy.homeStudy.initLoadBanners(PlaybacksAd.PLAYER_BANNER.requestId, it) }
    )
    private val refreshBanner = Runnable { playerBanner.refresh() }

    private fun showCachedBanner(): Boolean {
        val position = PlaybacksAd.PLAYER_BANNER.requestId
        val banner = MainHomeStudy.homeStudy.showWeaveNatives(position, this) ?: return false
        binding.mobBans.apply {
            visibility = View.VISIBLE
            setStyles(CommonWeavesStyle.Builder().build())
            setNativeAd(banner)
        }
        handler.removeCallbacks(refreshBanner)
        val seconds = MMKV.defaultMMKV().getInt(MUSIC_CONSTANT_APP_REFRESH, 0)
        if (seconds > 0 && !CommonStudyUtils.posIsCanShow(position)) {
            handler.postDelayed(refreshBanner, TimeUnit.SECONDS.toMillis(seconds.toLong()))
        }
        return true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MainHomeStudy.homeStudy.getShowCyAds(PlaybacksAd.PLAYER_INTER.requestId,this)
        binding = MelodiEiPlaysBinding.inflate(layoutInflater)
        setContentView(binding.root)
        try {
            firebaseLog("event_bp")
            if (secPlayConnect == null || secPlayConnect?.mediaMetadata == null || secPlayConnect?.mediaMetadata?.value == null){
                binding.allImg.visibility = View.VISIBLE
            }else{
                binding.bannerView.visibility = View.VISIBLE
            }
            observeCurrentSong()

            binding.titles.apply {
                lists.visibility = View.VISIBLE
                closeButton.setImageResource(R.mipmap.back_btn)
                nowPlayingText.visibility = View.GONE
                inputSearch.visibility = View.VISIBLE
                closeButton.setOnClickListener {
                    finishCurrent()
                }
                inputSearch.setOnClickListener {
                    firebaseLog("player_to_search")

                    startSearchPage()
                }
                searchEditText.setOnClickListener {
                    firebaseLog("player_to_search")

                    startSearchPage()
                }
                lists.setOnClickListener {
                    firebaseLog("player_to_queue")

                    startQueuePage()
                }
            }
            binding.bannerView?.apply {
                setOffScreenPageLimit(3)
                registerLifecycleObserver(lifecycle)
                setAdapter(BindingAdapter(SizeUtils.dp2px(20f)))
                setIndicatorVisibility(View.GONE)
                setAutoPlay(false)
                setOnPageClickListener({ _: View, position: Int -> itemClick(position) }, true)
                setupBanner(
                    PageStyle.MULTI_PAGE_SCALE,
                    SizeUtils.dp2px(40f),
                )
                // 使用一个标志来避免在初始化时触发页面选择回调
                var isInitialPageSelection = true
                setPageTransformer(AdvancedBannerTransformer())

                registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                    override fun onPageScrolled(i: Int, v: Float, i1: Int) {
                    }

                    override fun onPageSelected(i: Int) {
                        if (isInitialPageSelection) {
                            // 忽略初始化时的第一次回调
                            isInitialPageSelection = false
                            return
                        }
                        viewStatusCurrentSongPosition(i)
                    }

                    override fun onPageScrollStateChanged(i: Int) {
                    }
                })
            }
            if (secPlayConnect == null ||  isFinishing || isDestroyed) return
            lifecycleScope.launch {
                secPlayConnect?.queueWindows?.collect {
                    if (it.isNullOrEmpty()){
                        return@collect
                    }
                    if (it.size == queueList.size && it.size == musicPicts.size){
                        return@collect
                    }
                    queueList.clear()
                    musicPicts.clear()
                    LogUtils.e("refresh","${it.size}")
                    it.forEachIndexed { index, window ->
                        queueList.add(window)
                        musicPicts.add(CustomViewsInfo(window.mediaItem.metadata?.thumbnailUrl,window.mediaItem.metadata?.title))
                    }

                    binding.bannerView.refreshData(musicPicts) // 设置图片源
                    // 修复：在BannerView数据加载完成后，定位到当前正在播放的歌曲位置
                    val currentIndex = secPlayConnect?.currentWindowIndex?.value ?: 0
                    if (currentIndex in 0 until musicPicts.size) {
                        binding.bannerView.post {
                            binding.bannerView.setCurrentItem(currentIndex, false)
                        }
                    }


                }
            }
            refreshLoadingStatus(secPlayConnect?.playbackState?.value ?: Player.STATE_IDLE)
            observePlayerState()
            setupListeners()
        }catch (e : Exception){
            e.printStackTrace()
        }

    }
    private var queueList = mutableListOf<Timeline.Window>()
    override fun onDestroy() {
        observedPlayer?.removeListener(playerListener)
        observedPlayer = null
        super.onDestroy()
        seekMessage?.let {
            handler.removeCallbacks(it)
        }
        handler.removeCallbacks(refreshBanner)
    }
    private lateinit var binding: MelodiEiPlaysBinding

    override fun onResume() {
        super.onResume()
        if (secPlayConnect != null && secPlayConnect?.player?.isPlaying == true) {
            startProgressUpdate()
        }
        playerResumed = true
        playerBanner.refresh()
    }
    private fun randomPlay(){
        try {

            var flag = 0
            secPlayConnect?.player?.mediaItems?.apply {
                forEachIndexed() {  index,its ->
                    if (its?.mediaMetadata?.title == secPlayConnect?.player?.currentMediaItem?.mediaMetadata?.title){
                        flag = index
                    }
                }
                var index =  Random.nextInt(this.size)
                if (index == flag){
                    index =  Random.nextInt(this.size)
                }
                secPlayConnect?.player?.seekToDefaultPosition(index)
                secPlayConnect?.player?.playWhenReady = true

            }
        }catch (e : Exception){
            e.printStackTrace()
        }
    }
    private var musicPicts = mutableListOf<CustomViewsInfo>()
    var isCollect = false
    var data : String?= null

    private var songObserver: Job? = null

    private fun observeCurrentSong() {
        songObserver?.cancel()
        songObserver = lifecycleScope.launch {
            secPlayConnect?.currentSong?.collect { song ->
                isCollect = song?.song?.liked == true
                refreshLikeButton(isCollect)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        observeCurrentSong()
    }

    private val handler = Handler(Looper.getMainLooper())
    private var seekMessage: Runnable? = null
    private fun itemClick(position: Int) {

    }
    private fun setupBanner(
        @APageStyle pageStyle: Int,
        leftRevealWidth: Int,
        rightRevealWidth: Int
    ) {
        var vp = binding.bannerView?: return
        vp.setPageMargin(SizeUtils.dp2px(18f))
            .setScrollDuration(800)
            .setRevealWidth(leftRevealWidth, rightRevealWidth)
            .setPageStyle(pageStyle, 0.85f)
            .create()
    }
    private fun setupBanner(@APageStyle pageStyle: Int, revealWidth: Int) {
        setupBanner(pageStyle, revealWidth, revealWidth)
    }
    // 更新当前歌曲位置
    private fun viewStatusCurrentSongPosition(position: Int) {
//        LogUtils.e(""+position+"viewStatusCurrentSongPosition")
        val currentIndex = secPlayConnect?.currentWindowIndex?.value ?: -1
        if (position == currentIndex) {
            // 位置未改变，不需要操作
            return
        }

        // 只有当位置真正改变时才切换歌曲
        secPlayConnect?.player?.seekToDefaultPosition(position)
        secPlayConnect?.player?.playWhenReady = true

    }
    private fun setupListeners() {

        var database = InternalDatabase.newInstance(this@SecPlayer)
        binding.addFav?.setOnClickListener {
            try {
                firebaseLog("player_collect_btn")

                if (secPlayConnect == null || binding.title.text.contains(getString(R.string.app_name))){
                    startInterActivity(Intent(this, MelodiSecFavPage::class.java), PlaybacksAd.FAVORITES_INTER.requestId,false)
                    return@setOnClickListener
                }
                database.transaction {
                    lifecycleScope.launch {
                        database.songSnapshot(secPlayConnect?.mediaMetadata?.value?.id).let {
                            it?.song?.apply {
                                withContext(Dispatchers.IO){
                                    update(toggleLike())
                                }
                                refreshLikeButton(!it.song.liked)
                            }
                        }
                    }

                }
            }catch (e : Exception){
                e.printStackTrace()
            }




        }

        binding.seekBar?.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser && secPlayConnect != null) {
                    refreshPositionText(progress.toLong())
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {
                seekMessage?.let {
                    handler.removeCallbacks(it)
                }
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                if (secPlayConnect != null) {
                    secPlayConnect?.player?.seekTo(seekBar.progress.toLong())
                    startProgressUpdate()
                }
            }
        })

        binding.playPauseButton?.setOnClickListener { v: View? ->
            if (secPlayConnect == null || binding.title.text.contains(getString(R.string.app_name))){
                startQueuePage()
                firebaseLog("player_empty_click_play_btn")

                return@setOnClickListener
            }
            firebaseLog("player_play_btn")

            if (secPlayConnect != null) {
                if (secPlayConnect?.player?.playbackState == Player.STATE_ENDED) {
                    secPlayConnect?.player?.seekTo(0)
                    secPlayConnect?.player?.playWhenReady = true
                } else {
                    secPlayConnect?.player?.playWhenReady =
                        !secPlayConnect?.player?.playWhenReady!!
                }
            }
        }

        binding.previousButton?.setOnClickListener { v: View? ->
            try {
                if (secPlayConnect == null || binding.title.text.contains(getString(R.string.app_name))){
                    startQueuePage()
                    return@setOnClickListener
                }
                if (secPlayConnect?.player?.repeatMode == REPEAT_MODE_OFF && !isNextPlay){
                    randomPlay()
                    return@setOnClickListener
                }
                if (secPlayConnect != null) {
                    secPlayConnect?.seekToPrevious()
                }
                firebaseLog("player_previous_btn")
            }catch (e : Exception){
                e.printStackTrace()
            }


        }

        binding.nextButton?.setOnClickListener { v: View? ->
            try {
                if (secPlayConnect == null || binding.title.text.contains(getString(R.string.app_name))){
                    startQueuePage()
                    return@setOnClickListener
                }
                if (secPlayConnect?.player?.repeatMode == REPEAT_MODE_OFF && !isNextPlay){
                    randomPlay()
                    return@setOnClickListener
                }
                if (secPlayConnect != null) {
                    secPlayConnect?.seekToNext()
                }
                firebaseLog("player_next_btn")
            }catch (e : Exception){
                e.printStackTrace()
            }


        }

        binding.repeatButton?.setOnClickListener { v: View? ->
            if (secPlayConnect == null || binding.title.text.contains(getString(R.string.app_name))){
                startQueuePage()
                return@setOnClickListener
            }
            if (secPlayConnect != null) {
                secPlayConnect?.player?.toggleRepeatMode()
            }
            firebaseLog("player_repeat_btn")

        }


    }
    private var observedPlayer: Player? = null
    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (binding.allImg.isVisible){
                binding.allImg.visibility = View.GONE
            }
            refreshPlayPauseButton()
            refreshProgress()
            refreshLoadingStatus(playbackState)
        }


        override fun onIsPlayingChanged(isPlaying: Boolean) {
            refreshPlayPauseButton()
            if (isPlaying && secPlayConnect?.isPlaying?.value == true) {
                startProgressUpdate()
            } else {
                seekMessage?.let {
                    handler.removeCallbacks(it)
                }
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            refreshRepeatButton(repeatMode)
        }


        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {

        }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            super.onMediaItemTransition(mediaItem, reason)
            try{
                val currentIndex =  secPlayConnect?.currentWindowIndex?.value ?: -1
                if (currentIndex >= 0 && currentIndex < musicPicts.size){
                    viewStatusBannerToCurrentSong(currentIndex)
                }
            }catch (e : Exception){
                e.printStackTrace()
            }

        }
        override fun onMediaMetadataChanged(metadata: MediaMetadata) {
            binding.positionText.text = "0:00"
            binding.seekBar.progress = 0
            refreshMediaInfo()
        }
    }

    private fun observePlayerState() {
        val player = secPlayConnect?.player ?: return
        observedPlayer = player
        player.addListener(playerListener)

        // 初始化UI状态
        refreshPlayPauseButton()
        refreshRepeatButton(player.repeatMode)
        refreshMediaInfo()
        refreshProgress()
        startProgressUpdate()
    }

    private fun refreshLoadingStatus(playbackState: Int) {
        val isBufferingOrReady = playbackState == Player.STATE_BUFFERING
        if (isBufferingOrReady) {
            try {
                if (binding.anims.isInvisible) {
                    binding.anims.visibility = View.VISIBLE
                    binding.anims.playAnimation()
                }

            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else if (playbackState == Player.STATE_READY) {
            if (binding.anims.isVisible) {
                binding.anims.visibility = View.INVISIBLE
                binding.anims.cancelAnimation()
            }
        }
    }

    private fun refreshPlayPauseButton() {
        if (secPlayConnect == null   || isFinishing || isDestroyed) return
        val isPlaying = secPlayConnect?.player?.isPlaying ?: return
        binding.playPauseButton?.setImageResource(if (isPlaying) R.mipmap.ic_player_pause else R.mipmap.ic_player_play)
    }

    private fun refreshRepeatButton(repeatMode: Int) {
        if ( isFinishing || isDestroyed) return
        when (repeatMode) {
            Player.REPEAT_MODE_OFF -> {
//                playerConnection?.player?.shuffleModeEnabled = true
                binding.repeatButton?.setImageResource(R.mipmap.ic_playmode_random)
            }

            Player.REPEAT_MODE_ONE -> {
//                playerConnection?.player?.shuffleModeEnabled = false
                binding.repeatButton?.setImageResource(R.mipmap.ic_playmode_list_loop)
            }

            Player.REPEAT_MODE_ALL -> {
//                playerConnection?.player?.shuffleModeEnabled = false
                binding.repeatButton?.setImageResource(R.mipmap.ic_playmode_single_loop)
            }
        }
    }

    // 新增方法：根据当前播放歌曲索引更新 XBanner 的位置
    private fun viewStatusBannerToCurrentSong(position: Int) {
        if (binding.bannerView.currentItem == position){
            return
        }
        binding.bannerView.setCurrentItem(position, true)
    }
    private fun refreshMediaInfo() {
        try {
            if (secPlayConnect == null || isFinishing || isDestroyed) return

            secPlayConnect?.mediaMetadata?.value?.let {
                binding.title?.text = it.title
                binding.artist?.text = it?.artists?.joinToString(", ") { it.name }


            }
        }catch (e : Exception){
            e.printStackTrace()
        }


    }

    private fun refreshLikeButton(isLiked: Boolean) {
        if (secPlayConnect == null   || isFinishing || isDestroyed) return
        binding.addFav.setImageResource(if (isLiked) R.mipmap.home_fav_se else R.mipmap.home_fav_un)
        binding.addFav.contentDescription = getString(if (isLiked) R.string.dialog_remove_fav else R.string.dialog_add_fav)
    }

    private fun refreshProgress() {
        try {
            if (secPlayConnect == null || isFinishing || isDestroyed) return

            val duration = secPlayConnect?.player?.duration ?: return
            val position = secPlayConnect?.player?.currentPosition ?: return
            if (duration > 0) {
                binding. seekBar?.max = duration.toInt()
                binding.seekBar?.progress = position.toInt()
                refreshDurationText(duration)
                refreshPositionText(position)
            }
        }catch (e : Exception){
            e.printStackTrace()
        }
    }

    private fun startProgressUpdate() {
        if (secPlayConnect == null   || isFinishing || isDestroyed) return
        seekMessage?.let {
            handler.removeCallbacks(it)
        }
        seekMessage = object : Runnable {
            override fun run() {
                refreshProgress()
                handler.postDelayed(this, 1000)
            }
        }
        seekMessage?.let {
            handler.post(it)
        }
    }

    private fun refreshPositionText(position: Long) {
        binding.positionText?.text = formatDuration(position)
    }

    private fun refreshDurationText(duration: Long) {
        binding.durationText?.text = formatDuration(duration)
    }

    private fun formatDuration(duration: Long): String {
        val minutes = TimeUnit.MILLISECONDS.toMinutes(duration)
        val seconds =
            TimeUnit.MILLISECONDS.toSeconds(duration) - TimeUnit.MINUTES.toSeconds(minutes)
        return String.format("%d:%02d", minutes, seconds)
    }

    override fun onPause() {
        super.onPause()
        seekMessage?.let {
            handler.removeCallbacks(it)
        }
        playerResumed = false
        handler.removeCallbacks(refreshBanner)
    }


}
