package com.sakina.app

import android.content.Context
import android.content.Intent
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
    const val PAGE = "https://github.com/syrinehamada8585-collab/sakinati/releases/latest"
    fun file(c: Context) = java.io.File(c.cacheDir, "update.apk")
    /** 5.9.1 : l'appli ne télécharge ni n'installe plus rien elle-même (Play Protect).
     *  Elle regarde seulement s'il existe une version plus récente et le signale. */
    fun fetch(c: Context): Int {
        val loc = local(c); if (loc <= 0) return 0
        val (n, url) = latest() ?: return 0
        if (n <= loc) return 0
        Store.sp(c).edit().putInt("upd_ready", n).putString("upd_url", url).apply(); return n
    }
    /** Anciens fichiers de mise à jour : on les efface. */
    fun cleanup(c: Context) { file(c).delete(); java.io.File(c.cacheDir, "update.part").delete(); val sp = Store.sp(c); if (sp.getInt("upd_ready", 0) <= local(c)) sp.edit().remove("upd_ready").apply() }
    /** Ouvre la page de téléchargement (seulement quand l'utilisatrice touche le bouton). */
    /** 5.9.3 : ouvre directement le fichier Sakinati.apk de la nouvelle version (plus la page générale). */
    fun openPage(c: Context) = runCatching { val u = Store.sp(c).getString("upd_url", null)?.takeIf { it.startsWith(DL) } ?: PAGE
        c.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
}
