package com.erkan.hat

import android.content.ContentValues
import android.content.Context
import android.net.Uri

/** Folio'da numarası olmayan müvekkil (UYAP telefon vermez). [mid] kartı yoksa "ad:" + katlanmış ad. */
data class Eslesmemis(val mid: String, val ad: String, val kurum: Boolean = false, val dosya: Int = 0, val acik: Int = 0,
                      val durusmaMs: Long = 0)

/** Folio'da numarası olan müvekkil, numara başına. [bekliyor]: Folio henüz kartına yazmadı (Folio açılınca yazar). */
data class Eslesmis(val mid: String, val ad: String, val numara: String, val bekliyor: Boolean = false)

/** Rehberde bir kişi: aynı kişinin numaraları bir arada. */
data class RehberKisisi(val kisiId: Long, val ad: String, val numaralar: List<Kisi>)

enum class OneriGucu { GUCLU, YALNIZ_AD }

/** Bir müvekkil için rehberden öneri. [puan] sıralama içindir; [arama] kişinin arama geçmişindeki kaydı. */
data class Oneri(val kisi: RehberKisisi, val guc: OneriGucu, val puan: Int, val arama: Int = 0)

/**
 * Folio müvekkillerini rehberle eşleştirme (docs/FOLIO-ENTEGRASYONU.md, mockup 79). Hat rehberdeki adlardan öneri çıkarır,
 * kullanıcı onaylar; onaylanan numara Folio'ya gider ve hemen o müvekkilin numarası sayılır. Hiçbir şey kendiliğinden
 * eşleşmez. Reddedilen öneriler ve "yok say" denen müvekkiller yalnız bu telefonda tutulur (katlanmış ada göre: müvekkilin
 * kartı oluşunca kimliği değişse de geçerli kalır).
 */
object FolioEslestirme {
    private const val TERCIH = "folio_eslestirme"

    /** Folio'nun katlaması gibi: Türkçe harfler ASCII'ye, küçük harf, tek boşluk. */
    fun katla(s: String): String {
        // Düzenli ifade yok: binlerce adda her çağrıda derlenen Regex telefonun yerel belleğini tüketiyordu
        // (RegexPattern::matcher U_MEMORY_ALLOCATION_ERROR, 16.12.2026).
        val b = StringBuilder(s.length)
        var bosluk = false
        for (h in s) {
            if (h == '\u0307') continue
            val c = when (h) { 'İ' -> 'i'; 'I' -> 'ı'; else -> h.lowercaseChar() }
            val d = when (c) { 'ç' -> 'c'; 'ğ' -> 'g'; 'ı' -> 'i'; 'ö' -> 'o'; 'ş' -> 's'; 'ü' -> 'u'; 'â' -> 'a'; 'î' -> 'i'; 'û' -> 'u'; else -> c }
            if (d.isWhitespace()) { bosluk = b.isNotEmpty(); continue }
            if (bosluk) { b.append(' '); bosluk = false }
            b.append(d)
        }
        return b.toString()
    }

    /** Katlanmış addaki harf/rakam öbekleri (en az iki karakter). */
    fun sozcukler(ad: String): List<String> {
        val k = katla(ad)
        val l = ArrayList<String>(4)
        var bas = -1
        for (i in 0..k.length) {
            val harf = i < k.length && (k[i] in 'a'..'z' || k[i] in '0'..'9')
            if (harf && bas < 0) bas = i
            else if (!harf && bas >= 0) { if (i - bas >= 2) l += k.substring(bas, i); bas = -1 }
        }
        return l
    }

    /** Rehberde soyad yerine yazılan, kişiyi değil işi/yakınlığı söyleyen sözcükler. */
    private val ETIKETLER = setOf(
        "usta", "abi", "abla", "hoca", "hocam", "av", "avukat", "bey", "hanim", "amca", "teyze", "dayi", "eniste", "yenge",
        "kardes", "dr", "doktor", "muhendis", "mudur", "sef", "is", "isyeri", "ofis", "buro", "yeni", "eski", "cep", "ev",
        "musteri", "muvekkil", "kiraci", "komsu", "emlak", "emlakci", "tamirci", "nakliye", "esnaf", "tersane", "santiye",
        "insaat", "market", "oto", "kuafor", "berber", "sigorta", "banka", "noter", "mahkeme", "adliye", "icra",
    )

