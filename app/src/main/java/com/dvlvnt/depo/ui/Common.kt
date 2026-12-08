package com.dvlvnt.depo.ui

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.dvlvnt.depo.R
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.io.File
import java.util.Calendar

object C {
    val Bg = Color(0xFFF2F1EC)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF1C1B19)
    val Mute = Color(0xFF6F6C64)
    val Line = Color(0xFFE2DFD6)
    val Teal = Color(0xFF0F4C5C)
    val TealSoft = Color(0xFFDCE9EC)
    val Amber = Color(0xFFE9A23B)
    val AmberSoft = Color(0xFFFBEBD2)
    val Red = Color(0xFFB3261E)
    val RedSoft = Color(0xFFF9DEDC)
    val Green = Color(0xFF2E7D4F)
    val GreenSoft = Color(0xFFDDF0E3)
}

val Manrope = FontFamily(
    Font(R.font.manrope_500, FontWeight.Medium), Font(R.font.manrope_600, FontWeight.SemiBold),
    Font(R.font.manrope_700, FontWeight.Bold), Font(R.font.manrope_800, FontWeight.ExtraBold),
)

object T {
    val title = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 30.sp, color = C.Ink, letterSpacing = (-0.4).sp)
    val h = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp, color = C.Ink)
    val body = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp, color = C.Ink)
    val bodyB = body.copy(fontWeight = FontWeight.Bold)
    val small = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, color = C.Mute)
    val num = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = C.Ink)
}

@Composable
fun Top(title: String, vm: Vm, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ vm.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri", tint = C.Ink) }
        Text(title, style = T.h, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

@Composable
fun CardBox(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, pad: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Card)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(pad),
        content = content,
    )
}
typealias Dp = androidx.compose.ui.unit.Dp

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    number: Boolean = false, phone: Boolean = false, lines: Int = 1, suffix: String? = null, trailing: (@Composable () -> Unit)? = null,
    caps: Boolean = true,
) {
    Column(modifier.padding(bottom = 10.dp)) {
        Text(label, style = T.small.copy(fontSize = 12.sp), modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(12.dp))
                .padding(start = 12.dp, end = if (trailing != null) 0.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value, onChange, Modifier.weight(1f).padding(vertical = 12.dp), textStyle = T.body, cursorBrush = SolidColor(C.Teal),
                singleLine = lines == 1, minLines = lines,
                keyboardOptions = KeyboardOptions(
                    keyboardType = when { number -> KeyboardType.Decimal; phone -> KeyboardType.Phone; else -> KeyboardType.Text },
                    capitalization = if (caps && !number && !phone) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
                ),
            )
            if (suffix != null) Text(suffix, style = T.small, modifier = Modifier.padding(start = 6.dp))
            trailing?.invoke()
        }
    }
}

@Composable
fun Chip(text: String, on: Boolean, color: Color = C.Teal, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (on) color else C.Card)
            .border(BorderStroke(1.dp, if (on) color else C.Line), RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, style = T.small.copy(color = if (on) Color.White else C.Ink, fontWeight = FontWeight.Bold), maxLines = 1) }
}

@Composable
fun Btn(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, kind: Int = 0, enabled: Boolean = true, onClick: () -> Unit) {
    // kind: 0 ana, 1 ikincil, 2 tehlikeli
    val bg = when (kind) { 0 -> C.Teal; 2 -> C.RedSoft; else -> C.TealSoft }
    val fg = when (kind) { 0 -> Color.White; 2 -> C.Red; else -> C.Teal }
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(if (enabled) bg else C.Line)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = if (enabled) fg else C.Mute, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = T.bodyB.copy(color = if (enabled) fg else C.Mute), maxLines = 1)
    }
}

@Composable
fun Section(text: String, modifier: Modifier = Modifier) = Text(text, style = T.h, modifier = modifier.padding(top = 18.dp, bottom = 8.dp))

