package com.rucativava.notifylater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val key = intent.getStringExtra("key") ?: return
        val at = SnoozeTimes.options().firstOrNull { it.first == intent.getStringExtra("label") } ?: return
        SnoozeTimes.snooze(ctx, key, at.second)
    }
}
