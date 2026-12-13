package com.rucativava.notifylater

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class SnoozeListener : NotificationListenerService() {

    override fun onListenerConnected() {
        instance = this
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Snooze buttons", NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onListenerDisconnected() { instance = null }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!eligible(sbn, activeNotifications ?: emptyArray())) return
        if (sbn.packageName !in mirroredApps(this)) return

        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        fun action(label: String) = Notification.Action.Builder(
            null as Icon?, label,
            PendingIntent.getBroadcast(
                this, (sbn.key + label).hashCode(),
                Intent(this, SnoozeReceiver::class.java).putExtra("key", sbn.key).putExtra("label", label),
                flags
            )
        ).build()
        val more = PendingIntent.getActivity(
            this, sbn.key.hashCode(),
            Intent(this, PickActivity::class.java).putExtra("key", sbn.key).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            flags
        )

        val extras = sbn.notification.extras
        val mirror = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(extras.getCharSequence(Notification.EXTRA_TITLE) ?: sbn.packageName)
            .setContentText(extras.getCharSequence(Notification.EXTRA_TEXT))
            .setContentIntent(sbn.notification.contentIntent)
            .setAutoCancel(true)
            .addAction(action("Tonight"))
            .addAction(action("Tomorrow"))
            .addAction(Notification.Action.Builder(null as Icon?, "More…", more).build())
            .build()
        getSystemService(NotificationManager::class.java).notify(sbn.key, 0, mirror)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        getSystemService(NotificationManager::class.java).cancel(sbn.key, 0)
    }

    companion object {
        const val CHANNEL = "mirror"
        var instance: SnoozeListener? = null

        // Skip ongoing and own notifications; skip a group summary only when its children are shown.
        fun eligible(sbn: StatusBarNotification, all: Array<StatusBarNotification>): Boolean {
            if (!sbn.isClearable || sbn.packageName == OWN_PKG) return false
            if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0) return true
            return all.none { it.key != sbn.key && it.groupKey == sbn.groupKey }
        }

        private const val OWN_PKG = "com.rucativava.notifylater"

        fun mirroredApps(ctx: Context): Set<String> =
            ctx.getSharedPreferences("apps", 0).getStringSet("mirrored", emptySet())!!

        fun setMirrored(ctx: Context, pkg: String, on: Boolean) {
            val set = mirroredApps(ctx).toMutableSet()
            if (on) set.add(pkg) else set.remove(pkg)
            ctx.getSharedPreferences("apps", 0).edit().putStringSet("mirrored", set).apply()
        }
    }
}