    /** Kurum adında ayırt etmeyen sözcükler. */
    private val KURUM_GENEL = setOf(
        "as", "a", "s", "ltd", "sti", "san", "tic", "ve", "ticaret", "sanayi", "limited", "sirketi", "anonim", "insaat",
        "turizm", "gida", "pazarlama", "ithalat", "ihracat", "taahhut", "nakliyat", "ins", "paz", "ith", "ihr",
    )

    /** Sabit etiketler ve rehberde en az üç kişinin ad dışındaki yerinde geçen sözcükler ("Tersane", "Usta"). */
    fun etiketler(kisiler: List<RehberKisisi>): Set<String> {
        val sayac = HashMap<String, Int>()
        for (k in kisiler) for (s in sozcukler(k.ad).drop(1).toSet()) sayac[s] = (sayac[s] ?: 0) + 1
        return ETIKETLER + sayac.filterValues { it >= 3 }.keys
    }

    /**
     * Müvekkilin adı ile rehberdeki ad ne kadar tutuyor; tutmuyorsa null.
     * 100: rehberdeki ad müvekkilin bütün adını içeriyor ("Ayla Taş Tersane" ⊇ "AYLA TAŞ") ya da ad ve soyad tutuyor.
     * 50: yalnız ad tutuyor, rehberde başka soyad yok ("Recep Tersane", "Recep"). 20: yalnız ad, rehberde başka soyad var.
     */
    fun puan(muvekkil: String, kurum: Boolean, rehberAdi: String, etiket: Set<String>): Int? =
        puan(sozcukler(muvekkil), kurum, sozcukler(rehberAdi), etiket)

    /** [puan], sözcükleri önceden ayrılmış adlarla (bütün rehber taranırken her kişi bir kez ayrılır). */
    fun puan(m: List<String>, kurum: Boolean, k: List<String>, etiket: Set<String>): Int? {
        if (m.isEmpty() || k.isEmpty()) return null
        if (kurum) {
            val ayirt = m.filter { it !in KURUM_GENEL }.take(2)
            return if (ayirt.isNotEmpty() && k.containsAll(ayirt)) 100 else null
        }
        val kume = k.toSet()
        if (m.size >= 2 && kume.containsAll(m)) return 100
        if (m.size >= 2 && m.first() in kume && m.last() in kume) return 100
        if (m.size == 1) return if (k.size == 1 && k[0] == m[0]) 100 else null
        if (k.first() != m.first()) return null
        val baskaSoyad = k.drop(1).any { it !in etiket && it !in m }
        return if (baskaSoyad) 20 else 50
    }

    /**
     * Müvekkil için en iyi üç öneri: güçlüler önce, sonra soyadı çatışmayanlar, sonra en çok arananlar. Yalnız adı tutan
     * çok kişi varsa (her Mehmet) yalnız aranmış ya da soyadı çatışmayanlar kalır.
     */
    fun oneriler(m: Eslesmemis, kisiler: List<RehberKisisi>, etiket: Set<String>, reddedilen: Set<Long> = emptySet(),
                 arama: (RehberKisisi) -> Int = { 0 }): List<Oneri> {
        val ms = sozcukler(m.ad)
        val hepsi = kisiler.asSequence().filter { it.kisiId !in reddedilen }.mapNotNull { k ->
            puan(ms, m.kurum, sozcukOnbellek.getOrPut(k.ad) { sozcukler(k.ad) }, etiket)?.let { p -> Oneri(k, if (p >= 100) OneriGucu.GUCLU else OneriGucu.YALNIZ_AD, p, arama(k)) }
        }.toList()
        val zayif = hepsi.filter { it.guc == OneriGucu.YALNIZ_AD }
        val suzulmus = if (zayif.size > 3) hepsi.filter { it.guc == OneriGucu.GUCLU || it.puan >= 50 || it.arama > 0 } else hepsi
        return suzulmus.sortedWith(compareByDescending<Oneri> { it.puan }.thenByDescending { it.arama }.thenBy { it.kisi.ad }).take(3)
    }

