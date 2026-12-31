package com.extraordinary.weaves.tendency.playbacks.second.search


import com.extraordinary.weaves.tendency.playbacks.ads.PlaybacksAd
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.enableEdgeToEdge
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.blankj.utilcode.util.LogUtils
import com.extraordinary.weaves.tendency.playbacks.database.entities.SearchHistory
import kotlinx.coroutines.launch
import com.blankj.utilcode.util.ToastUtils
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexboxLayoutManager
import com.google.android.flexbox.JustifyContent
import com.google.android.gms.ads.nativead.NativeAd
import com.gyf.immersionbar.ImmersionBar
import com.extraordinary.weaves.tendency.R
import com.extraordinary.weaves.tendency.playbacks.base.MelodiBaseActivity
import com.extraordinary.weaves.tendency.playbacks.cons.MESSAGE_MSG_CODE
import com.extraordinary.interstings.studios.utils.MUSIC_CONSTANT_APP_REFRESH
import com.extraordinary.interstings.studios.services.NativeWeavesListener
import com.extraordinary.weaves.tendency.playbacks.database.InternalDatabase
import com.extraordinary.weaves.tendency.playbacks.database.MusicDatabase
import com.extraordinary.weaves.tendency.databinding.MelodiSecSearchHisBinding
import com.extraordinary.weaves.tendency.playbacks.extensions.firebaseLog
import com.extraordinary.weaves.tendency.playbacks.second.SearchHisItemAdapter
import com.extraordinary.weaves.tendency.playbacks.second.SearchBean
import com.extraordinary.weaves.tendency.playbacks.second.SearchSuggestAdapter
import com.extraordinary.weaves.tendency.playbacks.second.databean.PlaybacksSearchSuggestionViewModel
import com.tencent.mmkv.MMKV
import com.extraordinary.interstings.studios.goodads.CommonWeavesStyle
import com.extraordinary.interstings.studios.goodads.MainHomeStudy
import com.extraordinary.interstings.studios.utils.CommonStudyUtils


class MusicSearchHistoryActivity : MelodiBaseActivity() {
    private  var searchViewArtAdapter: SearchSuggestAdapter ?= null
    private  var newHistoryList: List<SearchHistory> ?= null
    private var data: MusicDatabase?= null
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

    override fun onResume() {
        super.onResume()
        loadSpeNative()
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
            PlaybacksAd.SEARCH_HISTORY_BANNER.requestId, this)
        if (normalBan == null) {
            if (CommonStudyUtils.interWeavesIsShowing) {
                LogUtils.e("searchHistoryBanner  ban inter is showing return------")
                return
            }
            if (isFinishing || isDestroyed) {
                LogUtils.e("searchHistoryBanner  ban destroy  return------")
                return
            }
            if (CommonStudyUtils.posIsCanShow(PlaybacksAd.SEARCH_HISTORY_BANNER.requestId)) {
                LogUtils.e("searchHistoryBanner  ban limit  return------")
                return
            }
            MainHomeStudy.homeStudy.initLoadBanners(PlaybacksAd.SEARCH_HISTORY_BANNER.requestId,object :
                NativeWeavesListener {
                override fun nativeIsWeavesSuc(sucFlag: Boolean) {
                    if (isFinishing || isDestroyed) {
                        return
                    }
                    if (sucFlag) {
                        LogUtils.e("searchHistoryBanner  ban load  suc------")
                        loadSpeNative()
                    }
                }
            })
        } else {
            LogUtils.e("searchHistoryBanner  ban show  suc------")
            binding?.mobBans?.let {
                it.visibility = View.VISIBLE
                it.setStyles(CommonWeavesStyle.Builder().build())
                it.setNativeAd(normalBan)
                if(!CommonStudyUtils.posIsCanShow(PlaybacksAd.SEARCH_HISTORY_BANNER.requestId)){
                    val cts = MMKV.defaultMMKV().getInt(MUSIC_CONSTANT_APP_REFRESH, 0)
                    if (cts != 0){
                        handler.removeMessages(MESSAGE_MSG_CODE)
                        handler.sendEmptyMessageDelayed(MESSAGE_MSG_CODE,(cts * 1000).toLong())
                    }
                }
            }
        }
    }

    private lateinit var binding: MelodiSecSearchHisBinding

    var isFirst = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MainHomeStudy.homeStudy.getShowCyAds(PlaybacksAd.SEARCH_HISTORY_INTER.requestId,this)
        
        enableEdgeToEdge()
        binding = MelodiSecSearchHisBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.tops.apply {
            search.setOnClickListener {
                searchAction()
            }
            closeButton.setOnClickListener {
                finishCurrent()
            }
            data =  InternalDatabase.newInstance(this@MusicSearchHistoryActivity)
            val homeViewModel = PlaybacksSearchSuggestionViewModel(data!!)
            searchEditText.requestFocus()
            searchEditText.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int
                ) {

                }

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {

                }

                override fun afterTextChanged(s: Editable?) {

                    if (s.isNullOrEmpty() || binding.tops.searchEditText.toString().isEmpty()) {
                        binding.searchHistoryAll.visibility = View.VISIBLE
                        binding.searchSuggest.visibility = View.GONE
                        return
                    }
                    isFirst = true
                    homeViewModel.query.value = s.toString()

                }

            })
            lifecycleScope.launch {
                homeViewModel.viewState.collect {
                    if (isFinishing || isDestroyed || !isFirst) {
                        return@collect
                    }

                    it.suggestions.isNotEmpty().apply {
                        if (  binding.searchHistoryAll.isVisible){
                            binding.searchHistoryAll.visibility = View.GONE

                        }
                        if (  binding.searchSuggest.isGone){
                            binding.searchSuggest.visibility = View.VISIBLE

                        }
                        if (searchViewArtAdapter == null){
                            binding.searchSuggest.layoutManager = LinearLayoutManager(this@MusicSearchHistoryActivity)
                            searchViewArtAdapter = SearchSuggestAdapter(emptyList()) { songItem ->
                                startInterActivity(Intent(this@MusicSearchHistoryActivity, MusicSearchActivity::class.java).apply {
                                    putExtra("search_txt",songItem)
                                }, PlaybacksAd.SEARCH_RESULTS_INTER.requestId,true)
                            }
                            binding.searchSuggest.adapter = searchViewArtAdapter
                        }
                        searchViewArtAdapter?.addData(it.suggestions)
                    }
                }
            }
            searchEditText.setOnEditorActionListener { v, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                    (event?.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_ENTER)) {

                    // 处理确认事件
                    searchAction()
                    // 隐藏软键盘
                    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.hideSoftInputFromWindow(v.windowToken, 0)

                    true // 消费事件
                } else {
                    false
                }
            }
        }
        ImmersionBar.with(this).navigationBarColor(R.color.new_color).init()

