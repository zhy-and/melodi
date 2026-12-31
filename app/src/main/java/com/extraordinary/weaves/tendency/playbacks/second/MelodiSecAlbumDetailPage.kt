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
import com.extraordinary.weaves.tendency.playbacks.database.InternalDatabase
import com.extraordinary.weaves.tendency.playbacks.database.entities.AlbumWithSongs
import com.extraordinary.weaves.tendency.databinding.MelodiSecAlbumPageBinding
import com.extraordinary.weaves.tendency.playbacks.extensions.currentMetadata
import com.extraordinary.weaves.tendency.playbacks.extensions.firebaseLog
import com.extraordinary.weaves.tendency.playbacks.roundOptions2
import com.extraordinary.weaves.tendency.playbacks.second.view.MelodiSecMainPage.Companion.secPlayConnect
import com.extraordinary.weaves.tendency.playbacks.second.databean.AlbumViewModel
import com.extraordinary.weaves.tendency.playbacks.service.queues.LocalAlbumRadio
import com.tencent.mmkv.MMKV
import kotlinx.coroutines.launch
import com.extraordinary.interstings.studios.goodads.CommonWeavesStyle
import com.extraordinary.interstings.studios.goodads.MainHomeStudy
import com.extraordinary.interstings.studios.utils.CommonStudyUtils
import timber.log.Timber

