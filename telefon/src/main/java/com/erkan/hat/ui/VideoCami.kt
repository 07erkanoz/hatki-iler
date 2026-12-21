package com.erkan.hat.ui

import android.graphics.Bitmap
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Gelen aramada video oynarken düğmelerin "buzlu cam" zemini. Videodan saniyede ~15 küçük kare alınır; düğme kendi
 * altına düşen parçayı bulanık çizer. Video hazır olana kadar kapak resmi ([yedek], ekranı kırparak dolduran) kullanılır.
 */
/**
 * [ton]: camın rengi; koyu, içinde temanın renginden hafif bir ton. [arka]: videosuz temada zeminin çizildiği katman;
 * düğme kendi altına düşen parçasını bulanık çizer (Mica gibi). Katman canlıdır: tema hareket ettikçe cam da değişir.
 */
internal class VideoCami(val yedek: ImageBitmap?, val ton: Color, val arka: androidx.compose.ui.graphics.layer.GraphicsLayer? = null) {
    internal var kare: Bitmap? = null
        set(v) { if (field !== v) { field = v; kareResmi = v?.asImageBitmap() } }
    internal var kareResmi: ImageBitmap? = null
        private set
    internal val surum = mutableIntStateOf(0)
    internal var ekran: LayoutCoordinates? = null
}

internal val LocalVideoCami = staticCompositionLocalOf<VideoCami?> { null }

private const val KUCULTME = 10

/** [TextureView]'deki videodan düzenli aralıklarla küçük kare alır. */
@Composable
internal fun VideoKaresiAl(cam: VideoCami?, gorunum: () -> TextureView?, hazir: Boolean) {
    LaunchedEffect(cam, hazir) {
        if (cam == null || !hazir) return@LaunchedEffect
        while (true) {
            runCatching {
                val tv = gorunum()
                if (tv != null && tv.isAvailable && tv.width > 0 && tv.height > 0) {
                    val en = (tv.width / KUCULTME).coerceAtLeast(1)
                    val boy = (tv.height / KUCULTME).coerceAtLeast(1)
                    val b = cam.kare?.takeIf { it.width == en && it.height == boy }
                        ?: Bitmap.createBitmap(en, boy, Bitmap.Config.ARGB_8888)
                    tv.getBitmap(b)
                    cam.kare = b
                    cam.surum.intValue++
                }
            }
            delay(66)
        }
    }
}

/** Düğmenin zemini: altındaki videonun bulanık parçası ve üstünde hafif koyu cam. Cam yoksa hiçbir şey yapmaz. */
internal fun Modifier.videoCami(sekil: Shape, ton: Color? = null): Modifier = composed {
    val cam = LocalVideoCami.current ?: return@composed this
    var konum by remember { mutableStateOf<Rect?>(null) }
    val katman = rememberGraphicsLayer()
    // Bulanıklık her karede yeniden kurulmaz.
    val yogunluk = androidx.compose.ui.platform.LocalDensity.current
    val videoBulanik = remember(yogunluk) { with(yogunluk) { BlurEffect(14.dp.toPx(), 14.dp.toPx(), TileMode.Clamp) } }
    val temaBulanik = remember(yogunluk) { with(yogunluk) { BlurEffect(18.dp.toPx(), 18.dp.toPx(), TileMode.Clamp) } }
    this.onGloballyPositioned { c ->
        cam.ekran?.takeIf { it.isAttached }?.let { e -> konum = e.localBoundingBoxOf(c) }
    }.clip(sekil).drawBehind {
        cam.surum.intValue
        val r = konum
        val ekran = cam.ekran
        if (r != null && ekran != null && ekran.size.width > 0) {
            val canli = cam.kare
            val kaynak: ImageBitmap?
            val sol: Float; val ust: Float; val olcek: Float
            if (canli != null) {
                kaynak = cam.kareResmi
                olcek = canli.width / ekran.size.width.toFloat()
                sol = 0f; ust = 0f
            } else if (cam.yedek != null) {
                // Kapak resmi ekranı kırparak doldurur (ContentScale.Crop).
                kaynak = cam.yedek
                olcek = minOf(cam.yedek.width / ekran.size.width.toFloat(), cam.yedek.height / ekran.size.height.toFloat())
                sol = (cam.yedek.width - ekran.size.width * olcek) / 2f
                ust = (cam.yedek.height - ekran.size.height * olcek) / 2f
            } else { kaynak = null; olcek = 1f; sol = 0f; ust = 0f }
            val arka = cam.arka
            if (kaynak == null && arka != null) {
                katman.renderEffect = temaBulanik
                katman.record(IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))) {
                    translate(-r.left, -r.top) { drawLayer(arka) }
                }
                drawLayer(katman)
            }
            if (kaynak != null) {
                val x = (sol + r.left * olcek).roundToInt().coerceIn(0, kaynak.width - 1)
                val y = (ust + r.top * olcek).roundToInt().coerceIn(0, kaynak.height - 1)
                val en = (r.width * olcek).roundToInt().coerceIn(1, kaynak.width - x)
                val boy = (r.height * olcek).roundToInt().coerceIn(1, kaynak.height - y)
                katman.renderEffect = videoBulanik
                katman.record(IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))) {
                    drawImage(kaynak, IntOffset(x, y), IntSize(en, boy),
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
                }
                drawLayer(katman)
            }
        }
        drawRect(ton ?: cam.ton)
    }
}
