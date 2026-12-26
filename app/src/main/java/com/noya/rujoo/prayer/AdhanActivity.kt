package com.noya.rujoo.prayer

import android.app.Activity
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout

/** الشاشة الكاملة اللي تغطي الموبايل وقت الأذان. */
class AdhanActivity : Activity() {

    private var ring: Ringtone? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Pal.navy

        val next = PrayerTimes.next(Adhan.today(this), Adhan.nowMinutes())
        val label = intent.getStringExtra("label") ?: next?.label ?: "الصلاة"
        val time = intent.getStringExtra("time") ?: (next?.let { PrayerTimes.clock(it.minutes) } ?: "")
        build(label, time)
        if (Store.adhanOn(this)) playSound()
        Handler(Looper.getMainLooper()).postDelayed({ finish() }, 3 * 60 * 1000L)
    }

    private fun build(label: String, time: String) {
        val root = column()
        root.setBackgroundColor(Pal.navy)
        root.gravity = Gravity.CENTER
        root.setPadding(dp(28), dp(60), dp(28), dp(40))

        root.addView(text("رجوع", 18f, Pal.creamDeep, serif = true, gravity = Gravity.CENTER))
        root.addView(spacer(28))
        root.addView(text("حان الآن وقت صلاة", 20f, Pal.creamDeep, gravity = Gravity.CENTER))
        root.addView(spacer(14))
        root.addView(text(label, 54f, Pal.cream, bold = true, serif = true, gravity = Gravity.CENTER))
        root.addView(spacer(10))
        root.addView(text(time, 26f, Pal.creamDeep, gravity = Gravity.CENTER))
        root.addView(spacer(30))
        root.addView(text("الله أكبر الله أكبر", 18f, Pal.creamDeep, gravity = Gravity.CENTER))
        root.addView(spacer(44))

        val close = button("إغلاق", false)
        close.setTextColor(Pal.cream)
        close.background = roundRect(0x00000000, dp(14), dp(1), Pal.cream)
        val lp = LinearLayout.LayoutParams(dp(200), LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.CENTER
        root.addView(close, lp)
        close.setOnClickListener { finish() }
        setContentView(root)
    }

    private fun playSound() {
        try {
            val uri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ring = RingtoneManager.getRingtone(this, uri)
            if (Build.VERSION.SDK_INT >= 21) {
                ring?.audioAttributes = android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            }
            ring?.play()
        } catch (e: Exception) {
        }
    }

    override fun onDestroy() {
        try { ring?.stop() } catch (e: Exception) {}
        super.onDestroy()
    }
}
