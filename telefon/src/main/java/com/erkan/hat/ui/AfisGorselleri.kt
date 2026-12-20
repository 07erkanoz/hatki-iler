package com.erkan.hat.ui

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.erkan.hat.Afis
import com.erkan.hat.AfisTuru
import com.erkan.hat.Afisler
import kotlinx.coroutines.delay
import java.io.File

/** Kişinin afişi (arama görseli); ayarlardan kapatıldıysa null. */
@Composable
internal fun kisiAfisi(numara: String): Afis? {
    val surum by Afisler.surum.collectAsState()
    val afis = remember(numara, surum) { Afisler.oku(numara) }
    return if (Afisler.kullan) afis else null
}

/**
 * Gelen arama ekranının görseli: önce kişinin kendi afişi; yoksa genel video (rehberde kayıtlıysa ya da Ayarlar'da
 * "rehberde olmayanlarda da" açıksa). Genel videonun [Afis.numara]'sı [Afisler.GENEL]'dir; dosyalar onunla okunur.
 */
@Composable
internal fun gelenAfisi(numara: String): Afis? {
    kisiAfisi(numara)?.let { return it }
    val surum by Afisler.surum.collectAsState()
    return remember(numara, surum, Afisler.kullan, Afisler.genelKayitsiz) { Afisler.genelFor(numara) }
}

/** Slayt afişinin resimleri; slayt değilse boş. */
@Composable
internal fun slaytResimleri(numara: String, afis: Afis?, sinir: Int = 1600): List<ImageBitmap> {
    val liste by produceState(emptyList<ImageBitmap>(), numara, afis, sinir) {
        value = if (afis?.tur == AfisTuru.SLAYT) Afisler.slaytResimleri(numara, afis.adet, sinir).map { it.asImageBitmap() }
        else emptyList()
    }
    return liste
}

/** Slayt sırası: [adet] resim arasında Ayarlar'daki süreyle döner. */
@Composable
internal fun slaytSirasi(adet: Int, calis: Boolean = true): Int {
    var sira by remember(adet) { mutableIntStateOf(0) }
    LaunchedEffect(adet, calis, Afisler.sureSecimi) {
        if (adet < 2 || !calis) return@LaunchedEffect
        while (true) {
            delay(Afisler.slaytSuresiMs)
            sira = (sira + 1) % adet
        }
    }
    return sira.coerceIn(0, (adet - 1).coerceAtLeast(0))
}

/**
 * Video afişi: sessiz, döngüde, ekranı dolduracak şekilde kırpılmış. Hazır olana kadar görünmez (altta kapak resmi durur),
 * sonra yumuşakça belirir. [baslangicMs]'den başlayan [Afisler.VIDEO_SURE_MS] kadarlık bölüm döner; [ilerleme] verilirse
 * bölüm içindeki konum (0..1) oraya yazılır.
 */
