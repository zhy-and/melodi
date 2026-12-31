package com.extraordinary.weaves.tendency.playbacks.second

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.extraordinary.weaves.tendency.R
import com.extraordinary.weaves.tendency.playbacks.posBitmap
import com.extraordinary.weaves.tendency.playbacks.roundOptions
import com.zionhuang.innertube.models.ArtistItem

class SearchSuggestAdapter(var songs: List<String>, private val onSongClick: (String) -> Unit) :
    RecyclerView.Adapter<SearchSuggestAdapter.SongViewHolder>() {

    class SongViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val title: TextView = itemView.findViewById(R.id.title)
        val ivgs: ImageView = itemView.findViewById(R.id.thumbnail)
    }
    fun addData(songs: List<String>){
        this.songs = songs
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return position
    }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SongViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_sec_search_suggest, parent, false)
        return SongViewHolder(view)
    }

    override fun onBindViewHolder(holder: SongViewHolder, position: Int) {
        val song = songs[position]
        holder.title.text = song


        holder.itemView.setOnClickListener { onSongClick(song) }
    }

    override fun getItemCount(): Int = songs.size
}
