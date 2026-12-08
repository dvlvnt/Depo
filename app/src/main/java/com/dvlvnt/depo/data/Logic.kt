package com.dvlvnt.depo.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true; prettyPrint = false }
val TR = Locale("tr", "TR")

fun newId() = UUID.randomUUID().toString().substring(0, 13).replace("-", "")

// ---------------- para ----------------

/** 1249990 → "12.499,90" */
fun money(k: Long): String {
    val neg = k < 0; val a = kotlin.math.abs(k)
    val lira = (a / 100).toString().reversed().chunked(3).joinToString(".").reversed()
    return (if (neg) "-" else "") + lira + "," + "%02d".format(a % 100)
}
fun tl(k: Long) = money(k) + " TL"
/** Kuruşsuz kısa gösterim: "12.500 TL" */
fun tl0(k: Long) = money((k + 50) / 100 * 100).substringBefore(',') + " TL"

/** "12.499,90", "12499.9", "12 500" → kuruş. Hatalıysa null. */
fun parseMoney(raw: String): Long? {
    var s = raw.trim().replace(" ", "").replace("TL", "", true).replace("₺", "")
    if (s.isEmpty()) return null
    val hasDot = '.' in s; val hasComma = ',' in s
    s = when {
        hasDot && hasComma -> if (s.lastIndexOf(',') > s.lastIndexOf('.')) s.replace(".", "").replace(',', '.') else s.replace(",", "")
        hasComma -> s.replace(',', '.')
        hasDot -> { val after = s.length - s.lastIndexOf('.') - 1; if (s.count { it == '.' } == 1 && after in 1..2) s else s.replace(".", "") }
        else -> s
    }
    return s.toDoubleOrNull()?.let { (it * 100).roundToLong() }
}
fun moneyInput(k: Long): String = if (k == 0L) "" else money(k).let { if (it.endsWith(",00")) it.dropLast(3) else it }

// ---------------- tarih ----------------

fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(System.currentTimeMillis())
fun dayOf(ts: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(ts)
fun showDate(ts: Long): String = SimpleDateFormat("d MMM yyyy", TR).format(ts)
fun showDateTime(ts: Long): String = SimpleDateFormat("d MMM yyyy HH:mm", TR).format(ts)
fun showDay(ymd: String): String = runCatching {
    val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(ymd)!!
    val t = today()
    val tm = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(System.currentTimeMillis() + 86_400_000)
    when (ymd) { t -> "Bugün"; tm -> "Yarın"; else -> SimpleDateFormat("d MMM EEE", TR).format(d) }
}.getOrDefault(ymd)

fun startOf(period: Int): Long {
    val c = Calendar.getInstance(TR)
    c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    when (period) {
        1 -> c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY).also { if (c.timeInMillis > System.currentTimeMillis()) c.add(Calendar.WEEK_OF_YEAR, -1) }
        2 -> c.set(Calendar.DAY_OF_MONTH, 1)
        3 -> c.set(Calendar.DAY_OF_YEAR, 1)
    }
    return c.timeInMillis
}

// ---------------- stok ----------------

fun AppState.stock(pid: String, loc: String): Int =
    moves.sumOf { m -> if (m.pid != pid) 0 else (if (m.to == loc) m.qty else 0) - (if (m.from == loc) m.qty else 0) }

fun AppState.stockAll(): Map<String, Pair<Int, Int>> {
    val m = HashMap<String, IntArray>()
    moves.forEach { mv ->
        val a = m.getOrPut(mv.pid) { IntArray(2) }
        if (mv.to == SHOP) a[0] += mv.qty; if (mv.from == SHOP) a[0] -= mv.qty
        if (mv.to == STORE) a[1] += mv.qty; if (mv.from == STORE) a[1] -= mv.qty
    }
    return m.mapValues { it.value[0] to it.value[1] }
}

fun AppState.product(id: String) = products.firstOrNull { it.id == id }

