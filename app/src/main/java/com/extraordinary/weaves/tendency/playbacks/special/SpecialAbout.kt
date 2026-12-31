package com.extraordinary.weaves.tendency.playbacks.special

import android.content.Intent
import android.os.Bundle
import android.view.View
import com.extraordinary.weaves.tendency.playbacks.base.MelodiBaseActivity
import com.extraordinary.weaves.tendency.databinding.MelodiAboutBinding
import com.extraordinary.weaves.tendency.playbacks.privacy.Privacys

class SpecialAbout : MelodiBaseActivity() {

    private lateinit var binding: MelodiAboutBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = MelodiAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.pp.setOnClickListener {
            startActivity(Intent(this, Privacys::class.java))
            finish()
        }
        binding.titles.apply {
            inputSearch.visibility = View.GONE
            lists.visibility = View.GONE
            nowPlayingText.text = "About"
            closeButton.setOnClickListener {
                finish()
            }
        }



    }

}