@Composable
fun KV(k: String, v: String, vColor: Color = C.Ink, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(k, style = T.small, modifier = Modifier.weight(1f))
        Text(v, style = (if (bold) T.bodyB else T.body).copy(color = vColor))
    }
}

@Composable
fun StockBadge(shop: Int, store: Int, min: Int) {
    val low = shop + store <= min
    Column(horizontalAlignment = Alignment.End) {
        Text("${shop + store}", style = T.num.copy(fontSize = 20.sp, color = if (shop + store <= 0) C.Red else if (low) C.Amber else C.Ink))
        Text("D $shop · Dp $store", style = T.small.copy(fontSize = 11.sp))
    }
}

@Composable
fun ScanButton(onCode: (String) -> Unit) {
    val c = androidx.compose.ui.platform.LocalContext.current
    IconButton({ scan(c, onCode) }) { Icon(Icons.Rounded.QrCodeScanner, "Barkod okut", tint = C.Teal) }
}

fun scan(c: Context, onCode: (String) -> Unit) {
    GmsBarcodeScanning.getClient(c).startScan()
        .addOnSuccessListener { b -> b.rawValue?.trim()?.takeIf { it.isNotEmpty() }?.let(onCode) }
        .addOnFailureListener { Toast.makeText(c, "Tarayıcı açılamadı: ${it.message}", Toast.LENGTH_LONG).show() }
}

fun share(c: Context, f: File, mime: String) {
    val uri = FileProvider.getUriForFile(c, "com.dvlvnt.depo.files", f)
    val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    c.startActivity(Intent.createChooser(i, "Paylaş"))
}

fun openFile(c: Context, f: File, mime: String) {
    val uri = FileProvider.getUriForFile(c, "com.dvlvnt.depo.files", f)
    runCatching { c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
        .onFailure { share(c, f, mime) }
}

fun pickDate(c: Context, cur: String?, onPick: (String) -> Unit) {
    val cal = Calendar.getInstance()
    cur?.split('-')?.takeIf { it.size == 3 }?.let { cal.set(it[0].toInt(), it[1].toInt() - 1, it[2].toInt()) }
    DatePickerDialog(c, { _, y, m, d -> onPick("%04d-%02d-%02d".format(y, m + 1, d)) }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
}

@Composable
fun Empty(text: String) = Text(text, style = T.small, modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 8.dp))

@Composable
fun Confirm(title: String, text: String, yes: String, onYes: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose, containerColor = C.Card,
        title = { Text(title, style = T.h) }, text = { Text(text, style = T.body) },
        confirmButton = { TextButton({ onYes(); onClose() }) { Text(yes, style = T.bodyB.copy(color = C.Red)) } },
        dismissButton = { TextButton(onClose) { Text("Vazgeç", style = T.bodyB.copy(color = C.Mute)) } },
    )
}

/**
 * Açılan pencereler ayrı bir sistem penceresinde değil, uygulamanın kendi ekranında (App'in en üstünde) çizilir.
 * Böylece durum çubuğu, gezinme tuşları ve klavye boşlukları ana ekrandakiyle aynı ve doğru olur.
 */
object Portal {
    class Entry(val key: Any, val content: State<@Composable () -> Unit>)
    val items = mutableStateListOf<Entry>()
}

@Composable
fun PortalHost() {
    Portal.items.forEach { e ->
        key(e.key) {
            Box(
                Modifier.fillMaxSize().background(C.Bg)
                    .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) { e.content.value() }
        }
    }
}

/** Tam ekran, kaydırılabilir form */
@Composable
fun Sheet(title: String, onClose: () -> Unit, bottom: (@Composable RowScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onClose)
    val body = rememberUpdatedState<@Composable () -> Unit> {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose) { Icon(androidx.compose.material.icons.Icons.Rounded.Close, "Kapat", tint = C.Ink) }
                Text(title, style = T.h, modifier = Modifier.weight(1f))
            }
            Column(Modifier.weight(1f).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), content = content)
            if (bottom != null) Row(Modifier.fillMaxWidth().background(C.Card).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), content = bottom)
        }
    }
    val k = remember { Any() }
    DisposableEffect(k) {
        val e = Portal.Entry(k, body)
        Portal.items.add(e)
        onDispose { Portal.items.remove(e) }
    }
}