    private val sozcukOnbellek = java.util.concurrent.ConcurrentHashMap<String, List<String>>()

    /** Rehber satırlarını (numara başına) kişilere toplar; kimliği olmayan satırlar atlanır. */
    fun kisilereTopla(rehber: List<Kisi>): List<RehberKisisi> =
        rehber.filter { it.kisiId > 0 && it.ad.isNotBlank() }.groupBy { it.kisiId }
            .map { (id, l) -> RehberKisisi(id, l.first().ad, l.distinctBy { numaraAnahtari(it.numara) }) }

    // --- Folio sağlayıcısı ---

    private fun uri(p: String, yol: String) = Uri.parse("content://$p.hat/$yol")

    /** Numarası olmayan müvekkiller (Folio yoksa, "bilgi ver" kapalıysa ya da eski Folio'da boş). */
    fun eslesmemisler(c: Context): List<Eslesmemis> {
        val p = FolioBaglantisi.paket(c) ?: return emptyList()
        return runCatching {
            c.contentResolver.query(uri(p, "muvekkil/eslesmemis"), null, null, null, null)?.use { k ->
                fun s(a: String) = k.getColumnIndex(a).takeIf { it >= 0 }?.let { k.getString(it) }.orEmpty()
                fun n(a: String) = k.getColumnIndex(a).takeIf { it >= 0 }?.let { k.getLong(it) } ?: 0L
                val l = ArrayList<Eslesmemis>()
                while (k.moveToNext()) {
                    val mid = s("MID")
                    if (mid.isNotEmpty()) l += Eslesmemis(mid, s("AD"), n("KURUM") == 1L, n("DOSYA").toInt(), n("ACIK").toInt(), n("DURUSMA_MS"))
                }
                l
            } ?: emptyList()
        }.getOrElse { HataKaydi.olay("folio: eşleşmemiş sorgusu " + it.javaClass.simpleName); emptyList() }
    }

    /** Numarası olan müvekkiller (numara başına); eski Folio'da boş. */
    fun eslesmisler(c: Context): List<Eslesmis> {
        val p = FolioBaglantisi.paket(c) ?: return emptyList()
        return runCatching {
            c.contentResolver.query(uri(p, "muvekkil/eslesmis"), null, null, null, null)?.use { k ->
                fun s(a: String) = k.getColumnIndex(a).takeIf { it >= 0 }?.let { k.getString(it) }.orEmpty()
                val l = ArrayList<Eslesmis>()
                while (k.moveToNext()) {
                    val mid = s("MID")
                    if (mid.isNotEmpty()) l += Eslesmis(mid, s("AD"), s("NUMARA"), s("BEKLIYOR") == "1")
                }
                l
            } ?: emptyList()
        }.getOrElse { HataKaydi.olay("folio: eşleşmiş sorgusu " + it.javaClass.simpleName); emptyList() }
    }

    /** Yanlış eşleşmeyi ayırır: numara hemen o müvekkilin sayılmaz, Folio açılınca kartından silinir. */
    fun ayir(c: Context, mid: String, numara: String): Boolean {
        val p = FolioBaglantisi.paket(c) ?: return false
        return runCatching {
            val u = uri(p, "numara").buildUpon().appendQueryParameter("mid", mid).appendQueryParameter("numara", numara).build()
            c.contentResolver.delete(u, null, null) > 0
        }.getOrElse { HataKaydi.olay("folio: ayrılamadı " + it.javaClass.simpleName); false }.also {
            if (it) FolioBaglantisi.adlariUnut()
        }
    }

