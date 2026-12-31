package com.extraordinary.weaves.tendency.playbacks.second.view

import com.extraordinary.weaves.tendency.playbacks.ads.PlaybacksAd
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.Gravity
import android.view.View
import android.widget.RatingBar
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.blankj.utilcode.util.AppUtils
import com.blankj.utilcode.util.LogUtils
import com.blankj.utilcode.util.SizeUtils
import com.blankj.utilcode.util.ThreadUtils
import com.blankj.utilcode.util.ToastUtils
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.material.appbar.AppBarLayout
import com.extraordinary.weaves.tendency.R
import com.extraordinary.weaves.tendency.playbacks.base.MelodiBaseActivity
import com.extraordinary.weaves.tendency.playbacks.bean.MediaMetadata
import com.extraordinary.weaves.tendency.playbacks.bean.toMediaMetadata
import com.extraordinary.weaves.tendency.playbacks.cons.MESSAGE_MSG_CODE
import com.extraordinary.interstings.studios.utils.MUSIC_CONSTANT_APP_REFRESH
import com.extraordinary.interstings.studios.services.NativeWeavesListener
import com.extraordinary.weaves.tendency.playbacks.cons.StopMusicOnTaskClearKey
import com.extraordinary.weaves.tendency.playbacks.database.InternalDatabase
import com.extraordinary.weaves.tendency.playbacks.database.MusicDatabase
import com.extraordinary.weaves.tendency.databinding.MelodiSecMainBinding
import com.extraordinary.weaves.tendency.playbacks.ei.dialog.showDialogs
import com.extraordinary.weaves.tendency.playbacks.extensions.currentMetadata
import com.extraordinary.weaves.tendency.playbacks.extensions.firebaseLog
import com.extraordinary.weaves.tendency.playbacks.second.HomeStyleAdapter
import com.extraordinary.weaves.tendency.playbacks.second.MelodiReDetailPage
import com.extraordinary.weaves.tendency.playbacks.second.MelodiSecAlbumDetailPage
import com.extraordinary.weaves.tendency.playbacks.second.MelodiSecArtistDetailPage
import com.extraordinary.weaves.tendency.playbacks.second.MelodiSecPyDetailView
import com.extraordinary.weaves.tendency.playbacks.second.SecGridItemDecoration
import com.extraordinary.weaves.tendency.playbacks.second.SecHomeDetailAdapter
import com.extraordinary.weaves.tendency.playbacks.second.SecMainLayoutAdapter
import com.extraordinary.weaves.tendency.playbacks.second.SecPlayer
import com.extraordinary.weaves.tendency.widget.MusicPlayerAppWidgetProvider
import com.extraordinary.weaves.tendency.widget.WidgetEntryUi
import com.extraordinary.weaves.tendency.playbacks.second.SecReleaseAlbumAdapter
import com.extraordinary.weaves.tendency.playbacks.second.appbar.AppBarStateChangeListener
import com.extraordinary.weaves.tendency.playbacks.second.databean.HomeViewModel
import com.extraordinary.weaves.tendency.playbacks.second.view.favorite.MelodiSecFavPage
import com.extraordinary.weaves.tendency.playbacks.second.view.history.HistoryView
import com.extraordinary.weaves.tendency.playbacks.service.MediaControllerViewModel
import com.extraordinary.weaves.tendency.playbacks.service.MusicService
import com.extraordinary.weaves.tendency.playbacks.service.PlayerConnection
import com.extraordinary.weaves.tendency.playbacks.service.queues.YouTubeQueue
import com.extraordinary.weaves.tendency.playbacks.special.SpecialAbout
import com.extraordinary.weaves.tendency.playbacks.utils.dataStore
import com.extraordinary.weaves.tendency.playbacks.utils.get
import com.extraordinary.weaves.tendency.playbacks.utils.getInstallSys
import com.tencent.mmkv.MMKV
import com.zionhuang.innertube.models.AlbumItem
import com.zionhuang.innertube.models.ArtistItem
import com.zionhuang.innertube.models.PlaylistItem
import com.zionhuang.innertube.models.SongItem
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import com.extraordinary.interstings.studios.beans.bannerEvent
import com.extraordinary.interstings.studios.goodads.CommonWeavesStyle
import com.extraordinary.interstings.studios.goodads.MainHomeStudy
import com.extraordinary.interstings.studios.utils.CommonStudyUtils
import com.extraordinary.interstings.studios.services.ApiStudios
import com.extraordinary.interstings.studios.services.ApiStudios.Companion.loadBaseInfos
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import timber.log.Timber
import com.extraordinary.weaves.tendency.playbacks.runtime.PlaybacksToolbar
import com.extraordinary.weaves.tendency.playbacks.second.search.MusicSearchActivity

