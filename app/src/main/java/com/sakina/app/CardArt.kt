package com.sakina.app

import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/** Belle carte (fond vert, motif, cadre doré) avec la doua en arabe : affichée en grand sur l'écran verrouillé. */
object CardArt {
    fun render(ar: String, sub: String): Bitmap {
        val w = 1080; val h = 600
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val cv = Canvas(b)
        val bg = Paint().apply { shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), intArrayOf(0xFF0B2E22.toInt(), 0xFF0E4A37.toInt(), 0xFF145C45.toInt()), null, Shader.TileMode.CLAMP) }
        cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
        // motif d'étoiles à 8 branches, très discret
        val pat = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x14E9C46A; style = Paint.Style.STROKE; strokeWidth = 2f }
        var y = 0f
        while (y < h + 90) { var x = if ((y / 90).toInt() % 2 == 0) 0f else 45f
            while (x < w + 90) { cv.save(); cv.translate(x, y); for (r in 0..1) { cv.rotate(45f * r); cv.drawRect(-18f, -18f, 18f, 18f, pat) }; cv.restore(); x += 90f }
            y += 90f }
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE9C46A.toInt(); style = Paint.Style.STROKE; strokeWidth = 4f }
        cv.drawRoundRect(RectF(28f, 28f, w - 28f, h - 28f), 36f, 36f, gold)
        gold.strokeWidth = 1.5f; cv.drawRoundRect(RectF(42f, 42f, w - 42f, h - 42f), 28f, 28f, gold)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF8EED2.toInt(); typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD) }
        var size = 64f; var lay: StaticLayout
        do { tp.textSize = size
            lay = StaticLayout.Builder.obtain(ar, 0, ar.length, tp, w - 160).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(10f, 1f).build()
            size -= 4f } while (lay.height > h - 200 && size > 28f)
        cv.save(); cv.translate(80f, (h - 70 - lay.height) / 2f); lay.draw(cv); cv.restore()
        val sp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE9C46A.toInt(); textSize = 30f; textAlign = Paint.Align.CENTER }
        cv.drawText(sub.take(60), w / 2f, h - 66f, sp)
        return b
    }
}
