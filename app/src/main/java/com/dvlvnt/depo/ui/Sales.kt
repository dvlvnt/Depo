@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.dvlvnt.depo.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dvlvnt.depo.data.*

// ------------------------------------------------------------------
// Satış listesi
// ------------------------------------------------------------------

@Composable
fun Sales(vm: Vm) {
    val s = vm.s
    var q by rememberSaveable { mutableStateOf("") }
    var f by rememberSaveable { mutableIntStateOf(0) } // 0 tümü, 1 teslim bekleyen, 2 iptal
    val list = s.sales.filter { x ->
        when (f) { 1 -> !x.cancelled && !x.delivered && x.delivery != null; 2 -> x.cancelled; else -> true } &&
            (q.isBlank() || matches(q, x.no, x.cust.name, x.cust.phone, x.items.joinToString(" ") { it.name + " " + it.serials.joinToString(" ") }))
    }.sortedByDescending { it.ts }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 90.dp)) {
            item {
                Text("Satışlar", style = T.title)
                Text("${s.sales.count { !it.cancelled }} satış", style = T.small, modifier = Modifier.padding(bottom = 12.dp))
                SearchBox(q, { q = it }, "Müşteri, belge no, seri no ara", onScan = { q = it })
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Tümü", f == 0) { f = 0 }
                    Chip("Teslim bekleyen", f == 1, C.Amber) { f = 1 }
                    Chip("İptal", f == 2, C.Red) { f = 2 }
                }
            }
            if (list.isEmpty()) item { Empty(if (s.sales.isEmpty()) "Henüz satış yok. Sağ alttaki düğmeyle ilk satışı yap." else "Bu aramada satış yok.") }
            items(list, key = { it.id }) { x -> SaleRow(vm, x) }
        }
        ExtendedFloatingActionButton(
            onClick = { vm.go(Scr.NewSale) }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = C.Teal, contentColor = androidx.compose.ui.graphics.Color.White, shape = RoundedCornerShape(18.dp),
            icon = { Icon(Icons.Rounded.PointOfSale, null) }, text = { Text("Yeni satış", style = T.bodyB.copy(color = androidx.compose.ui.graphics.Color.White)) },
        )
    }
}

@Composable
fun SaleRow(vm: Vm, x: Sale) {
    CardBox(Modifier.padding(bottom = 8.dp), onClick = { vm.go(Scr.Sale(x.id)) }, pad = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(x.cust.name.ifBlank { "Nihai tüketici" }, style = T.bodyB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(x.items.joinToString(", ") { (if (it.qty > 1) "${it.qty}× " else "") + it.name }, style = T.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(showDateTime(x.ts) + " · " + x.no, style = T.small.copy(fontSize = 11.sp))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(tl0(x.totals().total), style = T.bodyB.copy(color = if (x.cancelled) C.Mute else C.Ink))
                when {
                    x.cancelled -> Text("İPTAL", style = T.small.copy(color = C.Red))
                    x.delivery != null && !x.delivered -> Text("Teslim: " + showDay(x.delivery), style = T.small.copy(color = C.Amber))
                    x.delivered -> Text("Teslim edildi", style = T.small.copy(color = C.Green))
                    else -> Text(x.pay, style = T.small)
                }
            }
        }
    }
}

// ------------------------------------------------------------------
// Satış detayı
// ------------------------------------------------------------------

