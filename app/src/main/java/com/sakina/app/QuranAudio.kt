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
    var speed = 1f
    private var token = 0

    private fun name(s: Int, a: Int) = "%03d%03d.mp3".format(s, a)
    private val RECS = setOf("Alafasy_128kbps", "Abdul_Basit_Murattal_192kbps", "Abdul_Basit_Mujawwad_128kbps", "Husary_128kbps", "Husary_128kbps_Mujawwad", "Husary_Muallim_128kbps", "Minshawy_Murattal_128kbps", "Minshawy_Mujawwad_192kbps", "Maher_AlMuaiqly_64kbps", "Abdurrahmaan_As-Sudais_192kbps", "Saood_ash-Shuraym_128kbps", "Ghamadi_40kbps", "Abdullah_Basfar_192kbps", "Hudhaify_128kbps", "Muhammad_Ayyoub_128kbps", "Yasser_Ad-Dussary_128kbps", "Nasser_Alqatami_128kbps", "Abu_Bakr_Ash-Shaatree_128kbps", "Hani_Rifai_192kbps", "Muhammad_Jibreel_128kbps", "Fares_Abbad_64kbps", "Ahmed_ibn_Ali_al-Ajamy_128kbps_ketaballah.net")
    /** Sons de notification en récitation (Alafasy) : nom → sourate, verset. */
    val CLIPS = mapOf("coran_ala" to (13 to 28), "coran_sakina" to (48 to 4), "coran_basmala" to (1 to 1), "coran_ikhlas" to (112 to 1), "coran_salat" to (20 to 14), "coran_dua" to (2 to 186), "coran_dhikr" to (33 to 41), "coran_tartil" to (73 to 4))
    fun clipFile(c: Context, name: String): File? = CLIPS[name]?.let { (s, a) -> file(c, Store.clipRec(c), s, a).takeIf { it.exists() && it.length() > 1000 } }
    fun prefetchClips(c: Context) = io.execute { val r = Store.clipRec(c); for ((s, a) in CLIPS.values) download(c, r, s, a) }
    private fun safe(rec: String) = if (rec in RECS) rec else "Alafasy_128kbps"
    /** Récitations de Quran.com avec temps exacts de chaque mot : même fichier audio que les temps, pour un suivi mot à mot exact. */
    private val EXACT = mapOf("Alafasy_128kbps" to "https://verses.quran.com/Alafasy/mp3/", "Abdul_Basit_Murattal_192kbps" to "https://verses.quran.com/AbdulBaset/Murattal/mp3/",
        "Abdul_Basit_Mujawwad_128kbps" to "https://verses.quran.com/AbdulBaset/Mujawwad/mp3/", "Abdurrahmaan_As-Sudais_192kbps" to "https://verses.quran.com/Sudais/mp3/",
        "Abu_Bakr_Ash-Shaatree_128kbps" to "https://verses.quran.com/Shatri/mp3/", "Hani_Rifai_192kbps" to "https://verses.quran.com/Rifai/mp3/",
        "Husary_128kbps" to "https://mirrors.quranicaudio.com/everyayah/Husary_64kbps/", "Husary_Muallim_128kbps" to "https://mirrors.quranicaudio.com/everyayah/Husary_Muallim_128kbps/",
        "Minshawy_Mujawwad_192kbps" to "https://verses.quran.com/Minshawi/Mujawwad/mp3/", "Minshawy_Murattal_128kbps" to "https://verses.quran.com/Minshawi/Murattal/mp3/",
        "Saood_ash-Shuraym_128kbps" to "https://verses.quran.com/Shuraym/mp3/")
    fun hasExact(rec: String) = rec in EXACT
    var exact = true
    private fun file(c: Context, rec: String, s: Int, a: Int) = File(File(c.filesDir, "audio/" + (if (exact && rec in EXACT) "qc_" else "") + safe(rec)).apply { mkdirs() }, name(s, a))

    fun cached(c: Context, rec: String, s: Int, a: Int) = file(c, rec, s, a).let { it.exists() && it.length() > 1000 }

    private fun download(c: Context, rec: String, s: Int, a: Int): File? {
        val f = file(c, rec, s, a)
        if (f.exists() && f.length() > 1000) return f
        return try {
            val base = if (exact) EXACT[rec] else null
            val con = URL((base ?: "https://everyayah.com/data/${safe(rec)}/") + name(s, a)).openConnection() as HttpURLConnection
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
                        setDataSource(f.path); setOnCompletionListener { if (my == token) cb(true) }; prepare(); runCatching { if (speed != 1f) playbackParams = playbackParams.setSpeed(speed) }; start()
                    }
                    // Télécharge les versets suivants à l'avance.
                    io.execute { for (k in 1..3) download(c, rec, s, a + k) }
                } catch (e: Exception) { f.delete(); cb(false) }
            }
        }
    }

    /** Position de lecture du verset en cours (ms) et sa durée, pour surligner le mot récité. */
    fun pos(): String = runCatching { val m = mp ?: return ""; if (!m.isPlaying) "" else "${m.currentPosition},${m.duration}" }.getOrDefault("")
    fun stop() { token++; stopPlayer() }
    private fun stopPlayer() { runCatching { mp?.stop(); mp?.release() }; mp = null }

    /** Télécharge toute une sourate pour l'écoute hors ligne. */
    fun downloadSurah(c: Context, rec: String, s: Int, n: Int, progress: (Int) -> Unit) {
        if (s !in 1..114) return
        io.execute { for (a in 1..n.coerceIn(1, 286)) { download(c, rec, s, a); main.post { progress(a) } } }
    }

    /** Récitateurs ajoutés (mp3quran.net, sourates entières) : fichier gardé sur le téléphone pour l'écoute sans Internet. */
    private val FULL_OK = Regex("^https://[a-z0-9.]*mp3quran\\.net/[A-Za-z0-9_./-]{1,120}/$")
    private fun fullFile(c: Context, url: String, s: Int) = File(File(c.filesDir, "full/" + Integer.toHexString(url.hashCode())).apply { mkdirs() }, "%03d.mp3".format(s))
    fun hasFull(c: Context, url: String, s: Int) = FULL_OK.matches(url) && fullFile(c, url, s).let { it.exists() && it.length() > 10000 }
    fun downloadFull(c: Context, url: String, s: Int, progress: (Int) -> Unit) {
        if (!FULL_OK.matches(url) || s !in 1..114) return
        io.execute {
            val f = fullFile(c, url, s); if (f.exists() && f.length() > 10000) { main.post { progress(100) }; return@execute }
            try {
                val con = URL(url + "%03d.mp3".format(s)).openConnection() as HttpURLConnection
                con.connectTimeout = 15000; con.readTimeout = 60000
                val total = con.contentLength.toLong(); val tmp = File(f.path + ".part"); var done = 0L; var last = -1
                con.inputStream.use { inp -> tmp.outputStream().use { out -> val buf = ByteArray(32768); while (true) { val n = inp.read(buf); if (n < 0) break; out.write(buf, 0, n); done += n
                    if (total > 0) { val pc = (done * 99 / total).toInt(); if (pc != last) { last = pc; main.post { progress(pc) } } } } } }
                tmp.renameTo(f); main.post { progress(100) }
            } catch (e: Exception) { main.post { progress(-1) } }
        }
    }
    /** Joue une sourate entière : le fichier local s'il existe, sinon en ligne. */
    fun playFull(c: Context, url: String, s: Int, cb: (Boolean) -> Unit) {
        if (!FULL_OK.matches(url) || s !in 1..114) { cb(false); return }
        val my = ++token; stopPlayer()
        val f = fullFile(c, url, s); val src = if (f.exists() && f.length() > 10000) f.path else url + "%03d.mp3".format(s)
        try {
            mp = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                setDataSource(src); setOnCompletionListener { if (my == token) cb(true) }; setOnErrorListener { _, _, _ -> if (my == token) cb(false); true }
                setOnPreparedListener { runCatching { if (speed != 1f) playbackParams = playbackParams.setSpeed(speed) }; it.start() }; prepareAsync()
            }
        } catch (e: Exception) { cb(false) }
    }
}
