package com.sakina.app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager

/**
 * 5.11 : le lieu se met à jour tout seul, appli fermée.
 * Android envoie les nouvelles positions à ce récepteur (au plus toutes les 15 min, après ~1 km),
 * sans GPS permanent : fournisseur « passif » (positions déjà demandées par d'autres applis) + réseau.
 * Si l'on s'est déplacé : ville, horaires, notifications, widgets et fond d'écran sont recalculés.
 * Nécessite « Toujours autoriser » ; la position reste sur le téléphone.
 */
class LocWatch : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        @Suppress("DEPRECATION") val l = i.getParcelableExtra<Location>(LocationManager.KEY_LOCATION_CHANGED) ?: return
        val pr = goAsync()
        Thread { runCatching { apply(c, l) }; runCatching { pr.finish() } }.start()
    }

    companion object {
        private const val MIN_MS = 15 * 60 * 1000L
        private const val MIN_M = 1000f

        fun apply(c: Context, l: Location) {
            val p = Store.sp(c)
            if (!p.getBoolean("locAuto", true)) return
            val r = FloatArray(1)
            Location.distanceBetween(p.getFloat("lat", 0f).toDouble(), p.getFloat("lng", 0f).toDouble(), l.latitude, l.longitude, r)
            if (p.contains("lat") && r[0] < 800f) return            // pas bougé : rien à refaire
            Store.refreshLocation(c, l)
            p.edit().putLong("locAt", System.currentTimeMillis()).apply()
            runCatching { Scheduler.scheduleNext(c) }
            runCatching { PrayerWidget.updateAll(c) }
            runCatching { AyahWidget.updateAll(c) }
            runCatching { if (Store.on(c, "lockwall", true)) LockWall.apply(c) }
        }

        private fun pi(c: Context) = PendingIntent.getBroadcast(c, 7701, Intent(c, LocWatch::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)

        /** À appeler au démarrage de l'appli, au redémarrage du téléphone et après l'autorisation. */
        fun start(c: Context) {
            val lm = c.getSystemService(LocationManager::class.java) ?: return
            if (!MosqGps.canBackground(c) || !Store.sp(c).getBoolean("locAuto", true)) { stop(c); return }
            try {
                val pi = pi(c)
                lm.removeUpdates(pi)
                runCatching { lm.requestLocationUpdates(LocationManager.PASSIVE_PROVIDER, MIN_MS, MIN_M, pi) }
                if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
                    runCatching { lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, MIN_MS, MIN_M, pi) }
            } catch (_: SecurityException) { }
        }

        fun stop(c: Context) { runCatching { c.getSystemService(LocationManager::class.java)?.removeUpdates(pi(c)) } }
    }
}