@Composable
fun SaleScreen(vm: Vm, id: String) {
    val x = vm.s.sales.firstOrNull { it.id == id } ?: run { vm.back(); return }
    val c = LocalContext.current
    val t = x.totals()
    var cancel by remember { mutableStateOf(false) }
    var ret by remember { mutableStateOf<Int?>(null) }

    fun pdf() = runCatching { Invoice.pdf(c, vm.s.company, x) }.onFailure { vm.toast = "PDF oluşturulamadı: ${it.message}" }.getOrNull()

    Column(Modifier.fillMaxSize()) {
        Top(x.no, vm)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
                if (x.cancelled) Text("Bu satış iptal edildi, mallar stoğa geri döndü.", style = T.bodyB.copy(color = C.Red), modifier = Modifier.padding(bottom = 10.dp))
                CardBox {
                    Text(x.cust.name.ifBlank { "Nihai tüketici" }, style = T.h)
                    listOf(x.cust.phone, listOf(x.cust.address, x.cust.district, x.cust.city).filter { it.isNotBlank() }.joinToString(", "), x.cust.taxNo.let { if (it.isBlank()) "" else (if (it.length == 10) "VKN " else "TCKN ") + it })
                        .filter { it.isNotBlank() }.forEach { Text(it, style = T.small) }
                    if (x.cust.phone.isNotBlank()) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("Ara", Modifier.weight(1f), Icons.Rounded.Call, kind = 1) { c.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + x.cust.phone))) }
                        if (x.cust.address.isNotBlank()) Btn("Harita", Modifier.weight(1f), Icons.Rounded.Map, kind = 1) {
                            c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(listOf(x.cust.address, x.cust.district, x.cust.city).joinToString(", ")))))
                        }
                    }
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Fatura", Modifier.weight(1f), Icons.Rounded.PictureAsPdf) { pdf()?.let { openFile(c, it, "application/pdf") } }
                    Btn("Paylaş", Modifier.weight(1f), Icons.Rounded.Share, kind = 1) { pdf()?.let { share(c, it, "application/pdf") } }
                    Btn("XML", Modifier.weight(0.8f), Icons.Rounded.Code, kind = 1) {
                        runCatching { Invoice.xml(c, vm.s.company, x) }.onSuccess { share(c, it, "application/xml") }.onFailure { vm.toast = "XML oluşturulamadı" }
                    }
                }
                Section("Ürünler")
            }
            items(x.items.size) { i ->
                val it = x.items[i]
                val r = vm.returned(x.id, it.pid)
                CardBox(Modifier.padding(bottom = 8.dp), pad = 14.dp) {
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text(it.name, style = T.bodyB)
                            Text("${it.qty} adet × ${tl(it.price)}" + (if (it.disc > 0) " · %${it.disc.toInt()} iskonto" else "") + " · ${locName(it.loc)}", style = T.small)
                            if (it.serials.isNotEmpty()) Text("Seri: " + it.serials.joinToString(", "), style = T.small)
                            if (r > 0) Text("$r adet iade alındı", style = T.small.copy(color = C.Amber))
                        }
                        Text(tl(it.line().net), style = T.bodyB)
                    }
                    if (!x.cancelled && r < it.qty) TextButton({ ret = i }, contentPadding = PaddingValues(0.dp)) { Text("İade al", style = T.bodyB.copy(color = C.Teal)) }
                }
            }
            item {
                CardBox(Modifier.padding(top = 4.dp)) {
                    KV("KDV matrahı", tl(t.base))
                    t.vat.forEach { (r, v) -> KV("KDV %$r", tl(v)) }
                    if (t.disc > 0) KV("İskonto", tl(t.disc))
                    KV("Toplam", tl(t.total), C.Teal, true)
                    Text("YALNIZ " + inWords(t.total), style = T.small, modifier = Modifier.padding(top = 4.dp))
                    if (t.cost > 0) KV("Kâr", tl(t.total - t.cost), C.Green)
                }
                Section("Satış bilgisi")
                CardBox {
                    KV("Tarih", showDateTime(x.ts))
                    KV("Ödeme", x.pay)
                    KV("Teslimat", x.delivery?.let(::showDay) ?: "Elden teslim")
                    if (x.install) KV("Kurulum", "Yapılacak")
                    if (x.note.isNotBlank()) Text(x.note, style = T.body, modifier = Modifier.padding(top = 6.dp))
                }
                if (!x.cancelled && x.delivery != null) {
                    Spacer(Modifier.height(10.dp))
                    if (x.delivered) Btn("Teslim edilmedi olarak işaretle", Modifier.fillMaxWidth(), Icons.Rounded.Undo, kind = 1) { vm.setDelivered(id, false) }
                    else Btn("Teslim edildi", Modifier.fillMaxWidth(), Icons.Rounded.LocalShipping) { vm.setDelivered(id, true); vm.toast = "Teslim edildi" }
                }
                if (!x.cancelled) {
                    Spacer(Modifier.height(24.dp))
                    Btn("Satışı iptal et", Modifier.fillMaxWidth(), Icons.Rounded.Cancel, kind = 2) { cancel = true }
                }
            }
        }
    }
    if (cancel) Confirm(
        "Satış iptal edilsin mi?", "Mallar satıldıkları yere (dükkân/depo) geri eklenir. Belge \"İPTAL\" olarak kalır. Fatura entegratörde kesildiyse orada da iptal etmen gerekir.",
        "İptal et", { vm.cancelSale(id); vm.toast = "Satış iptal edildi" }, { cancel = false },
    )
    ret?.let { i -> ReturnDialog(vm, x, i) { ret = null } }
}

