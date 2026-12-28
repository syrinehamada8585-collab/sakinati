package com.sakina.app

import android.Manifest
import android.app.PendingIntent
import android.app.Activity
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.content.ContentValues
import android.provider.MediaStore
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient

/** Affiche Sakina (le même contenu que l'application web, hors ligne) et met en place l'adhan et les rappels. */
class MainActivity : Activity() {
    private lateinit var web: WebView
    private var fileCb: ValueCallback<Array<Uri>>? = null
    private var tts: android.speech.tts.TextToSpeech? = null; private var ttsOk = false
    private fun speakNow(t: String) {
        val e = tts ?: return
        if (e.isSpeaking) { e.stop(); return }
        val r = Voice.apply(this, e, java.util.Locale("ar"))
        if (r == android.speech.tts.TextToSpeech.LANG_MISSING_DATA || r == android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED) {
            android.widget.Toast.makeText(this, "Installe la voix arabe (Synthèse vocale Google)", android.widget.Toast.LENGTH_LONG).show()
            runCatching { startActivity(Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }; return
        }
        e.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() { override fun onStart(id: String?) {}
            override fun onDone(id: String?) { runOnUiThread { web.evaluateJavascript("window.onTtsDone&&onTtsDone()", null) } }
            @Deprecated("") override fun onError(id: String?) {} })
        e.speak(t.take(3900), android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "dua")
    }

