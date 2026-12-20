package com.erkan.hat.ui

import android.animation.ValueAnimator
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.blur
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.erkan.hat.AfisTuru
import com.erkan.hat.Afisler
import com.erkan.hat.Arama
import com.erkan.hat.AramaHali
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal val LocalCagriHareketi = compositionLocalOf<Boolean?> { null }
internal const val GECIS_MS = 420
internal fun cagriHareketli() = Gorunum.gelenHareket && ValueAnimator.areAnimatorsEnabled()

internal fun cagriGecisi(hareket: Boolean, bitis: Boolean): ContentTransform {
    if (!hareket) return EnterTransition.None togetherWith ExitTransition.None
    val giris = fadeIn(tween(300, 60, Yay)) + slideInVertically(tween(GECIS_MS, easing = Yay)) { it / 32 }
    val cikis = fadeOut(tween(210)) + scaleOut(tween(300, easing = Yay), targetScale = if (bitis) .94f else .98f)
    return giris togetherWith cikis
}

internal class EkranGecisi(val alan: SharedTransitionScope, val ekran: AnimatedVisibilityScope, val kimlik: String)
internal val LocalEkranGecisi = compositionLocalOf<EkranGecisi?> { null }

// Eylemler ve dokunma alanları kendi ekranlarına ait kalır. Yalnız görsel sınırlar ortak.
@Composable
internal fun Modifier.cagriDugmesi(uygun: Boolean = true) = ortakAlan("dugme", uygun)

@Composable
internal fun Modifier.cagriAvatari() = ortakAlan("avatar", true)

@Composable
private fun Modifier.ortakAlan(tur: String, uygun: Boolean): Modifier {
    val gecis = LocalEkranGecisi.current ?: return this
    if (!uygun) return this
    return with(gecis.alan) {
        this@ortakAlan.sharedBounds(
            rememberSharedContentState(key = tur to gecis.kimlik), gecis.ekran,
            boundsTransform = { _, _ -> tween(GECIS_MS, easing = Yay) },
            enter = fadeIn(tween(240, 80)), exit = fadeOut(tween(220)),
        )
    }
}

internal class CagriVideosu(val dosya: File, val kapak: ImageBitmap?) {
    var cam by mutableStateOf<VideoCami?>(null)
}

internal val LocalCagriVideosu = compositionLocalOf<CagriVideosu?> { null }

// Oynatıcı AnimatedContent dışında kalır. Çağrı veya kaynak değişirse eski yüzey paylaşılmaz.
@Composable
internal fun CagriZemini(arama: Arama, ozetNumara: String?, icerik: @Composable (Arama) -> Unit) {
    var son by remember { mutableStateOf<Arama?>(null) }
    val bitti = arama.hal == AramaHali.BOSTA
    val kaynak = if (!bitti) arama else son?.takeIf { it.numara == ozetNumara }
    SideEffect { son = kaynak }
    Box(Modifier.fillMaxSize()) {
        val video = if (kaynak != null && !kaynak.konferans) key(kaynak.kimlik, kaynak.numara) {
            VideoZemini(kaynak, bitti)
        } else null
        val hareket = cagriHareketli()
        SharedTransitionLayout {
            val alan = this
            AnimatedContent(arama,
                transitionSpec = { cagriGecisi(hareket, targetState.hal == AramaHali.BOSTA) },
                contentKey = { it.kimlik to (it.hal == AramaHali.CALIYOR) }, label = "arama",
            ) { ekran ->
                val kimlik = if (ekran.hal == AramaHali.BOSTA) kaynak?.kimlik else ekran.kimlik
                val gecis = kimlik?.takeIf { hareket }?.let { EkranGecisi(alan, this, it) }
                CompositionLocalProvider(
                    LocalEkranGecisi provides gecis,
                    LocalCagriHareketi provides hareket,
                    LocalCagriVideosu provides video.takeIf { kimlik == kaynak?.kimlik },
                ) { icerik(ekran) }
            }
        }
    }
}

