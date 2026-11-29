package com.erkan.hat

import android.content.Context
import java.io.File

enum class Baglanti { AYAR_YOK, KAPALI, BAGLANIYOR, BAGLI, ANAHTAR_YANLIS }

enum class AramaHali { BOSTA, CALIYOR, ARANIYOR, GORUSMEDE }

data class Arama(val hal: AramaHali, val numara: String = "")

/** Rehberdeki bir numara. [kisiId] Samsung rehberindeki kişi numarası, [foto] kişinin fotoğrafı var mı. */
data class Kisi(val ad: String, val numara: String, val kisiId: Long = 0, val foto: Boolean = false)

enum class KayitTuru { GELEN, GIDEN, CEVAPSIZ, REDDEDILEN }

/** Samsung'un arama geçmişinden bir satır. [zaman] milisaniye, [sure] saniye. */
data class Kayit(val numara: String, val ad: String, val tur: KayitTuru, val zaman: Long, val sure: Int)

/** Karşılaştırma için numaranın son 10 rakamı (+90, 0 öneki fark etmez). */
fun numaraAnahtari(n: String): String = n.filter { it.isDigit() }.takeLast(10)

/** Ayarlar ve son gelen rehber/geçmiş; uygulama açılınca ağ beklemeden görünsün diye diskte tutulur. */
object Tercih {
    private lateinit var ctx: Context
    private val sp by lazy { ctx.getSharedPreferences("hat", Context.MODE_PRIVATE) }

    fun baslat(c: Context) { ctx = c.applicationContext }

    var adres: String
        get() = sp.getString("adres", "") ?: ""
        set(v) = sp.edit().putString("adres", v.trim()).apply()

    var anahtar: String
        get() = sp.getString("anahtar", "") ?: ""
        set(v) = sp.edit().putString("anahtar", v.trim().lowercase()).apply()

    var agAdi: String
        get() = sp.getString("ag_adi", "") ?: ""
        set(v) = sp.edit().putString("ag_adi", v).apply()

    var agParolasi: String
        get() = sp.getString("ag_parola", "") ?: ""
        set(v) = sp.edit().putString("ag_parola", v).apply()

    var agTuru: String
        get() = sp.getString("ag_turu", "wpa2") ?: "wpa2"
        set(v) = sp.edit().putString("ag_turu", v).apply()

    var agOnerildi: Boolean
        get() = sp.getBoolean("ag_onerildi", false)
        set(v) = sp.edit().putBoolean("ag_onerildi", v).apply()

    var favoriler: List<String>
        get() = (sp.getString("favoriler", "") ?: "").split('\n').filter { it.isNotBlank() }
        set(v) = sp.edit().putString("favoriler", v.joinToString("\n")).apply()

    fun favoriMi(numara: String) = favoriler.any { numaraAnahtari(it) == numaraAnahtari(numara) }

    fun favoriDegistir(numara: String) {
        val k = numaraAnahtari(numara)
        favoriler = if (favoriMi(numara)) favoriler.filter { numaraAnahtari(it) != k } else favoriler + numara
    }

    private fun dosya(ad: String) = File(ctx.filesDir, ad)

    fun rehberYaz(l: List<Kisi>) = dosya("rehber.tsv").writeText(l.joinToString("\n") { "${it.ad}\t${it.numara}\t${it.kisiId}\t${if (it.foto) 1 else 0}" })

    fun rehberOku(): List<Kisi> = runCatching {
        dosya("rehber.tsv").readLines().mapNotNull { s ->
            val p = s.split('\t')
            if (p.size < 2) null else Kisi(p[0], p[1], p.getOrNull(2)?.toLongOrNull() ?: 0, p.getOrNull(3) == "1")
        }
    }.getOrDefault(emptyList())

    fun gecmisYaz(l: List<Kayit>) = dosya("gecmis.tsv").writeText(
        l.joinToString("\n") { "${it.numara}\t${it.ad}\t${it.tur.name}\t${it.zaman}\t${it.sure}" })

    fun gecmisOku(): List<Kayit> = runCatching {
        dosya("gecmis.tsv").readLines().mapNotNull { s ->
            val p = s.split('\t')
            if (p.size != 5) null else Kayit(p[0], p[1], KayitTuru.valueOf(p[2]), p[3].toLong(), p[4].toInt())
        }
    }.getOrDefault(emptyList())
}