class MelodiSecMainPage : MelodiBaseActivity() {
    private val controller by viewModels<MediaControllerViewModel>()
    private var connection: PlayerConnection? = null

    // All toolbar and widget destinations need a live player, even after process death.
    private fun openRequestedPage() {
        if (connection == null || controller.binder.value?.service !== connection?.service) return
        val target = when {
            intent.getBooleanExtra(MusicPlayerAppWidgetProvider.EXTRA_OPEN_PLAYER, false) -> SecPlayer::class.java
            intent.getStringExtra(PlaybacksToolbar.EXTRA_ACTION) == PlaybacksToolbar.SEARCH -> MusicSearchActivity::class.java
            intent.getStringExtra(PlaybacksToolbar.EXTRA_ACTION) == PlaybacksToolbar.FAVORITES -> MelodiSecFavPage::class.java
            else -> return
        }
        intent.removeExtra(MusicPlayerAppWidgetProvider.EXTRA_OPEN_PLAYER)
        intent.removeExtra(PlaybacksToolbar.EXTRA_ACTION)
        startActivity(Intent(this, target))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        WidgetEntryUi.requestFromNotification(this, intent)
        openRequestedPage()
    }

    override fun onStart() {
        super.onStart()
        // Full-screen child activities still need the service after the home browser disconnects.
        startService(Intent(this, MusicService::class.java))
    }

    companion object {
        var secPlayConnect by mutableStateOf<PlayerConnection?>(null)
            private set
        var canShowFlag = false
    }

    private fun releaseConnection() {
        connection?.dispose()
        if (secPlayConnect === connection) secPlayConnect = null
        connection = null
    }

    private fun connectPlayer(binder: MusicService.MusicBinder) {
        // Child activities use this player while the home browser is stopped.
        releaseConnection()
        val current = PlayerConnection(binder, database, lifecycleScope)
        connection = current
        secPlayConnect = current
        current.watching.launch {
            current.mediaMetadata.collect { bottomSettingChange(it) }
        }
        current.watching.launch {
            current.isPlaying.collect { playing ->
                binding.melodiIncContainerPlay.playPauseButton.setImageResource(
                    if (playing) R.mipmap.ic_bottom_bar_pause else R.mipmap.ic_bottom_bar_play
                )
            }
        }
        openRequestedPage()
    }

    override fun handleBackPressed() {
        val ads = MainHomeStudy.homeStudy
        if (ads.showPlaybacksReturn(this)) return
        ads.takeCachedBannerForReturn()?.let {
            showCachedBan(it)
            messages?.removeCallbacksAndMessages(null)
            return
        }
        WidgetEntryUi.showExitRetain(this) { moveTaskToBack(false) }
    }

    private fun showCachedBan(intellBanners: NativeAd) {
        try {
            if (isFinishing || isDestroyed){
                return
            }
            binding?.mobBans?.let {
                it.visibility = View.VISIBLE
                it.setStyles(CommonWeavesStyle.Builder().build())
                it.setNativeAd(intellBanners)
            }
        }catch (e : Exception){
            e.printStackTrace()
        }

    }

