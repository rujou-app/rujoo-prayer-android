package com.noya.rujoo.prayer

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import java.util.Calendar
import java.util.TimeZone

object Store {
    private const val FILE = "rujoo_prayer"

    fun prefs(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun lat(c: Context): Double = prefs(c).getFloat("lat", 30.0444f).toDouble()
    fun lng(c: Context): Double = prefs(c).getFloat("lng", 31.2357f).toDouble()
    fun place(c: Context): String = prefs(c).getString("place", "القاهرة") ?: "القاهرة"
    fun method(c: Context): Int = prefs(c).getInt("method", PrayerTimes.METHOD_EGYPT)
    fun adhanOn(c: Context): Boolean = prefs(c).getBoolean("adhan", true)
    fun tz(c: Context): String = prefs(c).getString("tz", "Africa/Cairo") ?: "Africa/Cairo"

    fun saveLocation(c: Context, lat: Double, lng: Double, place: String, tz: String) {
        prefs(c).edit().putFloat("lat", lat.toFloat()).putFloat("lng", lng.toFloat())
            .putString("place", place).putString("tz", tz).apply()
    }

    fun save(c: Context, key: String, value: Any) {
        val e = prefs(c).edit()
        when (value) {
            is Int -> e.putInt(key, value)
            is Boolean -> e.putBoolean(key, value)
            is String -> e.putString(key, value)
        }
        e.apply()
    }
}

object Adhan {
    const val CHANNEL = "adhan"
    const val ONGOING = "next_prayer"

    fun today(c: Context, cal: Calendar = Calendar.getInstance(TimeZone.getTimeZone(Store.tz(c)))): List<PrayerTimes.Time> {
        val tz = cal.timeZone.getOffset(cal.timeInMillis).toDouble() / 3600000.0
        return PrayerTimes.forDate(
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH),
            Store.lat(c), Store.lng(c), tz, Store.method(c)
        )
    }

