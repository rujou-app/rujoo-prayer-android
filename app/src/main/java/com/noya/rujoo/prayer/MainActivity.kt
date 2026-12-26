package com.noya.rujoo.prayer

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

class MainActivity : Activity() {

    private val cities = listOf(
        Triple("القاهرة", 30.0444, 31.2357), Triple("الجيزة", 30.0131, 31.2089),
        Triple("الإسكندرية", 31.2001, 29.9187), Triple("المنصورة", 31.0409, 31.3785),
        Triple("طنطا", 30.7885, 31.0019), Triple("أسيوط", 27.1809, 31.1837),
        Triple("الأقصر", 25.6872, 32.6396), Triple("أسوان", 24.0889, 32.8998),
        Triple("بورسعيد", 31.2653, 32.3019), Triple("السويس", 29.9668, 32.5498),
        Triple("المنيا", 28.1099, 30.7503), Triple("الفيوم", 29.3084, 30.8428)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Pal.cream
        if (Build.VERSION.SDK_INT >= 23) {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        askPermissions(false)
        Adhan.channel(this)
        try { Adhan.scheduleAll(this) } catch (e: Exception) {}
        try { NextPrayerService.start(this) } catch (e: Exception) {}
    }

    override fun onResume() {
        super.onResume()
        build()
    }

    private fun askPermissions(location: Boolean) {
        val want = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            want.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (location && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            want.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (want.isNotEmpty()) requestPermissions(want.toTypedArray(), 40)
    }

    private fun build() {
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Pal.cream)
        val col = column()
        col.setPadding(dp(22), dp(16), dp(22), dp(28))
        scroll.addView(col)
        setContentView(scroll)

        val head = row()
        val titleCol = column()
        titleCol.addView(text("رجوع", 30f, Pal.navy, bold = true, serif = true))
        titleCol.addView(text("مواقيت الصلاة", 13f, Pal.terra))
        head.addView(titleCol, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        head.addView(text("من نويا", 11f, Pal.navySoft, gravity = Gravity.END))
        col.addView(head)
        col.addView(spacer(6))

        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone(Store.tz(this)))
        val fmt = SimpleDateFormat("EEEE d MMMM yyyy", Locale("ar", "EG"))
        col.addView(text(PrayerTimes.toArabicDigits(fmt.format(cal.time)) + " · " + Store.place(this), 13f, Pal.navySoft))
        col.addView(spacer(18))

        val times = Adhan.today(this)
        val now = Adhan.nowMinutes(this)
        val next = PrayerTimes.next(times, now)

        // كارت الصلاة الجاية
        val card = column()
        card.setPadding(dp(20), dp(18), dp(20), dp(18))
        card.background = roundRect(Pal.navy, dp(18))
        card.addView(text("الصلاة القادمة", 13f, Pal.creamDeep))
        card.addView(spacer(6))
        if (next != null) {
            card.addView(text(next.label, 34f, Pal.cream, bold = true, serif = true))
            card.addView(spacer(2))
            card.addView(text(PrayerTimes.clock(next.minutes), 22f, Pal.cream))
            card.addView(spacer(10))
            card.addView(text("باقي " + PrayerTimes.remaining(next.minutes - now), 14f, Pal.creamDeep))
        } else {
            card.addView(text("الفجر", 34f, Pal.cream, bold = true, serif = true))
            card.addView(spacer(2))
            card.addView(text(PrayerTimes.clock(times.first().minutes), 22f, Pal.cream))
            card.addView(spacer(10))
            card.addView(text("باقي " + PrayerTimes.remaining(1440 - now + times.first().minutes), 14f, Pal.creamDeep))
        }
        col.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        col.addView(spacer(18))

        col.addView(text("مواقيت النهاردة", 13f, Pal.navySoft))
        col.addView(spacer(6))
        for (t in times) {
            col.addView(prayerRow(t, next != null && t.key == next.key))
        }

        col.addView(hairline())
        col.addView(spacer(4))

        val buttons = row()
        val locate = button("تحديث الموقع", true) { askPermissions(true); locate() }
        val preview = button("شاشة الأذان", false) {
            startActivity(Intent(this, AdhanActivity::class.java).putExtra("label", "العصر").putExtra("time", PrayerTimes.clock(890)))
        }
        val lp1 = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        lp1.leftMargin = dp(6)
        buttons.addView(locate, lp1)
        val lp2 = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        lp2.rightMargin = dp(6)
        buttons.addView(preview, lp2)
        col.addView(buttons)
        col.addView(spacer(16))

        val missing = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) missing.add("الإشعارات")
        if (!Adhan.canExact(this)) missing.add("المنبه الدقيق")
        if (!Settings.canDrawOverlays(this)) missing.add("الظهور فوق التطبيقات")
        if (missing.isNotEmpty()) {
            val note = column()
            note.setPadding(dp(16), dp(14), dp(16), dp(14))
            note.background = roundRect(Pal.creamDeep, dp(14))
            note.addView(text("عشان الأذان يشتغل صح محتاج إذن: " + missing.joinToString("، "), 13f, Pal.navy))
            note.addView(spacer(10))
            note.addView(button("تفعيل الأذان كامل", true) { fixPermissions() })
            col.addView(note)
            col.addView(spacer(14))
        }

        col.addView(text("طريقة الحساب: " + PrayerTimes.methodName(Store.method(this)), 11f, Pal.navySoft))
        col.addView(spacer(4))
        col.addView(text("الحساب بيتم على الموبايل من غير إنترنت", 11f, Pal.navySoft))
    }

    private fun prayerRow(t: PrayerTimes.Time, isNext: Boolean): View {
        val r = row()
        r.setPadding(dp(12), dp(11), dp(12), dp(11))
        r.background = if (isNext) roundRect(Pal.creamDeep, dp(12)) else roundRect(Color.TRANSPARENT, dp(12))
        val nameColor = if (isNext) Pal.terra else Pal.ink
        val timeColor = if (isNext) Pal.navy else Pal.navySoft
        val name = text(t.label, 17f, nameColor, bold = isNext)
        val time = text(PrayerTimes.clock(t.minutes), 17f, timeColor, bold = isNext, gravity = Gravity.END)
        r.addView(name, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        r.addView(time)
        return r
    }

    private fun fixPermissions() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 41)
            return
        }
        if (!Adhan.canExact(this) && Build.VERSION.SDK_INT >= 31) {
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            } catch (e: Exception) {}
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } catch (e: Exception) {}
        }
    }

    private fun locate() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) return
        val lm = getSystemService(LocationManager::class.java) ?: return
        var best: Location? = null
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)) {
            try {
                val l = lm.getLastKnownLocation(p)
                if (l != null && (best == null || l.time > best.time)) best = l
            } catch (e: Exception) {}
        }
        if (best != null) applyLocation(best.latitude, best.longitude)
        try {
            lm.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, { loc -> applyLocation(loc.latitude, loc.longitude) }, null)
        } catch (e: Exception) {}
    }

    private fun applyLocation(lat: Double, lng: Double) {
        var name = "موقعك الحالي"
        var bestD = Double.MAX_VALUE
        for ((n, clat, clng) in cities) {
            val d = abs(clat - lat) + abs(clng - lng)
            if (d < bestD) { bestD = d; name = n }
        }
        val tz = if (bestD < 0.6) "Africa/Cairo" else java.util.TimeZone.getDefault().id
        Store.saveLocation(this, lat, lng, if (bestD < 0.6) name else "موقعك الحالي", tz)
        Adhan.scheduleAll(this)
        build()
    }
}
