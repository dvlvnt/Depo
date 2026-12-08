package com.dvlvnt.depo.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dvlvnt.depo.data.*

@Composable
fun Reports(vm: Vm) {
    val s = vm.s
    var per by remember { mutableIntStateOf(2) }
    val from = startOf(per)
    val sales = s.sales.filter { !it.cancelled && it.ts >= from }
    val tots = sales.map { it.totals() }
    val ciro = tots.sumOf { it.total }
    val vat = tots.sumOf { it.vatSum }
    val cost = tots.sumOf { it.cost }
    val units = sales.sumOf { x -> x.items.sumOf { it.qty } }
    val returns = s.moves.filter { it.kind == "return" && it.ts >= from }.sumOf { it.qty }
    val top = sales.flatMap { it.items }.groupBy { it.pid }
        .map { (pid, its) -> Triple(s.product(pid)?.title ?: its.first().name, its.sumOf { it.qty }, its.sumOf { it.line().net }) }
        .sortedByDescending { it.third }.take(10)
    val byPay = sales.groupBy { it.pay }.mapValues { e -> e.value.sumOf { it.totals().total } }.toList().sortedByDescending { it.second }
    val byCat = sales.flatMap { it.items }.groupBy { s.product(it.pid)?.cat ?: "Diğer" }.mapValues { e -> e.value.sumOf { it.line().net } }.toList().sortedByDescending { it.second }
    val stock = remember(s.moves) { s.stockAll() }
    val valShop = s.products.sumOf { p -> (stock[p.id]?.first ?: 0).coerceAtLeast(0) * p.buy }
    val valStore = s.products.sumOf { p -> (stock[p.id]?.second ?: 0).coerceAtLeast(0) * p.buy }
    val valSell = s.products.sumOf { p -> ((stock[p.id]?.let { it.first + it.second } ?: 0).coerceAtLeast(0)) * p.sell }
    val c = LocalContext.current
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) runCatching {
            c.contentResolver.openOutputStream(uri)!!.use { o -> o.write(stockCsv(s).toByteArray(Charsets.UTF_8)) }
            vm.toast = "Stok listesi kaydedildi"
        }.onFailure { vm.toast = "Kaydedilemedi" }
    }

    Column(Modifier.fillMaxSize()) {
        Top("Raporlar", vm)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Bugün", "Bu hafta", "Bu ay", "Bu yıl").forEachIndexed { i, l -> Chip(l, per == i) { per = i } }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardBox(Modifier.weight(1f)) { Text("Ciro", style = T.small); Text(tl0(ciro), style = T.num) }
                    CardBox(Modifier.weight(1f)) { Text("Brüt kâr", style = T.small); Text(tl0(ciro - cost), style = T.num.copy(color = C.Green)) }
                }
                Spacer(Modifier.height(10.dp))
                CardBox {
                    KV("Satış sayısı", "${sales.size}")
                    KV("Satılan cihaz", "$units adet")
                    if (returns > 0) KV("İade alınan", "$returns adet", C.Amber)
                    KV("KDV toplamı", tl(vat))
                    KV("Malın alış maliyeti", tl(cost))
                    if (ciro > 0) KV("Kâr oranı (ciroya göre)", "%" + ((ciro - cost) * 100 / ciro))
                }
                Text("Kâr, ürünlerin satış anındaki alış fiyatına göre hesaplanır. Alış fiyatı girilmemiş ürünler kârı yüksek gösterir.", style = T.small, modifier = Modifier.padding(top = 6.dp))

                if (byPay.isNotEmpty()) {
                    Section("Ödeme türüne göre")
                    CardBox { byPay.forEach { (k, v) -> Bar(k, v, ciro) } }
                }
                if (byCat.isNotEmpty()) {
                    Section("Kategoriye göre")
                    CardBox { byCat.forEach { (k, v) -> Bar(k, v, ciro) } }
                }
                if (top.isNotEmpty()) {
                    Section("En çok satanlar")
                    CardBox {
                        top.forEachIndexed { i, (n, q, v) ->
                            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${i + 1}.", style = T.small, modifier = Modifier.width(24.dp))
                                Text(n, style = T.body, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$q ad. · " + tl0(v), style = T.bodyB)
                            }
                        }
                    }
                }
                Section("Eldeki mal (bugün)")
                CardBox {
                    KV("Dükkândaki mal (alış)", tl0(valShop))
                    KV("Depodaki mal (alış)", tl0(valStore))
                    KV("Toplam (alış)", tl0(valShop + valStore), bold = true)
                    KV("Satış fiyatıyla değeri", tl0(valSell), C.Teal)
                }
                Spacer(Modifier.height(10.dp))
                Btn("Stok listesini Excel'e aktar (CSV)", Modifier.fillMaxWidth(), Icons.Rounded.TableView, kind = 1) { csv.launch("stok-${today()}.csv") }
            }
        }
    }
}

@Composable
private fun Bar(label: String, v: Long, total: Long) {
    val f = if (total > 0) (v.toFloat() / total).coerceIn(0f, 1f) else 0f
    Column(Modifier.padding(vertical = 5.dp)) {
        Row { Text(label, style = T.body, modifier = Modifier.weight(1f)); Text(tl0(v), style = T.bodyB) }
        Box(Modifier.fillMaxWidth().height(6.dp).padding(top = 2.dp).clip(RoundedCornerShape(3.dp)).background(C.TealSoft)) {
            Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(C.Teal))
        }
    }
}

/** Excel'in Türkçe ayarıyla doğrudan açılsın diye ; ayraçlı ve BOM'lu */
fun stockCsv(s: AppState): String {
    val st = s.stockAll()
    val sb = StringBuilder("﻿")
    sb.append("Kategori;Marka;Model;Renk;Kod;Barkod;Alış;Satış;KDV;Dükkan;Depo;Toplam\n")
    fun e(x: String) = if (x.contains(';') || x.contains('"')) "\"" + x.replace("\"", "\"\"") + "\"" else x
    s.products.filter { !it.archived }.sortedWith(compareBy({ it.cat }, { it.brand }, { it.model })).forEach { p ->
        val q = st[p.id] ?: (0 to 0)
        sb.append(listOf(p.cat, p.brand, p.model, p.color, p.code, p.barcode, money(p.buy), money(p.sell), "${p.vat}", "${q.first}", "${q.second}", "${q.first + q.second}").joinToString(";") { e(it) }).append('\n')
    }
    return sb.toString()
}
