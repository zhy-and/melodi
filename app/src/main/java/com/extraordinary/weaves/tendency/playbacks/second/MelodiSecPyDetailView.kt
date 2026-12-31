package com.extraordinary.weaves.tendency.playbacks.second

import com.extraordinary.weaves.tendency.playbacks.ads.PlaybacksAd
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.blankj.utilcode.util.LogUtils
import com.bumptech.glide.Glide
import com.google.android.gms.ads.nativead.NativeAd
import com.gyf.immersionbar.ImmersionBar
import com.extraordinary.weaves.tendency.R
import com.extraordinary.weaves.tendency.playbacks.base.MelodiBaseActivity
import com.extraordinary.weaves.tendency.playbacks.bean.MediaMetadata
import com.extraordinary.weaves.tendency.playbacks.cons.MESSAGE_MSG_CODE
import com.extraordinary.interstings.studios.utils.MUSIC_CONSTANT_APP_REFRESH
import com.extraordinary.interstings.studios.services.NativeWeavesListener
import com.extraordinary.weaves.tendency.databinding.MelodiSecAlbumPageBinding
import com.extraordinary.weaves.tendency.playbacks.extensions.currentMetadata
import com.extraordinary.weaves.tendency.playbacks.extensions.firebaseLog
import com.extraordinary.weaves.tendency.playbacks.roundOptions2
import com.extraordinary.weaves.tendency.playbacks.second.view.MelodiSecMainPage.Companion.secPlayConnect
import com.extraordinary.weaves.tendency.playbacks.second.databean.PlaybacksPlaylistViewModel
import com.extraordinary.weaves.tendency.playbacks.service.queues.YouTubeQueue
import com.tencent.mmkv.MMKV
import com.zionhuang.innertube.models.WatchEndpoint
import kotlinx.coroutines.launch
import com.extraordinary.interstings.studios.goodads.CommonWeavesStyle
import com.extraordinary.interstings.studios.goodads.MainHomeStudy
import com.extraordinary.interstings.studios.utils.CommonStudyUtils
import timber.log.Timber

class MelodiSecPyDetailView : MelodiBaseActivity() {

    private var playList: WatchEndpoint?= null
    private lateinit var binding: MelodiSecAlbumPageBinding
    private lateinit var newReleaseAlbumsAdapter: SecDetailSongsAdapter
    override fun onResume() {
        super.onResume()
        if (secPlayConnect != null && secPlayConnect?.player?.currentMetadata != null){
            secPlayConnect?.mediaMetadata?.let {
                bottomSettingChange(it.value)
            }
        }
        loadSpeNative()
    }

