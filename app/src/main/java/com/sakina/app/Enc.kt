package com.sakina.app

import android.content.Context
import java.util.Calendar

/** 5.9.5 : messages d'encouragement variés et adaptés (homme/femme, langue, jour), tous avec source authentique,
 *  et rappels la veille d'un jeûne recommandé (lundi/jeudi, jours blancs, Arafat, Achoura, Ramadan, Chawwal) + suhur en Ramadan. */
object Enc {
    // [fr, en, ar (homme), ar (femme)]
    private val BEFORE = arrayOf(
        arrayOf("« L'œuvre la plus aimée d'Allah : la prière à son heure » (Bukhari 527). Prépare tes ablutions.", "“The deed most beloved to Allah: prayer on time” (Bukhari 527). Get ready with wudu.", "«أحبّ الأعمال إلى الله: الصلاة على وقتها» (البخاري 527). استعدّ بالوضوء.", "«أحبّ الأعمال إلى الله: الصلاة على وقتها» (البخاري 527). استعدّي بالوضوء."),
        arrayOf("Qui fait bien ses ablutions, ses péchés sortent de son corps (Muslim 245). 💧", "Whoever perfects wudu, his sins leave his body (Muslim 245). 💧", "«من توضأ فأحسن الوضوء خرجت خطاياه من جسده» (مسلم 245). 💧", "«من توضأ فأحسن الوضوء خرجت خطاياه من جسده» (مسلم 245). 💧"),
        arrayOf("Comme un fleuve devant ta porte où tu te laves cinq fois par jour (Bukhari 528).", "Like a river at your door in which you bathe five times a day (Bukhari 528).", "كنهر بباب أحدكم يغتسل منه كل يوم خمسًا (البخاري 528). لا تفوّته.", "كنهر بباب إحداكنّ تغتسل منه كل يوم خمسًا (البخاري 528). لا تفوّتيه."),
        arrayOf("La première chose dont on rendra compte : la prière (Tirmidhi 413, sahih).", "The first thing we will be asked about: prayer (Tirmidhi 413, sahih).", "«أول ما يُحاسب به العبد يوم القيامة الصلاة» (الترمذي 413).", "«أول ما يُحاسب به العبد يوم القيامة الصلاة» (الترمذي 413)."),
        arrayOf("« Repose-nous par elle, ô Bilal » (Abu Dawud 4985). La prière est un repos. 🤍", "“Give us rest through it, O Bilal” (Abu Dawud 4985). Prayer is rest. 🤍", "«أرِحنا بها يا بلال» (أبو داود 4985). الصلاة راحة لقلبك. 🤍", "«أرِحنا بها يا بلال» (أبو داود 4985). الصلاة راحة لقلبكِ. 🤍"),
        arrayOf("Les cinq prières effacent ce qui est entre elles (Muslim 233).", "The five prayers expiate what is between them (Muslim 233).", "الصلوات الخمس كفّارة لما بينهنّ (مسلم 233).", "الصلوات الخمس كفّارة لما بينهنّ (مسلم 233)."),
        arrayOf("« Le plus proche du Seigneur, c'est en prosternation : multipliez les dou'as » (Muslim 482).", "“Closest to his Lord is the servant in prostration: make much dua” (Muslim 482).", "«أقرب ما يكون العبد من ربه وهو ساجد، فأكثروا الدعاء» (مسلم 482).", "«أقرب ما يكون العبد من ربه وهو ساجد، فأكثروا الدعاء» (مسلم 482). ادعي في سجودكِ."))
    private val MEN = arrayOf("Qui va à la mosquée matin et soir, Allah lui prépare une demeure au Paradis (Bukhari 662).", "Whoever goes to the mosque morning and evening, Allah prepares a place in Paradise (Bukhari 662).", "«من غدا إلى المسجد أو راح أعدّ الله له نُزُله من الجنة» (البخاري 662).", "")
    private val WOMEN = arrayOf("Ta prière chez toi est pleinement acceptée et récompensée ; garde ton coin de prière. 🌹 (Abu Dawud 570)", "Your prayer at home is fully rewarded; keep your prayer corner. 🌹 (Abu Dawud 570)", "", "صلاتكِ في بيتكِ أجرها عظيم (أبو داود 570). اجعلي لكِ ركنًا للصلاة. 🌹")
    private val ADHAN = arrayOf(
        arrayOf("Réponds à l'appel, puis dis la dou'a après l'adhan (Bukhari 614).", "Answer the call, then say the dua after the adhan (Bukhari 614).", "ردّد مع المؤذن ثم قل دعاء الوسيلة (البخاري 614).", "ردّدي مع المؤذن ثم قولي دعاء الوسيلة (البخاري 614)."),
        arrayOf("La dou'a entre l'adhan et l'iqama n'est pas rejetée (Abu Dawud 521).", "The dua between adhan and iqama is not rejected (Abu Dawud 521).", "الدعاء بين الأذان والإقامة لا يُردّ (أبو داود 521).", "الدعاء بين الأذان والإقامة لا يُردّ (أبو داود 521). ادعي الآن."),
        arrayOf("Prie maintenant, au début du temps : c'est le meilleur. 🤍", "Pray now, at the start of the time: it is best. 🤍", "صلِّ الآن في أول الوقت، فهو الأفضل. 🤍", "صلّي الآن في أول الوقت، فهو الأفضل. 🤍"))
    private fun pick(a: Array<String>, c: Context): String { val f = Store.gender(c) == "f"; return when (Tx.lang(c)) { "fr" -> a[0]; "ar", "ur" -> if (f) a[3].ifEmpty { a[2] } else a[2].ifEmpty { a[3] }; else -> a[1] } }
    private fun day() = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    fun before(c: Context, idx: Int): String { val g = Store.gender(c); val n = Math.floorMod(day() * 5 + idx, BEFORE.size + 1)
        if (n == BEFORE.size) { if (g == "m") return pick(MEN, c); if (g == "f") return pick(WOMEN, c) }
        return pick(BEFORE[Math.floorMod(n, BEFORE.size)], c) }
    fun adhan(c: Context, idx: Int): String = pick(ADHAN[Math.floorMod(day() + idx, ADHAN.size)], c)