fun kindName(k: String) = when (k) {
    "in" -> "Mal girişi"; "sale" -> "Satış"; "return" -> "İade"; "transfer" -> "Transfer"; "fix" -> "Sayım düzeltme"; "cancel" -> "Satış iptali"; else -> k
}

// ---------------- fatura hesapları ----------------

data class Line(val gross: Long, val disc: Long, val net: Long, val base: Long, val vatAmt: Long, val unitBase: Double)

/** Bir satır: KDV dahil fiyattan matrah ve KDV'yi ayırır. */
fun SaleItem.line(): Line {
    val gross = price * qty
    val disc = (gross * disc / 100.0).roundToLong()
    val net = gross - disc
    val base = (net / (1 + vat / 100.0)).roundToLong()
    val unitBase = price / (1 + vat / 100.0) / 100.0
    return Line(gross, disc, net, base, net - base, unitBase)
}

data class Totals(val baseGross: Long, val disc: Long, val base: Long, val vat: Map<Int, Long>, val vatSum: Long, val total: Long, val cost: Long)

fun Sale.totals(): Totals {
    val ls = items.map { it to it.line() }
    val discBase = ls.sumOf { (it.second.disc / (1 + it.first.vat / 100.0)).roundToLong() }
    val base = ls.sumOf { it.second.base }
    val vat = ls.groupBy { it.first.vat }.mapValues { e -> e.value.sumOf { it.second.vatAmt } }.toSortedMap()
    return Totals(base + discBase, discBase, base, vat, vat.values.sum(), ls.sumOf { it.second.net }, items.sumOf { it.cost * it.qty })
}

// ---------------- yazıyla tutar ----------------

private val ONES = listOf("", "Bir", "İki", "Üç", "Dört", "Beş", "Altı", "Yedi", "Sekiz", "Dokuz")
private val TENS = listOf("", "On", "Yirmi", "Otuz", "Kırk", "Elli", "Altmış", "Yetmiş", "Seksen", "Doksan")
private val BIG = listOf("", "Bin", "Milyon", "Milyar", "Trilyon")

private fun three(n: Int): String {
    val h = n / 100; val t = n / 10 % 10; val o = n % 10
    return (if (h == 0) "" else if (h == 1) "Yüz" else ONES[h] + "Yüz") + TENS[t] + ONES[o]
}

fun words(n: Long): String {
    if (n == 0L) return "Sıfır"
    val parts = ArrayList<String>()
    var x = n; var i = 0
    while (x > 0) {
        val g = (x % 1000).toInt()
        if (g > 0) parts += (if (i == 1 && g == 1) "" else three(g)) + BIG[i]
        x /= 1000; i++
    }
    return parts.reversed().joinToString("")
}

/** 164900 → "BinAltıYüzKırkDokuzTL", kuruş varsa "…TL OtuzKr" */
fun inWords(k: Long): String = words(k / 100) + "TL" + (if (k % 100 != 0L) " " + words(k % 100) + "Kr" else "")

// ---------------- kayıt ----------------

object Store {
    private lateinit var file: File
    private lateinit var dir: File

    fun load(c: Context): AppState {
        file = File(c.filesDir, "depo.json")
        dir = File(c.filesDir, "yedek").apply { mkdirs() }
        return runCatching { JSON.decodeFromString<AppState>(file.readText()) }.getOrNull()
            ?: runCatching { File(file.path + ".bak").readText().let { JSON.decodeFromString<AppState>(it) } }.getOrNull()
            ?: AppState()
    }

    fun save(s: AppState) {
        val txt = JSON.encodeToString(AppState.serializer(), s)
        val tmp = File(file.path + ".tmp")
        tmp.writeText(txt)
        if (file.exists()) file.copyTo(File(file.path + ".bak"), overwrite = true)
        tmp.renameTo(file)
        // günde bir kopya, son 30 gün
        val d = File(dir, "depo-${today()}.json")
        runCatching { d.writeText(txt) }
        dir.listFiles()?.sortedByDescending { it.name }?.drop(30)?.forEach { it.delete() }
    }

    fun backups(): List<File> = dir.listFiles()?.sortedByDescending { it.name }.orEmpty()
}
