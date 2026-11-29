package com.erkan.hat

internal data class CevapsizKayit(
    val kimlik: Long, val numara: String?, val zaman: Long, val numaraKimligi: String? = numara,
    val degisiklikZamani: Long = 0,
)

internal fun dogrulanmisCevapsizlar(
    kayitlar: List<CevapsizKayit>, bildirilenAdet: Int, sonKayitKimligi: Long?,
    sonOkunanKimlik: Long = 0, yayinZamani: Long = 0,
): List<CevapsizKayit>? {
    val sirali = kayitlar.distinctBy { it.kimlik }
        .sortedWith(compareByDescending<CevapsizKayit> { it.zaman }.thenByDescending { it.kimlik })
    if (sirali.isEmpty()) return null
    val son = sirali.first()
    if (sonKayitKimligi != null) return sirali.takeIf { son.kimlik == sonKayitKimligi }
    if (sirali.size == bildirilenAdet) return sirali
    // Kayıt URI'si olmayan sürümlerde Telecom sayacı, uygulamanın okuduğu çağrıları içerebilir.
    return sirali.takeIf { sirali.size < bildirilenAdet && sonOkunanKimlik > 0 && son.kimlik > sonOkunanKimlik &&
        son.degisiklikZamani > 0 && son.degisiklikZamani in (yayinZamani - 2_000L)..(yayinZamani + 2_000L) }
}

internal fun cevapsizArayanlar(kayitlar: List<CevapsizKayit>): List<List<CevapsizKayit>> =
    kayitlar.groupBy { it.numaraKimligi ?: "gizli:${it.kimlik}" }.values.toList()
