package com.erkan.hat

internal data class GecmisKonumu(val zaman: Long, val kimlik: Long)
internal data class GecmisSayfasi(val kayitlar: List<Kayit>, val devam: GecmisKonumu? = null)

internal fun Kayit.konum(): GecmisKonumu? = kimlik?.let { GecmisKonumu(zaman, it) }

/** [adlar]: rehber dışındaki adlar (numara anahtarı → Kira kiracısı ya da Folio müvekkili); listede görünen ad aranabilsin. */
internal class GecmisEslesmesi(metin: String, rehber: List<Kisi>, private val adlar: Map<String, String> = emptyMap(),
                               ekler: Map<Long, String> = emptyMap()) {
    private val akilli = AkilliArama(metin)
    private val numara = metin.filter { it in '0'..'9' || it == '*' || it == '#' }
        .takeUnless { metin.any(Char::isLetter) }.orEmpty()
    private val adaGore = !akilli.bos && metin.any(Char::isLetter)
    private val rehberNumaralari: Set<String>
    /** Yakın eşleşen kişi varken uzak benzerlikler geçmişte de gösterilmez. */
    private val esik: Int

    init {
        val puanlar = if (adaGore) rehber.mapNotNull { k -> akilli.puan(k.ad, k.numara, ekler[k.kisiId])?.let { k to it } } else emptyList()
        esik = if (puanlar.any { it.second < AkilliArama.UZAK }) AkilliArama.UZAK - 1 else AkilliArama.UZAK
        rehberNumaralari = puanlar.asSequence().filter { it.second <= esik }.map { numaraAnahtari(it.first.numara) }
            .filter(String::isNotEmpty).toSet()
    }

    val bos get() = !adaGore && numara.isEmpty()

    private fun adEslesir(ad: String, no: String): Boolean = ad.isNotBlank() && akilli.puan(ad, no).let { it != null && it <= esik }

    fun eslesir(kayit: Kayit): Boolean {
        if (numara.isNotEmpty() && (kayit.numara.filter { it in '0'..'9' || it == '*' || it == '#' }.contains(numara) ||
                akilli.numaraPuani(kayit.numara) != null)) return true
        if (!adaGore) return false
        val anahtar = numaraAnahtari(kayit.numara)
        return adEslesir(kayit.ad, kayit.numara) || anahtar in rehberNumaralari ||
            adlar[anahtar]?.let { adEslesir(it, kayit.numara) } == true
    }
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

