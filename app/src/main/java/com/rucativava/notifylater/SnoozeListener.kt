package com.rucativava.notifylater

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class SnoozeListener : NotificationListenerService() {

    override fun onListenerConnected() {
        instance = this
        val nm = getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel("mirror")
        nm.createNotificationChannels(listOf(
            NotificationChannel(CH_NEW, "Notifications", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CH_BACK, "Snoozed and back", NotificationManager.IMPORTANCE_HIGH),
        ))
    }

    override fun onListenerDisconnected() { instance = null }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!eligible(sbn, activeNotifications ?: emptyArray())) return
        if (sbn.packageName !in mirroredApps(this)) return
        val n = sbn.notification
        val x = n.extras
        val text = x.getCharSequence(Notification.EXTRA_TEXT)
        val big = x.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: x.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n")
            ?: text
        val app = try { packageManager.getApplicationInfo(sbn.packageName, 0) } catch (e: PackageManager.NameNotFoundException) { null }
        val name = app?.let { packageManager.getApplicationLabel(it) } ?: sbn.packageName
        val large = n.getLargeIcon() ?: app?.let { iconOf(packageManager.getApplicationIcon(it)) }
        getSystemService(NotificationManager::class.java).notify(
            sbn.key, 0,
            buildMirror(this, sbn.key, x.getCharSequence(Notification.EXTRA_TITLE) ?: name, text, big, name, large, n.contentIntent)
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
        const val CH_NEW = "copies"
        const val CH_BACK = "returned"
        private const val OWN_PKG = "com.rucativava.notifylater"
        var instance: SnoozeListener? = null

        // Skip ongoing and own notifications; skip a group summary only when its children are shown.
        fun eligible(sbn: StatusBarNotification, all: Array<StatusBarNotification>): Boolean {
            if (!sbn.isClearable || sbn.packageName == OWN_PKG) return false
            if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0) return true
            return all.none { it.key != sbn.key && it.groupKey == sbn.groupKey }
        }

        private fun iconOf(d: Drawable): Icon {
            val b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, 128, 128)
            d.draw(Canvas(b))
            return Icon.createWithBitmap(b)
        }

        fun buildMirror(
            ctx: Context, key: String, title: CharSequence?, text: CharSequence?, big: CharSequence?,
            app: CharSequence, large: Icon?, open: PendingIntent?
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
            return Notification.Builder(ctx, CH_NEW)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(big))
                .setSubText(app)
                .setLargeIcon(large)
                .setContentIntent(open)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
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
