package com.erkan.hat.ui

import android.graphics.Bitmap
import android.graphics.PointF
import android.media.FaceDetector
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Kişiye özel afişli (video, resim, slayt) gelen aramanın görünümü: Ayarlar > Arama görselleri > Afiş ekranı.
 * Genel videoyu, afişsiz kişileri ve Gelen arama temasının kendisini etkilemez.
 */

/** Giden aramanın afişli ekranındaki görüşme düğmeleri: gelen aramadaki cam zeminle çizilir. */
internal val LocalGidenAfis = staticCompositionLocalOf { false }

/** "Afişin rengini kullan" açıkken afişin baskın rengi: düğmeler ve yazılar bu tonu alır. */
internal val LocalAfisTonu = staticCompositionLocalOf<Color?> { null }

/** Temanın vurgu rengi: kenar ışığı ve küçük halka bu renkte çizilir. */
internal fun temaVurgusu(tema: GelenArka, renk: Color): Color = when (tema) {
    GelenArka.HALKA, GelenArka.HAT -> Renk.Nane
    else -> renk
}

/** Kenar ışığı bu kadar küçük çizilip büyütülür: geçiş pürüzsüz olur, her karede tek resim çizilir. */
private const val KENAR_KUCULTME = 8f

private fun kenarIsikResmi(en: Float, boy: Float, renk: Color, derinlik: Float, kose: Float): ImageBitmap {
    val w = (en / KENAR_KUCULTME).toInt().coerceAtLeast(1)
    val h = (boy / KENAR_KUCULTME).toInt().coerceAtLeast(1)
    val pikseller = IntArray(w * h)
    val r = kose.coerceAtMost(minOf(en, boy) / 2)
    for (y in 0 until h) for (x in 0 until w) {
        // Yuvarlak köşeli dikdörtgenin kenarına uzaklık; köşede de yuvarlak döner.
        val qx = abs((x + 0.5f) / w * en - en / 2) - (en / 2 - r)
        val qy = abs((y + 0.5f) / h * boy - boy / 2) - (boy / 2 - r)
        val uzak = r - hypot(qx.coerceAtLeast(0f), qy.coerceAtLeast(0f)) - minOf(maxOf(qx, qy), 0f)
        val k = (1f - uzak / derinlik).coerceIn(0f, 1f)
        pikseller[y * w + x] = renk.copy(alpha = 0.5f * k * k).toArgb()
    }
    return Bitmap.createBitmap(pikseller, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Ekranın kenarı boyunca, zil ritmiyle nefes alan ışık. Ortası boştur; yüz açık kalır. */
@Composable
internal fun KenarIsigi(renk: Color, hareketli: Boolean, modifier: Modifier = Modifier) {
    val nefes = if (hareketli) rememberInfiniteTransition(label = "kenar")
        .animateFloat(0.55f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "nefes")
    else null
    Box(modifier.drawWithCache {
        val cizgi = 2.dp.toPx()
        val kose = CornerRadius(26.dp.toPx())
        val isik = kenarIsikResmi(size.width, size.height, renk, 46.dp.toPx(), 64.dp.toPx())
        onDrawBehind {
            val p = nefes?.value ?: 0.85f
            drawImage(isik, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = p, filterQuality = FilterQuality.Medium)
            drawRoundRect(renk.copy(alpha = 0.85f * p), Offset(cizgi / 2, cizgi / 2),
                Size(size.width - cizgi, size.height - cizgi), kose, style = Stroke(cizgi))
        }
    })
}

/** "Çalıyor" yazısının yanında beş çubuklu küçük ses dalgası. */
@Composable
internal fun ZilDalgasi(renk: Color, hareketli: Boolean) {
    var t by remember { mutableFloatStateOf(0.4f) }
    if (hareketli) LaunchedEffect(Unit) {
        val bas = withFrameMillis { it }
        while (true) withFrameMillis { t = (it - bas) / 1000f }
    }
    Row(Modifier.height(14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(5) { i ->
            val h = if (hareketli) 0.3f + 0.7f * (0.5f + 0.5f * sin(t * 7.5f + i * 1.3f)) else listOf(.4f, .9f, .6f, 1f, .35f)[i]
            Box(Modifier.width(2.5.dp).fillMaxHeight(h).clip(RoundedCornerShape(2.dp)).background(renk))
        }
    }
}

/** Giden aramada numaranın altında, çalarken soldan sağa ilerleyen ince çizgi. */
@Composable
internal fun CalmaCizgisi(hareketli: Boolean, modifier: Modifier = Modifier) {
    val ilerleme = if (hareketli) rememberInfiniteTransition(label = "çalma")
        .animateFloat(-0.4f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "i") else null
    Box(modifier.width(160.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.16f))
        .drawWithCache {
            val parca = size.width * 0.4f
            onDrawBehind {
                val x = size.width * (ilerleme?.value ?: 0.2f)
                drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.75f to Renk.Nane, 1f to Color.Transparent, startX = x, endX = x + parca), Offset(x, 0f), Size(parca, size.height))
            }
        })
}

