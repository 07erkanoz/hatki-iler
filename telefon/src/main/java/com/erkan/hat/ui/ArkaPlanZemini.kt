package com.erkan.hat.ui

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.WindowManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb

/*
 * Uygulamanın arka planı (Ayarlar > Görünüm > Arka plan).
 *  - Düz: temanın zemini.
 *  - Duvar kâğıdı: pencere ana ekran duvar kâğıdını arkasında gösterir (FLAG_SHOW_WALLPAPER; duvar kâğıdını okumak
 *    için izin gerekmez, sistem kendisi çizer); üstüne koyuluk kadar siyah katman.
 *  - Bulanık: aynısı, ayrıca pencere arkası sistemce bulanıklaştırılır (Android 12+ pencere bulanıklığı). Cihaz o an
 *    desteklemiyorsa net duvar kâğıdı biraz daha koyu gösterilir.
 *  - Mica: duvar kâğıdının baskın renklerinden (WallpaperColors) yumuşak bir renk alanı; desen yok, pil harcamaz.
 */

/** Ana ekranın kök zemini; seçilen arka plana göre çizilir (durum çizimde okunur, yeniden oluşturma gerekmez). */
fun Modifier.arkaPlanZemini(): Modifier = drawBehind {
    val mod = Gorunum.arkaPlan
    val koyu = Gorunum.koyuluk / 100f
    when {
        !Gorunum.saydam -> drawRect(Renk.Zemin)
        mod == ArkaPlan.MICA -> micaCiz(koyu)
        else -> {
            val ek = if (mod == ArkaPlan.BULANIK && !Gorunum.bulaniklikDestekli.value) 0.15f else 0f
            drawRect(Color.Black.copy(alpha = (koyu + ek).coerceIn(0f, 0.95f)))
        }
    }
}

/** Mica: temanın zemini üstünde duvar kâğıdı renklerinden yumuşak lekeler ve koyuluk katmanı. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.micaCiz(koyu: Float, size: androidx.compose.ui.geometry.Size = this.size) {
    val r = Gorunum.duvarRenkleri.ifEmpty { listOf(Renk.Nane, Renk.Bebek) }
        .map { lerp(it, Color.Black, 0.35f) }
    drawRect(Renk.Zemin, size = size)
    // Renkler ekranın köşelerinden yayılan büyük, yumuşak lekeler; desen değil yalnız renk havası.
    val boyut = size.maxDimension
    val merkezler = listOf(Offset(size.width * 0.15f, size.height * 0.1f), Offset(size.width * 0.95f, size.height * 0.45f),
        Offset(size.width * 0.3f, size.height * 0.95f))
    r.take(3).forEachIndexed { i, renk ->
        val c = merkezler[i]
        drawCircle(Brush.radialGradient(listOf(renk.copy(alpha = 0.95f), renk.copy(alpha = 0f)), c, boyut * 0.75f), boyut * 0.75f, c)
    }
    drawRect(Color.Black.copy(alpha = (koyu * 0.9f).coerceIn(0f, 0.92f)), size = size)
}

/**
 * Başka içeriğin üstünü tamamen örten sayfalar için (ör. masa duruşunda tuş takımı): her zaman opak. Mica seçiliyse
 * Mica çizilir; duvar kâğıdı / bulanıkta alttaki içerik görünmesin diye temanın düz zemini kalır.
 */
fun Modifier.opakTemaZemini(): Modifier = drawBehind {
    if (Gorunum.saydam && Gorunum.arkaPlan == ArkaPlan.MICA) micaCiz(Gorunum.koyuluk / 100f) else drawRect(Renk.Zemin)
}

/** Pencereyi seçili arka plana göre ayarlar: duvar kâğıdı gösterimi ve sistem bulanıklığı. */
fun Activity.pencereArkaPlaniniUygula() {
    val mod = Gorunum.arkaPlan
    val duvar = mod == ArkaPlan.DUVAR || mod == ArkaPlan.BULANIK
    if (duvar) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(ColorDrawable(Renk.Zemin.toArgb()))
    }
    if (Build.VERSION.SDK_INT >= 31) {
        val yogunluk = resources.displayMetrics.density
        runCatching {
            window.setBackgroundBlurRadius(
                if (mod == ArkaPlan.BULANIK && Gorunum.bulaniklikDestekli.value) Gorunum.bulaniklikPiksel(yogunluk) else 0)
        }
    }
}

/**
 * Yüzer gelen arama kartının zemini. Arka plan düz değilse kart duvar kâğıdının renklerini Mica gibi taşır (koyuluk
 * ayarına göre). Kartın arkasındaki uygulamayı canlı bulanıklaştırmak bu pencere türünde köşeleri yuvarlak kesemediği
 * için Bulanık seçeneğinde de kart Mica görünümündedir.
 */
fun yuzerKartZemini(opak: Color): Brush {
    // Düz: kartın eski (sevilen) görünümü, rengi aynen.
    if (Gorunum.arkaPlan == ArkaPlan.DUZ) return Brush.linearGradient(listOf(opak, opak))
    // Duvar kâğıdı renkleri belirgin; koyuluk ayarı arttıkça kartın kendi zeminine yaklaşır.
    val r = Gorunum.duvarRenkleri.ifEmpty { listOf(Renk.Nane, Renk.Bebek) }
    val k = (0.18f + Gorunum.koyuluk / 140f).coerceIn(0.2f, 0.85f)
    return Brush.linearGradient(listOf(
        lerp(r[0], opak.copy(alpha = 1f), k),
        lerp(r.getOrElse(1) { r[0] }, opak.copy(alpha = 1f), (k + 0.12f).coerceAtMost(0.92f)),
        lerp(r.getOrElse(2) { r[0] }, opak.copy(alpha = 1f), (k + 0.2f).coerceAtMost(0.95f)),
    ))
}
