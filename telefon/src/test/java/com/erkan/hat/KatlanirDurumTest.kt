package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Test

class KatlanirDurumTest {
    @Test
    fun kapakEkraniNormalDurus() {
        assertEquals(EkranDurusu.NORMAL, katlanirDurusHesapla(360, yariAcik = false, yatayMentese = false, dikeyMentese = false))
    }

    @Test
    fun acikFoldGenisDurus() {
        assertEquals(EkranDurusu.GENIS, katlanirDurusHesapla(720, yariAcik = false, yatayMentese = false, dikeyMentese = false))
    }

    @Test
    fun yatayYariAcikFlexMasaustu() {
        assertEquals(EkranDurusu.MASAUSTU, katlanirDurusHesapla(720, yariAcik = true, yatayMentese = true, dikeyMentese = false))
    }

    @Test
    fun dikeyYariAcikKitapDurusu() {
        assertEquals(EkranDurusu.KITAP, katlanirDurusHesapla(720, yariAcik = true, yatayMentese = false, dikeyMentese = true))
    }
}
