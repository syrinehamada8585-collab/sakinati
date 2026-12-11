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
            val ids = wm.getAppWidgetIds(ComponentName(c, PrayerWidget::class.java))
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
            val mq = Store.iqName(c); v.setTextViewText(R.id.place, if (mq.isNotEmpty()) "🕌 $mq" else "📍 ${Store.placeName(c, pl.city)}")
            val hij = runCatching {
                val loc = android.icu.util.ULocale(Tx.lang(c) + "@calendar=islamic-umalqura")
                android.icu.text.SimpleDateFormat("d MMMM y", loc).format(java.util.Date())
            }.getOrDefault("")
            v.setTextViewText(R.id.hijri, "🌙 $hij")
            v.setTextViewText(R.id.sun, "☀️ ${Tx.prayer(c, 1)} ${PrayerTimes.hm(t[1])}")
            val tn = PrayerTimes.compute(day.clone().let { (it as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) } }, pl.lat, pl.lng, m, Store.asr(c))
            run { val cur = if (nx == 0) 4 else nx - 1; val ce = when (cur) { 0 -> t[1]; 1 -> t[3]; 2 -> t[4]; 3 -> t[5]; else -> ((t[4] + tn[0] + 24) / 2) }
                val inside = nx > 0 && (cur != 0 || PrayerTimes.toMillis(day, t[1]) > now.timeInMillis)
                v.setTextViewText(R.id.endc, if (inside) "⏳ " + (Tx.t(c, "endsAt") ?: "%p se termine à %t").replace("%p", name(cur)).replace("%t", PrayerTimes.hm(ce)) else "⏳ " + (Tx.t(c, "endsAt") ?: "%p se termine à %t").replace("%p", name(4)).replace("%t", PrayerTimes.hm(((t[4] + tn[0] + 24) / 2)))) }
            // Ligne « à faire maintenant » : selon la prière en cours, le genre, le jour (sinon la doua du jour)
            val act = runCatching {
                val cur = if (nx == 0) -1 else nx - 1
                val ce = when (cur) { 0 -> t[1]; 1 -> t[3]; 2 -> t[4]; 3 -> t[5]; 4 -> (t[4] + tn[0] + 24) / 2; else -> 0.0 }
                val left = if (cur >= 0) ((PrayerTimes.toMillis(day, ce) - now.timeInMillis) / 60000).toInt() else -1
                val fem = Store.gender(c) == "f"; val friday = now.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
                val hNow = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0
                when {
                    fem && Store.on(c, "haid", false) -> (Tx.t(c, "wDhikr") ?: "📿 Moment de dhikr : Subḥāna-llāhi wa biḥamdih") to "البخاري 6406"
                    friday && hNow < t[2] && day.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) -> if (fem) ((Tx.t(c, "wJumF") ?: "🌹 Vendredi : sourate Al-Kahf") to "الحاكم 3392") else ((Tx.t(c, "wJumM") ?: "🕌 Jumuʿa : ghusl et va tôt à la mosquée") to "البخاري 877")
                    cur >= 0 && left in 0..20 && !Store.prayedNow(c, cur) -> (Tx.t(c, "wEnd") ?: "⏳ Plus que %n min pour %p").replace("%n", left.toString()).replace("%p", name(cur)) to "مسلم 612"
                    cur >= 0 && left > 0 && !Store.prayedNow(c, cur) -> (Tx.t(c, "wNot") ?: "✅ %p n'est pas encore notée : touche pour noter").replace("%p", name(cur)) to "البخاري 527"
                    else -> null
                }
            }.getOrNull() ?: LockWall.today()
            v.setTextViewText(R.id.dua, act.first); v.setTextViewText(R.id.duaS, "📚 ${act.second}")
            for (k in 0..4) {
                v.setTextViewText(NM[k], name(k)); v.setTextViewText(TM[k], PrayerTimes.hm(t[P5[k]]))
                val q = if (mq.isNotEmpty()) Store.iqMin(c, k) else 0
                val endH = when (k) { 0 -> t[1]; 1 -> t[3]; 2 -> t[4]; 3 -> t[5]; else -> ((t[4] + tn[0] + 24) / 2).let { if (it >= 24) it - 24 else it } }
                v.setTextViewText(IQ[k], (if (q > 0) "+$q\n" else "") + "⏳" + PrayerTimes.hm(endH))
                v.setInt(COL[k], "setBackgroundResource", if (k == nx) R.drawable.widget_now else 0)
            }
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 1, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            if (ids.isNotEmpty()) wm.updateAppWidget(ids, v)
            val curNot = run { val cu = if (nx == 0) -1 else nx - 1; if (cu >= 0 && !Store.prayedNow(c, cu)) cu else -1 }
            runCatching { ongoing(c, name(nx), target, curNot, if (curNot >= 0) name(curNot) else "", if (mq.isNotEmpty()) "🕌 $mq" else "📍 ${Store.placeName(c, pl.city)}", hij, "${Tx.prayer(c, 1)} ${PrayerTimes.hm(t[1])}",
                (0..4).joinToString("   ") { k -> (if (k == nx) "▶ " else "") + name(k) + " " + PrayerTimes.hm(t[P5[k]]) + (if (mq.isNotEmpty() && Store.iqMin(c, k) > 0) " (+${Store.iqMin(c, k)})" else "") }) }
        }

        /** Notification permanente et silencieuse : prochaine prière avec compte à rebours, et toute la journée. */
        private fun ongoing(c: Context, next: String, target: Long, curNot: Int, curName: String, place: String, hij: String, sun: String, line: String) {
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            if (!Store.on(c, "ongoing", true)) { nm.cancel(4242); return }
            runCatching { nm.deleteNotificationChannel("ongoing") }; if (nm.getNotificationChannel("ongoing2") == null) nm.createNotificationChannel(android.app.NotificationChannel("ongoing2", Tx.t(c, "ongCh") ?: "Horaires du jour", android.app.NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null); enableVibration(false); setShowBadge(false); lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC })
            val title = "⏳ " + (Tx.t(c, "nextIn") ?: "%p dans").replace("%p", next)
            val n = android.app.Notification.Builder(c, "ongoing2").setSmallIcon(R.drawable.ic_sakina).setContentTitle(title)
                .setContentText("🕌 $next " + java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(java.util.Date(target)) + "  ·  📍 $place")
                .setWhen(target).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true).setOngoing(true).setOnlyAlertOnce(true)
                .setColor(0xFF0E4A37.toInt()).setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
                .setContentIntent(PendingIntent.getActivity(c, 3, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
                .apply { if (curNot >= 0) addAction(android.app.Notification.Action.Builder(null, "✅ " + (Tx.t(c, "prayedP") ?: "J'ai prié %p").replace("%p", curName), PendingIntent.getBroadcast(c, 9700 + curNot, Intent(c, AlarmReceiver::class.java).setAction("PRAYED").putExtra("j", curNot).putExtra("id", -1), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)).build()) }.build()
            nm.notify(4242, n)
        }
    }
}
