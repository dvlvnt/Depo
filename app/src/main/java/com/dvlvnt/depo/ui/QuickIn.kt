package com.dvlvnt.depo.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dvlvnt.depo.data.*
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

private val beep by lazy { runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }.getOrNull() }

/**
 * Art arda okutma: her okutmada ürün +1, tarayıcı kendiliğinden yeniden açılır.
 * Geri tuşuyla tarayıcı kapanınca liste görünür.
 */
fun scanLoop(c: Context, vm: Vm) {
    GmsBarcodeScanning.getClient(c).startScan()
        .addOnSuccessListener { b ->
            val code = b.rawValue?.trim().orEmpty()
            val p = vm.findCode(code)
            if (p != null) {
                vm.quickAdd(p.id)
                beep?.startTone(ToneGenerator.TONE_PROP_ACK, 120)
                Toast.makeText(c, "${p.title}  +1", Toast.LENGTH_SHORT).show()
                scanLoop(c, vm)
            } else if (code.isNotEmpty()) {
                beep?.startTone(ToneGenerator.TONE_PROP_NACK, 250)
                vm.dlg = Dlg.EditProduct(null, code, quick = true)
                vm.toast = "Bu barkod kayıtlı değil, ürünü bir kez tanıt"
            }
        }
        .addOnFailureListener { Toast.makeText(c, "Tarayıcı açılamadı: ${it.message}", Toast.LENGTH_LONG).show() }
}

