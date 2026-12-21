package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsappSatirlariTest {
    private val M = "vnd.android.cursor.item/vnd.com.whatsapp.profile"
    private val S = "vnd.android.cursor.item/vnd.com.whatsapp.voip.call"
    private val G = "vnd.android.cursor.item/vnd.com.whatsapp.video.call"
    private fun s(id: Long, tur: String, veri: String, ham: Long = 1, ozet: String = "") = Kisiler.WaSatiri(id, tur, veri, ozet, ham)

    @Test fun numaraliVeriEslesir() {
        val l = listOf(s(1, M, "905365622176@s.whatsapp.net"), s(2, S, "905365622176@s.whatsapp.net"),
            s(3, G, "905365622176@s.whatsapp.net"))
        assertEquals(setOf("mesaj", "sesli", "goruntulu"), Kisiler.waSec(l, emptyMap(), "+905365622176").keys)
        assertEquals(emptySet<String>(), Kisiler.waSec(l, emptyMap(), "05320000000").keys)
    }

    @Test fun gizliKimlikteNumaraHamKisidenAnlasilir() {
        val l = listOf(s(1, M, "123456789012345@lid", ham = 7), s(2, S, "123456789012345@lid", ham = 7),
            s(3, M, "998877665544332@lid", ham = 8))
        val tel = mapOf(7L to listOf("+90 536 562 21 76"), 8L to listOf("0532 111 22 33"))
        val sonuc = Kisiler.waSec(l, tel, "05365622176")
        assertEquals(setOf("mesaj", "sesli"), sonuc.keys)
        assertEquals(1L, sonuc["mesaj"]?.id)
        assertEquals(3L, Kisiler.waSec(l, tel, "+905321112233")["mesaj"]?.id)
    }

    @Test fun gizliKimliktOzetYazisindanAnlasilir() {
        val l = listOf(s(1, S, "1234@lid", ozet = "Sesli arama +90 536 562 21 76"))
        assertEquals(setOf("sesli"), Kisiler.waSec(l, emptyMap(), "05365622176").keys)
        assertEquals(emptySet<String>(), Kisiler.waSec(l, emptyMap(), "05320000000").keys)
    }

    @Test fun ipucuYoksaYalnizTekKayittaKabul() {
        val tek = listOf(s(1, M, "1234@lid", ham = 5), s(2, G, "1234@lid", ham = 5))
        assertEquals(setOf("mesaj", "goruntulu"), Kisiler.waSec(tek, emptyMap(), "05365622176").keys)
        val iki = tek + s(3, S, "5678@lid", ham = 6)
        assertEquals(emptySet<String>(), Kisiler.waSec(iki, emptyMap(), "05365622176").keys)
    }
}
