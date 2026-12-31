package com.extraordinary.weaves.tendency.playbacks.second

import com.extraordinary.weaves.tendency.playbacks.ads.PlaybacksAd
import androidx.lifecycle.lifecycleScope


import com.zionhuang.innertube.models.SongItem

import kotlinx.coroutines.launch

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
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.blankj.utilcode.util.LogUtils
import com.blankj.utilcode.util.SizeUtils
import com.bumptech.glide.Glide
import com.google.android.gms.ads.nativead.NativeAd
import com.gyf.immersionbar.ImmersionBar
import com.extraordinary.weaves.tendency.R
import com.extraordinary.weaves.tendency.playbacks.base.MelodiBaseActivity
import com.extraordinary.weaves.tendency.playbacks.bean.ItemsPage
import com.extraordinary.weaves.tendency.playbacks.bean.MediaMetadata
import com.extraordinary.weaves.tendency.playbacks.bean.toMediaMetadata
import com.extraordinary.weaves.tendency.playbacks.cons.MESSAGE_MSG_CODE
import com.extraordinary.interstings.studios.utils.MUSIC_CONSTANT_APP_REFRESH
import com.extraordinary.interstings.studios.services.NativeWeavesListener
import com.extraordinary.weaves.tendency.databinding.MelodiSecReleaseDetailBinding
import com.extraordinary.weaves.tendency.playbacks.extensions.currentMetadata
import com.extraordinary.weaves.tendency.playbacks.options
import com.extraordinary.weaves.tendency.playbacks.randomBitmap
import com.extraordinary.weaves.tendency.playbacks.second.view.MelodiSecMainPage.Companion.secPlayConnect
import com.zionhuang.innertube.models.*
import com.extraordinary.weaves.tendency.playbacks.second.databean.ArtistItemsViewModel
import com.extraordinary.weaves.tendency.playbacks.second.search.SongAdapter
import com.extraordinary.weaves.tendency.playbacks.service.queues.YouTubeQueue
import com.extraordinary.weaves.tendency.playbacks.service.queues.YouTubeQueue.Companion.radio
import com.extraordinary.weaves.tendency.playbacks.utils.joinByBullet
import com.extraordinary.weaves.tendency.playbacks.utils.makeTimeString
import com.tencent.mmkv.MMKV
import com.extraordinary.interstings.studios.goodads.CommonWeavesStyle
import com.extraordinary.interstings.studios.goodads.MainHomeStudy
import com.extraordinary.interstings.studios.utils.CommonStudyUtils

class ArtistMoreInfoView : MelodiBaseActivity() {
    private var tempPage: ItemsPage?= null
    private  var songAdapter: SongAdapter?= null
    private  var adapter: ItemsAdapter?= null

