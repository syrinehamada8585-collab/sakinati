package com.sakina.app

import android.app.WallpaperManager
import android.content.Context
import android.graphics.*
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/** Option (désactivée par défaut) : une doua ou un verset sur l'écran verrouillé, qui change chaque jour. */
object LockWall {
    private val TEXTS = arrayOf(
        "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ" to "الرعد 28",
        "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ إِنَّ مَعَ الْعُسْرِ يُسْرًا" to "الشرح 5-6",
        "وَقَالَ رَبُّكُمُ ادْعُونِي أَسْتَجِبْ لَكُمْ" to "غافر 60",
        "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ" to "البقرة 201",
        "حَسْبِيَ اللَّهُ لَا إِلَهَ إِلَّا هُوَ عَلَيْهِ تَوَكَّلْتُ وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ" to "التوبة 129",
        "لَا إِلَهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ" to "الأنبياء 87",
        "فَاذْكُرُونِي أَذْكُرْكُمْ وَاشْكُرُوا لِي وَلَا تَكْفُرُونِ" to "البقرة 152",
        "رَبِّ اشْرَحْ لِي صَدْرِي ۝ وَيَسِّرْ لِي أَمْرِي" to "طه 25-26",
        "يَا مُقَلِّبَ الْقُلُوبِ ثَبِّتْ قَلْبِي عَلَى دِينِكَ" to "الترمذي 2140",
        "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْعَفْوَ وَالْعَافِيَةَ فِي الدُّنْيَا وَالْآخِرَةِ" to "أبو داود 5074",
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ" to "البخاري 6406",
        "وَمَنْ يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ" to "الطلاق 3",
        "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ" to "أبو داود 1522",
        "وَاسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ" to "البقرة 45",
        "لَا تَقْنَطُوا مِنْ رَحْمَةِ اللَّهِ" to "الزمر 53",
        "رَبِّ اجْعَلْنِي مُقِيمَ الصَّلَاةِ وَمِنْ ذُرِّيَّتِي" to "إبراهيم 40",
        "إِنَّ اللَّهَ وَمَلَائِكَتَهُ يُصَلُّونَ عَلَى النَّبِيِّ" to "الأحزاب 56",
        "وَهُوَ مَعَكُمْ أَيْنَ مَا كُنْتُمْ" to "الحديد 4",
        "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ" to "البخاري 4205",
        "إِنَّ اللَّهَ مَعَ الصَّابِرِينَ" to "البقرة 153",
        "أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ" to "البخاري 6307")

