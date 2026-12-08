package com.dvlvnt.depo.data

import kotlinx.serialization.Serializable

/** Tutarlar kuruş cinsinden (Long) tutulur, yuvarlama hatası olmasın diye. Satış fiyatları KDV dahildir. */

const val SHOP = "dukkan"
const val STORE = "depo"
val LOCS = listOf(SHOP, STORE)
fun locName(l: String?) = when (l) { SHOP -> "Dükkân"; STORE -> "Depo"; else -> "—" }

val DEFAULT_CATS = listOf(
    "Buzdolabı", "Çamaşır makinesi", "Bulaşık makinesi", "Kurutma makinesi", "Fırın", "Ocak",
    "Davlumbaz", "Derin dondurucu", "Klima", "Televizyon", "Süpürge", "Küçük ev aletleri", "Diğer",
)

@Serializable
data class Product(
    val id: String,
    val code: String,                 // ürün kodu (faturada görünür)
    val brand: String,
    val model: String,
    val cat: String,
    val color: String = "",
    val barcode: String = "",
    val buy: Long = 0,                // alış (KDV dahil, kuruş)
    val sell: Long = 0,               // satış (KDV dahil, kuruş)
    val vat: Int = 20,
    val min: Int = 1,                 // bu sayının altına düşünce uyarı
    val serials: Boolean = true,      // seri numarası takip edilsin mi
    val note: String = "",
    val archived: Boolean = false,
    val photo: String? = null,        // telefondaki fotoğraf dosyasının adı
) {
    val title get() = listOf(brand, model).filter { it.isNotBlank() }.joinToString(" ")
    val full get() = listOf(brand, model, color).filter { it.isNotBlank() }.joinToString(" ")
}

/**
 * Stok hareketi. Stok sayıları bu hareketlerden hesaplanır.
 * from = çıktığı yer, to = girdiği yer (ikisinden biri boş olabilir).
 */
@Serializable
data class Move(
    val id: String,
    val pid: String,
    val kind: String,                 // in, sale, return, transfer, fix, cancel
    val qty: Int,
    val from: String? = null,
    val to: String? = null,
    val ts: Long,
    val note: String = "",
    val saleId: String? = null,
    val serials: List<String> = emptyList(),
    val cost: Long? = null,           // mal girişinde birim alış
)

@Serializable
data class Customer(
    val id: String,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val district: String = "",
    val city: String = "",
    val taxNo: String = "",           // TCKN (11) ya da VKN (10)
    val taxOffice: String = "",
    val email: String = "",
    val note: String = "",
)

@Serializable
data class SaleItem(
    val pid: String,
    val code: String,
    val name: String,
    val qty: Int,
    val price: Long,                  // birim, KDV dahil, iskontodan önce
    val vat: Int,
    val disc: Double = 0.0,           // iskonto %
    val loc: String = STORE,
    val serials: List<String> = emptyList(),
    val cost: Long = 0,               // satış anındaki birim alış (kâr raporu için)
)

@Serializable
data class Sale(
    val id: String,
    val no: String,                   // belge no
    val ettn: String,
    val ts: Long,
    val cust: Customer,
    val items: List<SaleItem>,
    val pay: String = "Nakit",
    val delivery: String? = null,     // yyyy-MM-dd
    val install: Boolean = false,
    val delivered: Boolean = false,
    val note: String = "",
    val cancelled: Boolean = false,
)

@Serializable
data class Company(
    val title: String = "",
    val address: String = "",
    val district: String = "",
    val city: String = "",
    val phone: String = "",
    val email: String = "",
    val web: String = "",
    val taxOffice: String = "",
    val vkn: String = "",
    val mersis: String = "",
    val tradeReg: String = "",
    val iban: String = "",
    val prefix: String = "DEP",
    val next: Long = 1,
    val scenario: String = "EARSIVFATURA",
    val footer: String = "İrsaliye yerine geçer.",
    val logo: String? = null,         // telefondaki logo dosyasının adı
)

@Serializable
data class AppState(
    val products: List<Product> = emptyList(),
    val moves: List<Move> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val sales: List<Sale> = emptyList(),
    val company: Company = Company(),
    val cats: List<String> = DEFAULT_CATS,
)

val PAYS = listOf("Nakit", "Kredi kartı", "Havale/EFT", "Taksit", "Veresiye")
