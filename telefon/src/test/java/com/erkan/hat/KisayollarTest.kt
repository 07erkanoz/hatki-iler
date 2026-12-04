package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KisayollarTest {
    private val simdi = System.currentTimeMillis()
    private fun k(n: String, tur: KayitTuru, dk: Int) = Kayit(n, "", tur, simdi - dk * 60_000L, 30)

    @Test fun sonArananVeSikArananlarAyri() {
        val g = listOf(k("05321112233", KayitTuru.GIDEN, 1), k("05440000000", KayitTuru.GELEN, 2), k("05440000000", KayitTuru.GIDEN, 3),
            k("05321112233", KayitTuru.GELEN, 4), k("05321112233", KayitTuru.GELEN, 5), k("05550000000", KayitTuru.GELEN, 6))
        val (son, sik) = Kisayollar.secilenler(g)
        assertEquals("05321112233", son?.numara)
        assertEquals(listOf("05440000000", "05550000000"), sik.map { it.numara })
    }

    @Test fun donulmemisCevapsiz() {
        val g = listOf(k("05440000000", KayitTuru.CEVAPSIZ, 1), k("05321112233", KayitTuru.GIDEN, 2), k("05321112233", KayitTuru.CEVAPSIZ, 3))
        assertEquals("05440000000", Kisayollar.sonCevapsiz(g)?.numara)
        assertNull(Kisayollar.sonCevapsiz(listOf(k("05321112233", KayitTuru.GIDEN, 1), k("05321112233", KayitTuru.CEVAPSIZ, 3))))
    }
}
