package com.dvlvnt.depo.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dvlvnt.depo.data.*

@Composable
fun Customers(vm: Vm) {
    val s = vm.s
    var q by rememberSaveable { mutableStateOf("") }
    val spent = remember(s.sales) { s.sales.filter { !it.cancelled }.groupBy { it.cust.id }.mapValues { e -> e.value.sumOf { it.totals().total } } }
    val list = s.customers.filter { q.isBlank() || matches(q, it.name, it.phone, it.address, it.district, it.city, it.taxNo) }.sortedBy { norm(it.name) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 90.dp)) {
            item {
                Text("Müşteriler", style = T.title)
                Text("${s.customers.size} kişi", style = T.small, modifier = Modifier.padding(bottom = 12.dp))
                SearchBox(q, { q = it }, "Ad, telefon, adres ara")
                Spacer(Modifier.height(10.dp))
            }
            if (list.isEmpty()) item { Empty(if (s.customers.isEmpty()) "Henüz müşteri yok. Satış yaparken eklenir ya da + ile ekleyebilirsin." else "Bu aramada müşteri yok.") }
            items(list, key = { it.id }) { cu ->
                CardBox(Modifier.padding(bottom = 8.dp), onClick = { vm.go(Scr.Customer(cu.id)) }, pad = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(cu.name, style = T.bodyB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOf(cu.phone, cu.district, cu.city).filter { it.isNotBlank() }.joinToString(" · "), style = T.small, maxLines = 1)
                        }
                        spent[cu.id]?.let { Text(tl0(it), style = T.bodyB.copy(color = C.Teal)) }
                    }
                }
            }
        }
        FloatingActionButton(
            { vm.dlg = Dlg.EditCustomer(null) }, Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = C.Teal, contentColor = Color.White, shape = RoundedCornerShape(18.dp),
        ) { Icon(Icons.Rounded.PersonAdd, "Müşteri ekle") }
    }
}

@Composable
fun CustomerScreen(vm: Vm, id: String) {
    val cu = vm.s.customers.firstOrNull { it.id == id } ?: run { vm.back(); return }
    val c = LocalContext.current
    val sales = vm.s.sales.filter { it.cust.id == id }.sortedByDescending { it.ts }
    var del by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Top(cu.name, vm) { IconButton({ vm.dlg = Dlg.EditCustomer(id) }) { Icon(Icons.Rounded.Edit, "Düzenle", tint = C.Ink) } }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
                CardBox {
                    if (cu.phone.isNotBlank()) KV("Telefon", cu.phone)
                    val adr = listOf(cu.address, cu.district, cu.city).filter { it.isNotBlank() }.joinToString(", ")
                    if (adr.isNotBlank()) Text(adr, style = T.body, modifier = Modifier.padding(vertical = 4.dp))
                    if (cu.taxNo.isNotBlank()) KV(if (cu.taxNo.length == 10) "VKN" else "TCKN", cu.taxNo)
                    if (cu.taxOffice.isNotBlank()) KV("Vergi dairesi", cu.taxOffice)
                    if (cu.email.isNotBlank()) KV("E-posta", cu.email)
                    if (cu.note.isNotBlank()) Text(cu.note, style = T.small, modifier = Modifier.padding(top = 6.dp))
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cu.phone.isNotBlank()) Btn("Ara", Modifier.weight(1f), Icons.Rounded.Call, kind = 1) { c.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + cu.phone))) }
                    Btn("Satış yap", Modifier.weight(1f), Icons.Rounded.PointOfSale) { vm.draft = vm.draft.copy(cust = cu, saveCustomer = true); vm.go(Scr.NewSale) }
                }
                Section("Aldıkları (${sales.count { !it.cancelled }})")
                if (sales.isEmpty()) Empty("Henüz satış yok.")
            }
            items(sales, key = { it.id }) { SaleRow(vm, it) }
            item {
                Spacer(Modifier.height(20.dp))
                Btn("Müşteriyi sil", Modifier.fillMaxWidth(), Icons.Rounded.Delete, kind = 2) { del = true }
            }
        }
    }
    if (del) Confirm("Müşteri silinsin mi?", "Geçmiş satışlar ve faturalar silinmez, sadece müşteri listeden kalkar.", "Sil", { vm.deleteCustomer(id); vm.back() }, { del = false })
}

@Composable
fun CustomerFields(cu: Customer, onChange: (Customer) -> Unit, compact: Boolean = false) {
    Field(cu.name, { onChange(cu.copy(name = it)) }, "Ad soyad / firma unvanı")
    Field(cu.phone, { onChange(cu.copy(phone = it)) }, "Telefon", phone = true)
    Field(cu.address, { onChange(cu.copy(address = it)) }, "Adres", lines = 2)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Field(cu.district, { onChange(cu.copy(district = it)) }, "İlçe", Modifier.weight(1f))
        Field(cu.city, { onChange(cu.copy(city = it)) }, "İl", Modifier.weight(1f))
    }
    Field(cu.taxNo, { onChange(cu.copy(taxNo = it.filter(Char::isDigit).take(11))) }, "TCKN (11 hane) ya da VKN (10 hane)", number = true)
    if (cu.taxNo.length == 10 || !compact) Field(cu.taxOffice, { onChange(cu.copy(taxOffice = it)) }, "Vergi dairesi")
    if (!compact) {
        Field(cu.email, { onChange(cu.copy(email = it)) }, "E-posta", caps = false)
        Field(cu.note, { onChange(cu.copy(note = it)) }, "Not", lines = 2)
    }
}

@Composable
fun CustomerSheet(vm: Vm, id: String?, onClose: () -> Unit) {
    var cu by remember { mutableStateOf(id?.let { i -> vm.s.customers.firstOrNull { it.id == i } } ?: Customer(newId(), "")) }
    Sheet(if (id == null) "Yeni müşteri" else "Müşteriyi düzenle", onClose, bottom = {
        Btn("Kaydet", Modifier.weight(1f), Icons.Rounded.Check, enabled = cu.name.isNotBlank()) {
            vm.saveCustomer(cu.copy(name = cu.name.trim())); vm.toast = "Kaydedildi"; onClose()
        }
    }) { CustomerFields(cu, { cu = it }) }
}

@Composable
fun CustomerPicker(vm: Vm, onPick: (Customer) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    Sheet("Müşteri seç", onClose) {
        SearchBox(q, { q = it }, "Ad, telefon")
        Spacer(Modifier.height(8.dp))
        vm.s.customers.filter { q.isBlank() || matches(q, it.name, it.phone, it.district) }.sortedBy { norm(it.name) }.take(80).forEach { cu ->
            Column(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(C.Card).clickable { onPick(cu) }.padding(12.dp)) {
                Text(cu.name, style = T.bodyB)
                Text(listOf(cu.phone, cu.district, cu.city).filter { it.isNotBlank() }.joinToString(" · "), style = T.small)
            }
        }
    }
}
