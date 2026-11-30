package com.erkan.hat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Kayit
import com.erkan.hat.R
import com.erkan.hat.Telefon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Kaydırarak silinen arama kayıtları. Silme hemen ekrandan kalkar ama birkaç saniye bekletilir:
 * bu sürede "Geri al" ile geri getirilebilir; süre dolunca arama geçmişinden gerçekten silinir.
 */
object KayitSilme {
    private const val BEKLEME_MS = 4500L
    private val gizli = mutableStateMapOf<String, Boolean>()
    var bekleyen by mutableStateOf<List<Kayit>>(emptyList())
        private set
    private var is_: Job? = null
    private val kapsam = CoroutineScope(Dispatchers.Main.immediate)

    fun anahtar(k: Kayit) = k.kimlik?.toString() ?: "${k.numara}@${k.zaman}"
    fun gizliMi(k: Kayit) = gizli.containsKey(anahtar(k))

    fun sil(kayitlar: List<Kayit>) {
        if (kayitlar.isEmpty()) return
        uygula()
        kayitlar.forEach { gizli[anahtar(it)] = true }
        bekleyen = kayitlar
        is_ = kapsam.launch { delay(BEKLEME_MS); uygula() }
    }

    fun geriAl() {
        is_?.cancel()
        bekleyen.forEach { gizli.remove(anahtar(it)) }
        bekleyen = emptyList()
    }

    /** Bekleyen silmeyi hemen uygular (yeni silme gelince ya da süre dolunca). */
    fun uygula() {
        is_?.cancel()
        val l = bekleyen
        if (l.isEmpty()) return
        bekleyen = emptyList()
        Telefon.kayitlariSil(l)
        kapsam.launch { delay(1500); l.forEach { gizli.remove(anahtar(it)) } }
    }
}

/** Sola kaydırınca altından kırmızı "Sil" çıkar; yeterince çekilip bırakılınca [sil] çağrılır. */
@Composable
fun KaydirSil(sil: () -> Unit, modifier: Modifier = Modifier, zemin: androidx.compose.ui.graphics.Color = Renk.Zemin,
              icerik: @Composable () -> Unit) {
    val dx = remember { Animatable(0f) }
    var genislik by remember { mutableStateOf(1f) }
    val kapsam = rememberCoroutineScope()
    val dokunma = LocalHapticFeedback.current
    var esikGecti by remember { mutableStateOf(false) }
    fun kaydir(d: Float) {
        val yeni = (dx.value + d).coerceIn(-genislik, 0f)
        kapsam.launch { dx.snapTo(yeni) }
        val gecti = abs(yeni) > genislik * 0.4f
        if (gecti != esikGecti) { esikGecti = gecti; if (gecti) dokunma.performHapticFeedback(HapticFeedbackType.LongPress) }
    }
    fun birak(hiz: Float) = kapsam.launch {
        if (abs(dx.value) > genislik * 0.4f || hiz < -2500f) {
            dx.animateTo(-genislik, tween(180))
            sil()
            dx.snapTo(0f)
        } else dx.animateTo(0f, spring(dampingRatio = 0.75f))
        esikGecti = false
    }
    Box(modifier.fillMaxWidth().onSizeChanged { genislik = it.width.toFloat().coerceAtLeast(1f) }) {
        // Arkadaki kırmızı alan yalnız kaydırırken görünür.
        Box(Modifier.matchParentSize().graphicsLayer { alpha = if (dx.value < -1f) 1f else 0f }.background(Renk.Kirmizi),
            contentAlignment = Alignment.CenterEnd) {
            Column(Modifier.width(96.dp).graphicsLayer {
                val oran = (abs(dx.value) / (genislik * 0.4f)).coerceIn(0f, 1f)
                alpha = oran; scaleX = 0.8f + 0.2f * oran; scaleY = scaleX
            }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Ikon(Simge.COP, Renk.KirmiziKoyu, 20.dp, kalinlik = 2.4f)
                Text(stringResource(R.string.sil), style = yazi(11.sp, 800, Renk.KirmiziKoyu))
            }
        }
        Box(Modifier.fillMaxWidth().graphicsLayer { translationX = dx.value }.background(zemin)
            // Yalnız sola başlayan hareket yakalanır; sağa kaydırma ve dikey kaydırma sayfaya/listeye kalır.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val ilk = awaitFirstDown(requireUnconsumed = false)
                    var basladi = false
                    val izci = androidx.compose.ui.input.pointer.util.VelocityTracker()
                    val c = awaitHorizontalTouchSlopOrCancellation(ilk.id) { degisim, fazla ->
                        if (fazla < 0f) { degisim.consume(); basladi = true; kaydir(fazla) }
                    }
                    if (c == null || !basladi) return@awaitEachGesture
                    izci.addPosition(c.uptimeMillis, c.position)
                    val tamam = horizontalDrag(c.id) { d ->
                        izci.addPosition(d.uptimeMillis, d.position)
                        kaydir(d.positionChange().x); d.consume()
                    }
                    birak(if (tamam) izci.calculateVelocity().x else 0f)
                }
            }) { icerik() }
    }
}

/** Ekranın altında, birkaç saniye görünen "N kayıt silindi · Geri al" çubuğu. */
@Composable
fun GeriAlCubugu(modifier: Modifier = Modifier) {
    val l = KayitSilme.bekleyen
    var son by remember { mutableStateOf(0) }
    if (l.isNotEmpty()) son = l.size
    AnimatedVisibility(l.isNotEmpty(), modifier, enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 }) {
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp))
                .background(Renk.Yuzey2).border(1.dp, Renk.Cizgi, RoundedCornerShape(18.dp)).padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Ikon(Simge.TAMAM, Renk.Nane, 18.dp, kalinlik = 2.6f)
            Text(pluralStringResource(R.plurals.kayit_silindi, son, son), style = yazi(14.sp, 600),
                modifier = Modifier.padding(start = 10.dp).weight(1f))
            Box(Modifier.height(40.dp).clip(RoundedCornerShape(14.dp)).basinca(0.94f, { KayitSilme.geriAl() })
                .padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.geri_al), style = yazi(14.sp, 800, Renk.Nane))
            }
        }
    }
}
