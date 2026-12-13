package com.rucativava.notifylater

import android.app.Notification
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// Fired by the alarm: brings the snoozed copy back, on the channel with sound.
class ReturnReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val key = intent.getStringExtra("key") ?: return
        @Suppress("DEPRECATION")
        val copy = intent.getParcelableExtra<Notification>("copy") ?: return
        ctx.getSystemService(NotificationManager::class.java).notify(
            key, 0,
            Notification.Builder.recoverBuilder(ctx, copy).setChannelId(SnoozeListener.CH_BACK).build()
        )
    }
}
