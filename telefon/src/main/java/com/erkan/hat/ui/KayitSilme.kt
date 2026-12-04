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
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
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

/**
 * Silinen kişi (57): hemen rehberden ve listelerden kalkar, ama telefonun rehberinden [BEKLEME_MS] sonra silinir. Bu sürede
 * "Geri al" ile hiç silinmemiş olur (bütün hesapları, numaraları, fotoğrafı ve öbür alanlarıyla). Yeni bir silme ya da
 * Hat'tan çıkış bekleyeni hemen uygular; böylece uygulama kapansa da silme yarım kalmaz.
 */
object KisiSilme {
    const val BEKLEME_MS = 6000L
    data class Bekleyen(val kisiId: Long, val ad: String, val yerler: String, val baslangic: Long)
    var bekleyen by mutableStateOf<Bekleyen?>(null)
        private set
    /** Silinmeyi bekleyen kişiler: rehber okunurken atlanır. */
    @Volatile var gizli: Set<Long> = emptySet()
        private set
    private var is_: Job? = null
    private var uygulama: android.content.Context? = null
    private val kapsam = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate)

    fun sil(c: android.content.Context, kisiId: Long, ad: String, yerler: String) {
        if (kisiId <= 0) return
        uygula()
        uygulama = c.applicationContext
        gizli = gizli + kisiId
        bekleyen = Bekleyen(kisiId, ad, yerler, android.os.SystemClock.uptimeMillis())
        Telefon.kisiyiGizle(kisiId)
        is_ = kapsam.launch { delay(BEKLEME_MS); uygula() }
    }

    /** Yalnız ekran görüntüsü testleri: çubuğu silme yapmadan gösterir. */
    internal fun ornek(b: Bekleyen?) { bekleyen = b }

    fun geriAl() {
        is_?.cancel()
        val b = bekleyen ?: return
        bekleyen = null
        gizli = gizli - b.kisiId
        Telefon.yenile()
    }

    /** Bekleyen silmeyi hemen uygular (süre dolunca, yeni silmede ya da Hat arka plana geçince). */
    fun uygula() {
        is_?.cancel()
        val b = bekleyen ?: return
        bekleyen = null
        val c = uygulama ?: return
        kapsam.launch {
            val tamam = kotlinx.coroutines.withContext(Dispatchers.IO) { com.erkan.hat.KisiKaydi.kisiSil(c, b.kisiId) }
            gizli = gizli - b.kisiId
            if (!tamam) android.widget.Toast.makeText(c, R.string.kayit_hata, android.widget.Toast.LENGTH_SHORT).show()
            Telefon.yenile()
        }
    }
}

/** Aynı anda yalnız bir satırın "Sil" düğmesi açık kalır. */
private var acikSatir by mutableStateOf<Any?>(null)

/**
 * Sola kaydırınca satır, altındaki kırmızı "Sil" düğmesini göstererek açık kalır; silmek için düğmeye ayrıca
 * dokunulur. Kaydırmayla hiçbir şey silinmez. Satıra dokunmak, sağa çekmek ya da başka satırı açmak kapatır.
 * Hareket belirgin şekilde yatay değilse (dikey kaydırma, çapraz hareket) yakalanmaz.
 */
