package com.erkan.hat

import android.os.Bundle
import android.telecom.DisconnectCause
import android.telecom.TelecomManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, sdk = [35])
class KiraTakipTest {
    private fun ekstra(kaynak: String? = "kira-takip", kid: Int = 12) = Bundle().apply {
        putBundle(TelecomManager.EXTRA_OUTGOING_CALL_EXTRAS, Bundle().apply {
            kaynak?.let { putString("tr.kiratakip.KAYNAK", it) }
            putInt("tr.kiratakip.KID", kid); putInt("tr.kiratakip.MSID", 3)
            putString("tr.kiratakip.AD", "Tunay Pala"); putString("tr.kiratakip.MULK", "B13 · İşyeri")
            putString("tr.kiratakip.GECIKEN", "₺14.000")
        })
    }

    @Test fun kiradanBaslatilanAramadaKart() {
        val k = KiraTakip.ekstralardan(ekstra())!!
        assertEquals(12, k.kid); assertEquals(3, k.msid); assertEquals("Tunay Pala", k.ad); assertEquals("₺14.000", k.geciken)
    }

    @Test fun kaynakYoksaYaDaKidGecersizseKartYok() {
        assertNull(KiraTakip.ekstralardan(ekstra(kaynak = null)))
        assertNull(KiraTakip.ekstralardan(ekstra(kaynak = "baska")))
        assertNull(KiraTakip.ekstralardan(ekstra(kid = 0)))
        assertNull(KiraTakip.ekstralardan(null))
    }

    @Test fun bitisNedenleri() {
        assertEquals("normal", KiraTakip.bitisAdi(DisconnectCause.LOCAL, true))
        assertEquals("mesgul", KiraTakip.bitisAdi(DisconnectCause.BUSY, false))
        assertEquals("cevapsiz", KiraTakip.bitisAdi(DisconnectCause.MISSED, false))
        assertEquals("reddedildi", KiraTakip.bitisAdi(DisconnectCause.REJECTED, false))
        assertEquals("hata", KiraTakip.bitisAdi(DisconnectCause.ERROR, false))
    }

    @Test fun kiraYukluDegilseHicbirSeyYapilmaz() {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        assertEquals(false, KiraTakip.yuklu(c))
        assertEquals(emptyMap<String, KiraKarti>(), KiraTakip.sorgula(c, listOf("05324182218")))
    }
}
