package com.sakina.app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import java.net.HttpURLConnection
import java.net.URL

/** Mise à jour automatique depuis les « Releases » GitHub du projet (seule source acceptée).
 *  Android vérifie que la nouvelle version est signée avec la même clé avant d'installer. */
object Updater {
    private const val API = "https://api.github.com/repos/syrinehamada8585-collab/sakinati/releases?per_page=10"
    private const val DL = "https://github.com/syrinehamada8585-collab/sakinati/releases/download/"
    fun local(c: Context): Int = runCatching { c.assets.open("build.txt").bufferedReader().readText().trim().toInt() }.getOrDefault(0)
    private fun get(u: String): HttpURLConnection = (URL(u).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 60000; instanceFollowRedirects = true; setRequestProperty("User-Agent", "Sakinati") }
    /** Renvoie (numéro, adresse de l'APK) de la plus récente version, ou null. */
    fun latest(): Pair<Int, String>? = runCatching {
        val a = org.json.JSONArray(get(API).inputStream.bufferedReader().readText()); var best: Pair<Int, String>? = null
        for (i in 0 until a.length()) { val r = a.getJSONObject(i); val m = Regex("^v1\\.(\\d+)$").find(r.optString("tag_name")) ?: continue; val n = m.groupValues[1].toInt()
            val assets = r.optJSONArray("assets") ?: continue
            for (k in 0 until assets.length()) { val x = assets.getJSONObject(k); val u = x.optString("browser_download_url")
                if (x.optString("name") == "Sakinati.apk" && u.startsWith(DL) && (best == null || n > best!!.first)) best = n to u } }
        best
    }.getOrNull()
    fun file(c: Context) = java.io.File(c.cacheDir, "update.apk")
    /** Vérifie, télécharge en arrière-plan et renvoie le numéro téléchargé (0 si rien de nouveau). */
    fun fetch(c: Context): Int {
        val loc = local(c); if (loc <= 0) return 0
        val (n, u) = latest() ?: return 0
        if (n <= loc) return 0
        if (Store.sp(c).getInt("upd_ready", 0) == n && file(c).length() > 1_000_000) return n
        val tmp = java.io.File(c.cacheDir, "update.part")
        get(u).inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
        if (tmp.length() < 1_000_000) return 0
        tmp.renameTo(file(c)); Store.sp(c).edit().putInt("upd_ready", n).apply(); return n
    }
    /** Ouvre la fenêtre d'installation d'Android (un appui sur « Installer »). */
    fun install(c: Context): Boolean = runCatching {
        val f = file(c); if (!f.exists()) return false
        if (Build.VERSION.SDK_INT >= 26 && !c.packageManager.canRequestPackageInstalls()) {
            c.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return false }
        val pi = c.packageManager.packageInstaller
        val p = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(c.packageName) }
        val id = pi.createSession(p)
        pi.openSession(id).use { s -> f.inputStream().use { i -> s.openWrite("sakinati.apk", 0, f.length()).use { o -> i.copyTo(o); s.fsync(o) } }
            s.commit(PendingIntent.getBroadcast(c, 77, Intent(c, InstallReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE).intentSender) }
        true
    }.getOrDefault(false)
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -99) == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION") val confirm = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            runCatching { c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
