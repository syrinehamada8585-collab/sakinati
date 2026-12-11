package com.sakina.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Calendar

/** Widget de prière (écran d'accueil). */
class PrayerWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { updateAll(c) }

    companion object {
        private val VERSES = arrayOf("فَإِنَّ مَعَ الْعُسْرِ يُسْرًا", "فَاذْكُرُونِي أَذْكُرْكُمْ", "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
            "لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا", "وَمَن يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ", "ادْعُونِي أَسْتَجِبْ لَكُمْ",
            "لَا تَقْنَطُوا مِن رَّحْمَةِ اللَّهِ", "وَإِذَا سَأَلَكَ عِبَادِي عَنِّي فَإِنِّي قَرِيبٌ")

        private val COL = intArrayOf(R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4)
        private val NM = intArrayOf(R.id.n0, R.id.n1, R.id.n2, R.id.n3, R.id.n4)
        private val TM = intArrayOf(R.id.t0, R.id.t1, R.id.t2, R.id.t3, R.id.t4)
        private val IQ = intArrayOf(R.id.q0, R.id.q1, R.id.q2, R.id.q3, R.id.q4)

        /** Widget riche : prochaine prière + compte à rebours, mosquée ou ville, date hégirienne, lever du soleil, les 5 prières avec l'iqama. */
        fun updateAll(c: Context) {
            val wm = AppWidgetManager.getInstance(c)
            val ids = wm.getAppWidgetIds(ComponentName(c, PrayerWidget::class.java)); if (ids.isEmpty()) return
            val pl = Store.place(c); val m = Methods.forCountry(pl.country); val now = PrayerTimes.now()
            val P5 = listOf(0, 2, 3, 4, 5)
            var day = PrayerTimes.now(); var t = PrayerTimes.compute(day, pl.lat, pl.lng, m, Store.asr(c))
            var nx = P5.indexOfFirst { PrayerTimes.toMillis(day, t[it]) > now.timeInMillis }
            if (nx < 0) { day = PrayerTimes.now().apply { add(Calendar.DAY_OF_MONTH, 1) }; t = PrayerTimes.compute(day, pl.lat, pl.lng, m, Store.asr(c)); nx = 0 }
            val fri = day.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY && Store.gender(c) != "f"
            val name = { k: Int -> if (k == 1 && fri) (Tx.t(c, "jum") ?: "Jumuʿa") else Tx.prayer(c, P5[k]) }
            val v = RemoteViews(c.packageName, R.layout.widget)
            v.setTextViewText(R.id.next, (Tx.t(c, "nextIn") ?: "%p dans").replace("%p", name(nx)))
            val target = PrayerTimes.toMillis(day, t[P5[nx]])
            v.setChronometer(R.id.cd, android.os.SystemClock.elapsedRealtime() + (target - System.currentTimeMillis()), null, true)
            v.setChronometerCountDown(R.id.cd, true)
            val mq = Store.iqName(c); v.setTextViewText(R.id.place, if (mq.isNotEmpty()) "🕌 $mq" else "📍 ${pl.city}")
            val hij = runCatching {
                val loc = android.icu.util.ULocale(Tx.lang(c) + "@calendar=islamic-umalqura")
                android.icu.text.SimpleDateFormat("d MMMM y", loc).format(java.util.Date())
            }.getOrDefault("")
            v.setTextViewText(R.id.hijri, "🌙 $hij")
            v.setTextViewText(R.id.sun, "☀️ ${Tx.prayer(c, 1)} ${PrayerTimes.hm(t[1])}")
            for (k in 0..4) {
                v.setTextViewText(NM[k], name(k)); v.setTextViewText(TM[k], PrayerTimes.hm(t[P5[k]]))
                val q = if (mq.isNotEmpty()) Store.iqMin(c, k) else 0
                v.setTextViewText(IQ[k], if (q > 0) "+$q" else " ")
                v.setInt(COL[k], "setBackgroundResource", if (k == nx) R.drawable.widget_now else 0)
            }
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 1, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            wm.updateAppWidget(ids, v)
        }
    }
}
