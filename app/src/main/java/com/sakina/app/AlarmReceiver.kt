package com.sakina.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.Notification

/** Notifications courtes + adhan sonore. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val kind = i.getStringExtra("kind") ?: return; val idx = i.getIntExtra("idx", 0)
        if (kind == "dua") { showDua(c, idx); Scheduler.scheduleNext(c); return }
        val fr = Store.NAMES_FR[idx]; val ar = Store.NAMES_AR[idx]
        val (title, text, ch) = when (kind) {
            "before" -> Triple("🕌 $fr dans 15 min", ar, "doux")
            "adhan" -> Triple("🕌 $fr · $ar", "C'est l'heure de la prière", "adhan")
            "adhkarM" -> Triple("☀️ Adhkar du matin", "5 minutes pour votre cœur", "doux")
            "adhkarE" -> Triple("🌙 Adhkar du soir", "5 minutes pour votre cœur", "doux")
            else -> Triple("📖 Coran : votre page du jour", "Continuez votre khatma", "doux")
        }
        notify(c, title, text, ch, if (kind == "adhkarM") "#matin" else if (kind == "adhkarE") "#soir" else "")
        if (kind == "adhan" && Store.adhanOn(c)) AdhanService.start(c, title, listOf(0, 2, 3, 4, 5).indexOf(idx))
        Scheduler.scheduleNext(c)
    }

    private val DUAS = arrayOf(
        "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ" to "Seigneur, accorde-nous le bien ici-bas et dans l'au-delà, et protège-nous du Feu. (2:201)",
        "رَبِّ اشْرَحْ لِي صَدْرِي وَيَسِّرْ لِي أَمْرِي" to "Seigneur, ouvre-moi ma poitrine et facilite-moi ma tâche. (20:25-26)",
        "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي" to "Ô Allah, Tu pardonnes et Tu aimes le pardon, alors pardonne-moi. (At-Tirmidhi)",
        "يَا مُقَلِّبَ الْقُلُوبِ ثَبِّتْ قَلْبِي عَلَى دِينِكَ" to "Ô Toi qui retournes les cœurs, affermis mon cœur sur Ta religion. (At-Tirmidhi)",
        "رَبِّ زِدْنِي عِلْمًا" to "Seigneur, accrois mon savoir. (20:114)",
        "حَسْبِيَ اللَّهُ لَا إِلَهَ إِلَّا هُوَ عَلَيْهِ تَوَكَّلْتُ" to "Allah me suffit, nul dieu sauf Lui ; en Lui je place ma confiance. (9:129)",
        "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ" to "Ô Allah, aide-moi à me souvenir de Toi, à Te remercier et à bien T'adorer. (Abu Dawud)",
        "لَا إِلَهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ" to "Nul dieu sauf Toi, gloire à Toi ; j'ai été parmi les injustes. (21:87)",
        "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْهُدَى وَالتُّقَى وَالْعَفَافَ وَالْغِنَى" to "Ô Allah, je Te demande la guidée, la piété, la chasteté et la suffisance. (Muslim)",
        "رَبِّ إِنِّي لِمَا أَنْزَلْتَ إِلَيَّ مِنْ خَيْرٍ فَقِيرٌ" to "Seigneur, j'ai grand besoin du bien que Tu feras descendre vers moi. (28:24)",
        "رَبَّنَا لَا تُزِغْ قُلُوبَنَا بَعْدَ إِذْ هَدَيْتَنَا" to "Seigneur, ne laisse pas dévier nos cœurs après nous avoir guidés. (3:8)",
        "يَا حَيُّ يَا قَيُّومُ بِرَحْمَتِكَ أَسْتَغِيثُ" to "Ô Vivant, ô Subsistant, c'est Ta miséricorde que j'implore. (An-Nasa'i)")

    /** Doua affichée en entier sur l'écran (aussi sur l'écran de verrouillage). */
    private fun showDua(c: Context, idx: Int) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel("dua") == null) {
            val soft = android.net.Uri.parse("android.resource://" + c.packageName + "/" + R.raw.doux)
            val aa = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build()
            nm.createNotificationChannel(NotificationChannel("dua", "Doua du jour", NotificationManager.IMPORTANCE_HIGH).apply { setSound(soft, aa); lockscreenVisibility = Notification.VISIBILITY_PUBLIC })
        }
        val (ar, fr) = DUAS[Math.floorMod(idx, DUAS.size)]
        val open = PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(c, "dua").setSmallIcon(R.drawable.ic_sakina).setContentTitle("🤲 $ar").setContentText(fr)
            .setStyle(Notification.BigTextStyle().bigText("$ar\n\n$fr")).setContentIntent(open).setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC).build()
        runCatching { nm.notify(7000 + Math.floorMod(idx, 1000), n) }
    }

    private fun notify(c: Context, title: String, text: String, ch: String, hash: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel("doux") == null) {
            val soft = android.net.Uri.parse("android.resource://" + c.packageName + "/" + R.raw.doux)
            val aa = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build()
            nm.createNotificationChannel(NotificationChannel("doux", "Rappels (son doux)", NotificationManager.IMPORTANCE_HIGH).apply { setSound(soft, aa); vibrationPattern = longArrayOf(0, 120); enableVibration(true) })
            nm.createNotificationChannel(NotificationChannel("adhan", "Adhan", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) })
            runCatching { nm.deleteNotificationChannel("rappels") }
        }
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).putExtra("hash", hash),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(c, ch).setSmallIcon(R.drawable.ic_sakina).setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PUBLIC).build()
        runCatching { nm.notify((System.currentTimeMillis() % 100000).toInt(), n) }
    }

}