    /** Hijri (Umm al-Qura) : [année, mois 1..12, jour] pour la date donnée. */
    fun hijri(cal: Calendar): IntArray = runCatching {
        val ic = android.icu.util.IslamicCalendar(); ic.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        ic.timeInMillis = cal.timeInMillis; intArrayOf(ic.get(android.icu.util.Calendar.YEAR), ic.get(android.icu.util.Calendar.MONTH) + 1, ic.get(android.icu.util.Calendar.DAY_OF_MONTH)) }.getOrElse { intArrayOf(0, 0, 0) }

    /** Raison de jeûner DEMAIN (code) ou null. Priorité : Ramadan > Arafat > Achoura > jours blancs > Chawwal > lundi/jeudi. */
    fun fastReason(tomorrow: Calendar): String? {
        val h = hijri(tomorrow); val m = h[1]; val d = h[2]; if (m == 0) return null
        if (m == 9) return if (d == 1) "ram1" else null          // la veille du 1er Ramadan ; ensuite c'est le suhur
        if (m == 10 && d == 1) return null                         // jour de l'Aïd : interdit
        if (m == 12 && d == 9) return "arafa"
        if (m == 12 && d in 10..13) return null                    // Aïd et jours de Tachriq
        if (m == 1 && (d == 9 || d == 10)) return "ashura"
        if (d in 13..15) return "bid"
        if (m == 10 && d == 2) return "shawwal"
        return when (tomorrow.get(Calendar.DAY_OF_WEEK)) { Calendar.MONDAY -> "mon"; Calendar.THURSDAY -> "thu"; else -> null }
    }
    fun isRamadan(cal: Calendar) = hijri(cal)[1] == 9

