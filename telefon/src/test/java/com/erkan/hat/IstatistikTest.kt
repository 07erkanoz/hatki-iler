package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class IstatistikTest {
    @Test fun donemBasi() {
        assertEquals(LocalDate.of(2026, 12, 1), Istatistik.donemBasi(1, LocalDate.of(2026, 12, 4)))
        assertEquals(LocalDate.of(2026, 11, 15), Istatistik.donemBasi(15, LocalDate.of(2026, 12, 4)))
        assertEquals(LocalDate.of(2026, 12, 4), Istatistik.donemBasi(4, LocalDate.of(2026, 12, 4)))
        assertEquals(LocalDate.of(2027, 2, 28), Istatistik.donemBasi(28, LocalDate.of(2027, 3, 1)))
    }

    @Test fun gidenDakikaYukariYuvarlanir() {
        val l = listOf(
            Istatistik.Satir("1", "", KayitTuru.GIDEN, 100, 61, "a"),
            Istatistik.Satir("1", "", KayitTuru.GIDEN, 100, 30, "a"),
            Istatistik.Satir("1", "", KayitTuru.GELEN, 100, 600, "a"),
            Istatistik.Satir("1", "", KayitTuru.GIDEN, 100, 600, "b"),
            Istatistik.Satir("1", "", KayitTuru.GIDEN, 50, 600, "a"),
        )
        assertEquals(3, Istatistik.gidenDakika(l, "a", 100))
    }

    @Test fun enCokKonusulan() {
        val l = listOf(
            Istatistik.Satir("05321112233", "", KayitTuru.GIDEN, 1, 100, null),
            Istatistik.Satir("+905321112233", "", KayitTuru.GELEN, 2, 50, null),
            Istatistik.Satir("05440000000", "", KayitTuru.GIDEN, 3, 120, null),
            Istatistik.Satir("05440000000", "", KayitTuru.CEVAPSIZ, 4, 0, null),
        )
        val o = Istatistik.ozet(l) { if (it.endsWith("2233")) "Ayşe" else null }
        assertEquals(270, o.toplamSure); assertEquals(4, o.arama); assertEquals(1, o.cevapsiz)
        assertEquals("Ayşe", o.enCok.first().ad); assertEquals(150, o.enCok.first().sure)
    }
}
