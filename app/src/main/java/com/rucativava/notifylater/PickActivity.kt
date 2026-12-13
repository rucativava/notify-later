package com.rucativava.notifylater

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout

class PickActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val key = intent.getStringExtra("key") ?: return finish()
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }
        SnoozeTimes.options().forEach { (label, at) ->
            list.addView(Button(this).apply {
                text = label
                setOnClickListener { SnoozeTimes.snooze(this@PickActivity, key, at); finish() }
            })
        }
        list.addView(Button(this).apply {
            text = "Pick…"
            setOnClickListener { SnoozeTimes.pick(this@PickActivity, key) { finish() } }
        })
        setContentView(list)
    }
}
