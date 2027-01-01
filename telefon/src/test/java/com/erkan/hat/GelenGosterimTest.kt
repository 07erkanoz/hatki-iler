package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gelen aramanın gösterim kararı: 16 birleşimin hepsi ve ekran açılamazsa ikinci yol. */
class GelenGosterimTest {
    private fun yol(etkilesimli: Boolean, tamEkran: Boolean, ustte: Boolean, fsi: Boolean) =
        gelenYolu(GelenOrtami(etkilesimli, tamEkran, ustte, fsi))

    @Test fun telefonKullanilirkenYuzenPencereSecili() {
        assertEquals(GelenYolu.YUZER_KART, yol(true, false, ustte = true, fsi = true))
        assertEquals(GelenYolu.YUZER_KART, yol(true, false, ustte = true, fsi = false))
        // İzin yoksa tek yol Android'in bildirimi.
        assertEquals(GelenYolu.SISTEM_BILDIRIMI, yol(true, false, ustte = false, fsi = true))
        assertEquals(GelenYolu.SISTEM_BILDIRIMI, yol(true, false, ustte = false, fsi = false))
    }

    @Test fun telefonKullanilirkenTamEkranSecili() {
        // Samsung tam ekran bildirim iznini vermese de "üstte göster" ile ekran açılır (eski hata buydu).
        assertEquals(GelenYolu.EKRANI_AC, yol(true, true, ustte = true, fsi = false))
        assertEquals(GelenYolu.EKRANI_AC, yol(true, true, ustte = true, fsi = true))
        assertEquals(GelenYolu.EKRANI_AC, yol(true, true, ustte = false, fsi = true))
        assertEquals(GelenYolu.SISTEM_BILDIRIMI, yol(true, true, ustte = false, fsi = false))
    }

    @Test fun anaEkrandaYuzenPencereSeciliOlsaBileTamEkran() {
        fun ana(ustte: Boolean, fsi: Boolean) = gelenYolu(GelenOrtami(true, false, ustte, fsi, anaEkranda = true))
        assertEquals(GelenYolu.EKRANI_AC, ana(ustte = true, fsi = true))
        assertEquals(GelenYolu.EKRANI_AC, ana(ustte = true, fsi = false))
        assertEquals(GelenYolu.SISTEM_BILDIRIMI, ana(ustte = false, fsi = false))
        // Ekran engellenirse yine yüzer kart.
        assertEquals(GelenYolu.YUZER_KART, ekranAcilamadiysa(GelenOrtami(true, false, true, true, anaEkranda = true)))
        // Kilitliyken ana ekran bilgisi kararı değiştirmez.
        assertEquals(GelenYolu.SISTEM_TAM_EKRAN, gelenYolu(GelenOrtami(false, false, true, true, anaEkranda = true)))
    }

    @Test fun hatOndeykenHepTamEkran() {
        // Hat'ın kendi ekranı açıkken yüzen kart değil, tam ekran (izinlere ve tercihe bakılmaz).
        for (t in listOf(true, false)) for (u in listOf(true, false)) for (f in listOf(true, false))
            assertEquals(GelenYolu.EKRANI_AC, gelenYolu(GelenOrtami(true, t, u, f, hatOnde = true)))
        // Kilitliyken karar değişmez.
        assertEquals(GelenYolu.SISTEM_TAM_EKRAN, gelenYolu(GelenOrtami(false, false, true, true, hatOnde = true)))
    }

    @Test fun kuralSessizseYalnizBildirim() {
        // Kuralla sessize alınan arama ekran açmaz; görüşme ekranı açıksa yine orada kart olur.
        for (e in listOf(true, false)) for (h in listOf(true, false))
            assertEquals(GelenYolu.SISTEM_BILDIRIMI, gelenYolu(GelenOrtami(e, true, true, true, hatOnde = h, kuralSessiz = true)))
        assertEquals(GelenYolu.EKRANDA, gelenYolu(GelenOrtami(true, true, true, true, cagriEkraniAcik = true, kuralSessiz = true)))
    }

