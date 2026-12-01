package com.erkan.hat

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.erkan.hat.ui.Renk

/** Samsung One UI cihaz tespiti ve bildirim/tema uyum yardımcıları. */
internal object CihazUyumu {
    val samsungMu: Boolean
        get() = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    fun koyuTemaMi(c: Context): Boolean =
        (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    /**
     * One UI açık temada koyu colorized zemin düşük kontrast oluşturabilir; açık temada daha temiz vurgu tonu,
     * koyu temada derin tema yüzeyi kullanılır.
     */
    fun cagriBildirimRengi(c: Context, beklemede: Boolean = false): Int {
        val vurgu = if (beklemede) Renk.Sari else Renk.Nane
        return if (samsungMu && !koyuTemaMi(c)) {
            lerp(vurgu, Color.Black, 0.35f).toArgb()
        } else {
            lerp(Renk.Yuzey, vurgu, 0.24f).toArgb()
        }
    }

    fun cagriBildirimiRenkliMi(c: Context): Boolean = !samsungMu || koyuTemaMi(c)
}
