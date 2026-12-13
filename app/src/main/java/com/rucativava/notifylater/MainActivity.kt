package com.rucativava.notifylater

import android.app.Activity
import android.app.Notification
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 0)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 80, 40, 40)
        }
        val svc = SnoozeListener.instance
        if (svc == null) {
            list.addView(Button(this).apply {
                text = "Grant notification access"
                setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            })
        } else {
            val mirrored = SnoozeListener.mirroredApps(this)
            val all = svc.activeNotifications ?: emptyArray()
            val shown = all.filter { SnoozeListener.eligible(it, all) }
            list.addView(TextView(this).apply {
                text = "${all.size} active, ${shown.size} shown\n" + all.joinToString("\n") {
                    val summary = it.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
                    "${it.packageName} clearable=${it.isClearable} summary=$summary"
                }
            })
            shown.forEach { sbn ->
                    val extras = sbn.notification.extras
                    val title = extras.getCharSequence(Notification.EXTRA_TITLE) ?: sbn.packageName
                    val body = extras.getCharSequence(Notification.EXTRA_TEXT) ?: ""
                    list.addView(TextView(this).apply {
                        text = "$title\n$body"
                        textSize = 15f
                        setPadding(0, 32, 0, 8)
                    })
                    list.addView(CheckBox(this).apply {
                        text = "Buttons for ${sbn.packageName}"
                        isChecked = sbn.packageName in mirrored
                        setOnCheckedChangeListener { _, on ->
                            SnoozeListener.setMirrored(this@MainActivity, sbn.packageName, on)
                            render()
                        }
                    })
                    val row = LinearLayout(this)
                    SnoozeTimes.options().forEach { (label, at) ->
                        row.addView(Button(this).apply {
                            text = label
                            setOnClickListener { SnoozeTimes.snooze(this@MainActivity, sbn.key, at); refresh() }
                        })
                    }
                    row.addView(Button(this).apply {
                        text = "Pick…"
                        setOnClickListener { SnoozeTimes.pick(this@MainActivity, sbn.key) { refresh() } }
                    })
                    list.addView(HorizontalScrollView(this).apply { addView(row) })
                }
        }
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(list) })
    }

    private fun refresh() = window.decorView.postDelayed({ render() }, 300)
}
