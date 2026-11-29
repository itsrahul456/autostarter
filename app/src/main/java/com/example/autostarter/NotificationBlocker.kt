package com.example.autostarter

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotificationBlocker : NotificationListenerService() {

    private val blocked = setOf("in.mohalla.sharechat")

    override fun onListenerConnected() {
        activeNotifications?.forEach { handle(it) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        handle(sbn)
    }

    private fun handle(sbn: StatusBarNotification) {
        if (sbn.packageName in blocked) {
            cancelNotification(sbn.key)
        }
    }
}
