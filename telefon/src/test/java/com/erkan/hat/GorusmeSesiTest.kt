package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GorusmeSesiTest {
    private val ahize = SesCikisi("ahize", SesTuru.AHIZE)
    private val hoparlor = SesCikisi("hoparlor", SesTuru.HOPARLOR)
    private val kulaklik = SesCikisi("kulaklik", SesTuru.BLUETOOTH, "Kulaklık")
    private val denetim = SesCikisiDenetimi().apply {
        seceneklerGeldi(listOf(ahize, hoparlor, kulaklik))
        etkinGeldi(ahize)
    }

    @Test
    fun secimTelecomOnaylayanaKadarEskiCikisGosterilir() {
        assertNotNull(denetim.iste(kulaklik.kimlik, elle = true))
        assertEquals(ahize, denetim.durum.etkin)
        assertEquals(kulaklik, denetim.durum.bekleyen)
        denetim.etkinGeldi(kulaklik)
        assertEquals(kulaklik, denetim.durum.etkin)
        assertNull(denetim.durum.bekleyen)
    }

    @Test
    fun gecikenRetYeniIstegiVeGercekSesiDegistirmez() {
        val eski = checkNotNull(denetim.iste(kulaklik.kimlik, elle = true))
        val yeni = checkNotNull(denetim.iste(hoparlor.kimlik, elle = true))
        denetim.reddedildi(eski)
        assertEquals(hoparlor, denetim.durum.bekleyen)
        denetim.reddedildi(yeni)
        assertTrue(denetim.durum.hata)
        assertNull(denetim.durum.bekleyen)
        assertEquals(ahize, denetim.durum.etkin)
    }

    @Test
    fun kopanBluetoothSecenektenDuserVeTelecomDogrulayincaAhizeGosterilir() {
        denetim.etkinGeldi(kulaklik)
        denetim.seceneklerGeldi(listOf(ahize, hoparlor))
        assertNull(denetim.durum.etkin)
        assertNull(denetim.iste(kulaklik.kimlik, elle = true))
        denetim.etkinGeldi(ahize)
        assertEquals(ahize, denetim.durum.etkin)
    }

    @Test
    fun elleSecimOtomatikHoparloruOturumBiteneKadarDurdurur() {
        assertEquals(hoparlor, denetim.otomatikHedef(uzak = true))
        assertNull(denetim.iste(ahize.kimlik, elle = true))
        assertNull(denetim.otomatikHedef(uzak = true))
        denetim.sifirla()
        denetim.seceneklerGeldi(listOf(ahize, hoparlor))
        denetim.etkinGeldi(ahize)
        assertEquals(hoparlor, denetim.otomatikHedef(uzak = true))
        denetim.etkinGeldi(kulaklik)
        assertNull(denetim.otomatikHedef(uzak = true))
    }

    @Test
    fun karartmaYalnizAktifAhizeVeGuvenilirDurustaCalisir() {
        assertTrue(yakinlikGerekli(true, SesTuru.AHIZE, TelefonDurusu.NORMAL, true))
        assertTrue(yakinlikGerekli(true, SesTuru.AHIZE, TelefonDurusu.KAPAK, true))
        assertFalse(yakinlikGerekli(false, SesTuru.AHIZE, TelefonDurusu.NORMAL, true))
        assertFalse(yakinlikGerekli(true, SesTuru.AHIZE, TelefonDurusu.ACIK, true))
        assertFalse(yakinlikGerekli(true, SesTuru.AHIZE, TelefonDurusu.BILINMIYOR, true))
        assertFalse(yakinlikGerekli(true, SesTuru.AHIZE, TelefonDurusu.NORMAL, false))
        for (cikis in listOf(null, SesTuru.BLUETOOTH, SesTuru.KABLOLU, SesTuru.HOPARLOR)) {
            assertFalse(yakinlikGerekli(true, cikis, TelefonDurusu.NORMAL, true))
        }
    }

    @Test
    fun ekranBoyutuVeMenteseDurusu() {
        assertEquals(TelefonDurusu.KAPAK, telefonDurusu(360, menteseVar = true, aci = 0f))
        // Flip'in açık iç ekranı ve Fold kapağı (açı gelmese de) kulağa götürülür.
        assertEquals(TelefonDurusu.NORMAL, telefonDurusu(400, menteseVar = true, aci = 170f))
        assertEquals(TelefonDurusu.NORMAL, telefonDurusu(360, menteseVar = true, aci = null))
        assertEquals(TelefonDurusu.NORMAL, telefonDurusu(360, menteseVar = false, aci = null))
        // Fold'un iç ekranı (bölünmüş olsa da ekranın kendisi büyük) kararmaz.
        assertEquals(TelefonDurusu.ACIK, telefonDurusu(650, menteseVar = true, aci = 180f))
        assertEquals(TelefonDurusu.ACIK, telefonDurusu(650, menteseVar = false, aci = null))
        assertEquals(TelefonDurusu.BILINMIYOR, telefonDurusu(0, menteseVar = false, aci = null))
    }
}
