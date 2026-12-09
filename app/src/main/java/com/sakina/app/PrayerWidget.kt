package com.sakina.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Calendar

/** Widget : prochaine prière + verset du jour (écran d'accueil, et écran de verrouillage si le téléphone le permet). */
class PrayerWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { updateAll(c) }

    companion object {
        private val VERSES = arrayOf("فَإِنَّ مَعَ الْعُسْرِ يُسْرًا", "فَاذْكُرُونِي أَذْكُرْكُمْ", "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
            "لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا", "وَمَن يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ", "ادْعُونِي أَسْتَجِبْ لَكُمْ",
            "لَا تَقْنَطُوا مِن رَّحْمَةِ اللَّهِ", "وَإِذَا سَأَلَكَ عِبَادِي عَنِّي فَإِنِّي قَرِيبٌ")

        fun updateAll(c: Context) {
            val wm = AppWidgetManager.getInstance(c)
            val ids = wm.getAppWidgetIds(ComponentName(c, PrayerWidget::class.java)); if (ids.isEmpty()) return
            val pl = Store.place(c); val m = Methods.forCountry(pl.country); val now = PrayerTimes.now()
            var label = ""; var time = ""
            for (d in 0..1) {
                val day = PrayerTimes.now().apply { add(Calendar.DAY_OF_MONTH, d) }
                val t = PrayerTimes.compute(day, pl.lat, pl.lng, m, Store.asr(c))
                val i = listOf(0, 2, 3, 4, 5).firstOrNull { PrayerTimes.toMillis(day, t[it]) > now.timeInMillis }
                if (i != null) { label = "${Store.NAMES_FR[i]} · ${Store.NAMES_AR[i]}"; time = PrayerTimes.hm(t[i]) + " · " + pl.city; break }
            }
            val v = RemoteViews(c.packageName, R.layout.widget)
            v.setTextViewText(R.id.next, label); v.setTextViewText(R.id.time, time)
            v.setTextViewText(R.id.verse, VERSES[now.get(Calendar.DAY_OF_YEAR) % VERSES.size])
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 1, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            wm.updateAppWidget(ids, v)
        }
    }
}
