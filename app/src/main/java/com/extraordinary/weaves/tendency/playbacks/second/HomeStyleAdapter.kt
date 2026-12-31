package com.extraordinary.weaves.tendency.playbacks.second

import com.extraordinary.weaves.tendency.playbacks.ads.PlaybacksAd
import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.extraordinary.weaves.tendency.R
import com.extraordinary.weaves.tendency.playbacks.base.MelodiBaseActivity
import com.extraordinary.weaves.tendency.databinding.MelodiItemMoodBinding
import com.extraordinary.weaves.tendency.playbacks.extensions.firebaseLog
import com.zionhuang.innertube.pages.MoodAndGenres

class HomeStyleAdapter(var homeActivity: MelodiBaseActivity) : RecyclerView.Adapter<HomeStyleAdapter.MoodAndGenresViewHolder>() {

    private val genreBackgrounds = intArrayOf(
        R.drawable.playbacks_genre_indigo,
        R.drawable.playbacks_genre_berry,
        R.drawable.playbacks_genre_jade,
        R.drawable.playbacks_genre_amber,
        R.drawable.playbacks_genre_aqua,
        R.drawable.playbacks_genre_violet,
        R.drawable.playbacks_genre_rose,
        R.drawable.playbacks_genre_forest,
    )

    private var moodAndGenres = listOf<MoodAndGenres.Item>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MoodAndGenresViewHolder {
        val binding = MelodiItemMoodBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return MoodAndGenresViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MoodAndGenresViewHolder, position: Int) {
        val moodAndGenre = moodAndGenres[position]
        holder.bind(moodAndGenre,position)
    }

    override fun getItemCount(): Int = moodAndGenres.size

    fun submitList(newMoodAndGenres: List<MoodAndGenres.Item>) {
        moodAndGenres = newMoodAndGenres
        notifyDataSetChanged()
    }

    inner class MoodAndGenresViewHolder(private val binding: MelodiItemMoodBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(moodAndGenre: MoodAndGenres.Item, position: Int) {
            binding.ivs.setImageResource(genreBackgrounds[position % genreBackgrounds.size])
            binding.button.text = moodAndGenre.title
            binding.container.setOnClickListener {
                if (homeActivity?.isFinishing == true || homeActivity?.isDestroyed == true){
                    return@setOnClickListener
                }
                homeActivity?.startInterActivity(Intent(homeActivity, MelodiSecMdDetailPage::class.java).apply {
                    moodAndGenre?.endpoint?.let {
                        putExtra("browseId", it.browseId)
                        putExtra("params", it.params)
                    }
                }, PlaybacksAd.MOOD_INTER.requestId,false)
                firebaseLog("home_to_style_detail")

            }

        }
    }
}
