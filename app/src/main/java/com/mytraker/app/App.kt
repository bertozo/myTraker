package com.mytraker.app

import android.app.Application
import androidx.room.Room
import com.mytraker.app.data.Db
import com.mytraker.app.data.Repository
import com.mytraker.app.data.Settings
import com.mytraker.app.reminders.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class App : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val settings by lazy { Settings(this) }
    val repo by lazy { Repository(this, Room.databaseBuilder(this, Db::class.java, "mytraker.db").build().dao()) }

    override fun onCreate() {
        super.onCreate()
        Reminders.createChannel(this)
    }
}
