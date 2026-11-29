package com.erkan.hat.samsung

import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.telecom.Call
import android.telecom.CallAudioState
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

/** Nubia bağlı değilken Samsung'da görünen gelen arama / görüşme ekranı. */
class AramaActivity : ComponentActivity() {
    companion object { @Volatile var onde = false }

    private var yakinlik: PowerManager.WakeLock? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Renk.Zemin.toArgb()), SystemBarStyle.dark(Renk.Zemin.toArgb()))
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        yakinlik = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "hat:yakinlik").apply { setReferenceCounted(false) }
        setContent { Ekran(::bitir, ::yakinlikAyarla) }
    }

    override fun onResume() { super.onResume(); onde = true }
    override fun onPause() { onde = false; super.onPause() }
    override fun onDestroy() { yakinlik?.release(); super.onDestroy() }

    private fun bitir() { if (!isFinishing) finishAndRemoveTask() }

    /** Ahizedeyken yüze yaklaşınca ekran kapansın (yanak dokunmasın). */
    private fun yakinlikAyarla(ac: Boolean) {
        val w = yakinlik ?: return
        if (ac && !w.isHeld) w.acquire(3 * 60 * 60 * 1000L) else if (!ac && w.isHeld) w.release()
    }
}

@Composable
private fun Ekran(bitir: () -> Unit, yakinlik: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val cagrilar by Cagri.cagrilar.collectAsStateWithLifecycle()
    val surum by Cagri.surum.collectAsStateWithLifecycle()
    val ses by Cagri.ses.collectAsStateWithLifecycle()
    val nubia by Yerel.nubia.collectAsStateWithLifecycle()
    val call = remember(cagrilar, surum) { Cagri.asil() }
    val hal = call?.details?.state ?: Call.STATE_DISCONNECTED

    // Nubia bağlandıysa ya da arama bittiyse ekran kapanır (bitti yazısı kısa süre görünür).
    LaunchedEffect(call == null, nubia) {
        if (nubia && Yerel.hazir) bitir()
        else if (call == null) { delay(900); bitir() }
    }

    val numara = call?.let { Kisiler.numara(it) }.orEmpty()
    var ad by remember(numara) { mutableStateOf<String?>(null) }
    LaunchedEffect(numara) { ad = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Kisiler.ad(ctx, numara) } }

    var simdi by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(hal) { while (hal == Call.STATE_ACTIVE) { simdi = System.currentTimeMillis(); delay(1000) } }

    val hoparlorde = ses?.route == CallAudioState.ROUTE_SPEAKER
    LaunchedEffect(hal, hoparlorde) { yakinlik(hal == Call.STATE_ACTIVE || hal == Call.STATE_DIALING) }
    var tuslar by remember { mutableStateOf(false) }
    var basilan by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().background(Renk.Zemin).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(64.dp))
        Text(ad ?: numara.ifBlank { stringResource(R.string.bilinmeyen) }, style = yazi(32.sp, 800), textAlign = TextAlign.Center)
        if (ad != null) Text(numara, style = yazi(16.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 6.dp))
        val durum = when (hal) {
            Call.STATE_RINGING -> stringResource(R.string.caliyor)
            Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_NEW, Call.STATE_SELECT_PHONE_ACCOUNT -> stringResource(R.string.araniyor)
            Call.STATE_HOLDING -> stringResource(R.string.bekletmede)
            Call.STATE_ACTIVE -> {
                val s = ((simdi - (call?.details?.connectTimeMillis ?: simdi)) / 1000).coerceAtLeast(0)
                "%d:%02d".format(s / 60, s % 60)
            }
            else -> stringResource(R.string.bitti)
        }
        Text(durum, style = yazi(17.sp, 600, Renk.Nane), modifier = Modifier.padding(top = 14.dp))
        if (tuslar) Text(basilan, style = yazi(26.sp, 500), modifier = Modifier.padding(top = 18.dp), maxLines = 1)

        Spacer(Modifier.weight(1f))
        val servis = Cagri.servis
        if (hal == Call.STATE_RINGING) {
            Row(Modifier.fillMaxWidth().padding(bottom = 56.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Daire("✕", stringResource(R.string.reddet), Renk.Kirmizi, Renk.Zemin, 80.dp, 26.sp) { call?.reject(false, null) }
                Daire("✓", stringResource(R.string.cevapla), Renk.Nane, Renk.NaneKoyu, 80.dp, 26.sp) { call?.answer(0) }
            }
        } else if (call != null) {
            if (tuslar) {
                TusTakimi({ d -> basilan += d; servis?.tusla(d) })
                Spacer(Modifier.height(20.dp))
            } else {
                Row(Modifier.fillMaxWidth().padding(bottom = 36.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    val sessiz = ses?.isMuted == true
                    Daire(if (sessiz) "●" else "○", stringResource(R.string.sessiz), if (sessiz) Renk.Metin else Renk.Yuzey,
                        if (sessiz) Renk.Zemin else Renk.Metin) { servis?.sessiz(!sessiz) }
                    Daire("⌗", stringResource(R.string.tuslar), Renk.Yuzey, Renk.Metin, yaziBoyutu = 24.sp) { tuslar = true }
                    Daire(if (hoparlorde) "●" else "○", stringResource(R.string.hoparlor), if (hoparlorde) Renk.Metin else Renk.Yuzey,
                        if (hoparlorde) Renk.Zemin else Renk.Metin) { servis?.hoparlor(!hoparlorde) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 40.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (tuslar) Daire("⌗", stringResource(R.string.tuslar), Renk.Metin, Renk.Zemin, yaziBoyutu = 24.sp) { tuslar = false }
                Daire("✕", stringResource(R.string.kapat), Renk.Kirmizi, Renk.Zemin, 80.dp, 26.sp) { call.disconnect() }
            }
        }
    }
}