    private lateinit var binding: MelodiSecReleaseDetailBinding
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
            PlaybacksAd.ARTIST_MORE_BANNER.requestId, this)
        if (normalBan == null) {
            if (CommonStudyUtils.interWeavesIsShowing) {
                LogUtils.e("projectDetailBanner  ban inter is showing return------")
                return
            }
            if (isFinishing || isDestroyed) {
                LogUtils.e("projectDetailBanner  ban destroy  return------")
                return
            }
            if (CommonStudyUtils.posIsCanShow(PlaybacksAd.ARTIST_MORE_BANNER.requestId)) {
                LogUtils.e("projectDetailBanner  ban limit  return------")
                return
            }
            MainHomeStudy.homeStudy.initLoadBanners(PlaybacksAd.ARTIST_MORE_BANNER.requestId,object :
                NativeWeavesListener {
                override fun nativeIsWeavesSuc(sucFlag: Boolean) {
                    if (isFinishing || isDestroyed) {
                        return
                    }
                    if (sucFlag) {
                        LogUtils.e("projectDetailBanner  ban load  suc------")
                        loadSpeNative()
                    }
                }
            })
        } else {
            LogUtils.e("projectDetailBanner  ban show  suc------")
            binding?.mobBans?.let {
                it.visibility = View.VISIBLE
                it.setStyles(CommonWeavesStyle.Builder().build())
                it.setNativeAd(normalBan)
                if(!CommonStudyUtils.posIsCanShow(PlaybacksAd.ARTIST_MORE_BANNER.requestId)){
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
        MainHomeStudy.homeStudy.getShowCyAds(PlaybacksAd.ARTIST_MORE_INTER.requestId,this)
        
        binding = MelodiSecReleaseDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ImmersionBar.with(this).transparentStatusBar().titleBar(binding.tops.root).init()
        binding.tops.apply {
            lists.visibility = View.VISIBLE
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
        val broId =   intent?.getStringExtra("browseId")
        val params =   intent?.getStringExtra("params")
        broId ?: return
        params ?: return
        val albumViewModel = ArtistItemsViewModel(this,broId,params)

        lifecycleScope.launch {


            albumViewModel?.itemsPage?.collect { itemsPage ->
                tempPage = itemsPage
                binding.titles.text = intent?.getStringExtra("title") ?: "Recommend Songs"
                if (isFinishing || isDestroyed){
                    return@collect
                }
                binding.loadings.visibility = View.GONE
                binding.loadings.stopShimmerAnimation()
                if (itemsPage == null) {
                } else {
                    if (itemsPage.items.firstOrNull() is SongItem) {
                        songAdapter =  SongAdapter { songItem ->
                            secPlayConnect?.playQueue(radio(songItem.toMediaMetadata()))
                            startPlayerPage()
                        }
                        songAdapter?.addData(itemsPage.items.filterIsInstance<SongItem>() as ArrayList<SongItem>)
                        binding.listRecycleview.layoutManager = LinearLayoutManager(this@ArtistMoreInfoView)
                        binding.listRecycleview.adapter = songAdapter

                    } else {
                        binding.listRecycleview.layoutManager = GridLayoutManager(this@ArtistMoreInfoView,2)
                        binding.listRecycleview?.addItemDecoration(
                            SecGridItemDecoration(
                                SizeUtils.dp2px( 1f),2)
                        )
                        adapter = ItemsAdapter(itemsPage.items)
                        binding.listRecycleview.adapter = adapter

                    }
                    binding.listRecycleview.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                            super.onScrolled(recyclerView, dx, dy)

                        }

                        override fun onScrollStateChanged(
                            recyclerView: RecyclerView,
                            newState: Int
                        ) {
                            super.onScrollStateChanged(recyclerView, newState)
//                            if (newState == RecyclerView.SCROLL_STATE_IDLE && isBottom(binding.listRecycleview) && !isLoadingNextPage) {
//                                lifecycleScope.launch {
//                                    withContext(Dispatchers.IO){
////                                            val searchResult = YouTube.searchContinuation(continuation).getOrNull() ?: return@withContext
////                                            viewStateMap[key] = ItemsPage((viewState.items + searchResult.items).distinctBy { it.id }, searchResult.continuation)
////                                            viewStateMap[key]?.items?.filterIsInstance<AlbumItem>()?.let {
////                                                withContext(Dispatchers.Main){
////                                                    albumUniqueAdapter?.addData(it)
////                                                }
////                                                isLoadingAlbumNextPage = false
//
//                                                val oldItemsPage = tempPage ?: return@withContext
//                                                val continuation = oldItemsPage.continuation ?: return@withContext
//                                                     isLoadingNextPage = true
//
//                                                YouTube.artistItemsContinuation(continuation)
//                                                    .onSuccess { artistItemsContinuationPage ->
//                                                        isLoadingNextPage = false
//                                                          tempPage =   ItemsPage(
//                                                                items = (oldItemsPage.items + artistItemsContinuationPage.items)
//                                                                    .distinctBy { it.id }
//                                                                    .filterExplicit(dataStore.get(
//                                                                        HideExplicitKey, false)),
//                                                                continuation = artistItemsContinuationPage.continuation
//                                                            )
//                                                        Log.e("more",tempPage.toString())
//
//                                                        withContext(Dispatchers.Main){
//                                                            if(tempPage?.items?.firstOrNull() is SongItem){
//                                                                songAdapter?.addData(tempPage?.items as ArrayList<SongItem>)
//                                                            }else{
//                                                                adapter?.addData(tempPage?.items as ArrayList<YTItem>)
//                                                            }
//                                                        }
//                                                    }.onFailure {
//                                                        isLoadingNextPage = false
//                                                        reportException(it)
//                                                    }
//
//                                        }
//                                    }
//
//                                }
                        }
                    })
                }
            }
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
    }

    // 设置艺术家页面部分

    inner class SectionItemsAdapter(private val items: List<YTItem>) : RecyclerView.Adapter<SectionItemsAdapter.ViewHolder>() {

        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val itemTitleTextView: TextView = itemView.findViewById(R.id.item_title)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.melodi_sec_item_sec_det, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.itemTitleTextView.text = when (item) {
                is SongItem -> item.title
                is AlbumItem -> item.title
                is ArtistItem -> item.title
                is PlaylistItem -> item.title
                else -> ""
            }
            holder.itemView.setOnClickListener {
                when (item) {
                    is SongItem ->{
                        secPlayConnect?.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
                        startPlayerPage()
                    }
                    is AlbumItem ->   {
                        startInterActivity(Intent(this@ArtistMoreInfoView, MelodiSecAlbumDetailPage::class.java).apply {
                            putExtra("albumId",item.id)
                        }, PlaybacksAd.ALBUM_INTER.requestId,false)
                    }
                    is ArtistItem -> {
                        startInterActivity(Intent(this@ArtistMoreInfoView, MelodiSecArtistDetailPage::class.java).apply {
                            putExtra("artistId",item.id)
                        }, PlaybacksAd.ARTIST_INTER.requestId,false)
                    }
                    is PlaylistItem -> {
                        startInterActivity(Intent(this@ArtistMoreInfoView, MelodiSecPyDetailView::class.java).apply {
                            putExtra("playlistId",item.id)
                        }, PlaybacksAd.PLAYLIST_INTER.requestId,false)
                    }
                }
            }

        }

        override fun getItemCount(): Int = items.size
    }



    inner class ItemsAdapter(private var items: List<YTItem>) : RecyclerView.Adapter<ItemsAdapter.ViewHolder>() {

        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val itemTitleTextView: TextView = itemView.findViewById(R.id.title)
            val artist: TextView = itemView.findViewById(R.id.artist)
            val ivgs: ImageView = itemView.findViewById(R.id.thumbnail)
        }
        fun addData(songs: ArrayList<YTItem>){
            this.items = songs
            notifyDataSetChanged()
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_sec_one_album, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {


            val item = items[position]
            when (item) {
                is SongItem -> {
                    holder.artist.text =  joinByBullet(item.artists.joinToString { it.name }, makeTimeString(item.duration?.times(1000L)))
                }
                is AlbumItem ->   {
                    holder.artist.text =  joinByBullet(item.artists?.joinToString { it.name }, item.year?.toString())
                    if (holder.artist.text.isEmpty()){
                        holder.artist.visibility = View.GONE
                    }
                }
                is ArtistItem -> {
                }
                is PlaylistItem -> {
                    holder.artist.text =  joinByBullet(item.author?.name, item.songCountText)
                }
            }
            holder.itemTitleTextView.text = item.title

            Glide.with(this@ArtistMoreInfoView)
                .load(item?.thumbnail)
                .apply(options)
                .thumbnail(
                    Glide.with(this@ArtistMoreInfoView)
                        .load(randomBitmap())
                        .apply(options)
                )
                .into(holder.ivgs)

            holder.itemView.setOnClickListener {
                when (item) {
                    is SongItem -> {
                        secPlayConnect?.playQueue(YouTubeQueue(item.endpoint ?: WatchEndpoint(videoId = item.id), item.toMediaMetadata()))
                        holder.artist.text =  joinByBullet(item.artists.joinToString { it.name }, makeTimeString(item.duration?.times(1000L)))
                    }
                    is AlbumItem ->   {
                        startInterActivity(Intent(this@ArtistMoreInfoView, MelodiSecAlbumDetailPage::class.java).apply {
                            putExtra("albumId",item.id)
                        }, PlaybacksAd.ALBUM_INTER.requestId,false)
                        holder.artist.text =  joinByBullet(item.artists?.joinToString { it.name }, item.year?.toString())

                    }
                    is ArtistItem -> {
                        startInterActivity(Intent(this@ArtistMoreInfoView, MelodiSecArtistDetailPage::class.java).apply {
                            putExtra("artistId",item.id)
                        }, PlaybacksAd.ARTIST_INTER.requestId,false)
                    }
                    is PlaylistItem -> {
                        startInterActivity(Intent(this@ArtistMoreInfoView, MelodiSecPyDetailView::class.java).apply {
                            putExtra("playlistId",item.id)
                        }, PlaybacksAd.PLAYLIST_INTER.requestId,false)
                        holder.artist.text =  joinByBullet(item.author?.name, item.songCountText)

                    }
                }
            }

        }

        override fun getItemCount(): Int = items.size
    }

}