    override fun onCreate(b: Bundle?) {
        runCatching { LocWatch.start(this) }
        runCatching { Store.migrate45(this); Store.migrate459(this); Store.migrate475(this); Store.migrate486(this); Store.migrate492(this) }
        super.onCreate(b)
        web = WebView(this)
        web.settings.javaScriptEnabled = true; web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true
        @Suppress("DEPRECATION") run { web.settings.allowFileAccessFromFileURLs = true }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, u: String): Boolean {
                // 5.9.13 sécurité : seule la page interne reste dans l'appli (le pont SakinaAndroid n'est jamais exposé à une autre page)
                if (u.startsWith("file:///android_asset/")) return false
                if (u.startsWith("https://") || u.startsWith("http://")) runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
                return true
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                fileCb?.onReceiveValue(null); fileCb = cb
                val i = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                return try { startActivityForResult(Intent.createChooser(i, "Sakinati"), 5); true } catch (e: Exception) { fileCb = null; false }
            }
        }
        web.addJavascriptInterface(Bridge(), "SakinaAndroid")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html" + safeHash(intent.getStringExtra("hash")))
        askPermissions()
    }

    /** 5.9.13 sécurité : n'accepte qu'un « #lien » simple venant d'une notification/widget */
    private fun safeHash(h: String?): String = h?.takeIf { Regex("^#[A-Za-z0-9_:.-]{1,40}$").matches(it) } ?: ""
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); safeHash(i.getStringExtra("hash")).takeIf { it.isNotEmpty() }?.let { web.loadUrl("file:///android_asset/index.html$it") } }
    override fun onPause() { super.onPause(); stopPreview(); // 5.9.13 : on quitte l'appli → plus aucun son de l'appli (l'adhan programmé, lui, continue)
        runCatching { tts?.stop() }; runCatching { QuranAudio.stop() }; runCatching { web.evaluateJavascript("window.hushWeb&&hushWeb();try{hushAllSound()}catch(e){}", null) } }
    override fun onResume() { super.onResume(); Scheduler.scheduleNext(this); freshLocation(); QuranAudio.prefetchClips(this)
        runCatching { PrayerWidget.updateAll(this) }; AyahWidget.updateAll(this); runCatching { if (Store.on(this, "lockwall", true)) LockWall.apply(this) }
        checkUpdate(false) }
    private fun checkUpdate(force: Boolean) {
        runCatching { Updater.cleanup(this) }
        val sp = Store.sp(this); if (!force && System.currentTimeMillis() - sp.getLong("upd_t", 0) < 3 * 3600000L) { val r = sp.getInt("upd_ready", 0); if (r > Updater.local(this)) runCatching { web.evaluateJavascript("window.onUpdate&&onUpdate($r)", null) }; return }
        sp.edit().putLong("upd_t", System.currentTimeMillis()).apply()
        Thread { val n = runCatching { Updater.fetch(this) }.getOrDefault(0); runOnUiThread { runCatching { web.evaluateJavascript("window.onUpdate&&onUpdate($n)", null) }; if (n > 0 && force) Updater.openPage(this) } }.start()
    }

    /** À chaque ouverture : position GPS fraîche, puis l'application recalcule tout (horaires, qibla, méthode du pays). */
    @android.annotation.SuppressLint("MissingPermission")
    private fun freshLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val lm = getSystemService(android.location.LocationManager::class.java) ?: return
        val send: (android.location.Location?) -> Unit = { fix ->
            // Sans fix : dernière position connue ; sans rien : dernière position enregistrée. L'application ne s'arrête jamais.
            val loc = fix ?: Store.lastKnown(this)
            Thread {
                val p = Store.refreshLocation(this, loc)
                val js = org.json.JSONObject().put("lat", loc?.latitude ?: p.lat).put("lng", loc?.longitude ?: p.lng).put("cc", if (Store.lastGeoOk) (p.country ?: "") else "").put("city", if (Store.lastGeoOk) p.city else "").put("geo", Store.lastGeoOk).put("fresh", fix != null).toString()
                runOnUiThread { web.evaluateJavascript("window.onPlace&&window.onPlace($js)", null); Scheduler.scheduleNext(this) }
            }.start()
        }
        val provider = listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER, android.location.LocationManager.FUSED_PROVIDER)
            .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        if (provider == null) {
            // Localisation désactivée : on garde la dernière position et on propose de l'activer (une fois par jour).
            send(null)
            val sp = getSharedPreferences("sakina", MODE_PRIVATE); val today = java.time.LocalDate.now().toString()
            if (sp.getString("askloc", "") != today) { sp.edit().putString("askloc", today).apply()
                runCatching { android.app.AlertDialog.Builder(this).setMessage(Tx.t(this, "locOff") ?: "📍 Active la localisation pour des horaires exacts là où tu es. En attendant, Sakinati utilise ta dernière position.")
                    .setPositiveButton("OK") { _, _ -> runCatching { startActivity(Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } }.setNegativeButton("✕", null).show() } }
            return
        }
        var got = false
        val once: (android.location.Location?) -> Unit = { if (!got) { got = true; send(it) } }
        runCatching {
            if (Build.VERSION.SDK_INT >= 30) lm.getCurrentLocation(provider, null, mainExecutor) { once(it) }
            else @Suppress("DEPRECATION") lm.requestSingleUpdate(provider, { once(it) }, mainLooper)
        }.onFailure { once(null) }
        // Si aucun fix en 20 s (intérieur, sans réseau), on utilise la dernière position connue.
        web.postDelayed({ once(null) }, 20000)
    }
    private var prevMp: android.media.MediaPlayer? = null
    private var prevName: String? = null
    /** 5.9 : un seul son à la fois. Avant chaque lecture : on coupe l'adhan en cours et les sons de la page web. */
    private fun hushOthers() {
        if (AdhanService.running) runCatching { startService(Intent(this, AdhanService::class.java).setAction("STOP")) }
        runCatching { web.evaluateJavascript("window.hushWeb&&hushWeb()", null) }
    }
    private fun stopPreview() {
        val wasAlarm = prevName == "reveil" || prevName == "takbir"
        runCatching { prevMp?.stop() }; runCatching { prevMp?.release() }; prevMp = null; prevName = null
        if (wasAlarm) runCatching { startService(Intent(this, AdhanService::class.java).setAction("STOP")) }
    }
    private fun pdfFile(n: String): java.io.File? { val d = java.io.File(filesDir, "pdf"); val f = java.io.File(d, n); return f.takeIf { it.canonicalPath.startsWith(d.canonicalPath + java.io.File.separator) && it.exists() } }
    override fun onDestroy() { stopPreview(); QuranAudio.stop(); runCatching { tts?.shutdown() }; super.onDestroy() }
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
    override fun onRequestPermissionsResult(r: Int, p: Array<out String>, g: IntArray) { Scheduler.scheduleNext(this)
        if (r == 51 && g.isNotEmpty() && g[0] == PackageManager.PERMISSION_GRANTED && Build.VERSION.SDK_INT >= 29) requestPermissions(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), 52)
        if (r == 51 || r == 52) { web.evaluateJavascript("window.onMqGps&&onMqGps();window.onBgLoc&&onBgLoc()", null); freshLocation(); runCatching { LocWatch.start(this) } }
        if (r == 53) Thread { val ok = CalSync.sync(this); runOnUiThread { web.evaluateJavascript("window.onCalSync&&onCalSync($ok)", null) } }.start() }

    /** Choisir le son de l'adhan (un fichier adhan téléchargé ou une sonnerie du téléphone). */
    @Deprecated("") override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        if (req == 61) { val t = if (res == RESULT_OK) data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() else null
            web.evaluateJavascript("window.onVoice&&onVoice(" + org.json.JSONObject.quote(t ?: "") + ")", null); return }
        if (req == 5) { val u = data?.data; fileCb?.onReceiveValue(if (res == RESULT_OK && u != null) arrayOf(u) else null); fileCb = null; return }
        if (req == 40) {
            val u = data?.data
            if (res == RESULT_OK && u != null) Thread {
                runCatching {
                    var name = "livre.pdf"
                    contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) name = c.getString(0) ?: name }
                    name = name.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").take(80).let { if (it.lowercase().endsWith(".pdf")) it else "$it.pdf" }
                    val d = java.io.File(filesDir, "pdf").apply { mkdirs() }
                    contentResolver.openInputStream(u)?.use { i -> java.io.File(d, name).outputStream().use { o -> i.copyTo(o) } }
                    runOnUiThread { web.evaluateJavascript("window.onPdfAdded&&onPdfAdded(" + org.json.JSONObject.quote(name) + ")", null) }
                }
            }.start()
            return
        }
        if (req == 43) {
            val u = data?.data
            if (res == RESULT_OK && u != null) Thread {
                val ok = runCatching { contentResolver.openInputStream(u)?.use { i -> LockWall.savePhoto(this, i) } ?: false }.getOrDefault(false)
                Store.setOn(this, "lockwall", true); val ap = LockWall.apply(this); Scheduler.scheduleNext(this)
                runOnUiThread { web.evaluateJavascript("window.onLockPhoto&&onLockPhoto(${ok && ap})", null) }
            }.start()
            return
        }
        if (req == 42) {
            val u = data?.data
            if (res == RESULT_OK && u != null) {
                runCatching { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                Store.setMuezzinFile(this, u.toString())
                web.evaluateJavascript("window.onMuezzin&&onMuezzin()", null)
            }
            return
        }
        if (req in 30..34) {
            val u = data?.data
            if (res == RESULT_OK && u != null) {
                runCatching { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                Store.setAdhanUriFor(this, req - 30, u.toString())
                android.widget.Toast.makeText(this, "Adhan enregistré ✓", android.widget.Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (req >= 7 && res == RESULT_OK) {
            val u: Uri? = data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (req == 7) Store.setAdhanUri(this, u?.toString()) else Store.setAdhanUriFor(this, req - 10, u?.toString())
        }
    }

    inner class Bridge {
        /** Lecture à voix haute d'une doua (voix arabe du téléphone). */
        /** Fêtes et occasions des 60 prochains jours : [{t, title, body}] (validé ici). */
        @JavascriptInterface fun setOccasions(j: String) {
            if (j.length > 20000) return
            val out = org.json.JSONArray()
            runCatching { val a = org.json.JSONArray(j); for (i in 0 until minOf(a.length(), 30)) { val o = a.getJSONObject(i)
                out.put(org.json.JSONObject().put("t", o.getLong("t")).put("title", o.getString("title").take(80)).put("body", o.getString("body").take(160))) } }
            Store.setOccasions(this@MainActivity, out.toString()); Scheduler.scheduleNext(this@MainActivity)
        }
        @JavascriptInterface fun setOn(k: String, v: Boolean) { if (k == "eau" || k == "tasbih" || k == "voice" || k == "haid" || k == "lockwall" || k == "dhikr" || k == "sadaqa" || k == "endsoon" || k == "pcheck" || k == "ongoing" || k == "badk" || k == "nafl" || k == "fasteve" || k == "muh") { Store.setOn(this@MainActivity, k, v); if (k == "haid") { val e = Store.sp(this@MainActivity).edit(); if (v) { if (!Store.sp(this@MainActivity).contains("haid_s")) e.putLong("haid_s", System.currentTimeMillis()) } else e.remove("haid_s"); e.apply() }; Scheduler.scheduleNext(this@MainActivity) } }
        /** État des réglages qui empêchent les notifications d'arriver (toutes versions d'Android, Samsung compris). */
        @JavascriptInterface fun notifStatus(): String {
            val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
            val am = getSystemService(ALARM_SERVICE) as android.app.AlarmManager
            val pm = getSystemService(POWER_SERVICE) as android.os.PowerManager
            val n = nm.areNotificationsEnabled(); val e = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms(); val b = pm.isIgnoringBatteryOptimizations(packageName)
            val rm = (getSystemService(AUDIO_SERVICE) as android.media.AudioManager).ringerMode; val snd = rm == android.media.AudioManager.RINGER_MODE_NORMAL || Store.alarmMode(this@MainActivity)
            return "{\"notif\":$n,\"exact\":$e,\"battery\":$b,\"sound\":$snd,\"ringer\":$rm,\"sdk\":${Build.VERSION.SDK_INT},\"brand\":\"${Build.MANUFACTURER.replace("\"", "")}\"}"
        }
        @JavascriptInterface fun fixNotif(w: String) = runOnUiThread { runCatching { when (w) {
            "notif" -> startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
            "exact" -> if (Build.VERSION.SDK_INT >= 31) startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            "lock" -> runCatching { startActivity(Intent("android.settings.LOCK_SCREEN_SETTINGS")) }.recoverCatching { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }.getOrElse { startActivity(Intent(Settings.ACTION_SETTINGS)) }
            "sound" -> { Store.setAlarmMode(this@MainActivity, true); web.evaluateJavascript("window.onSoundFixed&&onSoundFixed()", null) }
            "battery" -> startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            else -> startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) } } }
        @JavascriptInterface fun getOn(k: String): Boolean = Store.on(this@MainActivity, k, true)
        @JavascriptInterface fun setRamadanStart(t: Double) { Store.setRamadanStart(this@MainActivity, t.toLong()) }
        @JavascriptInterface fun setLang(l: String) { val ch = Store.lang(this@MainActivity) != l; Store.setLang(this@MainActivity, l); if (ch) runOnUiThread { freshLocation() } }
        @JavascriptInterface fun setCalc(j: String) { val old = Store.sp(this@MainActivity).getString("calc", "") + Store.asr(this@MainActivity); if (Store.setCalc(this@MainActivity, j.take(300)) && old != Store.sp(this@MainActivity).getString("calc", "") + Store.asr(this@MainActivity)) runOnUiThread { Scheduler.scheduleNext(this@MainActivity); runCatching { PrayerWidget.updateAll(this@MainActivity) }; runCatching { if (Store.on(this@MainActivity, "lockwall", true)) LockWall.apply(this@MainActivity) } } }
        @JavascriptInterface fun refreshLocation() { runOnUiThread { freshLocation() } }
        /** 5.9.12 : ouvrir la carte pour vérifier sa position (seulement Google Maps). */
        @JavascriptInterface fun openUrl(u: String) { if (!u.startsWith("https://www.google.com/maps/")) return; runOnUiThread { runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } }
        @JavascriptInterface fun bgLoc(): Boolean = MosqGps.canBackground(this@MainActivity)
        @JavascriptInterface fun askBgLoc() = runOnUiThread {
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 51)
            else if (Build.VERSION.SDK_INT >= 29) requestPermissions(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), 52) }
        @JavascriptInterface fun setAlarmMode(v: Boolean) = Store.setAlarmMode(this@MainActivity, v)
        @JavascriptInterface fun getAlarmMode(): Boolean = Store.alarmMode(this@MainActivity)
        @JavascriptInterface fun setSpeed(v: Float) { QuranAudio.speed = v.coerceIn(0.5f, 1.5f) }
        @JavascriptInterface fun setClipRec(r: String) { if (r.matches(Regex("[A-Za-z0-9_.-]{3,60}"))) { Store.setClipRec(this@MainActivity, r); QuranAudio.prefetchClips(this@MainActivity) } }
        @JavascriptInterface fun getClipRec(): String = Store.clipRec(this@MainActivity)
        @JavascriptInterface fun setQadaPray(n: Int) { val ch = Store.qadaPray(this@MainActivity) != n; Store.setQadaPray(this@MainActivity, n); if (ch) Scheduler.scheduleNext(this@MainActivity) }
        @JavascriptInterface fun takeQadaDone(): String = Store.takeDone(this@MainActivity)
        @JavascriptInterface fun takePrayed(): String = Store.takePrayed(this@MainActivity)
        @JavascriptInterface fun setPrayedToday(day: String, p: String, x: Boolean) = Store.setPrayed(this@MainActivity, day.take(12), p.take(40), x)
        @JavascriptInterface fun setGender(v: String) { val old = Store.gender(this@MainActivity); Store.setGender(this@MainActivity, v); Scheduler.scheduleNext(this@MainActivity); if (old != Store.gender(this@MainActivity)) runOnUiThread { runCatching { PrayerWidget.updateAll(this@MainActivity) }; runCatching { AyahWidget.updateAll(this@MainActivity) }; runCatching { if (Store.on(this@MainActivity, "lockwall", true)) LockWall.apply(this@MainActivity) } } }
        @JavascriptInterface fun getMuezzin(): String = Store.muezzin(this@MainActivity)
        @JavascriptInterface fun setMuezzin(v: String) = Store.setMuezzin(this@MainActivity, v)
        @JavascriptInterface fun pickMuezzin() = runOnUiThread { runCatching { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), 42) } }
        @JavascriptInterface fun hasMuezzinFile(): Boolean = Store.muezzinFile(this@MainActivity) != null
        @JavascriptInterface fun setIqama(name: String, arr: String) { Store.setIqama(this@MainActivity, name, arr); Scheduler.scheduleNext(this@MainActivity) }
        @JavascriptInterface fun getAdhanStyleFor(k: Int): String = Store.adhanStyleFor(this@MainActivity, k.coerceIn(0, 4))
        @JavascriptInterface fun setAdhanStyleFor(k: Int, v: String) = Store.setAdhanStyleFor(this@MainActivity, k.coerceIn(0, 4), v.take(10))
        @JavascriptInterface fun getAdhanStyle(): String = Store.adhanStyle(this@MainActivity)
        @JavascriptInterface fun setAdhanStyle(v: String) = Store.setAdhanStyle(this@MainActivity, v.take(10))
        @JavascriptInterface fun setEndMin(m: Int) { Store.setEndMin(this@MainActivity, m); Scheduler.scheduleNext(this@MainActivity) }
        @JavascriptInterface fun getEndMin(): Int = Store.endMin(this@MainActivity)
        @JavascriptInterface fun getAdhanFor(k: Int): Boolean = Store.adhanOnFor(this@MainActivity, k)
        @JavascriptInterface fun setAdhanFor(k: Int, on: Boolean) = Store.setAdhanOnFor(this@MainActivity, k.coerceIn(0, 4), on)
        @JavascriptInterface fun setQadaLeft(n: Int) { val ch = Store.qadaLeft(this@MainActivity) != n; Store.setQadaLeft(this@MainActivity, n); if (ch) Scheduler.scheduleNext(this@MainActivity) }
        @JavascriptInterface fun stopSpeak() = runOnUiThread { runCatching { tts?.stop() } }
        /** Voix de lecture unique (paramètres) : liste, choix, vitesse, essai. */
        @JavascriptInterface fun ttsVoices(): String { val e = tts; if (e == null || !ttsOk) { runOnUiThread { if (tts == null) tts = android.speech.tts.TextToSpeech(this@MainActivity) { st -> ttsOk = st == android.speech.tts.TextToSpeech.SUCCESS; if (ttsOk) web.evaluateJavascript("window.onVoices&&onVoices()", null) } }; return "[]" }; return Voice.list(e) }
        @JavascriptInterface fun setManualPlace(auto: Boolean, lat: Double, lng: Double, name: String) { val st = Store.sp(this@MainActivity); val old = "${st.getBoolean("locAuto", true)}|${st.getFloat("mlat", 0f)}|${st.getFloat("mlng", 0f)}|${st.getString("plName", "")}"
            Store.setManualPlace(this@MainActivity, auto, lat, lng, name)
            if (old != "${st.getBoolean("locAuto", true)}|${st.getFloat("mlat", 0f)}|${st.getFloat("mlng", 0f)}|${st.getString("plName", "")}") Thread { Scheduler.scheduleNext(this@MainActivity); runOnUiThread { runCatching { PrayerWidget.updateAll(this@MainActivity) }; runCatching { AyahWidget.updateAll(this@MainActivity) } } }.start() }
        @JavascriptInterface fun ttsVoice(): String = Voice.name(this@MainActivity)
        @JavascriptInterface fun setTtsVoice(n: String) = Voice.setName(this@MainActivity, n)
        @JavascriptInterface fun ttsRate(): String = Voice.rate(this@MainActivity).toString()
        @JavascriptInterface fun setTtsRate(r: String) = Voice.setRate(this@MainActivity, r)
        /** Livres PDF : copiés dans l'espace privé de l'app, affichés page par page (PdfRenderer, sans Internet). */
        @JavascriptInterface fun setMosqLoc(lat: Double, lng: Double) { if (lat in -90.0..90.0 && lng in -180.0..180.0) { Store.setMosqLoc(this@MainActivity, lat, lng); Scheduler.scheduleNext(this@MainActivity) } }
        @JavascriptInterface fun mosqLog(): String = Store.mosqLog(this@MainActivity)
        @JavascriptInterface fun mosqGps(): String = "{\"on\":${Store.on(this@MainActivity, "mqgps", false)},\"perm\":${MosqGps.canBackground(this@MainActivity)},\"loc\":${Store.mosqLat(this@MainActivity) != 0.0}}"
        @JavascriptInterface fun setMosqGps(on: Boolean) = runOnUiThread { Store.setOn(this@MainActivity, "mqgps", on); Scheduler.scheduleNext(this@MainActivity)
            if (on && !MosqGps.canBackground(this@MainActivity)) {
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 51)
                else if (Build.VERSION.SDK_INT >= 29) requestPermissions(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), 52)
            } }
        @JavascriptInterface fun calSync(): String = "{\"on\":${Store.on(this@MainActivity, "calsync", false)},\"perm\":${CalSync.allowed(this@MainActivity)}}"
        @JavascriptInterface fun setCalSync(on: Boolean) = runOnUiThread { Store.setOn(this@MainActivity, "calsync", on); Scheduler.scheduleNext(this@MainActivity)
            if (on && !CalSync.allowed(this@MainActivity)) requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR), 53)
            else Thread { val ok = CalSync.sync(this@MainActivity); runOnUiThread { web.evaluateJavascript("window.onCalSync&&onCalSync($ok)", null) } }.start() }
        @JavascriptInterface fun setPlaceName(n: String) { Store.setPlaceName(this@MainActivity, n.replace(Regex("[\\p{Cntrl}<>]"), "")); runCatching { PrayerWidget.updateAll(this@MainActivity) } }
        @JavascriptInterface fun checkUpd() = runOnUiThread { checkUpdate(true) }
        @JavascriptInterface fun openUpd() = runOnUiThread { Updater.openPage(this@MainActivity) }
        @JavascriptInterface fun buildNo(): Int = Updater.local(this@MainActivity)
        @JavascriptInterface fun pickLockPhoto() = runOnUiThread { runCatching { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 43) } }
        @JavascriptInterface fun hasLockPhoto(): Boolean = LockWall.photo(this@MainActivity).exists()
        @JavascriptInterface fun clearLockPhoto() { runCatching { LockWall.photo(this@MainActivity).delete(); LockWall.clearWall(this@MainActivity) } }
        @JavascriptInterface fun pickPdf() = runOnUiThread { runCatching { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/pdf"), 40) } }
        @JavascriptInterface fun pdfList(): String { val d = java.io.File(filesDir, "pdf"); val a = org.json.JSONArray(); d.listFiles()?.sortedBy { it.name }?.forEach { a.put(it.name) }; return a.toString() }
        @JavascriptInterface fun pdfDelete(n: String) { pdfFile(n)?.delete() }
        @JavascriptInterface fun pdfPage(n: String, page: Int, width: Int): String = runCatching {
            val f = pdfFile(n) ?: return ""
            android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                android.graphics.pdf.PdfRenderer(fd).use { r ->
                    val p = page.coerceIn(0, r.pageCount - 1)
                    r.openPage(p).use { pg ->
                        val w = width.coerceIn(300, 1600); val h = (w.toFloat() * pg.height / pg.width).toInt().coerceAtMost(4000)
                        val bm = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888); bm.eraseColor(android.graphics.Color.WHITE)
                        pg.render(bm, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val out = java.io.ByteArrayOutputStream(); bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out); bm.recycle()
                        org.json.JSONObject().put("n", r.pageCount).put("img", android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)).toString()
                    }
                }
            }
        }.getOrDefault("")
        @JavascriptInterface fun speakLang(t: String, lang: String) = runOnUiThread {
            stopPreview(); QuranAudio.stop(); hushOthers()
            val loc = when (lang) { "fr" -> java.util.Locale.FRENCH; "en" -> java.util.Locale.ENGLISH; else -> java.util.Locale("ar") }
            val go = { val e = tts; if (e != null) { if (e.isSpeaking) e.stop() else { Voice.apply(this@MainActivity, e, loc)
                e.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() { override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { runOnUiThread { web.evaluateJavascript("window.onTtsDone&&onTtsDone()", null) } }
                    @Deprecated("") override fun onError(id: String?) {} })
                e.speak(t.take(3900), android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "lire") } } }
            if (tts == null) tts = android.speech.tts.TextToSpeech(this@MainActivity) { st -> ttsOk = st == android.speech.tts.TextToSpeech.SUCCESS; if (ttsOk) go() } else if (ttsOk) go()
        }
        @JavascriptInterface fun speak(t: String) = runOnUiThread {
            stopPreview(); QuranAudio.stop(); hushOthers()
            if (tts == null) tts = android.speech.tts.TextToSpeech(this@MainActivity) { st -> ttsOk = st == android.speech.tts.TextToSpeech.SUCCESS; if (ttsOk) speakNow(t) }
            else if (ttsOk) speakNow(t)
        }
        /** Enregistre la sauvegarde dans Téléchargements puis propose de l'envoyer (Drive, WhatsApp, e-mail…). */
        @JavascriptInterface fun saveBackup(name: String, json: String): String {
            if (json.length > 5_000_000) return ""
            val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(60)
            return try {
                val uri: Uri
                if (Build.VERSION.SDK_INT >= 29) {
                    val cv = ContentValues().apply { put(MediaStore.Downloads.DISPLAY_NAME, safe); put(MediaStore.Downloads.MIME_TYPE, "application/json") }
                    uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: return ""
                    contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                } else {
                    val f = java.io.File(getExternalFilesDir(null), safe); f.writeText(json); uri = Uri.fromFile(f)
                }
                runOnUiThread {
                    try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Sakinati")) } catch (e: Exception) {}
                }
                if (Build.VERSION.SDK_INT >= 29) "Téléchargements/$safe" else safe
            } catch (e: Exception) { "" }
        }
        @JavascriptInterface fun chooseAdhan() = runOnUiThread {
            startActivityForResult(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Son de l'adhan"), 7)
        }
        /** Choisir un fichier audio (ex. adhan mp3 téléchargé) pour une prière ; l'accès est conservé. */
        @JavascriptInterface fun chooseAdhanFile(k: Int) = runOnUiThread {
            if (k !in 0..4) return@runOnUiThread
            runCatching { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), 30 + k) }
        }
        @JavascriptInterface fun chooseAdhanFor(k: Int) = runOnUiThread {
            startActivityForResult(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Adhan"), 10 + k)
        }
        @JavascriptInterface fun setSound(type: String, name: String) { if (type in setOf("rappel", "adhkar", "quran", "dua", "eau", "tasbih", "qada") && name.matches(Regex("[a-z_]{2,20}"))) Store.setSound(this@MainActivity, type, name) }
        @JavascriptInterface fun getSound(type: String): String = Store.sound(this@MainActivity, type)
        @JavascriptInterface fun setStyle(v: String) = Store.setStyle(this@MainActivity, v)
        @JavascriptInterface fun getStyle(): String = Store.style(this@MainActivity)
        /** Aperçu d'un son : un seul à la fois (le précédent s'arrête). L'arrêt d'un son en cours passe par stopPreviewSound. */
        @JavascriptInterface fun previewSound(name: String) = runOnUiThread {
            stopPreview(); QuranAudio.stop(); runCatching { tts?.stop() }; hushOthers(); web.evaluateJavascript("window.onExtStop&&onExtStop()", null)
            prevName = name
            if (name == "reveil" || name == "takbir") { AdhanService.startSound(this@MainActivity, "Aperçu", name); return@runOnUiThread }
            val done: (android.media.MediaPlayer) -> Unit = { mp -> runCatching { mp.release() }; if (prevMp === mp) { prevMp = null; prevName = null }; web.evaluateJavascript("window.onPrevEnd&&onPrevEnd()", null) }
            QuranAudio.clipFile(this@MainActivity, name)?.let { f -> runCatching { prevMp = android.media.MediaPlayer().apply { setDataSource(f.path); setOnCompletionListener { done(it) }; prepare(); start() } }; return@runOnUiThread }
            if (name.startsWith("coran_")) { prevName = null; android.widget.Toast.makeText(this@MainActivity, "Téléchargement de la récitation… (Internet une seule fois)", android.widget.Toast.LENGTH_LONG).show(); QuranAudio.prefetchClips(this@MainActivity); web.evaluateJavascript("window.onPrevEnd&&onPrevEnd()", null); return@runOnUiThread }
            val res = resources.getIdentifier(name, "raw", packageName)
            if (res != 0) runCatching { prevMp = android.media.MediaPlayer.create(this@MainActivity, res)?.apply { setOnCompletionListener { done(it) }; start() } }
        }
        @JavascriptInterface fun shareText(t: String) = runOnUiThread {
            runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.take(5000)), "Sakinati")) }
        }
        /** Écran verrouillé : doua ou verset du jour (option, désactivée par défaut). */
        @JavascriptInterface fun pinAyahWidget(): Boolean = runCatching { val m = android.appwidget.AppWidgetManager.getInstance(this@MainActivity); if (m.getAppWidgetIds(android.content.ComponentName(this@MainActivity, AyahWidget::class.java)).isNotEmpty()) { sendBroadcast(Intent(this@MainActivity, AlarmReceiver::class.java).setAction("PIN_NEXT")); return@runCatching true }; if (Build.VERSION.SDK_INT >= 26 && m.isRequestPinAppWidgetSupported) m.requestPinAppWidget(android.content.ComponentName(this@MainActivity, AyahWidget::class.java), null, PendingIntent.getBroadcast(this@MainActivity, 9801, Intent(this@MainActivity, AlarmReceiver::class.java).setAction("PIN_NEXT"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)) else false }.getOrDefault(false)
        @JavascriptInterface fun pinWidget(): Boolean = runCatching { val m = android.appwidget.AppWidgetManager.getInstance(this@MainActivity); if (m.getAppWidgetIds(android.content.ComponentName(this@MainActivity, PrayerWidget::class.java)).isNotEmpty()) return@runCatching true; if (Build.VERSION.SDK_INT >= 26 && m.isRequestPinAppWidgetSupported) m.requestPinAppWidget(android.content.ComponentName(this@MainActivity, PrayerWidget::class.java), null, null) else false }.getOrDefault(false)
        @JavascriptInterface fun setLockWall(on: Boolean): Boolean { Store.setOn(this@MainActivity, "lockwall", on); return if (on) { val ok = LockWall.apply(this@MainActivity); Scheduler.scheduleNext(this@MainActivity); ok } else { LockWall.clear(this@MainActivity); true } }
        @JavascriptInterface fun stopPreviewSound() = runOnUiThread { stopPreview() }
        /** Sauvegarde automatique quotidienne : un seul fichier dans Téléchargements, remplacé chaque jour. */
        @JavascriptInterface fun autoBackup(json: String): Boolean {
            if (json.length > 5_000_000 || Build.VERSION.SDK_INT < 29) return false
            return runCatching {
                val name = "Sakinati-sauvegarde-auto.json"
                var uri: Uri? = null
                contentResolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Downloads._ID), MediaStore.Downloads.DISPLAY_NAME + "=?", arrayOf(name), null)?.use { c ->
                    if (c.moveToFirst()) uri = android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0)) }
                val u = uri ?: contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply { put(MediaStore.Downloads.DISPLAY_NAME, name); put(MediaStore.Downloads.MIME_TYPE, "application/json") })!!
                contentResolver.openOutputStream(u, "wt")?.use { it.write(json.toByteArray()) } != null
            }.getOrDefault(false)
        }
        /** Test immédiat d'un rappel : jeûne à rattraper, prières à rattraper, rappel doux des jours d'excuse. */
        @JavascriptInterface fun testKind(k: String) = runOnUiThread {
            if (k in setOf("qada", "qadaP", "haid", "dhikr", "sadaqa", "occ")) sendBroadcast(Intent(this@MainActivity, AlarmReceiver::class.java).putExtra("kind", k).putExtra("idx", if (k == "occ") 0 else (System.currentTimeMillis() / 1000 % 97).toInt()))
        }
        @JavascriptInterface fun testNotif() = runOnUiThread {
            sendBroadcast(Intent(this@MainActivity, AlarmReceiver::class.java).putExtra("kind", "before").putExtra("idx", 2))
        }
        /** Test réel : l'heure de prière est simulée dans 10 s (adhan + notification + écran verrouillé), selon le mode du téléphone. */
        @JavascriptInterface fun testPrayer(sec: Int) = runOnUiThread {
            val am = getSystemService(AlarmManager::class.java)
            val pi = android.app.PendingIntent.getBroadcast(this@MainActivity, 990, Intent(this@MainActivity, AlarmReceiver::class.java).putExtra("kind", "adhan").putExtra("idx", 2),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
            val t = System.currentTimeMillis() + sec.coerceIn(5, 120) * 1000L
            runCatching { if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi) }
        }
        @JavascriptInterface fun setAdhan(on: Boolean) = Store.setAdhan(this@MainActivity, on)
        @JavascriptInterface fun isAndroid() = true
        @JavascriptInterface fun playAyah(rec: String, s: Int, a: Int) = runOnUiThread {
            if (prevName != null) web.evaluateJavascript("window.onPrevEnd&&onPrevEnd()", null)
            stopPreview(); runCatching { tts?.stop() }; hushOthers()
            QuranAudio.play(this@MainActivity, rec, s, a) { ok -> web.evaluateJavascript("window.onAyahEnd&&window.onAyahEnd($ok)", null) }
        }
        @JavascriptInterface fun stopAudio() = runOnUiThread { QuranAudio.stop() }
        @JavascriptInterface fun ayahPos(): String = QuranAudio.pos()
        @JavascriptInterface fun setExactAudio(on: Boolean) { QuranAudio.exact = on }
        /** Recherche à la voix : reconnaissance vocale du téléphone (Google), le texte revient dans le champ. */
        @JavascriptInterface fun listen(lang: String): Boolean = runCatching {
            // 5.9.5 : micro → on coupe d'abord tous les sons de l'appli (Coran, voix, adhan).
            runOnUiThread { runCatching { QuranAudio.stop() }; runCatching { tts?.stop() }; runCatching { stopPreview() }; runCatching { hushOthers() } }
            val loc = when (lang) { "fr" -> "fr-FR"; "en" -> "en-US"; else -> "ar-TN" }
            val i = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, loc).putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            runOnUiThread { runCatching { @Suppress("DEPRECATION") startActivityForResult(i, 61) }.onFailure { web.evaluateJavascript("window.onVoice&&onVoice(null)", null) } }; true }.getOrDefault(false)
        /** Temps des mots (Quran.com, lecture seule) : seulement api.quran.com, résultat renvoyé à la page. */
        @JavascriptInterface fun qcSeg(id: Int, su: Int) { if (id !in 1..20 || su !in 1..114) return
            Thread { val txt = runCatching { val con = java.net.URL("https://api.quran.com/api/v4/recitations/$id/by_chapter/$su?fields=segments&per_page=300").openConnection() as java.net.HttpURLConnection
                con.connectTimeout = 15000; con.readTimeout = 30000; con.inputStream.bufferedReader().use { it.readText() } }.getOrNull() ?: return@Thread
                val b64 = android.util.Base64.encodeToString(txt.toByteArray(), android.util.Base64.NO_WRAP)
                runOnUiThread { web.evaluateJavascript("window.onSeg&&onSeg($id,$su,'$b64')", null) } }.start() }
        @JavascriptInterface fun setHaidAvg(n: Int) { if (n in 0..15 && Store.sp(this@MainActivity).getInt("haid_avg", -1) != n) { Store.sp(this@MainActivity).edit().putInt("haid_avg", n).apply(); Scheduler.scheduleNext(this@MainActivity) } }
        @JavascriptInterface fun setFastDay(d: String) { if (d.isEmpty() || Regex("^\\d{8}$").matches(d)) { Store.setFastDay(this@MainActivity, d); Scheduler.scheduleNext(this@MainActivity) } }
        @JavascriptInterface fun hasFull(url: String, s: Int): Boolean = QuranAudio.hasFull(this@MainActivity, url, s)
        @JavascriptInterface fun dlFull(url: String, s: Int) = runOnUiThread { QuranAudio.downloadFull(this@MainActivity, url, s) { k -> web.evaluateJavascript("window.onDlProgress&&window.onDlProgress($s,$k,100)", null) } }
        @JavascriptInterface fun playFull(url: String, s: Int) = runOnUiThread { stopPreview(); runCatching { tts?.stop() }; hushOthers(); QuranAudio.playFull(this@MainActivity, url, s) { ok -> web.evaluateJavascript("window.onFullEnd&&window.onFullEnd($ok)", null) } }
        @JavascriptInterface fun downloadSurah(rec: String, s: Int, n: Int) = runOnUiThread {
            QuranAudio.downloadSurah(this@MainActivity, rec, s, n) { k -> web.evaluateJavascript("window.onDlProgress&&window.onDlProgress($s,$k,$n)", null) }
        }
        @JavascriptInterface fun place(): String {
            val p = Store.refreshLocation(this@MainActivity)
            return org.json.JSONObject().put("lat", p.lat).put("lng", p.lng).put("cc", p.country ?: "").put("city", p.city).toString()
        }
    }
}
