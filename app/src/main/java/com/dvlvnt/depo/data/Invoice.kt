package com.dvlvnt.depo.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/** Satıştan fatura belgesi (PDF) ve e-fatura için UBL-TR taslağı (XML) üretir. */
object Invoice {

    private fun dec(v: Double, d: Int = 2) = String.format(TR, "%,.${d}f", v)
    private fun unitTxt(v: Double): String = dec(v, 4).trimEnd('0').let { if (it.endsWith(',')) it + "00" else if (it.substringAfter(',').length < 2) it + "0" else it }

    /** e-Arşiv karekodu (GİB'in fatura üzerindeki karekod içeriğine benzer JSON) */
    private fun qrText(co: Company, s: Sale, t: Totals): String {
        fun a(k: Long) = String.format(Locale.US, "%.2f", k / 100.0)
        val sb = StringBuilder("{")
        sb.append("\"vkntckn\":\"${co.vkn}\",\"avkntckn\":\"${s.cust.taxNo.ifBlank { "11111111111" }}\",")
        sb.append("\"senaryo\":\"${co.scenario}\",\"tip\":\"SATIS\",\"tarih\":\"${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(s.ts)}\",")
        sb.append("\"no\":\"${s.no}\",\"ettn\":\"${s.ettn}\",\"parabirimi\":\"TRY\",\"malhizmettoplam\":\"${a(t.baseGross)}\",")
        t.vat.forEach { (r, v) -> sb.append("\"kdvmatrah($r)\":\"${a(s.items.filter { it.vat == r }.sumOf { it.line().base })}\",\"hesaplanankdv($r)\":\"${a(v)}\",") }
        sb.append("\"vergidahil\":\"${a(t.total)}\",\"odenecek\":\"${a(t.total)}\"}")
        return sb.toString()
    }

    fun pdf(c: Context, co: Company, s: Sale): File {
        val doc = PdfDocument()
        val W = 595f; val H = 842f; val M = 40f
        val reg = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        val bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        fun p(size: Float, b: Boolean = false, color: Int = Color.BLACK, align: Paint.Align = Paint.Align.LEFT) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = if (b) bold else reg; this.color = color; textAlign = align }
        val gridC = Color.rgb(40, 40, 40)
        val grid = Paint().apply { color = gridC; strokeWidth = 0.7f; style = Paint.Style.STROKE }
        val thick = Paint().apply { color = Color.BLACK; strokeWidth = 2.2f }
        val headTxt = Color.rgb(70, 70, 70)

        fun wrap(t: String, paint: Paint, w: Float): List<String> {
            val out = ArrayList<String>()
            t.split('\n').forEach { para ->
                var cur = ""
                para.split(' ').forEach { word ->
                    val tryS = if (cur.isEmpty()) word else "$cur $word"
                    if (paint.measureText(tryS) <= w) cur = tryS
                    else {
                        if (cur.isNotEmpty()) out += cur
                        cur = word
                        while (paint.measureText(cur) > w && cur.length > 1) {
                            var k = cur.length; while (k > 1 && paint.measureText(cur.take(k)) > w) k--
                            out += cur.take(k); cur = cur.drop(k)
                        }
                    }
                }
                out += cur
            }
            return out
        }

