@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.dvlvnt.depo.ui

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.saveable.rememberSaveable
import com.dvlvnt.depo.data.*

@Composable
fun Products(vm: Vm) {
    val s = vm.s
    var q by rememberSaveable { mutableStateOf("") }
    var cat by rememberSaveable { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableIntStateOf(0) } // 0 tümü, 1 azalan, 2 arşiv
    val stock = remember(s.moves) { s.stockAll() }
    val cats = remember(s.products) { s.products.filter { !it.archived }.map { it.cat }.distinct().sorted() }
    val list = s.products.filter { p ->
        (if (filter == 2) p.archived else !p.archived) &&
            (cat == null || p.cat == cat) &&
            (q.isBlank() || matches(q, p.brand, p.model, p.code, p.barcode, p.color, p.cat)) &&
            (filter != 1 || (stock[p.id]?.let { it.first + it.second } ?: 0) <= p.min)
    }.sortedWith(compareBy({ it.cat }, { it.brand }, { it.model }))

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 90.dp)) {
            item {
                Text("Ürünler", style = T.title)
                Text("${s.products.count { !it.archived }} çeşit", style = T.small, modifier = Modifier.padding(bottom = 12.dp))
                SearchBox(q, { q = it }, "Marka, model, kod ara") { code -> vm.findCode(code)?.let { vm.go(Scr.Product(it.id)) } ?: run { q = code } }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Tümü", filter == 0 && cat == null) { filter = 0; cat = null }
                    Chip("Azalan", filter == 1, C.Amber) { filter = if (filter == 1) 0 else 1 }
                    cats.forEach { c -> Chip(c, cat == c) { cat = if (cat == c) null else c; if (filter == 2) filter = 0 } }
                    Chip("Arşiv", filter == 2, C.Mute) { filter = if (filter == 2) 0 else 2; cat = null }
                }
            }
            if (list.isEmpty()) item { Empty(if (s.products.isEmpty()) "Henüz ürün yok. Sağ alttaki + ile ekle." else "Bu aramada ürün yok.") }
            items(list, key = { it.id }) { p ->
                val st = stock[p.id] ?: (0 to 0)
                CardBox(Modifier.padding(bottom = 8.dp), onClick = { vm.go(Scr.Product(p.id)) }, pad = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProductImage(p, 56.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.title, style = T.bodyB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOf(p.cat, p.color, p.code).filter { it.isNotBlank() }.joinToString(" · "), style = T.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tl(p.sell), style = T.bodyB.copy(color = C.Teal))
                        }
                        StockBadge(st.first, st.second, p.min)
                    }
                }
            }
        }
        FloatingActionButton(
            { vm.dlg = Dlg.EditProduct(null) }, Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = C.Teal, contentColor = Color.White, shape = RoundedCornerShape(18.dp),
        ) { Icon(Icons.Rounded.Add, "Ürün ekle") }
    }
}

