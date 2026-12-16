package com.sakina.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper

/** Vérifie si on est à la mosquée choisie (moins de 150 m). La position n'est jamais envoyée : calcul sur le téléphone. */
object MosqGps {
    const val RADIUS = 150f
    fun canBackground(c: Context) = c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED &&
        (Build.VERSION.SDK_INT < 29 || c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED)
    fun here(c: Context, cb: (Boolean) -> Unit) {
        val lat = Store.mosqLat(c); val lng = Store.mosqLng(c)
        if (lat == 0.0 || !canBackground(c)) { cb(false); return }
        val lm = c.getSystemService(LocationManager::class.java) ?: run { cb(false); return }
        var done = false
        val h = Handler(Looper.getMainLooper())
        val fin: (Location?) -> Unit = { l -> if (!done) { done = true
            val r = FloatArray(1); val ok = l != null && System.currentTimeMillis() - l.time < 15 * 60000 && run { Location.distanceBetween(l.latitude, l.longitude, lat, lng, r); r[0] <= RADIUS + minOf(l.accuracy, 100f) }
            cb(ok) } }
        h.postDelayed({ fin(null) }, 25000)
        try {
            val prov = if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
            if (Build.VERSION.SDK_INT >= 30) lm.getCurrentLocation(prov, null, c.mainExecutor) { l -> fin(l ?: runCatching { lm.getLastKnownLocation(prov) }.getOrNull()) }
            else @Suppress("DEPRECATION") lm.requestSingleUpdate(prov, { l -> fin(l) }, Looper.getMainLooper())
        } catch (e: SecurityException) { fin(null) } catch (e: Exception) { fin(null) }
    }

    /** 5.9 : position fraîche en arrière-plan (si l'utilisatrice l'a permis « Toujours »), pour que les horaires suivent sans ouvrir l'appli. */
    fun freshPlace(c: Context, done: () -> Unit) {
        if (!canBackground(c) || !Store.sp(c).getBoolean("locAuto", true)) { done(); return }
        val lm = c.getSystemService(LocationManager::class.java) ?: run { done(); return }
        var fin = false; val h = Handler(Looper.getMainLooper())
        val end: (Location?) -> Unit = { l -> if (!fin) { fin = true; Thread { runCatching { if (l != null) Store.refreshLocation(c, l) }; done() }.start() } }
        h.postDelayed({ end(null) }, 20000)
        try {
            val prov = if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) LocationManager.NETWORK_PROVIDER else LocationManager.GPS_PROVIDER
            if (Build.VERSION.SDK_INT >= 30) lm.getCurrentLocation(prov, null, c.mainExecutor) { l -> end(l) }
            else @Suppress("DEPRECATION") lm.requestSingleUpdate(prov, { l -> end(l) }, Looper.getMainLooper())
        } catch (e: Exception) { end(null) }
    }
}
