package com.example.autostarter

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val target = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
            .getString("target", null) ?: return
        if (target.isNotEmpty()) {
            c.startForegroundService(Intent(c, WatcherService::class.java))
        }
    }
}
