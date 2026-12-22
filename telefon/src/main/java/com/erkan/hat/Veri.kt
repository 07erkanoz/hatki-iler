package com.erkan.hat

import android.content.Context
import java.io.File

enum class AramaHali { BOSTA, CALIYOR, ARANIYOR, GORUSMEDE }

data class Arama(
    val hal: AramaHali, val numara: String = "", val kimlik: String? = null, val baglanma: Long = 0,
    val aktif: Boolean = false, val hd: Boolean = false, val wifi: Boolean = false,
    val hat: String = "", val konferans: Boolean = false,
    /** Aramanın Telecom hesap kimliği (çift SIM'de hangi hat); [Hatlar.bul] ile hat adı ve rengi bulunur. */
    val hatKimligi: String = "",
    /** Operatörün numara doğrulaması (Connection.VERIFICATION_STATUS_*): 0 yok, 1 doğrulandı, 2 doğrulanamadı. */
    val dogrulama: Int = 0,
)

/** Android, giden aramada hat seçimi bekliyor ("her seferinde sor"): seçilecek hatlar. */
data class HatSecimi(val kimlik: String, val numara: String, val secenekler: List<SimHat>)

/** [ayrilabilir]: ayrı görüşmeye alınabilir; [cikarilabilir]: operatör konferanstan tek başına çıkarmaya izin veriyor. */
data class KonferansKatilimcisi(val kimlik: String, val numara: String, val ayrilabilir: Boolean = false,
    val cikarilabilir: Boolean = true)

data class CagriSonu(val numara: String, val sureSn: Long = 0, val nedenKodu: Int = 0,
    /** Başarısız giden aramada otomatik tekrar: kaçıncı deneme (1…), 0 ise yok. */
    val tekrarDenemesi: Int = 0, val tekrarSiniri: Int = 0,
    /** Aramanın yapıldığı hat (Telecom hesap kimliği); tekrar arama aynı hattan yapılır. */
    val hatKimligi: String = "",
    /** Kira Takip aramasıysa kiracı, görüşme notu ve meta (yalnız bellekte). */
    val kira: KiraSonu? = null,
    /** Folio müvekkiliyse kart, görüşme notu ve meta (yalnız bellekte). */
    val folio: FolioSonu? = null)

/**
 * Görüşmedeki ek durum: [beklemede] asıl arama bekletiliyor; [diger] ikinci aramanın numarası (bekleyen ya da süren);
 * [birlesebilir] iki arama konferansa alınabilir; [bekletilebilir] şebeke bekletmeyi destekliyor.
 */
data class Ek(
    val beklemede: Boolean = false,
    val diger: String? = null,
    val digerKimlik: String? = null,
    /** Öteki aramanın bağlanma zamanı (süre için) ve beklemede olup olmadığı. */
    val digerBaglanma: Long = 0,
    val digerBeklemede: Boolean = false,
    val birlesebilir: Boolean = false,
    val bekletilebilir: Boolean = false,
    /** Telecom şu an yeni arama eklenmesine izin veriyor (InCallService.canAddCall). */
    val eklenebilir: Boolean = true,
    val katilimcilar: List<KonferansKatilimcisi> = emptyList(),
)

/** Rehberdeki bir numara. [kisiId] rehberdeki kişi numarası, [foto] kişinin fotoğrafı var mı. */
/** [yildiz] rehberde yıldızlı (favori). */
data class Kisi(val ad: String, val numara: String, val kisiId: Long = 0, val foto: Boolean = false, val yildiz: Boolean = false,
    /** Numaranın rehberdeki türü (ContactsContract Phone.TYPE: cep, iş, ev…); 0 bilinmiyor. */
    val tur: Int = 0)

/** [ENGELLI]: engelli listesindeki numara aradı; sistem çaldırmadan reddetti. */
enum class KayitTuru { GELEN, GIDEN, CEVAPSIZ, REDDEDILEN, ENGELLI }