@Composable
private fun ReturnDialog(vm: Vm, x: Sale, i: Int, onClose: () -> Unit) {
    val it = x.items[i]
    val max = it.qty - vm.returned(x.id, it.pid)
    var qty by remember { mutableIntStateOf(1) }
    var loc by remember { mutableStateOf(STORE) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose, containerColor = C.Card,
        title = { Text("İade al", style = T.h) },
        text = {
            Column {
                Text(it.name, style = T.bodyB)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 10.dp)) {
                    IconButton({ if (qty > 1) qty-- }) { Icon(Icons.Rounded.Remove, "Azalt") }
                    Text("$qty adet", style = T.h)
                    IconButton({ if (qty < max) qty++ }) { Icon(Icons.Rounded.Add, "Arttır") }
                }
                Text("Nereye konacak?", style = T.small)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) { LOCS.forEach { l -> Chip(locName(l), loc == l) { loc = l } } }
                Field(note, { note = it }, "Sebep (isteğe bağlı)")
                Text("İade faturasını entegratöründen ayrıca kesmeyi unutma.", style = T.small)
            }
        },
        confirmButton = { TextButton({ vm.returnItem(x.id, i, qty, loc, note); vm.toast = "İade alındı"; onClose() }) { Text("İade al", style = T.bodyB.copy(color = C.Teal)) } },
        dismissButton = { TextButton(onClose) { Text("Vazgeç", style = T.bodyB.copy(color = C.Mute)) } },
    )
}

// ------------------------------------------------------------------
// Yeni satış
// ------------------------------------------------------------------

