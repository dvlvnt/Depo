package com.dvlvnt.depo.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Ürün fotoğrafları: telefonda küçültülüp saklanır (en fazla 900 px). */
object Photos {
    private val cache = ConcurrentHashMap<String, Bitmap>()
    private fun dir(c: Context) = File(c.filesDir, "photos").apply { mkdirs() }
    fun file(c: Context, name: String) = File(dir(c), name)

    fun load(c: Context, name: String): Bitmap? = cache[name] ?: runCatching {
        val o = BitmapFactory.Options().apply { inSampleSize = 1 }
        BitmapFactory.decodeFile(file(c, name).path, o)
    }.getOrNull()?.also { cache[name] = it }

    /** Fotoğrafı okur, döndürür, küçültür ve kaydeder. Dosya adını verir. */
    fun save(c: Context, src: Uri, pid: String): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(src)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 900) sample *= 2
        var bmp = c.contentResolver.openInputStream(src)!!.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }!!
        val rot = runCatching {
            c.contentResolver.openInputStream(src)!!.use { ExifInterface(it).rotationDegrees }
        }.getOrDefault(0)
        if (rot != 0) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rot.toFloat()) }, true)
        val scale = 900f / maxOf(bmp.width, bmp.height)
        if (scale < 1f) bmp = Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
        // logo saydam olabilir: PNG olarak sakla
        val png = pid == "logo"
        val name = "$pid-${System.currentTimeMillis()}." + if (png) "png" else "jpg"
        file(c, name).outputStream().use { bmp.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, if (png) 100 else 85, it) }
        cache[name] = bmp
        name
    }.getOrNull()

    fun delete(c: Context, name: String?) { if (name != null) { cache.remove(name); file(c, name).delete() } }
}
