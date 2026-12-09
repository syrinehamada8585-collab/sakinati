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
        val fr = Store.NAMES_FR[idx]; val ar = Store.NAMES_AR[idx]
        val (title, text, ch) = when (kind) {
            "before" -> Triple("🕌 $fr dans 15 min", ar, "rappels")
            "adhan" -> Triple("🕌 $fr · $ar", "C'est l'heure de la prière", "adhan")
            "adhkarM" -> Triple("☀️ Adhkar du matin", "5 minutes pour votre cœur", "rappels")
            "adhkarE" -> Triple("🌙 Adhkar du soir", "5 minutes pour votre cœur", "rappels")
            else -> Triple("📖 Coran : votre page du jour", "Continuez votre khatma", "rappels")
        }
        notify(c, title, text, ch, if (kind == "adhkarM") "#matin" else if (kind == "adhkarE") "#soir" else "")
        if (kind == "adhan" && Store.adhanOn(c)) AdhanService.start(c, title)
        Scheduler.scheduleNext(c)
    }

    private fun notify(c: Context, title: String, text: String, ch: String, hash: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel("rappels") == null) {
            nm.createNotificationChannel(NotificationChannel("rappels", "Rappels", NotificationManager.IMPORTANCE_HIGH))
            nm.createNotificationChannel(NotificationChannel("adhan", "Adhan", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) })
        }
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).putExtra("hash", hash),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(c, ch).setSmallIcon(R.drawable.ic_sakina).setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PUBLIC).build()
        runCatching { nm.notify((System.currentTimeMillis() % 100000).toInt(), n) }
    }

}
