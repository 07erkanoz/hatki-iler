package com.erkan.hat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import com.erkan.hat.ui.GelenArka
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

/** Arama afişinin arka planı: rehberdeki fotoğraf, galeriden seçilen resim ya da hazır renk paleti. */
enum class AfisTuru { FOTO, RESIM, RENK }

/**
 * Kişiye özel gelen arama görünümü. [tema] null ise Ayarlar'daki gelen arama teması oynar.
 * Afişi olmayan kişiler eskisi gibi Ayarlar'daki temayla açılır.
 */
data class Afis(val tur: AfisTuru, val palet: Int = 0, val tema: GelenArka? = null)

/** Hazır renk paletleri: radyal ışık merkezinden kenara (sıcak sahil, gece mavisi, orman, lavanta). */
val AfisPaletleri: List<IntArray> = listOf(
    intArrayOf(0xFFFFD29A.toInt(), 0xFFF08A5D.toInt(), 0xFF7A3550.toInt(), 0xFF1B0F1E.toInt()),
    intArrayOf(0xFF7AA8FF.toInt(), 0xFF3B4FB8.toInt(), 0xFF12163A.toInt(), 0xFF05060F.toInt()),
    intArrayOf(0xFFB6F0A8.toInt(), 0xFF3F9A6A.toInt(), 0xFF0F3A2C.toInt(), 0xFF04110C.toInt()),
    intArrayOf(0xFFF1C6FF.toInt(), 0xFFA073E0.toInt(), 0xFF3A2468.toInt(), 0xFF0C0818.toInt()),
)

object Afisler {
    private lateinit var ctx: Context
    private val sp by lazy { ctx.getSharedPreferences("afisler", Context.MODE_PRIVATE) }
    private val _surum = MutableStateFlow(0)
    /** Her değişiklikte artar; önizlemeler ve resimler yeniden yüklenir. */
    val surum: StateFlow<Int> = _surum

    fun baslat(c: Context) { ctx = c.applicationContext }

    private fun anahtar(numara: String) = numaraAnahtari(numara)

    fun oku(numara: String): Afis? {
        if (!::ctx.isInitialized) return null
        val k = anahtar(numara).ifBlank { return null }
        val p = sp.getString(k, null)?.split('|') ?: return null
        val tur = AfisTuru.entries.firstOrNull { it.name == p.getOrNull(0) } ?: return null
        return Afis(tur, p.getOrNull(1)?.toIntOrNull()?.coerceIn(0, AfisPaletleri.lastIndex) ?: 0,
            GelenArka.entries.firstOrNull { it.name == p.getOrNull(2) })
    }

    fun yaz(numara: String, afis: Afis?) {
        val k = anahtar(numara).ifBlank { return }
        sp.edit().apply {
            if (afis == null) { remove(k); resimDosyasi(numara).delete() }
            else putString(k, listOf(afis.tur.name, afis.palet.toString(), afis.tema?.name.orEmpty()).joinToString("|"))
        }.apply()
        _surum.value++
    }

    fun resimDosyasi(numara: String) = File(File(ctx.filesDir, "afis").apply { mkdirs() }, anahtar(numara) + ".jpg")

    /** Galeriden seçilen resmi en uzun kenarı 1600 px olacak şekilde küçültüp uygulamanın kendi alanına kopyalar. */
    suspend fun resimKaydet(numara: String, kaynak: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, kaynak)) { d, bilgi, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val en = bilgi.size.width; val boy = bilgi.size.height; val uzun = maxOf(en, boy)
                if (uzun > 1600) d.setTargetSize((en * 1600f / uzun).toInt(), (boy * 1600f / uzun).toInt())
            }
            resimDosyasi(numara).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            true
        }.getOrDefault(false)
    }

    /** Afişin gelen arama ekranında tam ekran gösterilecek görseli (rehber fotoğrafı ayrıca yüklenir). */
    suspend fun gorsel(numara: String, afis: Afis): Bitmap? = withContext(Dispatchers.IO) {
        when (afis.tur) {
            AfisTuru.FOTO -> null
            AfisTuru.RESIM -> runCatching {
                resimDosyasi(numara).takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) }
            }.getOrNull()
            AfisTuru.RENK -> paletGorseli(afis.palet)
        }
    }

    /** Renk paletinden dikey ekran oranında yumuşak bir ışık görseli üretir. */
    fun paletGorseli(palet: Int, en: Int = 540, boy: Int = 1170): Bitmap {
        val p = AfisPaletleri[palet.coerceIn(0, AfisPaletleri.lastIndex)]
        val bmp = Bitmap.createBitmap(en, boy, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(p[3])
        val boya = Paint(Paint.ANTI_ALIAS_FLAG)
        boya.shader = RadialGradient(en * 0.5f, boy * 0.30f, boy * 0.62f, p, floatArrayOf(0f, 0.35f, 0.7f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, en.toFloat(), boy.toFloat(), boya)
        boya.shader = LinearGradient(0f, 0f, 0f, boy.toFloat(), 0x00000000, 0x66000000, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, en.toFloat(), boy.toFloat(), boya)
        return bmp
    }
}
