package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class GecmisAramasiTest {
    private fun kayit(kimlik: Long, numara: String = "", ad: String = "", zaman: Long = kimlik) =
        Kayit(numara, ad, KayitTuru.GELEN, zaman, 0, kimlik)

    private fun tara(
        sorgu: String, kaynak: List<Kayit>, rehber: List<Kisi> = emptyList(), konum: GecmisKonumu? = null,
        boyut: Int = 40,
    ): GecmisSayfasi =
        gecmisSayfasiAra(GecmisEslesmesi(sorgu, rehber), konum, dilimBoyutu = 240, sayfaBoyutu = boyut) { imlec ->
            kaynak.asSequence().filter {
                imlec == null || it.zaman < imlec.zaman || (it.zaman == imlec.zaman && it.kimlik!! < imlec.kimlik)
            }.take(240).toList()
        }

    @Test
    fun altiYuzdenEskiKayitIsimVeNumaraylaBulunur() {
        val eski = kayit(1, "+90 555 345 67 89")
        val kaynak = (640L downTo 2L).map { kayit(it, "123") } + eski
        val rehber = listOf(Kisi("Işıl Özkan", "05553456789"))
        assertEquals(listOf(eski), tara("isil ozkan", kaynak, rehber).kayitlar)
        assertEquals(listOf(eski), tara("345 67 89", kaynak).kayitlar)
    }

    @Test
    fun tarihEsitseKimlikSayfaSinirindaKayitKaybolmaz() {
        val kaynak = (5L downTo 1L).map { kayit(it, ad = "Deniz", zaman = 700) }
        val ilk = tara("deniz", kaynak, boyut = 2)
        val ikinci = tara("deniz", kaynak, konum = ilk.devam, boyut = 2)
        val son = tara("deniz", kaynak, konum = ikinci.devam, boyut = 2)
        assertEquals(kaynak, ilk.kayitlar + ikinci.kayitlar + son.kayitlar)
        assertNull(son.devam)
    }

    @Test
    fun ayniKimlikTekKezGosterilirVeBosSorguSaglayiciyaGitmez() {
        val kayit = kayit(1, ad = "Çağrı")
        assertEquals(listOf(kayit), tara("cagri", listOf(kayit, kayit)).kayitlar)
        val bos = gecmisSayfasiAra(GecmisEslesmesi(" ", emptyList()), null, 240, 40) {
            error("Boş sorgu sağlayıcıya gitmemeli")
        }
        assertEquals(emptyList<Kayit>(), bos.kayitlar)
        assertFalse(GecmisEslesmesi("deniz 7", emptyList()).eslesir(kayit(2, "7", "Deniz")))
    }
}
