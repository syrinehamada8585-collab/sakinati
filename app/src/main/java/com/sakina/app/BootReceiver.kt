package com.sakina.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Après un redémarrage, un changement d'heure ou de fuseau (voyage) : on reprogramme tout. */
class BootReceiver : BroadcastReceiver() {
    private val OK = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED, "android.intent.action.LOCKED_BOOT_COMPLETED")
    override fun onReceive(c: Context, i: Intent) { if (i.action in OK) { Scheduler.scheduleNext(c); runCatching { PrayerWidget.updateAll(c) }; AyahWidget.updateAll(c); runCatching { if (Store.on(c, "lockwall", true)) LockWall.apply(c) }; runCatching { LocWatch.start(c) } } }
}
