package com.bookkeeping.app

import android.app.Application

class BookkeepingApp : Application() {
    // 首版保持轻量：数据库按 needs 懒加载，主题偏好后续接入 DataStore。
    override fun onCreate() {
        super.onCreate()
    }
}