@Composable
internal fun AfisVideosu(dosya: File, modifier: Modifier = Modifier, baslangicMs: Long = 0,
                         ilerleme: androidx.compose.runtime.MutableFloatState? = null, cam: VideoCami? = null,
                         /** Kırpınca görünür kalacak nokta (0..1); null: ortadan kırpar. */
                         odak: androidx.compose.ui.geometry.Offset? = null) {
    var hazir by remember(dosya) { mutableStateOf(false) }
    var dokuGorunumu by remember(dosya) { mutableStateOf<TextureView?>(null) }
    var gorunur by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleStartEffect(dosya) {
        gorunur = true
        onStopOrDispose { gorunur = false }
    }
    VideoKaresiAl(cam, { dokuGorunumu }, hazir && gorunur)
    val gorunurluk by animateFloatAsState(if (hazir) 1f else 0f, tween(if (cagriHareketli()) GECIS_MS else 0, easing = Yay), label = "video")
    var oynatici by remember(dosya) { mutableStateOf<MediaPlayer?>(null) }
    val bas by androidx.compose.runtime.rememberUpdatedState(baslangicMs)
    var hazirOynatici by remember(dosya) { mutableStateOf<MediaPlayer?>(null) }
    LaunchedEffect(hazirOynatici, gorunur) {
        val mp = hazirOynatici ?: return@LaunchedEffect
        runCatching {
            if (gorunur) mp.start() else if (mp.isPlaying) mp.pause()
        }
    }
    val guncelOdak by androidx.compose.runtime.rememberUpdatedState(odak)
    LaunchedEffect(odak, hazir) {
        val mp = oynatici ?: return@LaunchedEffect
        val tv = dokuGorunumu ?: return@LaunchedEffect
        if (hazir) runCatching { kirp(tv, mp.videoWidth, mp.videoHeight, odak) }
    }
    LaunchedEffect(hazirOynatici, baslangicMs) {
        val mp = hazirOynatici ?: return@LaunchedEffect
        runCatching { if (hazir) mp.seekTo(baslangicMs, MediaPlayer.SEEK_CLOSEST) }
        while (true) {
            delay(if (ilerleme != null) 100 else 250)
            runCatching {
                if (!gorunur || !mp.isPlaying) return@runCatching
                val konum = mp.currentPosition.toLong()
                val son = minOf(baslangicMs + Afisler.VIDEO_SURE_MS, mp.duration.toLong().takeIf { it > 0 } ?: Long.MAX_VALUE)
                if (konum >= son || konum < baslangicMs - 600) mp.seekTo(baslangicMs, MediaPlayer.SEEK_CLOSEST)
                ilerleme?.floatValue = ((konum - baslangicMs).toFloat() / (son - baslangicMs).coerceAtLeast(1)).coerceIn(0f, 1f)
            }
        }
    }
    DisposableEffect(dosya) { onDispose { oynatici?.let { runCatching { it.release() } }; oynatici = null } }
    AndroidView(factory = { c ->
        TextureView(c).apply {
            dokuGorunumu = this
            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(st: SurfaceTexture, en: Int, boy: Int) {
                    val gorunum = this@apply
                    runCatching {
                        val mp = MediaPlayer()
                        oynatici = mp
                        mp.setDataSource(dosya.path)
                        val yuzey = Surface(st)
                        try { mp.setSurface(yuzey) } finally { yuzey.release() }
                        mp.setVolume(0f, 0f)
                        // Döngüyü biz kurarız: sona gelince seçili bölümün başına döner.
                        mp.setOnCompletionListener { p -> runCatching { p.seekTo(bas, MediaPlayer.SEEK_CLOSEST); if (gorunur) p.start() } }
                        mp.setOnPreparedListener { p ->
                            kirp(gorunum, p.videoWidth, p.videoHeight, guncelOdak)
                            if (bas > 0) p.seekTo(bas, MediaPlayer.SEEK_CLOSEST)
                            hazirOynatici = p
                        }
                        mp.setOnInfoListener { _, bilgi, _ ->
                            if (bilgi == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) hazir = true
                            false
                        }
                        mp.setOnErrorListener { _, _, _ -> hazir = false; hazirOynatici = null; true }
                        mp.prepareAsync()
                    }.onFailure {
                        oynatici?.release()
                        oynatici = null
                    }
                }
                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, en: Int, boy: Int) {
                    oynatici?.let { runCatching { kirp(this@apply, it.videoWidth, it.videoHeight, guncelOdak) } }
                }
                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                    hazir = false
                    hazirOynatici = null
                    oynatici?.let { runCatching { it.release() } }
                    oynatici = null
                    return true
                }
                override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                    // Hazırlama tamamlandığında yüzey hâlâ siyah olabilir. İlk gerçek kareyi bekle.
                    if (!hazir && hazirOynatici != null) hazir = true
                }
            }
        }
    }, modifier = modifier.graphicsLayer { alpha = gorunurluk.coerceAtLeast(0.001f) })
}

