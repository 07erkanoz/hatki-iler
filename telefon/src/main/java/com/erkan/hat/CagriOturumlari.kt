package com.erkan.hat

import java.util.UUID

internal enum class CagriEylemi { CEVAPLA, REDDET, KAPAT }

/** Telecom geri çağrıları ve arayüz eylemleri bu oturumlara ana iş parçacığından erişir. */
internal class CagriOturumlari<T : Any>(private val hal: (T) -> AramaHali) {
    private class Oturum<T>(val kimlik: String, val cagri: T, var islemde: CagriEylemi? = null)

    private val oturumlar = LinkedHashMap<String, Oturum<T>>()
    val cagrilar: List<T> get() = oturumlar.values.map { it.cagri }

    fun ekle(cagri: T) {
        if (kimlik(cagri) == null) {
            val kimlik = UUID.randomUUID().toString()
            oturumlar[kimlik] = Oturum(kimlik, cagri)
        }
    }

    fun kimlik(cagri: T): String? = oturumlar.values.firstOrNull { it.cagri === cagri }?.kimlik
    fun kaldir(cagri: T) { kimlik(cagri)?.let(oturumlar::remove) }
    fun temizle() = oturumlar.clear()

    fun bul(kimlik: String?): T? = kimlik?.let { oturumlar[it]?.cagri }?.takeIf { hal(it) != AramaHali.BOSTA }

    fun uygula(kimlik: String?, eylem: CagriEylemi, islem: (T) -> Unit): Boolean {
        val oturum = kimlik?.let(oturumlar::get) ?: return false
        val durum = hal(oturum.cagri)
        val uygun = when (eylem) {
            CagriEylemi.CEVAPLA, CagriEylemi.REDDET -> durum == AramaHali.CALIYOR
            CagriEylemi.KAPAT -> durum == AramaHali.ARANIYOR || durum == AramaHali.GORUSMEDE
        }
        if (!uygun || oturum.islemde == CagriEylemi.KAPAT ||
            (durum == AramaHali.CALIYOR && oturum.islemde != null)) return false
        val onceki = oturum.islemde
        oturum.islemde = eylem
        try {
            islem(oturum.cagri)
        } catch (hata: RuntimeException) {
            oturum.islemde = onceki
            throw hata
        }
        return true
    }
}

internal fun gelenEkraniDogrudanAc(etkilesimli: Boolean, tamEkranTercihi: Boolean, tamEkranIzni: Boolean): Boolean =
    etkilesimli && tamEkranTercihi && tamEkranIzni
