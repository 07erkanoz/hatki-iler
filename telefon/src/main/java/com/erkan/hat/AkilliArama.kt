package com.erkan.hat

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/** Aramaya hazır ad: sade sözcükler, bitişik yazılışı ve baş harfleri. */
internal class AramaAdi(ad: String) {
    val kelimeler: List<String> = AkilliArama.sozcukler(ad)
    val bitisik: String = kelimeler.joinToString("")
    val basHarfler: String = buildString { kelimeler.forEach { append(it[0]) } }
}

/**
 * Bütün kişi aramaları için ortak akıllı arama.
 * - Büyük/küçük harf, Türkçe harf, noktalama ve boşluk önemsiz: "AHMETYILMAZ", "av.mehmet"
 * - Kelime parçaları her sırada: "ah yıl", "yıl ah", "ahm y" → Ahmet Yılmaz
 * - Baş harfler: "ay" → Ahmet Yılmaz; sessiz harfler: "hsyn" → Hüseyin
 * - Numara biçimi önemsiz: "0532 123", "532123", "+90 532…" aynı; ad ve numara birlikte: "ahmet 532"
 * - Yazım hatası: 4+ harfte bir, 7+ harfte iki harf: "ahmte" → Ahmet, "muhamed" → Muhammet
 * [puan] küçük olan daha iyi eşleşmedir; null eşleşmez.
 */
class AkilliArama(metin: String) {
    private val parcalar = sozcukler(metin)
    private val bitisik = parcalar.joinToString("")
    private val harfli = metin.any(Char::isLetter)
    /** Numara araması: yalnız rakam (ve boşluk, +, -, parantez) yazıldıysa. */
    private val rakamlar: String = if (harfli) "" else numaraSorgusu(metin)
    /** "ahmet 532": ad parçaları ve numarada aranacak rakamlar ayrı ayrı. */
    private val rakamParcalari = if (harfli) parcalar.filter { p -> p.length >= 3 && p.all(Char::isDigit) } else emptyList()
    private val karma: AkilliArama? = if (rakamParcalari.isEmpty()) null
        else (parcalar - rakamParcalari.toSet()).takeIf { it.isNotEmpty() }?.let { AkilliArama(it.joinToString(" ")) }

    val bos: Boolean get() = parcalar.isEmpty()

    /** Ad için puan: 0 tam baştan, 1 kelime başları, 2 baş harfler, 3 içinde geçiyor, 5 yazım hatasıyla ya da kısaltma, 6 uzak benzerlik. */
    fun adPuani(ad: String): Int? {
        if (parcalar.isEmpty() || !harfli) return null
        val a = hazirla(ad)
        if (a.kelimeler.isEmpty()) return null
        if (bastan(a.kelimeler)) return 0
        if (kelimeBaslari(a.kelimeler)) return 1
        if (parcalar.size == 1 && parcalar[0].length >= 2 && parcalar[0].all(Char::isLetter) &&
            a.kelimeler.size >= 2 && a.basHarfler.startsWith(parcalar[0])) return 2
        // Boşluk farkı: "ahmetyilmaz" → Ahmet Yılmaz, "mehmet ali" → Mehmetali.
        if (bitisik.length >= 3 && a.bitisik.startsWith(bitisik)) return 1
        if (parcalar.all { p -> a.kelimeler.any { p in it } }) return 3
        if (bitisik.length >= 4 && bitisik in a.bitisik) return 3
        if (parcalar.all { p -> a.kelimeler.any { p in it || benzer(p, it) || sessizler(p, it) } }) return 5
        if (bitisik.length >= 5 && benzer(bitisik, a.bitisik)) return 5
        if (parcalar.all { p -> a.kelimeler.any { p in it || benzer(p, it) ||
                (p.length >= 7 && benzer(p, it, 2)) || sessizler(p, it) } }) return 6
        return null
    }

    /** Yazım hatası payı yalnız harflerde: rakamı farklı olan başka biridir. */
    private fun benzer(p: String, kelime: String, hata: Int = 1) = p.length >= 4 && p.all(Char::isLetter) && yakin(p, kelime, hata)

