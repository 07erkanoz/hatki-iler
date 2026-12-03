package com.erkan.hat.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DogumGunuTest {
    private val bugun = LocalDate.of(2026, 12, 3)

    @Test fun yilliTarihtenKalanGun() {
        assertEquals(9, dogumGunuKalan("1990-12-12", bugun).first)
    }

    @Test fun yilsizTarih() {
        assertEquals(0, dogumGunuKalan("--12-03", bugun).first)
    }

    @Test fun yilBasinaSarar() {
        assertEquals(29, dogumGunuKalan("1985-01-01", bugun).first)
    }

    @Test fun otuzGundenUzaksaYok() {
        assertNull(dogumGunuKalan("1990-03-15", bugun).first)
    }

    @Test fun bozukTarihYok() {
        assertNull(dogumGunuKalan("dün", bugun).first)
    }
}
