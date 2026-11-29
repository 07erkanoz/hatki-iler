package com.erkan.hat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import com.erkan.hat.ui.AramaKatmani
import com.erkan.hat.ui.Renk

/**
 * Kilit ekranının üstünde açılan arama penceresi (tam ekran bildirimden). Gelen ve görüşme ekranını gösterir;
 * arama bitince kendini kapatır.
 */
class GelenActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Renk.Zemin.toArgb()), SystemBarStyle.dark(Renk.Zemin.toArgb()))
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        if (Kopru.arama.value.hal == AramaHali.BOSTA) { finish(); return }
        setContent {
            AramaKatmani(bos = { if (it) finish() })
        }
    }
}
