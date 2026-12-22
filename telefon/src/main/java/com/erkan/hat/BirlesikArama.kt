package com.erkan.hat

/**
 * Tuş takımında rehber ve arama geçmişi tek listede. Rehberde: numarada geçen rakamlar ya da adın tuş harfleri (T9).
 * Geçmişte: rehberde olmayan (kayıtsız) numaralar, rakamlar numarada geçiyorsa. Sıra: adı ya da
 * numarası yazılanla başlayanlar, sonra içinde geçenler; her birinde favori, sık aranan, son görüşülen.
 */
internal data class AramaSonucu(
    val ad: String, val numara: String, val kisi: Kisi?,
    /** Bu numarayla geçmişteki görüşme sayısı ve son görüşme zamanı. */
    val sayi: Int, val son: Long,
) {
    val kayitsiz: Boolean get() = kisi == null
    val favori: Boolean get() = kisi?.yildiz == true
    val sik: Boolean get() = sayi >= SIK_ESIGI
    companion object { const val SIK_ESIGI = 5 }
}

internal fun birlesikAra(q: String, rehber: List<Kisi>, t9ler: Map<Kisi, List<String>>, gecmis: List<Kayit>, sinir: Int = 20): List<AramaSonucu> {
    val rakam = q.filter { it.isDigit() }
    val aranan = AkilliArama.numaraSorgusu(q)
    if (rakam.length < 2) return emptyList()
    val sayilar = HashMap<String, Int>()
    val sonlar = HashMap<String, Long>()
    val gecmisNumara = HashMap<String, String>()
    for (k in gecmis) {
        val a = numaraAnahtari(k.numara).ifBlank { continue }
        sayilar[a] = (sayilar[a] ?: 0) + 1
        if (k.zaman > (sonlar[a] ?: Long.MIN_VALUE)) { sonlar[a] = k.zaman; gecmisNumara[a] = k.numara }
    }
    // "+90 532", "0532" ve "532" aynı numaradır.
    fun numarada(n: String) = n.filter { it.isDigit() }.contains(rakam) || (aranan.length >= 3 && AkilliArama.numaraSorgusu(n).contains(aranan))
    fun bastan(s: AramaSonucu) = (aranan.isNotEmpty() && AkilliArama.numaraSorgusu(s.numara).startsWith(aranan)) ||
        s.kisi?.let { t9ler[it] }.orEmpty().any { it.startsWith(rakam) }
    val rehberdeki = rehber.asSequence().filter {
        (rakam.length >= 3 && numarada(it.numara)) || t9ler[it].orEmpty().any { k -> k.startsWith(rakam) }
    }.map { k ->
        val a = numaraAnahtari(k.numara)
        AramaSonucu(k.ad, k.numara, k, sayilar[a] ?: 0, sonlar[a] ?: 0L)
    }
    val rehberAnahtarlari = rehber.mapTo(HashSet()) { numaraAnahtari(it.numara) }
    val kayitsizlar = if (rakam.length < 3) emptySequence() else gecmisNumara.asSequence()
        .filter { (a, n) -> a !in rehberAnahtarlari && numarada(n) }
        .map { (a, n) -> AramaSonucu(n, n, null, sayilar[a] ?: 0, sonlar[a] ?: 0L) }
    return (rehberdeki + kayitsizlar)
        .distinctBy { numaraAnahtari(it.numara).ifBlank { it.numara } }
        .sortedWith(compareByDescending<AramaSonucu> { bastan(it) }.thenByDescending { it.favori }.thenByDescending { it.sayi }.thenByDescending { it.son })
        .take(sinir).toList()
}