/** Gelen aramadaki camla aynı zemin: video oynuyorsa buzlu cam, değilse yarı saydam yüzey (afiş tonuyla). */
internal fun Modifier.afisCami(sekil: androidx.compose.ui.graphics.Shape): Modifier = composed {
    val ton = LocalAfisTonu.current
    if (LocalVideoCami.current != null) this.videoCami(sekil)
        .border(1.dp, ton?.copy(alpha = 0.38f) ?: Color.White.copy(alpha = 0.16f), sekil)
    else this.clip(sekil).background(Renk.Yuzey.copy(alpha = 0.85f).afisTonuyla(ton))
        .border(1.dp, ton?.copy(alpha = 0.38f) ?: Renk.Cizgi, sekil)
}

/** "Halka adın yanında": temanın animasyonu adın üstünde küçük bir halkada; ortasında rehber fotoğrafı ya da harfler. */
@Composable
internal fun AfisMiniHalka(tema: GelenArka, renk: Color, vurgu: Color, hareketli: Boolean, boyut: Dp, ortasi: @Composable () -> Unit) {
    Box(Modifier.size(boyut), contentAlignment = Alignment.Center) {
        when (tema) {
            GelenArka.HALKA -> if (hareketli) SesHalkasi(Modifier.fillMaxSize()) else DonenYay(vurgu, false)
            GelenArka.SADE -> Nabiz(renk, hareketli)
            else -> DonenYay(vurgu, hareketli)
        }
        Box(Modifier.size(boyut * 0.6f)) { ortasi() }
    }
}

@Composable
private fun DonenYay(renk: Color, hareketli: Boolean) {
    val donus = if (hareketli) rememberInfiniteTransition(label = "yay")
        .animateFloat(0f, 360f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "d") else null
    Canvas(Modifier.fillMaxSize()) {
        val r = size.minDimension * 0.4f
        drawCircle(renk.copy(alpha = 0.22f), r, style = Stroke(1.5.dp.toPx()))
        rotate(donus?.value ?: 40f) {
            drawCircle(Brush.sweepGradient(0f to Color.Transparent, 0.55f to Color.Transparent, 1f to renk), r,
                style = Stroke(3.dp.toPx()))
            // Yayın ucu: kesik bitmez, parlak bir noktayla biter.
            drawCircle(renk.copy(alpha = 0.3f), 4.5.dp.toPx(), Offset(center.x + r, center.y))
            drawCircle(renk, 2.4.dp.toPx(), Offset(center.x + r, center.y))
        }
    }
}

/**
 * Geniş ekranda "Yüzü öne al": afiş (video ya da resim) sol tarafta, yüz sütunun ortasına gelecek şekilde kırpılır ve
 * sağ kenarı saydamlaşır; arkada aynı görselin bulanık, karartılmış hali ekranı doldurur.
 */
@Composable
internal fun YuzOdakliAfis(foto: ImageBitmap, video: File?, baslangicMs: Long, modifier: Modifier = Modifier) {
    val yuz by produceState<Offset?>(null, foto) { value = withContext(Dispatchers.Default) { yuzBul(foto) } }
    val odak = yuz ?: Offset(0.5f, 0.42f)
    BoxWithConstraints(modifier) {
        Image(foto, null, Modifier.fillMaxSize()
            .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(34.dp, BlurredEdgeTreatment.Rectangle) else Modifier),
            contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color(0xFF060A10).copy(alpha = if (Build.VERSION.SDK_INT >= 31) 0.48f else 0.72f)))
        val en = maxWidth * 0.62f
        val yogunluk = LocalDensity.current
        val enPx = with(yogunluk) { en.toPx() }
        val boyPx = with(yogunluk) { maxHeight.toPx() }
        val hiza = kirpmaHizasi(foto.width.toFloat(), foto.height.toFloat(), enPx, boyPx, odak)
        Box(Modifier.width(en).fillMaxHeight()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.horizontalGradient(0.68f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            }) {
            Image(foto, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = BiasAlignment(hiza.x, hiza.y))
            if (video != null) AfisVideosu(video, Modifier.fillMaxSize(), baslangicMs = baslangicMs, odak = odak)
        }
    }
}

