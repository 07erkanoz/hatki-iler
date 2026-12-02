package com.erkan.hat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Geri aranan cevapsız kırmızı kalmaz. */
class CevapsizDonusTest {
    private fun k(tur: KayitTuru, zaman: Long, numara: String = "05447428205") = Kayit(numara, "", tur, zaman, 0)

    @Test fun geriAraninca() {
        val cevapsiz = k(KayitTuru.CEVAPSIZ, 100)
        val gecmis = listOf(k(KayitTuru.GIDEN, 200, "+905447428205"), cevapsiz)
        assertFalse(donulmemisCevapsiz(cevapsiz, sonTemaslar(gecmis)))
    }

    @Test fun oKisiTekrarArayipKonusulunca() {
        val cevapsiz = k(KayitTuru.CEVAPSIZ, 100)
        assertFalse(donulmemisCevapsiz(cevapsiz, sonTemaslar(listOf(k(KayitTuru.GELEN, 150), cevapsiz))))
    }

    @Test fun donulmediyseKirmizi() {
        val cevapsiz = k(KayitTuru.CEVAPSIZ, 300)
        // Önceki konuşma ve başka numarayı geri arama saymaz.
        val gecmis = listOf(cevapsiz, k(KayitTuru.GIDEN, 400, "05321112233"), k(KayitTuru.GIDEN, 200))
        assertTrue(donulmemisCevapsiz(cevapsiz, sonTemaslar(gecmis)))
        assertTrue(donulmemisCevapsiz(cevapsiz, sonTemaslar(listOf(cevapsiz, k(KayitTuru.REDDEDILEN, 500)))))
    }
}