/** Videoyu kırparak görünümü doldurur (ContentScale.Crop gibi); [odak] verilirse o nokta görünür kalacak şekilde kaydırır. */
private fun kirp(v: TextureView, vEn: Int, vBoy: Int, odak: androidx.compose.ui.geometry.Offset? = null) {
    if (vEn <= 0 || vBoy <= 0 || v.width <= 0 || v.height <= 0) return
    val en = v.width.toFloat(); val boy = v.height.toFloat()
    val olcek = maxOf(en / vEn, boy / vBoy)
    val m = Matrix()
    m.setScale(vEn * olcek / en, vBoy * olcek / boy, en / 2f, boy / 2f)
    if (odak != null) {
        val h = kirpmaHizasi(vEn.toFloat(), vBoy.toFloat(), en, boy, odak)
        // Ortalanmış hale göre kayma: hiza -1 sol/üst kenar, 1 sağ/alt kenar görünür.
        m.postTranslate(-h.x * (vEn * olcek - en) / 2f, -h.y * (vBoy * olcek - boy) / 2f)
    }
    v.setTransform(m)
}

/** Gelen arama ekranında videonun üstü: yazılar okunsun diye fotoğraf temasıyla aynı karartma. */
@Composable
internal fun AfisKarartmasi(modifier: Modifier = Modifier, orta: Boolean = false, cam: Boolean = false) {
    // [cam]: düğmeler buzlu camken alt kısım tamamen kararmaz; video düğmelerin arasından görünür.
    val alt1 = if (cam) Color(0x9008101D) else null
    val alt2 = if (cam) Color(0xB8080E1B) else null
    // [orta]: genel videoda ortadaki fotoğraf ve isim de okunsun diye orta kısım da karartılır.
    Box(modifier.background(if (orta) Brush.verticalGradient(
        0f to Color.Black.copy(alpha = 0.58f), 0.30f to Color.Black.copy(alpha = 0.30f),
        0.55f to Color.Black.copy(alpha = 0.30f), 0.75f to (alt1 ?: Color(0xC008101D)), 1f to (alt2 ?: Color(0xFF080E1B)))
    else Brush.verticalGradient(
        0f to Color.Black.copy(alpha = 0.64f), 0.22f to Color.Black.copy(alpha = 0.10f),
        0.43f to Color.Transparent, 0.67f to (alt1 ?: Color(0xB008101D)), 1f to (alt2 ?: Color(0xFF080E1B)))))
}

/**
 * Görüşme ekranında avatarın yerinde kişinin arama görseli: resim, slayt (sırayla değişir) ya da videonun kapağı.
 * Görsel yoksa ya da Ayarlar'da kapalıysa normal [Avatar] çizilir. Slaytta altında kaçıncı resimde olduğu görünür.
 */
@Composable
internal fun AfisAvatari(ad: String, numara: String, boyut: Dp, sekil: Shape, modifier: Modifier = Modifier,
                         yaziBoyutu: TextUnit = TextUnit.Unspecified) {
    val afis = kisiAfisi(numara)?.takeIf {
        Afisler.gorusmede && it.tur in setOf(AfisTuru.RESIM, AfisTuru.SLAYT, AfisTuru.VIDEO)
    }
    val slayt = slaytResimleri(numara, afis, sinir = 640)
    val video = LocalCagriVideosu.current?.takeIf { afis?.tur == AfisTuru.VIDEO }
    val tekil by produceState<ImageBitmap?>(null, numara, afis, video) {
        value = if (video != null) video.kapak else afis?.takeIf { it.tur != AfisTuru.SLAYT }?.let { Afisler.gorsel(numara, it)?.asImageBitmap() }
    }
    val sira = slaytSirasi(slayt.size)
    val gorsel = slayt.getOrNull(sira) ?: tekil
    if (afis == null || gorsel == null) {
        if (yaziBoyutu == TextUnit.Unspecified) Avatar(ad, boyut, sekil = sekil, numara = numara, modifier = modifier)
        else Avatar(ad, boyut, sekil = sekil, yaziBoyutu = yaziBoyutu, numara = numara, modifier = modifier)
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier.size(boyut).clip(sekil)) {
            if (slayt.size > 1) Crossfade(sira, animationSpec = tween(600), label = "slayt") { i ->
                Image(slayt[i.coerceIn(slayt.indices)], null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else Image(gorsel, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        if (slayt.size > 1) Row(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            slayt.indices.forEach { i ->
                Box(Modifier.size(if (i == sira) 12.dp else 5.dp, 5.dp).clip(RoundedCornerShape(3.dp))
                    .background(if (i == sira) Renk.Nane else Renk.Soluk2))
            }
        }
    }
}