    fun fastEve(c: Context, why: String): Pair<String, String> { val f = Store.gender(c) == "f"; val ar = Tx.lang(c) in setOf("ar", "ur"); val fr = Tx.lang(c) == "fr"
        val suh = if (ar) "«تسحّروا فإن في السحور بركة» (البخاري 1923). " + (if (f) "انوي الصيام من الليل." else "انوِ الصيام من الليل.") else if (fr) "« Prenez le suhur, il contient une bénédiction » (Bukhari 1923). Fais l'intention dès ce soir." else "“Take suhur, there is blessing in it” (Bukhari 1923). Make the intention tonight."
        return when (why) {
            "mon", "thu" -> { val dn = if (why == "mon") (if (ar) "الاثنين" else if (fr) "lundi" else "Monday") else (if (ar) "الخميس" else if (fr) "jeudi" else "Thursday")
                (if (ar) "🌙 غدًا $dn: يوم صيام سنّة" else if (fr) "🌙 Demain $dn : jeûne sunna" else "🌙 Tomorrow is $dn: sunnah fast") to
                ((if (ar) "«تُعرض الأعمال يوم الاثنين والخميس، فأحبّ أن يُعرض عملي وأنا صائم» (الترمذي 747). " else if (fr) "« Les œuvres sont présentées lundi et jeudi ; j'aime que mes œuvres soient présentées alors que je jeûne » (Tirmidhi 747). " else "“Deeds are presented on Monday and Thursday; I love that mine are presented while I fast” (Tirmidhi 747). ") + suh) }
            "bid" -> (if (ar) "🌕 غدًا من الأيام البيض" else if (fr) "🌕 Demain : un des jours blancs (13-14-15)" else "🌕 Tomorrow: one of the white days") to
                ((if (ar) "«صيام ثلاثة أيام من كل شهر صيام الدهر كله» (البخاري 1979). " else if (fr) "« Jeûner trois jours chaque mois équivaut à jeûner toute l'année » (Bukhari 1979). " else "“Fasting three days each month is like fasting all year” (Bukhari 1979). ") + suh)
            "arafa" -> (if (ar) "🕋 غدًا يوم عرفة" else if (fr) "🕋 Demain : le jour de 'Arafat" else "🕋 Tomorrow: the day of Arafah") to
                ((if (ar) "«صيام يوم عرفة أحتسب على الله أن يكفّر السنة التي قبله والتي بعده» (مسلم 1162). " else if (fr) "Son jeûne efface les péchés de l'année passée et de l'année à venir (Muslim 1162). " else "Its fast expiates the past year and the coming year (Muslim 1162). ") + suh)
            "ashura" -> (if (ar) "🌙 غدًا صيام عاشوراء" else if (fr) "🌙 Demain : jeûne de 'Achoura" else "🌙 Tomorrow: Ashura fast") to
                ((if (ar) "«صيام يوم عاشوراء أحتسب على الله أن يكفّر السنة التي قبله» (مسلم 1162)، ويُستحب صيام التاسع معه (مسلم 1134). " else if (fr) "Il efface les péchés de l'année passée (Muslim 1162) ; on jeûne aussi le 9 (Muslim 1134). " else "It expiates the past year (Muslim 1162); fast the 9th too (Muslim 1134). ") + suh)
            "shawwal" -> (if (ar) "🌙 صيام ستّ من شوال" else if (fr) "🌙 Les six jours de Chawwal" else "🌙 Six days of Shawwal") to
                ((if (ar) "«من صام رمضان ثم أتبعه ستًّا من شوال كان كصيام الدهر» (مسلم 1164). " + (if (f) "وقدّمي قضاء رمضان إن استطعتِ." else "") else if (fr) "« Qui jeûne Ramadan puis six jours de Chawwal, c'est comme s'il avait jeûné toute l'année » (Muslim 1164)." else "“Whoever fasts Ramadan then six of Shawwal, it is like fasting all year” (Muslim 1164).") + " " + suh)
            else -> (if (ar) "🌙 غدًا أول رمضان" else if (fr) "🌙 Demain : premier jour de Ramadan" else "🌙 Tomorrow: first day of Ramadan") to
                ((if (ar) "«من صام رمضان إيمانًا واحتسابًا غُفر له ما تقدّم من ذنبه» (البخاري 38). " else if (fr) "« Qui jeûne Ramadan avec foi et espoir de récompense, ses péchés passés sont pardonnés » (Bukhari 38). " else "“Whoever fasts Ramadan with faith and hope, his past sins are forgiven” (Bukhari 38). ") + suh)
        } }
    fun suhoor(c: Context): Pair<String, String> { val ar = Tx.lang(c) in setOf("ar", "ur"); val fr = Tx.lang(c) == "fr"; val f = Store.gender(c) == "f"
        return (if (ar) "🍽️ وقت السحور" else if (fr) "🍽️ C'est l'heure du suhur" else "🍽️ Suhur time") to
            (if (ar) "«تسحّروا فإن في السحور بركة» (البخاري 1923)، وأخّر السحور (البخاري 1921). " + (if (f) "ادعي، فهذا وقت النزول الإلهي (البخاري 1145)." else "ادعُ، فهذا وقت النزول الإلهي (البخاري 1145).")
             else if (fr) "« Prenez le suhur, il contient une bénédiction » (Bukhari 1923). Fais des dou'as : Allah descend au dernier tiers de la nuit (Bukhari 1145)."
             else "“Take suhur, there is blessing in it” (Bukhari 1923). Make dua: Allah descends in the last third of the night (Bukhari 1145).") }
}
