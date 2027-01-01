package com.mytraker.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mytraker.app.backup.Backup
import kotlinx.coroutines.launch

/** adb shell am broadcast -n com.mytraker.app.debug/com.mytraker.app.DemoDataReceiver */
class DemoDataReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        val pending = goAsync()
        app.scope.launch {
            try {
                app.repo.restore(Backup.decode(app.assets.open("demo.json").use { it.readBytes().decodeToString() }))
            } finally {
                pending.finish()
            }
        }
    }
}