@Composable
fun KaydirSil(sil: () -> Unit, modifier: Modifier = Modifier, zemin: androidx.compose.ui.graphics.Color = Renk.Zemin,
              icerik: @Composable () -> Unit) {
    val ben = remember { Any() }
    val dx = remember { Animatable(0f) }
    val kapsam = rememberCoroutineScope()
    val dokunma = LocalHapticFeedback.current
    val yogunluk = androidx.compose.ui.platform.LocalDensity.current
    val acikGenislik = with(yogunluk) { 96.dp.toPx() }
    // Başka satır açılınca bu kapanır.
    androidx.compose.runtime.LaunchedEffect(acikSatir) {
        if (acikSatir !== ben && dx.value != 0f) dx.animateTo(0f, spring(dampingRatio = 0.85f))
    }
    fun kapat() { if (acikSatir === ben) acikSatir = null; kapsam.launch { dx.animateTo(0f, spring(dampingRatio = 0.85f)) } }
    fun ac() {
        if (acikSatir !== ben) dokunma.performHapticFeedback(HapticFeedbackType.LongPress)
        acikSatir = ben
        kapsam.launch { dx.animateTo(-acikGenislik, spring(dampingRatio = 0.8f)) }
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (acikSatir === ben) acikSatir = null } }

    Box(modifier.fillMaxWidth()) {
        // Altta kırmızı alan ve sağda "Sil" düğmesi; yalnız satır açılınca görünür.
        Box(Modifier.matchParentSize().graphicsLayer { alpha = if (dx.value < -1f) 1f else 0f }.background(Renk.Kirmizi),
            contentAlignment = Alignment.CenterEnd) {
            Column(Modifier.width(96.dp).fillMaxHeight()
                .basinca(0.94f, { kapsam.launch { dx.snapTo(0f) }; acikSatir = null; sil() }, stringResource(R.string.sil))
                .graphicsLayer {
                    val oran = (abs(dx.value) / acikGenislik).coerceIn(0f, 1f)
                    alpha = oran; scaleX = 0.8f + 0.2f * oran; scaleY = scaleX
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
                Ikon(Simge.COP, Renk.KirmiziKoyu, 20.dp, kalinlik = 2.4f)
                Text(stringResource(R.string.sil), style = yazi(11.sp, 800, Renk.KirmiziKoyu))
            }
        }
        Box(Modifier.fillMaxWidth().graphicsLayer { translationX = dx.value }.background(zemin)
            .pointerInput(Unit) {
                val esik = viewConfiguration.touchSlop
                awaitEachGesture {
                    val ilk = awaitFirstDown(requireUnconsumed = false)
                    val baslangic = dx.value
                    // Yön kararı: dikey ya da çapraz ise bırak; belirgin yataysa yakala.
                    var karar: Boolean? = null
                    while (karar == null) {
                        val olay = awaitPointerEvent()
                        val c = olay.changes.firstOrNull { it.id == ilk.id } ?: return@awaitEachGesture
                        if (!c.pressed || c.isConsumed) return@awaitEachGesture
                        val t = c.position - ilk.position
                        when {
                            abs(t.y) > esik && abs(t.y) >= abs(t.x) / 2f -> karar = false
                            abs(t.x) > esik * 1.5f && abs(t.x) > abs(t.y) * 2f ->
                                // Kapalı satırda sağa çekiş sayfaya kalır.
                                karar = t.x < 0f || baslangic < 0f
                        }
                    }
                    if (karar != true) return@awaitEachGesture
                    val izci = androidx.compose.ui.input.pointer.util.VelocityTracker()
                    var toplam = 0f
                    val tamam = horizontalDrag(ilk.id) { d ->
                        izci.addPosition(d.uptimeMillis, d.position)
                        toplam += d.positionChange().x
                        // Açık genişliği aşınca direnç: parmağın yarısı kadar gider.
                        val ham = baslangic + toplam
                        val yeni = if (ham < -acikGenislik) -acikGenislik + (ham + acikGenislik) * 0.35f else ham
                        kapsam.launch { dx.snapTo(yeni.coerceIn(-acikGenislik * 1.6f, 0f)) }
                        d.consume()
                    }
                    val hiz = if (tamam) izci.calculateVelocity().x else 0f
                    if (dx.value < -acikGenislik / 2f && hiz < 1200f || hiz < -1200f) ac() else kapat()
                }
            }) {
            icerik()
            // Açıkken satıra dokunmak yalnız kapatır (kişi açılmaz).
            if (dx.value < -1f) Box(Modifier.matchParentSize().clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null) { kapat() })
        }
    }
}

/** Ekranın altında, birkaç saniye görünen "N kayıt silindi · Geri al" ya da "Kişi silindi · Geri al" çubuğu. */
@Composable
fun GeriAlCubugu(modifier: Modifier = Modifier) {
    Column(modifier) {
        KisiGeriAl()
        KayitGeriAl()
    }
}

@Composable
private fun KayitGeriAl() {
    val l = KayitSilme.bekleyen
    var son by remember { mutableStateOf(0) }
    if (l.isNotEmpty()) son = l.size
    AnimatedVisibility(l.isNotEmpty(), enter = fadeIn() + slideInVertically { it / 2 },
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

/** Silinen kişi: ad, silindiği yerler, "Geri al" ve kalan süreyi gösteren ince çizgi. */
@Composable
private fun KisiGeriAl() {
    val b = KisiSilme.bekleyen
    var son by remember { mutableStateOf<KisiSilme.Bekleyen?>(null) }
    if (b != null) son = b
    AnimatedVisibility(b != null, enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 }) {
        val g = son ?: return@AnimatedVisibility
        val kalan = remember(g.baslangic) { Animatable(1f) }
        androidx.compose.runtime.LaunchedEffect(g.baslangic) {
            val gecen = android.os.SystemClock.uptimeMillis() - g.baslangic
            val sure = (KisiSilme.BEKLEME_MS - gecen).coerceAtLeast(0L)
            kalan.snapTo(sure.toFloat() / KisiSilme.BEKLEME_MS)
            kalan.animateTo(0f, tween(sure.toInt(), easing = androidx.compose.animation.core.LinearEasing))
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Renk.Yuzey2).border(1.dp, Renk.Cizgi, RoundedCornerShape(18.dp))) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Renk.Kirmizi.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center) { Ikon(Simge.COP, Renk.KirmiziAcik, 16.dp, kalinlik = 2.4f) }
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(stringResource(R.string.kisi_silindi, g.ad), style = yazi(14.sp, 700), maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    if (g.yerler.isNotBlank()) Text(g.yerler, style = yazi(11.5.sp, 500, Renk.Soluk), maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                Box(Modifier.height(40.dp).clip(RoundedCornerShape(14.dp)).background(Renk.Nane).basinca(0.94f, { KisiSilme.geriAl() })
                    .padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.geri_al), style = yazi(14.sp, 800, Renk.NaneKoyu))
                }
            }
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(kalan.value).height(3.dp).background(Renk.Nane))
        }
    }
}
