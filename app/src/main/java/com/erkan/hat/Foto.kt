package com.erkan.hat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.Collections

/**
 * Samsung rehberindeki kişi fotoğrafları. İlk gösterildiğinde Samsung'dan bir kez istenir (büyük olanı 720 px),
 * diske yazılır ve sonra hep oradan okunur. Bellekte en fazla 512 px'e küçültülmüş hali tutulur.
 */
object Foto {
    private const val EN_BUYUK = 512
    private lateinit var dizin: File
    private val bellek = object : LruCache<Long, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: Long, value: ImageBitmap) = value.width * value.height * 4
    }
    private val istenen = Collections.synchronizedSet(HashSet<Long>())
    private val _surum = MutableStateFlow(0)
    /** Yeni bir fotoğraf diske yazıldıkça artar; avatarlar buna göre yeniden yüklenir. */
    val surum: StateFlow<Int> = _surum

    fun baslat(c: Context) { dizin = File(c.filesDir, "foto").apply { mkdirs() } }

    private fun dosya(id: Long) = File(dizin, "$id.jpg")
    private fun yok(id: Long) = File(dizin, "$id.yok")

    /** Bellekteyse hemen döner; ana iş parçacığında çağrılabilir. */
    fun bellekte(id: Long): ImageBitmap? = bellek.get(id)

    /** Diskten okur ya da Samsung'dan ister. Arka planda çağır. */
    fun yukle(id: Long): ImageBitmap? {
        bellek.get(id)?.let { return it }
        val f = dosya(id)
        if (f.isFile) {
            val b = coz(f) ?: return null
            bellek.put(id, b)
            return b
        }
        if (!yok(id).exists() && istenen.add(id)) Kopru.fotoIste(id)
        return null
    }

    /** Samsung'dan gelen fotoğraf (ya da yokluğu). */
    fun geldi(id: Long, veri: ByteArray?) {
        istenen.remove(id)
        runCatching {
            if (veri == null || veri.size < 100) yok(id).writeText("")
            else dosya(id).writeBytes(veri)
        }
        _surum.value++
    }

    /** Bağlantı koparsa yanıtsız kalan istekler yeniden sorulabilsin. */
    fun istekleriUnut() = istenen.clear()

    private fun coz(f: File): ImageBitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var oran = 1
        while (o.outWidth / (oran * 2) >= EN_BUYUK && o.outHeight / (oran * 2) >= EN_BUYUK) oran *= 2
        val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply {
            inSampleSize = oran; inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: return null
        bmp.prepareToDraw()
        bmp.asImageBitmap()
    }.getOrNull()
}