    private lateinit var database: MusicDatabase
    private lateinit var binding: MelodiSecMainBinding
    private  var secMainLayoutAdapter: SecMainLayoutAdapter?= null
    private  var secReleaseAlbumAdapter: SecReleaseAlbumAdapter?= null
    private  var homeStyleAdapter: HomeStyleAdapter?= null


    private fun refreshNotificationTip() {
        binding.homeNotificationTip.isVisible = !hasNotificationPermission() ||
            !NotificationManagerCompat.from(this).areNotificationsEnabled()
    }

    override fun onNotificationPermissionRequestFinished() = refreshNotificationTip()

    override fun onResume() {
        super.onResume()
        refreshNotificationTip()
        try {
            if (secPlayConnect != null && secPlayConnect?.player?.currentMetadata != null){
                secPlayConnect?.mediaMetadata?.let {
                    bottomSettingChange(it.value)
                }
            }
            if (!MMKV.defaultMMKV().getBoolean("showSuc",false)
                && (System.currentTimeMillis() - getInstallSys() > 12 * 60 * 60 * 1000)  && canShowFlag
            ) {
                isShowStar()
            }
            loadBaseInfos(this,true)
            getNative()
            ApiStudios.pageBEventsUpload()
        }catch (e : Exception){
            e.printStackTrace()
        }


    }