    /** Numara için puan (4); en az 3 rakam yazılmış olmalı. */
    fun numaraPuani(numara: String): Int? {
        if (rakamlar.length < 3) return null
        return if (numarada(rakamlar, numara)) 4 else null
    }

    /** [ek]: kişinin şirketi, takma adı gibi listede adın yanında aranan bilgi. */
    fun puan(ad: String, numara: String, ek: String? = null): Int? {
        var p = adPuani(ad) ?: numaraPuani(numara)
        if (p == null && karma != null && rakamParcalari.all { numarada(it, numara) }) p = karma.adPuani(ad)
        if ((p == null || p > 4) && !ek.isNullOrBlank() && adPuani(ek).let { it != null && it <= 3 }) p = 4
        return p
    }

    private fun numarada(aranan: String, numara: String): Boolean {
        val n = numara.filter(Char::isDigit)
        return n.isNotEmpty() && (n.contains(aranan) || numaraSorgusu(numara).contains(aranan.removePrefix("0").ifEmpty { aranan }))
    }

    /** Sözcükler yazıldığı sırayla adın başından: "ahmet y" → Ahmet Yılmaz. */
    private fun bastan(kelimeler: List<String>): Boolean {
        if (parcalar.size > kelimeler.size) return false
        for (i in parcalar.indices)
            if (if (i == parcalar.lastIndex) !kelimeler[i].startsWith(parcalar[i]) else kelimeler[i] != parcalar[i]) return false
        return true
    }

    /** Her parça farklı bir kelimenin başı (sıra önemsiz). */
    private fun kelimeBaslari(kelimeler: List<String>): Boolean {
        val kullanildi = BooleanArray(kelimeler.size)
        // Uzun parçalar önce yerleşsin: "a ahmet" gibi durumlarda kısa parça uzununun yerini kapmasın.
        for (p in parcalar.sortedByDescending { it.length }) {
            val i = kelimeler.indices.firstOrNull { !kullanildi[it] && kelimeler[it].startsWith(p) } ?: return false
            kullanildi[i] = true
        }
        return true
    }

