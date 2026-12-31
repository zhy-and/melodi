package com.extraordinary.weaves.tendency.playbacks.bean

import com.extraordinary.weaves.tendency.playbacks.database.entities.LocalItem
import com.zionhuang.innertube.models.YTItem

data class SimilarRecommendation(
    val title: LocalItem,
    val items: List<YTItem>,
)
