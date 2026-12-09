package com.sakina.app

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient

/** Affiche Sakina (le même contenu que l'application web, hors ligne) et met en place l'adhan et les rappels. */
class MainActivity : Activity() {
    private lateinit var web: WebView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        web = WebView(this)
        web.settings.javaScriptEnabled = true; web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true
        @Suppress("DEPRECATION") run { web.settings.allowFileAccessFromFileURLs = true }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, u: String): Boolean {
                if (u.startsWith("http")) { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))); return true }
                return false
            }
        }
        web.addJavascriptInterface(Bridge(), "SakinaAndroid")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html" + (intent.getStringExtra("hash") ?: ""))
        askPermissions()
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); i.getStringExtra("hash")?.takeIf { it.isNotEmpty() }?.let { web.loadUrl("file:///android_asset/index.html$it") } }
    override fun onResume() { super.onResume(); Scheduler.scheduleNext(this) }
    override fun onDestroy() { QuranAudio.stop(); super.onDestroy() }
    @Deprecated("") override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }

    private fun askPermissions() {
        val need = mutableListOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) need += Manifest.permission.POST_NOTIFICATIONS
        val missing = need.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 1)
        if (Build.VERSION.SDK_INT >= 31) {
            val am = getSystemService(AlarmManager::class.java)
            if (!am.canScheduleExactAlarms()) runCatching { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))) }
        }
    }
    override fun onRequestPermissionsResult(r: Int, p: Array<out String>, g: IntArray) { Scheduler.scheduleNext(this) }

    /** Choisir le son de l'adhan (un fichier adhan téléchargé ou une sonnerie du téléphone). */
    @Deprecated("") override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        if (req >= 7 && res == RESULT_OK) {
            val u: Uri? = data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (req == 7) Store.setAdhanUri(this, u?.toString()) else Store.setAdhanUriFor(this, req - 10, u?.toString())
        }
    }

    inner class Bridge {
        @JavascriptInterface fun chooseAdhan() = runOnUiThread {
            startActivityForResult(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Son de l'adhan"), 7)
        }
        @JavascriptInterface fun chooseAdhanFor(k: Int) = runOnUiThread {
            startActivityForResult(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Adhan"), 10 + k)
        }
        @JavascriptInterface fun setAdhan(on: Boolean) = Store.setAdhan(this@MainActivity, on)
        @JavascriptInterface fun isAndroid() = true
        @JavascriptInterface fun playAyah(rec: String, s: Int, a: Int) = runOnUiThread {
            QuranAudio.play(this@MainActivity, rec, s, a) { ok -> web.evaluateJavascript("window.onAyahEnd&&window.onAyahEnd($ok)", null) }
        }
        @JavascriptInterface fun stopAudio() = runOnUiThread { QuranAudio.stop() }
        @JavascriptInterface fun downloadSurah(rec: String, s: Int, n: Int) = runOnUiThread {
            QuranAudio.downloadSurah(this@MainActivity, rec, s, n) { k -> web.evaluateJavascript("window.onDlProgress&&window.onDlProgress($s,$k,$n)", null) }
        }
        @JavascriptInterface fun place(): String {
            val p = Store.refreshLocation(this@MainActivity)
            return org.json.JSONObject().put("lat", p.lat).put("lng", p.lng).put("cc", p.country ?: "").put("city", p.city).toString()
        }
    }
}
