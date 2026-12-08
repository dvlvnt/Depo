package com.dvlvnt.depo.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.dvlvnt.depo.data.*
import java.util.UUID
import kotlinx.coroutines.launch

sealed interface Scr {
    data object Home : Scr
    data object Products : Scr
    data object Sales : Scr
    data object Customers : Scr
    data class Product(val id: String) : Scr
    data class Sale(val id: String) : Scr
    data class Customer(val id: String) : Scr
    data object NewSale : Scr
    data object Reports : Scr
    data object Settings : Scr
    data object QuickIn : Scr
}

sealed interface Dlg {
    data class EditProduct(val id: String?, val barcode: String = "", val quick: Boolean = false) : Dlg
    data class Labels(val pids: List<String>?) : Dlg
    data class Stock(val kind: String, val pid: String?) : Dlg   // in, transfer, fix
    data class EditCustomer(val id: String?) : Dlg
}

class Vm(app: Application) : AndroidViewModel(app) {
    var s by mutableStateOf(Store.load(app)); private set
    val stack = mutableStateListOf<Scr>(Scr.Home)
    val scr get() = stack.last()
    var dlg by mutableStateOf<Dlg?>(null)
    var toast by mutableStateOf<String?>(null)

    /** Yeni satış taslağı (ekranlar arası korunur) */
    var draft by mutableStateOf(Draft())

    fun go(x: Scr) { stack.add(x) }
    fun tab(x: Scr) { stack.clear(); stack.add(x) }
    fun back(): Boolean { if (stack.size > 1) { stack.removeAt(stack.lastIndex); return true }; if (scr != Scr.Home) { tab(Scr.Home); return true }; return false }

    private fun set(n: AppState) { s = n; Store.save(n) }

    /** Barkod ya da kodla ürün bulur. Demo barkodu okutulduysa ürünü tüm bilgileriyle ekler. */
    fun findCode(code: String): Product? {
        s.products.firstOrNull { it.barcode == code }?.let { return it }
        s.products.firstOrNull { it.code.isNotBlank() && it.code.equals(code, true) }?.let { return it }
        val d = Demo.find(code) ?: return null
        val p = d.copy(id = newId())
        saveProduct(p)
        toast = "Demo ürün eklendi: ${p.title}"
        return p
    }

    /** Okutulan barkod: ürün varsa aç, yoksa yeni ürün formu */
    fun openCode(code: String) {
        val p = findCode(code)
        if (p != null) go(Scr.Product(p.id)) else { toast = "Bu barkodla ürün yok, yeni ürün olarak ekle"; dlg = Dlg.EditProduct(null, code) }
    }

    // ---------- hızlı mal girişi ----------
    var quick by mutableStateOf<List<Pair<String, Int>>>(emptyList())
    var quickLoc by mutableStateOf(STORE)
    fun quickAdd(pid: String, n: Int = 1) {
        val i = quick.indexOfFirst { it.first == pid }
        quick = if (i < 0) listOf(pid to n) + quick else quick.mapIndexed { k, x -> if (k == i) x.first to (x.second + n).coerceAtLeast(0) else x }
    }
    fun quickSave(note: String) {
        val now = System.currentTimeMillis()
        val mv = quick.filter { it.second > 0 }.map { (pid, n) -> Move(newId(), pid, "in", n, to = quickLoc, ts = now, note = note, cost = s.product(pid)?.buy) }
        set(s.copy(moves = s.moves + mv))
        toast = "${mv.sumOf { it.qty }} adet girildi"
        quick = emptyList()
    }

    fun newBarcode() = Barcode.next(s.products.map { it.barcode })

    /** Barkodu olmayan tüm ürünlere mağaza içi barkod verir */
    fun assignBarcodes(): Int {
        val used = s.products.map { it.barcode }.toMutableList()
        var n = 0
        val ps = s.products.map { p ->
            if (p.barcode.isNotBlank()) p else { n++; val b = Barcode.next(used); used += b; p.copy(barcode = b) }
        }
        if (n > 0) set(s.copy(products = ps))
        return n
    }

