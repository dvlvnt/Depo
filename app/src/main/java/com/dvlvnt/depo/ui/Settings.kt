package com.dvlvnt.depo.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import com.dvlvnt.depo.data.*

@Composable
fun Settings(vm: Vm) {
    val c = LocalContext.current
    var co by remember { mutableStateOf(vm.s.company) }
    var next by remember { mutableStateOf(vm.s.company.next.toString()) }
    var restore by remember { mutableStateOf<AppState?>(null) }
    var imported by remember { mutableStateOf<List<Imp>?>(null) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) runCatching {
            c.contentResolver.openOutputStream(uri)!!.use { it.write(JSON.encodeToString(AppState.serializer(), vm.s).toByteArray()) }
            vm.toast = "Yedek kaydedildi"
        }.onFailure { vm.toast = "Yedek kaydedilemedi" }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runCatching {
            val txt = c.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
            restore = JSON.decodeFromString(AppState.serializer(), txt)
        }.onFailure { vm.toast = "Bu dosya bir Depo yedeği değil" }
    }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runCatching {
            val txt = c.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
            imported = parseCsv(txt).also { if (it.isEmpty()) vm.toast = "Dosyada ürün bulunamadı" }.takeIf { it.isNotEmpty() }
        }.onFailure { vm.toast = "Dosya okunamadı" }
    }

    Column(Modifier.fillMaxSize()) {
        Top("Ayarlar", vm)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Section("Firma bilgileri (faturada görünür)")
            val logoPick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
                if (uri != null) Photos.save(c, uri, "logo")?.let { n -> Photos.delete(c, co.logo); co = co.copy(logo = n); vm.saveCompany(co) } ?: run { vm.toast = "Logo okunamadı" }
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                val bmp = remember(co.logo) { co.logo?.let { Photos.load(c, it) } }
                Box(Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)).background(C.Card), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    if (bmp != null) androidx.compose.foundation.Image(bmp.asImageBitmap(), "Logo", Modifier.size(64.dp))
                    else Text("Logo", style = T.small)
                }
                Spacer(Modifier.width(12.dp))
                Btn(if (co.logo == null) "Logo seç" else "Logoyu değiştir", Modifier.weight(1f), Icons.Rounded.Image, kind = 1) {
                    logoPick.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (co.logo != null) { Spacer(Modifier.width(8.dp)); Btn("Kaldır", icon = Icons.Rounded.Delete, kind = 2) { Photos.delete(c, co.logo); co = co.copy(logo = null); vm.saveCompany(co) } }
            }
            Field(co.title, { co = co.copy(title = it) }, "Firma unvanı")
            Field(co.address, { co = co.copy(address = it) }, "Adres", lines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(co.district, { co = co.copy(district = it) }, "İlçe", Modifier.weight(1f))
                Field(co.city, { co = co.copy(city = it) }, "İl", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(co.phone, { co = co.copy(phone = it) }, "Telefon", Modifier.weight(1f), phone = true)
                Field(co.email, { co = co.copy(email = it) }, "E-posta", Modifier.weight(1f), caps = false)
            }
            Field(co.web, { co = co.copy(web = it) }, "Web sitesi", caps = false)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(co.taxOffice, { co = co.copy(taxOffice = it) }, "Vergi dairesi", Modifier.weight(1f))
                Field(co.vkn, { co = co.copy(vkn = it.filter(Char::isDigit).take(11)) }, "VKN / TCKN", Modifier.weight(1f), number = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(co.mersis, { co = co.copy(mersis = it) }, "MERSİS no", Modifier.weight(1f), number = true)
                Field(co.tradeReg, { co = co.copy(tradeReg = it) }, "Ticaret sicil no", Modifier.weight(1f), number = true)
            }
            Field(co.iban, { co = co.copy(iban = it.uppercase()) }, "IBAN (isteğe bağlı)", caps = false)

            Section("Fatura")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(co.prefix, { co = co.copy(prefix = it.uppercase().filter(Char::isLetterOrDigit).take(3)) }, "Seri (3 harf)", Modifier.weight(1f), caps = false)
                Field(next, { next = it.filter(Char::isDigit) }, "Sıradaki numara", Modifier.weight(1f), number = true)
            }
            Text("Sıradaki belge no: " + vm.nextNo(co.copy(next = next.toLongOrNull() ?: 1)), style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
            Text("Fatura türü", style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                listOf("EARSIVFATURA" to "e-Arşiv", "TEMELFATURA" to "e-Fatura temel", "TICARIFATURA" to "e-Fatura ticari").forEach { (k, l) -> Chip(l, co.scenario == k) { co = co.copy(scenario = k) } }
            }
            Field(co.footer, { co = co.copy(footer = it) }, "Fatura alt notu", lines = 2)
            Text(
                "Depo'nun hazırladığı PDF, müşteriye verilecek satış belgesidir. Resmî e-Arşiv/e-Fatura numarasını entegratörün verir. " +
                    "Satış ekranındaki XML düğmesi, entegratörünün \"XML ile fatura yükle\" özelliği varsa faturayı yeniden yazmadan aktarmana yarar. Seriyi entegratördeki seriyle aynı yaparsan numaralar karışmaz.",
                style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
            )
            Btn("Kaydet", Modifier.fillMaxWidth(), Icons.Rounded.Check) {
                vm.saveCompany(co.copy(next = next.toLongOrNull()?.coerceAtLeast(1) ?: 1)); vm.toast = "Kaydedildi"
            }

            Section("Barkod ve etiket")
            Text(
                "Barkodu olmayan ürünlere uygulama \"2\" ile başlayan mağaza içi barkod verir (üretici barkodlarıyla karışmaz). " +
                    "Etiketler A4 kâğıda 3×8 = 24 adet basılır (70×37 mm hazır etiket kâğıdına uygun).",
                style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
            )
            val missing = vm.s.products.count { it.barcode.isBlank() && !it.archived }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(if (missing > 0) "$missing ürüne barkod ver" else "Hepsinin barkodu var", Modifier.weight(1f), Icons.Rounded.QrCode2, enabled = missing > 0) {
                    vm.toast = "${vm.assignBarcodes()} ürüne barkod verildi"
                }
                Btn("Etiket bas", Modifier.weight(1f), Icons.Rounded.Print, kind = 1) { vm.dlg = Dlg.Labels(null) }
            }
            Spacer(Modifier.height(8.dp))
            Btn("Demo barkodları (15 ürün)", Modifier.fillMaxWidth(), Icons.Rounded.Science, kind = 1) {
                runCatching { Barcode.labels(c, Demo.list.map { Barcode.Label(it, 1) }, true) }
                    .onSuccess { openFile(c, it, "application/pdf") }.onFailure { vm.toast = "PDF oluşturulamadı" }
            }
            Text("Bu barkodları başka bir ekranda aç ya da yazdır, sonra Mal girişi'nden okut: ürünler tüm bilgileriyle eklenir.", style = T.small, modifier = Modifier.padding(start = 4.dp, top = 6.dp))

            Section("Ürün listesini aktar")
            Text(
                "Excel'de şu başlıklarla bir tablo hazırla ve \"CSV (noktalı virgülle ayrılmış)\" olarak kaydet:\n" +
                    "Kategori; Marka; Model; Renk; Kod; Barkod; Alış; Satış; KDV; Min; Dükkan; Depo; Not; Resim\n" +
                    "Sadece Marka ya da Model zorunlu, diğerleri boş kalabilir. Resim sütununa resmin internet adresi yazılır. Aynı kod ya da barkodla ürün varsa güncellenir.",
                style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
            )
            Btn("CSV dosyası seç", Modifier.fillMaxWidth(), Icons.Rounded.UploadFile, kind = 1) { csv.launch(arrayOf("text/*", "application/vnd.ms-excel", "*/*")) }

            Section("Yedek")
            Text(
                "Tüm bilgiler sadece bu telefonda durur. Telefon kaybolur ya da bozulursa her şey gider. " +
                    "Haftada bir \"Yedek al\" deyip dosyayı Google Drive'a ya da kendine e-postayla gönder. " +
                    "Uygulama ayrıca her gün telefonun içine otomatik bir kopya alır (son 30 gün).",
                style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Yedek al", Modifier.weight(1f), Icons.Rounded.Backup) { export.launch("depo-yedek-${today()}.json") }
                Btn("Yedekten yükle", Modifier.weight(1f), Icons.Rounded.Restore, kind = 1) { import.launch(arrayOf("application/json", "*/*")) }
            }
            Text(
                "${vm.s.products.size} ürün · ${vm.s.customers.size} müşteri · ${vm.s.sales.size} satış · ${vm.s.moves.size} hareket",
                style = T.small, modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 30.dp),
            )
        }
    }

    restore?.let { n ->
        Confirm(
            "Yedek yüklensin mi?",
            "Yedekte ${n.products.size} ürün, ${n.customers.size} müşteri, ${n.sales.size} satış var. Telefondaki mevcut bilgilerin yerine geçecek.",
            "Yükle", { vm.restore(n); co = n.company; next = n.company.next.toString(); vm.toast = "Yedek yüklendi" }, { restore = null },
        )
    }
    imported?.let { list ->
        val news = list.count { (p) -> vm.s.products.none { o -> (p.code.isNotBlank() && o.code == p.code) || (p.barcode.isNotBlank() && o.barcode == p.barcode) } }
        Confirm(
            "${list.size} ürün bulundu", "$news tanesi yeni, ${list.size - news} tanesi güncellenecek. Yeni ürünlerin Dükkan/Depo sütunlarındaki adetler stok olarak girilir." +
                (if (list.any { it.img != null }) " ${list.count { it.img != null }} ürünün resmi internetten indirilecek." else ""),
            "Aktar", { vm.importProducts(list) }, { imported = null },
        )
    }
}