    /** Folio'da numarası olan müvekkil sayısı (eşleşmiş); bilinmiyorsa 0. */
    fun eslesmisAdet(c: Context): Int {
        val p = FolioBaglantisi.paket(c) ?: return 0
        return runCatching {
            c.contentResolver.query(uri(p, "durum"), null, null, null, null)?.use { k ->
                val i = k.getColumnIndex("ESLESMIS_ADET")
                if (i >= 0 && k.moveToFirst()) k.getInt(i) else 0
            } ?: 0
        }.getOrDefault(0)
    }

    /** Rehberde zaten bir müvekkile bağlı numaralar (anahtar): bunların kişileri öneri olmaz. */
    fun eslesmisNumaralar(c: Context, kisiler: List<RehberKisisi>): Set<String> {
        val p = FolioBaglantisi.paket(c) ?: return emptySet()
        val hepsi = kisiler.flatMap { k -> k.numaralar.map { it.numara } }
        return FolioBaglantisi.sorgula(c, p, hepsi).keys.map { numaraAnahtari(it) }.toSet()
    }

    /** Numarayı Folio'ya gönderir: hemen müvekkilin numarası sayılır, Folio açılınca kartına yazılır. */
    fun numaraYaz(c: Context, mid: String, numara: String): Boolean {
        val p = FolioBaglantisi.paket(c) ?: return false
        return runCatching {
            c.contentResolver.insert(uri(p, "numara"), ContentValues().apply { put("MID", mid); put("NUMARA", numara) }) != null
        }.getOrElse { HataKaydi.olay("folio: numara yazılamadı " + it.javaClass.simpleName); false }.also {
            if (it) FolioBaglantisi.adlariUnut()
        }
    }

    // --- Reddedilenler (yalnız bu telefonda) ---

    private fun tercih(c: Context) = c.getSharedPreferences(TERCIH, Context.MODE_PRIVATE)

    fun yokSayilanlar(c: Context): Set<String> = tercih(c).getStringSet("yok_say", emptySet()).orEmpty()

    fun yokSay(c: Context, ad: String) {
        tercih(c).edit().putStringSet("yok_say", yokSayilanlar(c) + katla(ad)).apply()
    }

    /** Müvekkil adına göre reddedilen kişi kimlikleri. */
    fun reddedilenler(c: Context): Map<String, Set<Long>> =
        tercih(c).getStringSet("red", emptySet()).orEmpty().mapNotNull { s ->
            val i = s.lastIndexOf('|'); if (i <= 0) null else s.substring(0, i) to s.substring(i + 1).toLongOrNull()
        }.filter { it.second != null }.groupBy({ it.first }, { it.second!! }).mapValues { it.value.toSet() }

    fun reddet(c: Context, ad: String, kisiId: Long) {
        val l = tercih(c).getStringSet("red", emptySet()).orEmpty()
        tercih(c).edit().putStringSet("red", l + "${katla(ad)}|$kisiId").apply()
    }

    /**
     * Kişi sayfasındaki ipucu: bu kişiye güçlü önerisi olan tek müvekkil (reddedilmemiş, yok sayılmamış). Kişinin
     * numarası zaten bir müvekkile bağlıysa ya da birden çok müvekkil tutuyorsa null.
     */
    fun kisiIcin(c: Context, kisi: RehberKisisi, rehber: List<RehberKisisi>): Eslesmemis? {
        if (FolioBaglantisi.paket(c) == null) return null
        val liste = eslesmemisler(c)
        if (liste.isEmpty()) return null
        val yok = yokSayilanlar(c)
        val red = reddedilenler(c)
        val etiket = etiketler(rehber)
        val adaylar = liste.filter { m ->
            val a = katla(m.ad)
            a !in yok && kisi.kisiId !in red[a].orEmpty() && (puan(m.ad, m.kurum, kisi.ad, etiket) ?: 0) >= 100
        }
        return adaylar.singleOrNull()
    }
}
