package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BirlesikAramaTest {
    private val ali = Kisi("Ali Kaya", "05322541190", 1, yildiz = true)
    private val bakkal = Kisi("Bakkal Ahmet", "05554443322", 2)
    private val rehber = listOf(bakkal, ali)
    private val t9 = mapOf(ali to listOf("254", "5292"), bakkal to listOf("22255", "24638"))

    @Test fun kayitsizNumaraGecmistenGelir() {
        val gecmis = listOf(Kayit("05332541100", "", KayitTuru.GELEN, 10, 0), Kayit("05332541100", "", KayitTuru.GIDEN, 20, 5))
        val l = birlesikAra("254", rehber, t9, gecmis)
        val kayitsiz = l.first { it.kayitsiz }
        assertEquals(2, kayitsiz.sayi)
    }

    @Test fun favoriOnde() {
        val l = birlesikAra("254", rehber, t9, emptyList())
        assertTrue(l.first().favori)
    }

    @Test fun rehberdekiNumaraKayitsizDiyeTekrarCikmaz() {
        val gecmis = listOf(Kayit("+905322541190", "", KayitTuru.GELEN, 10, 0))
        assertEquals(1, birlesikAra("254", rehber, t9, gecmis).count { numaraAnahtari(it.numara) == "5322541190" })
    }

    @Test fun ulkeKoduVeBastakiSifirFarkEtmez() {
        for (q in listOf("+90532254", "0532254", "532254")) assertEquals(q, listOf("Ali Kaya"), birlesikAra(q, rehber, t9, emptyList()).map { it.ad })
    }

    @Test fun ulkeKodu() {
        assertEquals("GB", UlkeKodu.bul("+44 20 7946 0958")?.iso)
        assertEquals("AZ", UlkeKodu.bul("00994 12 345 67 89")?.iso)
        assertEquals("+4420", UlkeKodu.artiyla("004420"))
        assertNull(UlkeKodu.bul("0532 254 11 90"))
    }

    @Test fun ulkeKoduFarkliysaAyniNumaraDegil() {
        assertTrue(ayniNumara("+90 532 254 11 90", "0532 254 11 90"))
        assertTrue(ayniNumara("5322541190", "+905322541190"))
        assertFalse(ayniNumara("+44 532 254 11 90", "0532 254 11 90"))
    }
}