    /** Texte du jour (le même que le fond d'écran), pour la notification permanente de l'écran verrouillé. */
    fun today(): Pair<String, String> = TEXTS[java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR) % TEXTS.size]

    /** Carte de l'écran verrouillé : différente du widget, elle change selon le moment de la journée, le jour et ta situation. */
    fun context(c: Context): Pair<String, String> {
        val cal = java.util.Calendar.getInstance(); val h = cal.get(java.util.Calendar.HOUR_OF_DAY) + cal.get(java.util.Calendar.MINUTE) / 60.0
        val dow = cal.get(java.util.Calendar.DAY_OF_WEEK)
        val t = runCatching { val pl = Store.place(c); PrayerTimes.compute(PrayerTimes.now(), pl.lat, pl.lng, Methods.forCountry(pl.country), Store.asr(c)) }.getOrNull()
        val haid = Store.on(c, "haid", false)
        if (t != null) {
            if (h >= t[0] && h < t[1] + 1) return "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ" to "☀️ أذكار الصباح · مسلم 2723"
            if (dow == java.util.Calendar.FRIDAY && h < t[2]) return "إِنَّ مِنْ أَفْضَلِ أَيَّامِكُمْ يَوْمَ الْجُمُعَةِ … فَأَكْثِرُوا عَلَيَّ مِنَ الصَّلَاةِ فِيهِ" to "🕌 الجمعة · أبو داود 1047"
            if (h >= t[3] && h < t[4]) return "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ" to "🌙 أذكار المساء · مسلم 2723"
            if ((dow == java.util.Calendar.SUNDAY || dow == java.util.Calendar.WEDNESDAY) && h >= t[4] && !haid) return "تُعْرَضُ الْأَعْمَالُ يَوْمَ الِاثْنَيْنِ وَالْخَمِيسِ، فَأُحِبُّ أَنْ يُعْرَضَ عَمَلِي وَأَنَا صَائِمٌ" to "🌙 غدًا صيام سنّة · الترمذي 747"
            if (h >= t[5] + 1 || h < t[0] - 1) return "بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا" to "😴 قبل النوم · البخاري 6324"
            if (h >= t[0] - 1 && h < t[0]) return "يَنْزِلُ رَبُّنَا … كُلَّ لَيْلَةٍ إِلَى السَّمَاءِ الدُّنْيَا حِينَ يَبْقَى ثُلُثُ اللَّيْلِ الْآخِرُ: مَنْ يَدْعُونِي فَأَسْتَجِيبَ لَهُ" to "🤲 الثلث الأخير · البخاري 1145"
        }
        if (haid) return "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ" to "📿 ذكر · البخاري 6406"
        val V = arrayOf("وَاصْبِرْ فَإِنَّ اللَّهَ لَا يُضِيعُ أَجْرَ الْمُحْسِنِينَ" to "📖 هود 115", "وَمَا تُقَدِّمُوا لِأَنْفُسِكُمْ مِنْ خَيْرٍ تَجِدُوهُ عِنْدَ اللَّهِ" to "📖 المزمل 20",
            "إِنَّ الصَّلَاةَ تَنْهَى عَنِ الْفَحْشَاءِ وَالْمُنْكَرِ" to "📖 العنكبوت 45", "وَقُلْ رَبِّ زِدْنِي عِلْمًا" to "📖 طه 114", "إِنَّ رَحْمَتَ اللَّهِ قَرِيبٌ مِنَ الْمُحْسِنِينَ" to "📖 الأعراف 56",
            "فَإِنِّي قَرِيبٌ أُجِيبُ دَعْوَةَ الدَّاعِ إِذَا دَعَانِ" to "📖 البقرة 186")
        return V[Math.floorMod(cal.get(java.util.Calendar.DAY_OF_YEAR) * 3 + cal.get(java.util.Calendar.HOUR_OF_DAY) / 4, V.size)]
    }

    fun photo(c: Context) = java.io.File(c.filesDir, "lockphoto.jpg")
    /** Enregistre la photo choisie (réduite à la taille de l'écran) */
    fun savePhoto(c: Context, inp: java.io.InputStream): Boolean = runCatching {
        val bytes = inp.readBytes(); val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        val dm = c.resources.displayMetrics; var smp = 1; while (o.outWidth / (smp * 2) >= dm.widthPixels && o.outHeight / (smp * 2) >= dm.heightPixels) smp *= 2
        val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = smp }) ?: return false
        photo(c).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }; true }.getOrDefault(false)
    /** Ta photo + une petite carte (verset/doua du jour et sa source), comme un widget d'écran verrouillé */
    fun applyPhoto(c: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT < 24 || !photo(c).exists()) return false
        val src = BitmapFactory.decodeFile(photo(c).path) ?: return false
        val dm = c.resources.displayMetrics; val w = dm.widthPixels; val h = dm.heightPixels
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val cv = Canvas(b)
        val sc = maxOf(w / src.width.toFloat(), h / src.height.toFloat()); val sw = src.width * sc; val sh = src.height * sc
        cv.drawBitmap(src, null, RectF((w - sw) / 2f, (h - sh) / 2f, (w + sw) / 2f, (h + sh) / 2f), Paint(Paint.FILTER_BITMAP_FLAG))
        val (ar, ref) = today()
        val pad = w * 0.05f; val cw = w * 0.82f; val left = (w - cw) / 2f
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = w / 20f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD) }
        val lay = StaticLayout.Builder.obtain(ar, 0, ar.length, tp, (cw - 2 * pad).toInt()).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(w / 80f, 1f).setMaxLines(3).build()
        val hp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE9C46A.toInt(); textSize = w / 30f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
        val top = h * 0.30f; val chh = pad + hp.textSize + pad / 2 + lay.height + pad
        cv.drawRoundRect(RectF(left, top, left + cw, top + chh), w * 0.05f, w * 0.05f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x8C000000.toInt() })
        cv.drawText("📖 سكينتي · $ref", w / 2f, top + pad + hp.textSize * 0.8f, hp)
        cv.save(); cv.translate(left + pad, top + pad + hp.textSize + pad / 2); lay.draw(cv); cv.restore()
        WallpaperManager.getInstance(c).setBitmap(b, null, true, WallpaperManager.FLAG_LOCK); true
    }.getOrDefault(false)

    /** Petite carte sur l'écran verrouillé (notification discrète), sans toucher au fond d'écran. */
    fun apply(c: Context): Boolean = runCatching {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        runCatching { nm.deleteNotificationChannel("ayah") }; if (nm.getNotificationChannel("ayah2") == null) nm.createNotificationChannel(android.app.NotificationChannel("ayah2", "آية اليوم · Verset du jour", android.app.NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null); enableVibration(false); setShowBadge(false); lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC })
        val (t, r) = context(c)
        val n = android.app.Notification.Builder(c, "ayah2").setSmallIcon(R.drawable.ic_sakina).setContentTitle(r).setContentText(t)
            .setStyle(android.app.Notification.BigTextStyle().bigText(t)).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
            .setColor(0xFF0E4A37.toInt()).setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
            .setContentIntent(android.app.PendingIntent.getActivity(c, 5, android.content.Intent(c, MainActivity::class.java), android.app.PendingIntent.FLAG_IMMUTABLE)).build()
        nm.notify(4243, n); true
    }.getOrDefault(false)

    /** Ancienne version (fond d'écran entier) — gardée mais plus utilisée. */
    fun applyWall(c: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT < 24) return false
        val dm = c.resources.displayMetrics
        val w = dm.widthPixels.coerceIn(720, 1440); val h = dm.heightPixels.coerceIn(1280, 3200)
        val day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)
        val (ar, src) = TEXTS[Math.floorMod(day, TEXTS.size)]
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val cv = Canvas(b)
        cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0xFF071E16.toInt(), 0xFF0E4A37.toInt(), 0xFF071E16.toInt()), null, Shader.TileMode.CLAMP) })
        val pat = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x10E9C46A; style = Paint.Style.STROKE; strokeWidth = 2f }
        var y = 0f
        while (y < h + 120) { var x = if ((y / 120).toInt() % 2 == 0) 0f else 60f
            while (x < w + 120) { cv.save(); cv.translate(x, y); for (r in 0..1) { cv.rotate(45f * r); cv.drawRect(-24f, -24f, 24f, 24f, pat) }; cv.restore(); x += 120f }
            y += 120f }
        // Texte dans la moitié basse (l'horloge occupe le haut de l'écran verrouillé)
        val top = h * 0.48f; val boxH = h * 0.30f
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF8EED2.toInt(); typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); setShadowLayer(8f, 0f, 2f, 0x99000000.toInt()) }
        var size = w / 13f; var lay: StaticLayout
        do { tp.textSize = size
            lay = StaticLayout.Builder.obtain(ar, 0, ar.length, tp, (w * 0.82f).toInt()).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(w / 50f, 1f).build()
            size -= 3f } while (lay.height > boxH && size > 30f)
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE9C46A.toInt(); strokeWidth = 3f }
        val ty = top + (boxH - lay.height) / 2f
        cv.drawLine(w * 0.35f, ty - 40f, w * 0.65f, ty - 40f, gold)
        cv.save(); cv.translate(w * 0.09f, ty); lay.draw(cv); cv.restore()
        val sp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE9C46A.toInt(); textSize = w / 30f; textAlign = Paint.Align.CENTER }
        cv.drawText(src, w / 2f, ty + lay.height + 70f, sp)
        cv.drawLine(w * 0.35f, ty + lay.height + 110f, w * 0.65f, ty + lay.height + 110f, gold)
        WallpaperManager.getInstance(c).setBitmap(b, null, true, WallpaperManager.FLAG_LOCK)
        true
    }.getOrDefault(false)

    fun clear(c: Context) { runCatching { (c.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).cancel(4243) }; if (photo(c).exists()) clearWall(c) }
    fun clearWall(c: Context) { runCatching { if (Build.VERSION.SDK_INT >= 24) WallpaperManager.getInstance(c).clear(WallpaperManager.FLAG_LOCK) } }
}