@Composable
fun ProductScreen(vm: Vm, id: String) {
    val s = vm.s
    val p = s.product(id) ?: run { vm.back(); return }
    val shop = s.stock(id, SHOP); val store = s.stock(id, STORE)
    val moves = s.moves.filter { it.pid == id }.sortedByDescending { it.ts }
    var fix by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Top(p.title, vm) {
            IconButton({ vm.dlg = Dlg.EditProduct(id) }) { Icon(Icons.Rounded.Edit, "Düzenle", tint = C.Ink) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
                ProductImage(p, 0.dp, 20.dp, Modifier.fillMaxWidth().height(200.dp))
                Spacer(Modifier.height(10.dp))
                Text(listOf(p.cat, p.color).filter { it.isNotBlank() }.joinToString(" · "), style = T.small)
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardBox(Modifier.weight(1f)) { Text("Dükkân", style = T.small); Text("$shop", style = T.num.copy(color = if (shop <= 0) C.Red else C.Ink)) }
                    CardBox(Modifier.weight(1f)) { Text("Depo", style = T.small); Text("$store", style = T.num.copy(color = if (store <= 0) C.Red else C.Ink)) }
                    CardBox(Modifier.weight(1f)) { Text("Toplam", style = T.small); Text("${shop + store}", style = T.num.copy(color = if (shop + store <= p.min) C.Amber else C.Teal)) }
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Giriş", Modifier.weight(1f), Icons.Rounded.AddBox, kind = 1) { vm.dlg = Dlg.Stock("in", id) }
                    Btn("Transfer", Modifier.weight(1f), Icons.Rounded.SwapHoriz, kind = 1) { vm.dlg = Dlg.Stock("transfer", id) }
                    Btn("Sayım", Modifier.weight(1f), Icons.Rounded.Checklist, kind = 1) { vm.dlg = Dlg.Stock("fix", id) }
                }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Satışa ekle", Modifier.weight(1f), Icons.Rounded.PointOfSale) {
                        vm.draft = vm.draft.copy(items = vm.draft.items + newItem(s, p))
                        vm.go(Scr.NewSale)
                    }
                    Btn("Etiket", Modifier.weight(0.7f), Icons.Rounded.QrCode2, kind = 1) {
                        if (p.barcode.isBlank()) vm.saveProduct(p.copy(barcode = vm.newBarcode()))
                        vm.dlg = Dlg.Labels(listOf(id))
                    }
                }
                Section("Bilgiler")
                CardBox {
                    KV("Satış fiyatı (KDV dahil)", tl(p.sell), C.Teal, true)
                    KV("Alış fiyatı", tl(p.buy))
                    if (p.buy > 0 && p.sell > 0) KV("Kâr", tl(p.sell - p.buy) + "  (%" + ((p.sell - p.buy) * 100 / p.buy) + ")", C.Green)
                    KV("KDV", "%${p.vat}")
                    if (p.code.isNotBlank()) KV("Ürün kodu", p.code)
                    if (p.barcode.isNotBlank()) KV("Barkod", p.barcode)
                    KV("Uyarı sınırı", "${p.min} adet")
                    KV("Seri no takibi", if (p.serials) "Açık" else "Kapalı")
                    if (p.note.isNotBlank()) Text(p.note, style = T.small, modifier = Modifier.padding(top = 6.dp))
                }
                Section("Hareketler")
                if (moves.isEmpty()) Empty("Henüz hareket yok.")
            }
            items(moves, key = { it.id }) { m -> MoveRow(vm, m) }
            item {
                Spacer(Modifier.height(16.dp))
                Btn(if (p.archived) "Arşivden çıkar" else "Arşivle (satıştan kaldır)", Modifier.fillMaxWidth(), Icons.Rounded.Archive, kind = if (p.archived) 1 else 2) {
                    vm.archiveProduct(id, !p.archived); vm.toast = if (p.archived) "Ürün geri alındı" else "Ürün arşivlendi"
                }
            }
        }
    }
}

@Composable
fun MoveRow(vm: Vm, m: Move, showProduct: Boolean = false) {
    val sign = when { m.to != null && m.from == null -> "+"; m.from != null && m.to == null -> "−"; else -> "" }
    val color = when (sign) { "+" -> C.Green; "−" -> C.Red; else -> C.Teal }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(14.dp)).background(C.Card)
            .clickable(enabled = m.saleId != null) { m.saleId?.let { vm.go(Scr.Sale(it)) } }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            if (showProduct) Text(vm.s.product(m.pid)?.title ?: "?", style = T.bodyB, maxLines = 1)
            Text(
                kindName(m.kind) + " · " + when { m.from != null && m.to != null -> locName(m.from) + " → " + locName(m.to); m.to != null -> locName(m.to); else -> locName(m.from) },
                style = if (showProduct) T.small else T.bodyB,
            )
            Text(listOf(showDateTime(m.ts), m.note).filter { it.isNotBlank() }.joinToString(" · "), style = T.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (m.serials.isNotEmpty()) Text("Seri: " + m.serials.joinToString(", "), style = T.small, maxLines = 2)
        }
        Text("$sign${m.qty}", style = T.num.copy(fontSize = 18.sp, color = color))
    }
}