    // ---------- ürün ----------
    fun saveProduct(p: Product, firstQty: Int = 0, firstLoc: String = STORE) {
        val exists = s.products.any { it.id == p.id }
        var n = s.copy(products = if (exists) s.products.map { if (it.id == p.id) p else it } else s.products + p)
        if (p.cat.isNotBlank() && p.cat !in n.cats) n = n.copy(cats = n.cats + p.cat)
        if (!exists && firstQty > 0) n = n.copy(moves = n.moves + Move(newId(), p.id, "in", firstQty, to = firstLoc, ts = System.currentTimeMillis(), note = "Açılış stoğu", cost = p.buy))
        set(n)
    }
    fun archiveProduct(id: String, v: Boolean) = set(s.copy(products = s.products.map { if (it.id == id) it.copy(archived = v) else it }))

    fun move(m: Move) = set(s.copy(moves = s.moves + m))

    /** Sayımda bulunan gerçek adede göre fark hareketi */
    fun fix(pid: String, loc: String, real: Int, note: String) {
        val diff = real - s.stock(pid, loc)
        if (diff == 0) return
        move(Move(newId(), pid, "fix", kotlin.math.abs(diff), from = if (diff < 0) loc else null, to = if (diff > 0) loc else null, ts = System.currentTimeMillis(), note = note))
    }

    // ---------- müşteri ----------
    fun saveCustomer(c: Customer) {
        val exists = s.customers.any { it.id == c.id }
        set(s.copy(customers = if (exists) s.customers.map { if (it.id == c.id) c else it } else s.customers + c))
    }
    fun deleteCustomer(id: String) = set(s.copy(customers = s.customers.filter { it.id != id }))

    // ---------- satış ----------
    fun nextNo(co: Company = s.company): String {
        val y = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val pre = co.prefix.uppercase().filter { it.isLetterOrDigit() }.padEnd(3, 'X').take(3)
        return pre + y + "%09d".format(co.next)
    }

    fun commitSale(d: Draft): String {
        val now = System.currentTimeMillis()
        var cust = d.cust
        var n = s
        if (cust.name.isNotBlank() && d.saveCustomer) {
            n = if (n.customers.any { it.id == cust.id }) n.copy(customers = n.customers.map { if (it.id == cust.id) cust else it })
            else n.copy(customers = n.customers + cust)
        }
        val sale = Sale(
            id = newId(), no = nextNo(n.company), ettn = UUID.randomUUID().toString(), ts = now, cust = cust,
            items = d.items.map { it.copy(cost = n.product(it.pid)?.buy ?: 0) },
            pay = d.pay, delivery = d.delivery, install = d.install, note = d.note.trim(),
        )
        val mv = sale.items.map { Move(newId(), it.pid, "sale", it.qty, from = it.loc, ts = now, saleId = sale.id, serials = it.serials, note = cust.name) }
        n = n.copy(sales = n.sales + sale, moves = n.moves + mv, company = n.company.copy(next = n.company.next + 1))
        set(n)
        draft = Draft()
        return sale.id
    }

    fun setDelivered(id: String, v: Boolean) = set(s.copy(sales = s.sales.map { if (it.id == id) it.copy(delivered = v) else it }))

    /** İptal: mallar çıktığı yere geri döner, belge "İPTAL" olarak kalır */
    fun cancelSale(id: String) {
        val sale = s.sales.firstOrNull { it.id == id } ?: return
        if (sale.cancelled) return
        val now = System.currentTimeMillis()
        val back = sale.items.map { Move(newId(), it.pid, "cancel", it.qty, to = it.loc, ts = now, saleId = id, serials = it.serials, note = sale.no) }
        set(s.copy(sales = s.sales.map { if (it.id == id) it.copy(cancelled = true) else it }, moves = s.moves + back))
    }