    override fun onDestroy() {
        super.onDestroy()
        isLoaded = false
        if (EventBus.getDefault().isRegistered(this)){
            EventBus.getDefault().unregister(this)
        }
        EventBus.getDefault().removeAllStickyEvents()
        messages?.removeCallbacksAndMessages(null)
        if (dataStore.get(StopMusicOnTaskClearKey,false)&& secPlayConnect?.isPlaying?.value == true && isFinishing){
            stopService(Intent(this,MusicService::class.java))
        }
        lifecycle.removeObserver(controller)
        releaseConnection()
    }
    private var isLoaded = false
    override fun onPause() {
        super.onPause()
        if (messages?.hasMessages(MESSAGE_MSG_CODE) == true){
            messages?.removeMessages(MESSAGE_MSG_CODE)
        }
    }
    private fun bottomSettingChange(metadata: MediaMetadata?) {
        addUIPlayer(binding.melodiIncContainerPlay.artist,binding.melodiIncContainerPlay.title,binding.melodiIncContainerPlay.thumbnail,metadata)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        database =  InternalDatabase.newInstance(this)
        val homeViewModel = HomeViewModel(this, database)
        binding = MelodiSecMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.homeNotificationTip.setOnClickListener { requestNotificationPermissionFromTip() }
        lifecycle.addObserver(controller)
        lifecycleScope.launch {
            controller.binder.filterNotNull().collect { connectPlayer(it) }
        }
        WidgetEntryUi.requestFromNotification(this, intent)
        binding.specAnm.post {
            binding.specAnm.visibility = View.VISIBLE
            binding.specAnm.startShimmerAnimation()
        }
        binding.appbar.addOnOffsetChangedListener(object : AppBarStateChangeListener() {
            override fun onStateChanged(appBarLayout: AppBarLayout?, state: State?) {
                if (state == null || state == State.IDLE) return
                // Removing the backdrop from layout resets the scroll range to zero
                // and immediately re-expands the toolbar during the same scroll.
                val collapsed = state == State.COLLAPSED
                binding.backdrop.isInvisible = collapsed
                binding.searchEditText.isInvisible = !collapsed
            }
        })

        if (!EventBus.getDefault().isRegistered(this)){
            EventBus.getDefault().register(this)
        }

        secMainLayoutAdapter = SecMainLayoutAdapter(this)
        secReleaseAlbumAdapter = SecReleaseAlbumAdapter(this@MelodiSecMainPage)
        homeStyleAdapter = HomeStyleAdapter(this)

        // Set up RecyclerViews
        binding.homePageSectionsRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.homePageSectionsRecyclerView.adapter = secMainLayoutAdapter

        binding.newReleaseAlbumsRecyclerView.layoutManager = LinearLayoutManager(this,LinearLayoutManager.HORIZONTAL, false)
        binding.newReleaseAlbumsRecyclerView.adapter = secReleaseAlbumAdapter

        binding.listRecycleview.layoutManager = GridLayoutManager(this, 2)

        binding.listRecycleview?.addItemDecoration(SecGridItemDecoration(SizeUtils.dp2px( 10f),2))
        binding.listRecycleview.adapter = homeStyleAdapter

        binding.searchEditText.setOnClickListener {
            startSearchPage()
            firebaseLog("home_to_search")
        }
        binding.searchEditText2.setOnClickListener {
            startSearchPage()
            firebaseLog("home_to_search")
        }
        binding.listButton.setOnClickListener {
            startQueuePage()
            firebaseLog("home_to_queue")

        }
        binding.history.setOnClickListener {
            firebaseLog("home_to_history")

            startInterActivity(Intent(this, HistoryView::class.java), PlaybacksAd.HISTORY_INTER.requestId,false)
        }
        binding.fav.setOnClickListener {
            firebaseLog("home_to_collect")

            startInterActivity(Intent(this, MelodiSecFavPage::class.java), PlaybacksAd.FAVORITES_INTER.requestId,false)

        }
        binding.melodiIncContainerPlay.container.setOnClickListener {
            firebaseLog("home_to_player")
            startInterActivity(Intent(this, SecPlayer::class.java), PlaybacksAd.PLAYER_INTER.requestId,false)
        }

        binding.emoScan.setOnClickListener {
            firebaseLog("home_refresh_btn")
            binding.specAnm.post {
                binding.specAnm.visibility = View.VISIBLE
                binding.specAnm.startShimmerAnimation()
            }
            homeViewModel?.refresh()
        }
        binding.newReleaseTitle.setOnClickListener {
            firebaseLog("home_to_newRelease")

            startInterActivity(Intent(this, MelodiReDetailPage::class.java), PlaybacksAd.RELEASES_INTER.requestId,false)
        }


        binding.aboutBtn.setOnClickListener {
            firebaseLog("home_to_about")

            startInterActivity(Intent(this, SpecialAbout::class.java), 0,false)

        }


        lifecycleScope.launch {
//            loadHomePageFromMMKV()
            homeViewModel?.homePage?.collect {
                if (isFinishing || isDestroyed){
                    return@collect
                }
                binding.specAnm.visibility = View.GONE
                binding.specAnm.stopShimmerAnimation()
                if (binding.emptyLayout.isVisible){
                    binding.emptyLayout.visibility = View.GONE
                }
                Timber.e(it.toString())
                if (it == null) {
                    return@collect
                }
                // Set data to adapters
//                    withContext(Dispatchers.Main){
                it?.sections?.apply {
                    secMainLayoutAdapter?.submitList(this)
                }



                homeViewModel?.explorePage?.collect {
                    try {
                        if (isFinishing || isDestroyed){
                            return@collect
                        }
                        binding.specAnm.visibility = View.GONE
                        binding.specAnm.stopShimmerAnimation()
                        binding.newReleaseTitle.visibility = View.VISIBLE
                        binding.moodTitle.visibility = View.VISIBLE
                        it?.newReleaseAlbums?.apply {
                            secReleaseAlbumAdapter?.submitList(this)
                        }
                        it?.moodAndGenres?.apply {
                            homeStyleAdapter?.submitList(this)
                        }
                        Timber.e(it.toString())

                    }catch (e : Exception){
                        e.printStackTrace()
                    }


                }


            }
        }
//
        lifecycleScope.launch{
            try {
                homeViewModel?.similarRecommendations?.collect{
                    if (isFinishing || isDestroyed){
                        return@collect
                    }

                    Timber.e(it.toString())
                    if (it.isNullOrEmpty()) {
                        return@collect
                    }
                    binding.specAnm.visibility = View.GONE
                    binding.specAnm.stopShimmerAnimation()
                    if (binding.emptyLayout.isVisible){
                        binding.emptyLayout.visibility = View.GONE
                    }
                    binding.guess.visibility = View.VISIBLE
//                binding.guess.text = it?.firstOrNull()?.title?.title ?: "Guess you like it"
                    binding.similarList.apply {
                        visibility = View.VISIBLE
                        layoutManager = LinearLayoutManager(this@MelodiSecMainPage,LinearLayoutManager.HORIZONTAL,false)
                        val detAdapter = SecHomeDetailAdapter(
                            onItemClickListener = { item ->
                                when (item) {
                                    is SongItem -> {
//                            Log.e("-------type","song")
                                        secPlayConnect?.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
                                        if (isFinishing || isDestroyed){
                                            return@SecHomeDetailAdapter
                                        }
                                        firebaseLog("home_to_player")
                                        startInterActivity(Intent(this@MelodiSecMainPage, SecPlayer::class.java), PlaybacksAd.PLAYER_INTER.requestId,false)
//                            playerConnection.playQueue(YouTubeQueue(item.endpoint ?: WatchEndpoint(videoId = item.id), item.toMediaMetadata()))
                                    }
//                            playerConnection.playQueue(YouTubeQueue(item.endpoint ?: WatchEndpoint(videoId = item.id), item.toMediaMetadata()))
                                    is AlbumItem ->{
//                            Log.e("-------type","album")
                                        if (isFinishing ||  isDestroyed ){
                                            return@SecHomeDetailAdapter
                                        }
                                        firebaseLog("home_to_album_det")

                                        startInterActivity(Intent(this@MelodiSecMainPage, MelodiSecAlbumDetailPage::class.java).apply {
                                            putExtra("albumId",item.id)
                                        }, PlaybacksAd.ALBUM_INTER.requestId,false)
                                    }
//                            navController.navigate("album/${item.id}")
                                    is ArtistItem -> {
//                            Log.e("-------type","artist")
                                        if (isFinishing ||  isDestroyed ){
                                            return@SecHomeDetailAdapter
                                        }
                                        firebaseLog("home_to_artist_det")

                                        startInterActivity(Intent(this@MelodiSecMainPage, MelodiSecArtistDetailPage::class.java).apply {
                                            putExtra("artistId",item.id)
                                        }, PlaybacksAd.ARTIST_INTER.requestId,false)

                                    }
//                            navController.navigate("artist/${item.id}")
                                    is PlaylistItem -> {
//                            Log.e("-------type","PlaylistItem")

                                        if (isFinishing ||  isDestroyed ){
                                            return@SecHomeDetailAdapter
                                        }
                                        firebaseLog("home_to_playlist_det")

                                        startInterActivity(Intent(this@MelodiSecMainPage, MelodiSecPyDetailView::class.java).apply {
                                            putExtra("playlistId",item.id)
                                        }, PlaybacksAd.PLAYLIST_INTER.requestId,false)

                                    }
//                            navController.navigate("playbacks_playlist/${item.id}")
                                }
                            },
                        )
                        adapter = detAdapter
                        detAdapter.setList(it.first().items)

                    }
                }
            }catch (e : Exception){
                e.printStackTrace()
            }

        }
        lifecycleScope.launch {
            try {
                homeViewModel?.isError?.collect {
                    binding.specAnm.visibility = View.GONE
                    binding.specAnm.stopShimmerAnimation()
                    if (isFinishing || isDestroyed){
                        return@collect
                    }
                    if (it){
                        binding.emptyLayout.visibility = View.VISIBLE
                    }
                }
            }catch (e : Exception){
                e.printStackTrace()
            }
        }
    }



