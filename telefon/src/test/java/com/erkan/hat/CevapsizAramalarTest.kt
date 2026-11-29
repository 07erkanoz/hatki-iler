package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CevapsizAramalarTest {
    @Test
    fun ayniNumaraTekrarOlarakGruplanirVeFarkliNumaraAyrilir() {
        val a = CevapsizKayit(3, "+905550000000", 300)
        val b = CevapsizKayit(2, "0555 000 00 00", 200, a.numaraKimligi)
        val c = CevapsizKayit(1, "05551111111", 100)
        assertEquals(listOf(listOf(a, b), listOf(c)), cevapsizArayanlar(listOf(a, c, b)))
    }

    @Test
    fun gizliKayitlarTekKisiGibiGruplanmaz() {
        val a = CevapsizKayit(2, null, 200)
        val b = CevapsizKayit(1, null, 100)
        assertEquals(listOf(listOf(a), listOf(b)), cevapsizArayanlar(listOf(a, b)))
    }

    @Test
    fun saglayiciYetismediyseAyrintilarDogrulanmaz() {
        val eski = CevapsizKayit(1, "05550000000", 100)
        assertNull(dogrulanmisCevapsizlar(listOf(eski), 2, null))
        assertNull(dogrulanmisCevapsizlar(listOf(eski), 1, 2))
    }

    @Test
    fun eskiYayinDahaYeniKaydiKapsamaz() {
        val eski = CevapsizKayit(1, "05550000000", 100)
        val yeni = CevapsizKayit(2, "05551111111", 200)
        assertNull(dogrulanmisCevapsizlar(listOf(eski, yeni), 1, eski.kimlik))
        assertEquals(listOf(yeni, eski), dogrulanmisCevapsizlar(listOf(eski, yeni, yeni), 2, yeni.kimlik))
    }

    @Test
    fun guncelKayitUriIleSayacFarkiGuvenleCozulur() {
        val yeni = CevapsizKayit(5, "05551111111", 500)
        assertEquals(listOf(yeni), dogrulanmisCevapsizlar(listOf(yeni), 3, yeni.kimlik))
    }

    @Test
    fun uriOlmadanEskiSayacIcinOkunandanSonraYazilmisKayitGerekir() {
        val yeni = CevapsizKayit(5, "05551111111", 500, degisiklikZamani = 4_500)
        assertEquals(listOf(yeni), dogrulanmisCevapsizlar(listOf(yeni), 3, null, 4, 5_000))
        assertNull(dogrulanmisCevapsizlar(listOf(yeni), 3, null, 4, 8_000))
        assertNull(dogrulanmisCevapsizlar(listOf(yeni), 3, null, 5, 5_000))
    }
}