@Composable
private fun VideoZemini(kaynak: Arama, bitti: Boolean): CagriVideosu? {
    val aktif = kaynak.hal == AramaHali.GORUSMEDE
    if ((aktif || bitti) && !Afisler.gorusmede) return null
    val afis = gelenAfisi(kaynak.numara)?.takeIf { it.tur == AfisTuru.VIDEO } ?: return null
    val genel = afis.numara == Afisler.GENEL
    val no = if (genel) Afisler.GENEL else kaynak.numara
    val dosya = remember(no, afis) { Afisler.videoDosyasi(no).takeIf { it.exists() } } ?: return null
    val ctx = LocalContext.current
    var izin by remember { mutableStateOf(Afisler.videoOynasin()) }
    LifecycleStartEffect(ctx) {
        izin = Afisler.videoOynasin()
        val alici = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
                izin = Afisler.videoOynasin()
            }
        }
        ctx.registerReceiver(alici, android.content.IntentFilter().apply {
            addAction(android.content.Intent.ACTION_USER_PRESENT)
            addAction(android.content.Intent.ACTION_SCREEN_OFF)
            addAction(android.content.Intent.ACTION_SCREEN_ON)
            addAction(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        })
        onStopOrDispose { ctx.unregisterReceiver(alici) }
    }
    if (!izin) return null
    val foto by produceState<ImageBitmap?>(null, afis) { value = Afisler.gorsel(no, afis)?.asImageBitmap() }
    val video = remember(dosya, foto) { CagriVideosu(dosya, foto) }
    val ayar = LocalConfiguration.current
    val genis = ayar.screenWidthDp >= 600 && ayar.screenHeightDp >= 460
    val yuz = genis && !genel && Afisler.yuzuOneAl
    val canli = !aktif && !bitti
    val odak by produceState<Offset?>(null, foto, yuz, canli) {
        if (!canli) return@produceState
        val kapak = foto
        value = if (yuz && kapak != null) withContext(Dispatchers.Default) { yuzBul(kapak) } else null
    }
    val pay = if (yuz) .62f else 1f
    // Görüşmeye geri dönünce yalnız kapak kurulur. Canlı yüzey çıkış bitince
    // kompozisyondan ayrılır ve AfisVideosu oynatıcıyı serbest bırakır.
    Box(Modifier.fillMaxSize().background(Renk.Zemin)) {
        video.kapak?.let { kapak ->
            Image(kapak, null, Modifier.fillMaxSize().blur(6.dp), contentScale = ContentScale.Crop)
        }
        AnimatedVisibility(
            visible = canli,
            enter = EnterTransition.None,
            exit = if (cagriHareketli() && !bitti) fadeOut(tween(2000)) else ExitTransition.None,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxWidth(pay).fillMaxHeight().graphicsLayer {
                compositingStrategy = if (yuz) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }.drawWithContent {
                drawContent()
                if (yuz) drawRect(Brush.horizontalGradient(.68f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn)
            }) {
                video.kapak?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                key(dosya, afis.baslangicMs) {
                    AfisVideosu(dosya, Modifier.fillMaxSize(), afis.baslangicMs,
                        cam = if (yuz || !canli) null else video.cam,
                        odak = if (yuz) odak ?: Offset(.5f, .42f) else null)
                }
            }
        }
    }
    if (Gorunum.atmosfer && Gorunum.atmosferAfis) AtmosferIsigi(Modifier.fillMaxSize())
    return video
}

// Yerleşim değişirken iki ekranı aynı anda kurmadan sütunları yeni konumlarına taşı.
@Composable
internal fun katlanmaGecisi(genis: Boolean): State<Float> =
    animateFloatAsState(if (genis) 1f else 0f, tween(if (cagriHareketli()) GECIS_MS else 0, easing = Yay),
        label = "katlanma")

internal fun Modifier.sutunGecisi(oran: State<Float>, yon: Int) = graphicsLayer {
    val kalan = if (yon == 0) oran.value else 1f - oran.value
    translationX = -yon * kalan * size.width * .14f
    translationY = if (yon == 0) kalan * 24.dp.toPx() else 0f
    alpha = 1f - .24f * kalan
}
