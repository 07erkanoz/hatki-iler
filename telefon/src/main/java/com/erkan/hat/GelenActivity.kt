package com.erkan.hat

import android.content.Intent
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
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
    private val tusIstegi = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        if (!isle(intent, savedInstanceState == null)) { finish(); return }
        val guc = getSystemService(PowerManager::class.java)
        if (guc.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            yakinlik = guc.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "hat:yakinlik")
                .apply { setReferenceCounted(false) }
        }
        lifecycleScope.launch {
            // Ekran kararınca etkinlik dursa da izlemeye devam eder; kilit onDestroy'da bırakılır.
            Telefon.arama.combine(Telefon.hoparlor) { a, h -> a.hal != AramaHali.BOSTA && a.hal != AramaHali.CALIYOR && !h }
                .collect { kulak -> yakinlik?.let {
                    if (kulak && !it.isHeld) it.acquire(60 * 60_000L)
                    if (!kulak && it.isHeld) it.release()
                } }
        }
        setContent {
            AramaKatmani(tusIstegi.intValue, tusIstegiTamamlandi = { tusIstegi.intValue = 0 }, bos = { if (it) finish() })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        isle(intent, true)
    }

    private fun isle(i: Intent, yeni: Boolean): Boolean {
        val kimlik = i.cagriKimligi()
        if (!yeni) return Telefon.arama.value.kimlik != null
        if (Telefon.cagri(kimlik) == null) return false
        if (i.action == Bildirim.EYLEM_CEVAPLA) Telefon.cagriEylemi(kimlik, CagriEylemi.CEVAPLA)
        if (i.getBooleanExtra(EK_TUSLAR, false)) tusIstegi.intValue++
        return true
    }

    override fun onDestroy() {
        yakinlik?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    companion object {
        private const val EK_TUSLAR = "gorusme_tuslari"

        internal fun niyet(c: Context, kimlik: String, eylem: String? = null, tuslar: Boolean = false) =
            Intent(c, GelenActivity::class.java).setAction(eylem).setData(cagriUri(kimlik))
                .putExtra(EK_TUSLAR, tuslar)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}

internal fun cagriUri(kimlik: String): Uri = Uri.fromParts("hat-cagri", kimlik, null)
internal fun Intent.cagriKimligi(): String? = data?.takeIf { it.scheme == "hat-cagri" }?.schemeSpecificPart