    /** Bir kalemin iadesi: mal seçilen yere döner (fatura değişmez, iade faturası ayrıca kesilmelidir) */
    fun returnItem(saleId: String, idx: Int, qty: Int, loc: String, note: String) {
        val sale = s.sales.firstOrNull { it.id == saleId } ?: return
        val it = sale.items.getOrNull(idx) ?: return
        move(Move(newId(), it.pid, "return", qty, to = loc, ts = System.currentTimeMillis(), saleId = saleId, note = listOf(sale.no, note).filter { x -> x.isNotBlank() }.joinToString(" · ")))
    }
    fun returned(saleId: String, pid: String) = s.moves.filter { it.saleId == saleId && it.pid == pid && it.kind == "return" }.sumOf { it.qty }

    fun saveCompany(c: Company) = set(s.copy(company = c))

    fun restore(n: AppState) = set(n)
    fun importProducts(list: List<Imp>) {
        val now = System.currentTimeMillis()
        var n = s
        val photos = ArrayList<Pair<String, String>>()   // ürün id → resim adresi
        list.forEach { imp ->
            val p = imp.p; val q = imp.shop to imp.store
            val old = n.products.firstOrNull { o -> (p.code.isNotBlank() && o.code == p.code) || (p.barcode.isNotBlank() && o.barcode == p.barcode) }
            val pp = if (old != null) p.copy(id = old.id, photo = old.photo) else p
            if (imp.img != null) photos += pp.id to imp.img
            n = n.copy(products = if (old != null) n.products.map { if (it.id == old.id) pp else it } else n.products + pp)
            if (pp.cat.isNotBlank() && pp.cat !in n.cats) n = n.copy(cats = n.cats + pp.cat)
            if (old == null) {
                if (q.first > 0) n = n.copy(moves = n.moves + Move(newId(), pp.id, "in", q.first, to = SHOP, ts = now, note = "Listeden aktarıldı", cost = pp.buy))
                if (q.second > 0) n = n.copy(moves = n.moves + Move(newId(), pp.id, "in", q.second, to = STORE, ts = now, note = "Listeden aktarıldı", cost = pp.buy))
            }
        }
        set(n)
        toast = "${list.size} ürün aktarıldı" + if (photos.isNotEmpty()) ", resimler iniyor…" else ""
        if (photos.isNotEmpty()) downloadPhotos(photos)
    }

    var downloading by mutableStateOf(0)

    /** Resimleri sırayla indirir, her biri inince ürüne bağlar */
    private fun downloadPhotos(list: List<Pair<String, String>>) {
        val app = getApplication<Application>()
        downloading = list.size
        kotlinx.coroutines.MainScope().launch {
            var ok = 0
            for ((pid, url) in list) {
                val name = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    run {
                        runCatching {
                            val tmp = java.io.File(app.cacheDir, "indir.img")
                            val con = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                            con.connectTimeout = 10000; con.readTimeout = 20000; con.instanceFollowRedirects = true
                            con.inputStream.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
                            Photos.save(app, android.net.Uri.fromFile(tmp), pid)
                        }.getOrNull()
                    }
                }
                if (name != null) { ok++; s.product(pid)?.let { p -> if (p.photo != name) set(s.copy(products = s.products.map { if (it.id == pid) it.copy(photo = name) else it })) } }
                downloading--
            }
            toast = if (ok == list.size) "Resimler indirildi" else "$ok/${list.size} resim indirildi (internet bağlantısını kontrol et)"
        }
    }
}

data class Draft(
    val cust: Customer = Customer(newId(), ""),
    val saveCustomer: Boolean = true,
    val items: List<SaleItem> = emptyList(),
    val pay: String = "Nakit",
    val delivery: String? = null,
    val install: Boolean = false,
    val note: String = "",
)