/** Arama geçmişinden bir satır. [zaman] milisaniye, [sure] saniye. */
data class Kayit(val numara: String, val ad: String, val tur: KayitTuru, val zaman: Long, val sure: Int, val kimlik: Long? = null,
    /** Hangi hattan (Telecom hesap kimliği); çift SIM rozeti ve filtresi için. */
    val hat: String? = null,
    /** Aramayı engelleyen spam uygulamasının adı (Samsung Telefon, Truecaller…); Android geçmişe yazar. */
    val engelleyen: String? = null)

internal fun arananNumarayiHazirla(numara: String): String =
    numara.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }

/**
 * Her numarayla en son konuşma/arama zamanı (giden ya da cevaplanan gelen). Bundan önceki cevapsızlar "dönüldü"
 * sayılır ve listede kırmızı kalmaz.
 */
internal fun sonTemaslar(gecmis: List<Kayit>): Map<String, Long> {
    val son = HashMap<String, Long>()
    for (k in gecmis) {
        if (k.tur != KayitTuru.GIDEN && k.tur != KayitTuru.GELEN) continue
        val a = numaraAnahtari(k.numara)
        if (a.isBlank()) continue
        if (k.zaman > (son[a] ?: Long.MIN_VALUE)) son[a] = k.zaman
    }
    return son
}

/** Cevapsız arama ve ardından o numarayla hiç konuşulmadı / geri aranmadı. */
internal fun donulmemisCevapsiz(k: Kayit, sonTemaslar: Map<String, Long>): Boolean =
    k.tur == KayitTuru.CEVAPSIZ && k.zaman > (sonTemaslar[numaraAnahtari(k.numara)] ?: Long.MIN_VALUE)

/** Karşılaştırma için numaranın son 10 rakamı (+90, 0 öneki fark etmez). */
fun numaraAnahtari(n: String): String = n.filter { it.isDigit() }.takeLast(10)

/** Ayarlar ve son okunan rehber/geçmiş; uygulama açılınca beklemeden görünsün diye diskte tutulur. */
object Tercih {
    private lateinit var ctx: Context
    private val sp by lazy { ctx.getSharedPreferences("hat", Context.MODE_PRIVATE) }

    fun baslat(c: Context) { ctx = c.applicationContext }

    var favoriler: List<String>
        get() = (sp.getString("favoriler", "") ?: "").split('\n').filter { it.isNotBlank() }
        set(v) = sp.edit().putString("favoriler", v.joinToString("\n")).apply()

    /** Favorilerin kullanıcının dizdiği sırası (numaralar). */
    var favoriSira: List<String>
        get() = (sp.getString("favori_sira", "") ?: "").split('\n').filter { it.isNotBlank() }
        set(v) = sp.edit().putString("favori_sira", v.joinToString("\n")).apply()

    fun favoriMi(numara: String) = favoriler.any { numaraAnahtari(it) == numaraAnahtari(numara) }

    fun favoriDegistir(numara: String) {
        val k = numaraAnahtari(numara)
        favoriler = if (favoriMi(numara)) favoriler.filter { numaraAnahtari(it) != k } else favoriler + numara
    }

    fun sayi(ad: String, varsayilan: Int) = sp.getInt(ad, varsayilan)
    fun metin(ad: String): String = sp.getString(ad, "") ?: ""
    fun metinYaz(ad: String, v: String) = sp.edit().putString(ad, v).apply()
    fun sayiYaz(ad: String, v: Int) = sp.edit().putInt(ad, v).apply()

    private fun dosya(ad: String) = File(ctx.filesDir, ad)

    fun rehberYaz(l: List<Kisi>) = dosya("rehber.tsv").writeText(l.joinToString("\n") { "${it.ad}\t${it.numara}\t${it.kisiId}\t${if (it.foto) 1 else 0}\t${if (it.yildiz) 1 else 0}\t${it.tur}" })

