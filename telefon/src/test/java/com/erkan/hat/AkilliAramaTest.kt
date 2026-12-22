package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AkilliAramaTest {
    private fun p(sorgu: String, ad: String, numara: String = "") = AkilliArama(sorgu).puan(ad, numara)

    @Test
    fun kelimeParcalariHerSirada() {
        assertEquals(0, p("ahmet y", "Ahmet Yılmaz"))
        assertEquals(1, p("yıl ah", "Ahmet Yılmaz"))
        assertEquals(1, p("ahm y", "Ahmet Yılmaz"))
        assertEquals(0, p("sukru", "Şükrü Öz"))
    }

    @Test
    fun basHarfler() {
        assertEquals(2, p("ay", "Ahmet Yılmaz"))
        assertNull(p("ya", "Ahmet Ali"))
    }

    @Test
    fun icindeGecen() {
        assertEquals(3, p("met", "Ahmet Yılmaz"))
    }

    @Test
    fun numaraBicimiOnemsiz() {
        val n = "+90 532 123 45 67"
        assertEquals(4, p("0532 123", "X", n))
        assertEquals(4, p("532123", "X", n))
        assertEquals(4, p("+90 532 12", "X", n))
        assertEquals(4, p("05321234567", "X", "5321234567"))
        assertNull(p("53", "X", n))
    }

    @Test
    fun yazimHatasi() {
        assertEquals(5, p("ahmte", "Ahmet Yılmaz"))
        assertEquals(5, p("yilmza", "Ahmet Yılmaz"))
        assertNull(p("ahm", "Ayşe")) // kısa parçada hata payı yok
        assertNull(p("zzzzz", "Ahmet Yılmaz"))
    }

    @Test
    fun siralamaPuanSonraSiklik() {
        val rehber = listOf(Kisi("Ali Ayaz", "1", 1), Kisi("Ayşe Kaya", "2", 2), Kisi("Ayten Bol", "3", 3), Kisi("Kemal Ay", "4", 4))
        val gecmis = listOf(Kayit("3", "", KayitTuru.GIDEN, System.currentTimeMillis(), 10, 1))
        val sonuc = AkilliArama.kisileriSirala("ay", rehber, AkilliArama.sikliklar(rehber, gecmis)).map { it.ad }
        // "ay" ile başlayanlar (Ayten sık aranan) önce, kelime başı (Ali Ayaz, Kemal Ay) sonra.
        assertEquals(listOf("Ayten Bol", "Ayşe Kaya", "Ali Ayaz", "Kemal Ay"), sonuc)
    }

    @Test
    fun gecmisteIsimParcalariVeBasHarf() {
        val e = GecmisEslesmesi("yıl ah", emptyList())
        assertTrue(e.eslesir(Kayit("555", "Ahmet Yılmaz", KayitTuru.GELEN, 1, 0, 1)))
        val r = GecmisEslesmesi("0532 123", emptyList())
        assertTrue(r.eslesir(Kayit("+905321234567", "", KayitTuru.GELEN, 1, 0, 1)))
    }

    @Test
    fun harfBuyuklukVeTurkceHarfFarkiYok() {
        for ((q, ad) in listOf("IŞIL" to "Işıl Özkan", "ısıl" to "IŞIL ÖZKAN", "ISMAIL" to "İsmail Kaya", "İSMAİL" to "ismail kaya",
            "ısmaıl" to "İSMAİL KAYA", "I\u0307smail" to "ismail", "ayse" to "AYŞE ÇELİK", "CAGRI" to "çağrı", "Ahmet" to "𝐀𝐡𝐦𝐞𝐭"))
            assertEquals("$q → $ad", 0, p(q, ad))
    }

    @Test
    fun boslukVeNoktalamaOnemsiz() {
        assertEquals(1, p("ahmetyilmaz", "Ahmet Yılmaz"))
        assertEquals(1, p("mehmet ali", "Mehmetali Can"))
        assertEquals(0, p("av.mehmet", "Av. Mehmet Kaya"))
        assertEquals(0, p("ali-can", "Ali Can"))
        assertEquals(0, p("ahmet.", "Ahmet Yılmaz"))
        assertEquals(0, p("oneil", "O'Neil"))
        assertNull(p("...", "Ahmet"))
    }

    @Test
    fun adVeNumaraBirlikte() {
        val n = "+90 532 123 45 67"
        assertEquals(0, p("ahmet 532", "Ahmet Yılmaz", n))
        assertEquals(0, p("ahmet 0532", "Ahmet Yılmaz", n))
        assertNull(p("ahmet 555", "Ahmet Yılmaz", n))
        assertNull(p("ali 532", "Ahmet Yılmaz", n))
    }

    @Test
    fun uzakBenzerlikYalnizDahaIyisiYoksa() {
        assertEquals(6, p("muhamed", "Muhammet Ak"))
        assertEquals(5, p("hsyn", "Hüseyin"))
        assertNull(p("hsyn", "Hasan"))
        val rehber = listOf(Kisi("Hüseyin Ak", "1", 1), Kisi("HSYN Ltd", "2", 2))
        assertEquals(listOf("HSYN Ltd", "Hüseyin Ak"), AkilliArama.kisileriSirala("hsyn", rehber, emptyMap()).map { it.ad })
        val benzer = listOf(Kisi("Muhammet Ak", "1", 1), Kisi("Muhamed Can", "2", 2))
        assertEquals(listOf("Muhamed Can"), AkilliArama.kisileriSirala("muhamed", benzer, emptyMap()).map { it.ad })
        assertEquals(listOf("Muhammet Ak"), AkilliArama.kisileriSirala("muhamed", benzer.take(1), emptyMap()).map { it.ad })
    }

    @Test
    fun kisininButunNumaralariVeSirketiAranir() {
        val rehber = listOf(Kisi("Ali Kaya", "05321112233", 1), Kisi("Ali Kaya", "02129998877", 1), Kisi("Veli Ak", "05554443322", 2))
        assertEquals(listOf("02129998877"), AkilliArama.kisileriSirala("0212 999", rehber, emptyMap()).map { it.numara })
        assertEquals(1, AkilliArama.kisileriSirala("ali", rehber, emptyMap()).size)
        assertEquals(listOf("Veli Ak"), AkilliArama.kisileriSirala("yıldız insaat", rehber, emptyMap(), mapOf(2L to "Yıldız İnşaat")).map { it.ad })
    }

    @Test
    fun binlerceKisideHizli() {
        val rehber = (1..5000).map { Kisi("Kişi Şükrü$it Öztürkoğlu", "0532${1000000 + it}", it.toLong()) }
        AkilliArama.kisileriSirala("a", rehber, emptyMap())
        val bas = System.nanoTime()
        repeat(5) { AkilliArama.kisileriSirala("ozturkglu", rehber, emptyMap()) }
        val ms = (System.nanoTime() - bas) / 5_000_000
        assertTrue("$ms ms", ms < 200)
    }

    @Test
    fun gecmisteKiraVeFolioAdiAranir() {
        val e = GecmisEslesmesi("DEMIR", emptyList(), mapOf("5321234567" to "Hasan Demir"))
        assertTrue(e.eslesir(Kayit("+905321234567", "", KayitTuru.GELEN, 1, 0, 1)))
        assertTrue(!e.eslesir(Kayit("+905321234568", "", KayitTuru.GELEN, 1, 0, 2)))
    }
}
