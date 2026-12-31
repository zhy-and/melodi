package com.extraordinary.weaves.tendency.playbacks.base

import com.extraordinary.weaves.tendency.playbacks.ads.PlaybacksAd
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.KeyEvent
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import com.airbnb.lottie.LottieAnimationView
import com.blankj.utilcode.util.ThreadUtils
import com.bumptech.glide.Glide
import com.gyf.immersionbar.ImmersionBar
import com.extraordinary.weaves.tendency.R
import com.extraordinary.weaves.tendency.playbacks.bean.MediaMetadata
import com.extraordinary.weaves.tendency.playbacks.posBitmap
import com.extraordinary.weaves.tendency.playbacks.roundOptions
import com.extraordinary.weaves.tendency.playbacks.second.view.MelodiSecMainPage.Companion.canShowFlag
import com.extraordinary.weaves.tendency.playbacks.second.SecPlayer
import com.extraordinary.weaves.tendency.playbacks.second.SecPlayDlView
import com.extraordinary.weaves.tendency.playbacks.second.search.MusicSearchHistoryActivity
import com.extraordinary.interstings.studios.goodads.MainHomeStudy

open class MelodiBaseActivity : com.extraordinary.weaves.tendency.baseActivity() {
    override fun startInterActivity(intent: Intent, pos: Long, isFinish: Boolean) {
        canShowFlag = true
        if (MainHomeStudy.homeStudy.shouldPreloadPlaybacksInter(pos)){
            MainHomeStudy.homeStudy.createInter(pos)
            showLottie()
            ThreadUtils.runOnUiThreadDelayed({
                cancelLoadingBar()
                startActivity(intent)
                if (isFinish){
                    finish()
                }
            },3500)
        }else{
            startActivity(intent)
            if (isFinish){
                finish()
            }
        }
    }
    @JvmField
    var lottieDialog: AlertDialog? = null
    open fun showLottie() {
        ThreadUtils.runOnUiThread {
            try {
                if (lottieDialog == null){
                    lottieDialog = AlertDialog.Builder(this).create()
                    lottieDialog!!.window!!.setBackgroundDrawable(ColorDrawable())
                    lottieDialog!!.setCancelable(false)
                    lottieDialog!!.setOnKeyListener { _, keyCode, event -> keyCode == KeyEvent.KEYCODE_SEARCH || keyCode == KeyEvent.KEYCODE_BACK }
                }
                lottieDialog?.apply {
                    setOnDismissListener {
                        findViewById<LottieAnimationView>(R.id.progress)?.cancelAnimation()
                    }
                }
                if (null != lottieDialog && !lottieDialog!!.isShowing && !isFinishing && !isDestroyed) {
                    lottieDialog!!.show()
                    lottieDialog!!.setContentView(R.layout.loading)
                    lottieDialog!!.setCanceledOnTouchOutside(false)
                }

            }catch (e : Exception){
                e.printStackTrace()
            }
        }

    }

    override fun onDestroy() {
        super.onDestroy()
        if (null != lottieDialog && lottieDialog!!.isShowing && !isFinishing && !isDestroyed) {
            lottieDialog!!.dismiss()
        }
    }
    override fun cancelLoadingBar() {
        ThreadUtils.runOnUiThread {
            try {
                if (null != lottieDialog && lottieDialog!!.isShowing && !isFinishing && !isDestroyed) {
                    lottieDialog!!.dismiss()
                }
            }catch (e : Exception){
                e.printStackTrace()
            }
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.extraordinary.weaves.tendency.playbacks.Playbacks.start(this)
        com.extraordinary.weaves.tendency.application.GlobalMusApp.instance?.mediaManager?.disconnectService()
        onBackPressedDispatcher.addCallback(this) { handleBackPressed() }
        if (localClassName.contains("LocalHomeActivity")){
            ImmersionBar.with(this).transparentStatusBar().init()
        }
        else if (localClassName.contains("SongActivity")){
            enableEdgeToEdge()
        }
        else if (localClassName.contains("AlbumDetActivity") || localClassName.contains("PlayListDetActivity") || localClassName.contains("MoodDetailsActivity") || localClassName.contains("ArtistDetActivity") || localClassName.contains("NewReleaseDetailsActivity")){
        }
        else if (localClassName.contains("EiPlayer") ||  localClassName.contains("SecPlayer")){
            ImmersionBar.with(this).navigationBarColor(R.color.new_color).init()

        }
        else if (localClassName.contains("AppStart")){
            ImmersionBar.with(this).transparentBar().init()
        }
        else if (localClassName.contains("ArtistDetActivity")){


        }
        else{
            ImmersionBar.with(this).transparentStatusBar().init()

        }
    }

    open fun addUIPlayer(
        artist: TextView,
        title: TextView,
        thumbnail: ImageView,
        metadata: MediaMetadata?
    ) {
        if (!TextUtils.isEmpty(metadata?.title)){
            title.text = metadata?.title
        }
        if (!TextUtils.isEmpty(metadata?.artists?.joinToString(", ") { it.name })){
            artist.text = metadata?.artists?.joinToString(", ") { it.name }
        }
        metadata?.thumbnailUrl?.let { thumbnailUrl ->
            Glide.with(this@MelodiBaseActivity)
                .load(thumbnailUrl)
                .apply(roundOptions)
                .thumbnail(
                    Glide.with(this@MelodiBaseActivity)
                        .load(posBitmap(0))
                        .apply(roundOptions)
                )
                .into(thumbnail)
        }

    }

    open  fun startSearchPage(isClose : Boolean = false){
        startInterActivity(Intent(this, MusicSearchHistoryActivity::class.java), PlaybacksAd.SEARCH_HISTORY_INTER.requestId,isClose)

    }
    open  fun startPlayerPage(isClose : Boolean = false){
        startInterActivity(Intent(this, SecPlayer::class.java), PlaybacksAd.PLAYER_INTER.requestId,isClose)
    }
    open  fun startQueuePage(isClose : Boolean = false){
        startInterActivity(Intent(this, SecPlayDlView::class.java), PlaybacksAd.QUEUE_INTER.requestId,isClose)
    }

    fun finishCurrent() {
        PlaybacksAd.pageReturn(javaClass.simpleName)?.let {
            MainHomeStudy.homeStudy.getShowCyAds(it.requestId, this)
        }
        finish()
    }

    protected open fun handleBackPressed() = finishCurrent()
}
