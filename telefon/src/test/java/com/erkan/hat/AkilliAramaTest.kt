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
}
