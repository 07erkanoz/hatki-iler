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
        assertFalse(ozetGosterilsin(basarisizda, giden = false, sureSn = 0, nedenKodu = DisconnectCause.REJECTED))
        assertFalse(ozetGosterilsin(herZaman, giden = false, sureSn = 0, nedenKodu = DisconnectCause.REJECTED))
    }

    @Test fun cevapsizGelenAramadaBasarisizdaCikmaz() {
        assertFalse(ozetGosterilsin(basarisizda, giden = false, sureSn = 0, nedenKodu = DisconnectCause.MISSED))
    }

    @Test fun baglanamayanGidenAramadaBasarisizdaCikar() {
        assertTrue(ozetGosterilsin(basarisizda, giden = true, sureSn = 0, nedenKodu = DisconnectCause.BUSY))
        assertTrue(ozetGosterilsin(basarisizda, giden = true, sureSn = 0, nedenKodu = DisconnectCause.REMOTE))
    }

    @Test fun vazgecilenGidenAramadaCikmaz() {
        assertFalse(ozetGosterilsin(basarisizda, giden = true, sureSn = 0, nedenKodu = DisconnectCause.LOCAL))
        assertFalse(ozetGosterilsin(herZaman, giden = true, sureSn = 0, nedenKodu = DisconnectCause.CANCELED))
    }

    @Test fun gorusmeSonrasiHerZamandaCikarBasarisizdaCikmaz() {
        assertTrue(ozetGosterilsin(herZaman, giden = false, sureSn = 42, nedenKodu = DisconnectCause.LOCAL))
        assertFalse(ozetGosterilsin(basarisizda, giden = true, sureSn = 42, nedenKodu = DisconnectCause.REMOTE))
        assertFalse(ozetGosterilsin(kapali, giden = true, sureSn = 0, nedenKodu = DisconnectCause.BUSY))
    }
}
