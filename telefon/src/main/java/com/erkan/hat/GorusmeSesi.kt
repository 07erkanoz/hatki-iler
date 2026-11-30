package com.erkan.hat

internal enum class SesTuru { AHIZE, HOPARLOR, KABLOLU, BLUETOOTH, DIGER }

internal data class SesCikisi(val kimlik: String, val tur: SesTuru, val ad: String? = null)

internal data class SesCikisiDurumu(
    val secenekler: List<SesCikisi> = emptyList(), val etkin: SesCikisi? = null,
    val bekleyen: SesCikisi? = null, val hata: Boolean = false,
)

/** Seçili çıkış yalnız Telecom'dan gelen durumla değişir. */
internal class SesCikisiDenetimi {
    data class Istek(val sira: Long, val hedef: SesCikisi)

    private var elleSecildi = false
    private var sira = 0L
    private var bekleyen: Istek? = null
    var durum = SesCikisiDurumu()
        private set

    fun sifirla() {
        elleSecildi = false
        bekleyen = null
        durum = SesCikisiDurumu()
    }

    fun seceneklerGeldi(secenekler: List<SesCikisi>) {
        val kimlikler = secenekler.map { it.kimlik }.toSet()
        val etkin = durum.etkin?.takeUnless { onceki ->
            durum.secenekler.any { it.kimlik == onceki.kimlik } && onceki.kimlik !in kimlikler
        }
        val kayboldu = bekleyen?.hedef?.kimlik?.let { it !in kimlikler } == true
        if (kayboldu) bekleyen = null
        durum = durum.copy(secenekler = secenekler, etkin = etkin, bekleyen = bekleyen?.hedef,
            hata = durum.hata || kayboldu)
    }

    fun etkinGeldi(cikis: SesCikisi?) {
        val tamamlandi = cikis != null && cikis.kimlik == bekleyen?.hedef?.kimlik
        if (tamamlandi) bekleyen = null
        durum = durum.copy(etkin = cikis, bekleyen = bekleyen?.hedef, hata = durum.hata && !tamamlandi)
    }

    fun iste(kimlik: String, elle: Boolean): Istek? {
        val hedef = durum.secenekler.firstOrNull { it.kimlik == kimlik } ?: return null
        if (elle) {
            elleSecildi = true
            durum = durum.copy(hata = false)
        } else if (elleSecildi || bekleyen != null) return null
        if (bekleyen?.hedef?.kimlik == kimlik || (bekleyen == null && durum.etkin?.kimlik == kimlik)) return null
        val istek = Istek(++sira, hedef)
        bekleyen = istek
        durum = durum.copy(bekleyen = hedef, hata = false)
        return istek
    }

    fun reddedildi(istek: Istek) {
        if (bekleyen?.sira != istek.sira) return
        bekleyen = null
        durum = durum.copy(bekleyen = null, hata = true)
    }

    fun otomatikHedef(uzak: Boolean): SesCikisi? {
        if (elleSecildi || bekleyen != null) return null
        val etkinTur = durum.etkin?.tur
        val hedef = when {
            uzak && etkinTur == SesTuru.AHIZE -> SesTuru.HOPARLOR
            !uzak && etkinTur == SesTuru.HOPARLOR -> SesTuru.AHIZE
            else -> return null
        }
        return durum.secenekler.firstOrNull { it.tur == hedef }
    }
}

internal enum class TelefonDurusu { NORMAL, KAPAK, ACIK, BILINMIYOR }

internal fun telefonDurusu(kucukGenislikDp: Int, menteseVar: Boolean, aci: Float?): TelefonDurusu = when {
    kucukGenislikDp <= 0 -> TelefonDurusu.BILINMIYOR
    kucukGenislikDp >= 600 -> TelefonDurusu.ACIK
    !menteseVar -> TelefonDurusu.NORMAL
    aci == null || !aci.isFinite() || aci < 0f -> TelefonDurusu.BILINMIYOR
    aci <= 5f -> TelefonDurusu.KAPAK
    else -> TelefonDurusu.ACIK
}

internal fun yakinlikGerekli(aktif: Boolean, cikis: SesTuru?, durus: TelefonDurusu, gorunur: Boolean): Boolean =
    aktif && gorunur && cikis == SesTuru.AHIZE && (durus == TelefonDurusu.NORMAL || durus == TelefonDurusu.KAPAK)