@Composable
fun NewSale(vm: Vm) {
    val s = vm.s
    val d = vm.draft
    val c = LocalContext.current
    var pick by remember { mutableStateOf(false) }
    var custPick by remember { mutableStateOf(false) }
    var custOpen by remember { mutableStateOf(d.cust.name.isNotBlank()) }
    fun upd(f: (Draft) -> Draft) { vm.draft = f(vm.draft) }
    fun item(i: Int, f: (SaleItem) -> SaleItem) = upd { it.copy(items = it.items.mapIndexed { k, x -> if (k == i) f(x) else x }) }
    val tmp = Sale("", "", "", 0, d.cust, d.items)
    val t = tmp.totals()

    Column(Modifier.fillMaxSize().imePadding()) {
        Top("Yeni satış", vm) {
            if (d.items.isNotEmpty() || d.cust.name.isNotBlank()) TextButton({ vm.draft = Draft() }) { Text("Temizle", style = T.bodyB.copy(color = C.Red)) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            // müşteri
            item {
                Text("Müşteri", style = T.h, modifier = Modifier.padding(bottom = 8.dp))
                if (!custOpen) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Kayıtlı müşteri", Modifier.weight(1f), Icons.Rounded.PersonSearch, kind = 1, enabled = s.customers.isNotEmpty()) { custPick = true }
                    Btn("Yeni müşteri", Modifier.weight(1f), Icons.Rounded.PersonAdd, kind = 1) { custOpen = true; upd { it.copy(cust = Customer(newId(), "")) } }
                } else CustomerFields(d.cust, { cu -> upd { it.copy(cust = cu) } }, compact = true)
                if (custOpen) Row(Modifier.fillMaxWidth().clickable { upd { it.copy(saveCustomer = !it.saveCustomer) } }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(d.saveCustomer, { v -> upd { it.copy(saveCustomer = v) } }, colors = CheckboxDefaults.colors(checkedColor = C.Teal))
                    Text("Müşteriler listesine kaydet", style = T.body, modifier = Modifier.weight(1f))
                    TextButton({ custOpen = false; upd { it.copy(cust = Customer(newId(), "")) } }) { Text("Değiştir", style = T.bodyB.copy(color = C.Teal)) }
                }
                if (!custOpen) Text("Müşteri seçmezsen \"Nihai tüketici\" olarak kesilir.", style = T.small, modifier = Modifier.padding(top = 6.dp))
                Section("Ürünler")
            }
            items(d.items.size) { i ->
                val it = d.items[i]
                val p = s.product(it.pid)
                val have = s.stock(it.pid, it.loc)
                CardBox(Modifier.padding(bottom = 10.dp), pad = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(it.name, style = T.bodyB, modifier = Modifier.weight(1f))
                        IconButton({ upd { dd -> dd.copy(items = dd.items.filterIndexed { k, _ -> k != i }) } }) { Icon(Icons.Rounded.Delete, "Kaldır", tint = C.Red) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ if (it.qty > 1) item(i) { x -> x.copy(qty = x.qty - 1, serials = x.serials.take(x.qty - 1)) } }) { Icon(Icons.Rounded.Remove, "Azalt") }
                        Text("${it.qty}", style = T.h, modifier = Modifier.widthIn(min = 28.dp), textAlign = TextAlign.Center)
                        IconButton({ item(i) { x -> x.copy(qty = x.qty + 1) } }) { Icon(Icons.Rounded.Add, "Arttır") }
                        Spacer(Modifier.weight(1f))
                        LOCS.forEach { l -> Box(Modifier.padding(start = 6.dp)) { Chip(locName(l), it.loc == l) { item(i) { x -> x.copy(loc = l) } } } }
                    }
                    if (have < it.qty) Text("${locName(it.loc)}'da kayıtlı $have adet var.", style = T.small.copy(color = C.Red), modifier = Modifier.padding(bottom = 6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        var price by remember(it.pid, i) { mutableStateOf(moneyInput(it.price)) }
                        var disc by remember(it.pid, i) { mutableStateOf(if (it.disc > 0) it.disc.toString().removeSuffix(".0") else "") }
                        Field(price, { v -> price = v; parseMoney(v)?.let { k -> item(i) { x -> x.copy(price = k) } } }, "Birim fiyat (KDV dahil)", Modifier.weight(1.6f), number = true, suffix = "TL")
                        Field(disc, { v -> disc = v; item(i) { x -> x.copy(disc = v.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0) } }, "İskonto", Modifier.weight(1f), number = true, suffix = "%")
                    }
                    if (p?.serials == true) {
                        var sn by remember(it.pid, i) { mutableStateOf(it.serials.joinToString("\n")) }
                        Field(
                            sn, { v -> sn = v; item(i) { x -> x.copy(serials = v.split('\n', ',').map { z -> z.trim() }.filter { z -> z.isNotEmpty() }) } },
                            "Seri no" + if (it.qty > 1) " (her satıra bir tane)" else "", lines = if (it.qty > 1) 2 else 1, caps = false,
                            trailing = { ScanButton { code -> sn = (sn.trimEnd() + "\n" + code).trim(); item(i) { x -> x.copy(serials = x.serials + code) } } },
                        )
                    }
                    Text("Satır toplamı: " + tl(it.line().net), style = T.bodyB.copy(color = C.Teal))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Ürün seç", Modifier.weight(1f), Icons.Rounded.Add, kind = 1) { pick = true }
                    Btn("Barkod", Modifier.weight(1f), Icons.Rounded.QrCodeScanner, kind = 1) {
                        scan(c) { code ->
                            val p = vm.findCode(code)
                            if (p == null) vm.toast = "Bu barkodla ürün yok"
                            else vm.draft = vm.draft.copy(items = vm.draft.items + newItem(vm.s, p))
                        }
                    }
                }
                Section("Ödeme ve teslimat")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PAYS.forEach { pay -> Chip(pay, d.pay == pay) { upd { it.copy(pay = pay) } } }
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Elden teslim", d.delivery == null) { upd { it.copy(delivery = null) } }
                    Chip("Bugün", d.delivery == today()) { upd { it.copy(delivery = today()) } }
                    val tm = dayOf(System.currentTimeMillis() + 86_400_000)
                    Chip("Yarın", d.delivery == tm) { upd { it.copy(delivery = tm) } }
                    Chip(if (d.delivery != null && d.delivery != today() && d.delivery != tm) showDay(d.delivery) else "Tarih seç…", d.delivery != null && d.delivery != today() && d.delivery != tm) {
                        pickDate(c, d.delivery) { v -> upd { it.copy(delivery = v) } }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).clickable { upd { it.copy(install = !it.install) } }, verticalAlignment = Alignment.CenterVertically) {
                    Text("Kurulum yapılacak", style = T.body, modifier = Modifier.weight(1f))
                    Switch(d.install, { v -> upd { it.copy(install = v) } }, colors = SwitchDefaults.colors(checkedTrackColor = C.Teal))
                }
                Spacer(Modifier.height(8.dp))
                Field(d.note, { v -> upd { it.copy(note = v) } }, "Not (faturada görünür)", lines = 2)
                Spacer(Modifier.height(12.dp))
            }
        }
        Row(Modifier.fillMaxWidth().background(C.Card).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Toplam (KDV dahil)", style = T.small)
                Text(tl(t.total), style = T.num)
            }
            Btn("Satışı kaydet", icon = Icons.Rounded.Check, enabled = d.items.isNotEmpty()) {
                val id = vm.commitSale(vm.draft)
                vm.stack.removeAt(vm.stack.lastIndex)
                vm.go(Scr.Sale(id)); vm.toast = "Satış kaydedildi"
            }
        }
    }

    if (pick) ProductPicker(vm, { ps -> vm.draft = vm.draft.copy(items = vm.draft.items + ps.map { newItem(vm.s, it) }); pick = false }) { pick = false }
    if (custPick) CustomerPicker(vm, { cu -> upd { it.copy(cust = cu, saveCustomer = true) }; custOpen = true; custPick = false }) { custPick = false }
}