fun newItem(s: AppState, p: Product): SaleItem {
    val shop = s.stock(p.id, SHOP); val store = s.stock(p.id, STORE)
    return SaleItem(p.id, p.code.ifBlank { p.model }, p.full, 1, p.sell, p.vat, loc = if (store <= 0 && shop > 0) SHOP else STORE, cost = p.buy)
}

// ------------------------------------------------------------------
// Ürün formu
// ------------------------------------------------------------------

@Composable
fun ProductSheet(vm: Vm, id: String?, barcode0: String, quick: Boolean = false, onClose: () -> Unit) {
    val ex = id?.let { vm.s.product(it) }
    var brand by remember { mutableStateOf(ex?.brand ?: "") }
    var model by remember { mutableStateOf(ex?.model ?: "") }
    var cat by remember { mutableStateOf(ex?.cat ?: "") }
    var color by remember { mutableStateOf(ex?.color ?: "") }
    var code by remember { mutableStateOf(ex?.code ?: "") }
    var barcode by remember { mutableStateOf(ex?.barcode ?: barcode0) }
    var buy by remember { mutableStateOf(ex?.buy?.let(::moneyInput) ?: "") }
    var sell by remember { mutableStateOf(ex?.sell?.let(::moneyInput) ?: "") }
    var vat by remember { mutableIntStateOf(ex?.vat ?: 20) }
    var min by remember { mutableStateOf((ex?.min ?: 1).toString()) }
    var serials by remember { mutableStateOf(ex?.serials ?: true) }
    var note by remember { mutableStateOf(ex?.note ?: "") }
    var q0 by remember { mutableStateOf("") }
    var loc0 by remember { mutableStateOf(STORE) }
    var newCat by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf(ex?.photo) }
    val pidKey = remember { ex?.id ?: newId() }
    val ctx = LocalContext.current
    val camFile = remember { java.io.File(java.io.File(ctx.cacheDir, "out").apply { mkdirs() }, "kamera.jpg") }
    val camUri = remember { androidx.core.content.FileProvider.getUriForFile(ctx, "com.dvlvnt.depo.files", camFile) }
    val takePic = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        if (ok) Photos.save(ctx, camUri, pidKey)?.let { photo = it } ?: run { vm.toast = "Fotoğraf kaydedilemedi" }
    }
    val pickPic = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) Photos.save(ctx, uri, pidKey)?.let { photo = it } ?: run { vm.toast = "Fotoğraf okunamadı" }
    }
    val ok = (brand.isNotBlank() || model.isNotBlank()) && cat.isNotBlank()

    Sheet(if (ex == null) "Yeni ürün" else "Ürünü düzenle", onClose, bottom = {
        Btn("Kaydet", Modifier.weight(1f), Icons.Rounded.Check, enabled = ok) {
            if (ex?.photo != null && ex.photo != photo) Photos.delete(ctx, ex.photo)
            val p = Product(
                ex?.id ?: pidKey, code.trim(), brand.trim(), model.trim(), cat.trim(), color.trim(), barcode.trim().ifBlank { vm.newBarcode() },
                parseMoney(buy) ?: 0, parseMoney(sell) ?: 0, vat, min.toIntOrNull() ?: 1, serials, note.trim(), ex?.archived ?: false, photo,
            )
            vm.saveProduct(p, q0.toIntOrNull() ?: 0, loc0)
            vm.toast = "Kaydedildi"; onClose()
            if (quick) vm.quickAdd(p.id) else if (ex == null) vm.go(Scr.Product(p.id))
        }
    }) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 14.dp)) {
            ProductImage(Product("", "", brand, model, cat, photo = photo), 84.dp, 16.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Fotoğraf çek", Modifier.fillMaxWidth(), Icons.Rounded.PhotoCamera, kind = 1) { takePic.launch(camUri) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Galeriden", Modifier.weight(1f), Icons.Rounded.Image, kind = 1) {
                        pickPic.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    if (photo != null) Btn("Sil", Modifier, Icons.Rounded.Delete, kind = 2) { photo = null }
                }
            }
        }
        Text("Kategori", style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
            vm.s.cats.forEach { c -> Chip(c, cat == c) { cat = c; newCat = false } }
            Chip("+ Yeni", newCat) { newCat = true; cat = "" }
        }
        if (newCat) Field(cat, { cat = it }, "Yeni kategori adı")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(brand, { brand = it }, "Marka", Modifier.weight(1f))
            Field(model, { model = it }, "Model", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(color, { color = it }, "Renk / özellik", Modifier.weight(1f))
            Field(code, { code = it }, "Ürün kodu", Modifier.weight(1f), caps = false)
        }
        Field(barcode, { barcode = it }, "Barkod (boş bırakırsan uygulama oluşturur)", caps = false, trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (barcode.isBlank()) TextButton({ barcode = vm.newBarcode() }) { Text("Oluştur", style = T.bodyB.copy(color = C.Teal)) }
                ScanButton { barcode = it }
            }
        })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(buy, { buy = it }, "Alış fiyatı", Modifier.weight(1f), number = true, suffix = "TL")
            Field(sell, { sell = it }, "Satış fiyatı", Modifier.weight(1f), number = true, suffix = "TL")
        }
        Text("Fiyatlar KDV dahil yazılır. Faturada KDV otomatik ayrılır.", style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
        Text("KDV oranı", style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
            listOf(20, 10, 1, 0).forEach { v -> Chip("%$v", vat == v) { vat = v } }
        }
        Field(min, { min = it.filter(Char::isDigit) }, "Stok bu sayıya inince uyar", number = true, suffix = "adet")
        Row(Modifier.fillMaxWidth().clickable { serials = !serials }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Seri numarası takibi", style = T.bodyB)
                Text("Satışta her cihazın seri numarası müşteriye yazılır (garanti için).", style = T.small)
            }
            Switch(serials, { serials = it }, colors = SwitchDefaults.colors(checkedTrackColor = C.Teal))
        }
        Field(note, { note = it }, "Not", lines = 2)
        if (ex == null && !quick) {
            Section("Elimdeki stok")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                LOCS.forEach { l -> Chip(locName(l), loc0 == l) { loc0 = l } }
            }
            Field(q0, { q0 = it.filter(Char::isDigit) }, "Şu an ${locName(loc0)}'da kaç adet var", number = true, suffix = "adet")
        }
    }
}