class MelodiSecAlbumDetailPage : MelodiBaseActivity() {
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
            PlaybacksAd.ALBUM_BANNER.requestId, this)
        if (normalBan == null) {
            if (CommonStudyUtils.interWeavesIsShowing) {
                LogUtils.e("albumDetBanner  ban inter is showing return------")
                return
            }
            if (isFinishing || isDestroyed) {
                LogUtils.e("albumDetBanner  ban destroy  return------")
                return
            }
            if (CommonStudyUtils.posIsCanShow(PlaybacksAd.ALBUM_BANNER.requestId)) {
                LogUtils.e("albumDetBanner  ban limit  return------")
                return
            }
            MainHomeStudy.homeStudy.initLoadBanners(PlaybacksAd.ALBUM_BANNER.requestId,object :
                NativeWeavesListener {
                override fun nativeIsWeavesSuc(sucFlag: Boolean) {
                    if (isFinishing || isDestroyed) {
                        return
                    }
                    if (sucFlag) {
                        LogUtils.e("albumDetBanner  ban load  suc------")
                        loadSpeNative()
                    }
                }
            })
        } else {
            LogUtils.e("albumDetBanner  ban show  suc------")
            binding?.mobBans?.let {
                it.visibility = View.VISIBLE
                it.setStyles(CommonWeavesStyle.Builder().build())
                it.setNativeAd(normalBan)
                if(!CommonStudyUtils.posIsCanShow(PlaybacksAd.ALBUM_BANNER.requestId)){
                    val cts = MMKV.defaultMMKV().getInt(MUSIC_CONSTANT_APP_REFRESH, 0)
                    if (cts != 0){
                        handler.removeMessages(MESSAGE_MSG_CODE)
                        handler.sendEmptyMessageDelayed(MESSAGE_MSG_CODE,(cts * 1000).toLong())
                    }
                }
            }
        }
    }
    private var albumSongs: AlbumWithSongs? = null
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

    private  var secReleaseAlbumAdapter: SecReleaseAlbumAdapter?= null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MainHomeStudy.homeStudy.getShowCyAds(PlaybacksAd.ALBUM_INTER.requestId,this)

        binding = MelodiSecAlbumPageBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ImmersionBar.with(this).transparentStatusBar().titleBar(binding.topCon.root).init()

        val albumViewModel = intent?.getStringExtra("albumId")?.let {
            AlbumViewModel(
                InternalDatabase.newInstance(this), it

            )
        }
        binding.topCon.apply {
            lists.visibility = View.VISIBLE
            lists.setOnClickListener {
                startQueuePage()
            }

            inputSearch.setOnClickListener {
                startSearchPage()
            }
            searchEditText.setOnClickListener {
                startSearchPage()
            }
            closeButton.setOnClickListener {
                finishCurrent()
            }
        }
        secReleaseAlbumAdapter = SecReleaseAlbumAdapter(this@MelodiSecAlbumDetailPage)

        binding.playBtns.setOnClickListener {
            firebaseLog("album_det_play_btn")
            albumSongs?.let {
                secPlayConnect?.playQueue(LocalAlbumRadio(it))
               startPlayerPage()
            }
        }
        binding.recRecycleview.layoutManager = LinearLayoutManager(this,LinearLayoutManager.HORIZONTAL, false)
        binding.recRecycleview.adapter = secReleaseAlbumAdapter
        binding.container.setOnClickListener {
            firebaseLog("album_det_play_btn")
            albumSongs?.let {
                secPlayConnect?.playQueue(LocalAlbumRadio(it))
               startPlayerPage()
            }
        }
        binding.loadings.post {
            binding.loadings.visibility = View.VISIBLE
            binding.loadings.startShimmerAnimation()
        }
        binding.melodiIncContainerPlay.container.setOnClickListener {
            startPlayerPage()
        }
        lifecycleScope.launch {
//              database.quickPicks()
//                    .first().shuffled().take(20).forEach {
//                        Log.e("quickPicks-----",it.toString())
//                  }
//
//                val fromTimeStamp = System.currentTimeMillis() - 86400000 * 7 * 2
//
//                database.mostPlayedSongs(fromTimeStamp, limit = 15, offset = 5)
//                    .first().shuffled().take(10).forEach {
//                        Log.e("keep -----",it.toString())
//                    }

                albumViewModel?.songLists?.collect {
                    Timber.e(it.toString())
                    if (it == null) {
                        return@collect
                    }
                    if (isFinishing || isDestroyed) {
                        return@collect
                    }
                    binding.container.visibility = View.VISIBLE
                    binding.loadings.visibility = View.GONE
                    binding.loadings.stopShimmerAnimation()
                    binding.titles.text = it.firstOrNull()?.album?.name
                    binding.artists.text =  it.firstOrNull()?.artists?.joinToString(", ") { it.name }
                            Glide.with(this@MelodiSecAlbumDetailPage)
                                .load(it.firstOrNull()?.thumbnail)
                                .apply(roundOptions2)
                                .thumbnail(
                                    Glide.with(this@MelodiSecAlbumDetailPage)
                                        .load(R.mipmap.item_album_logo)
                                        .apply(roundOptions2)
                                )
                                .into(binding.thumbnailo)

                    // Set data to adapters
                        it?.apply {
                            newReleaseAlbumsAdapter = SecDetailSongsAdapter(true,albumSongs,this@MelodiSecAlbumDetailPage)
                            binding.listRecycleview.layoutManager = LinearLayoutManager(this@MelodiSecAlbumDetailPage)
                            binding.listRecycleview.adapter = newReleaseAlbumsAdapter
                            newReleaseAlbumsAdapter?.submitList(this)
                        }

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
            albumViewModel?.albumWithSongs?.collect {
                if (it == null){
                    return@collect
                }
                albumSongs = it
            }
        }
        lifecycleScope.launch {
            try {
                albumViewModel?.otherVersions?.collect{
                    if (it.isNullOrEmpty() || isDestroyed || isFinishing){
                        return@collect
                    }
                    binding.newReleaseTitle.visibility = View.VISIBLE
                    it?.apply {
                        secReleaseAlbumAdapter?.submitList(this)
                    }
                }
            }catch (e : Exception){
                e.printStackTrace()
            }

        }
        lifecycleScope.launch {

            secPlayConnect?.mediaMetadata?.collect{
                bottomSettingChange(it)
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


    }
}