    private fun bottomSettingChange(metadata: MediaMetadata?) {
        addUIPlayer(binding.melodiIncContainerPlay.artist,binding.melodiIncContainerPlay.title,binding.melodiIncContainerPlay.thumbnail,metadata)
    }
    private val handler: Handler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            super.handleMessage(msg)
            when (msg?.what) {
                MESSAGE_MSG_CODE -> {
                    loadSpeNative()
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (handler?.hasMessages(MESSAGE_MSG_CODE) == true){
            handler?.removeMessages(MESSAGE_MSG_CODE)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler?.removeCallbacksAndMessages(null)
    }


    private fun loadSpeNative() {
        val normalBan: NativeAd? = MainHomeStudy.homeStudy.showWeaveNatives(
            PlaybacksAd.PLAYLIST_BANNER.requestId, this)
        if (normalBan == null) {
            if (CommonStudyUtils.interWeavesIsShowing) {
                LogUtils.e("playListDetBanner  ban inter is showing return------")
                return
            }
            if (isFinishing || isDestroyed) {
                LogUtils.e("playListDetBanner  ban destroy  return------")
                return
            }
            if (CommonStudyUtils.posIsCanShow(PlaybacksAd.PLAYLIST_BANNER.requestId)) {
                LogUtils.e("playListDetBanner  ban limit  return------")
                return
            }
            MainHomeStudy.homeStudy.initLoadBanners(PlaybacksAd.PLAYLIST_BANNER.requestId,object :
                NativeWeavesListener {
                override fun nativeIsWeavesSuc(sucFlag: Boolean) {
                    if (isFinishing || isDestroyed) {
                        return
                    }
                    if (sucFlag) {
                        LogUtils.e("playListDetBanner  ban load  suc------")
                        loadSpeNative()
                    }
                }
            })
        } else {
            LogUtils.e("playListDetBanner  ban show  suc------")
            binding?.mobBans?.let {
                it.visibility = View.VISIBLE
                it.setStyles(CommonWeavesStyle.Builder().build())
                it.setNativeAd(normalBan)
                if(!CommonStudyUtils.posIsCanShow(PlaybacksAd.PLAYLIST_BANNER.requestId)){
                    val cts = MMKV.defaultMMKV().getInt(MUSIC_CONSTANT_APP_REFRESH, 0)
                    if (cts != 0){
                        handler.removeMessages(MESSAGE_MSG_CODE)
                        handler.sendEmptyMessageDelayed(MESSAGE_MSG_CODE,(cts * 1000).toLong())
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MainHomeStudy.homeStudy.getShowCyAds(PlaybacksAd.PLAYLIST_INTER.requestId,this)

        binding = MelodiSecAlbumPageBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ImmersionBar.with(this).transparentStatusBar().titleBar(binding.topCon.root).init()
//        binding.playBtns.visibility = View.GONE
        val albumViewModel = intent?.getStringExtra("playlistId")?.let {
            PlaybacksPlaylistViewModel(it)
        }
        binding.loadings.post {
            binding.loadings.visibility = View.VISIBLE
            binding.loadings.startShimmerAnimation()
        }
        binding.topCon.apply {
            lists.visibility = View.VISIBLE
            searchEditText.setOnClickListener {
                startSearchPage()
            }
            lists.setOnClickListener {
                startQueuePage()
            }
            inputSearch.setOnClickListener {
                startSearchPage()
            }
            closeButton.setOnClickListener {
                finishCurrent()
            }
        }
        binding.playBtns.setOnClickListener {
            firebaseLog("playlist_det_play_btn")
            playList?.let {
                secPlayConnect?.playQueue(YouTubeQueue(it))
                startPlayerPage()
            }
        }
        binding.container.setOnClickListener {
            playList?.let {
                secPlayConnect?.playQueue(YouTubeQueue(it))
                startPlayerPage()
            }
        }
        binding.melodiIncContainerPlay.container.setOnClickListener {
            startPlayerPage()
        }
        lifecycleScope.launch {

//            withContext(Dispatchers.IO){
                albumViewModel?.playlist?.collect {
                    Timber.e(it.toString())
                    if (it == null) {
                        return@collect
                    }

                    binding.loadings.visibility = View.GONE
                    binding.loadings.stopShimmerAnimation()
                    // Set data to adapters
//                    withContext(Dispatchers.Main){
                        it?.apply {
                            it.shuffleEndpoint?.let { a->
                                playList = a
//                                binding.playBtns.visibility = View.VISIBLE
                            }
                            binding.titles.text = it.title
                            binding.artists.text = it.songCountText+" "
                                Glide.with(this@MelodiSecPyDetailView)
                                    .load(it.thumbnail)
                                    .apply(roundOptions2)
                                    .thumbnail(
                                        Glide.with(this@MelodiSecPyDetailView)
                                            .load(R.mipmap.item_album_logo)
                                            .apply(roundOptions2)
                                    )
                                    .into(binding.thumbnailo)

                            albumViewModel?.playlistSongs?.collect {
                                Timber.e(it.toString())
                                if (it == null) {
                                    return@collect
                                }
                                // Set data to adapters
//                    withContext(Dispatchers.Main){
                                it?.apply {

                                    newReleaseAlbumsAdapter.submitList(it)
                                }
//                    }

                            }

                        }
//                    }

                }

//            }





}
        lifecycleScope.launch {

            secPlayConnect?.mediaMetadata?.collect{
                bottomSettingChange(it)
            }

        }
        lifecycleScope.launch {
            try{
                albumViewModel?.isError?.collect{
                    if (it) {
                        LogUtils.e("error")
                        if (isFinishing || isDestroyed){
                            return@collect
                        }
                        if (binding?.loadings?.isVisible == true){
                            binding?.loadings?.visibility = View.GONE
                            binding?.loadings?.stopShimmerAnimation()
                        }
                    }
                }
            }catch (e : Exception){
                e.printStackTrace()
            }

        }
        lifecycleScope.launch {
            secPlayConnect?.isPlaying?.collect{
                if (it){
                    binding.melodiIncContainerPlay.playPauseButton.setImageResource(R.mipmap.ic_bottom_bar_pause)
                }else{
                    binding.melodiIncContainerPlay.playPauseButton.setImageResource(R.mipmap.ic_bottom_bar_play)
                }
            }
        }

//            }
        newReleaseAlbumsAdapter = SecDetailSongsAdapter(homeActivity = this@MelodiSecPyDetailView)

        binding.listRecycleview.layoutManager = LinearLayoutManager(this@MelodiSecPyDetailView)
        binding.listRecycleview.adapter = newReleaseAlbumsAdapter
        }
    
    
    
}