    companion object {
        /** Bundan büyük puan uzak benzerliktir; daha iyi eşleşme varken gösterilmez. */
        internal const val UZAK = 6

        private val hazirlar = ConcurrentHashMap<String, AramaAdi>()

        /** Ad bir kez sadeleştirilir; her tuşta bütün rehber yeniden çevrilmez. */
        internal fun hazirla(ad: String): AramaAdi = hazirlar[ad] ?: AramaAdi(ad).also {
            if (hazirlar.size > 10_000) hazirlar.clear()
            hazirlar[ad] = it
        }

        /** Sade harf ve rakam öbekleri; kesme işareti sözcüğü bölmez ("O'Neil" → oneil). */
        internal fun sozcukler(metin: String): List<String> {
            val l = ArrayList<String>(4)
            val b = StringBuilder()
            for (c in sade(metin)) when {
                c.isLetterOrDigit() -> b.append(c)
                c == '\'' || c == '’' || c == '`' -> Unit
                b.isNotEmpty() -> { l += b.toString(); b.setLength(0) }
            }
            if (b.isNotEmpty()) l += b.toString()
            return l
        }

        /** Sesli harf yazılmamış kısaltma: "hsyn" → hüseyin, "ylm" → yılmaz. */
        private fun sessizler(p: String, kelime: String): Boolean {
            if (p.length < 3 || p[0] != kelime[0] || p.any { it in "aeiou" || !it.isLetter() }) return false
            var i = 0
            for (c in kelime) if (i < p.length && c == p[i]) i++
            else if (c !in "aeiou" && i < p.length) return false
            return i == p.length
        }

        /** Rakamlar; ülke kodu (+90 / 0090) ve baştaki 0 atılır: "0532 1" → "5321". */
        internal fun numaraSorgusu(s: String): String {
            var d = s.filter(Char::isDigit)
            val arti = s.trimStart().startsWith("+")
            if (d.startsWith("00")) d = d.drop(2).let { if (it.startsWith("90")) it.drop(2) else it }
            else if (arti && d.startsWith("90")) d = d.drop(2)
            else if (d.length > 10 && d.startsWith("90")) d = d.drop(2)
            return d.removePrefix("0")
        }

        /** [p] kelimenin başıyla en çok [hata] harf farkla (eksik, fazla, yanlış ya da yer değiştirmiş) eşleşiyor mu. */
        internal fun yakin(p: String, kelime: String, hata: Int = 1): Boolean {
            for (boy in (p.length - hata)..(p.length + hata)) {
                if (boy < 3 || boy > kelime.length) continue
                if (fark(p, kelime, boy, hata)) return true
            }
            return false
        }

        /** [a] ile [b]'nin ilk [m] harfi arasındaki Damerau (komşu yer değişimi dahil) uzaklığı ≤ [sinir]. */
        private fun fark(a: String, b: String, m: Int, sinir: Int): Boolean {
            val n = a.length
            if (abs(n - m) > sinir) return false
            var onceki2 = IntArray(m + 1)
            var onceki = IntArray(m + 1) { it }
            var simdi = IntArray(m + 1)
            for (i in 1..n) {
                simdi[0] = i
                var enAz = i
                for (j in 1..m) {
                    var v = minOf(onceki[j] + 1, simdi[j - 1] + 1, onceki[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = minOf(v, onceki2[j - 2] + 1)
                    simdi[j] = v
                    if (v < enAz) enAz = v
                }
                if (enAz > sinir) return false
                val t = onceki2; onceki2 = onceki; onceki = simdi; simdi = t
            }
            return onceki[m] <= sinir
        }

        /** Son 90 günde kişi başına arama sayısı (aynı kişinin bütün numaraları toplanır). */
        fun sikliklar(rehber: List<Kisi>, gecmis: List<Kayit>, simdi: Long = System.currentTimeMillis()): Map<String, Int> {
            val sinir = simdi - 90L * 86_400_000L
            val numaraSay = HashMap<String, Int>()
            for (k in gecmis) if (k.zaman >= sinir && k.numara.isNotBlank()) {
                val a = numaraAnahtari(k.numara)
                if (a.isNotEmpty()) numaraSay[a] = (numaraSay[a] ?: 0) + 1
            }
            if (numaraSay.isEmpty()) return emptyMap()
            val kisiSay = HashMap<String, Int>()
            for (k in rehber) {
                val s = numaraSay[numaraAnahtari(k.numara)] ?: continue
                kisiSay[kisiAnahtari(k)] = (kisiSay[kisiAnahtari(k)] ?: 0) + s
            }
            return kisiSay
        }

        fun kisiAnahtari(k: Kisi): String = if (k.kisiId > 0) "id${k.kisiId}" else "n" + numaraAnahtari(k.numara)

        /**
         * Eşleşen kişiler: önce puan, sonra son 90 günde arama sayısı; [siraliRehber] sırası (alfabe) korunur. Kişinin bütün
         * numaraları verilirse hepsi aranır, sonuçta kişi bir kez (eşleşen numarasıyla) durur. [ekler]: kişi kimliğine göre
         * şirket ve takma ad.
         */
        fun kisileriSirala(sorgu: String, siraliRehber: List<Kisi>, sikliklar: Map<String, Int>,
                           ekler: Map<Long, String> = emptyMap()): List<Kisi> {
            val a = AkilliArama(sorgu)
            if (a.bos) return if (sorgu.isBlank()) siraliRehber.distinctBy(::satirAnahtari) else emptyList()
            val bulunan = siraliRehber.mapNotNull { k -> a.puan(k.ad, k.numara, ekler[k.kisiId])?.let { k to it } }
            val yakinVar = bulunan.any { it.second < UZAK }
            return bulunan.asSequence().filter { !yakinVar || it.second < UZAK }
                .sortedWith(compareBy<Pair<Kisi, Int>> { it.second }.thenByDescending { sikliklar[kisiAnahtari(it.first)] ?: 0 })
                .map { it.first }.distinctBy(::satirAnahtari).toList()
        }

        /** Listede bir satır: rehberdeki kişi; kimliksizse ad ve numara. */
        internal fun satirAnahtari(k: Kisi): String = if (k.kisiId > 0) "id${k.kisiId}" else k.ad + k.numara
    }
}
