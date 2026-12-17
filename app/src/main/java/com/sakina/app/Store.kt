package com.sakina.app

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.LocationManager
import java.util.Locale

/** Position + réglages. La position GPS est relue à chaque alarme : en voyage tout se met à jour seul. */
object Store {
    fun sp(c: Context) = c.getSharedPreferences("sakina", Context.MODE_PRIVATE)
    val NAMES_FR = arrayOf("Fajr", "Lever du soleil", "Dhuhr", "Asr", "Maghrib", "Isha")
    val NAMES_AR = arrayOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")

    data class Place(val lat: Double, val lng: Double, val country: String?, val city: String)

    /** Dernière position connue (tous fournisseurs), utilisable sans Internet. */
    @SuppressLint("MissingPermission")
    fun lastKnown(c: Context): android.location.Location? = runCatching {
        val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
    }.getOrNull()
    /** true si le nom de lieu a pu être trouvé (Internet) lors du dernier calcul. */
    var lastGeoOk = false
    @SuppressLint("MissingPermission")
    /** Un seul lieu pour toute l'application : si la ville est choisie à la main dans l'appli, le widget, la carte et les notifications l'utilisent aussi. */
    fun setManualPlace(c: Context, auto: Boolean, lat: Double, lng: Double, name: String) {
        val e = sp(c).edit().putBoolean("locAuto", auto)
        if (!auto && lat in -90.0..90.0 && lng in -180.0..180.0 && (lat != 0.0 || lng != 0.0)) e.putFloat("mlat", lat.toFloat()).putFloat("mlng", lng.toFloat()).putString("plName", name.take(60))
        e.apply()
    }
    fun refreshLocation(c: Context, fix: android.location.Location? = null): Place {
        val p = sp(c)
        lastGeoOk = false
        if (!p.getBoolean("locAuto", true) && p.contains("mlat")) {
            val la = p.getFloat("mlat", 36.8065f); val ln = p.getFloat("mlng", 10.1815f)
            p.edit().putFloat("lat", la).putFloat("lng", ln).apply()
            return Place(la.toDouble(), ln.toDouble(), p.getString("cc", "TN"), p.getString("plName", null) ?: p.getString("city", "Tunis") ?: "Tunis")
        }
        try {
            val loc = fix ?: lastKnown(c)
            if (loc != null) {
                var cc: String? = p.getString("cc", null); var city = p.getString("city", "") ?: ""
                runCatching {
                    @Suppress("DEPRECATION")
                    val a = Geocoder(c, Locale(lang(c).let { if (it == "auto") Locale.getDefault().language else it })).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()
                    if (a != null) { cc = a.countryCode; city = a.locality ?: a.subAdminArea ?: a.adminArea ?: city; lastGeoOk = true }
                }
                p.edit().putFloat("lat", loc.latitude.toFloat()).putFloat("lng", loc.longitude.toFloat())
                    .putString("cc", cc).putString("city", city).apply()
                // 5.9.10 : si on s'est déplacé de plus de 1,5 km depuis que le nom du lieu a été donné, on n'affiche plus l'ancien nom
                runCatching { val pl = p.getFloat("plLat", 0f); val pn = p.getFloat("plLng", 0f); val r = FloatArray(1)
                    if (p.contains("plName")) { if (pl == 0f) p.edit().remove("plName").apply() else { android.location.Location.distanceBetween(pl.toDouble(), pn.toDouble(), loc.latitude, loc.longitude, r); if (r[0] > 1500f) p.edit().remove("plName").apply() } } }
            }
        } catch (_: Exception) { }
        return Place(p.getFloat("lat", 36.8065f).toDouble(), p.getFloat("lng", 10.1815f).toDouble(), p.getString("cc", "TN"), p.getString("city", "Tunis") ?: "Tunis")
    }
    fun place(c: Context) = sp(c).let { Place(it.getFloat("lat", 36.8065f).toDouble(), it.getFloat("lng", 10.1815f).toDouble(), it.getString("cc", "TN"), it.getString("city", "Tunis") ?: "Tunis") }
    /** Son propre à Sakinati pour chaque type de rappel : rappel, adhkar, quran, dua. */
    fun sound(c: Context, type: String) = sp(c).getString("snd_$type", when (type) { "rappel" -> "takbir"; "adhkar" -> "coran_ala"; "quran" -> "coran_tartil"; "dua" -> "coran_dua"; "eau" -> "goutte"; "tasbih" -> "coran_dhikr"; "qada" -> "nour"; else -> "doux" }) ?: "doux"
    fun setSound(c: Context, type: String, name: String) = sp(c).edit().putString("snd_$type", name).apply()
    fun clipRec(c: Context) = sp(c).getString("cliprec", "Maher_AlMuaiqly_64kbps") ?: "Maher_AlMuaiqly_64kbps"
    fun setClipRec(c: Context, v: String) = sp(c).edit().putString("cliprec", v).apply()
    fun qadaLeft(c: Context) = sp(c).getInt("qadaleft", 0)
    fun setQadaLeft(c: Context, n: Int) = sp(c).edit().putInt("qadaleft", n.coerceIn(0, 200)).apply()
    fun qadaPray(c: Context) = sp(c).getInt("qadapray", 0)
    fun setQadaPray(c: Context, n: Int) = sp(c).edit().putInt("qadapray", n.coerceIn(0, 100000)).apply()
    /** Rattrapages validés depuis la notification, transmis à l'application à la prochaine ouverture. */
    fun addDone(c: Context, t: String) = sp(c).edit().putInt("done_$t", sp(c).getInt("done_$t", 0) + 1).apply()
    fun addPrayed(c: Context, d: String, j: Int, v: Int = 1) { addPrayedRaw(c, d, j, v); runCatching { PrayerWidget.updateAll(c) } }
    private fun addPrayedRaw(c: Context, d: String, j: Int, v: Int = 1) { runCatching { if (sp(c).getString("pday", "") == d) { val p = org.json.JSONArray(sp(c).getString("pp", "[0,0,0,0,0]")); p.put(j, v); sp(c).edit().putString("pp", p.toString()).apply() } else sp(c).edit().putString("pday", d).putString("pp", org.json.JSONArray(listOf(0,0,0,0,0).mapIndexed { i, x -> if (i == j) v else x }).toString()).apply() }
        addPrayed0(c, d, j, v) }
    private fun addPrayed0(c: Context, d: String, j: Int, v: Int = 1) { val a = runCatching { org.json.JSONArray(sp(c).getString("prayed", "[]")) }.getOrDefault(org.json.JSONArray()); a.put(org.json.JSONObject().put("d", d).put("i", j).put("v", v)); sp(c).edit().putString("prayed", a.toString()).apply() }
    fun takePrayed(c: Context): String { val v = sp(c).getString("prayed", "[]") ?: "[]"; sp(c).edit().putString("prayed", "[]").apply(); return v }
    fun takeDone(c: Context): String { val f = sp(c).getInt("done_f", 0); val p = sp(c).getInt("done_p", 0); sp(c).edit().putInt("done_f", 0).putInt("done_p", 0).apply(); return "{\"f\":$f,\"p\":$p}" }
    /** Rappels joués comme un réveil (volume du réveil, même en mode silencieux). Activé par défaut. */
    fun alarmMode(c: Context) = sp(c).getBoolean("alarmmode", false)
    fun setAlarmMode(c: Context, v: Boolean) = sp(c).edit().putBoolean("alarmmode", v).apply()
    fun occasions(c: Context) = sp(c).getString("occ", "[]") ?: "[]"
    fun setOccasions(c: Context, v: String) = sp(c).edit().putString("occ", v).apply()
    fun on(c: Context, k: String, def: Boolean) = sp(c).getBoolean("on_$k", def)
    fun setOn(c: Context, k: String, v: Boolean) = sp(c).edit().putBoolean("on_$k", v).apply()
    /** Jours avant le prochain Ramadan (donnés par la page, qui connaît le calendrier hégirien). */
    fun ramadanDays(c: Context): Int { val t = sp(c).getLong("ramstart", 0L); if (t <= 0) return -1; return ((t - System.currentTimeMillis()) / 86400000L).toInt() }
    fun setRamadanStart(c: Context, t: Long) = sp(c).edit().putLong("ramstart", t).apply()
    fun lang(c: Context) = sp(c).getString("lang", "fr") ?: "fr"
    fun setLang(c: Context, v: String) { if (v in setOf("fr", "en", "ar", "tr", "id", "ur")) sp(c).edit().putString("lang", v).apply() }
    fun style(c: Context) = sp(c).getString("nstyle", "riche") ?: "riche"
    fun setStyle(c: Context, v: String) = sp(c).edit().putString("nstyle", v).apply()
    fun asr(c: Context) = sp(c).getInt("asr", 1)
    /** 5.9 : la méthode, les ajustements (minutes) et l'Asr choisis dans l'appli servent aussi en arrière-plan (widget, adhan, notifications).
     *  Avant, ils n'étaient appliqués qu'à l'ouverture de l'appli. En voyage dans un autre pays (GPS auto), on reprend la méthode officielle du pays. */
    fun setCalc(c: Context, j: String) = runCatching { val o = org.json.JSONObject(j); val f = o.getDouble("f"); val i = o.optDouble("i", 0.0); val im = o.optInt("im", 0)
        val a = o.getJSONArray("o"); if (f !in 5.0..25.0 || i !in 0.0..25.0 || im !in 0..180 || a.length() != 5) return@runCatching
        val offs = (0 until 5).map { a.getInt(it).coerceIn(-60, 60) }.joinToString(",")
        sp(c).edit().putString("calc", "$f|$i|$im|$offs").putString("calcCc", place(c).country ?: "").putInt("asr", if (o.optInt("asr", 1) == 2) 2 else 1).apply() }.isSuccess
    fun method(c: Context, pl: Place): Method { val p = sp(c); val raw = p.getString("calc", null) ?: return Methods.forCountry(pl.country)
        val sameCc = !p.getBoolean("locAuto", true) || (p.getString("calcCc", "") ?: "").equals(pl.country ?: "", true)
        if (!sameCc) return Methods.forCountry(pl.country)
        return runCatching { val x = raw.split("|"); val o = x[3].split(",").map { it.toInt() }.toIntArray(); Method("app", x[0].toDouble(), x[1].toDouble(), x[2].toInt(), o) }.getOrElse { Methods.forCountry(pl.country) } }
    fun adhanOn(c: Context) = sp(c).getBoolean("adhan", true)
    /** Son de l'adhan pour une prière précise (0..4), sinon réglage général. */
    fun endMin(c: Context) = sp(c).getInt("endmin", 20)
    /** Son de l'adhan : "takbir" = « الله أكبر » seulement (court), "full" = adhan complet, "none" = notification sans son. */
    fun adhanStyle(c: Context) = sp(c).getString("adhanStyle", "takbir") ?: "takbir"
    fun setAdhanStyle(c: Context, v: String) = sp(c).edit().putString("adhanStyle", if (v in listOf("takbir", "full", "none")) v else "takbir").apply()
    fun adhanStyleFor(c: Context, k: Int) = sp(c).getString("adhanStyle_$k", null) ?: adhanStyle(c)
    fun setAdhanStyleFor(c: Context, k: Int, v: String) = sp(c).edit().putString("adhanStyle_$k", if (v in listOf("takbir", "full", "none")) v else "takbir").apply()
    /** Migration 4.5 : son des rappels de prière = « الله أكبر ». */
    /** Jour de la période d'excuse (1, 2, 3…), 0 si inconnu. Reste sur le téléphone. */
    fun fastDay(c: Context): String = sp(c).getString("fast_day", "") ?: ""
    fun setFastDay(c: Context, d: String) = sp(c).edit().putString("fast_day", d.take(8)).apply()
    fun haidDay(c: Context): Int { val t = sp(c).getLong("haid_s", 0L); if (t <= 0L || !on(c, "haid", false)) return 0
        val a = java.util.Calendar.getInstance().apply { timeInMillis = t; set(java.util.Calendar.HOUR_OF_DAY, 12) }; val b = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 12) }
        return ((b.timeInMillis - a.timeInMillis) / 86400000L).toInt() + 1 }
    fun gender(c: Context) = sp(c).getString("gender", "") ?: ""
    fun setGender(c: Context, v: String) = sp(c).edit().putString("gender", if (v == "f" || v == "m") v else "").apply()
    /** Muezzin : "makkah" (adhan du Haram de La Mecque, par défaut) ou "said" (Sheikh Said, Le Caire). */
    fun muezzin(c: Context) = sp(c).getString("muezzin", "makkah") ?: "makkah"
    /** Un seul muezzin pour toute l'app : on efface les anciens choix par prière et le son général. */
    fun setMuezzin(c: Context, v: String) { val e = sp(c).edit().putString("muezzin", if (v in listOf("said", "custom")) v else "makkah").remove("adhanUri"); for (k in 0..4) e.remove("adhanUri$k"); e.apply() }
    fun muezzinFile(c: Context): String? = sp(c).getString("muezzinFile", null)
    fun setMuezzinFile(c: Context, u: String) { sp(c).edit().putString("muezzinFile", u).apply(); setMuezzin(c, "custom") }
    fun muezzinRaw(c: Context) = if (muezzin(c) == "said") "adhan_said" else "adhan_makkah"
    /** Fichier choisi par l'utilisatrice (si « custom »), sinon null. */
    fun muezzinUri(c: Context): String? = if (muezzin(c) == "custom") muezzinFile(c) else null
    /** Mosquée favorite choisie : nom et minutes d'iqama après l'adhan (Fajr, Dhuhr, Asr, Maghrib, Isha). */
    fun setIqama(c: Context, name: String, arr: String) = sp(c).edit().putString("iqName", name.take(80)).putString("iqMin", arr.take(60)).apply()
    fun setMosqLoc(c: Context, lat: Double, lng: Double) = sp(c).edit().putFloat("mqLat", lat.toFloat()).putFloat("mqLng", lng.toFloat()).apply()
    fun mosqLat(c: Context) = sp(c).getFloat("mqLat", 0f).toDouble()
    fun mosqLng(c: Context) = sp(c).getFloat("mqLng", 0f).toDouble()
    /** Prières faites à la mosquée (détectées par GPS) : {"2026-12-11":[1,0,1,0,0]} sur 60 jours, gardé sur le téléphone. */
    fun addMosq(c: Context, d: String, j: Int) = runCatching { val o = org.json.JSONObject(sp(c).getString("mqlog", "{}")); val a = o.optJSONArray(d) ?: org.json.JSONArray("[0,0,0,0,0]"); a.put(j, 1); o.put(d, a)
        while (o.length() > 60) o.remove(o.keys().asSequence().sorted().first()); sp(c).edit().putString("mqlog", o.toString()).apply() }
    fun mosqLog(c: Context) = sp(c).getString("mqlog", "{}") ?: "{}"
    fun setMqFlag(c: Context, k: String, v: Boolean) = sp(c).edit().putBoolean("mqf_$k", v).apply()
    fun mqFlag(c: Context, k: String) = sp(c).getBoolean("mqf_$k", false)
    fun setPlaceName(c: Context, n: String) { val p = sp(c); p.edit().putString("plName", n.take(60)).putFloat("plLat", p.getFloat("lat", 0f)).putFloat("plLng", p.getFloat("lng", 0f)).apply() }
    fun placeName(c: Context, def: String) = sp(c).getString("plName", null)?.takeIf { it.isNotBlank() } ?: def
    fun iqName(c: Context) = sp(c).getString("iqName", "") ?: ""
    fun iqMin(c: Context, j: Int): Int = runCatching { org.json.JSONArray(sp(c).getString("iqMin", "[]")).optInt(j, 0) }.getOrDefault(0).coerceIn(0, 90)
    /** Migration 4.5.9 : récitateur des sons = Maher Al-Muaiqly (imam de La Mecque) si l'ancien défaut était resté. */
    /** 4.7.5 : la carte remplace le fond d'écran entier → on rend le fond d'écran d'origine. */
    fun migrate475(c: Context) { if (!sp(c).getBoolean("mig475", false)) { sp(c).edit().putBoolean("mig475", true).apply(); if (on(c, "lockwall", false)) { LockWall.clearWall(c); LockWall.apply(c) } } }
    /** 4.8.6 : notification permanente et carte de l'écran verrouillé activées par défaut */
    fun migrate486(c: Context) { if (!sp(c).getBoolean("mig486", false)) { sp(c).edit().putBoolean("mig486", true).putBoolean("on_lockwall", true).putBoolean("on_ongoing", true).apply(); runCatching { LockWall.apply(c) } } }
    /** 4.9.2 : plus de fond d'écran remplacé — on rend celui d'origine */
    fun migrate492(c: Context) { if (!sp(c).getBoolean("mig492", false)) { sp(c).edit().putBoolean("mig492", true).apply(); runCatching { if (LockWall.photo(c).exists()) { LockWall.photo(c).delete(); LockWall.clearWall(c) } } } }
    fun migrate459(c: Context) { if (!sp(c).getBoolean("mig459", false)) { val r = sp(c).getString("cliprec", null); val e = sp(c).edit().putBoolean("mig459", true); if (r == null || r == "Alafasy_128kbps") e.putString("cliprec", "Maher_AlMuaiqly_64kbps"); e.apply() } }
    fun migrate45(c: Context) { if (!sp(c).getBoolean("mig45", false)) sp(c).edit().putString("snd_rappel", "takbir").putBoolean("mig45", true).apply() }
    fun setEndMin(c: Context, m: Int) = sp(c).edit().putInt("endmin", m.coerceIn(5, 90)).apply()
    fun adhanOnFor(c: Context, k: Int) = sp(c).getBoolean("adhan_s$k", adhanOn(c))
    fun setAdhanOnFor(c: Context, k: Int, on: Boolean) = sp(c).edit().putBoolean("adhan_s$k", on).apply()
    fun setPrayed(c: Context, day: String, p: String, x: Boolean) = sp(c).edit().putString("pday", day).putString("pp", p).putBoolean("px", x).apply()
    /** La prière j (0..4) est-elle déjà cochée aujourd'hui (ou jour d'excuse) ? */
    fun prayedNow(c: Context, j: Int): Boolean { val cal = java.util.Calendar.getInstance(); val k = "${cal.get(java.util.Calendar.YEAR)}-${cal.get(java.util.Calendar.MONTH) + 1}-${cal.get(java.util.Calendar.DAY_OF_MONTH)}"
        if (sp(c).getString("pday", "") != k) return false; if (sp(c).getBoolean("px", false) || on(c, "haid", false)) return true
        return runCatching { org.json.JSONArray(sp(c).getString("pp", "[]")).optInt(j, 0) != 0 }.getOrDefault(false) }
    fun setAdhan(c: Context, on: Boolean) = sp(c).edit().putBoolean("adhan", on).apply()
    fun adhanUri(c: Context): String? = sp(c).getString("adhanUri", null)
    fun setAdhanUri(c: Context, u: String?) = sp(c).edit().putString("adhanUri", u).apply()
    /** Son d'adhan propre à une prière (0=Fajr … 4=Isha), sinon le son général. */
    fun adhanUriFor(c: Context, k: Int): String? = sp(c).getString("adhanUri$k", null) ?: adhanUri(c)
    fun setAdhanUriFor(c: Context, k: Int, u: String?) = sp(c).edit().putString("adhanUri$k", u).apply()
}
