package com.sakina.app

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.*

/** Calcul astronomique des heures de prière (même algorithme que l'application web Sakina). */
data class Method(val name: String, val fajr: Double, val isha: Double, val ishaMin: Int = 0, val offsets: IntArray = IntArray(5))

object Methods {
    val TN = Method("Tunisie", 18.0, 18.0, offsets = intArrayOf(1, 1, 1, 5, 1))
    val DZ = Method("Algérie", 18.0, 17.0, offsets = intArrayOf(0, 0, 0, 3, 0))
    val MA = Method("Maroc", 19.0, 17.0, offsets = intArrayOf(0, 5, 0, 5, 0))
    val EG = Method("Égypte", 19.5, 17.5)
    val UAQ = Method("Umm al-Qura", 18.5, 0.0, ishaMin = 90)
    val DUBAI = Method("Émirats", 18.2, 18.2)
    val DIY = Method("Turquie Diyanet", 18.0, 17.0, offsets = intArrayOf(0, 5, 4, 7, 0))
    val UOIF = Method("France UOIF", 12.0, 12.0)
    val MWL = Method("Ligue islamique mondiale", 18.0, 17.0)
    val ISNA = Method("ISNA", 15.0, 15.0)
    val KAR = Method("Karachi", 18.0, 18.0)
    val JAKIM = Method("JAKIM", 20.0, 18.0)
    val KEMENAG = Method("Kemenag", 20.0, 18.0)

    /** Méthode officielle selon le code pays (ISO) donné par la position GPS. */
    fun forCountry(cc: String?): Method = when (cc?.uppercase()) {
        "TN" -> TN; "DZ" -> DZ; "MA" -> MA; "EG", "LY", "SD" -> EG
        "SA", "YE", "BH", "OM" -> UAQ; "AE", "QA", "KW" -> DUBAI; "TR" -> DIY; "FR" -> UOIF
        "US", "CA" -> ISNA; "PK", "IN", "BD", "AF" -> KAR; "MY", "SG", "BN" -> JAKIM; "ID" -> KEMENAG
        else -> MWL
    }
}

object PrayerTimes {
    private fun rad(d: Double) = d * PI / 180
    private fun deg(r: Double) = r * 180 / PI
    private fun fix(a: Double, b: Double): Double { val x = a - b * floor(a / b); return if (x < 0) x + b else x }
    private fun dsin(d: Double) = sin(rad(d)); private fun dcos(d: Double) = cos(rad(d)); private fun dtan(d: Double) = tan(rad(d))
    private fun dacos(x: Double) = deg(acos(x)); private fun dasin(x: Double) = deg(asin(x))
    private fun datan2(y: Double, x: Double) = deg(atan2(y, x)); private fun dacot(x: Double) = deg(atan(1 / x))

    private fun julian(y0: Int, m0: Int, d: Int): Double {
        var y = y0; var m = m0
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0); val b = 2 - a + floor(a / 4)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }
    private fun sun(jd: Double): Pair<Double, Double> {
        val dd = jd - 2451545; val g = fix(357.529 + 0.98560028 * dd, 360.0); val q = fix(280.459 + 0.98564736 * dd, 360.0)
        val l = fix(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g), 360.0); val e = 23.439 - 0.00000036 * dd
        val ra = fix(datan2(dcos(e) * dsin(l), dcos(l)) / 15, 24.0)
        return Pair(dasin(dsin(e) * dsin(l)), q / 15 - ra)
    }

    /** Renvoie les heures locales (en heures décimales) : Fajr, Lever, Dhuhr, Asr, Maghrib, Isha. */
    fun compute(cal: Calendar, lat: Double, lng: Double, m: Method, asrFactor: Int = 1): DoubleArray {
        val tz = cal.timeZone.getOffset(cal.timeInMillis) / 3600000.0
        val jd = julian(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)) - lng / (15 * 24)
        fun noon(h: Double) = fix(12 - sun(jd + h / 24).second, 24.0)
        fun ang(a: Double, h: Double, ccw: Boolean): Double {
            val dec = sun(jd + h / 24).first
            val t = dacos((-dsin(a) - dsin(dec) * dsin(lat)) / (dcos(dec) * dcos(lat))) / 15
            return noon(h) + if (ccw) -t else t
        }
        fun asr(f: Int, h: Double): Double { val dec = sun(jd + h / 24).first; return ang(-dacot(f + dtan(abs(lat - dec))), h, false) }
        var fajr = ang(m.fajr, 5.0, true); val rise = ang(0.833, 6.0, true); val dhuhr = noon(12.0)
        val asrT = asr(asrFactor, 13.0); val set = ang(0.833, 18.0, false)
        var isha = if (m.ishaMin > 0) set + m.ishaMin / 60.0 else ang(m.isha, 18.0, false)
        val night = 24 - (set - rise)
        if (fajr.isNaN()) fajr = rise - night * m.fajr / 60
        if (isha.isNaN()) isha = set + night * m.isha / 60
        val o = m.offsets
        return doubleArrayOf(fajr + o[0] / 60.0, rise, dhuhr + o[1] / 60.0, asrT + o[2] / 60.0, set + o[3] / 60.0, isha + o[4] / 60.0)
            .map { it + tz - lng / 15 }.toDoubleArray()
    }

    /** Heure décimale -> millisecondes pour le jour du calendrier donné. */
    fun toMillis(day: Calendar, h: Double): Long {
        val c = day.clone() as Calendar
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis + (h * 3600000).roundToLong()
    }
    fun hm(h: Double): String { val t = fix(h + 0.5 / 60, 24.0); return "%02d:%02d".format(t.toInt(), ((t - t.toInt()) * 60).toInt()) }
    fun now(): Calendar = Calendar.getInstance(TimeZone.getDefault())
}