@Composable
fun SearchBox(q: String, onQ: (String) -> Unit, hint: String, onScan: ((String) -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(14.dp)).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(androidx.compose.material.icons.Icons.Rounded.Search, null, tint = C.Mute, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 13.dp)) {
            if (q.isEmpty()) Text(hint, style = T.body.copy(color = C.Mute), maxLines = 1)
            BasicTextField(q, onQ, Modifier.fillMaxWidth(), textStyle = T.body, singleLine = true, cursorBrush = SolidColor(C.Teal))
        }
        if (q.isNotEmpty()) IconButton({ onQ("") }) { Icon(androidx.compose.material.icons.Icons.Rounded.Close, "Temizle", tint = C.Mute) }
        else if (onScan != null) ScanButton(onScan)
    }
}

/** Türkçe büyük/küçük harf ve aksan duyarsız arama */
fun norm(s: String) = s.lowercase(com.dvlvnt.depo.data.TR).replace('ı', 'i').replace('ş', 's').replace('ğ', 'g').replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
fun matches(q: String, vararg f: String): Boolean {
    val words = norm(q).split(' ').filter { it.isNotBlank() }
    val hay = norm(f.joinToString(" "))
    return words.all { it in hay }
}

fun catIcon(cat: String): ImageVector = when (norm(cat)) {
    "buzdolabi" -> Icons.Rounded.Kitchen
    "camasir makinesi" -> Icons.Rounded.LocalLaundryService
    "bulasik makinesi" -> Icons.Rounded.Countertops
    "kurutma makinesi" -> Icons.Rounded.DryCleaning
    "firin" -> Icons.Rounded.Microwave
    "ocak" -> Icons.Rounded.LocalFireDepartment
    "davlumbaz" -> Icons.Rounded.Air
    "derin dondurucu" -> Icons.Rounded.AcUnit
    "klima" -> Icons.Rounded.Thermostat
    "televizyon" -> Icons.Rounded.Tv
    "supurge" -> Icons.Rounded.CleaningServices
    "kucuk ev aletleri" -> Icons.Rounded.Blender
    else -> Icons.Rounded.Inventory2
}

private val TINTS = listOf(0xFF0F4C5C, 0xFF7A4E2D, 0xFF3D5A80, 0xFF6B4C8A, 0xFF2E7D4F, 0xFF9C4A3B, 0xFF5B6770)

/** Ürün resmi: fotoğraf varsa o, yoksa kategoriye göre çizilmiş görsel */
@Composable
fun ProductImage(p: com.dvlvnt.depo.data.Product, size: Dp, corner: Dp = 12.dp, modifier: Modifier = Modifier) {
    val c = androidx.compose.ui.platform.LocalContext.current
    val bmp = remember(p.photo) { p.photo?.let { com.dvlvnt.depo.data.Photos.load(c, it) } }
    val shape = RoundedCornerShape(corner)
    val box = if (size > 0.dp) modifier.size(size) else modifier
    val iconSize = if (size > 0.dp) size * 0.5f else 84.dp
    if (bmp != null) androidx.compose.foundation.Image(
        bmp.asImageBitmap(), p.title, box.clip(shape),
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
    ) else {
        val tint = Color(TINTS[kotlin.math.abs(norm(p.cat).hashCode()) % TINTS.size])
        Box(
            box.clip(shape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(tint.copy(alpha = 0.16f), tint.copy(alpha = 0.32f)))),
            contentAlignment = Alignment.Center,
        ) { Icon(catIcon(p.cat), null, tint = tint, modifier = Modifier.size(iconSize)) }
    }
}
