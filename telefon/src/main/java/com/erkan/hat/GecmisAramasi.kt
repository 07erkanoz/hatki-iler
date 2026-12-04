package com.erkan.hat

internal data class GecmisKonumu(val zaman: Long, val kimlik: Long)
internal data class GecmisSayfasi(val kayitlar: List<Kayit>, val devam: GecmisKonumu? = null)

internal fun Kayit.konum(): GecmisKonumu? = kimlik?.let { GecmisKonumu(zaman, it) }

internal class GecmisEslesmesi(metin: String, rehber: List<Kisi>) {
    private val akilli = AkilliArama(metin)
    private val parcalar = sade(metin.trim()).split(Regex("\\s+")).filter(String::isNotEmpty)
    private val numara = metin.filter { it in '0'..'9' || it == '*' || it == '#' }
        .takeUnless { metin.any(Char::isLetter) }.orEmpty()
    private val adaGore = parcalar.any { it.any(Char::isLetter) }
    private val rehberNumaralari = if (adaGore) rehber.asSequence()
        .filter { adEslesir(it.ad) }.map { numaraAnahtari(it.numara) }.filter(String::isNotEmpty).toSet()
    else emptySet()

    val bos get() = !adaGore && numara.isEmpty()

    private fun adEslesir(ad: String): Boolean = akilli.adPuani(ad) != null

    fun eslesir(kayit: Kayit): Boolean =
        (numara.isNotEmpty() && (kayit.numara.filter { it in '0'..'9' || it == '*' || it == '#' }.contains(numara) ||
            akilli.numaraPuani(kayit.numara) != null)) ||
            (adaGore && (adEslesir(kayit.ad) || numaraAnahtari(kayit.numara) in rehberNumaralari))
}

/** Sağlayıcıdan yeni -> eski, tarih ve kimlik sırasıyla alınan dilimleri arar. */
internal fun gecmisSayfasiAra(
    eslesme: GecmisEslesmesi, baslangic: GecmisKonumu?, dilimBoyutu: Int, sayfaBoyutu: Int,
    dilimOku: (GecmisKonumu?) -> List<Kayit>,
): GecmisSayfasi {
    if (eslesme.bos) return GecmisSayfasi(emptyList())
    var konum = baslangic
    val bulunan = ArrayList<Kayit>(sayfaBoyutu)
    val kimlikler = HashSet<Long>()
    while (true) {
        val dilim = dilimOku(konum)
        for (kayit in dilim) {
            val kimlik = kayit.kimlik ?: continue
            if (!eslesme.eslesir(kayit) || !kimlikler.add(kimlik)) continue
            if (bulunan.size == sayfaBoyutu) return GecmisSayfasi(bulunan, bulunan.last().konum())
            bulunan.add(kayit)
        }
        val sonrakiKonum = dilim.lastOrNull()?.konum()
        if (dilim.size < dilimBoyutu || sonrakiKonum == null || sonrakiKonum == konum) return GecmisSayfasi(bulunan)
        konum = sonrakiKonum
    }
}

