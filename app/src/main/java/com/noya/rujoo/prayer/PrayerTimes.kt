package com.noya.rujoo.prayer

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/** حساب مواقيت الصلاة محلياً على الجهاز، من غير إنترنت. */
object PrayerTimes {

    const val METHOD_EGYPT = 0
    const val METHOD_MWL = 1
    const val METHOD_MAKKAH = 2
    const val METHOD_KARACHI = 3

    data class Params(val fajr: Double, val isha: Double, val ishaMinutes: Int = 0)

    data class Time(val key: String, val label: String, val minutes: Int)

    fun params(method: Int): Params = when (method) {
        METHOD_MWL -> Params(18.0, 17.0)
        METHOD_MAKKAH -> Params(18.5, 0.0, 90)
        METHOD_KARACHI -> Params(18.0, 18.0)
        else -> Params(19.5, 17.5)
    }

    fun methodName(method: Int): String = when (method) {
        METHOD_MWL -> "رابطة العالم الإسلامي"
        METHOD_MAKKAH -> "أم القرى"
        METHOD_KARACHI -> "جامعة العلوم الإسلامية بكراتشي"
        else -> "الهيئة المصرية العامة للمساحة"
    }

    private fun rad(d: Double) = d * PI / 180.0
    private fun deg(r: Double) = r * 180.0 / PI

    private fun fixAngle(a0: Double): Double {
        var a = a0 % 360.0
        if (a < 0) a += 360.0
        return a
    }

    private fun fixHour(a0: Double): Double {
        var a = a0 % 24.0
        if (a < 0) a += 24.0
        return a
    }

    private fun julian(y: Int, m: Int, d: Int): Double {
        var yy = y
        var mm = m
        if (mm <= 2) {
            yy -= 1
            mm += 12
        }
        val a = floor(yy / 100.0)
        val b = 2 - a + floor(a / 4)
        return floor(365.25 * (yy + 4716)) + floor(30.6001 * (mm + 1)) + d + b - 1524.5
    }

    /** يرجع [الميل، معادلة الزمن بالساعات] */
    private fun sunPosition(jd: Double): DoubleArray {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)))
        val e = 23.439 - 0.00000036 * d
        val ra = fixHour(deg(atan2(cos(rad(e)) * sin(rad(l)), cos(rad(l)))) / 15.0)
        val eqt = q / 15.0 - ra
        val decl = deg(asin(sin(rad(e)) * sin(rad(l))))
        return doubleArrayOf(decl, eqt)
    }

    fun forDate(
        year: Int,
        month: Int,
        day: Int,
        lat: Double,
        lng: Double,
        tzHours: Double,
        method: Int,
        hanafi: Boolean = false
    ): List<Time> {
        val p = params(method)
        val jdBase = julian(year, month, day) - lng / (15.0 * 24.0)

        fun midDay(t: Double): Double = fixHour(12.0 - sunPosition(jdBase + t / 24.0)[1])

        fun angleTime(angle: Double, t: Double, beforeNoon: Boolean): Double {
            val decl = sunPosition(jdBase + t / 24.0)[0]
            val noon = midDay(t)
            val c = (-sin(rad(angle)) - sin(rad(decl)) * sin(rad(lat))) / (cos(rad(decl)) * cos(rad(lat)))
            if (c.isNaN() || c > 1.0 || c < -1.0) return Double.NaN
            val half = deg(acos(c)) / 15.0
            return noon + if (beforeNoon) -half else half
        }

        fun asrTime(factor: Double, t: Double): Double {
            val decl = sunPosition(jdBase + t / 24.0)[0]
            val angle = -deg(atan(1.0 / (factor + tan(rad(abs(lat - decl))))))
            return angleTime(angle, t, false)
        }

        fun local(h: Double): Int {
            if (h.isNaN()) return -1
            val v = fixHour(h + tzHours - lng / 15.0)
            // بنقرّب لفوق: الوقت المعروض ما يسبقش الوقت الحقيقي أبداً
            return ceil(v * 60.0 - 1e-6).toInt()
        }

        val fajr = local(angleTime(p.fajr, 5.0, true))
        val sunrise = local(angleTime(0.833, 6.0, true))
        val dhuhr = local(midDay(12.0) + 2.0 / 60.0)
        val asr = local(asrTime(if (hanafi) 2.0 else 1.0, 13.0))
        val maghrib = local(angleTime(0.833, 18.0, false))
        val isha = if (p.ishaMinutes > 0) {
            val m = local(angleTime(0.833, 18.0, false))
            if (m < 0) -1 else m + p.ishaMinutes
        } else local(angleTime(p.isha, 18.0, false))

        return listOf(
            Time("fajr", "الفجر", fajr),
            Time("sunrise", "الشروق", sunrise),
            Time("dhuhr", "الظهر", dhuhr),
            Time("asr", "العصر", asr),
            Time("maghrib", "المغرب", maghrib),
            Time("isha", "العشاء", isha)
        )
    }

    /** الصلاة الجاية بعد دقيقة معينة من اليوم، أو الفجر بكرة. */
    fun next(times: List<Time>, nowMinutes: Int): Time? {
        val real = times.filter { it.key != "sunrise" && it.minutes >= 0 }
        return real.firstOrNull { it.minutes > nowMinutes }
    }

    fun toArabicDigits(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            sb.append(if (ch in '0'..'9') ('\u0660' + (ch - '0')) else ch)
        }
        return sb.toString()
    }

    fun clock(minutes: Int): String {
        if (minutes < 0) return "—"
        val m = ((minutes % 1440) + 1440) % 1440
        val h24 = m / 60
        val mm = m % 60
        val suffix = if (h24 < 12) "ص" else "م"
        var h = h24 % 12
        if (h == 0) h = 12
        return toArabicDigits(String.format("%d:%02d", h, mm)) + " " + suffix
    }

    fun remaining(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> toArabicDigits("$h") + " ساعة و" + toArabicDigits("$m") + " دقيقة"
            h > 0 -> toArabicDigits("$h") + " ساعة"
            else -> toArabicDigits("$m") + " دقيقة"
        }
    }
}