    fun rehberOku(): List<Kisi> = runCatching {
        dosya("rehber.tsv").readLines().mapNotNull { s ->
            val p = s.split('\t')
            if (p.size < 2) null else Kisi(p[0], p[1], p.getOrNull(2)?.toLongOrNull() ?: 0, p.getOrNull(3) == "1", p.getOrNull(4) == "1",
                p.getOrNull(5)?.toIntOrNull() ?: 0)
        }
    }.getOrDefault(emptyList())

    fun gecmisYaz(l: List<Kayit>) = dosya("gecmis.tsv").writeText(
        l.joinToString("\n") { "${it.numara}\t${it.ad}\t${it.tur.name}\t${it.zaman}\t${it.sure}\t${it.kimlik ?: ""}\t${it.hat ?: ""}\t${it.engelleyen ?: ""}" })

    fun gecmisOku(): List<Kayit> = runCatching {
        dosya("gecmis.tsv").readLines().mapNotNull { s ->
            val p = s.split('\t')
            if (p.size !in 5..8) null else Kayit(p[0], p[1], KayitTuru.valueOf(p[2]),
                p[3].toLong(), p[4].toInt(), p.getOrNull(5)?.toLongOrNull(), p.getOrNull(6)?.ifBlank { null },
                p.getOrNull(7)?.ifBlank { null })
        }
    }.getOrDefault(emptyList())
}

/**
 * Aramada karşılaştırma için sadeleştirilmiş metin: büyük/küçük harf ve Türkçe harf farkı yok ("ışık", "IŞIK", "isik"
 * aynı), cihazın diline bağlı değil. Aksanlar ve görünmez karakterler atılır, süslü harfler (𝐀) düz harfe iner.
 * Harf harf çalışır: binlerce adda her tuşta düzenli ifade ya da dil dönüşümü kullanılmaz.
 */
fun sade(s: String): String {
    val t = if (s.any { it > '\u017F' }) java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKD) else s
    val b = StringBuilder(t.length)
    for (c in t) when (c) {
        in 'A'..'Z' -> b.append(c + 32)
        in '\u0000'..'\u007F' -> b.append(c)
        'ı', 'İ' -> b.append('i')
        'ş', 'Ş' -> b.append('s')
        'ç', 'Ç' -> b.append('c')
        'ğ', 'Ğ' -> b.append('g')
        'ö', 'Ö', 'ø', 'Ø' -> b.append('o')
        'ü', 'Ü' -> b.append('u')
        'ß' -> b.append("ss")
        'æ', 'Æ' -> b.append("ae")
        'ł', 'Ł' -> b.append('l')
        'đ', 'Đ' -> b.append('d')
        else -> when {
            Character.getType(c).let { it == Character.NON_SPACING_MARK.toInt() || it == Character.FORMAT.toInt() } -> Unit
            c.isWhitespace() -> b.append(' ')
            else -> for (d in java.text.Normalizer.normalize(c.toString(), java.text.Normalizer.Form.NFD))
                if (Character.getType(d) != Character.NON_SPACING_MARK.toInt()) b.append(d.lowercaseChar())
        }
    }
    return b.toString()
}

/** İki numara aynı kişi mi: rakamlıysa son 10 hane, rakamsızsa (ör. "TEKNOSA" gibi gönderen adı) birebir ad. */
fun ayniNumara(a: String, b: String): Boolean {
    val ka = numaraAnahtari(a)
    val kb = numaraAnahtari(b)
    if (ka.isEmpty() && kb.isEmpty()) return a.trim().equals(b.trim(), ignoreCase = true)
    if (ka != kb) return false
    // Son 10 hane aynı ama ülke kodları açıkça farklıysa (ör. +44… ile 0…) aynı kişi değil.
    val ua = UlkeKodu.karsilastirmaKodu(a)
    val ub = UlkeKodu.karsilastirmaKodu(b)
    return ua == null || ub == null || ua == ub
}
