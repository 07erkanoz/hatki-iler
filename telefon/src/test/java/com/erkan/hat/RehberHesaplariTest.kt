package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Test

class RehberHesaplariTest {
    private data class S(val kisi: Long, val no: String, val tur: String?, val ad: String?)
    private fun suz(l: List<S>, gizli: Set<String>) = RehberHesaplari.suz(l, gizli, { it.kisi }, { it.tur }, { it.ad }).map { it.no }

    private val l = listOf(
        S(1, "a-samsung", "com.osp.app.signin", "k@s"),
        S(1, "a-is", "com.google", "is@g"),           // aynı kişi, kapalı hesapta ek numara
        S(2, "b-is", "com.google", "is@g"),           // yalnız kapalı hesapta
        S(2, "b-wa", "com.whatsapp", "WhatsApp"),     // mesajlaşma kaydı kişiyi tek başına göstermez
        S(3, "c-kisisel", "com.google", "kisisel@g"),
        S(3, "c-wa", "com.whatsapp", "WhatsApp"),     // açık hesaptaki kişinin mesajlaşma kaydı kalır
        S(4, "d-cihaz", null, null),
    )

    @Test fun hepsiAcikkenDegismez() = assertEquals(l.map { it.no }, suz(l, emptySet()))

    @Test fun kapaliHesapAtilir() = assertEquals(listOf("a-samsung", "c-kisisel", "c-wa", "d-cihaz"), suz(l, setOf("com.google|is@g")))

    @Test fun cihazHesabiKapatilabilir() = assertEquals(listOf("a-samsung", "a-is", "b-is", "b-wa", "c-kisisel", "c-wa"), suz(l, setOf("|")))

    @Test fun meetKaydiMesajlasmaSayilir() {
        assertEquals(true, KisiKaydi.mesajlasma("com.google.android.apps.tachyon"))
        assertEquals(false, KisiKaydi.mesajlasma("com.google"))
    }
}