    private val messages: Handler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            super.handleMessage(msg)
            when (msg?.what) {
                MESSAGE_MSG_CODE -> {
                    getNative()
                }
            }
        }
    }
    private fun isShowStar() {
        try {
            val dialog =   showDialogs(this, R.layout.melodi_dialog_star,false, Gravity.CENTER)
            dialog.show()
            val ratingBar = dialog.findViewById<RatingBar>(R.id.rating_bar)
            ratingBar?.setOnRatingBarChangeListener { ratingBar, rating, fromUser ->
                ThreadUtils.runOnUiThreadDelayed({
                    dialog.dismiss()
                    MMKV.defaultMMKV().putBoolean("showSuc",true)
                    if (rating == 5f) {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW)
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            intent.data =
                                Uri.parse("market://details?id=" + AppUtils.getAppPackageName()) //跳转到应用市场，非Google Play市场一般情况也实现了这个接口
                            //存在手机里没安装应用市场的情况，跳转会包异常，做一个接收判断
                            if (intent.resolveActivity(packageManager) != null) { //可以接收
                                startActivity(intent)
                            } else { //没有应用市场，我们通过浏览器跳转到Google Play
                                intent.data =
                                    Uri.parse("https://play.google.com/store/apps/details?id=" + AppUtils.getAppPackageName())
                                //这里存在一个极端情况就是有些用户浏览器也没有，再判断一次
                                if (intent.resolveActivity(packageManager) == null) { //有浏览器
                                    startActivity(intent)
                                } else { //
                                    ToastUtils.showShort(
                                        "You don't have an app market installed, not even a browser!",
                                    )
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                },1000)

            }

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    fun loadHomeData(reModel: bannerEvent?) {
        LogUtils.e("BannerEvs------")
        if (reModel == null) {
            return
        }
        if (isFinishing || isDestroyed) {
            return
        }
        if (reModel.bannerType && !isLoaded) {
            getNative()
        }
    }
    private fun getNative() {
        val mainAds: NativeAd? = MainHomeStudy.homeStudy.showWeaveNatives(
            PlaybacksAd.HOME_BANNER.requestId,this)
        if (mainAds == null) {
            if (CommonStudyUtils.interWeavesIsShowing) {
                LogUtils.e("main banner inter is showing return------")
                return
            }
            if (isFinishing || isDestroyed) {
                LogUtils.e("main banner destroy  return------")
                return
            }
            if (CommonStudyUtils.posIsCanShow(PlaybacksAd.HOME_BANNER.requestId)) {
                LogUtils.e("main banner limit  return------")
                return
            }
            MainHomeStudy.homeStudy.initLoadBanners(PlaybacksAd.HOME_BANNER.requestId,object :
                NativeWeavesListener {
                override fun nativeIsWeavesSuc(sucFlag: Boolean) {
                    if (isFinishing || isDestroyed ) {
                        return
                    }
                    try{
                        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            LogUtils.e("home not resumed return------")
                            return
                        }
                    }catch (e : Exception){
                        e.printStackTrace()
                    }

                    if (sucFlag) {
                        LogUtils.e("main banner load  suc------")
                        getNative()
                    }
                }
            })
        } else {
            isLoaded = true
            LogUtils.e("main banner show  suc------")
            binding?.mobBans?.let {
                it.visibility = View.VISIBLE
                it.setStyles(CommonWeavesStyle.Builder().build())
                it.setNativeAd(mainAds)
                if(!CommonStudyUtils.posIsCanShow(PlaybacksAd.HOME_BANNER.requestId)){
                    val cts = MMKV.defaultMMKV().getInt(MUSIC_CONSTANT_APP_REFRESH, 0)
                    if (cts != 0){
                        messages.removeMessages(MESSAGE_MSG_CODE)
                        messages.sendEmptyMessageDelayed(MESSAGE_MSG_CODE,(cts * 1000).toLong())
                    }
                }
            }
        }
    }




}
