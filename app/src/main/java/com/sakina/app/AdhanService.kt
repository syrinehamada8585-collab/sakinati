package com.sakina.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder

/** Joue l'adhan en entier (service au premier plan) ; bouton « Arrêter » dans la notification. */
class AdhanService : Service() {
    private var mp: MediaPlayer? = null
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "STOP") { stopAll(); return START_NOT_STICKY }
        val title = i?.getStringExtra("title") ?: "Adhan"; val k = i?.getIntExtra("k", -1) ?: -1
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel("adhan_play") == null)
            nm.createNotificationChannel(NotificationChannel("adhan_play", "Adhan en cours", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 3, Intent(this, AdhanService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "adhan_play").setSmallIcon(R.drawable.ic_sakina).setContentTitle(title)
            .setContentText("Adhan").addAction(Notification.Action.Builder(null, "Arrêter", stop).build()).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(5, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(5, n)
        try {
            val fp = i?.getStringExtra("file")?.let { java.io.File(it) }?.takeIf { it.canonicalPath.startsWith(filesDir.canonicalPath) && it.exists() }
            val uri: Uri = if (fp != null) Uri.fromFile(fp) else (if (k >= 0) Store.adhanUriFor(this, k) else Store.adhanUri(this))?.let { Uri.parse(it) } ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            mp = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(if (fp != null) AudioAttributes.USAGE_NOTIFICATION else AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(this@AdhanService, uri); setOnCompletionListener { stopAll() }; prepare(); start()
            }
            android.os.Handler(mainLooper).postDelayed({ stopAll() }, 240000)
        } catch (e: Exception) { stopAll() }
        return START_NOT_STICKY
    }
    private fun stopAll() { runCatching { mp?.stop(); mp?.release() }; mp = null; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }

    companion object {
        fun startFile(c: Context, title: String, path: String) = runCatching { c.startForegroundService(Intent(c, AdhanService::class.java).putExtra("title", title).putExtra("file", path)) }
        fun start(c: Context, title: String, k: Int = -1) = runCatching { c.startForegroundService(Intent(c, AdhanService::class.java).putExtra("title", title).putExtra("k", k)) }
    }
}
