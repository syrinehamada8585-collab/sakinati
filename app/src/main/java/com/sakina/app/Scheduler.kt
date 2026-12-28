package com.sakina.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/**
 * Programme la prochaine alarme (rappel 15 min avant, puis adhan, adhkar, Coran).
 * Chaque alarme relit le GPS et reprogramme la suivante : en voyage, tout se recalcule seul.
 */
object Scheduler {
    data class Ev(val at: Long, val kind: String, val idx: Int)

    fun events(c: Context): List<Ev> {
        val pl = Store.refreshLocation(c); val m = Store.method(c, pl); val list = mutableListOf<Ev>()
        for (d in 0..1) {
            val day = PrayerTimes.now().apply { add(Calendar.DAY_OF_MONTH, d) }
            val t = PrayerTimes.compute(day, pl.lat, pl.lng, m, Store.asr(c))
            for (i in listOf(0, 2, 3, 4, 5)) {
                val ms = PrayerTimes.toMillis(day, t[i])
                if (!Store.on(c, "haid", false)) list += Ev(ms - 15 * 60000, "before", i); list += Ev(ms, "adhan", i)
            }
            list += Ev(PrayerTimes.toMillis(day, t[0] + 0.5), "adhkarM", 0)   // 30 min après le Fajr
            list += Ev(PrayerTimes.toMillis(day, t[3] + 0.25), "adhkarE", 0)  // 15 min après le Asr
            list += Ev(PrayerTimes.toMillis(day, 20.0), "quran", 0)
            // Rattrapage : un rappel chaque soir tant qu'il reste des jours (pas pendant les jours d'excuse).
            val haid = Store.on(c, "haid", false)
            // Jeûne du jour indiqué dans l'appli (Ramadan ou surérogatoire) : rappel 5 min avant le Maghrib avec la dou'a de l'iftar.
            if (!haid && Store.fastDay(c) == "%04d%02d%02d".format(day.get(Calendar.YEAR), day.get(Calendar.MONTH) + 1, day.get(Calendar.DAY_OF_MONTH))) list += Ev(PrayerTimes.toMillis(day, t[4]) - 5 * 60000, "iftar", day.get(Calendar.DAY_OF_YEAR))
            if (Store.qadaLeft(c) > 0 && !haid) list += Ev(PrayerTimes.toMillis(day, 20.25), "qada", day.get(Calendar.DAY_OF_YEAR))
            // Période d'excuse : à partir du 3e jour, chaque matin, « As-tu vu la pureté ? » (ghusl puis prière).
            if (haid && Store.gender(c) != "m") { val d0 = Store.haidDay(c); val av = Store.sp(c).getInt("haid_avg", 0); if (d0 == 0 || d0 + d >= maxOf(3, av - 1)) list += Ev(PrayerTimes.toMillis(day, t[1] + 1.0), "haidChk", day.get(Calendar.DAY_OF_YEAR)) }
            // Prières à rattraper : 45 min après le Isha, chaque jour.
            if (Store.qadaPray(c) > 0 && !haid) list += Ev(PrayerTimes.toMillis(day, t[5] + 0.75), "qadaP", day.get(Calendar.DAY_OF_YEAR))
            if (Store.on(c, "eau", true)) for (hh in listOf(9.0, 11.0, 13.5, 15.5, 17.5, 19.5)) list += Ev(PrayerTimes.toMillis(day, hh), "eau", (hh * 2).toInt() + day.get(Calendar.DAY_OF_YEAR))
            if (Store.on(c, "tasbih", true)) list += Ev(PrayerTimes.toMillis(day, 16.5), "tasbih", day.get(Calendar.DAY_OF_YEAR))
            if (Store.on(c, "lockwall", true)) list += Ev(PrayerTimes.toMillis(day, 0.1), "lockwall", 0)
            if (Store.on(c, "calsync", false)) list += Ev(PrayerTimes.toMillis(day, 0.2), "calsync", 0)
            list += Ev(PrayerTimes.toMillis(day, 10.25), "upd", 0)
            // 20 min avant la fin de chaque prière (si elle n'est pas encore cochée)
            if (Store.on(c, "endsoon", true) && !Store.on(c, "haid", false)) { val f2 = t[0] + 24; val ends = listOf(t[1], t[3], t[4], t[5], (t[4] + f2) / 2)
                for ((j, e) in ends.withIndex()) list += Ev(PrayerTimes.toMillis(day, e - Store.endMin(c) / 60.0), "endsoon", j) }
            // Mise à jour du widget et de la notification permanente juste après chaque prière.
            // 5.11 : même sans notification permanente, on rafraîchit le lieu à chaque prière (si « Toujours autoriser »)
            if (!(Store.on(c, "ongoing", true) || Store.on(c, "lockwall", true)) && MosqGps.canBackground(c)) for (p in listOf(0, 2, 3, 4, 5)) list += Ev(PrayerTimes.toMillis(day, t[p] - 25 / 60.0), "wref", 20 + p)
            if (Store.on(c, "ongoing", true) || Store.on(c, "lockwall", true)) { for (p in listOf(0, 2, 3, 4, 5)) list += Ev(PrayerTimes.toMillis(day, t[p] + 0.6 / 60.0), "wref", p); list += Ev(PrayerTimes.toMillis(day, t[1] + 1.05), "wref", 1); list += Ev(PrayerTimes.toMillis(day, t[0] - 1.0), "wref", 6); list += Ev(PrayerTimes.toMillis(day, t[5] + 1.0), "wref", 7); for ((q, e) in listOf(t[1], t[3], t[4], t[5]).withIndex()) list += Ev(PrayerTimes.toMillis(day, e - 20 / 60.0), "wref", 10 + q) }
            // Rappel 10 min avant l'iqama de la mosquée favorite (si l'iqama est d'au moins 12 min après l'adhan).
            if (Store.on(c, "mqgps", false) && Store.iqName(c).isNotEmpty() && Store.mosqLat(c) != 0.0 && !Store.on(c, "haid", false)) { val st = listOf(t[0], t[2], t[3], t[4], t[5]); for (j in 0..4) { val m = Store.iqMin(c, j).let { if (it > 0) it else 10 }; val at = st[j] + (m + 2) / 60.0; list += Ev(PrayerTimes.toMillis(day, at), "mq1", j); list += Ev(PrayerTimes.toMillis(day, at + 10 / 60.0), "mq2", j) } }
            if (Store.iqName(c).isNotEmpty() && !Store.on(c, "haid", false)) { val st = listOf(t[0], t[2], t[3], t[4], t[5]); for (j in 0..4) { val m = Store.iqMin(c, j); if (m >= 12) list += Ev(PrayerTimes.toMillis(day, st[j] + (m - 10) / 60.0), "iqama", j) } }
            // Demander « as-tu prié ? » 40 min après l'adhan, puis après la fin du temps, si la prière n'est pas notée.
            if (Store.on(c, "pcheck", true) && !Store.on(c, "haid", false)) { val f2 = t[0] + 24; val st = listOf(t[0], t[2], t[3], t[4], t[5]); val ends = listOf(t[1], t[3], t[4], t[5], (t[4] + f2) / 2)
                for (j in 0..4) { list += Ev(PrayerTimes.toMillis(day, st[j] + 40 / 60.0), "pcheck", j); list += Ev(PrayerTimes.toMillis(day, ends[j] + 10 / 60.0), "plate", j) } }
            // Nawafil : Duha à l'heure recommandée (quand la chaleur monte) et Witr après l'Isha.
            if (Store.on(c, "nafl", true) && !haid) { list += Ev(PrayerTimes.toMillis(day, t[1] + (t[2] - t[1]) * 0.45), "duha", day.get(Calendar.DAY_OF_YEAR)); list += Ev(PrayerTimes.toMillis(day, t[5] + 1.25), "witr", day.get(Calendar.DAY_OF_YEAR)) }
            if (Store.on(c, "dhikr", true)) for ((k, hh) in listOf(11.25, 18.75).withIndex()) list += Ev(PrayerTimes.toMillis(day, hh), "dhikr", day.get(Calendar.DAY_OF_YEAR) * 2 + k)
            if (Store.gender(c).isNotEmpty() && day.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY && !(Store.gender(c) == "f" && Store.on(c, "haid", false))) list += Ev(PrayerTimes.toMillis(day, 9.0), "jum", day.get(Calendar.WEEK_OF_YEAR))
            if (Store.on(c, "sadaqa", true) && day.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) list += Ev(PrayerTimes.toMillis(day, 10.5), "sadaqa", day.get(Calendar.WEEK_OF_YEAR))
            // 5.9.5 : veille d'un jeûne recommandé (le soir, après l'Isha) et suhur en Ramadan. Pas pendant les règles.
            if (Store.on(c, "fasteve", true) && !haid) { val tm = (day.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
                if (Enc.fastReason(tm) != null) list += Ev(PrayerTimes.toMillis(day, maxOf(t[5] + 0.5, 20.75)), "fastEve", tm.get(Calendar.DAY_OF_YEAR))
                if (Enc.isRamadan(day)) list += Ev(PrayerTimes.toMillis(day, t[0]) - 45 * 60000, "suhoor", day.get(Calendar.DAY_OF_YEAR)) }
            // 5.10 : muhasaba du soir (bilan privé), après l'Isha
            if (Store.on(c, "muh", true)) list += Ev(PrayerTimes.toMillis(day, maxOf(t[5] + 0.75, 21.0)), "muh", day.get(Calendar.DAY_OF_YEAR))
            list += Ev(PrayerTimes.toMillis(day, 10.0), "dua", day.get(Calendar.DAY_OF_YEAR) * 2)
            list += Ev(PrayerTimes.toMillis(day, 21.5), "dua", day.get(Calendar.DAY_OF_YEAR) * 2 + 1)
        }
        runCatching { val a = org.json.JSONArray(Store.occasions(c)); for (i in 0 until a.length()) list += Ev(a.getJSONObject(i).getLong("t"), "occ", i) }
        return list.filter { it.at > System.currentTimeMillis() + 1000 }.sortedBy { it.at }
    }

    fun scheduleNext(c: Context) {
        val next = events(c).firstOrNull() ?: return
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(c, 42,
            Intent(c, AlarmReceiver::class.java).putExtra("kind", next.kind).putExtra("idx", next.idx),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pi)
        PrayerWidget.updateAll(c)
    }
}