@Composable
fun ProductPicker(vm: Vm, onPick: (List<Product>) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val stock = remember(vm.s.moves) { vm.s.stockAll() }
    val sel = remember { mutableStateListOf<String>() }
    Sheet("Ürün seç", onClose, bottom = {
        Btn(if (sel.isEmpty()) "Ürünlere dokunarak seç" else "${sel.size} ürünü ekle", Modifier.weight(1f), Icons.Rounded.Check, enabled = sel.isNotEmpty()) {
            onPick(sel.mapNotNull { vm.s.product(it) })
        }
    }) {
        SearchBox(q, { q = it }, "Marka, model, kod", onScan = { code -> vm.findCode(code)?.let { if (it.id !in sel) sel += it.id } ?: run { q = code } })
        if (sel.isNotEmpty()) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${sel.size} seçili", style = T.bodyB.copy(color = C.Teal), modifier = Modifier.weight(1f))
            TextButton({ sel.clear() }) { Text("Seçimi temizle", style = T.bodyB.copy(color = C.Red)) }
        }
        Spacer(Modifier.height(8.dp))
        vm.s.products.filter { !it.archived && (q.isBlank() || matches(q, it.brand, it.model, it.code, it.barcode, it.cat, it.color)) }
            .sortedWith(compareBy({ it.cat }, { it.brand })).take(120).forEach { p ->
                val st = stock[p.id] ?: (0 to 0)
                val on = p.id in sel
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(if (on) C.TealSoft else C.Card)
                        .clickable { if (on) sel.remove(p.id) else sel.add(p.id) }.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(on, { v -> if (v) sel.add(p.id) else sel.remove(p.id) }, colors = CheckboxDefaults.colors(checkedColor = C.Teal))
                    ProductImage(p, 44.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.title, style = T.bodyB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(p.cat + " · " + tl(p.sell), style = T.small)
                    }
                    StockBadge(st.first, st.second, p.min)
                }
            }
        if (vm.s.products.isEmpty()) Empty("Henüz ürün yok.")
    }
}
