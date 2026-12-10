package com.sakina.app

import android.content.Context

/** Textes des notifications dans la langue choisie dans l'application. */
object Tx {
    private val P = mapOf(
        "fr" to arrayOf("Fajr", "Lever du soleil", "Dhuhr", "Asr", "Maghrib", "Isha"),
        "en" to arrayOf("Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"),
        "ar" to arrayOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"),
        "tr" to arrayOf("Sabah", "Güneş", "Öğle", "İkindi", "Akşam", "Yatsı"),
        "id" to arrayOf("Subuh", "Terbit", "Zuhur", "Asar", "Magrib", "Isya"),
        "ur" to arrayOf("فجر", "طلوع", "ظہر", "عصر", "مغرب", "عشاء"))
    private val M = mapOf(
        "en" to mapOf("dhT" to "📿 A moment of dhikr", "sdT" to "🤲 Your charity of the week", "locOff" to "📍 Turn on location for exact times where you are. Meanwhile, Sakinati uses your last position.", "qadaP" to "🕌 %n prayer(s) to make up", "qadaPB" to "Make up one now with your Isha: one step at a time, Allah loves constancy.", "doneF" to "✅ I fasted today", "doneP" to "✅ I made one up", "later" to "⏰ Later", "bravo" to "🤍 May Allah accept it! Left: %n", "bravoEnd" to "🎉 All made up, alhamdulillah!", "haidT" to "🌸 %p · a moment of dhikr", "qadaB2" to "Tomorrow: fast to make up a day. Every day brings you closer, in shā' Allāh.", "before" to "%p in 15 min", "now" to "It's time to pray", "adM" to "☀️ Morning adhkar", "adE" to "🌙 Evening adhkar", "heart" to "5 minutes for your heart",
            "quran" to "📖 Quran: your page of the day", "khatma" to "Continue your khatma", "eau" to "💧 A glass of water", "eauB" to "Bismillah… and Alhamdulillah after drinking.",
            "tasb" to "📿 A moment of tasbih", "tasbB" to "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ ×100: sins erased (Bukhari).", "qada" to "🌙 Fasts to make up: %n day(s)", "qadaB" to "Fast tomorrow to make up a day, in shā' Allāh.", "ram" to "Ramadan in %n days.", "occ" to "An occasion is coming"),
        "ar" to mapOf("dhT" to "📿 لحظة ذكر", "sdT" to "🤲 صدقتك هذا الأسبوع", "locOff" to "📍 فعّل الموقع لمواقيت دقيقة حيث أنت، وإلى ذلك يستعمل سكينتي آخر موقع معروف.", "qadaP" to "🕌 %n صلاة للقضاء", "qadaPB" to "اقضِ واحدة الآن مع العشاء، خطوة خطوة، وأحب الأعمال إلى الله أدومها.", "doneF" to "✅ صمت اليوم", "doneP" to "✅ قضيت صلاة", "later" to "⏰ لاحقًا", "bravo" to "🤍 تقبّل الله منك! المتبقي: %n", "bravoEnd" to "🎉 أتممت القضاء، الحمد لله!", "haidT" to "🌸 %p · وقت للذكر", "qadaB2" to "غدًا: صم يومًا من القضاء، كل يوم يقرّبك، إن شاء الله.", "before" to "بقيت 15 دقيقة على %p", "now" to "حان وقت الصلاة", "adM" to "☀️ أذكار الصباح", "adE" to "🌙 أذكار المساء", "heart" to "خمس دقائق لقلبك",
            "quran" to "📖 وردك من القرآن", "khatma" to "تابع ختمتك", "eau" to "💧 كوب من الماء", "eauB" to "بسم الله… والحمد لله بعد الشرب.",
            "tasb" to "📿 لحظة تسبيح", "tasbB" to "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ مئة مرة: حُطّت خطاياه (البخاري).", "qada" to "🌙 قضاء الصيام: %n يوم", "qadaB" to "صم غدًا لتقضي يومًا، إن شاء الله.", "ram" to "رمضان بعد %n يومًا.", "occ" to "مناسبة قادمة"),
        "tr" to mapOf("dhT" to "📿 Bir an zikir", "sdT" to "🤲 Haftanın sadakası", "locOff" to "📍 Bulunduğun yerde doğru vakitler için konumu aç. Bu arada son konum kullanılıyor.", "qadaP" to "🕌 %n kaza namazı", "qadaPB" to "Yatsı ile birini şimdi kıl: adım adım, Allah devamlılığı sever.", "doneF" to "✅ Bugün oruç tuttum", "doneP" to "✅ Birini kıldım", "later" to "⏰ Sonra", "bravo" to "🤍 Allah kabul etsin! Kalan: %n", "bravoEnd" to "🎉 Hepsi tamam, elhamdülillah!", "haidT" to "🌸 %p · zikir zamanı", "qadaB2" to "Yarın bir gün kaza orucu tut, inşallah.", "before" to "%p 15 dk sonra", "now" to "Namaz vakti geldi", "adM" to "☀️ Sabah zikirleri", "adE" to "🌙 Akşam zikirleri", "heart" to "Kalbin için 5 dakika",
            "quran" to "📖 Kur'an: günün sayfası", "khatma" to "Hatmine devam et", "eau" to "💧 Bir bardak su", "eauB" to "Bismillah… içtikten sonra Elhamdülillah.",
            "tasb" to "📿 Tesbih zamanı", "tasbB" to "Sübhanallahi ve bihamdihi ×100: günahlar silinir (Buhârî).", "qada" to "🌙 Kaza orucu: %n gün", "qadaB" to "Yarın oruç tutarak bir gün kaza et, inşallah.", "ram" to "Ramazan'a %n gün.", "occ" to "Özel bir gün yaklaşıyor"),
        "id" to mapOf("dhT" to "📿 Sejenak dzikir", "sdT" to "🤲 Sedekah pekan ini", "locOff" to "📍 Aktifkan lokasi untuk waktu yang tepat. Sementara itu, Sakinati memakai lokasi terakhir.", "qadaP" to "🕌 %n salat untuk diqada", "qadaPB" to "Qada satu sekarang bersama Isya: sedikit demi sedikit, Allah mencintai yang konsisten.", "doneF" to "✅ Saya puasa hari ini", "doneP" to "✅ Saya mengqada satu", "later" to "⏰ Nanti", "bravo" to "🤍 Semoga Allah menerima! Sisa: %n", "bravoEnd" to "🎉 Semua selesai, alhamdulillah!", "haidT" to "🌸 %p · waktu dzikir", "qadaB2" to "Besok: puasa qada satu hari, insya Allah.", "before" to "%p 15 menit lagi", "now" to "Waktunya salat", "adM" to "☀️ Dzikir pagi", "adE" to "🌙 Dzikir petang", "heart" to "5 menit untuk hatimu",
            "quran" to "📖 Qur'an: halaman hari ini", "khatma" to "Lanjutkan khatammu", "eau" to "💧 Segelas air", "eauB" to "Bismillah… dan Alhamdulillah setelah minum.",
            "tasb" to "📿 Waktu tasbih", "tasbB" to "Subhanallahi wa bihamdihi ×100: dosa dihapus (Bukhari).", "qada" to "🌙 Utang puasa: %n hari", "qadaB" to "Puasa besok untuk mengganti satu hari, insya Allah.", "ram" to "Ramadan %n hari lagi.", "occ" to "Momen istimewa akan tiba"),
        "ur" to mapOf("dhT" to "📿 ذکر کا ایک لمحہ", "sdT" to "🤲 اس ہفتے کا صدقہ", "locOff" to "📍 درست اوقات کے لیے لوکیشن آن کریں۔ تب تک آخری مقام استعمال ہوگا۔", "qadaP" to "🕌 %n قضا نمازیں", "qadaPB" to "عشاء کے ساتھ ابھی ایک قضا پڑھیں، تھوڑا تھوڑا، اللہ کو مستقل عمل پسند ہے۔", "doneF" to "✅ آج روزہ رکھا", "doneP" to "✅ ایک قضا پڑھ لی", "later" to "⏰ بعد میں", "bravo" to "🤍 اللہ قبول فرمائے! باقی: %n", "bravoEnd" to "🎉 سب مکمل، الحمد للہ!", "haidT" to "🌸 %p · ذکر کا وقت", "qadaB2" to "کل ایک قضا روزہ رکھیں، ان شاء اللہ۔", "before" to "%p میں 15 منٹ", "now" to "نماز کا وقت ہو گیا", "adM" to "☀️ صبح کے اذکار", "adE" to "🌙 شام کے اذکار", "heart" to "آپ کے دل کے لیے 5 منٹ",
            "quran" to "📖 قرآن: آج کا صفحہ", "khatma" to "اپنا ختم جاری رکھیں", "eau" to "💧 ایک گلاس پانی", "eauB" to "بسم اللہ… پینے کے بعد الحمد للہ۔",
            "tasb" to "📿 تسبیح کا وقت", "tasbB" to "سبحان اللہ وبحمدہ 100 بار: گناہ معاف (بخاری)۔", "qada" to "🌙 قضا روزے: %n دن", "qadaB" to "کل روزہ رکھ کر ایک دن قضا کریں، ان شاء اللہ۔", "ram" to "رمضان میں %n دن۔", "occ" to "ایک موقع قریب ہے"))
    fun lang(c: Context) = Store.lang(c)
    fun prayer(c: Context, i: Int) = (P[lang(c)] ?: P.getValue("fr")).getOrElse(i) { "" }
    /** null = garder le texte français d'origine. */
    fun t(c: Context, k: String): String? = M[lang(c)]?.get(k)
}