        val t = s.totals()
        val date = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(s.ts)
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(s.ts)
        val title = when (co.scenario) { "EARSIVFATURA" -> "e-Arşiv Fatura"; else -> "e-Fatura" }
        val logo = co.logo?.let { Photos.load(c, it) }
        val qr = runCatching {
            com.google.zxing.qrcode.QRCodeWriter().encode(qrText(co, s, t), com.google.zxing.BarcodeFormat.QR_CODE, 0, 0, mapOf(com.google.zxing.EncodeHintType.MARGIN to 0, com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8"))
        }.getOrNull()

        // kalem tablosu sütunları
        val widths = floatArrayOf(20f, 52f, 110f, 38f, 58f, 32f, 42f, 32f, 49f, 28f, 54f)
        val heads = listOf("Sıra No", "Ürün Kodu", "Mal Hizmet", "Miktar", "Birim Fiyat", "İskonto Oranı", "İskonto Tutarı", "KDV Oranı", "KDV Tutarı", "Diğer Vergiler", "Mal Hizmet Tutarı")
        val xs = FloatArray(widths.size + 1).also { it[0] = M; for (i in widths.indices) it[i + 1] = it[i] + widths[i] }
        val cell = p(6.6f)
        val headP = p(6.6f, true, headTxt, Paint.Align.CENTER)

        var page: PdfDocument.Page? = null
        lateinit var cv: android.graphics.Canvas
        var y = 0f
        var pageNo = 0

        /** Sol/sağ etiket–değer tablosu */
        fun kvTable(x: Float, y0: Float, lw: Float, vw: Float, rows: List<Pair<String, String>>, size: Float, labelBold: Boolean): Float {
            var yy = y0
            val lp = p(size, labelBold); val vp = p(size)
            rows.forEach { (k, v) ->
                val kl = wrap(k, lp, lw - 4); val vl = wrap(v, vp, vw - 4)
                val h = maxOf(kl.size, vl.size) * (size + 1.6f) + 3
                cv.drawRect(x, yy, x + lw, yy + h, grid); cv.drawRect(x + lw, yy, x + lw + vw, yy + h, grid)
                kl.forEachIndexed { i, l -> cv.drawText(l, x + 2, yy + size + 1 + i * (size + 1.6f), lp) }
                vl.forEachIndexed { i, l -> cv.drawText(l, x + lw + 2, yy + size + 1 + i * (size + 1.6f), vp) }
                yy += h
            }
            return yy
        }

        fun tableHead() {
            val hl = heads.mapIndexed { i, h -> wrap(h, headP, widths[i] - 3) }
            val h = hl.maxOf { it.size } * 8f + 6
            for (i in widths.indices) {
                cv.drawRect(xs[i], y, xs[i + 1], y + h, grid)
                val top = y + (h - hl[i].size * 8f) / 2 + 6.2f
                hl[i].forEachIndexed { k, l -> cv.drawText(l, (xs[i] + xs[i + 1]) / 2, top + k * 8f, headP) }
            }
            cv.drawRect(M, y, xs.last(), y + h, Paint().apply { color = Color.BLACK; strokeWidth = 1.4f; style = Paint.Style.STROKE })
            y += h
        }

        fun newPage(first: Boolean) {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), pageNo).create())
            cv = page!!.canvas
            // ---- üst: satıcı ----
            cv.drawLine(M, 26f, M + 190, 26f, thick)
            var ly = 40f
            val sp = p(6.8f)
            listOfNotNull(
                co.title.ifBlank { "FİRMA ÜNVANI (Ayarlar'dan girin)" },
                co.address.takeIf { it.isNotBlank() },
                listOf(co.district, co.city).filter { it.isNotBlank() }.joinToString("/ ").takeIf { it.isNotBlank() },
                co.phone.takeIf { it.isNotBlank() }?.let { "Tel: $it" },
                co.web.takeIf { it.isNotBlank() }?.let { "Web Sitesi: $it" },
                co.email.takeIf { it.isNotBlank() }?.let { "E-Posta: $it" },
                co.taxOffice.takeIf { it.isNotBlank() }?.let { "Vergi Dairesi: $it" },
                co.tradeReg.takeIf { it.isNotBlank() }?.let { "TİCARETSİCİLNO: $it" },
                co.mersis.takeIf { it.isNotBlank() }?.let { "MERSİSNO: $it" },
                co.vkn.takeIf { it.isNotBlank() }?.let { (if (it.length == 11) "TCKN: " else "VKN: ") + it },
            ).forEach { l -> wrap(l, sp, 188f).forEach { cv.drawText(it, M, ly, sp); ly += 9f } }
            ly += 1
            cv.drawLine(M, ly, M + 190, ly, thick)
            // ---- orta: logo ve başlık ----
            val cx = 296f
            if (logo != null) {
                val box = 64f
                val sc = minOf(box / logo.width, box / logo.height)
                val lw = logo.width * sc; val lh = logo.height * sc
                cv.drawBitmap(logo, null, android.graphics.RectF(cx - lw / 2, 40f + (box - lh) / 2, cx + lw / 2, 40f + (box - lh) / 2 + lh), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            cv.drawText(title, cx, 114f, p(9f, true, Color.rgb(60, 60, 60), Paint.Align.CENTER))
            if (s.cancelled) cv.drawText("İPTAL", cx, 128f, p(11f, true, Color.rgb(190, 30, 30), Paint.Align.CENTER))
            // ---- sağ üst: kısa tablo ve karekod ----
            val topRows = listOfNotNull(
                co.web.takeIf { it.isNotBlank() }?.let { "Web Adresi:" to it },
                "Ödeme Şekli:" to s.pay,
                "Ödeme Tarihi:" to SimpleDateFormat("yyyy-MM-dd", Locale.US).format(s.ts),
                s.delivery?.let { "Teslim Tarihi:" to it },
                if (s.install) "Kurulum:" to "Yapılacak" else null,
            )
            val ry1 = kvTable(338f, 10f, 42f, 74f, topRows, 6.2f, false)
            qr?.let { m ->
                val size = 86f; val qx = W - M - size + 4; val qy = 12f
                val cellQ = size / m.width
                val bp = Paint().apply { color = Color.BLACK }
                for (yy in 0 until m.height) for (xx in 0 until m.width) if (m.get(xx, yy))
                    cv.drawRect(qx + xx * cellQ, qy + yy * cellQ, qx + (xx + 1) * cellQ + 0.2f, qy + (yy + 1) * cellQ + 0.2f, bp)
            }
            y = maxOf(ly, ry1, 112f) + 10

            if (first) {
                // ---- alıcı ----
                val by0 = y
                cv.drawLine(M, by0, M + 190, by0, thick)
                var cy = by0 + 12
                cv.drawText("SAYIN", M, cy, p(7f, true)); cy += 9
                val cu = s.cust
                listOfNotNull(
                    cu.name.ifBlank { "Nihai Tüketici" },
                    cu.address.takeIf { it.isNotBlank() },
                    listOf(cu.district, cu.city).filter { it.isNotBlank() }.joinToString(" ").takeIf { it.isNotBlank() },
                    "",
                    "E-Posta: " + cu.email,
                    "Tel: " + cu.phone,
                    cu.taxOffice.takeIf { it.isNotBlank() }?.let { "Vergi Dairesi: $it" },
                    (if (cu.taxNo.length == 10) "VKN: " else "TCKN: ") + cu.taxNo.ifBlank { "11111111111" },
                ).forEach { l -> wrap(l, sp, 270f).forEach { cv.drawText(it, M, cy, sp); cy += 9f } }
                cy += 1
                cv.drawLine(M, cy, M + 190, cy, thick)
                cy += 12
                cv.drawText("ETTN:", M, cy, p(6.8f, true)); cv.drawText(s.ettn, M + 22, cy, p(6.8f))
                // ---- sağ: belge bilgileri ----
                val ry2 = kvTable(
                    W - M - 140f, by0 + 6, 66f, 74f,
                    listOf(
                        "Özelleştirme No:" to "TR1.2", "Senaryo:" to co.scenario, "Fatura Tipi:" to "SATIS",
                        "Belge No:" to s.no, "Düzenleme Tarihi:" to date, "Düzenleme Zamanı:" to time,
                    ),
                    6.6f, true,
                )
                y = maxOf(cy + 8, ry2 + 10)
            }
            tableHead()
        }

        newPage(true)
        val rowP = p(6.6f, align = Paint.Align.RIGHT)
        s.items.forEachIndexed { i, it ->
            val l = it.line()
            val discBase = (l.disc / (1 + it.vat / 100.0)).toLong()
            val texts = listOf(
                "${i + 1}", it.code,
                it.name + if (it.serials.isNotEmpty()) "\nSeri No: " + it.serials.joinToString(", ") else "",
                "${it.qty} Adet", unitTxt(l.unitBase) + " TL", "%" + dec(it.disc, 0), money(discBase) + " TL",
                "%" + dec(it.vat.toDouble()), money(l.vatAmt) + " TL", "", money(l.base) + " TL",
            )
            val lines = texts.mapIndexed { k, tx -> wrap(tx, cell, widths[k] - 4) }
            val h = lines.maxOf { it.size } * 8.2f + 5
            if (y + h > H - 60) { newPage(false) }
            for (k in widths.indices) {
                cv.drawRect(xs[k], y, xs[k + 1], y + h, grid)
                val right = k >= 3
                lines[k].forEachIndexed { j, ln ->
                    if (right) cv.drawText(ln, xs[k + 1] - 2, y + 8 + j * 8.2f, rowP) else cv.drawText(ln, xs[k] + 2, y + 8 + j * 8.2f, cell)
                }
            }
            y += h
        }
        cv.drawRect(M, y - 0.1f, xs.last(), y, grid)

        // ---- toplamlar ----
        val totRows = ArrayList<Pair<String, String>>()
        totRows += "Mal Hizmet Toplam Tutarı" to money(t.baseGross) + " TL"
        totRows += "Toplam İskonto" to money(t.disc) + " TL"
        totRows += "KDV Matrahı" to money(t.base) + " TL"
        t.vat.forEach { (r, v) -> totRows += "Hesaplanan KDV(%${dec(r.toDouble())})" to money(v) + " TL" }
        totRows += "Vergiler Dahil Toplam Tutar" to money(t.total) + " TL"
        totRows += "Ödenecek Tutar" to money(t.total) + " TL"
        if (y + totRows.size * 11 + 200 > H - 20) newPage(false)
        y += 12
        val tx0 = W - M - 240f; val tlw = 180f
        val lpb = p(6.8f, true, align = Paint.Align.RIGHT); val vpr = p(6.8f, align = Paint.Align.RIGHT)
        totRows.forEach { (k, v) ->
            cv.drawRect(tx0, y, tx0 + tlw, y + 11, grid); cv.drawRect(tx0 + tlw, y, W - M, y + 11, grid)
            cv.drawText(k, tx0 + tlw - 2, y + 8, lpb); cv.drawText(v, W - M - 2, y + 8, vpr)
            y += 11
        }
        cv.drawRect(tx0, y - totRows.size * 11, W - M, y, Paint().apply { color = Color.BLACK; strokeWidth = 1.4f; style = Paint.Style.STROKE })

        // ---- not kutusu ----
        y += 14
        val boxTop = y
        val np = p(6.8f); val nb = p(7f, true)
        var ny = boxTop + 12
        val tx = M + 14
        fun note(t2: String, pp: Paint = np, gap: Float = 9f) { wrap(t2, pp, W - 2 * M - 28).forEach { cv.drawText(it, tx, ny, pp); ny += gap } }
        note("YALNIZ " + inWords(t.total))
        co.footer.split('\n').filter { it.isNotBlank() }.forEach { note(it) }
        note("Satış No : ${s.no}")
        if (co.iban.isNotBlank()) note("IBAN: ${co.iban}")
        if (s.delivery != null) note("Teslimat: ${s.delivery}" + if (s.install) " · Kurulum yapılacak" else "")
        if (s.note.isNotBlank()) note("Not: " + s.note)
        ny += 10
        if (ny < H - 190) {
            note("Mal İade Edilen :", nb, 18f)
            listOf("Adı Soyadı:", "Adresi:", "İmzası:").forEach { cv.drawText(it, tx + 16, ny, np); ny += 18 }
            note("İade Edilen Malın:", nb, 18f)
            listOf("Cinsi:", "Miktarı:", "Birim Fiyat:", "Tutar:").forEach { cv.drawText(it, tx + 16, ny, np); ny += 18 }
        }
        val boxBottom = maxOf(ny + 6, H - 40)
        val bx = Paint().apply { color = Color.BLACK; strokeWidth = 1.4f; style = Paint.Style.STROKE }
        cv.drawLine(M, boxTop, W - M, boxTop, bx); cv.drawLine(M, boxTop, M, boxBottom, bx); cv.drawLine(W - M, boxTop, W - M, boxBottom, bx)
        cv.drawText("Bu belge Depo uygulamasıyla hazırlanmıştır. Resmî e-Arşiv/e-Fatura kaydı entegratör üzerinden yapılır.", W / 2, H - 18, p(5.6f, color = Color.rgb(120, 120, 120), align = Paint.Align.CENTER))
        doc.finishPage(page)

        val dir = File(c.cacheDir, "out").apply { mkdirs() }
        val f = File(dir, "Fatura-${s.no}.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        return f
    }

    private fun x(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun a(k: Long) = String.format(Locale.US, "%.2f", k / 100.0)

    private fun party(tag: String, name: String, taxNo: String, office: String, addr: String, district: String, city: String, phone: String, mail: String): String {
        val isPerson = taxNo.length == 11
        val first = name.substringBeforeLast(' ', name); val last = name.substringAfterLast(' ', "")
        return """
  <cac:$tag>
    <cac:Party>
      <cac:PartyIdentification><cbc:ID schemeID="${if (isPerson) "TCKN" else "VKN"}">${x(taxNo.ifBlank { "11111111111" })}</cbc:ID></cac:PartyIdentification>
      ${if (!isPerson) "<cac:PartyName><cbc:Name>${x(name)}</cbc:Name></cac:PartyName>" else ""}
      <cac:PostalAddress>
        <cbc:StreetName>${x(addr)}</cbc:StreetName>
        <cbc:CitySubdivisionName>${x(district)}</cbc:CitySubdivisionName>
        <cbc:CityName>${x(city)}</cbc:CityName>
        <cac:Country><cbc:Name>Türkiye</cbc:Name></cac:Country>
      </cac:PostalAddress>
      ${if (office.isNotBlank()) "<cac:PartyTaxScheme><cac:TaxScheme><cbc:Name>${x(office)}</cbc:Name></cac:TaxScheme></cac:PartyTaxScheme>" else ""}
      <cac:Contact><cbc:Telephone>${x(phone)}</cbc:Telephone><cbc:ElectronicMail>${x(mail)}</cbc:ElectronicMail></cac:Contact>
      ${if (isPerson) "<cac:Person><cbc:FirstName>${x(first)}</cbc:FirstName><cbc:FamilyName>${x(last)}</cbc:FamilyName></cac:Person>" else ""}
    </cac:Party>
  </cac:$tag>"""
    }

    /** UBL-TR 1.2 taslağı: entegratörün "XML yükle" özelliğiyle içeri alınabilir (imzayı entegratör atar). */
    fun xml(c: Context, co: Company, s: Sale): File {
        val t = s.totals()
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(s.ts)
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(s.ts)
        val lines = s.items.mapIndexed { i, it ->
            val l = it.line()
            val discBase = (l.disc / (1 + it.vat / 100.0)).toLong()
            """
  <cac:InvoiceLine>
    <cbc:ID>${i + 1}</cbc:ID>
    <cbc:InvoicedQuantity unitCode="C62">${it.qty}</cbc:InvoicedQuantity>
    <cbc:LineExtensionAmount currencyID="TRY">${a(l.base)}</cbc:LineExtensionAmount>
    ${if (discBase > 0) "<cac:AllowanceCharge><cbc:ChargeIndicator>false</cbc:ChargeIndicator><cbc:MultiplierFactorNumeric>${String.format(Locale.US, "%.4f", it.disc / 100)}</cbc:MultiplierFactorNumeric><cbc:Amount currencyID=\"TRY\">${a(discBase)}</cbc:Amount><cbc:BaseAmount currencyID=\"TRY\">${a(l.base + discBase)}</cbc:BaseAmount></cac:AllowanceCharge>" else ""}
    <cac:TaxTotal>
      <cbc:TaxAmount currencyID="TRY">${a(l.vatAmt)}</cbc:TaxAmount>
      <cac:TaxSubtotal>
        <cbc:TaxableAmount currencyID="TRY">${a(l.base)}</cbc:TaxableAmount>
        <cbc:TaxAmount currencyID="TRY">${a(l.vatAmt)}</cbc:TaxAmount>
        <cbc:Percent>${it.vat}</cbc:Percent>
        <cac:TaxCategory><cac:TaxScheme><cbc:Name>KDV</cbc:Name><cbc:TaxTypeCode>0015</cbc:TaxTypeCode></cac:TaxScheme></cac:TaxCategory>
      </cac:TaxSubtotal>
    </cac:TaxTotal>
    <cac:Item>
      <cbc:Name>${x(it.name)}</cbc:Name>
      <cac:SellersItemIdentification><cbc:ID>${x(it.code)}</cbc:ID></cac:SellersItemIdentification>
      ${it.serials.joinToString("") { sn -> "<cac:ItemInstance><cbc:SerialID>${x(sn)}</cbc:SerialID></cac:ItemInstance>" }}
    </cac:Item>
    <cac:Price><cbc:PriceAmount currencyID="TRY">${String.format(Locale.US, "%.4f", l.unitBase)}</cbc:PriceAmount></cac:Price>
  </cac:InvoiceLine>"""
        }.joinToString("")
        val subs = s.items.groupBy { it.vat }.map { (r, its) ->
            val ls = its.map { it.line() }
            """
    <cac:TaxSubtotal>
      <cbc:TaxableAmount currencyID="TRY">${a(ls.sumOf { it.base })}</cbc:TaxableAmount>
      <cbc:TaxAmount currencyID="TRY">${a(ls.sumOf { it.vatAmt })}</cbc:TaxAmount>
      <cbc:Percent>$r</cbc:Percent>
      <cac:TaxCategory><cac:TaxScheme><cbc:Name>KDV</cbc:Name><cbc:TaxTypeCode>0015</cbc:TaxTypeCode></cac:TaxScheme></cac:TaxCategory>
    </cac:TaxSubtotal>"""
        }.joinToString("")
        val cu = s.cust
        val body = """<?xml version="1.0" encoding="UTF-8"?>
<Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
  xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2"
  xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
  <cbc:UBLVersionID>2.1</cbc:UBLVersionID>
  <cbc:CustomizationID>TR1.2</cbc:CustomizationID>
  <cbc:ProfileID>${co.scenario}</cbc:ProfileID>
  <cbc:ID>${x(s.no)}</cbc:ID>
  <cbc:CopyIndicator>false</cbc:CopyIndicator>
  <cbc:UUID>${s.ettn}</cbc:UUID>
  <cbc:IssueDate>$date</cbc:IssueDate>
  <cbc:IssueTime>$time</cbc:IssueTime>
  <cbc:InvoiceTypeCode>SATIS</cbc:InvoiceTypeCode>
  ${listOf("YALNIZ " + inWords(t.total), co.footer, s.note).filter { it.isNotBlank() }.joinToString("\n  ") { "<cbc:Note>${x(it)}</cbc:Note>" }}
  <cbc:DocumentCurrencyCode>TRY</cbc:DocumentCurrencyCode>
  <cbc:LineCountNumeric>${s.items.size}</cbc:LineCountNumeric>
${party("AccountingSupplierParty", co.title, co.vkn, co.taxOffice, co.address, co.district, co.city, co.phone, co.email)}
${party("AccountingCustomerParty", cu.name, cu.taxNo, cu.taxOffice, cu.address, cu.district, cu.city, cu.phone, cu.email)}
  <cac:PaymentMeans><cbc:PaymentMeansCode>${when (s.pay) { "Nakit" -> "10"; "Kredi kartı" -> "48"; "Havale/EFT" -> "42"; else -> "1" }}</cbc:PaymentMeansCode></cac:PaymentMeans>
  <cac:TaxTotal>
    <cbc:TaxAmount currencyID="TRY">${a(t.vatSum)}</cbc:TaxAmount>$subs
  </cac:TaxTotal>
  <cac:LegalMonetaryTotal>
    <cbc:LineExtensionAmount currencyID="TRY">${a(t.base)}</cbc:LineExtensionAmount>
    <cbc:TaxExclusiveAmount currencyID="TRY">${a(t.base)}</cbc:TaxExclusiveAmount>
    <cbc:TaxInclusiveAmount currencyID="TRY">${a(t.total)}</cbc:TaxInclusiveAmount>
    <cbc:AllowanceTotalAmount currencyID="TRY">${a(t.disc)}</cbc:AllowanceTotalAmount>
    <cbc:PayableAmount currencyID="TRY">${a(t.total)}</cbc:PayableAmount>
  </cac:LegalMonetaryTotal>$lines
</Invoice>
"""
        val dir = File(c.cacheDir, "out").apply { mkdirs() }
        return File(dir, "Fatura-${s.no}.xml").apply { writeText(body) }
    }
}