@Composable
fun QuickIn(vm: Vm) {
    val c = LocalContext.current
    val s = vm.s
    var pick by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var ask by remember { mutableStateOf(false) }
    val total = vm.quick.sumOf { it.second }

    Column(Modifier.fillMaxSize().imePadding()) {
        Top("Mal girişi", vm) {
            if (vm.quick.isNotEmpty()) TextButton({ vm.quick = emptyList() }) { Text("Temizle", style = T.bodyB.copy(color = C.Red)) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            item {
                Text("Mal nereye giriyor?", style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { LOCS.forEach { l -> Chip(locName(l), vm.quickLoc == l) { vm.quickLoc = l } } }
                Spacer(Modifier.height(14.dp))
                Btn("Okutmaya başla", Modifier.fillMaxWidth().height(64.dp), Icons.Rounded.QrCodeScanner) { scanLoop(c, vm) }
                Text(
                    "Her okuttuğunda ürün 1 adet artar ve tarayıcı kendiliğinden tekrar açılır. 10 tane geldiyse 10 kez okut ya da bir kez okutup adedi aşağıdan değiştir. Bitince telefonun geri tuşuna bas.",
                    style = T.small, modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                Btn("Barkodsuz ürün seç", Modifier.fillMaxWidth(), Icons.Rounded.Search, kind = 1) { pick = true }
                if (vm.quick.isNotEmpty()) Section("Okutulanlar (${vm.quick.size} çeşit, $total adet)")
                else Empty("Henüz bir şey okutulmadı.")
            }
            items(vm.quick, key = { it.first }) { (pid, n) ->
                val p = s.product(pid)
                CardBox(Modifier.padding(bottom = 8.dp), pad = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (p != null) { ProductImage(p, 44.dp); Spacer(Modifier.width(10.dp)) }
                        Column(Modifier.weight(1f)) {
                            Text(p?.title ?: "?", style = T.bodyB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${locName(vm.quickLoc)}'da şu an ${s.stock(pid, vm.quickLoc)} → ${s.stock(pid, vm.quickLoc) + n}", style = T.small)
                        }
                        IconButton({ vm.quickAdd(pid, -1) }) { Icon(Icons.Rounded.Remove, "Azalt") }
                        var txt by remember(n) { mutableStateOf("$n") }
                        Box(Modifier.width(52.dp).clip(RoundedCornerShape(10.dp)).background(C.Bg).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            androidx.compose.foundation.text.BasicTextField(
                                txt, { v -> txt = v.filter(Char::isDigit).take(4); txt.toIntOrNull()?.let { k -> vm.quickAdd(pid, k - n) } },
                                textStyle = T.h.copy(textAlign = TextAlign.Center), singleLine = true,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            )
                        }
                        IconButton({ vm.quickAdd(pid, 1) }) { Icon(Icons.Rounded.Add, "Arttır") }
                    }
                }
            }
            if (vm.quick.isNotEmpty()) item { Field(note, { note = it }, "Not (tedarikçi, irsaliye no…)") }
        }
        Row(Modifier.fillMaxWidth().background(C.Card).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(locName(vm.quickLoc) + "'ya girecek", style = T.small)
                Text("$total adet", style = T.num)
            }
            Btn("Kaydet", icon = Icons.Rounded.Check, enabled = total > 0) { ask = true }
        }
    }
    if (pick) ProductPicker(vm, { ps -> ps.forEach { vm.quickAdd(it.id) }; pick = false }) { pick = false }
    if (ask) Confirm(
        "Mal girişi kaydedilsin mi?", "${vm.quick.count { it.second > 0 }} çeşit, toplam $total adet ${locName(vm.quickLoc)}'ya eklenecek.",
        "Kaydet", { vm.quickSave(note.trim()); note = ""; vm.back() }, { ask = false },
    )
}

// ------------------------------------------------------------------
// Etiket basma
// ------------------------------------------------------------------

@Composable
fun LabelSheet(vm: Vm, pids: List<String>?, onClose: () -> Unit) {
    val c = LocalContext.current
    val s = vm.s
    val stock = remember(s.moves) { s.stockAll() }
    var q by remember { mutableStateOf("") }
    var price by remember { mutableStateOf(true) }
    // ürün başına adet: tek ürün açıldıysa stok kadar, listeden açıldıysa 0
    val counts = remember {
        mutableStateMapOf<String, Int>().apply {
            pids?.forEach { id -> put(id, (stock[id]?.let { it.first + it.second } ?: 0).coerceAtLeast(1)) }
        }
    }
    val total = counts.values.sum()
    val shown = s.products.filter { !it.archived && (pids == null || it.id in pids) && (q.isBlank() || matches(q, it.brand, it.model, it.code, it.cat)) }

    Sheet("Etiket bas", onClose, bottom = {
        Btn("PDF oluştur ($total etiket)", Modifier.weight(1f), Icons.Rounded.Print, enabled = total > 0) {
            // barkodu eksik olanlara önce barkod ver
            if (counts.keys.any { id -> s.product(id)?.barcode.isNullOrBlank() }) vm.assignBarcodes()
            val list = counts.filter { it.value > 0 }.mapNotNull { (id, n) -> vm.s.product(id)?.let { Barcode.Label(it, n) } }
            runCatching { Barcode.labels(c, list, price) }.onSuccess { openFile(c, it, "application/pdf") }.onFailure { vm.toast = "PDF oluşturulamadı" }
        }
    }) {
        Row(Modifier.fillMaxWidth().clickable { price = !price }, verticalAlignment = Alignment.CenterVertically) {
            Text("Fiyat yazılsın", style = T.body, modifier = Modifier.weight(1f))
            Switch(price, { price = it }, colors = SwitchDefaults.colors(checkedTrackColor = C.Teal))
        }
        if (pids == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                Chip("Hepsine stok kadar", false) { shown.forEach { p -> counts[p.id] = (stock[p.id]?.let { it.first + it.second } ?: 0).coerceAtLeast(0) } }
                Chip("Hepsine 1", false) { shown.forEach { counts[it.id] = 1 } }
                Chip("Sıfırla", false, C.Red) { counts.clear() }
            }
            SearchBox(q, { q = it }, "Ürün ara")
            Spacer(Modifier.height(8.dp))
        }
        Text("PDF açılınca yazdır'a bas. A4'e 24 etiket sığar.", style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        shown.forEach { p ->
            val n = counts[p.id] ?: 0
            Row(
                Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(C.Card).padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    Text(p.title, style = T.bodyB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.barcode.ifBlank { "barkod oluşturulacak" }, style = T.small)
                }
                IconButton({ counts[p.id] = (n - 1).coerceAtLeast(0) }) { Icon(Icons.Rounded.Remove, "Azalt") }
                Text("$n", style = T.h, modifier = Modifier.widthIn(min = 24.dp), textAlign = TextAlign.Center)
                IconButton({ counts[p.id] = n + 1 }) { Icon(Icons.Rounded.Add, "Arttır") }
            }
        }
    }
}