/**
 * Kırpılan görselde [odak] noktası (0..1) kutunun yatayda ortasına, dikeyde %42'sine gelsin diye hizalama (-1..1).
 * Taşma yoksa o yönde ortalar.
 */
internal fun kirpmaHizasi(gEn: Float, gBoy: Float, kEn: Float, kBoy: Float, odak: Offset): Offset {
    if (gEn <= 0 || gBoy <= 0 || kEn <= 0 || kBoy <= 0) return Offset.Zero
    val o = maxOf(kEn / gEn, kBoy / gBoy)
    fun eksen(g: Float, k: Float, f: Float, hedef: Float): Float {
        val tasma = g * o - k
        if (tasma < 1f) return 0f
        return (2f * (f * g * o - hedef * k) / tasma - 1f).coerceIn(-1f, 1f)
    }
    return Offset(eksen(gEn, kEn, odak.x, 0.5f), eksen(gBoy, kBoy, odak.y, 0.42f))
}

private fun yazilabilir(b: Bitmap): Bitmap =
    if (Build.VERSION.SDK_INT >= 26 && b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b

/** Görseldeki en büyük yüzün merkezi (0..1); bulunamazsa null. Android'in kendi yüz bulucusu, ek kütüphane yok. */
internal fun yuzBul(foto: ImageBitmap): Offset? = runCatching {
    val kaynak = yazilabilir(foto.asAndroidBitmap())
    val olcek = minOf(1f, 480f / kaynak.width)
    val en = ((kaynak.width * olcek).toInt()) and 1.inv()
    val boy = (kaynak.height * olcek).toInt()
    if (en < 2 || boy < 2) return null
    val b = Bitmap.createScaledBitmap(kaynak, en, boy, true).copy(Bitmap.Config.RGB_565, false)
    val yuzler = arrayOfNulls<FaceDetector.Face>(4)
    val n = FaceDetector(en, boy, yuzler.size).findFaces(b, yuzler)
    val f = yuzler.take(n).filterNotNull().filter { it.confidence() >= 0.3f }.maxByOrNull { it.eyesDistance() } ?: return null
    val p = PointF().also { f.getMidPoint(it) }
    Offset(p.x / en, ((p.y + f.eyesDistance() * 0.5f) / boy).coerceIn(0f, 1f))
}.getOrNull()

/** Görselin baskın, canlı rengi (yazılar ve düğmeler için açık ve doygun hale getirilmiş); bulunamazsa null. */
internal fun baskinRenk(foto: ImageBitmap): Color? = runCatching {
    val b = Bitmap.createScaledBitmap(yazilabilir(foto.asAndroidBitmap()), 24, 24, true)
    val kova = FloatArray(12)
    val toplam = Array(12) { FloatArray(3) }
    val hsv = FloatArray(3)
    for (y in 0 until 24) for (x in 0 until 24) {
        val p = b.getPixel(x, y)
        android.graphics.Color.colorToHSV(p, hsv)
        val agirlik = hsv[1] * hsv[2] * (if (hsv[2] < 0.15f) 0f else 1f)
        if (agirlik <= 0.02f) continue
        val i = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
        kova[i] += agirlik
        toplam[i][0] += android.graphics.Color.red(p) * agirlik
        toplam[i][1] += android.graphics.Color.green(p) * agirlik
        toplam[i][2] += android.graphics.Color.blue(p) * agirlik
    }
    val en = kova.indices.maxByOrNull { kova[it] } ?: return null
    if (kova[en] < 1f) return null
    val t = toplam[en]
    android.graphics.Color.colorToHSV(android.graphics.Color.rgb((t[0] / kova[en]).toInt(), (t[1] / kova[en]).toInt(), (t[2] / kova[en]).toInt()), hsv)
    hsv[1] = hsv[1].coerceIn(0.35f, 0.7f)
    hsv[2] = 0.95f
    Color(android.graphics.Color.HSVToColor(hsv))
}.getOrNull()

/** Afiş tonuyla karıştırılmış düğme zemini. */
internal fun Color.afisTonuyla(ton: Color?, oran: Float = 0.32f): Color = if (ton == null) this else lerp(this, ton, oran).copy(alpha = alpha)

