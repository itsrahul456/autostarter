package com.example.autostarter

import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotificationBlocker : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())

    private fun target(): String? {
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        return if (prefs.getBoolean("block", true)) {
            prefs.getString("target", null)
        } else {
            null
        }
    }

    private val sweeper = object : Runnable {
        override fun run() {
            sweep()
            handler.postDelayed(this, 3000)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        sweep()
        handler.removeCallbacks(sweeper)
        handler.postDelayed(sweeper, 3000)
    }

    override fun onListenerDisconnected() {
        handler.removeCallbacks(sweeper)

        try {
            NotificationListenerService.requestRebind(
                ComponentName(this, NotificationBlocker::class.java)
            )
        } catch (_: Exception) {
        }

        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == target()) {
            kill(sbn)
        }
    }

    private fun kill(sbn: StatusBarNotification) {
        try {
            cancelNotification(sbn.key)
        } catch (_: Exception) {
        }
    }

    private fun sweep() {
        val selected = target() ?: return

        try {
            activeNotifications
                ?.filter { it.packageName == selected }
                ?.forEach { kill(it) }
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(sweeper)
        super.onDestroy()
    }
}
