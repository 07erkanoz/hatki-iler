package com.erkan.hat

import com.erkan.hat.AramaKurallari.Eylem
import com.erkan.hat.AramaKurallari.Neden
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AramaKurallariTest {
    private val simdi = 1_000_000_000L
    private fun karar(
        numara: String?, gizli: Boolean = false, rehberde: Boolean = false, son: Long? = null,
        g: Eylem = Eylem.CALSIN, r: Eylem = Eylem.CALSIN, onek: List<AramaKurallari.OnEk> = emptyList(), spam: Boolean = false,
    ) = AramaKurallari.karar(numara, gizli, rehberde, son, simdi, g, r, true, onek, { spam })

    @Test fun varsayilandaHerkesCalar() {
        assertNull(karar("05324182290"))
        assertNull(karar(null, gizli = true))
    }

    @Test fun rehberdekiKisiKurallaraTakilmaz() {
        assertNull(karar("05324182290", rehberde = true, r = Eylem.REDDET, spam = true))
    }

    @Test fun gizliVeRehbersiz() {
        assertEquals(AramaKurallari.Karar(Eylem.SESSIZ, Neden.GIZLI), karar(null, gizli = true, g = Eylem.SESSIZ))
        assertEquals(AramaKurallari.Karar(Eylem.REDDET, Neden.REHBERDE_YOK), karar("05324182290", r = Eylem.REDDET))
    }

    @Test fun spamVeOnEkOnceGelir() {
        assertEquals(Neden.SPAM, karar("05324182290", r = Eylem.REDDET, spam = true)?.neden)
        val l = listOf(AramaKurallari.OnEk("0850", Eylem.SESSIZ), AramaKurallari.OnEk("+44", Eylem.REDDET))
        assertEquals(AramaKurallari.Karar(Eylem.SESSIZ, Neden.ON_EK), karar("+90 850 222 33 44", onek = l))
        assertEquals(AramaKurallari.Karar(Eylem.REDDET, Neden.ON_EK), karar("00447911123456", onek = l))
        assertNull(karar("05324182290", onek = l))
    }

    @Test fun ikiDakikaIcindeTekrarArayanGecer() {
        assertNull(karar("05324182290", r = Eylem.REDDET, son = simdi - 60_000))
        assertEquals(Eylem.REDDET, karar("05324182290", r = Eylem.REDDET, son = simdi - 5 * 60_000)?.eylem)
    }

    @Test fun onEkYazimlari() {
        assertEquals("0850", AramaKurallari.onEkDuzelt("850"))
        assertEquals("+44", AramaKurallari.onEkDuzelt("0044"))
        assertEquals("+44", AramaKurallari.onEkDuzelt("+44"))
        assertNull(AramaKurallari.onEkDuzelt("abc"))
        assertTrue(AramaKurallari.onEkUyar("+90850", "0850 222 33 44"))
        assertTrue(AramaKurallari.onEkUyar("0850", "+908502223344"))
        assertFalse(AramaKurallari.onEkUyar("0850", "05324182290"))
    }

    @Test fun numaraBilgisi() {
        assertEquals(NumaraBilgisi.Bilgi(NumaraBilgisi.Tur.CEP, "Turkcell"), NumaraBilgisi.bul("0532 418 22 90"))
        assertEquals(NumaraBilgisi.Bilgi(NumaraBilgisi.Tur.CEP, "Vodafone"), NumaraBilgisi.bul("+905441112233"))
        assertEquals(NumaraBilgisi.Bilgi(NumaraBilgisi.Tur.CEP, "Türk Telekom"), NumaraBilgisi.bul("05051112233"))
        assertEquals(NumaraBilgisi.Bilgi(NumaraBilgisi.Tur.SABIT, "Ankara"), NumaraBilgisi.bul("0312 555 14 07"))
        assertEquals(NumaraBilgisi.Bilgi(NumaraBilgisi.Tur.KURUMSAL, "0850"), NumaraBilgisi.bul("0850 222 33 44"))
        assertEquals(NumaraBilgisi.Bilgi(NumaraBilgisi.Tur.KURUMSAL, "444"), NumaraBilgisi.bul("444 0 444"))
        assertEquals(NumaraBilgisi.Bilgi(NumaraBilgisi.Tur.UCRETSIZ), NumaraBilgisi.bul("0800 211 00 00"))
        assertEquals(NumaraBilgisi.Bilgi(NumaraBilgisi.Tur.YURT_DISI, "DE"), NumaraBilgisi.bul("+49 151 23456789"))
        assertNull(NumaraBilgisi.bul("112"))
    }

    @Test fun yuzustuAlgilama() {
        assertTrue(ZilYardimcisi.yuzustuMu(0.3f, -0.5f, -9.7f))
        assertFalse(ZilYardimcisi.yuzustuMu(0f, 0f, 9.8f))
        assertFalse(ZilYardimcisi.yuzustuMu(6f, 0f, -7f))
    }

    @Test fun sessizSaatAraligi() {
        val pzt23 = java.time.LocalDateTime.of(2026, 12, 7, 23, 30) // Pazartesi
        val sal07 = java.time.LocalDateTime.of(2026, 12, 8, 7, 59)
        val sal08 = java.time.LocalDateTime.of(2026, 12, 8, 8, 0)
        assertTrue(AramaKurallari.sessizSaatte(pzt23, true, 23 * 60, 8 * 60, 127))
        assertTrue(AramaKurallari.sessizSaatte(sal07, true, 23 * 60, 8 * 60, 127))
        assertFalse(AramaKurallari.sessizSaatte(sal08, true, 23 * 60, 8 * 60, 127))
        assertFalse(AramaKurallari.sessizSaatte(pzt23, false, 23 * 60, 8 * 60, 127))
        // Yalnız Pazartesi seçili: Salı sabahı Pazartesi gecesinin devamı sayılır, Salı gecesi sayılmaz.
        assertTrue(AramaKurallari.sessizSaatte(sal07, true, 23 * 60, 8 * 60, 1))
        assertFalse(AramaKurallari.sessizSaatte(java.time.LocalDateTime.of(2026, 12, 8, 23, 30), true, 23 * 60, 8 * 60, 1))
        // Gün içi aralık.
        assertTrue(AramaKurallari.sessizSaatte(java.time.LocalDateTime.of(2026, 12, 7, 13, 0), true, 12 * 60, 14 * 60, 127))
    }

    @Test fun sessizSaatteKimlerCalar() {
        val s = { r: Boolean, o: Boolean, k: Int -> AramaKurallari.karar("05324182290", false, r, null, simdi, Eylem.CALSIN, Eylem.CALSIN,
            true, emptyList(), { false }, sessizSaatAktif = true, onemli = o, kimler = k) }
        assertNull(s(true, true, 0)); assertEquals(Neden.SESSIZ_SAAT, s(true, false, 0)?.neden)
        assertNull(s(true, false, 1)); assertEquals(Neden.SESSIZ_SAAT, s(false, false, 1)?.neden)
        assertEquals(Neden.SESSIZ_SAAT, s(true, true, 2)?.neden)
        // Tekrar arayan sessiz saatte de geçer.
        assertNull(AramaKurallari.karar("05324182290", false, false, simdi - 30_000, simdi, Eylem.CALSIN, Eylem.CALSIN,
            true, emptyList(), { false }, sessizSaatAktif = true, kimler = 2))
    }
}