data class Imp(val p: Product, val shop: Int, val store: Int, val img: String?)

/** Excel CSV: ; , ya da sekme ayraçlı, başlık satırına göre sütunları bulur */
fun parseCsv(raw: String): List<Imp> {
    val txt = raw.removePrefix("﻿")
    val lines = txt.lines().filter { it.isNotBlank() }
    if (lines.size < 2) return emptyList()
    val sep = listOf(';', '\t', ',').maxBy { ch -> lines[0].count { it == ch } }
    fun split(l: String): List<String> {
        val out = ArrayList<String>(); val sb = StringBuilder(); var q = false; var i = 0
        while (i < l.length) {
            val ch = l[i]
            when {
                q && ch == '"' && i + 1 < l.length && l[i + 1] == '"' -> { sb.append('"'); i++ }
                ch == '"' -> q = !q
                !q && ch == sep -> { out += sb.toString().trim(); sb.clear() }
                else -> sb.append(ch)
            }
            i++
        }
        out += sb.toString().trim()
        return out
    }
    val head = split(lines[0]).map { norm(it) }
    fun col(vararg names: String) = head.indexOfFirst { h -> names.any { h.startsWith(it) } }
    val iCat = col("kategori", "cins", "grup"); val iBrand = col("marka"); val iModel = col("model", "urun", "ad")
    val iColor = col("renk", "ozellik"); val iCode = col("kod", "stok kod"); val iBar = col("barkod")
    val iBuy = col("alis", "maliyet"); val iSell = col("satis", "fiyat"); val iVat = col("kdv")
    val iShop = col("dukkan", "magaza"); val iStore = col("depo")
    val iMin = col("min", "uyari", "kritik"); val iNote = col("not", "aciklama", "ozellikler"); val iImg = col("resim", "foto", "gorsel", "image")
    if (iBrand < 0 && iModel < 0) return emptyList()
    return lines.drop(1).mapNotNull { l ->
        val f = split(l)
        fun g(i: Int) = if (i in f.indices) f[i] else ""
        val brand = g(iBrand); val model = g(iModel)
        if (brand.isBlank() && model.isBlank()) return@mapNotNull null
        Imp(
            Product(
                newId(), g(iCode), brand, model, g(iCat).ifBlank { "Diğer" }, g(iColor), g(iBar),
                parseMoney(g(iBuy)) ?: 0, parseMoney(g(iSell)) ?: 0, g(iVat).filter(Char::isDigit).toIntOrNull() ?: 20,
                min = g(iMin).filter(Char::isDigit).toIntOrNull() ?: 1, note = g(iNote),
            ),
            g(iShop).filter(Char::isDigit).toIntOrNull() ?: 0, g(iStore).filter(Char::isDigit).toIntOrNull() ?: 0,
            g(iImg).takeIf { it.startsWith("http", true) },
        )
    }
}
