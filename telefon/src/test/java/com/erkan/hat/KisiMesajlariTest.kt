package com.erkan.hat

import com.erkan.hat.ui.dogumGunuYazisi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KisiMesajlariTest {
    private val gun = 24L * 60 * 60 * 1000

    @Test fun ayniMesajBirKezTutulurEskilerAtilir() {
        val simdi = 100 * gun
        val a = WaMesaji("Ayşe", "selam", simdi - 1000)
        val eski = WaMesaji("Ayşe", "eski", simdi - 31 * gun)
        val l = WhatsappMesajlari.birlestir(listOf(a, eski), listOf(a, WaMesaji("Ayşe", "naber", simdi)), simdi)
        assertEquals(listOf("naber", "selam"), l.map { it.metin })
    }

    @Test fun gonderenRehberAdiylaYaDaNumarayla() {
        assertTrue(WhatsappMesajlari.eslesir("ayşe yılmaz ", "05324182290", "Ayşe Yılmaz"))
        assertTrue(WhatsappMesajlari.eslesir("+90 532 418 22 90", "05324182290", null))
        assertFalse(WhatsappMesajlari.eslesir("Ayşe", "05324182290", "Ayşe Yılmaz"))
        assertFalse(WhatsappMesajlari.eslesir("+90 532 000 00 00", "05324182290", null))
        assertFalse(WhatsappMesajlari.eslesir("", "05324182290", ""))
    }

    @Test fun grupAdindanSayiAtilir() {
        assertEquals("Aile", WhatsappMesajlari.grupAdi("Aile (3 mesaj)"))
        assertEquals("İş", WhatsappMesajlari.grupAdi("İş"))
        assertNull(WhatsappMesajlari.grupAdi(" "))
    }

    @Test fun dogumGunuOkunurYazilir() {
        val tr = java.util.Locale.forLanguageTag("tr")
        assertEquals("14 Mart 1988", dogumGunuYazisi("1988-03-14", tr))
        assertEquals("14 Mart", dogumGunuYazisi("--03-14", tr))
        assertEquals("bilinmiyor", dogumGunuYazisi("bilinmiyor", tr))
    }
}