// ------------------------------------------------------------------
// Mal girişi / transfer / sayım
// ------------------------------------------------------------------

@Composable
fun StockSheet(vm: Vm, kind: String, pid0: String?, onClose: () -> Unit) {
    val s = vm.s
    var pid by remember { mutableStateOf(pid0) }
    var q by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf(if (kind == "fix") "" else "1") }
    var loc by remember { mutableStateOf(if (kind == "transfer") STORE else STORE) }
    var cost by remember { mutableStateOf(pid0?.let { s.product(it) }?.buy?.let(::moneyInput) ?: "") }
    var sn by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val p = pid?.let { s.product(it) }
    val c = LocalContext.current
    val title = when (kind) { "in" -> "Mal girişi"; "transfer" -> "Transfer"; else -> "Sayım düzeltme" }
    val n = qty.toIntOrNull() ?: -1
    val have = p?.let { s.stock(it.id, loc) } ?: 0
    val ok = p != null && when (kind) { "fix" -> n >= 0; else -> n > 0 }

    Sheet(title, onClose, bottom = {
        Btn("Kaydet", Modifier.weight(1f), Icons.Rounded.Check, enabled = ok) {
            val now = System.currentTimeMillis()
            val serials = sn.split('\n', ',').map { it.trim() }.filter { it.isNotEmpty() }
            when (kind) {
                "in" -> {
                    val cst = parseMoney(cost)
                    vm.move(Move(newId(), p!!.id, "in", n, to = loc, ts = now, note = note.trim(), serials = serials, cost = cst))
                    if (cst != null && cst > 0 && cst != p.buy) vm.saveProduct(p.copy(buy = cst))
                }
                "transfer" -> vm.move(Move(newId(), p!!.id, "transfer", n, from = loc, to = if (loc == STORE) SHOP else STORE, ts = now, note = note.trim(), serials = serials))
                else -> vm.fix(p!!.id, loc, n, note.trim().ifBlank { "Sayım" })
            }
            vm.toast = "Kaydedildi"; onClose()
        }
    }) {
        if (p == null) {
            SearchBox(q, { q = it }, "Ürün ara", onScan = { code -> vm.findCode(code)?.let { pid = it.id; cost = moneyInput(it.buy) } ?: run { vm.toast = "Bu barkodla ürün yok"; q = code } })
            Spacer(Modifier.height(8.dp))
            s.products.filter { !it.archived && (q.isBlank() || matches(q, it.brand, it.model, it.code, it.barcode, it.cat)) }.take(40).forEach { x ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(C.Card)
                        .clickable { pid = x.id; cost = moneyInput(x.buy) }.padding(12.dp),
                ) {
                    Column(Modifier.weight(1f)) { Text(x.title, style = T.bodyB); Text(x.cat, style = T.small) }
                    Text("${s.stock(x.id, SHOP) + s.stock(x.id, STORE)}", style = T.bodyB)
                }
            }
            if (s.products.isEmpty()) Empty("Önce Ürünler sekmesinden ürün ekle.")
            TextButton({ vm.dlg = Dlg.EditProduct(null) }) { Text("+ Listede yok, yeni ürün ekle", style = T.bodyB.copy(color = C.Teal)) }
        } else {
            CardBox(onClick = if (pid0 == null) ({ pid = null }) else null) {
                Text(p.title, style = T.bodyB)
                Text("Dükkân ${s.stock(p.id, SHOP)} · Depo ${s.stock(p.id, STORE)}" + if (pid0 == null) "  ·  değiştir" else "", style = T.small)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                when (kind) { "in" -> "Nereye girdi?"; "transfer" -> "Nereden nereye?"; else -> "Hangi yer sayıldı?" },
                style = T.small, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                if (kind == "transfer") {
                    Chip("Depo → Dükkân", loc == STORE) { loc = STORE }
                    Chip("Dükkân → Depo", loc == SHOP) { loc = SHOP }
                } else LOCS.forEach { l -> Chip(locName(l), loc == l) { loc = l } }
            }
            Field(qty, { qty = it.filter(Char::isDigit) }, if (kind == "fix") "Sayımda bulunan adet (şu an kayıtlı: $have)" else "Adet", number = true, suffix = "adet")
            if (kind == "transfer" && n > have) Text("${locName(loc)}'da kayıtlı sadece $have adet var.", style = T.small.copy(color = C.Red), modifier = Modifier.padding(bottom = 8.dp))
            if (kind == "fix" && n >= 0 && n != have) Text("Fark: ${if (n > have) "+" else ""}${n - have} adet", style = T.bodyB.copy(color = if (n > have) C.Green else C.Red), modifier = Modifier.padding(bottom = 8.dp))
            if (kind == "in") Field(cost, { cost = it }, "Birim alış fiyatı (KDV dahil)", number = true, suffix = "TL")
            if (kind != "fix" && p.serials) Field(
                sn, { sn = it }, "Seri numaraları (isteğe bağlı, her satıra bir tane)", lines = 3, caps = false,
                trailing = { ScanButton { code -> sn = (sn.trimEnd() + "\n" + code).trim() } },
            )
            Field(note, { note = it }, if (kind == "in") "Not (tedarikçi, irsaliye no…)" else "Not")
        }
    }
}
