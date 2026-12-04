package com.erkan.hat

/**
 * Rehber ve Aramalar için ortak akıllı arama.
 * - Kelime parçaları her sırada: "ah yıl", "yıl ah", "ahm y" → Ahmet Yılmaz
 * - Baş harfler: "ay" → Ahmet Yılmaz
 * - Numara biçimi önemsiz: "0532 123", "532123", "+90 532…" aynı
 * - Küçük yazım hatası (4+ harfli parça, bir harf): "ahmte" → Ahmet
 * [puan] küçük olan daha iyi eşleşmedir; null eşleşmez.
 */
class AkilliArama(metin: String) {
    private val sadeMetin = sade(metin.trim()).split(BOSLUK).filter(String::isNotEmpty).joinToString(" ")
    private val parcalar = sadeMetin.split(' ').filter(String::isNotEmpty)
    private val harfli = metin.any(Char::isLetter)
    /** Numara araması: yalnız rakam (ve boşluk, +, -, parantez) yazıldıysa. */
    private val rakamlar: String = if (harfli) "" else numaraSorgusu(metin)

    val bos: Boolean get() = parcalar.isEmpty()

    /** Ad için puan: 0 tam baştan, 1 kelime başları, 2 baş harfler, 3 içinde geçiyor, 5 yazım hatasıyla. */
    fun adPuani(ad: String): Int? {
        if (parcalar.isEmpty() || !harfli) return null
        val sadeAd = sade(ad)
        val kelimeler = sadeAd.split(AYRAC).filter(String::isNotEmpty)
        if (kelimeler.isEmpty()) return null
        if (kelimeler.joinToString(" ").startsWith(sadeMetin)) return 0
        if (kelimeBaslari(kelimeler)) return 1
        if (parcalar.size == 1 && parcalar[0].length >= 2 && parcalar[0].all(Char::isLetter) &&
            kelimeler.size >= 2 && kelimeler.joinToString("") { it.take(1) }.startsWith(parcalar[0])) return 2
        if (parcalar.all { it in sadeAd }) return 3
        if (parcalar.all { p -> p in sadeAd || (p.length >= 4 && kelimeler.any { yakin(p, it) }) }) return 5
        return null
    }

    /** Numara için puan (4); en az 3 rakam yazılmış olmalı. */
    fun numaraPuani(numara: String): Int? {
        if (rakamlar.length < 3) return null
        val n = numara.filter(Char::isDigit)
        if (n.isEmpty()) return null
        return if (numaraSorgusu(numara).contains(rakamlar) || n.contains(rakamlar)) 4 else null
    }

    fun puan(ad: String, numara: String): Int? = listOfNotNull(adPuani(ad), numaraPuani(numara)).minOrNull()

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
        private val BOSLUK = Regex("\\s+")
        private val AYRAC = Regex("[^\\p{L}\\p{N}]+")

        /** Rakamlar; ülke kodu (+90 / 0090) ve baştaki 0 atılır: "0532 1" → "5321". */
        internal fun numaraSorgusu(s: String): String {
            var d = s.filter(Char::isDigit)
            val arti = s.trimStart().startsWith("+")
            if (d.startsWith("00")) d = d.drop(2).let { if (it.startsWith("90")) it.drop(2) else it }
            else if (arti && d.startsWith("90")) d = d.drop(2)
            else if (d.length > 10 && d.startsWith("90")) d = d.drop(2)
            return d.removePrefix("0")
        }

        /** [p] kelimenin başıyla bir harf farkla (eksik, fazla, yanlış ya da yer değiştirmiş) eşleşiyor mu. */
        internal fun yakin(p: String, kelime: String): Boolean {
            for (boy in (p.length - 1)..(p.length + 1)) {
                if (boy < 3 || boy > kelime.length) continue
                if (birFark(p, kelime.substring(0, boy))) return true
            }
            return false
        }

        /** Damerau (komşu yer değişimi dahil) uzaklığı ≤ 1. */
        private fun birFark(a: String, b: String): Boolean {
            if (a == b) return true
            val n = a.length; val m = b.length
            if (kotlin.math.abs(n - m) > 1) return false
            val d = Array(n + 1) { IntArray(m + 1) }
            for (i in 0..n) d[i][0] = i
            for (j in 0..m) d[0][j] = j
            for (i in 1..n) for (j in 1..m) {
                val f = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + f)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = minOf(v, d[i - 2][j - 2] + 1)
                d[i][j] = v
            }
            return d[n][m] <= 1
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

        /** Eşleşen kişiler: önce puan, sonra son 90 günde arama sayısı; [siraliRehber] sırası (alfabe) korunur. */
        fun kisileriSirala(sorgu: String, siraliRehber: List<Kisi>, sikliklar: Map<String, Int>): List<Kisi> {
            val a = AkilliArama(sorgu)
            if (a.bos) return siraliRehber
            return siraliRehber.mapNotNull { k -> a.puan(k.ad, k.numara)?.let { k to it } }
                .sortedWith(compareBy<Pair<Kisi, Int>> { it.second }.thenByDescending { sikliklar[kisiAnahtari(it.first)] ?: 0 })
                .map { it.first }
        }
    }
}
