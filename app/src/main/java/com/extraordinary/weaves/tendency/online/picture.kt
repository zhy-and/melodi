package com.extraordinary.weaves.tendency.online

import com.extraordinary.weaves.tendency.R

fun randomBitmap(): Int = posBitmap((0..2).random())

fun posBitmap(type: Int): Int = when (type % 3) {
    1 -> R.mipmap.most_for
    2 -> R.mipmap.most_fv
    else -> R.mipmap.most_one
}
