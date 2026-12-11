package com.sakina.app

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Une seule voix de lecture, choisie dans les paramètres, appliquée partout (pages, dou'as, rappels). */
object Voice {
    fun rate(c: Context): Float = (Store.sp(c).getString("ttsRate", "0.85") ?: "0.85").toFloatOrNull()?.coerceIn(0.5f, 1.5f) ?: 0.85f
    fun setRate(c: Context, r: String) { val f = r.toFloatOrNull() ?: return; Store.sp(c).edit().putString("ttsRate", f.coerceIn(0.5f, 1.5f).toString()).apply() }
    fun name(c: Context): String = Store.sp(c).getString("ttsVoice", "") ?: ""
    fun setName(c: Context, n: String) = Store.sp(c).edit().putString("ttsVoice", n.take(200)).apply()

    /** Applique langue + voix choisie (si elle parle cette langue) + vitesse. Renvoie le résultat de setLanguage. */
    fun apply(c: Context, e: TextToSpeech, loc: Locale): Int {
        val r = e.setLanguage(loc)
        val n = name(c)
        if (n.isNotEmpty()) runCatching { e.voices?.firstOrNull { it.name == n && it.locale.language == loc.language }?.let { e.voice = it } }
        e.setSpeechRate(rate(c))
        return r
    }

    fun list(e: TextToSpeech): String {
        val vs = runCatching { e.voices?.toList() }.getOrNull() ?: emptyList()
        return vs.filter { it.locale.language in setOf("ar", "fr", "en") && !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            .sortedWith(compareBy({ it.locale.language != "ar" }, { it.locale.toString() }, { it.name }))
            .joinToString(",", "[", "]") { v ->
                val esc = { s: String -> s.replace("\\", "\\\\").replace("\"", "\\\"") }
                "{\"n\":\"${esc(v.name)}\",\"l\":\"${esc(v.locale.toString())}\",\"q\":${v.quality},\"net\":${v.isNetworkConnectionRequired}}"
            }
    }
}
