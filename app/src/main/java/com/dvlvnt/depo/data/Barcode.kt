package com.dvlvnt.depo.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File

/**
 * Dükkân içi EAN-13 barkod. "2" ile başlayan barkodlar mağaza içi kullanım için ayrılmıştır,
 * üretici barkodlarıyla çakışmaz.
 */
object Barcode {
    private val L = listOf("0001101", "0011001", "0010011", "0111101", "0100011", "0110001", "0101111", "0111011", "0110111", "0001011")
    private val G = listOf("0100111", "0110011", "0011011", "0100001", "0011101", "0111001", "0000101", "0010001", "0001001", "0010111")
    private val R = listOf("1110010", "1100110", "1101100", "1000010", "1011100", "1001110", "1010000", "1000100", "1001000", "1110100")
    private val PARITY = listOf("LLLLLL", "LLGLGG", "LLGGLG", "LLGGGL", "LGLLGG", "LGGLLG", "LGGGLL", "LGLGLG", "LGLGGL", "LGGLGL")

    fun check(d12: String): Int {
        val s = d12.mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 1 else 3 }.sum()
        return (10 - s % 10) % 10
    }

    fun valid13(code: String) = code.length == 13 && code.all(Char::isDigit) && check(code.take(12)) == code.last() - '0'

    /** Kullanılmayan yeni bir mağaza içi barkod: 2900000 + 5 haneli sıra + kontrol */
    fun next(used: Collection<String>): String {
        val set = used.toHashSet()
        var n = used.filter { it.length == 13 && it.startsWith("2900000") }.mapNotNull { it.substring(7, 12).toIntOrNull() }.maxOrNull() ?: 0
        while (true) {
            n++
            val d12 = "2900000" + "%05d".format(n)
            val c = d12 + check(d12)
            if (c !in set) return c
        }
    }

    /** 95 modüllük 0/1 dizisi */
    fun bits(code: String): String {
        val d = code.map { it - '0' }
        val par = PARITY[d[0]]
        val sb = StringBuilder("101")
        for (i in 1..6) sb.append(if (par[i - 1] == 'L') L[d[i]] else G[d[i]])
        sb.append("01010")
        for (i in 7..12) sb.append(R[d[i]])
        sb.append("101")
        return sb.toString()
    }

    data class Label(val p: Product, val count: Int)

    /**
     * A4 etiket sayfası: 3 sütun × 8 satır (70×37 mm, yaygın hazır etiket kâğıdı).
     * EAN-13 olmayan barkodlar yazı olarak basılır.
     */
    fun labels(c: Context, list: List<Label>, showPrice: Boolean): File {
        val doc = PdfDocument()
        val W = 595f; val H = 842f
        val cols = 3; val rows = 8
        val cw = W / cols; val ch = H / rows
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
        fun p(size: Float, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL); textAlign = Paint.Align.CENTER
        }
        fun fit(t: String, paint: Paint, w: Float): String {
            if (paint.measureText(t) <= w) return t
            var k = t.length; while (k > 1 && paint.measureText(t.take(k) + "…") > w) k--
            return t.take(k) + "…"
        }
        val all = list.flatMap { l -> List(l.count.coerceAtLeast(0)) { l.p } }
        var page: PdfDocument.Page? = null
        all.forEachIndexed { i, pr ->
            val slot = i % (cols * rows)
            if (slot == 0) { page?.let { doc.finishPage(it) }; page = doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), i / (cols * rows) + 1).create()) }
            val cv = page!!.canvas
            val x0 = (slot % cols) * cw; val y0 = (slot / cols) * ch
            val cx = x0 + cw / 2
            val pad = 10f
            var y = y0 + pad + 9
            val tp = p(8.5f, true)
            cv.drawText(fit(pr.title, tp, cw - 2 * pad), cx, y, tp); y += 10
            val sub = listOf(pr.color, pr.code).filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotBlank()) { val sp = p(6.8f); cv.drawText(fit(sub, sp, cw - 2 * pad), cx, y, sp) }
            y += 4
            val code = pr.barcode
            val priceH = if (showPrice) 14f else 0f
            val barTop = y; val barBottom = y0 + ch - pad - 9 - priceH
            if (valid13(code)) {
                val b = bits(code)
                val mod = ((cw - 2 * pad - 12) / 95f).coerceAtMost(1.6f)
                val bx = cx - mod * 95 / 2
                b.forEachIndexed { k, bit ->
                    if (bit == '1') {
                        val guard = k < 3 || k in 45..49 || k >= 92
                        cv.drawRect(bx + k * mod, barTop, bx + (k + 1) * mod, barBottom + if (guard) 4 else 0, ink)
                    }
                }
                val np = p(7.5f)
                cv.drawText(code[0] + "  " + code.substring(1, 7) + "  " + code.substring(7), cx, barBottom + 10, np)
            } else if (code.isNotBlank()) {
                cv.drawText(code, cx, (barTop + barBottom) / 2, p(10f, true))
            }
            if (showPrice) cv.drawText(tl(pr.sell), cx, y0 + ch - pad, p(10.5f, true))
        }
        page?.let { doc.finishPage(it) }
        val f = File(File(c.cacheDir, "out").apply { mkdirs() }, "Etiket-${today()}.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        return f
    }
}
