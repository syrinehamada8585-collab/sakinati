package com.sakina.app

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** Récitation verset par verset (EveryAyah). Chaque verset écouté est gardé sur le téléphone : ensuite, plus besoin d'Internet. */
object QuranAudio {
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var mp: MediaPlayer? = null
    private var token = 0

    private fun name(s: Int, a: Int) = "%03d%03d.mp3".format(s, a)
    private val RECS = setOf("Alafasy_128kbps", "Abdul_Basit_Murattal_192kbps", "Husary_128kbps", "Minshawy_Murattal_128kbps", "Maher_AlMuaiqly_64kbps")
    /** Sons de notification en récitation (Alafasy) : nom → sourate, verset. */
    val CLIPS = mapOf("coran_ala" to (13 to 28), "coran_sakina" to (48 to 4), "coran_basmala" to (1 to 1), "coran_ikhlas" to (112 to 1))
    fun clipFile(c: Context, name: String): File? = CLIPS[name]?.let { (s, a) -> file(c, "Alafasy_128kbps", s, a).takeIf { it.exists() && it.length() > 1000 } }
    fun prefetchClips(c: Context) = io.execute { for ((s, a) in CLIPS.values) download(c, "Alafasy_128kbps", s, a) }
    private fun safe(rec: String) = if (rec in RECS) rec else "Alafasy_128kbps"
    private fun file(c: Context, rec: String, s: Int, a: Int) = File(File(c.filesDir, "audio/${safe(rec)}").apply { mkdirs() }, name(s, a))

    fun cached(c: Context, rec: String, s: Int, a: Int) = file(c, rec, s, a).let { it.exists() && it.length() > 1000 }

    private fun download(c: Context, rec: String, s: Int, a: Int): File? {
        val f = file(c, rec, s, a)
        if (f.exists() && f.length() > 1000) return f
        return try {
            val con = URL("https://everyayah.com/data/${safe(rec)}/${name(s, a)}").openConnection() as HttpURLConnection
            con.connectTimeout = 15000; con.readTimeout = 30000
            val tmp = File(f.path + ".part")
            con.inputStream.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
            tmp.renameTo(f); f
        } catch (e: Exception) { null }
    }

    /** Joue un verset ; cb(true) à la fin, cb(false) si impossible (pas d'Internet et pas encore téléchargé). */
    fun play(c: Context, rec: String, s: Int, a: Int, cb: (Boolean) -> Unit) {
        if (s !in 1..114 || a < 1 || a > 286) { cb(false); return }
        val my = ++token; stopPlayer()
        io.execute {
            val f = download(c, rec, s, a)
            main.post {
                if (my != token) return@post
                if (f == null) { cb(false); return@post }
                try {
                    mp = MediaPlayer().apply {
                        setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        setDataSource(f.path); setOnCompletionListener { if (my == token) cb(true) }; prepare(); start()
                    }
                    // Télécharge les versets suivants à l'avance.
                    io.execute { for (k in 1..3) download(c, rec, s, a + k) }
                } catch (e: Exception) { f.delete(); cb(false) }
            }
        }
    }

    fun stop() { token++; stopPlayer() }
    private fun stopPlayer() { runCatching { mp?.stop(); mp?.release() }; mp = null }

    /** Télécharge toute une sourate pour l'écoute hors ligne. */
    fun downloadSurah(c: Context, rec: String, s: Int, n: Int, progress: (Int) -> Unit) {
        if (s !in 1..114) return
        io.execute { for (a in 1..n.coerceIn(1, 286)) { download(c, rec, s, a); main.post { progress(a) } } }
    }
}
