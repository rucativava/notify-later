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
        getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(
            NotificationChannel(CH_QUIET, "Snooze buttons", NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(CH_BACK, "Snoozed and back", NotificationManager.IMPORTANCE_DEFAULT),
        ))
    }

    override fun onListenerDisconnected() { instance = null }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!eligible(sbn, activeNotifications ?: emptyArray())) return
        if (sbn.packageName !in mirroredApps(this)) return
        val extras = sbn.notification.extras
        getSystemService(NotificationManager::class.java).notify(
            sbn.key, 0,
            buildMirror(
                this, sbn.key,
                extras.getCharSequence(Notification.EXTRA_TITLE) ?: sbn.packageName,
                extras.getCharSequence(Notification.EXTRA_TEXT),
                sbn.notification.contentIntent, CH_QUIET
            )
        )
        cancelNotification(sbn.key)
    }

    // The app withdrew its notification (e.g. read elsewhere): withdraw the copy too.
    // Our own cancel of the original must not remove the copy.
    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap, reason: Int) {
        if (reason == REASON_LISTENER_CANCEL) return
        getSystemService(NotificationManager::class.java).cancel(sbn.key, 0)
    }

    companion object {
        const val CH_QUIET = "mirror"
        const val CH_BACK = "returned"
        private const val OWN_PKG = "com.rucativava.notifylater"
        var instance: SnoozeListener? = null

        // Skip ongoing and own notifications; skip a group summary only when its children are shown.
        fun eligible(sbn: StatusBarNotification, all: Array<StatusBarNotification>): Boolean {
            if (!sbn.isClearable || sbn.packageName == OWN_PKG) return false
            if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0) return true
            return all.none { it.key != sbn.key && it.groupKey == sbn.groupKey }
        }

        fun buildMirror(
            ctx: Context, key: String, title: CharSequence?, text: CharSequence?,
            open: PendingIntent?, channel: String
        ): Notification {
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            fun action(label: String) = Notification.Action.Builder(
                null as Icon?, label,
                PendingIntent.getBroadcast(
                    ctx, (key + label).hashCode(),
                    Intent(ctx, SnoozeReceiver::class.java).putExtra("key", key).putExtra("label", label),
                    flags
                )
            ).build()
            val more = PendingIntent.getActivity(
                ctx, key.hashCode(),
                Intent(ctx, PickActivity::class.java).putExtra("key", key).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                flags
            )
            return Notification.Builder(ctx, channel)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .addAction(action("Tonight"))
                .addAction(action("Tomorrow"))
                .addAction(Notification.Action.Builder(null as Icon?, "More…", more).build())
                .build()
        }

        fun mirroredApps(ctx: Context): Set<String> =
            ctx.getSharedPreferences("apps", 0).getStringSet("mirrored", emptySet())!!

        fun setMirrored(ctx: Context, pkg: String, on: Boolean) {
            val set = mirroredApps(ctx).toMutableSet()
            if (on) set.add(pkg) else set.remove(pkg)
            ctx.getSharedPreferences("apps", 0).edit().putStringSet("mirrored", set).apply()
        }
    }
}
