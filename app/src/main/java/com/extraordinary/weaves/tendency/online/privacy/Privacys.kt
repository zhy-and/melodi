package com.extraordinary.weaves.tendency.online.privacy

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.extraordinary.weaves.tendency.online.base.MelodiBaseActivity
import com.extraordinary.weaves.tendency.databinding.MelodiPriBinding

class Privacys : MelodiBaseActivity() {

    private lateinit var binding: MelodiPriBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = MelodiPriBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.webs.loadUrl("https://oddt.melodimuic.com/privacyPolicy.html")
        binding.titles.apply {
            inputSearch.visibility = View.GONE

            lists.visibility = View.GONE
            nowPlayingText.text = "Privacy"
            closeButton.setOnClickListener {
                finish()
            }
        }

    }

}
