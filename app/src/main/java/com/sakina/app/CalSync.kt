package com.sakina.app

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import java.util.Calendar
import java.util.TimeZone

/** Option (désactivée par défaut) : ajoute les 5 prières des 14 prochains jours au calendrier du téléphone. Chaque événement porte la marque [Sakinati] pour être retiré proprement. */
object CalSync {
    private const val MARK = "[Sakinati]"
    fun allowed(c: Context) = c.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED && c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    private fun calId(c: Context): Long? = runCatching {
        c.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.IS_PRIMARY, CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL),
            "${CalendarContract.Calendars.VISIBLE}=1 AND ${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL}>=${CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR}", null, null)?.use { cur ->
            var best: Long? = null
            while (cur.moveToNext()) { val id = cur.getLong(0); if (cur.getInt(1) == 1) return id; if (best == null) best = id }
            best
        }
    }.getOrNull()
    fun clear(c: Context) { if (!allowed(c)) return; runCatching { c.contentResolver.delete(CalendarContract.Events.CONTENT_URI, "${CalendarContract.Events.DESCRIPTION} LIKE ?", arrayOf("%$MARK%")) } }
    fun sync(c: Context): Boolean = runCatching {
        if (!allowed(c)) return false
        clear(c)
        if (!Store.on(c, "calsync", false)) return true
        val cal = calId(c) ?: return false
        val pl = Store.refreshLocation(c); val m = Methods.forCountry(pl.country)
        val tz = TimeZone.getDefault().id
        for (d in 0 until 14) {
            val day = PrayerTimes.now().apply { add(Calendar.DAY_OF_MONTH, d) }
            val t = PrayerTimes.compute(day, pl.lat, pl.lng, m, Store.asr(c))
            for ((k, i) in listOf(0, 2, 3, 4, 5).withIndex()) {
                val st = PrayerTimes.toMillis(day, t[i]); if (st < System.currentTimeMillis() - 3600000) continue
                val v = ContentValues().apply {
                    put(CalendarContract.Events.CALENDAR_ID, cal); put(CalendarContract.Events.TITLE, "🕌 " + Tx.prayer(c, listOf(0, 2, 3, 4, 5)[k]))
                    put(CalendarContract.Events.DESCRIPTION, "Sakinati · سكينتي $MARK"); put(CalendarContract.Events.DTSTART, st); put(CalendarContract.Events.DTEND, st + 10 * 60000)
                    put(CalendarContract.Events.EVENT_TIMEZONE, tz); put(CalendarContract.Events.AVAILABILITY, CalendarContract.Events.AVAILABILITY_FREE); put(CalendarContract.Events.HAS_ALARM, 0)
                }
                c.contentResolver.insert(CalendarContract.Events.CONTENT_URI, v)
            }
        }
        true
    }.getOrDefault(false)
}
