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
    private var tts: android.speech.tts.TextToSpeech? = null
    private var sayText: String? = null
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "STOP") { stopAll(); return START_NOT_STICKY }
        running = true
        val title = i?.getStringExtra("title") ?: "Adhan"; val k = i?.getIntExtra("k", -1) ?: -1
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel("adhan_play") == null)
            nm.createNotificationChannel(NotificationChannel("adhan_play", "Adhan en cours", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 3, Intent(this, AdhanService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "adhan_play").setSmallIcon(R.drawable.ic_sakina).setContentTitle(title)
            .setContentText(if (i?.hasExtra("snd") == true) "Rappel" else "Adhan").addAction(Notification.Action.Builder(null, Tx.t(this, "stopS") ?: "🔇 Arrêter le son", stop).build()).setDeleteIntent(stop).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(5, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(5, n)
        sayText = i?.getStringExtra("say")?.take(300)
        // Suivre le mode du téléphone : silencieux = aucun son, vibreur = vibration seule (sauf si « sonner même en silencieux » est activé).
        if (!Store.alarmMode(this)) {
            val am = getSystemService(android.media.AudioManager::class.java)
            when (am?.ringerMode) {
                android.media.AudioManager.RINGER_MODE_SILENT -> { stopAll(); return START_NOT_STICKY }
                android.media.AudioManager.RINGER_MODE_VIBRATE -> {
                    runCatching {
                        val v = if (Build.VERSION.SDK_INT >= 31) getSystemService(android.os.VibratorManager::class.java).defaultVibrator else @Suppress("DEPRECATION") getSystemService(android.os.Vibrator::class.java)
                        v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 400), -1))
                    }
                    stopAll(); return START_NOT_STICKY
                }
                else -> {}
            }
        }
        try {
            val snd = i?.getStringExtra("snd")
            val sndUri: Uri? = snd?.let { resolveSound(this, it) }
            val fp = i?.getStringExtra("file")?.let { java.io.File(it) }?.takeIf { it.canonicalPath.startsWith(filesDir.canonicalPath) && it.exists() }
            val uri: Uri = if (sndUri != null) sndUri else if (fp != null) Uri.fromFile(fp) else (Store.muezzinUri(this) ?: if (k >= 0) Store.adhanUriFor(this, k) else Store.adhanUri(this))?.let { Uri.parse(it) } ?: resolveSound(this, Store.muezzinRaw(this)) ?: resolveSound(this, "adhan_said") ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            mp = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(if ((fp != null || sndUri != null) && !Store.alarmMode(this@AdhanService)) AudioAttributes.USAGE_NOTIFICATION else AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(this@AdhanService, uri); setOnCompletionListener { if (sayText != null) speak() else stopAll() }; prepare(); start()
            }
            android.os.Handler(mainLooper).postDelayed({ if (snd == "takbir") { if (sayText != null) { runCatching { mp?.stop() }; speak() } else stopAll() } else stopAll() }, if (snd == "takbir") (if (Store.muezzinRaw(this) == "adhan_makkah") 8200L else 9500L) else if (snd == "reveil") 12000L else if (sndUri != null) 60000L else 240000L)
        } catch (e: Exception) { if (sayText != null) speak() else stopAll() }
        return START_NOT_STICKY
    }
    /** Annonce vocale en arabe après le son (ex. « حان الآن موعد صلاة العصر »). */
    private fun speak() {
        val t = sayText ?: return stopAll(); sayText = null
        runCatching { mp?.release() }; mp = null
        tts = android.speech.tts.TextToSpeech(this) { st ->
            val e = tts
            if (st != android.speech.tts.TextToSpeech.SUCCESS || e == null) { stopAll(); return@TextToSpeech }
            val r = Voice.apply(this, e, java.util.Locale("ar"))
            if (r < 0) { stopAll(); return@TextToSpeech }
            e.setAudioAttributes(AudioAttributes.Builder().setUsage(if (Store.alarmMode(this)) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            e.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { android.os.Handler(mainLooper).post { stopAll() } }
                @Deprecated("") override fun onError(id: String?) { android.os.Handler(mainLooper).post { stopAll() } }
            })
            e.speak(t, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "rappel")
        }
    }
    private fun stopAll() { running = false; runCatching { mp?.stop(); mp?.release() }; mp = null; runCatching { tts?.shutdown() }; tts = null; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }

    companion object {
        /** 5.9 : vrai pendant qu'un adhan / rappel sonne (pour ne jamais superposer deux sons). */
        @Volatile var running = false
        /** Son d'un rappel : nom interne (doux, cloche…, coran_*, reveil) résolu ici, jamais une adresse venue d'ailleurs. */
        fun resolveSound(c: Context, s: String): Uri? = when {
            s == "takbir" -> Store.muezzinUri(c)?.let { Uri.parse(it) } ?: resolveSound(c, Store.muezzinRaw(c)) ?: resolveSound(c, "adhan_said")
            s == "reveil" -> RingtoneManager.getActualDefaultRingtoneUri(c, RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            s.startsWith("coran_") -> QuranAudio.clipFile(c, s)?.let { Uri.fromFile(it) } ?: resolveSound(c, "doux")
            else -> c.resources.getIdentifier(s, "raw", c.packageName).takeIf { it != 0 }?.let { Uri.parse("android.resource://${c.packageName}/$it") }
        }
        fun startSound(c: Context, title: String, snd: String, say: String? = null) = runCatching { c.startForegroundService(Intent(c, AdhanService::class.java).putExtra("title", title).putExtra("snd", snd).apply { if (say != null) putExtra("say", say) }) }
        fun startFile(c: Context, title: String, path: String) = runCatching { c.startForegroundService(Intent(c, AdhanService::class.java).putExtra("title", title).putExtra("file", path)) }
        fun start(c: Context, title: String, k: Int = -1) = runCatching { c.startForegroundService(Intent(c, AdhanService::class.java).putExtra("title", title).putExtra("k", k)) }
    }
}
