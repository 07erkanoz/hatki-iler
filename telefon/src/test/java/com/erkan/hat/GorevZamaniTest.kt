package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class GorevZamaniTest {
    private val z = ZoneId.of("Europe/Istanbul")
    private fun an(sa: Int, dk: Int) = ZonedDateTime.of(2026, 12, 3, sa, dk, 0, 0, z)

    @Test fun birSaatSonra() = assertEquals(an(15, 12), gorevZamani(GorevSuresi.BIR_SAAT, an(14, 12)))
    @Test fun buAksamHenuzGecmediyse() = assertEquals(an(20, 0), gorevZamani(GorevSuresi.BU_AKSAM, an(14, 12)))
    @Test fun buAksamGectiyseYarinAksam() = assertEquals(an(20, 0).plusDays(1), gorevZamani(GorevSuresi.BU_AKSAM, an(19, 45)))
    @Test fun yarinSabah() = assertEquals(an(10, 0).plusDays(1), gorevZamani(GorevSuresi.YARIN_SABAH, an(23, 59)))
}
