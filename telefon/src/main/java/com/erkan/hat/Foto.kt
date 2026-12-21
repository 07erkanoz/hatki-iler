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
 * Avatar ve tam ekran portre için ayrı boyutlar aynı bellek bütçesini paylaşır.
 */
object Foto {
    private data class Anahtar(val id: Long, val portre: Boolean)
    private var ctx: Context? = null
    private val bellek = object : LruCache<Anahtar, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: Anahtar, value: ImageBitmap) = value.width * value.height * 4
    }
    private val yok = Collections.synchronizedSet(HashSet<Anahtar>())
    private val _surum = MutableStateFlow(0)
    /** Rehber değişince artar; avatarlar buna göre yeniden yüklenir. */
    val surum: StateFlow<Int> = _surum

    fun baslat(c: Context) { ctx = c.applicationContext }

    fun unut() { bellek.evictAll(); yok.clear(); _surum.value++ }

    /** Bellekteyse hemen döner; ana iş parçacığında çağrılabilir. */
    fun bellekte(id: Long, portre: Boolean = false): ImageBitmap? = bellek.get(Anahtar(id, portre))

    /** Rehberden okur. Arka planda çağır. */
    fun yukle(id: Long, portre: Boolean = false): ImageBitmap? {
        val anahtar = Anahtar(id, portre)
        bellek.get(anahtar)?.let { return it }
        if (anahtar in yok) return null
        val c = ctx ?: return null
        val veri = runCatching {
            val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)
            ContactsContract.Contacts.openContactPhotoInputStream(c.contentResolver, uri, true)?.use { it.readBytes() }
        }.getOrNull()
        val b = veri?.let { coz(it, if (portre) 1280 else 512) }
        if (b == null) { yok += anahtar; return null }
        bellek.put(anahtar, b)
        return b
    }

    /** Rehberdeki en büyük fotoğrafın kendisi (indirme ve paylaşma için, küçültülmeden). Arka planda çağır. */
    fun tamVeri(id: Long): ByteArray? {
        val c = ctx ?: return null
        return runCatching {
            val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)
            ContactsContract.Contacts.openContactPhotoInputStream(c.contentResolver, uri, true)?.use { it.readBytes() }
        }.getOrNull()
    }

    private fun coz(v: ByteArray, sinir: Int): ImageBitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(v, 0, v.size, o)
        var oran = 1
        while (maxOf(o.outWidth, o.outHeight) / (oran * 2) >= sinir) oran *= 2
        val bmp = BitmapFactory.decodeByteArray(v, 0, v.size, BitmapFactory.Options().apply {
            inSampleSize = oran; inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: return null
        val uzun = maxOf(bmp.width, bmp.height)
        val sonuc = if (uzun > sinir) Bitmap.createScaledBitmap(bmp,
            (bmp.width * sinir / uzun).coerceAtLeast(1), (bmp.height * sinir / uzun).coerceAtLeast(1), true) else bmp
        if (sonuc !== bmp) bmp.recycle()
        sonuc.prepareToDraw()
        sonuc.asImageBitmap()
    }.getOrNull()

    /**
     * Resmi kişinin rehber fotoğrafı yapar (telefonun rehberine yazar; Google hesabıyla eşitlenir).
     * Kişi rehberde yoksa ya da yazma izni yoksa false döner. Arka planda çağır.
     */
    fun rehbereYaz(c: Context, numara: String, dosya: java.io.File): Boolean = runCatching {
        val cr = c.contentResolver
        val arama = android.net.Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, android.net.Uri.encode(numara))
        val kisiId = cr.query(arama, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
            ?.use { if (it.moveToFirst()) it.getLong(0) else null } ?: return false
        val hamId = cr.query(ContactsContract.RawContacts.CONTENT_URI, arrayOf(ContactsContract.RawContacts._ID),
            "${ContactsContract.RawContacts.CONTACT_ID}=?", arrayOf(kisiId.toString()), null)
            ?.use { if (it.moveToFirst()) it.getLong(0) else null } ?: return false
        val hedef = android.net.Uri.withAppendedPath(ContentUris.withAppendedId(ContactsContract.RawContacts.CONTENT_URI, hamId),
            ContactsContract.RawContacts.DisplayPhoto.CONTENT_DIRECTORY)
        cr.openAssetFileDescriptor(hedef, "rw")?.use { fd ->
            fd.createOutputStream().use { o -> dosya.inputStream().use { it.copyTo(o) } }
        } ?: return false
        unut()
        true
    }.getOrDefault(false)
}
