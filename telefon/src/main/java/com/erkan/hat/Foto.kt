package com.erkan.hat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import android.content.ContentUris
import android.provider.ContactsContract
import java.util.Collections

/**
 * Rehberdeki kişi fotoğrafları: telefonun kendi rehberinden okunur (büyük olanı yeğlenir).
 * Bellekte en fazla 512 px'e küçültülmüş hali tutulur.
 */
object Foto {
    private const val EN_BUYUK = 512
    private var ctx: Context? = null
    private val bellek = object : LruCache<Long, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: Long, value: ImageBitmap) = value.width * value.height * 4
    }
    private val yok = Collections.synchronizedSet(HashSet<Long>())
    private val _surum = MutableStateFlow(0)
    /** Rehber değişince artar; avatarlar buna göre yeniden yüklenir. */
    val surum: StateFlow<Int> = _surum

    fun baslat(c: Context) { ctx = c.applicationContext }

    fun unut() { bellek.evictAll(); yok.clear(); _surum.value++ }

    /** Bellekteyse hemen döner; ana iş parçacığında çağrılabilir. */
    fun bellekte(id: Long): ImageBitmap? = bellek.get(id)

    /** Rehberden okur. Arka planda çağır. */
    fun yukle(id: Long): ImageBitmap? {
        bellek.get(id)?.let { return it }
        if (id in yok) return null
        val c = ctx ?: return null
        val veri = runCatching {
            val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)
            ContactsContract.Contacts.openContactPhotoInputStream(c.contentResolver, uri, true)?.use { it.readBytes() }
        }.getOrNull()
        val b = veri?.let { coz(it) }
        if (b == null) { yok += id; return null }
        bellek.put(id, b)
        return b
    }

    private fun coz(v: ByteArray): ImageBitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(v, 0, v.size, o)
        var oran = 1
        while (o.outWidth / (oran * 2) >= EN_BUYUK && o.outHeight / (oran * 2) >= EN_BUYUK) oran *= 2
        val bmp = BitmapFactory.decodeByteArray(v, 0, v.size, BitmapFactory.Options().apply {
            inSampleSize = oran; inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: return null
        bmp.prepareToDraw()
        bmp.asImageBitmap()
    }.getOrNull()
}
