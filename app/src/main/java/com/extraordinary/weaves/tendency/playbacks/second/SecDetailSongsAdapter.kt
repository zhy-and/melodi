package com.extraordinary.weaves.tendency.playbacks.second

import com.extraordinary.weaves.tendency.playbacks.ads.PlaybacksAd
import android.content.Intent
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.zionhuang.innertube.models.SongItem
import androidx.core.view.isGone
import androidx.lifecycle.lifecycleScope
import com.blankj.utilcode.util.StringUtils.getString
import com.blankj.utilcode.util.ToastUtils
import com.extraordinary.weaves.tendency.application.GlobalMusApp
import com.extraordinary.weaves.tendency.R
import com.extraordinary.weaves.tendency.playbacks.base.MelodiBaseActivity
import com.extraordinary.weaves.tendency.playbacks.bean.toMediaMetadata
import com.extraordinary.weaves.tendency.playbacks.database.InternalDatabase
import com.extraordinary.weaves.tendency.playbacks.database.MusicDatabase
import com.extraordinary.weaves.tendency.playbacks.database.entities.AlbumWithSongs
import com.extraordinary.weaves.tendency.playbacks.database.entities.SongEntity
import com.extraordinary.weaves.tendency.databinding.ItemSecOneSongBinding
import com.extraordinary.weaves.tendency.playbacks.ei.dialog.showDialogs
import com.extraordinary.weaves.tendency.playbacks.extensions.toMediaItem
import com.extraordinary.weaves.tendency.playbacks.extensions.togglePlayPause
import com.extraordinary.weaves.tendency.playbacks.options
import com.extraordinary.weaves.tendency.playbacks.randomBitmap
import com.extraordinary.weaves.tendency.playbacks.second.view.MelodiSecMainPage.Companion.secPlayConnect
import com.extraordinary.weaves.tendency.playbacks.service.queues.LocalAlbumRadio
import com.extraordinary.weaves.tendency.playbacks.service.queues.YouTubeQueue
import com.extraordinary.weaves.tendency.playbacks.service.queues.YouTubeQueue.Companion.radio
import com.zionhuang.innertube.models.WatchEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SecDetailSongsAdapter(
    var isGone: Boolean = false,
    var index: AlbumWithSongs? = null,
    var homeActivity : MelodiBaseActivity
) : RecyclerView.Adapter<SecDetailSongsAdapter.NewReleaseAlbumViewHolder>() {

    private var albums = listOf<SongItem>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NewReleaseAlbumViewHolder {
        val binding = ItemSecOneSongBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return NewReleaseAlbumViewHolder(binding)
    }

    override fun onBindViewHolder(holder: NewReleaseAlbumViewHolder, position: Int) {
        val album = albums[position]
        holder.bind(album,position)
    }

    override fun getItemCount(): Int = albums.size

    fun submitList(newAlbums: List<SongItem>) {
        albums = newAlbums
        notifyDataSetChanged()
    }

    inner class NewReleaseAlbumViewHolder(private val binding: ItemSecOneSongBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(album: SongItem, position: Int) {
            if (isGone){
                binding.thumbnail.visibility  = View.GONE
            }else{
                if (binding.thumbnail.isGone){
                    binding.thumbnail.visibility  = View.VISIBLE
                }
                Glide.with(itemView)
                    .load(album?.thumbnail)
                    .apply(options)
                    .thumbnail(
                        Glide.with(itemView)
                            .load(randomBitmap())
                            .apply(options)
                    )
                    .into(binding.thumbnail)
            }
           binding?.title?.text = album.title
           binding?.title2?.text = album.artists.firstOrNull()?.name

            binding?.ivgs?.setOnClickListener {
                try {
                    showDialogs(binding.ivgs.context, R.layout.melodi_dialog_popup,true, Gravity.BOTTOM).apply {
                        val text =   findViewById<TextView>(R.id.titles4)
                        var database : MusicDatabase?= null
                        GlobalMusApp.instance?.let {
                            database = InternalDatabase.newInstance(it)
                            database?.transaction {
                                lifecycleScope.launch {
                                    songSnapshot(album.id).let {
                                            its ->
                                        if (its == null){

                                            return@let
                                        }
                                        its?.apply {
                                            if (song.liked){
                                                text?.text = getString(R.string.dialog_remove_fav)
                                            }
                                        }
                                    }
                                }

                            }
                        }

                        findViewById<View>(R.id.play_now)?.setOnClickListener {
                            if (isShowing){
                                dismiss()
                            }
                            secPlayConnect?.playQueue(radio(album.toMediaMetadata()))
                            if (homeActivity?.isFinishing == true || homeActivity?.isDestroyed == true){
                                return@setOnClickListener
                            }
                            homeActivity?.startInterActivity(Intent(homeActivity, SecPlayer::class.java), PlaybacksAd.PLAYER_INTER.requestId,false)
                        }
                        findViewById<View>(R.id.play_next)?.setOnClickListener {
                            if (isShowing){
                                dismiss()
                            }
                            secPlayConnect?.playNext(album.toMediaItem())
                        }
                        findViewById<View>(R.id.add_queue)?.setOnClickListener {
                            if (isShowing){
                                dismiss()
                            }
                            secPlayConnect?.addToQueue(album.toMediaItem())
                        }
                        findViewById<View>(R.id.add_fav)?.setOnClickListener {
                            if (isShowing){
                                dismiss()
                            }
                            database?.transaction {
                                lifecycleScope.launch {
                                    songSnapshot(album.id).let {
                                            its ->
//                                        Log.e("test",it.toString())
                                        if (its == null){
                                            withContext(Dispatchers.IO){
                                                insert(album.toMediaMetadata(), SongEntity::toggleLike)
                                            }
                                            return@let
                                        }
                                        its?.apply {
                                            withContext(Dispatchers.IO){
                                                update(song.toggleLike())
                                            }
                                        }
                                    }
                                }

                            }
                            if (text?.text.toString().contains("Remove")){
                                ToastUtils.showShort("Removed from favourite")
                            }else{
                                ToastUtils.showShort("Added to favourite")
                            }

                        }
                    }
                }catch (e : Exception){
                    e.printStackTrace()
                }
            }
            binding?.all?.setOnClickListener {
                if (album.id == secPlayConnect?.mediaMetadata?.value?.id) {
                    secPlayConnect?.player?.togglePlayPause()
                } else {
                    if (index == null){
                        secPlayConnect?.playQueue(
                            YouTubeQueue(album.endpoint?: WatchEndpoint(videoId = album.id),album.toMediaMetadata())
                        )
                    }else{
                        secPlayConnect?.playQueue(
                            LocalAlbumRadio(index!!,position)
                        )
                    }

                }
                if (homeActivity?.isFinishing == true || homeActivity?.isDestroyed == true){
                    return@setOnClickListener
                }
                homeActivity?.startInterActivity(Intent(homeActivity, SecPlayer::class.java), PlaybacksAd.PLAYER_INTER.requestId,false)
            }

        }}
}
