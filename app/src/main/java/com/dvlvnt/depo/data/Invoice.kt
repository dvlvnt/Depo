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

    fun pdf(c: Context, co: Company, s: Sale): File {
        val doc = PdfDocument()
        val W = 595f; val H = 842f; val M = 36f
        val reg = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        val bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        fun p(size: Float, b: Boolean = false, color: Int = Color.BLACK, align: Paint.Align = Paint.Align.LEFT) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = if (b) bold else reg; this.color = color; textAlign = align }
        val line = Paint().apply { color = Color.rgb(170, 170, 170); strokeWidth = 0.6f }
        val gray = Color.rgb(90, 90, 90)

        /** Metni genişliğe göre satırlara böler */
        fun wrap(t: String, paint: Paint, w: Float): List<String> {
            val out = ArrayList<String>()
            t.split('\n').forEach { para ->
                var cur = ""
                para.split(' ').forEach { word ->
                    val tryS = if (cur.isEmpty()) word else "$cur $word"
                    if (paint.measureText(tryS) <= w) cur = tryS
                    else { if (cur.isNotEmpty()) out += cur; cur = word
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

        // sütunlar: sıra, kod, açıklama, miktar, birim fiyat, isk %, isk tutar, kdv %, kdv tutar, tutar
        val cols = floatArrayOf(M, M + 22, M + 90, M + 250, M + 290, M + 352, M + 380, M + 420, M + 450, M + 495, W - M)
        val heads = listOf("Sıra", "Ürün Kodu", "Mal Hizmet", "Miktar", "Birim Fiyat", "İsk.%", "İsk. Tutarı", "KDV%", "KDV Tutarı", "Tutar")
        val f8 = p(7.6f); val f8b = p(7.4f, true)

        var page: PdfDocument.Page? = null
        var cv: android.graphics.Canvas? = null
        var y = 0f
        var pageNo = 0

        fun header() {
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), pageNo).create())
            val c0 = page!!.canvas; cv = c0
            y = M + 4
            // satıcı
            var ly = y + 8
            wrap(co.title.ifBlank { "FİRMA ÜNVANI (Ayarlar'dan girin)" }, p(10f, true), 260f).forEach { c0.drawText(it, M, ly, p(10f, true)); ly += 13 }
            listOfNotNull(
                co.address.takeIf { it.isNotBlank() },
                listOf(co.district, co.city).filter { it.isNotBlank() }.joinToString(" / ").takeIf { it.isNotBlank() },
                co.phone.takeIf { it.isNotBlank() }?.let { "Tel: $it" },
                co.web.takeIf { it.isNotBlank() }?.let { "Web Sitesi: $it" },
                co.email.takeIf { it.isNotBlank() }?.let { "E-Posta: $it" },
                co.taxOffice.takeIf { it.isNotBlank() }?.let { "Vergi Dairesi: $it" },
                co.vkn.takeIf { it.isNotBlank() }?.let { "VKN: $it" },
                co.tradeReg.takeIf { it.isNotBlank() }?.let { "Ticaret Sicil No: $it" },
                co.mersis.takeIf { it.isNotBlank() }?.let { "MERSİS No: $it" },
            ).forEach { l -> wrap(l, p(8f), 260f).forEach { c0.drawText(it, M, ly, p(8f)); ly += 10.5f } }
            // başlık
            val title = when (co.scenario) { "EARSIVFATURA" -> "e-Arşiv Fatura"; "TICARIFATURA", "TEMELFATURA" -> "e-Fatura"; else -> "Fatura" }
            c0.drawText(title, W / 2 + 40, M + 20, p(13f, true, align = Paint.Align.CENTER))
            if (s.cancelled) c0.drawText("İPTAL", W / 2 + 40, M + 38, p(13f, true, Color.rgb(190, 30, 30), Paint.Align.CENTER))
            // sağ bilgi kutusu
            val bx = W - M - 175f
            var ry = M + 50
            listOf(
                "Özelleştirme No" to "TR1.2", "Senaryo" to co.scenario, "Fatura Tipi" to "SATIS", "Belge No" to s.no,
                "Düzenleme Tarihi" to date, "Düzenleme Zamanı" to time, "Ödeme Şekli" to s.pay,
            ).forEach { (k, v) ->
                c0.drawText("$k:", bx, ry, p(8f, true)); c0.drawText(v, bx + 80, ry, p(8f)); ry += 11
            }
            y = maxOf(ly, ry) + 10
            c0.drawLine(M, y, W - M, y, line); y += 14
            // alıcı
            c0.drawText("SAYIN", M, y, p(8.5f, true)); y += 12
            val cu = s.cust
            wrap(cu.name.ifBlank { "Nihai Tüketici" }, p(9.5f, true), 300f).forEach { c0.drawText(it, M, y, p(9.5f, true)); y += 12 }
            listOfNotNull(
                cu.address.takeIf { it.isNotBlank() },
                listOf(cu.district, cu.city).filter { it.isNotBlank() }.joinToString(" / ").takeIf { it.isNotBlank() },
                cu.email.takeIf { it.isNotBlank() }?.let { "E-Posta: $it" },
                cu.phone.takeIf { it.isNotBlank() }?.let { "Tel: $it" },
                cu.taxOffice.takeIf { it.isNotBlank() }?.let { "Vergi Dairesi: $it" },
                (if (cu.taxNo.length == 10) "VKN: " else "TCKN: ") + cu.taxNo.ifBlank { "11111111111" },
            ).forEach { l -> wrap(l, p(8f), 300f).forEach { c0.drawText(it, M, y, p(8f)); y += 10.5f } }
            y += 4
            c0.drawText("ETTN: ${s.ettn}", M, y, p(7.5f, color = gray)); y += 12
            // tablo başlığı
            c0.drawLine(M, y, W - M, y, line); y += 10
            heads.forEachIndexed { i, h ->
                val right = i >= 3
                c0.drawText(h, if (right) cols[i + 1] - 3 else cols[i] + 2, y, p(7f, true, align = if (right) Paint.Align.RIGHT else Paint.Align.LEFT))
            }
            y += 5; c0.drawLine(M, y, W - M, y, line); y += 11
        }

        header()
        s.items.forEachIndexed { i, it ->
            val l = it.line()
            val desc = wrap(it.name + if (it.serials.isNotEmpty()) "\nSeri No: " + it.serials.joinToString(", ") else "", f8, cols[3] - cols[2] - 6)
            val code = wrap(it.code, f8, cols[2] - cols[1] - 4)
            val rows = maxOf(desc.size, code.size)
            if (y + rows * 10 > H - 200) { doc.finishPage(page); header() }
            val c0 = cv!!
            c0.drawText("${i + 1}", cols[0] + 2, y, f8)
            code.forEachIndexed { k, s1 -> c0.drawText(s1, cols[1] + 2, y + k * 10, f8) }
            desc.forEachIndexed { k, s1 -> c0.drawText(s1, cols[2] + 2, y + k * 10, f8) }
            val vals = listOf(
                "${it.qty} Adet", unitTxt(l.unitBase) + " TL", "%" + dec(it.disc, 0), money((l.disc / (1 + it.vat / 100.0)).toLong()) + " TL",
                "%" + dec(it.vat.toDouble()), money(l.vatAmt) + " TL", money(l.base) + " TL",
            )
            vals.forEachIndexed { k, v -> c0.drawText(v, cols[k + 4] - 3, y, p(7.6f, align = Paint.Align.RIGHT)) }
            y += rows * 10 + 4
            c0.drawLine(M, y - 7, W - M, y - 7, line.apply { alpha = 90 }); line.alpha = 255
        }

        // toplamlar
        val c0 = cv!!
        y += 8
        val lx = W - M - 70; val tx = W - M
        fun tot(k: String, v: Long, b: Boolean = false) {
            c0.drawText(k, lx - 8, y, p(8.5f, b, align = Paint.Align.RIGHT)); c0.drawText(money(v) + " TL", tx, y, p(8.5f, b, align = Paint.Align.RIGHT)); y += 13
        }
        tot("Mal Hizmet Toplam Tutarı", t.baseGross)
        tot("Toplam İskonto", t.disc)
        tot("KDV Matrahı", t.base)
        t.vat.forEach { (r, v) -> tot("Hesaplanan KDV(%${dec(r.toDouble())})", v) }
        tot("Vergiler Dahil Toplam Tutar", t.total)
        tot("Ödenecek Tutar", t.total, true)

        y += 14
        c0.drawText("YALNIZ " + inWords(t.total), M, y, p(9f, true)); y += 14
        co.footer.split('\n').filter { it.isNotBlank() }.forEach { c0.drawText(it, M, y, p(8.5f)); y += 11 }
        if (co.iban.isNotBlank()) { c0.drawText("IBAN: ${co.iban}", M, y, p(8.5f)); y += 11 }
        if (s.delivery != null) { c0.drawText("Teslimat: ${showDay(s.delivery)}" + if (s.install) " · Kurulum yapılacak" else "", M, y, p(8.5f)); y += 11 }
        if (s.note.isNotBlank()) wrap("Not: " + s.note, p(8.5f), W - 2 * M).forEach { c0.drawText(it, M, y, p(8.5f)); y += 11 }
        c0.drawText("Bu belge Depo uygulamasıyla hazırlanmıştır. Resmî e-fatura/e-Arşiv numarası entegratörünüzden alınır.", W / 2, H - 22, p(6.5f, color = gray, align = Paint.Align.CENTER))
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
