package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CagriOturumlariTest {
    private class Cagri(var hal: AramaHali)

    @Test
    fun kapatYalnizAktifCagriyiVeReddetYalnizCalanCagriyiEtkiler() {
        val oturumlar = CagriOturumlari<Cagri> { it.hal }
        val aktif = Cagri(AramaHali.GORUSMEDE)
        val calan = Cagri(AramaHali.CALIYOR)
        oturumlar.ekle(aktif)
        oturumlar.ekle(calan)
        val hedefler = mutableListOf<Cagri>()

        assertFalse(oturumlar.uygula(oturumlar.kimlik(calan), CagriEylemi.KAPAT) { hedefler.add(it) })
        assertFalse(oturumlar.uygula(oturumlar.kimlik(aktif), CagriEylemi.REDDET) { hedefler.add(it) })
        assertTrue(oturumlar.uygula(oturumlar.kimlik(aktif), CagriEylemi.KAPAT) { hedefler.add(it) })
        assertTrue(oturumlar.uygula(oturumlar.kimlik(calan), CagriEylemi.REDDET) { hedefler.add(it) })
        assertEquals(listOf(aktif, calan), hedefler)
    }

    @Test
    fun kapananCagrininEylemiSonrakiCagriyaUygulanmaz() {
        val oturumlar = CagriOturumlari<Cagri> { it.hal }
        val eski = Cagri(AramaHali.CALIYOR)
        oturumlar.ekle(eski)
        val eskiKimlik = oturumlar.kimlik(eski)
        eski.hal = AramaHali.BOSTA
        assertFalse(oturumlar.uygula(eskiKimlik, CagriEylemi.CEVAPLA) { error("Çağrı kapanmış") })
        oturumlar.kaldir(eski)
        val yeni = Cagri(AramaHali.CALIYOR)
        oturumlar.ekle(yeni)
        assertNotEquals(eskiKimlik, oturumlar.kimlik(yeni))
        assertFalse(oturumlar.uygula(eskiKimlik, CagriEylemi.REDDET) { error("Yeni çağrı hedeflenmemeli") })
    }

    @Test
    fun cevaplaTekrarGonderilmezVeBaglananCagriKapatilabilir() {
        val oturumlar = CagriOturumlari<Cagri> { it.hal }
        val calan = Cagri(AramaHali.CALIYOR)
        oturumlar.ekle(calan)
        val kimlik = oturumlar.kimlik(calan)
        oturumlar.ekle(calan)
        assertEquals(kimlik, oturumlar.kimlik(calan))
        assertTrue(oturumlar.uygula(kimlik, CagriEylemi.CEVAPLA) {})
        assertFalse(oturumlar.uygula(kimlik, CagriEylemi.CEVAPLA) { error("Cevap zaten gönderildi") })
        assertFalse(oturumlar.uygula(kimlik, CagriEylemi.REDDET) { error("Cevap bekleniyor") })
        calan.hal = AramaHali.GORUSMEDE
        assertFalse(oturumlar.uygula(kimlik, CagriEylemi.REDDET) { error("Çağrı artık çalmıyor") })
        assertTrue(oturumlar.uygula(kimlik, CagriEylemi.KAPAT) {})
    }

    @Test
    fun izinKapaliykenYadaTelefonKilitliykenDogrudanEkranAcilmaz() {
        assertFalse(gelenEkraniDogrudanAc(etkilesimli = true, tamEkranTercihi = true, tamEkranIzni = false))
        assertFalse(gelenEkraniDogrudanAc(etkilesimli = false, tamEkranTercihi = true, tamEkranIzni = true))
        assertFalse(gelenEkraniDogrudanAc(etkilesimli = true, tamEkranTercihi = false, tamEkranIzni = true))
        assertTrue(gelenEkraniDogrudanAc(etkilesimli = true, tamEkranTercihi = true, tamEkranIzni = true))
    }

    @Test
    fun kapatmaBeklenirkenCagriBaglansaBileKapatmaTekrarlanmaz() {
        val oturumlar = CagriOturumlari<Cagri> { it.hal }
        val giden = Cagri(AramaHali.ARANIYOR)
        oturumlar.ekle(giden)
        val kimlik = oturumlar.kimlik(giden)
        assertTrue(oturumlar.uygula(kimlik, CagriEylemi.KAPAT) {})
        giden.hal = AramaHali.GORUSMEDE
        assertFalse(oturumlar.uygula(kimlik, CagriEylemi.KAPAT) { error("Kapatma zaten gönderildi") })
    }
}
