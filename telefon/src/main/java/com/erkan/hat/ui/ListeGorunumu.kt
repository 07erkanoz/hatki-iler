package com.erkan.hat.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.R
import com.erkan.hat.Tercih

internal enum class ListeTuru(val baslik: Int, val anahtar: String) {
    REHBER(R.string.rehber, "rehber"), ARAMALAR(R.string.sekme_aramalar, "aramalar")
}

internal enum class ListeFontu(val baslik: Int) {
    SISTEM(R.string.liste_font_sistem), INTER(R.string.liste_font_inter), SERIF(R.string.liste_font_serif);

    val aile: FontFamily get() = when (this) {
        SISTEM -> FontFamily.Default
        INTER -> Manrope
        SERIF -> FontFamily.Serif
    }
}

internal enum class ListeBoyutu(val baslik: Int, val ad: Int, val ayrinti: Int) {
    KUCUK(R.string.liste_boyut_kucuk, 15, 13),
    NORMAL(R.string.liste_boyut_normal, 17, 14),
    BUYUK(R.string.liste_boyut_buyuk, 19, 15)
}

internal enum class ListeYogunlugu(val baslik: Int, val dikey: Int, val avatar: Int) {
    SIK(R.string.liste_yogun_sik, 7, 40),
    NORMAL(R.string.liste_yogun_normal, 11, 44),
    FERAH(R.string.liste_yogun_ferah, 16, 48)
}

internal data class ListeGorunumu(
    val font: ListeFontu = ListeFontu.SISTEM,
    val boyut: ListeBoyutu = ListeBoyutu.NORMAL,
    val yogunluk: ListeYogunlugu = ListeYogunlugu.NORMAL,
) {
    val dikeyBosluk get() = yogunluk.dikey.dp
    val avatarBoyutu get() = yogunluk.avatar.dp

    // Liste metni okunur olsun: ad orta kalınlıkta, ayrıntı normal; satır aralığı yazı boyunun ~1,35 katı.
    fun adStili(renk: Color = Renk.Metin): TextStyle =
        yazi(boyut.ad.sp, 500, renk, 0.sp).copy(fontFamily = font.aile, lineHeight = (boyut.ad * 1.35f).sp)

    fun ayrintiStili(renk: Color = Renk.Metin2): TextStyle =
        yazi(boyut.ayrinti.sp, 400, renk, 0.1.sp).copy(fontFamily = font.aile, lineHeight = (boyut.ayrinti * 1.4f).sp)

    fun kaydet(tur: ListeTuru) {
        Tercih.sayiYaz("liste_${tur.anahtar}_font", font.ordinal)
        Tercih.sayiYaz("liste_${tur.anahtar}_boyut", boyut.ordinal)
        Tercih.sayiYaz("liste_${tur.anahtar}_yogunluk", yogunluk.ordinal)
    }

    companion object {
        fun oku(tur: ListeTuru) = ListeGorunumu(
            font = ListeFontu.entries.getOrNull(Tercih.sayi("liste_${tur.anahtar}_font", 0)) ?: ListeFontu.SISTEM,
            boyut = ListeBoyutu.entries.getOrNull(Tercih.sayi("liste_${tur.anahtar}_boyut", 1)) ?: ListeBoyutu.NORMAL,
            yogunluk = ListeYogunlugu.entries.getOrNull(Tercih.sayi("liste_${tur.anahtar}_yogunluk", 1)) ?: ListeYogunlugu.NORMAL,
        )
    }
}