    fun nowMinutes(c: Context): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(Store.tz(c)))
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    /** اسم ووقت الصلاة الجاية (لو خلص النهارده يبقى فجر بكرة). */
    fun nextLabelTime(c: Context): Pair<String, String> {
        val n = PrayerTimes.next(today(c), nowMinutes(c))
        if (n != null) return Pair(n.label, PrayerTimes.clock(n.minutes))
        val cal = Calendar.getInstance(TimeZone.getTimeZone(Store.tz(c)))
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val f = today(c, cal).first()
        return Pair(f.label, PrayerTimes.clock(f.minutes))
    }

    fun channel(c: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, "الأذان", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "تنبيه وقت الصلاة"
            ch.enableVibration(true)
            ch.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            nm.createNotificationChannel(ch)
        }
        if (nm.getNotificationChannel(ONGOING) == null) {
            val ch = NotificationChannel(ONGOING, "الصلاة القادمة", NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
    }

    private fun pending(c: Context, key: String, label: String, time: String, code: Int): PendingIntent {
        val i = Intent(c, AdhanReceiver::class.java)
        i.action = "com.noya.rujoo.prayer.ADHAN"
        i.putExtra("key", key)
        i.putExtra("label", label)
        i.putExtra("time", time)
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun canExact(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    /** يجدول أذان كل الصلوات لليومين الجايين. */
    fun scheduleAll(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        channel(c)
        var code = 100
        for (dayOffset in 0..1) {
            val cal = Calendar.getInstance(TimeZone.getTimeZone(Store.tz(c)))
            cal.add(Calendar.DAY_OF_YEAR, dayOffset)
            val times = today(c, cal)
            for (t in times) {
                if (t.key == "sunrise" || t.minutes < 0) continue
                val at = Calendar.getInstance(TimeZone.getTimeZone(Store.tz(c)))
                at.add(Calendar.DAY_OF_YEAR, dayOffset)
                at.set(Calendar.HOUR_OF_DAY, t.minutes / 60)
                at.set(Calendar.MINUTE, t.minutes % 60)
                at.set(Calendar.SECOND, 0)
                if (at.timeInMillis <= System.currentTimeMillis() + 5000) continue
                val pi = pending(c, t.key, t.label, PrayerTimes.clock(t.minutes), code++)
                try {
                    if (canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.timeInMillis, pi)
                    else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.timeInMillis, pi)
                } catch (e: SecurityException) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.timeInMillis, pi)
                }
            }
        }
    }

    fun notifyAdhan(c: Context, label: String, time: String) {
        channel(c)
        val open = Intent(c, AdhanActivity::class.java)
        open.putExtra("label", label)
        open.putExtra("time", time)
        open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val pi = PendingIntent.getActivity(c, 7, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(c)
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("حان الآن وقت صلاة " + label)
            .setContentText(time)
            .setCategory(Notification.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true)
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.notify(7, b.build())
    }

    /** غطاء الشاشة فوق أي تطبيق، لو المستخدم وافق على إذن الظهور فوق التطبيقات. */
    fun showOverlay(c: Context, label: String, time: String): Boolean {
        if (!Settings.canDrawOverlays(c)) return false
        val wm = c.getSystemService(WindowManager::class.java) ?: return false
        val root = c.column()
        root.setBackgroundColor(Pal.navy)
        root.gravity = Gravity.CENTER
        root.setPadding(c.dp(28), c.dp(40), c.dp(28), c.dp(40))
        root.addView(c.text("حان الآن وقت صلاة", 20f, Pal.creamDeep, gravity = Gravity.CENTER))
        root.addView(c.spacer(18))
        root.addView(c.text(label, 56f, Pal.cream, bold = true, serif = true, gravity = Gravity.CENTER))
        root.addView(c.spacer(10))
        root.addView(c.text(time, 26f, Pal.creamDeep, gravity = Gravity.CENTER))
        root.addView(c.spacer(40))
        val close = c.button("إغلاق", false)
        close.setTextColor(Pal.cream)
        close.background = roundRect(Color.TRANSPARENT, c.dp(14), c.dp(1), Pal.cream)
        root.addView(close)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            PixelFormat.OPAQUE
        )
        lp.gravity = Gravity.CENTER
        var ring: Ringtone? = null
        try {
            wm.addView(root, lp)
        } catch (e: Exception) {
            return false
        }
        if (Store.adhanOn(c)) {
            try {
                val uri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ring = RingtoneManager.getRingtone(c, uri)
                if (Build.VERSION.SDK_INT >= 21) ring.audioAttributes = android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                ring.play()
            } catch (e: Exception) {
            }
        }
        val stop = {
            try { ring?.stop() } catch (e: Exception) {}
            try { wm.removeView(root) } catch (e: Exception) {}
        }
        close.setOnClickListener { stop() }
        Handler(Looper.getMainLooper()).postDelayed({ stop() }, 3 * 60 * 1000L)
        return true
    }
}

class AdhanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val label = intent.getStringExtra("label") ?: "الصلاة"
        val time = intent.getStringExtra("time") ?: ""
        Adhan.notifyAdhan(context, label, time)
        Adhan.showOverlay(context, label, time)
        Adhan.scheduleAll(context)
        try { NextPrayerService.start(context) } catch (e: Exception) {}
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Adhan.scheduleAll(context)
        try { NextPrayerService.start(context) } catch (e: Exception) {}
    }
}

class NextPrayerService : Service() {
    companion object {
        fun start(c: Context) {
            val i = Intent(c, NextPrayerService::class.java)
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Adhan.channel(this)
        Adhan.scheduleAll(this)
        val nl = Adhan.nextLabelTime(this)
        val title = "الصلاة القادمة: " + nl.first + " " + nl.second
        val open = PendingIntent.getActivity(
            this, 3, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, Adhan.ONGOING) else @Suppress("DEPRECATION") Notification.Builder(this)
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(Store.place(this))
            .setContentIntent(open)
            .setOngoing(true)
        startForeground(11, b.build())
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
