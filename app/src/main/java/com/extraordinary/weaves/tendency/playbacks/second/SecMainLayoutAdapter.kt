package com.extraordinary.weaves.tendency.playbacks.second

import com.extraordinary.weaves.tendency.playbacks.ads.PlaybacksAd
import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.extraordinary.weaves.tendency.playbacks.bean.toMediaMetadata
import com.extraordinary.weaves.tendency.databinding.MelodiItemSecHomeSecBinding
import com.extraordinary.weaves.tendency.playbacks.extensions.firebaseLog
import com.extraordinary.weaves.tendency.playbacks.second.view.MelodiSecMainPage
import com.extraordinary.weaves.tendency.playbacks.second.view.MelodiSecMainPage.Companion.secPlayConnect
import com.extraordinary.weaves.tendency.playbacks.service.queues.YouTubeQueue
import com.zionhuang.innertube.models.AlbumItem
import com.zionhuang.innertube.models.ArtistItem
import com.zionhuang.innertube.models.PlaylistItem
import com.zionhuang.innertube.models.SongItem
import com.zionhuang.innertube.pages.HomePage

class SecMainLayoutAdapter(var melodiSecMainPage: MelodiSecMainPage) : RecyclerView.Adapter<SecMainLayoutAdapter.HomePageSectionViewHolder>() {

    private var sections = listOf<HomePage.Section>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HomePageSectionViewHolder {
        val binding = MelodiItemSecHomeSecBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return HomePageSectionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: HomePageSectionViewHolder, position: Int) {
        val section = sections[position]
        holder.bind(section)
    }

    override fun getItemCount(): Int = sections.size

    fun submitList(newSections: List<HomePage.Section>) {
        sections = newSections
        notifyDataSetChanged()
    }

    inner class HomePageSectionViewHolder(private val binding: MelodiItemSecHomeSecBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(section: HomePage.Section) {
            binding.title.text = section.title
//            Log.e("label----",section.label.toString())
//            section.thumbnail?.let { thumbnailUrl ->
//                Glide.with(binding.root.context).asBitmap().load(thumbnailUrl).into(binding.thumbnail)
//            }

            binding.itemsRecyclerView.layoutManager = LinearLayoutManager(itemView.context, LinearLayoutManager.HORIZONTAL, false)
            val adapter = SecHomeDetailAdapter(
                onItemClickListener = { item ->
                    when (item) {
                        is SongItem -> {
//                            Log.e("-------type","song")
                            secPlayConnect?.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
                            if (melodiSecMainPage?.isFinishing == true || melodiSecMainPage?.isDestroyed == true){
                                return@SecHomeDetailAdapter
                            }
                            firebaseLog("home_to_player")
                            melodiSecMainPage?.startInterActivity(Intent(melodiSecMainPage, SecPlayer::class.java), PlaybacksAd.PLAYER_INTER.requestId,false)
//                            playerConnection.playQueue(YouTubeQueue(item.endpoint ?: WatchEndpoint(videoId = item.id), item.toMediaMetadata()))
                        }
//                            playerConnection.playQueue(YouTubeQueue(item.endpoint ?: WatchEndpoint(videoId = item.id), item.toMediaMetadata()))
                        is AlbumItem ->{
//                            Log.e("-------type","album")
                            if (melodiSecMainPage?.isFinishing == true || melodiSecMainPage?.isDestroyed == true){
                                return@SecHomeDetailAdapter
                            }
                            firebaseLog("home_to_album_det")

                            melodiSecMainPage?.startInterActivity(Intent(melodiSecMainPage, MelodiSecAlbumDetailPage::class.java).apply {
                                putExtra("albumId",item.id)
                            }, PlaybacksAd.ALBUM_INTER.requestId,false)
                        }
//                            navController.navigate("album/${item.id}")
                        is ArtistItem -> {
//                            Log.e("-------type","artist")
                            if (melodiSecMainPage?.isFinishing == true || melodiSecMainPage?.isDestroyed == true){
                                return@SecHomeDetailAdapter
                            }
                            firebaseLog("home_to_artist_det")

                            melodiSecMainPage?.startInterActivity(Intent(melodiSecMainPage, MelodiSecArtistDetailPage::class.java).apply {
                                putExtra("artistId",item.id)
                            }, PlaybacksAd.ARTIST_INTER.requestId,false)

                        }
//                            navController.navigate("artist/${item.id}")
                        is PlaylistItem -> {
//                            Log.e("-------type","PlaylistItem")

                            if (melodiSecMainPage?.isFinishing == true || melodiSecMainPage?.isDestroyed == true){
                                return@SecHomeDetailAdapter
                            }
                            firebaseLog("home_to_playlist_det")

                            melodiSecMainPage?.startInterActivity(Intent(melodiSecMainPage, MelodiSecPyDetailView::class.java).apply {
                                putExtra("playlistId",item.id)
                            }, PlaybacksAd.PLAYLIST_INTER.requestId,false)

                        }
//                            navController.navigate("playbacks_playlist/${item.id}")
                    }
                },
            )
            binding.itemsRecyclerView.adapter = adapter
            adapter.setList(section.items)
        }
    }
}
