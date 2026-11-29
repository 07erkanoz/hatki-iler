package com.erkan.hat

import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.erkan.hat.ui.AramaKatmani
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Arama penceresi: kilit ekranının üstünde de açılır. Gelen ve görüşme ekranını gösterir; arama bitince kendini kapatır.
 * Görüşmede ahize kulaktayken (hoparlör kapalı) yakınlık sensörü ekranı karartır.
 */
class GelenActivity : ComponentActivity() {
    private var yakinlik: PowerManager.WakeLock? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        if (Telefon.arama.value.hal == AramaHali.BOSTA) { finish(); return }
        isle(intent)
        yakinlik = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "hat:yakinlik").apply { setReferenceCounted(false) }
        lifecycleScope.launch {
            // Ekran kararınca etkinlik dursa da izlemeye devam eder; kilit onDestroy'da bırakılır.
            Telefon.arama.combine(Telefon.hoparlor) { a, h -> a.hal != AramaHali.BOSTA && a.hal != AramaHali.CALIYOR && !h }
                .collect { kulak -> if (kulak) yakinlik?.acquire(60 * 60_000L) else yakinlik?.release() }
        }
        setContent { AramaKatmani(bos = { if (it) finish() }) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        isle(intent)
    }

    private fun isle(i: Intent?) {
        if (i?.action == Bildirim.EYLEM_CEVAPLA) Telefon.cevapla()
    }

    override fun onDestroy() {
        yakinlik?.release()
        super.onDestroy()
    }
}
