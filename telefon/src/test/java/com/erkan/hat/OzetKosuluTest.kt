package com.erkan.hat

import android.telecom.DisconnectCause
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OzetKosuluTest {
    private val herZaman = 0
    private val basarisizda = 1
    private val kapali = 2

    @Test fun reddedilenGelenAramadaOzetCikmaz() {
        assertFalse(ozetGosterilsin(basarisizda, giden = false, baglandi = false, nedenKodu = DisconnectCause.REJECTED))
        assertFalse(ozetGosterilsin(herZaman, giden = false, baglandi = false, nedenKodu = DisconnectCause.REJECTED))
    }

    @Test fun cevapsizGelenAramadaBasarisizdaCikmaz() {
        assertFalse(ozetGosterilsin(basarisizda, giden = false, baglandi = false, nedenKodu = DisconnectCause.MISSED))
    }

    @Test fun baglanamayanGidenAramadaBasarisizdaCikar() {
        assertTrue(ozetGosterilsin(basarisizda, giden = true, baglandi = false, nedenKodu = DisconnectCause.BUSY))
        assertTrue(ozetGosterilsin(basarisizda, giden = true, baglandi = false, nedenKodu = DisconnectCause.REMOTE))
    }

    @Test fun vazgecilenGidenAramadaCikmaz() {
        assertFalse(ozetGosterilsin(basarisizda, giden = true, baglandi = false, nedenKodu = DisconnectCause.LOCAL))
        assertFalse(ozetGosterilsin(herZaman, giden = true, baglandi = false, nedenKodu = DisconnectCause.CANCELED))
    }

    @Test fun gorusmeSonrasiHerZamandaCikarBasarisizdaCikmaz() {
        assertTrue(ozetGosterilsin(herZaman, giden = false, baglandi = true, nedenKodu = DisconnectCause.LOCAL))
        assertFalse(ozetGosterilsin(basarisizda, giden = true, baglandi = true, nedenKodu = DisconnectCause.REMOTE))
        assertFalse(ozetGosterilsin(kapali, giden = true, baglandi = false, nedenKodu = DisconnectCause.BUSY))
    }

    @Test fun birSaniyedenKisaBagliGorusmeBasarisizSayilmaz() {
        assertFalse(ozetGosterilsin(basarisizda, giden = true, baglandi = true, nedenKodu = DisconnectCause.REMOTE))
    }
}
