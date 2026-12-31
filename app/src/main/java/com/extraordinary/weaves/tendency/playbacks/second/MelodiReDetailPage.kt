package com.extraordinary.weaves.tendency.playbacks.second

import com.extraordinary.weaves.tendency.playbacks.ads.PlaybacksAd
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.blankj.utilcode.util.LogUtils
import com.blankj.utilcode.util.SizeUtils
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
import com.extraordinary.weaves.tendency.databinding.MelodiSecReleaseDetailBinding
import com.extraordinary.weaves.tendency.playbacks.extensions.currentMetadata
import com.extraordinary.weaves.tendency.playbacks.options
import com.extraordinary.weaves.tendency.playbacks.randomBitmap
import com.extraordinary.weaves.tendency.playbacks.second.view.MelodiSecMainPage.Companion.secPlayConnect
import com.zionhuang.innertube.models.AlbumItem
import com.extraordinary.weaves.tendency.playbacks.second.databean.NewReleaseViewModel
import com.extraordinary.weaves.tendency.playbacks.utils.joinByBullet
import com.tencent.mmkv.MMKV
import kotlinx.coroutines.launch
import com.extraordinary.interstings.studios.goodads.CommonWeavesStyle
import com.extraordinary.interstings.studios.goodads.MainHomeStudy
import com.extraordinary.interstings.studios.utils.CommonStudyUtils
import timber.log.Timber

class MelodiReDetailPage : MelodiBaseActivity() {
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
            PlaybacksAd.RELEASES_BANNER.requestId, this)
        if (normalBan == null) {
            if (CommonStudyUtils.interWeavesIsShowing) {
                LogUtils.e("homeReleaseDetailBanner  ban inter is showing return------")
                return
            }
            if (isFinishing || isDestroyed) {
                LogUtils.e("homeReleaseDetailBanner  ban destroy  return------")
                return
            }
            if (CommonStudyUtils.posIsCanShow(PlaybacksAd.RELEASES_BANNER.requestId)) {
                LogUtils.e("homeReleaseDetailBanner  ban limit  return------")
                return
            }
            MainHomeStudy.homeStudy.initLoadBanners(PlaybacksAd.RELEASES_BANNER.requestId,object :
                NativeWeavesListener {
                override fun nativeIsWeavesSuc(sucFlag: Boolean) {
                    if (isFinishing || isDestroyed) {
                        return
                    }
                    if (sucFlag) {
                        LogUtils.e("homeReleaseDetailBanner  ban load  suc------")
                        loadSpeNative()
                    }
                }
            })
        } else {
            LogUtils.e("homeReleaseDetailBanner  ban show  suc------")
            binding?.mobBans?.let {
                it.visibility = View.VISIBLE
                it.setStyles(CommonWeavesStyle.Builder().build())
                it.setNativeAd(normalBan)
                if(!CommonStudyUtils.posIsCanShow(PlaybacksAd.RELEASES_BANNER.requestId)){
                    val cts = MMKV.defaultMMKV().getInt(MUSIC_CONSTANT_APP_REFRESH, 0)
                    if (cts != 0){
                        handler.removeMessages(MESSAGE_MSG_CODE)
                        handler.sendEmptyMessageDelayed(MESSAGE_MSG_CODE,(cts * 1000).toLong())
                    }
                }
            }
        }
    }
    private lateinit var binding: MelodiSecReleaseDetailBinding
    private lateinit var newReleaseAlbumsAdapter: ItemsAdapter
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MainHomeStudy.homeStudy.getShowCyAds(PlaybacksAd.RELEASES_INTER.requestId,this)

        binding = MelodiSecReleaseDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ImmersionBar.with(this).transparentStatusBar().titleBar(binding.tops.root).init()
        val albumViewModel =
            NewReleaseViewModel(this, InternalDatabase.newInstance(this)

            )
        binding.tops.apply {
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
        binding.melodiIncContainerPlay.container.setOnClickListener {
            startPlayerPage()
        }
        binding.loadings.post {
            binding.loadings.visibility = View.VISIBLE
            binding.loadings.startShimmerAnimation()
        }
        newReleaseAlbumsAdapter = ItemsAdapter(emptyList())
        binding.listRecycleview.layoutManager = GridLayoutManager(this, 2)
        binding.listRecycleview?.addItemDecoration(SecGridItemDecoration(SizeUtils.dp2px( 1f),2))
        binding.listRecycleview.adapter = newReleaseAlbumsAdapter
        lifecycleScope.launch {

                albumViewModel?.newReleaseAlbums?.collect {
                    Timber.e(it.toString())
                    if (isFinishing || isDestroyed){
                        return@collect
                    }
                    binding.loadings.visibility = View.GONE
                    binding.loadings.stopShimmerAnimation()
                    it?.let {
                        its ->
                        newReleaseAlbumsAdapter?.addData(its)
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
    inner class ItemsAdapter( var items: List<AlbumItem>) : RecyclerView.Adapter<ItemsAdapter.ViewHolder>() {

        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val itemTitleTextView: TextView = itemView.findViewById(R.id.title)
            val artist: TextView = itemView.findViewById(R.id.artist)
            val ivgs: ImageView = itemView.findViewById(R.id.thumbnail)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_sec_one_album, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
          holder.itemTitleTextView.text = item.title
          holder.artist.text =  joinByBullet(item.artists?.joinToString { it.name })

            Glide.with(this@MelodiReDetailPage)
                .load(item?.thumbnail)
                .apply(options)
                .thumbnail(
                    Glide.with(this@MelodiReDetailPage)
                        .load(randomBitmap())
                        .apply(options)
                )
                .into(holder.ivgs)

            holder.itemView.setOnClickListener {
                startInterActivity(Intent(this@MelodiReDetailPage, MelodiSecAlbumDetailPage::class.java).apply {
                    putExtra("albumId",item.id)
                }, PlaybacksAd.ALBUM_INTER.requestId,false)
            }

        }

        override fun getItemCount(): Int = items.size
        fun addData(its: List<AlbumItem>) {
            items = its
            notifyDataSetChanged()
        }
    }




}