    @Test fun gorusmeEkraniAcikkenHepEkranda() {
        // Kilit üstünde ya da ekran kulakta kararmışken de: Android'in bildirimi üstten düşmez.
        for (e in listOf(true, false)) for (t in listOf(true, false)) for (u in listOf(true, false)) for (f in listOf(true, false)) {
            val y = gelenYolu(GelenOrtami(e, t, u, f, cagriEkraniAcik = true))
            assertEquals(GelenYolu.EKRANDA, y)
            assertTrue(bildirimSessiz(y))
            assertFalse(sistemTamEkranAcsin(y))
        }
    }

    @Test fun kilitliyken() {
        for (tamEkran in listOf(true, false)) {
            assertEquals(GelenYolu.SISTEM_TAM_EKRAN, yol(false, tamEkran, ustte = true, fsi = true))
            assertEquals(GelenYolu.SISTEM_TAM_EKRAN, yol(false, tamEkran, ustte = false, fsi = true))
            // Tam ekran bildirim izni yoksa Hat ekranı kilit üstünde kendisi açar.
            assertEquals(GelenYolu.EKRANI_AC, yol(false, tamEkran, ustte = true, fsi = false))
            assertEquals(GelenYolu.SISTEM_BILDIRIMI, yol(false, tamEkran, ustte = false, fsi = false))
        }
    }

    @Test fun ekranAcilamazsaAndroidBildirimiSonYol() {
        assertEquals(GelenYolu.YUZER_KART, ekranAcilamadiysa(GelenOrtami(true, true, true, false)))
        assertEquals(GelenYolu.SISTEM_BILDIRIMI, ekranAcilamadiysa(GelenOrtami(true, true, false, true)))
        assertEquals(GelenYolu.SISTEM_TAM_EKRAN, ekranAcilamadiysa(GelenOrtami(false, false, true, true)))
        assertEquals(GelenYolu.SISTEM_BILDIRIMI, ekranAcilamadiysa(GelenOrtami(false, false, true, false)))
    }

    @Test fun calarkenEkrandanCikincaKartGelir() {
        // Ana ekran hareketi ya da geri: ekran nasıl açılmış olursa olsun yüzer kart, ekran yeniden açılmaz.
        for (t in listOf(true, false)) for (ana in listOf(true, false)) for (hat in listOf(true, false))
            assertEquals(GelenYolu.YUZER_KART, ekrandanCikinca(GelenOrtami(true, t, true, true, anaEkranda = ana, hatOnde = hat), true))
        assertEquals(GelenYolu.SISTEM_BILDIRIMI, ekrandanCikinca(GelenOrtami(true, true, false, true), true))
        // Kilit ekranına dönülürse Android'in tam ekranı.
        assertEquals(GelenYolu.SISTEM_TAM_EKRAN, ekrandanCikinca(GelenOrtami(false, true, true, true), true))
        // Ekran kapandıysa ya da arama ekranı geri geldiyse karar değişmez.
        assertEquals(null, ekrandanCikinca(GelenOrtami(false, true, true, true), false))
        assertEquals(null, ekrandanCikinca(GelenOrtami(true, true, true, true, cagriEkraniAcik = true), true))
        assertEquals(GelenYolu.SISTEM_BILDIRIMI, ekrandanCikinca(GelenOrtami(true, true, true, true, kuralSessiz = true), true))
    }

    @Test fun ikiPencereAyniAndaCikmaz() {
        // Hat'ın ekranı ya da kartı varken sistemin bildirimi üstten düşmez; yalnız sistem yollarında düşer.
        assertTrue(bildirimSessiz(GelenYolu.EKRANI_AC))
        assertTrue(bildirimSessiz(GelenYolu.YUZER_KART))
        assertFalse(bildirimSessiz(GelenYolu.SISTEM_TAM_EKRAN))
        assertFalse(bildirimSessiz(GelenYolu.SISTEM_BILDIRIMI))
        assertTrue(sistemTamEkranAcsin(GelenYolu.SISTEM_TAM_EKRAN))
        assertFalse(sistemTamEkranAcsin(GelenYolu.YUZER_KART))
    }
}
