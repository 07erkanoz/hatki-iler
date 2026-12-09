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

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, sdk = [35])
class KiraTusIstegiTest {
    @Test fun tusTakiminaVerilenNumaraArandigindaEkstraEklenir() {
        val i = android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:05324182218"))
            .putExtra("tr.kiratakip.KAYNAK", "kira-takip").putExtra("tr.kiratakip.KID", 12).putExtra("tr.kiratakip.AD", "Tunay Pala")
        KiraTakip.numaraIstegi(i)
        assertNull(KiraTakip.aramaEkstrasi("05449999999"))
        val b = KiraTakip.aramaEkstrasi("+90 532 418 22 18")!!
        assertEquals(12, KiraTakip.ekstralardan(b)!!.kid)
        assertNull(KiraTakip.aramaEkstrasi("05324182218"))
    }

    @Test fun kiraciYokkenDurumMetni() {
        val simdi = 10L * 24 * 3600_000
        assertEquals("Kira ayarları: bilgi açık, not açık, günlük kapalı · oturum var · özette 152 kiracı, 3 sa önce yenilendi (numara özette yok)",
            KiraTakip.durumMetni(true, true, false, true, 152, simdi - 3 * 3600_000, "", 0, simdi))
        assertEquals("Kira ayarları: bilgi kapalı, not açık, günlük kapalı · oturum yok (Kira'da giriş gerekli) · özet hiç yazılmamış (Kira'yı açın)" +
            " · son yenileme hatası 5 dk önce: ApiException: 401",
            KiraTakip.durumMetni(false, true, false, false, -1, 0, "ApiException: 401", simdi - 5 * 60_000, simdi))
        assertEquals("Kira ayarları: bilgi kapalı, not kapalı, günlük kapalı · üçü de kapalı, Kira hiçbir şey vermez · oturum var · özet boş, 0 kiracı, 4 gün önce",
            KiraTakip.durumMetni(false, false, false, true, 0, simdi - 4 * 24 * 3600_000, "", 0, simdi))
    }

    @Test fun eskiKiradaDurumBilinmez() {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        // Sağlayıcı yok: sorgu null döner.
        assertEquals("Kira cevap vermedi", KiraTakip.durum(c))
    }
}
