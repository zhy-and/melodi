package com.extraordinary.weaves.tendency.playbacks.extensions

import com.blankj.utilcode.util.LogUtils
import com.google.firebase.analytics.FirebaseAnalytics
import com.extraordinary.weaves.tendency.application.GlobalMusApp


fun firebaseLog(eventName: String){
    try {
        GlobalMusApp.instance?.let {
            LogUtils.e(eventName)
            FirebaseAnalytics.getInstance(it).logEvent(eventName,null)
        }
    }catch (e : Exception){
        e.printStackTrace()
    }

}