//        InternalDatabase.newInstance(this@MusicSearchActivity).searchHistory().map { history ->
        lifecycleScope.launch {
            try {

                data?.searchHistory()?.collect{
//                Log.e("history----", it.toString())
                    val list = ArrayList<SearchBean>()
                    newHistoryList = it
                    it.forEach { ios->
                        list.add(SearchBean(ios.query))
                    }
// 配置Flexbox布局
                    val layoutManager =  FlexboxLayoutManager(this@MusicSearchHistoryActivity)
                    layoutManager.setFlexDirection(FlexDirection.ROW)
                    layoutManager.setJustifyContent(JustifyContent.FLEX_START)
                    layoutManager.maxLine = 3
                    binding.flowList.setLayoutManager(layoutManager)

                    val adapter =
                        SearchHisItemAdapter(
                            list
                        )
                    adapter.setOnItemClickListener(object :
                        SearchHisItemAdapter.OnItemClickListener{
                        override fun onItemClick(item: SearchBean?) {
                            startInterActivity(Intent(this@MusicSearchHistoryActivity, MusicSearchActivity::class.java).apply {
                                putExtra("search_txt",item?.text)
                            }, PlaybacksAd.SEARCH_RESULTS_INTER.requestId,true)

                        }

                        override fun onDeleteClick(position: Int) {
                            newHistoryList?.let {
                                if (it.isNullOrEmpty()){
                                    return
                                }
                            }
                            newHistoryList?.forEach {
                                if (it.query == adapter.data.getOrNull(position)?.text){
                                    data?.query {
                                        delete(it)
                                    }
                                }
                            }
                            adapter.removeItem(position)

                        }

                    })

                    binding.flowList.setAdapter(adapter)

                }
            }catch (e : Exception){
                e.printStackTrace()
            }

        }

    }

    private fun searchAction() {
        if (TextUtils.isEmpty(binding.tops.searchEditText.text.toString())) {
            ToastUtils.showShort("Please input content")
            return
        }
        firebaseLog("search_enter_to_search")
        startInterActivity(Intent(this@MusicSearchHistoryActivity, MusicSearchActivity::class.java).apply {
            putExtra("search_txt",binding.tops.searchEditText.text.toString())
        }, PlaybacksAd.SEARCH_RESULTS_INTER.requestId,true)
    }





}
