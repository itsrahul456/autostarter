package com.example.autostarter

import android.app.NotificationManager
import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotificationBlocker : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    private val sweeper = object : Runnable {
        override fun run() {
            sweep()
            handler.postDelayed(this, 3000)
        }
    }

    private fun prefs() = getSharedPreferences("cfg", MODE_PRIVATE)

    private fun target(): String? =
        if (prefs().getBoolean("block", true)) prefs().getString("target", null) else null

    override fun onListenerConnected() {
        super.onListenerConnected()
        silenceChannels()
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
        } catch (e: Exception) {
        }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == target()) {
            kill(sbn)
            silenceChannels()
        }
    }

    private fun kill(sbn: StatusBarNotification) {
        try {
            cancelNotification(sbn.key)
        } catch (e: Exception) {
        }
    }

    private fun sweep() {
        val t = target() ?: return
        try {
            activeNotifications?.filter { it.packageName == t }?.forEach { kill(it) }
        } catch (e: Exception) {
        }
    }

    private fun silenceChannels() {
        val t = target() ?: return
        try {
            val user = Process.myUserHandle()
            val channels = getNotificationChannels(t, user) ?: return
            for (c in channels) {
                if (c.importance != NotificationManager.IMPORTANCE_NONE) {
                    c.importance = NotificationManager.IMPORTANCE_NONE
                    updateNotificationChannel(t, user, c)
                }
            }
        } catch (e: Exception) {
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(sweeper)
        super.onDestroy()
    }
}
