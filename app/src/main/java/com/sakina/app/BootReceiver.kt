package com.sakina.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Après un redémarrage, un changement d'heure ou de fuseau (voyage) : on reprogramme tout. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { Scheduler.scheduleNext(c) }
}
