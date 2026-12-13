package com.rucativava.notifylater

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// Fired by the alarm: brings the snoozed copy back, with sound.
class ReturnReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val key = intent.getStringExtra("key") ?: return
        @Suppress("DEPRECATION")
        val open = intent.getParcelableExtra<PendingIntent>("open")
        ctx.getSystemService(NotificationManager::class.java).notify(
            key, 0,
            SnoozeListener.buildMirror(
                ctx, key, intent.getCharSequenceExtra("title"), intent.getCharSequenceExtra("text"),
                open, SnoozeListener.CH_BACK
            )
        )
    }
}
