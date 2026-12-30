package com.extraordinary.weaves.tendency.online.bean

import com.extraordinary.weaves.tendency.online.database.entities.LocalItem
import com.zionhuang.innertube.models.YTItem

data class SimilarRecommendation(
    val title: LocalItem,
    val items: List<YTItem>,
)
