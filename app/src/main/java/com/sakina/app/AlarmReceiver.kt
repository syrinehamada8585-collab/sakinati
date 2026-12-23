package com.sakina.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import java.util.Calendar
import android.content.Intent
import android.app.Notification

/** Notifications courtes + adhan sonore. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == "QADA_DONE") { qadaDone(c, i.getStringExtra("t") ?: return); return }
        if (i.action == "PRAYED") { val j = i.getIntExtra("j", -1); val cal = java.util.Calendar.getInstance()
            val key = "${cal.get(java.util.Calendar.YEAR)}-${cal.get(java.util.Calendar.MONTH) + 1}-${cal.get(java.util.Calendar.DAY_OF_MONTH)}"
            Store.addPrayed(c, key, j, i.getIntExtra("v", 1)); runCatching { c.startService(Intent(c, AdhanService::class.java).setAction("STOP")) }
            (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(i.getIntExtra("id", 0))
            // Juste après « j'ai prié » : les adhkar après la prière (Muslim 591, 593, 597).
            if (Store.on(c, "badk", true)) runCatching { val (bt, bb) = when (Tx.lang(c)) {
                "fr" -> "🤲 Adhkar après la prière" to "Astaghfirullah ×3 · « Allahumma anta-s-salām… » (Muslim 591) · SubḥānAllāh 33, Al-ḥamdu lillāh 33, Allāhu akbar 33 (Muslim 597). Touche pour la liste à cocher."
                "ar", "ur" -> "🤲 أذكار بعد الصلاة" to "أستغفر الله ×3 · «اللهم أنت السلام ومنك السلام…» (مسلم 591) · سبحان الله 33، الحمد لله 33، الله أكبر 33 (مسلم 597). اضغط لقائمة الأذكار."
                else -> "🤲 Adhkar after prayer" to "Astaghfirullah ×3 · “Allahumma anta-s-salam…” (Muslim 591) · SubhanAllah 33, Alhamdulillah 33, Allahu akbar 33 (Muslim 597). Tap for the checklist." }
                notify(c, bt, bb, "doux", "#badk", null, null, null, null, "badk", -1) }
            return }
        if (i.action == "MUTE_KIND") { val k = i.getStringExtra("k") ?: return; if (k in setOf("eau", "tasbih", "dhikr", "sadaqa")) Store.setOn(c, k, false)
            runCatching { c.startService(Intent(c, AdhanService::class.java).setAction("STOP")) }
            (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(i.getIntExtra("id", 0)); Scheduler.scheduleNext(c); return }
        if (i.action == "LATER") { val j = i.getIntExtra("j", 0); (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(i.getIntExtra("id", 0))
            runCatching { val am = c.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager; val pi = PendingIntent.getBroadcast(c, 9600 + j, Intent(c, AlarmReceiver::class.java).putExtra("kind", "pcheck").putExtra("idx", j), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 20 * 60000L, pi) }; return }
        if (i.action == "PIN_NEXT") { runCatching { val m = android.appwidget.AppWidgetManager.getInstance(c); val cn = android.content.ComponentName(c, PrayerWidget::class.java)
            AyahWidget.updateAll(c); if (m.getAppWidgetIds(cn).isEmpty() && android.os.Build.VERSION.SDK_INT >= 26 && m.isRequestPinAppWidgetSupported) m.requestPinAppWidget(cn, null, null) }; return }
        if (i.action == "QADA_LATER") { (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(i.getIntExtra("id", 0)); return }
        val kind0 = i.getStringExtra("kind") ?: return; val idx = i.getIntExtra("idx", 0)
        if (kind0 == "wref") { val pr = goAsync(); MosqGps.freshPlace(c) { runCatching { Scheduler.scheduleNext(c); PrayerWidget.updateAll(c) }; runCatching { pr.finish() } } }
        val haid = Store.on(c, "haid", false) && (kind0 == "adhan" || kind0 == "before")
        if (haid && kind0 == "before") { Scheduler.scheduleNext(c); return }
        if ((kind0 == "endsoon" || kind0 == "pcheck" || kind0 == "plate" || kind0 == "iqama") && Store.prayedNow(c, idx)) { Scheduler.scheduleNext(c); return }
        if (kind0 == "mq1" || kind0 == "mq2") { val pr = goAsync(); val cal = java.util.Calendar.getInstance()
            val key = "${cal.get(java.util.Calendar.YEAR)}-${cal.get(java.util.Calendar.MONTH) + 1}-${cal.get(java.util.Calendar.DAY_OF_MONTH)}"
            MosqGps.here(c) { near ->
                runCatching {
                    if (kind0 == "mq1") Store.setMqFlag(c, "$key-$idx", near)
                    else if (near && Store.mqFlag(c, "$key-$idx")) {
                        Store.addPrayed(c, key, idx, 1); Store.addMosq(c, key, idx)
                        val pn = Tx.prayer(c, listOf(0, 2, 3, 4, 5).getOrElse(idx) { 0 })
                        val (tt, bb) = when (Tx.lang(c)) { "fr" -> "🕌 $pn à la mosquée, qu'Allah l'accepte" to "Noté dans ton bilan. « La prière en groupe vaut 27 fois la prière seul » (Bukhari 645)"
                            "ar", "ur" -> "🕌 صلّيت $pn في المسجد، تقبّل الله" to "سُجّلت في حصيلتك. «صلاة الجماعة تفضل صلاة الفذّ بسبع وعشرين درجة» (البخاري 645)"
                            else -> "🕌 $pn at the mosque, may Allah accept it" to "Saved in your report. \"Prayer in congregation is 27 times better than alone\" (Bukhari 645)" }
                        notify(c, tt, bb, "doux", "#disc")
                    }
                }
                Scheduler.scheduleNext(c); pr.finish()
            }
            return }
        if (kind0 == "upd") { val pr = goAsync(); Thread { val n = runCatching { Updater.fetch(c) }.getOrDefault(0)
            if (n > 0) runCatching { notify(c, if (Tx.lang(c) in setOf("ar", "ur")) "⬆️ تحديث سكينتي جاهز" else "⬆️ Mise à jour Sakinati prête", if (Tx.lang(c) in setOf("ar", "ur")) "اضغط ثم «تحميل»" else "Touche puis « Télécharger »", "doux", "#upd") }
            Scheduler.scheduleNext(c); pr.finish() }.start(); return }
        if (kind0 == "calsync") { val pr = goAsync(); Thread { runCatching { CalSync.sync(c) }; Scheduler.scheduleNext(c); pr.finish() }.start(); return }
        if (kind0 == "lockwall") { LockWall.apply(c); Scheduler.scheduleNext(c); return }
        val kind = if (haid) "haid" else kind0
        if (kind == "wref") { AyahWidget.updateAll(c); if (Store.on(c, "lockwall", true)) runCatching { LockWall.apply(c) }; Scheduler.scheduleNext(c); return }
        if (kind == "dua") { showDua(c, idx); Scheduler.scheduleNext(c); return }
        val fr = Store.NAMES_FR.getOrElse(idx) { "" }; val ar = Store.NAMES_AR.getOrElse(idx) { "" }
        val pn = Tx.prayer(c, idx); fun t(k: String, d: String) = Tx.t(c, k) ?: d
        val (title, text, ch) = when (kind) {
            "before" -> Triple("🕌 " + t("before", "%p dans 15 min").replace("%p", pn), Enc.before(c, idx), "doux")
            "adhan" -> Triple("اللَّهُ أَكْبَرُ · $pn", t("now", "C'est l'heure de la prière") + " · $ar\n" + Enc.adhan(c, idx), "adhan")
            "fastEve" -> { val tm = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 1) }; val w = Enc.fastReason(tm) ?: "mon"; val (a1, b1) = Enc.fastEve(c, w); Triple(a1, b1, "doux") }
            "suhoor" -> { val (a1, b1) = Enc.suhoor(c); Triple(a1, b1, "doux") }
            "muh" -> { val f = Store.gender(c) == "f"; when (Tx.lang(c)) {
                "ar", "ur" -> Triple("🌙 محاسبة المساء", if (f) "دقيقتان قبل النوم: ماذا قدّمتِ اليوم؟ وعلى أيّ نعمة تشكرين الله؟ (الحشر 18)" else "دقيقتان قبل النوم: ماذا قدّمتَ اليوم؟ وعلى أيّ نعمة تشكر الله؟ (الحشر 18)", "doux")
                "fr" -> Triple("🌙 Bilan du soir", "Deux minutes avant de dormir : qu'as-tu fait de bien aujourd'hui, et pour quel bienfait remercies-tu Allah ? (Coran 59:18)", "doux")
                else -> Triple("🌙 Evening reflection", "Two minutes before sleep: what good did you do today, and which blessing are you thankful for? (Quran 59:18)", "doux") } }
            "endsoon" -> { val p2 = Tx.prayer(c, listOf(0, 2, 3, 4, 5).getOrElse(idx) { 0 }); Triple(t("endT", "⏳ %p se termine dans 20 min").replace("%p", p2).replace("20", Store.endMin(c).toString()), t("endB", "Tu n'as pas encore coché %p : prie-la maintenant, à l'heure. 🤍").replace("%p", p2), "doux") }
            "adhkarM" -> Triple(t("adM", "☀️ Adhkar du matin"), t("heart", "5 minutes pour votre cœur"), "doux")
            "adhkarE" -> Triple(t("adE", "🌙 Adhkar du soir"), t("heart", "5 minutes pour votre cœur"), "doux")
            "occ" -> runCatching { val o = org.json.JSONArray(Store.occasions(c)).getJSONObject(idx); Triple(o.getString("title"), o.getString("body"), "doux") }.getOrElse { Triple("📅 Sakinati", t("occ", "Une occasion approche"), "doux") }
            "eau" -> Triple(t("eau", "💧 Un verre d'eau"), Tx.t(c, "eauB") ?: WATER[Math.floorMod(idx, WATER.size)], "doux")
            "tasbih" -> Triple(t("tasb", "📿 Un moment de tasbih"), Tx.t(c, "tasbB") ?: TASBIH[Math.floorMod(idx, TASBIH.size)], "doux")
            "haid" -> { val hd = Store.haidDay(c); val tt = t("haidT", "🌸 %p · un moment de dhikr").replace("%p", pn) + if (hd > 0) " · " + (Tx.t(c, "haidD") ?: hdDay(c)).replace("%n", hd.toString()) else ""
                Triple(tt, haidMsg2(c, idx) ?: haidMsg(c, idx * 7 + java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)), "doux") }
            "duha" -> when (Tx.lang(c)) { "fr" -> Triple("☀️ C'est l'heure de Duha", "2 rak'as suffisent comme aumône pour chacune de tes articulations (Muslim 720). Meilleur moment : quand la chaleur monte (Muslim 748).", "doux")
                "ar", "ur" -> Triple("☀️ وقت صلاة الضحى", "ركعتان من الضحى تجزئان عن صدقة كل مفصل (مسلم 720)، وأفضلها حين يشتد الحر (مسلم 748).", "doux")
                else -> Triple("☀️ Time for Duha", "2 rak'as suffice as charity for each of your joints (Muslim 720). Best when the heat rises (Muslim 748).", "doux") }
            "witr" -> when (Tx.lang(c)) { "fr" -> Triple("✨ N'oublie pas le Witr", "« Faites du witr votre dernière prière de la nuit » (Bukhari 998). Si tu crains de ne pas te réveiller, prie-le avant de dormir (Muslim 755).", "doux")
                "ar", "ur" -> Triple("✨ لا تنسَ الوتر", "«اجعلوا آخر صلاتكم بالليل وترًا» (البخاري 998)، ومن خاف ألا يقوم آخر الليل فليوتر قبل أن ينام (مسلم 755).", "doux")
                else -> Triple("✨ Don't forget Witr", "“Make witr your last prayer of the night” (Bukhari 998). If you fear not waking, pray it before sleeping (Muslim 755).", "doux") }
            "iftar" -> when (Tx.lang(c)) { "fr" -> Triple("🌙 Iftar dans 5 min", "Dou'a de la rupture : « Dhahaba-ẓ-ẓamaʾ, wa-btallati-l-ʿurūq, wa thabata-l-ajru in shāʾ Allāh » (Abu Dawud 2357). Le jeûneur a une invocation non rejetée (Ibn Majah 1753).", "doux")
                "ar", "ur" -> Triple("🌙 الإفطار بعد 5 دقائق", "دعاء الإفطار: «ذَهَبَ الظَّمَأُ، وَابْتَلَّتِ الْعُرُوقُ، وَثَبَتَ الْأَجْرُ إِنْ شَاءَ اللَّهُ» (أبو داود 2357). وللصائم عند فطره دعوة لا تُرد (ابن ماجه 1753).", "doux")
                else -> Triple("🌙 Iftar in 5 min", "Iftar dua: “Dhahaba-z-zama', wabtallati-l-'uruq, wa thabata-l-ajru in sha' Allah” (Abu Dawud 2357). The fasting person has a dua that is not rejected (Ibn Majah 1753).", "doux") }
            "haidChk" -> { val hd = Store.haidDay(c); Triple(haidChkT(c) + if (hd > 0) " · " + (Tx.t(c, "haidD") ?: hdDay(c)).replace("%n", hd.toString()) else "", haidChkB(c), "doux") }
            "dhikr" -> { val d = DHIKR[Math.floorMod(idx, DHIKR.size)]; val m = when (Tx.lang(c)) { "fr" -> d[1]; "ar", "ur" -> d[3]; else -> d[2] }
                Triple(t("dhT", "📿 Un instant de dhikr") + " · " + d[0], "$m (${d[4]})", "doux") }
            "jum" -> { val m = Store.gender(c) == "m"; when (Tx.lang(c)) {
                "fr" -> if (m) Triple("🕌 Jumuʿa aujourd'hui", "Ghusl, parfum, va tôt à la mosquée et écoute le sermon (Coran 62:9 · Bukhari 877, 881)", "doux") else Triple("🌹 Vendredi béni", "Sourate Al-Kahf et beaucoup de prières sur le Prophète ﷺ (Hakim 3392 · Abu Dawud 1047)", "doux")
                "ar", "ur" -> if (m) Triple("🕌 اليوم الجمعة", "اغتسل وتطيّب وبكّر إلى المسجد وأنصت للخطبة (الجمعة 9 · البخاري 877، 881)", "doux") else Triple("🌹 جمعة مباركة", "سورة الكهف والإكثار من الصلاة على النبي ﷺ (الحاكم 3392 · أبو داود 1047)", "doux")
                else -> if (m) Triple("🕌 Jumuʿa today", "Ghusl, perfume, go early to the mosque and listen to the sermon (Quran 62:9 · Bukhari 877, 881)", "doux") else Triple("🌹 Blessed Friday", "Surah Al-Kahf and many prayers upon the Prophet ﷺ (Hakim 3392 · Abu Dawud 1047)", "doux") } }
            "sadaqa" -> { val d = SADAQA[Math.floorMod(idx, SADAQA.size)]; Triple(t("sdT", "🤲 Ta sadaqa de la semaine"), when (Tx.lang(c)) { "fr" -> d[0]; "ar", "ur" -> d[2]; else -> d[1] }, "doux") }
            "qadaP" -> Triple(t("qadaP", "🕌 %n prière(s) à rattraper").replace("%n", Store.qadaPray(c).toString()), t("qadaPB", QADAP[Math.floorMod(idx, QADAP.size)]), "doux")
            "qada" -> Triple(t("qada", "🌙 Jeûne à rattraper : %n jour(s)").replace("%n", Store.qadaLeft(c).toString()), (Tx.t(c, "qadaB2") ?: QADA[Math.floorMod(idx, QADA.size)]) + (Store.ramadanDays(c).let { if (it in 1..400) "\n" + t("ram", "Ramadan dans %n jours.").replace("%n", it.toString()) else "" }), "doux")
            else -> Triple(t("quran", "📖 Coran : votre page du jour"), t("khatma", "Continuez votre khatma"), "doux")
        }
        val typ = when (kind) { "eau" -> "eau"; "tasbih", "dhikr" -> "tasbih"; "qada", "qadaP" -> "qada"; "haid", "haidChk", "iftar", "duha", "witr", "sadaqa", "fastEve", "suhoor", "muh" -> "dua"; else -> null }
        val say = if (!Store.on(c, "voice", true)) null else when (kind) {
            "before" -> "بقيت ربع ساعة على صلاة $ar، استعدّ بالوضوء"
            "adhkarM" -> "حان وقت أذكار الصباح، خمس دقائق لقلبك"
            "adhkarE" -> "حان وقت أذكار المساء، خمس دقائق لقلبك"
            "quran" -> "حان وقت وردك من القرآن الكريم"
            "eau" -> "بسم الله، اشرب كوبًا من الماء"
            "tasbih" -> "سبحان الله وبحمده، سبحان الله العظيم"
            "qada" -> "تذكير بقضاء الصيام، يسّر الله لك"
            "qadaP" -> "تذكير بقضاء الصلاة، تقبّل الله منك"
            "haid" -> "اللهم صلّ وسلّم على نبينا محمد"
            "occ" -> "مناسبة إسلامية غدًا، استعدّ لها"
            else -> null }
        val art: Pair<String, String>? = when (kind) {
            "dhikr" -> DHIKR[Math.floorMod(idx, DHIKR.size)].let { it[0] to it[4] }
            "adhan" -> "اللَّهُ أَكْبَرُ اللَّهُ أَكْبَرُ\nحَيَّ عَلَى الصَّلَاةِ" to ("صلاة " + ar)
            "occ" -> runCatching { val o = org.json.JSONArray(Store.occasions(c)).getJSONObject(idx); o.optString("ar").takeIf { it.isNotBlank() }?.let { it to o.optString("src") } }.getOrNull()
            else -> null }
        if (kind == "endsoon") { notify(c, title, text, "doux", "", null, null, listOf("p${idx}" to t("prayed", "✅ J'ai prié")), null, "endsoon", idx); Scheduler.scheduleNext(c); return }
        if (kind == "iqama") { val p2 = Tx.prayer(c, listOf(0, 2, 3, 4, 5).getOrElse(idx) { 0 })
            notify(c, t("iqT", "🕌 Iqama de %p dans 10 min").replace("%p", p2), t("iqB", "À %m. Fais tes ablutions et pars à la mosquée. 🤍").replace("%m", Store.iqName(c)), "doux", "", null, null, null, null, "iqama", idx); Scheduler.scheduleNext(c); return }
        if (kind == "pcheck" || kind == "plate") { val p2 = Tx.prayer(c, listOf(0, 2, 3, 4, 5).getOrElse(idx) { 0 })
            val tt = if (kind == "pcheck") t("pcT", "🕌 As-tu prié %p ?").replace("%p", p2) else t("plT", "🕌 %p n'est pas encore notée").replace("%p", p2)
            val bb = if (kind == "pcheck") t("pcB", "Note ta prière : ton suivi reste juste et t'encourage. 🤍") else t("plB", "Le temps est fini. Si tu l'as priée, note-la ; sinon prie-la maintenant (qada).")
            val ac = if (kind == "pcheck") listOf("p${idx}" to t("onTime", "✅ À l'heure"), "l${idx}" to t("later", "⏰ Rappelle-moi plus tard")) else listOf("p${idx}" to t("onTime", "✅ À l'heure"), "q${idx}" to t("late", "⏰ Après le temps (qada)"))
            notify(c, tt, bb, "doux", "", null, null, ac, null, "endsoon", idx); Scheduler.scheduleNext(c); return }
        val acts = when (kind) { "qada" -> listOf("f" to t("doneF", "✅ J'ai jeûné aujourd'hui")); "qadaP" -> listOf("p" to t("doneP", "✅ J'en ai rattrapé une")); else -> null }
        notify(c, title, text, ch, (if (kind == "adhkarM") "#matin" else if (kind == "adhkarE") "#soir" else if (kind == "qada") "#qada" else if (kind == "occ") "#occ" else if (kind == "tasbih") "#tasbih" else if (kind == "qadaP") "#qadap" else if (kind == "haid") "#haid" else if (kind == "haidChk") "#ghusl" else if (kind == "muh") "#muh" else ""), typ, say, acts, art, kind, listOf(0, 2, 3, 4, 5).indexOf(idx))
        if (kind == "adhan" && Store.adhanOnFor(c, listOf(0, 2, 3, 4, 5).indexOf(idx).coerceAtLeast(0))) when (Store.adhanStyleFor(c, listOf(0, 2, 3, 4, 5).indexOf(idx).coerceAtLeast(0))) { "full" -> AdhanService.start(c, title, listOf(0, 2, 3, 4, 5).indexOf(idx)); "none" -> {}; else -> AdhanService.startSound(c, title, "takbir") }
        Scheduler.scheduleNext(c)
    }

    private val DUAS = arrayOf(
        "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ" to "Seigneur, accorde-nous le bien ici-bas et dans l'au-delà, et protège-nous du Feu. (2:201)",
        "رَبِّ اشْرَحْ لِي صَدْرِي وَيَسِّرْ لِي أَمْرِي" to "Seigneur, ouvre-moi ma poitrine et facilite-moi ma tâche. (20:25-26)",
        "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي" to "Ô Allah, Tu pardonnes et Tu aimes le pardon, alors pardonne-moi. (At-Tirmidhi)",
        "يَا مُقَلِّبَ الْقُلُوبِ ثَبِّتْ قَلْبِي عَلَى دِينِكَ" to "Ô Toi qui retournes les cœurs, affermis mon cœur sur Ta religion. (At-Tirmidhi)",
        "رَبِّ زِدْنِي عِلْمًا" to "Seigneur, accrois mon savoir. (20:114)",
        "حَسْبِيَ اللَّهُ لَا إِلَهَ إِلَّا هُوَ عَلَيْهِ تَوَكَّلْتُ" to "Allah me suffit, nul dieu sauf Lui ; en Lui je place ma confiance. (9:129)",
        "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ" to "Ô Allah, aide-moi à me souvenir de Toi, à Te remercier et à bien T'adorer. (Abu Dawud)",
        "لَا إِلَهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ" to "Nul dieu sauf Toi, gloire à Toi ; j'ai été parmi les injustes. (21:87)",
        "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْهُدَى وَالتُّقَى وَالْعَفَافَ وَالْغِنَى" to "Ô Allah, je Te demande la guidée, la piété, la chasteté et la suffisance. (Muslim)",
        "رَبِّ إِنِّي لِمَا أَنْزَلْتَ إِلَيَّ مِنْ خَيْرٍ فَقِيرٌ" to "Seigneur, j'ai grand besoin du bien que Tu feras descendre vers moi. (28:24)",
        "رَبَّنَا لَا تُزِغْ قُلُوبَنَا بَعْدَ إِذْ هَدَيْتَنَا" to "Seigneur, ne laisse pas dévier nos cœurs après nous avoir guidés. (3:8)",
        "يَا حَيُّ يَا قَيُّومُ بِرَحْمَتِكَ أَسْتَغِيثُ" to "Ô Vivant, ô Subsistant, c'est Ta miséricorde que j'implore. (An-Nasa'i)")

    private val DUAS_AR = arrayOf("دعاء من القرآن · البقرة 201", "دعاء موسى عليه السلام · طه 25-26", "دعاء ليلة القدر · الترمذي 3513", "دعاء النبي ﷺ · الترمذي 2140", "دعاء من القرآن · طه 114", "التوكل على الله · التوبة 129", "وصية النبي ﷺ لمعاذ · أبو داود 1522", "دعاء يونس عليه السلام · الأنبياء 87", "دعاء النبي ﷺ · مسلم 2721", "دعاء موسى عليه السلام · القصص 24", "دعاء الراسخين في العلم · آل عمران 8", "دعاء النبي ﷺ · النسائي (السنن الكبرى)")
    private val DUAS_EN = arrayOf("Our Lord, give us good in this world and the Hereafter, and protect us from the Fire. (2:201)", "My Lord, expand my chest and ease my task for me. (20:25-26)", "O Allah, You pardon and love pardon, so pardon me. (At-Tirmidhi)", "O Turner of hearts, keep my heart firm on Your religion. (At-Tirmidhi)", "My Lord, increase me in knowledge. (20:114)", "Allah is sufficient for me; there is no god but Him; in Him I trust. (9:129)", "O Allah, help me remember You, thank You and worship You well. (Abu Dawud)", "There is no god but You, glory be to You; I was among the wrongdoers. (21:87)", "O Allah, I ask You for guidance, piety, chastity and sufficiency. (Muslim)", "My Lord, I am in need of whatever good You send down to me. (28:24)", "Our Lord, do not let our hearts deviate after You have guided us. (3:8)", "O Ever-Living, O Sustainer, by Your mercy I seek help. (An-Nasa'i)")
    /** Doua affichée en entier sur l'écran (aussi sur l'écran de verrouillage). */
    private fun showDua(c: Context, idx: Int) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val duaSnd = Store.sound(c, "dua"); val viaPlayer = Store.alarmMode(c) || duaSnd.startsWith("coran_") || duaSnd == "reveil"
        val duaCh = if (viaPlayer) silentChannel(c) else channelFor(c, duaSnd)
        if (viaPlayer) AdhanService.startSound(c, Tx.t(c, "duaT") ?: "Doua", duaSnd)
        val di = Math.floorMod(idx, DUAS.size); val ar = DUAS[di].first
        val fr = when (Tx.lang(c)) { "fr" -> DUAS[di].second; "ar", "ur" -> DUAS_AR[di]; else -> DUAS_EN[di] }
        val open = PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val nb = Notification.Builder(c, duaCh).setSmallIcon(R.drawable.ic_sakina).setContentTitle("🤲 $ar").setContentText(fr)
            .setContentIntent(open).setAutoCancel(true).setColor(0xFF0E4A37.toInt()).setVisibility(Notification.VISIBILITY_PUBLIC)
        val art = runCatching { CardArt.render(ar, "Sakinati · سكينتي") }.getOrNull()
        if (art != null && Store.style(c) == "riche") nb.setLargeIcon(art).setStyle(Notification.BigPictureStyle().bigPicture(art).bigLargeIcon(null as android.graphics.Bitmap?).setSummaryText(fr))
        else nb.setStyle(Notification.BigTextStyle().bigText("$ar\n\n$fr"))
        val n = nb.build()
        runCatching { nm.notify(7000 + Math.floorMod(idx, 1000), n) }
    }

    private val WATER = arrayOf("Le Prophète ﷺ buvait en trois gorgées, assis, en disant Bismillah. 🤍", "Ton corps est un dépôt confié : prends-en soin. Bois maintenant.", "Bismillah… et Al-ḥamdu lillāh après avoir bu.", "Un verre d'eau pour garder l'énergie jusqu'à la prochaine prière.")
    private val TASBIH = arrayOf("سُبْحَانَ اللَّهِ وَبِحَمْدِهِ ×100 : tes péchés effacés, même comme l'écume de la mer (Bukhari).", "Deux paroles légères sur la langue, lourdes dans la balance : سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ", "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ : un trésor du Paradis.", "2 minutes de dhikr : le cœur trouve la paix (13:28).")
    private val QADA = arrayOf("Jeûne demain pour rattraper : un pas de plus avant Ramadan, in shā' Allāh. 💪", "La dette envers Allah mérite le plus d'être acquittée (Bukhari). Un jour à la fois.", "Demain lundi ou jeudi ? Double bénéfice : rattrapage + jour où les œuvres sont présentées.", "ʿAïcha rattrapait ses jours en Chaʿban : tu peux le faire aussi, doucement. 🌙")
    private val QADAP = arrayOf("Rattrape-en une maintenant avec ton Isha : petit à petit, Allah aime la constance. 🤍", "La dette envers Allah mérite le plus d'être acquittée (Bukhari 1953). Une prière ce soir ?", "Chaque prière rattrapée est un pas vers la paix du cœur. Une seule ce soir suffit. 🌙")
    /** Pendant les jours d'excuse : pas de prière, mais le lien avec Allah continue (dhikr, salawat, écoute du Coran). */
    private val HAID = arrayOf("Pas de prière aujourd'hui, mais ton cœur reste relié : dis اللهم صلّ على محمد ×10. 🤍",
        "Écoute quelques versets : le Prophète ﷺ récitait le Coran la tête posée sur les genoux de ʿAïcha pendant ses règles (Bukhari 297).",
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ ×100 : tes péchés sont effacés (Bukhari 6405). Le dhikr est permis à tout moment.",
        "Une invocation sincère maintenant : Allah répond à celui qui L'invoque (40:60).",
        "أَسْتَغْفِرُ اللَّهَ ×100, comme le Prophète ﷺ chaque jour (Muslim 2702).",
        "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ : un trésor du Paradis (Bukhari 4205).")
    private val HAID_AR = arrayOf("لا صلاة عليكِ اليوم، لكن قلبكِ موصول: قولي اللهم صلّ على محمد عشرًا 🤍",
        "استمعي إلى آيات: كان النبي ﷺ يقرأ القرآن ورأسه في حجر عائشة وهي حائض (البخاري 297).",
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ مئة مرة: حُطّت خطاياكِ (البخاري 6405)، والذكر مشروع في كل حال.",
        "دعوة صادقة الآن: ﴿ادعوني أستجب لكم﴾ (غافر 60).",
        "أستغفر الله مئة مرة، كما كان النبي ﷺ يفعل كل يوم (مسلم 2702).",
        "لا حول ولا قوة إلا بالله: كنز من كنوز الجنة (البخاري 4205).")
    private val HAID_EN = arrayOf("No prayer today, but your heart stays connected: say اللهم صلّ على محمد ×10. 🤍",
        "Listen to a few verses: the Prophet ﷺ recited Quran with his head in ʿAisha's lap during her period (Bukhari 297).",
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ ×100: your sins are erased (Bukhari 6405). Dhikr is allowed at all times.",
        "A sincere dua now: Allah answers whoever calls upon Him (40:60).",
        "أَسْتَغْفِرُ اللَّهَ ×100, as the Prophet ﷺ did every day (Muslim 2702).",
        "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ: a treasure of Paradise (Bukhari 4205).")
    private fun hdDay(c: Context) = when (Tx.lang(c)) { "fr" -> "jour %n"; "ar", "ur" -> "اليوم %n"; else -> "day %n" }
    /** Message selon le moment : Fajr = adhkar du matin, Maghrib = adhkar du soir, Isha = dhikr du coucher, vendredi midi = salat ʿala n-nabi. */
    private fun haidMsg2(c: Context, idx: Int): String? {
        val fri = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.FRIDAY
        val l = when (Tx.lang(c)) { "fr" -> 0; "ar", "ur" -> 1; else -> 2 }
        val m: Array<String> = when {
            idx == 0 -> arrayOf("☀️ Tes adhkar du matin restent permis : « Asbaḥnā wa aṣbaḥa-l-mulku lillāh… » (Muslim 2723).", "☀️ أذكار الصباح مشروعة لكِ في كل حال: «أصبحنا وأصبح الملك لله…» (مسلم 2723).", "☀️ Your morning adhkar remain allowed: “Asbahna wa asbaha-l-mulku lillah…” (Muslim 2723).")
            idx == 4 -> arrayOf("🌙 Adhkar du soir : « Amsaynā wa amsā-l-mulku lillāh… » (Muslim 2723). Le dhikr est permis à tout moment.", "🌙 أذكار المساء: «أمسينا وأمسى الملك لله…» (مسلم 2723)، والذكر مشروع في كل حال.", "🌙 Evening adhkar: “Amsayna wa amsa-l-mulku lillah…” (Muslim 2723). Dhikr is allowed at all times.")
            idx == 5 -> arrayOf("😴 Avant de dormir : SubḥānAllāh 33, Al-ḥamdu lillāh 33, Allāhu akbar 34 (Bukhari 3705, Muslim 2727).", "😴 قبل النوم: سبحان الله 33، الحمد لله 33، الله أكبر 34 (البخاري 3705، مسلم 2727).", "😴 Before sleeping: SubhanAllah 33, Alhamdulillah 33, Allahu akbar 34 (Bukhari 3705, Muslim 2727).")
            idx == 2 && fri -> arrayOf("🌹 Vendredi : multiplie les prières sur le Prophète ﷺ (Abu Dawud 1047) et invoque, il y a une heure d'exaucement (Bukhari 935).", "🌹 يوم الجمعة: أكثري من الصلاة على النبي ﷺ (أبو داود 1047)، وادعي ففيه ساعة إجابة (البخاري 935).", "🌹 Friday: send many blessings on the Prophet ﷺ (Abu Dawud 1047) and make dua, there is an hour of answer (Bukhari 935).")
            idx == 2 || idx == 3 -> { val d = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR); WELL[Math.floorMod(d * 2 + idx, WELL.size)] }
            else -> return null }
        return m[l] }
    /** Pendant les règles : santé, moral et actes possibles (sources ; conseils de bien-être généraux, pas médicaux). */
    private val WELL = arrayOf(
        arrayOf("🤍 « C'est une chose qu'Allah a prescrite aux filles d'Adam » (Bukhari 294) : aucune faute, ton lien avec Allah continue.", "🤍 «هذا شيءٌ كتبه الله على بنات آدم» (البخاري 294): لا حرج عليكِ، وصلتكِ بالله مستمرة.", "🤍 “This is something Allah has decreed for the daughters of Adam” (Bukhari 294): no blame, your bond with Allah continues."),
        arrayOf("💧 Bois de l'eau régulièrement et repose-toi : ton corps fait un effort ces jours-ci.", "💧 اشربي الماء بانتظام وخذي قسطًا من الراحة، فجسمكِ يبذل جهدًا في هذه الأيام.", "💧 Drink water regularly and rest: your body is working hard these days."),
        arrayOf("🔥 Une bouillotte chaude et une marche douce peuvent soulager les crampes. Douleur forte ou inhabituelle : consulte un médecin.", "🔥 الكمّادة الدافئة والمشي الخفيف قد يخففان التقلصات، وإن كان الألم شديدًا أو غير معتاد فاستشيري الطبيب.", "🔥 A warm compress and a gentle walk may ease cramps. Severe or unusual pain: see a doctor."),
        arrayOf("🥗 Pense aux aliments riches en fer : lentilles, épinards, viande, dattes.", "🥗 احرصي على الأطعمة الغنية بالحديد: العدس، السبانخ، اللحم، التمر.", "🥗 Think of iron-rich foods: lentils, spinach, meat, dates."),
        arrayOf("😴 Dors suffisamment. Ton humeur peut varier, c'est normal : sois douce avec toi-même.", "😴 نامي جيدًا، وتقلّب المزاج في هذه الأيام أمر طبيعي، فترفّقي بنفسكِ.", "😴 Sleep enough. Mood changes are normal: be gentle with yourself."),
        arrayOf("🤲 Invoque, Allah est proche : « Je réponds à l'appel de celui qui M'invoque » (Coran 2:186).", "🤲 ادعي فالله قريب: ﴿أُجِيبُ دَعْوَةَ الدَّاعِ إِذَا دَعَانِ﴾ (البقرة 186).", "🤲 Make dua, Allah is near: “I answer the call of the caller” (Quran 2:186)."),
        arrayOf("🎧 Écoute un peu de Coran aujourd'hui avec ton récitateur.", "🎧 استمعي اليوم إلى شيء من القرآن بصوت قارئكِ.", "🎧 Listen to some Quran today with your reciter."),
        arrayOf("📿 Astaghfirullah 100 fois dans la journée : le Prophète ﷺ le faisait (Muslim 2702).", "📿 أستغفر الله مئة مرة في اليوم، فقد كان النبي ﷺ يفعل ذلك (مسلم 2702).", "📿 Astaghfirullah 100 times today: the Prophet ﷺ did so (Muslim 2702)."),
        arrayOf("💝 Une petite sadaqa ou un sourire : « ton sourire à ton frère est une aumône » (Tirmidhi 1956).", "💝 صدقة صغيرة أو ابتسامة: «تبسّمك في وجه أخيك لك صدقة» (الترمذي 1956).", "💝 A small charity or a smile: “your smile to your brother is charity” (Tirmidhi 1956)."),
        arrayOf("📚 Profite de ces jours pour apprendre : ouvre un guide de l'appli (manières, pureté, piliers).", "📚 اغتنمي هذه الأيام في التعلّم: افتحي دليلًا من التطبيق (الآداب، الطهارة، الأركان).", "📚 Use these days to learn: open a guide in the app (manners, purity, pillars).")
    )
    private fun haidChkT(c: Context) = when (Tx.lang(c)) { "fr" -> "🌸 As-tu vu la pureté ? Retour à la prière"; "ar", "ur" -> "🌸 هل طهرتِ؟ حان وقت العودة إلى الصلاة"; else -> "🌸 Pure now? Time to return to prayer" }
    private fun haidChkB(c: Context) = when (Tx.lang(c)) {
        "fr" -> "Si tu as vu la pureté : ghusl, puis prie la prière de l'heure. Les prières de la période ne se rattrapent pas, les jours de jeûne oui (Muslim 335). Touche pour noter la fin."
        "ar", "ur" -> "إذا رأيتِ علامة الطهر فاغتسلي ثم صلّي صلاة الوقت. لا تُقضى الصلوات الفائتة، وتُقضى أيام الصوم (مسلم 335). اضغطي لتسجيل نهاية الدورة."
        else -> "If you have seen purity: ghusl, then pray the current prayer. Missed prayers are not made up, fasting days are (Muslim 335). Tap to record the end." }
    private fun haidMsg(c: Context, i: Int): String { val a = when (Tx.lang(c)) { "fr" -> HAID; "ar", "ur" -> HAID_AR; else -> HAID_EN }; return a[Math.floorMod(i, a.size)] }
    private val DHIKR = arrayOf(arrayOf("سُبْحَانَ اللَّهِ وَبِحَمْدِهِ", "100 fois par jour : tes péchés sont effacés, même nombreux comme l'écume de la mer.", "100 times a day: your sins are erased, even like sea foam.", "من قالها مئة مرة حُطّت خطاياه وإن كانت مثل زبد البحر", "Bukhari 6405"), arrayOf("سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ", "Deux paroles légères sur la langue, lourdes dans la balance, aimées du Tout-Miséricordieux.", "Two words light on the tongue, heavy in the balance, beloved to the Most Merciful.", "كلمتان خفيفتان على اللسان ثقيلتان في الميزان حبيبتان إلى الرحمن", "Bukhari 6406"), arrayOf("لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ", "100 fois par jour : comme affranchir 10 esclaves, 100 bonnes actions, et une protection jusqu'au soir.", "100 times a day: like freeing 10 slaves, 100 good deeds, and protection until evening.", "من قالها مئة مرة كانت له عدل عشر رقاب وكُتبت له مئة حسنة وكانت له حرزًا من الشيطان", "Bukhari 3293"), arrayOf("لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ", "Un trésor parmi les trésors du Paradis.", "A treasure among the treasures of Paradise.", "كنز من كنوز الجنة", "Bukhari 4205"), arrayOf("سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَلَا إِلَهَ إِلَّا اللَّهُ، وَاللَّهُ أَكْبَرُ", "Plus aimé du Prophète ﷺ que tout ce sur quoi le soleil se lève.", "Dearer to the Prophet ﷺ than all the sun rises upon.", "أحب إليّ مما طلعت عليه الشمس", "Muslim 2695"), arrayOf("أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ", "Le Prophète ﷺ le disait plus de 70 fois par jour.", "The Prophet ﷺ said it more than 70 times a day.", "كان النبي ﷺ يقولها في اليوم أكثر من سبعين مرة", "Bukhari 6307"), arrayOf("اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ", "Une prière sur le Prophète ﷺ, et Allah prie sur toi dix fois.", "One salawat on the Prophet ﷺ, and Allah sends ten on you.", "من صلى عليّ واحدة صلى الله عليه بها عشرًا", "Muslim 408"), arrayOf("الْحَمْدُ لِلَّهِ", "« Al-ḥamdu lillāh » remplit la balance.", "“Al-ḥamdu lillāh” fills the balance.", "والحمد لله تملأ الميزان", "Muslim 223"), arrayOf("سُبْحَانَ اللَّهِ الْعَظِيمِ وَبِحَمْدِهِ", "Un palmier planté pour toi au Paradis.", "A palm tree planted for you in Paradise.", "غُرست له نخلة في الجنة", "Tirmidhi 3464"), arrayOf("لَا إِلَهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ", "La doua de Yunus : aucun musulman ne l'invoque sans qu'Allah lui réponde.", "The dua of Yunus: no Muslim calls with it except that Allah answers him.", "دعوة ذي النون لم يدعُ بها مسلم في شيء قط إلا استجاب الله له", "Tirmidhi 3505"))
    private val SADAQA = arrayOf(arrayOf("Une sadaqa aujourd'hui, même petite : « Protégez-vous du Feu, ne serait-ce qu'avec une moitié de datte » (Bukhari 1417).", "A charity today, even small: “Protect yourselves from the Fire even with half a date” (Bukhari 1417).", "صدقة اليوم ولو قليلة: «اتقوا النار ولو بشق تمرة» (البخاري 1417)."), arrayOf("Un sourire, un repas partagé, un mot doux : tout cela est sadaqa (Tirmidhi 1956).", "A smile, a shared meal, a kind word: all of this is charity (Tirmidhi 1956).", "ابتسامة، وجبة مشتركة، كلمة طيبة: كلها صدقة (الترمذي 1956)."), arrayOf("L'aumône n'a jamais diminué un bien (Muslim 2588). Qui pourrais-tu aider aujourd'hui ?", "Charity never decreased wealth (Muslim 2588). Who could you help today?", "ما نقصت صدقة من مال (مسلم 2588)، فمن تساعد اليوم؟"), arrayOf("Une aumône continue : de l'eau, un mushaf, un arbre… elle te suit après la mort (Muslim 1631).", "An ongoing charity: water, a mushaf, a tree… it follows you after death (Muslim 1631).", "صدقة جارية: ماء أو مصحف أو شجرة، تبقى لك بعد الموت (مسلم 1631)."), arrayOf("Le croyant sera à l'ombre de son aumône le Jour de la Résurrection (Ahmad 17333).", "The believer will be in the shade of his charity on the Day of Resurrection (Ahmad 17333).", "المؤمن في ظل صدقته يوم القيامة (أحمد 17333)."))
    private val VERSES = arrayOf("فَإِنَّ مَعَ الْعُسْرِ يُسْرًا · 94:5", "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ · 13:28", "فَاذْكُرُونِي أَذْكُرْكُمْ · 2:152",
        "وَاسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ · 2:45", "إِنَّ الصَّلَاةَ تَنْهَىٰ عَنِ الْفَحْشَاءِ وَالْمُنكَرِ · 29:45", "ادْعُونِي أَسْتَجِبْ لَكُمْ · 40:60")

    /** Canal par son (le son d'un canal Android ne peut plus changer après sa création). */
    fun silentChannel(c: Context): String {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel("s_coran") == null)
            nm.createNotificationChannel(NotificationChannel("s_coran", "Sakinati · Coran", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null); vibrationPattern = longArrayOf(0, 120); enableVibration(true); lockscreenVisibility = Notification.VISIBILITY_PUBLIC; enableLights(true); lightColor = 0xFF3FA66B.toInt() })
        return "s_coran"
    }
    fun channelFor(c: Context, snd: String): String {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val id = "s_$snd"
        if (nm.getNotificationChannel(id) == null) {
            val res = c.resources.getIdentifier(snd, "raw", c.packageName).takeIf { it != 0 } ?: R.raw.doux
            val uri = android.net.Uri.parse("android.resource://" + c.packageName + "/" + res)
            val aa = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build()
            nm.createNotificationChannel(NotificationChannel(id, "Sakinati · $snd", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(uri, aa); vibrationPattern = longArrayOf(0, 120); enableVibration(true); lockscreenVisibility = Notification.VISIBILITY_PUBLIC; enableLights(true); lightColor = 0xFF3FA66B.toInt() })
        }
        if (nm.getNotificationChannel("adhan") == null)
            nm.createNotificationChannel(NotificationChannel("adhan", "Adhan", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) })
        runCatching { nm.deleteNotificationChannel("rappels"); nm.deleteNotificationChannel("doux") }
        return id
    }

    private fun qadaDone(c: Context, t: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val left = if (t == "f") { val n = (Store.qadaLeft(c) - 1).coerceAtLeast(0); Store.setQadaLeft(c, n); n } else { val n = (Store.qadaPray(c) - 1).coerceAtLeast(0); Store.setQadaPray(c, n); n }
        Store.addDone(c, t); nm.cancel(if (t == "f") 8100 else 8101)
        val msg = if (left == 0) (Tx.t(c, "bravoEnd") ?: "🎉 Tout est rattrapé, al-ḥamdu lillāh !") else (Tx.t(c, "bravo") ?: "🤍 Qu'Allah l'accepte ! Il reste : %n").replace("%n", left.toString())
        channelFor(c, "doux")
        val n = Notification.Builder(c, "s_doux").setSmallIcon(R.drawable.ic_sakina).setContentTitle(msg).setContentText("أحب الأعمال إلى الله أدومها وإن قل")
            .setAutoCancel(true).setTimeoutAfter(15000).setColor(0xFF0E4A37.toInt()).build()
        runCatching { nm.notify(8102, n) }
        Scheduler.scheduleNext(c)
    }

    private fun notify(c: Context, title: String, text: String, ch: String, hash: String, t: String? = null, say: String? = null, acts: List<Pair<String, String>>? = null, art: Pair<String, String>? = null, kind: String = "", prayIdx: Int = -1) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val type = t ?: when { title.contains("Adhkar") -> "adhkar"; title.contains("Coran") -> "quran"; else -> "rappel" }
        val snd = Store.sound(c, type)
        val viaPlayer = ch != "adhan" && (Store.alarmMode(c) || snd.startsWith("coran_") || snd == "reveil" || snd == "takbir")
        val channel = when { ch == "adhan" -> { channelFor(c, "doux"); "adhan" }
            viaPlayer -> { channelFor(c, "doux"); silentChannel(c) }
            else -> channelFor(c, snd) }
        if (viaPlayer) AdhanService.startSound(c, title, snd, say)
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).putExtra("hash", hash),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val nb = Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_sakina).setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PUBLIC).setColor(0xFF0E4A37.toInt())
        val card = if (art != null && Store.style(c) == "riche") runCatching { CardArt.render(art.first, art.second.ifBlank { "Sakinati · سكينتي" }) }.getOrNull() else null
        if (card != null) {
            nb.setLargeIcon(card).setStyle(Notification.BigPictureStyle().bigPicture(card).bigLargeIcon(null as android.graphics.Bitmap?).setSummaryText(text))
        } else if (Store.style(c) == "riche" && (type == "eau" || type == "tasbih" || type == "qada")) {
            nb.setStyle(Notification.BigTextStyle().bigText(text).setSummaryText("Sakinati · سكينتي"))
        } else if (Store.style(c) == "riche") {
            val v = VERSES[(System.currentTimeMillis() / 3600000 % VERSES.size).toInt()]
            nb.setStyle(Notification.BigTextStyle().bigText("$text\n\n$v").setSummaryText("Sakinati · سكينتي"))
        }
        val nid = when (t) { "qada" -> if (acts?.firstOrNull()?.first == "p") 8101 else 8100; else -> (System.currentTimeMillis() % 100000).toInt() }
        acts?.forEachIndexed { k, (code, label) ->
            val pm = Regex("^([pq])(\\d)$").find(code); val pj = pm?.groupValues?.get(2)?.toInt(); val pv = if (pm?.groupValues?.get(1) == "q") 2 else 1
            val lm = Regex("^l(\\d)$").find(code)
            val pi = if (lm != null) PendingIntent.getBroadcast(c, 9500 + lm.groupValues[1].toInt(), Intent(c, AlarmReceiver::class.java).setAction("LATER").putExtra("j", lm.groupValues[1].toInt()).putExtra("id", nid), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                else if (pj != null) PendingIntent.getBroadcast(c, 9400 + pj + (pv - 1) * 10, Intent(c, AlarmReceiver::class.java).setAction("PRAYED").putExtra("j", pj).putExtra("v", pv).putExtra("id", nid), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                else PendingIntent.getBroadcast(c, 8200 + k + (if (code == "p") 10 else 0), Intent(c, AlarmReceiver::class.java).setAction("QADA_DONE").putExtra("t", code), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            nb.addAction(Notification.Action.Builder(null, label, pi).build())
        }
        if (acts != null && kind != "endsoon") {
            val pl = PendingIntent.getBroadcast(c, 8300 + nid % 10, Intent(c, AlarmReceiver::class.java).setAction("QADA_LATER").putExtra("id", nid), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            nb.addAction(Notification.Action.Builder(null, Tx.t(c, "later") ?: "⏰ Plus tard", pl).build())
        }
        // Arrêter le son sans ouvrir l'application ; balayer la notification arrête aussi le son.
        val sounding = (ch == "adhan" && kind == "adhan" && Store.adhanOnFor(c, prayIdx.coerceAtLeast(0))) || viaPlayer
        if (sounding) {
            val stop = PendingIntent.getService(c, 9100, Intent(c, AdhanService::class.java).setAction("STOP"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            nb.addAction(Notification.Action.Builder(null, Tx.t(c, "stopS") ?: "🔇 Arrêter le son", stop).build()).setDeleteIntent(stop)
        }
        if (kind == "adhan" && prayIdx >= 0) {
            val pr = PendingIntent.getBroadcast(c, 9300 + prayIdx, Intent(c, AlarmReceiver::class.java).setAction("PRAYED").putExtra("j", prayIdx).putExtra("id", nid), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            nb.addAction(Notification.Action.Builder(null, Tx.t(c, "prayed") ?: "✅ J'ai prié", pr).build())
            val lt = PendingIntent.getBroadcast(c, 9500 + prayIdx, Intent(c, AlarmReceiver::class.java).setAction("LATER").putExtra("j", prayIdx).putExtra("id", nid), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            nb.addAction(Notification.Action.Builder(null, Tx.t(c, "later") ?: "⏰ Rappelle-moi plus tard", lt).build())
        }
        if (kind in setOf("eau", "tasbih", "dhikr", "sadaqa")) {
            val mute = PendingIntent.getBroadcast(c, 9200 + kind.length, Intent(c, AlarmReceiver::class.java).setAction("MUTE_KIND").putExtra("k", kind).putExtra("id", nid), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            nb.addAction(Notification.Action.Builder(null, Tx.t(c, "muteK") ?: "🔕 Ne plus me rappeler", mute).build())
        }
        runCatching { nm.notify(nid, nb.build()) }
    }

}
