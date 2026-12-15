package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Folio müvekkili ile rehberdeki ad: öneri gücü (adlar uydurmadır). */
class FolioEslestirmeTest {
    private val e = setOf("tersane", "usta")

    private fun kisi(id: Long, ad: String) = RehberKisisi(id, ad, listOf(Kisi(ad, "0532000000$id", id)))

    @Test fun `rehberdeki ad muvekkilin butun adini iceriyorsa guclu`() {
        assertEquals(100, FolioEslestirme.puan("AYLA TAŞ", false, "Ayla Taş Tersane", e))
        assertEquals(100, FolioEslestirme.puan("AYLA TAŞ", false, "ayla tas", e))
    }

    @Test fun `ad ve soyad tutuyorsa ikinci ad olsa da guclu`() {
        assertEquals(100, FolioEslestirme.puan("MEHMET ALİ YILDIZ", false, "Mehmet Yıldız", e))
    }

    @Test fun `yalniz ad tutuyorsa zayif, baska soyad varsa daha zayif`() {
        assertEquals(50, FolioEslestirme.puan("RECEP ALTIN", false, "Recep Tersane", e))
        assertEquals(50, FolioEslestirme.puan("RECEP ALTIN", false, "Recep", e))
        assertEquals(20, FolioEslestirme.puan("RECEP ALTIN", false, "Recep Yılmaz", e))
        assertNull(FolioEslestirme.puan("RECEP ALTIN", false, "Ayla Taş", e))
    }

    @Test fun `kurum ayirt eden sozcukleriyle`() {
        assertEquals(100, FolioEslestirme.puan("DENİZ LOJİSTİK A.Ş.", true, "Deniz Lojistik Muhasebe", e))
        assertNull(FolioEslestirme.puan("DENİZ LOJİSTİK A.Ş.", true, "Deniz Kaya", e))
    }

    @Test fun `rehberde cok gecen sozcuk etiket sayilir`() {
        val l = listOf(kisi(1, "Ali Tersane"), kisi(2, "Veli Tersane"), kisi(3, "Can Tersane"), kisi(4, "Ayla Taş"))
        assertTrue("tersane" in FolioEslestirme.etiketler(l))
        assertTrue("tas" !in FolioEslestirme.etiketler(l))
    }

    @Test fun `oneriler gucluyu one alir, reddedileni atlar, en cok ucer`() {
        val m = Eslesmemis("ad:recep altin", "RECEP ALTIN")
        val l = listOf(kisi(1, "Recep Tersane"), kisi(2, "Recep Usta"), kisi(3, "Recep Altın"), kisi(4, "Recep Yılmaz"),
            kisi(5, "Recep Kaya"))
        val o = FolioEslestirme.oneriler(m, l, e) { if (it.kisiId == 4L) 3 else 0 }
        assertEquals(listOf(3L, 1L, 2L), o.map { it.kisi.kisiId })
        assertEquals(OneriGucu.GUCLU, o.first().guc)
        val r = FolioEslestirme.oneriler(m, l, e, reddedilen = setOf(3L)) { if (it.kisiId == 4L) 3 else 0 }
        assertEquals(listOf(1L, 2L, 4L), r.map { it.kisi.kisiId })
    }

    @Test fun `ayni kisinin numaralari bir arada`() {
        val r = FolioEslestirme.kisilereTopla(listOf(Kisi("Ayla Taş", "0532 418 22 61", 7), Kisi("Ayla Taş", "+905324182261", 7),
            Kisi("Ayla Taş", "0232 441 09 90", 7), Kisi("Numara", "0555", 0)))
        assertEquals(1, r.size)
        assertEquals(2, r.single().numaralar.size)
    }

    @Test fun `katlama ve sozcukler duzenli ifadesiz`() {
        assertEquals("ayla tas tersane", FolioEslestirme.katla("  AYLA   TAŞ\tTersane "))
        assertEquals("ismail cicek", FolioEslestirme.katla("İSMAİL ÇİÇEK"))
        assertEquals(listOf("deniz", "lojistik"), FolioEslestirme.sozcukler("DENİZ LOJİSTİK A.Ş."))
        assertEquals(listOf("mehmet", "ali"), FolioEslestirme.sozcukler("Mehmet-Ali (x)"))
    }
}
