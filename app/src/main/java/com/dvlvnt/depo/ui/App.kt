package com.dvlvnt.depo.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dvlvnt.depo.data.*

@Composable
fun App() {
    val vm: Vm = viewModel()
    val c = LocalContext.current
    BackHandler(enabled = vm.stack.size > 1 || vm.scr != Scr.Home) { vm.back() }
    LaunchedEffect(vm.toast) { vm.toast?.let { Toast.makeText(c, it, Toast.LENGTH_SHORT).show(); vm.toast = null } }

    val main = vm.scr in listOf(Scr.Home, Scr.Products, Scr.Sales, Scr.Customers)
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(C.Bg).windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.navigationBars))) {
        Box(Modifier.weight(1f)) {
            when (val x = vm.scr) {
                Scr.Home -> Home(vm)
                Scr.Products -> Products(vm)
                Scr.Sales -> Sales(vm)
                Scr.Customers -> Customers(vm)
                is Scr.Product -> ProductScreen(vm, x.id)
                is Scr.Sale -> SaleScreen(vm, x.id)
                is Scr.Customer -> CustomerScreen(vm, x.id)
                Scr.NewSale -> NewSale(vm)
                Scr.Reports -> Reports(vm)
                Scr.Settings -> Settings(vm)
                Scr.QuickIn -> QuickIn(vm)
            }
        }
        if (main) Row(Modifier.fillMaxWidth().background(C.Card).padding(vertical = 6.dp)) {
            Tab(Icons.Rounded.Home, "Özet", vm.scr == Scr.Home) { vm.tab(Scr.Home) }
            Tab(Icons.Rounded.Inventory2, "Ürünler", vm.scr == Scr.Products) { vm.tab(Scr.Products) }
            Tab(Icons.AutoMirrored.Rounded.ReceiptLong, "Satışlar", vm.scr == Scr.Sales) { vm.tab(Scr.Sales) }
            Tab(Icons.Rounded.People, "Müşteriler", vm.scr == Scr.Customers) { vm.tab(Scr.Customers) }
        }
    }

    when (val d = vm.dlg) {
        is Dlg.EditProduct -> ProductSheet(vm, d.id, d.barcode, d.quick) { vm.dlg = null }
        is Dlg.Labels -> LabelSheet(vm, d.pids) { vm.dlg = null }
        is Dlg.Stock -> StockSheet(vm, d.kind, d.pid) { vm.dlg = null }
        is Dlg.EditCustomer -> CustomerSheet(vm, d.id) { vm.dlg = null }
        null -> {}
    }
    PortalHost()
    }
}

@Composable
private fun RowScope.Tab(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) C.TealSoft else Color.Transparent).padding(horizontal = 16.dp, vertical = 4.dp)) {
            Icon(icon, label, tint = if (on) C.Teal else C.Mute, modifier = Modifier.size(22.dp))
        }
        Text(label, style = T.small.copy(fontSize = 12.sp, color = if (on) C.Teal else C.Mute))
    }
}

// ------------------------------------------------------------------
// Özet
// ------------------------------------------------------------------

@Composable
fun Home(vm: Vm) {
    val s = vm.s
    val stock = remember(s.moves) { s.stockAll() }
    val todayStart = startOf(0)
    val live = s.sales.filter { !it.cancelled }
    val todaySum = live.filter { it.ts >= todayStart }.sumOf { it.totals().total }
    val monthSum = live.filter { it.ts >= startOf(2) }.sumOf { it.totals().total }
    val deliveries = live.filter { !it.delivered && it.delivery != null && it.delivery <= today() }.sortedBy { it.delivery }
    val upcoming = live.filter { !it.delivered && it.delivery != null && it.delivery > today() }.sortedBy { it.delivery }.take(5)
    val low = s.products.filter { !it.archived }.map { it to (stock[it.id] ?: (0 to 0)) }
        .filter { (p, q) -> q.first + q.second <= p.min }.sortedBy { it.second.first + it.second.second }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.company.title.ifBlank { "Depo" }, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(showDate(System.currentTimeMillis()), style = T.small)
                }
                IconButton({ vm.go(Scr.Reports) }) { Icon(Icons.Rounded.BarChart, "Raporlar", tint = C.Ink) }
                IconButton({ vm.go(Scr.Settings) }) { Icon(Icons.Rounded.Settings, "Ayarlar", tint = C.Ink) }
            }
            if (s.company.title.isBlank()) CardBox(Modifier.padding(top = 12.dp), onClick = { vm.go(Scr.Settings) }) {
                Text("Önce firma bilgilerini gir", style = T.bodyB)
                Text("Faturada unvan, adres, vergi dairesi ve VKN görünsün diye Ayarlar'dan bir kez doldur.", style = T.small)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("Yeni satış", Modifier.weight(1f).height(56.dp), Icons.Rounded.PointOfSale) { vm.go(Scr.NewSale) }
                Btn("Mal girişi", Modifier.weight(1f).height(56.dp), Icons.Rounded.AddBox, kind = 1) { vm.go(Scr.QuickIn) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("Transfer", Modifier.weight(1f), Icons.Rounded.SwapHoriz, kind = 1) { vm.dlg = Dlg.Stock("transfer", null) }
                val c = LocalContext.current
                Btn("Barkod ara", Modifier.weight(1f), Icons.Rounded.QrCodeScanner, kind = 1) { scan(c) { code -> vm.openCode(code) } }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CardBox(Modifier.weight(1f)) { Text("Bugün", style = T.small); Text(tl0(todaySum), style = T.num) }
                CardBox(Modifier.weight(1f)) { Text("Bu ay", style = T.small); Text(tl0(monthSum), style = T.num) }
            }
            if (deliveries.isNotEmpty()) Section("Teslim edilecek (${deliveries.size})")
        }
        items(deliveries, key = { "d" + it.id }) { DeliveryRow(vm, it, late = it.delivery!! < today()) }
        if (upcoming.isNotEmpty()) {
            item { Section("Yaklaşan teslimatlar") }
            items(upcoming, key = { "u" + it.id }) { DeliveryRow(vm, it, false) }
        }
        item { Section(if (low.isEmpty()) "Stok durumu" else "Azalan stok (${low.size})") }
        if (low.isEmpty()) item {
            Empty(if (s.products.isEmpty()) "Henüz ürün yok. Ürünler sekmesinden ekleyebilir ya da Ayarlar'dan listeni toplu aktarabilirsin." else "Tüm ürünlerde yeterli stok var.")
        }
        items(low.take(30), key = { "l" + it.first.id }) { (p, q) ->
            CardBox(Modifier.padding(bottom = 8.dp), onClick = { vm.go(Scr.Product(p.id)) }, pad = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.title, style = T.bodyB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(p.cat, style = T.small)
                    }
                    StockBadge(q.first, q.second, p.min)
                }
            }
        }
    }
}

@Composable
private fun DeliveryRow(vm: Vm, s: Sale, late: Boolean) {
    CardBox(Modifier.padding(bottom = 8.dp), onClick = { vm.go(Scr.Sale(s.id)) }, pad = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.cust.name.ifBlank { "Müşteri" }, style = T.bodyB, maxLines = 1)
                Text(s.items.joinToString(", ") { it.name }, style = T.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOf(s.cust.address, s.cust.district).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Adres yok" }, style = T.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(showDay(s.delivery!!), style = T.bodyB.copy(color = if (late) C.Red else C.Teal))
                if (s.install) Text("Kurulum", style = T.small.copy(color = C.Amber))
            }
        }
    }
}
