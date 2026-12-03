package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SikArananlarTest {
    private val simdi = 100L * 24 * 3600 * 1000
    private fun k(no: String, gunOnce: Int) = Kayit(no, "", KayitTuru.GIDEN, simdi - gunOnce * 24L * 3600 * 1000, 30)
    private val gecmis = listOf(k("05321112233", 1), k("05321112233", 2), k("05321112233", 3), k("05445556677", 1))

    @Test fun enCokArananOnde() {
        val l = sikArananlar(gecmis, emptyMap(), 90, 10, simdi)
        assertEquals("05321112233", l.first().first.numara)
        assertEquals(3, l.first().second)
    }

    @Test fun kaldirilanListedenCikar() {
        val gizli = mapOf(numaraAnahtari("05321112233") to simdi)
        assertTrue(sikArananlar(gecmis, gizli, 90, 10, simdi).none { it.first.numara == "05321112233" })
    }

    @Test fun kaldirildiktanSonraArananYalnizYeniGorusmelerleSayilir() {
        val gizli = mapOf(numaraAnahtari("05321112233") to simdi - 2L * 24 * 3600 * 1000 - 1)
        val l = sikArananlar(gecmis, gizli, 90, 10, simdi)
        assertEquals(2, l.first { it.first.numara == "05321112233" }.second)
    }
}
