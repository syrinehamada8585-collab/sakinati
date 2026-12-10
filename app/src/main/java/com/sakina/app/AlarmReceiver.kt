package com.sakina.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.Notification

/** Notifications courtes + adhan sonore. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == "QADA_DONE") { qadaDone(c, i.getStringExtra("t") ?: return); return }
        if (i.action == "QADA_LATER") { (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(i.getIntExtra("id", 0)); return }
        val kind0 = i.getStringExtra("kind") ?: return; val idx = i.getIntExtra("idx", 0)
        val haid = Store.on(c, "haid", false) && (kind0 == "adhan" || kind0 == "before")
        if (haid && kind0 == "before") { Scheduler.scheduleNext(c); return }
        if (kind0 == "lockwall") { LockWall.apply(c); Scheduler.scheduleNext(c); return }
        val kind = if (haid) "haid" else kind0
        if (kind == "dua") { showDua(c, idx); Scheduler.scheduleNext(c); return }
        val fr = Store.NAMES_FR.getOrElse(idx) { "" }; val ar = Store.NAMES_AR.getOrElse(idx) { "" }
        val pn = Tx.prayer(c, idx); fun t(k: String, d: String) = Tx.t(c, k) ?: d
        val (title, text, ch) = when (kind) {
            "before" -> Triple("🕌 " + t("before", "%p dans 15 min").replace("%p", pn), ar, "doux")
            "adhan" -> Triple("🕌 $pn · $ar", t("now", "C'est l'heure de la prière"), "adhan")
            "adhkarM" -> Triple(t("adM", "☀️ Adhkar du matin"), t("heart", "5 minutes pour votre cœur"), "doux")
            "adhkarE" -> Triple(t("adE", "🌙 Adhkar du soir"), t("heart", "5 minutes pour votre cœur"), "doux")
            "occ" -> runCatching { val o = org.json.JSONArray(Store.occasions(c)).getJSONObject(idx); Triple(o.getString("title"), o.getString("body"), "doux") }.getOrElse { Triple("📅 Sakinati", t("occ", "Une occasion approche"), "doux") }
            "eau" -> Triple(t("eau", "💧 Un verre d'eau"), Tx.t(c, "eauB") ?: WATER[Math.floorMod(idx, WATER.size)], "doux")
            "tasbih" -> Triple(t("tasb", "📿 Un moment de tasbih"), Tx.t(c, "tasbB") ?: TASBIH[Math.floorMod(idx, TASBIH.size)], "doux")
            "haid" -> Triple(t("haidT", "🌸 %p · un moment de dhikr").replace("%p", pn), haidMsg(c, idx * 7 + java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)), "doux")
            "qadaP" -> Triple(t("qadaP", "🕌 %n prière(s) à rattraper").replace("%n", Store.qadaPray(c).toString()), t("qadaPB", QADAP[Math.floorMod(idx, QADAP.size)]), "doux")
            "qada" -> Triple(t("qada", "🌙 Jeûne à rattraper : %n jour(s)").replace("%n", Store.qadaLeft(c).toString()), (Tx.t(c, "qadaB2") ?: QADA[Math.floorMod(idx, QADA.size)]) + (Store.ramadanDays(c).let { if (it in 1..400) "\n" + t("ram", "Ramadan dans %n jours.").replace("%n", it.toString()) else "" }), "doux")
            else -> Triple(t("quran", "📖 Coran : votre page du jour"), t("khatma", "Continuez votre khatma"), "doux")
        }
        val typ = when (kind) { "eau" -> "eau"; "tasbih" -> "tasbih"; "qada", "qadaP" -> "qada"; "haid" -> "dua"; else -> null }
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
        val acts = when (kind) { "qada" -> listOf("f" to t("doneF", "✅ J'ai jeûné aujourd'hui")); "qadaP" -> listOf("p" to t("doneP", "✅ J'en ai rattrapé une")); else -> null }
        notify(c, title, text, ch, (if (kind == "adhkarM") "#matin" else if (kind == "adhkarE") "#soir" else if (kind == "qada") "#qada" else if (kind == "occ") "#occ" else if (kind == "tasbih") "#tasbih" else if (kind == "qadaP") "#qadap" else if (kind == "haid") "#haid" else ""), typ, say, acts)
        if (kind == "adhan" && Store.adhanOn(c)) AdhanService.start(c, title, listOf(0, 2, 3, 4, 5).indexOf(idx))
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

    /** Doua affichée en entier sur l'écran (aussi sur l'écran de verrouillage). */
    private fun showDua(c: Context, idx: Int) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val duaSnd = Store.sound(c, "dua"); val viaPlayer = Store.alarmMode(c) || duaSnd.startsWith("coran_") || duaSnd == "reveil"
        val duaCh = if (viaPlayer) silentChannel(c) else channelFor(c, duaSnd)
        if (viaPlayer) AdhanService.startSound(c, "Doua", duaSnd)
        val (ar, fr) = DUAS[Math.floorMod(idx, DUAS.size)]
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
    private fun haidMsg(c: Context, i: Int): String { val a = when (Tx.lang(c)) { "fr" -> HAID; "ar", "ur" -> HAID_AR; else -> HAID_EN }; return a[Math.floorMod(i, a.size)] }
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

    private fun notify(c: Context, title: String, text: String, ch: String, hash: String, t: String? = null, say: String? = null, acts: List<Pair<String, String>>? = null) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val type = t ?: when { title.contains("Adhkar") -> "adhkar"; title.contains("Coran") -> "quran"; else -> "rappel" }
        val snd = Store.sound(c, type)
        val viaPlayer = ch != "adhan" && (Store.alarmMode(c) || snd.startsWith("coran_") || snd == "reveil")
        val channel = when { ch == "adhan" -> { channelFor(c, "doux"); "adhan" }
            viaPlayer -> { channelFor(c, "doux"); silentChannel(c) }
            else -> channelFor(c, snd) }
        if (viaPlayer) AdhanService.startSound(c, title, snd, say)
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).putExtra("hash", hash),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val nb = Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_sakina).setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PUBLIC).setColor(0xFF0E4A37.toInt())
        if (Store.style(c) == "riche" && (type == "eau" || type == "tasbih" || type == "qada")) {
            nb.setStyle(Notification.BigTextStyle().bigText(text).setSummaryText("Sakinati · سكينتي"))
        } else if (Store.style(c) == "riche") {
            val v = VERSES[(System.currentTimeMillis() / 3600000 % VERSES.size).toInt()]
            nb.setStyle(Notification.BigTextStyle().bigText("$text\n\n$v").setSummaryText("Sakinati · سكينتي"))
        }
        val nid = when (t) { "qada" -> if (acts?.firstOrNull()?.first == "p") 8101 else 8100; else -> (System.currentTimeMillis() % 100000).toInt() }
        acts?.forEachIndexed { k, (code, label) ->
            val pi = PendingIntent.getBroadcast(c, 8200 + k + (if (code == "p") 10 else 0), Intent(c, AlarmReceiver::class.java).setAction("QADA_DONE").putExtra("t", code), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            nb.addAction(Notification.Action.Builder(null, label, pi).build())
        }
        if (acts != null) {
            val pl = PendingIntent.getBroadcast(c, 8300 + nid % 10, Intent(c, AlarmReceiver::class.java).setAction("QADA_LATER").putExtra("id", nid), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            nb.addAction(Notification.Action.Builder(null, Tx.t(c, "later") ?: "⏰ Plus tard", pl).build())
        }
        runCatching { nm.notify(nid, nb.build()) }
    }

}
