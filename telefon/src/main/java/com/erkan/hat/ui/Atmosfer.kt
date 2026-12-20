package com.erkan.hat.ui

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Atmosfer: gelen arama ekranının zemini günün saatine göre gökyüzü olur. İnternet ve konum izni kullanılmaz:
 * güneşin gökteki yüksekliği tarihten, saatten ve saat diliminden hesaplanır (Türkiye saatinde ülkenin ortası,
 * başka dilimde dilimin boylamı). Renkler saat dilimleri arasında atlamaz, güneşin yüksekliğiyle yumuşakça geçer.
 */
object Atmosfer {
    /** Ekran testleri için sabit an (epoch ms); null: şimdiki saat. */
    @Volatile internal var sabitZaman: Long? = null
    internal var sabitDilim: TimeZone? = null

    class Hal(
        /** Güneşin ufuktan yüksekliği, derece. */
        val gunes: Float,
        /** Güneş doğuda mı (öğleden önce). */
        val sabah: Boolean,
        /** Güneşin ve ayın yatay konumu (0 sol/doğu, 1 sağ/batı). */
        val gunesX: Float,
        val ayX: Float,
        /** Ayın ufuktan yüksekliği, derece. */
        val ay: Float,
        /** Ayın evresi: 0 yeni ay, 0.5 dolunay. */
        val ayEvresi: Float,
    ) {
        val ust: Color
        val orta: Color
        val ufuk: Color
        /** 0..1: yıldızların görünürlüğü. */
        val gece = adim(-3.5f, -13f, gunes)
        /** 0..1: bulutların görünürlüğü. */
        val gunduz = adim(-7f, 6f, gunes)
        /** 0..1: altın saat / alacakaranlık; afiş ve videoya ışık en çok bu saatlerde düşer. */
        val alaca = adim(-11f, -3f, gunes) * (1f - adim(5f, 16f, gunes))
        /** 0..1: ayın görünürlüğü (gökte ve ortalık karanlıkken). */
        val ayGorunur = adim(-1f, 6f, ay) * adim(-1f, -7f, gunes)

        init {
            val k = KARELER
            val i = k.indexOfLast { it.y <= gunes }.coerceIn(0, k.size - 2)
            val a = k[i]; val b = k[i + 1]
            val u = adim(a.y, b.y, gunes)
            fun ufukRengi(x: Kare) = Color(if (sabah) x.ufukSabah else x.ufukAksam)
            ust = lerp(Color(a.ust), Color(b.ust), u)
            orta = lerp(Color(a.orta), Color(b.orta), u)
            ufuk = lerp(ufukRengi(a), ufukRengi(b), u)
        }
    }

    private class Kare(val y: Float, val ust: Long, val orta: Long, val ufukSabah: Long, val ufukAksam: Long)

    // Güneşin yüksekliğine göre gökyüzü: üst, orta ve ufuk rengi. Sabah ufku pembe-şeftali, akşam turuncu-kızıl.
    private val KARELER = listOf(
        Kare(-90f, 0xFF03050F, 0xFF081230, 0xFF0C1A3A, 0xFF0C1A3A),
        Kare(-17f, 0xFF03050F, 0xFF081230, 0xFF0C1A3A, 0xFF0C1A3A),
        Kare(-10f, 0xFF050A1E, 0xFF111B42, 0xFF2C3260, 0xFF36244E),
        Kare(-4.5f, 0xFF0C1532, 0xFF283063, 0xFF84597A, 0xFF934654),
        Kare(0f, 0xFF16234A, 0xFF46467A, 0xFFD3896C, 0xFFD6653F),
        Kare(5f, 0xFF1D3862, 0xFF5A6690, 0xFFE3A47A, 0xFFE6874E),
        Kare(14f, 0xFF204D7C, 0xFF3D78A1, 0xFF94B6C9, 0xFF9DB2C0),
        Kare(32f, 0xFF1D5383, 0xFF2D6C95, 0xFF739EB6, 0xFF739EB6),
        Kare(90f, 0xFF1D5383, 0xFF2D6C95, 0xFF739EB6, 0xFF739EB6),
    )

    fun hal(ms: Long = sabitZaman ?: System.currentTimeMillis(), dilim: TimeZone = sabitDilim ?: TimeZone.getDefault()): Hal {
        val (enlem, boylam) = konum(dilim)
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = ms }
        val saat = c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60f + c.get(Calendar.SECOND) / 3600f
        val g = (2 * PI / 365.0 * (c.get(Calendar.DAY_OF_YEAR) - 1 + (saat - 12) / 24.0))
        // NOAA yaklaşık güneş formülleri: eğim ve zaman denklemi (dakika).
        val egim = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) +
            0.000907 * sin(2 * g) - 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        val zd = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
        val gercekGunes = saat * 60 + zd + 4 * boylam
        val saatAcisi = normal(gercekGunes / 4 - 180)
        val gunes = yukseklik(enlem, egim, saatAcisi)
        // Ay: evresi bilinen bir yeni aydan (6 Ocak 2000 18:14 UTC); güneşin evre kadar gerisinden gelir.
        val evre = (((ms - 947_182_440_000L) / 86_400_000.0 / 29.530588) % 1.0).let { if (it < 0) it + 1 else it }
        val ayAcisi = normal(saatAcisi - evre * 360)
        val ay = yukseklik(enlem, 0.0, ayAcisi)
        return Hal(gunes.toFloat(), saatAcisi < 0, yatay(saatAcisi), yatay(ayAcisi), ay.toFloat(), evre.toFloat())
    }

    private fun konum(dilim: TimeZone): Pair<Double, Double> = when (dilim.id) {
        "Europe/Istanbul", "Asia/Istanbul", "Turkey" -> 39.5 to 32.5
        else -> 40.0 to dilim.rawOffset / 3_600_000.0 * 15.0
    }

    private fun normal(a: Double): Double { var x = a % 360; if (x > 180) x -= 360; if (x < -180) x += 360; return x }

    private fun yukseklik(enlem: Double, egim: Double, saatAcisi: Double): Double {
        val f = Math.toRadians(enlem)
        val s = sin(f) * sin(egim) + cos(f) * cos(egim) * cos(Math.toRadians(saatAcisi))
        return Math.toDegrees(asin(s.coerceIn(-1.0, 1.0)))
    }

    /** Saat açısından ekrandaki yatay konum: doğuşta sol kenara yakın, öğlende ortada, batışta sağda. */
    private fun yatay(saatAcisi: Double) = (0.5 + saatAcisi / 220.0).toFloat().coerceIn(0.07f, 0.93f)

    /** Gök animasyonları açık mı: gelen arama animasyonları ve sistemin animasyon ayarı. */
    internal fun canli() = Gorunum.gelenHareket && ValueAnimator.areAnimatorsEnabled()
}

internal fun adim(a: Float, b: Float, x: Float): Float {
    val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

/** Gökyüzü durumu: saatin hali (yarım dakikada bir yenilenir) ve yıldızlar için kesintisiz zaman (sn). */
internal class GokDurumu(hal: Atmosfer.Hal, val zaman: MutableFloatState) {
    var hal by mutableStateOf(hal)
}

@Composable
internal fun rememberGok(): GokDurumu {
    val d = remember { GokDurumu(Atmosfer.hal(), mutableFloatStateOf(0f)) }
    val canli = Atmosfer.canli()
    LaunchedEffect(Unit) { while (true) { delay(30_000); d.hal = Atmosfer.hal() } }
    LaunchedEffect(canli) {
        if (!canli) return@LaunchedEffect
        val bas = withFrameMillis { it }
        while (true) withFrameMillis { d.zaman.floatValue = (it - bas) / 1000f }
    }
    return d
}

private class GokYildizi(val x: Float, val y: Float, val r: Float, val a: Float, val f: Float, val p: Float, val renk: Color)

private val YILDIZLAR: List<GokYildizi> by lazy {
    val rnd = java.util.Random(7)
    val renkler = listOf(Color.White, Color.White, Color(0xFFD6E4FF), Color(0xFFFFEBD2))
    List(190) {
        val y = rnd.nextFloat().let { it * it * 0.62f + it * 0.06f }
        GokYildizi(rnd.nextFloat(), y, 0.45f + rnd.nextFloat().let { it * it } * 1.25f, 0.30f + rnd.nextFloat() * 0.70f,
            0.5f + rnd.nextFloat() * 1.9f, rnd.nextFloat() * 6.28f, renkler[rnd.nextInt(renkler.size)])
    }
}

/** Koyu degradelerde bantlaşmayı kıran ince gren (titreşimsiz, sabit). */
private val GREN: ImageBitmap by lazy {
    val n = 96
    val rnd = java.util.Random(11)
    val px = IntArray(n * n) {
        val v = rnd.nextInt(256)
        if (v < 128) (v / 128f * 14).toInt() shl 24 else ((v - 128) / 128f * 14).toInt().shl(24) or 0xFFFFFF
    }
    android.graphics.Bitmap.createBitmap(px, n, n, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/**
 * Temanın zemini yerine tam gökyüzü: degrade, ufuk ışıması, güneş ya da ay, yıldızlar ve bulutlar.
 * [saydamlik] Mica/saydam arka planda gök duvar kâğıdının üstüne hafifçe biner.
 */
internal fun Modifier.atmosferGoku(gok: GokDurumu, saydamlik: Float = 1f): Modifier = drawWithCache {
    val gren = ShaderBrush(ImageShader(GREN, TileMode.Repeated, TileMode.Repeated))
    val katman = Paint().apply { alpha = saydamlik }
    // Renkler yalnız saat veya ölçü değişince hazırlanır, yıldızlar her karede ilerler.
    val h = gok.hal
    val koyu = Color(0xFF04060C)
    val zemin = Brush.verticalGradient(
        0f to h.ust, 0.40f to h.orta, 0.58f to h.ufuk,
        0.70f to lerp(h.ufuk, koyu, 0.62f), 0.84f to lerp(h.ufuk, koyu, 0.88f), 1f to koyu)
    val alt = Brush.verticalGradient(0.48f to Color.Transparent, 0.70f to Color.Black.copy(alpha = 0.22f),
        1f to Color.Black.copy(alpha = 0.45f))
    onDrawBehind {
        val t = gok.zaman.floatValue
        val ciz: DrawScope.() -> Unit = {
            val ufukY = size.height * 0.58f
            drawRect(zemin)
            ufukIsimasi(h, ufukY)
            yildizlar(h, t, size.height * 0.66f, ufukY)
            bulutlar(h, t, ufukY)
            gunesCiz(h, ufukY)
            ayCiz(h, ufukY, minOf(size.minDimension * 0.042f, 17f * density))
            kayanYildiz(h, t, ufukY)
            // Yazıların okunduğu alt yarı biraz daha koyu kalır.
            drawRect(alt)
            drawRect(gren)
        }
        if (saydamlik < 1f) drawIntoCanvas { c ->
            c.saveLayer(Rect(Offset.Zero, size), katman)
            ciz()
            c.restore()
        } else ciz()
    }
}

/**
 * Afiş ya da videonun üstüne yalnız saatin ışığı: sabah ve akşam üstten sıcak bir ton, gece lacivert bir
 * karartma ile üst kısımda ay ve yıldızlar. Öğle saatlerinde neredeyse hiçbir şey düşmez; yüz açık kalır.
 */
@Composable
internal fun AtmosferIsigi(modifier: Modifier = Modifier) {
    val gok = rememberGok()
    Box(modifier.drawWithCache {
        val h = gok.hal
        val g = h.gece
        val a = h.alaca
        val isik = Brush.verticalGradient(
            0f to h.ust.copy(alpha = 0.66f * g + 0.42f * a),
            0.30f to lerp(h.ust, h.ufuk, 0.5f).copy(alpha = 0.30f * g + 0.22f * a),
            0.55f to h.ufuk.copy(alpha = 0.10f * g + 0.10f * a),
            0.75f to Color.Transparent)
        val m = Offset(size.width * h.gunesX, size.height * 0.05f)
        val ufuk = if (h.gunes > -8f) Brush.radialGradient(listOf(h.ufuk.copy(alpha = 0.55f * a),
            h.ufuk.copy(alpha = 0.16f * a), Color.Transparent), m, size.width * 0.85f) else null
        onDrawBehind {
            val t = gok.zaman.floatValue
            drawRect(isik)
            if (ufuk != null) drawCircle(ufuk, size.width * 0.85f, m)
            val ustBant = size.height * 0.30f
            yildizlar(h, t, ustBant, ustBant, yogunluk = 0.6f)
            if (h.ayGorunur * g > 0f) {
                val ayY = size.height * (0.065f + 0.05f * (1f - adim(0f, 50f, h.ay)))
                ayCiz(h, null, minOf(size.minDimension * 0.05f, 20f * density), Offset(size.width * h.ayX, ayY))
            }
            kayanYildiz(h, t, ustBant)
        }
    })
}

private fun DrawScope.ufukIsimasi(h: Atmosfer.Hal, ufukY: Float) {
    // Güneş ufka yakınken (altında da) ufukta geniş, sıcak bir ışıma; batı ya da doğu yönünde.
    val k = adim(-12f, -2f, h.gunes) * (1f - adim(6f, 20f, h.gunes))
    if (k <= 0f) return
    val m = Offset(size.width * h.gunesX, ufukY)
    val r = size.width * 0.9f
    scale(1.9f, 0.55f, m) {
        drawCircle(Brush.radialGradient(listOf(h.ufuk.copy(alpha = 0.75f * k), h.ufuk.copy(alpha = 0.22f * k),
            Color.Transparent), m, r), r, m)
    }
}

private fun gokY(yukseklik: Float, ufukY: Float, tepe: Float): Float =
    ufukY - sqrt((yukseklik / 70f).coerceIn(0f, 1f)) * (ufukY - tepe)

private fun DrawScope.gunesCiz(h: Atmosfer.Hal, ufukY: Float) {
    if (h.gunes < -4f) return
    val gorunur = adim(-4f, 1f, h.gunes)
    val m = Offset(size.width * h.gunesX, gokY(h.gunes, ufukY, size.height * 0.07f) + (1f - gorunur) * size.minDimension * 0.03f)
    val alcak = 1f - adim(2f, 22f, h.gunes)
    val sicak = lerp(Color(0xFFFFF4DC), Color(0xFFFFA866), alcak)
    val r = minOf(size.minDimension * 0.036f, 14f * density)
    val hale = minOf(size.minDimension * 0.62f, 260f * density)
    drawCircle(Brush.radialGradient(listOf(sicak.copy(alpha = 0.34f * gorunur), sicak.copy(alpha = 0.10f * gorunur), Color.Transparent),
        m, hale), hale, m)
    drawCircle(Brush.radialGradient(listOf(sicak.copy(alpha = 0.55f * gorunur), Color.Transparent), m, r * 3.2f), r * 3.2f, m)
    drawCircle(Brush.radialGradient(0f to Color.White.copy(alpha = gorunur), 0.62f to lerp(Color.White, sicak, 0.5f).copy(alpha = gorunur),
        1f to sicak.copy(alpha = 0f), center = m, radius = r * 1.25f), r * 1.25f, m)
}

private fun DrawScope.yildizlar(h: Atmosfer.Hal, t: Float, alanY: Float, solmaY: Float, yogunluk: Float = 1f) {
    if (h.gece <= 0f) return
    val olcek = density * 1.05f
    for ((i, y) in YILDIZLAR.withIndex()) {
        if (yogunluk < 1f && i % 5 >= (yogunluk * 5).toInt()) continue
        val py = y.y / 0.68f * alanY
        val sol = 1f - adim(solmaY * 0.55f, solmaY, py)
        if (sol <= 0f) continue
        val goz = 0.70f + 0.30f * sin(t * y.f + y.p)
        val al = y.a * goz * sol * h.gece
        val m = Offset(y.x * size.width, py)
        val r = y.r * olcek
        if (y.r > 1.35f) drawCircle(Brush.radialGradient(listOf(y.renk.copy(alpha = 0.22f * al), Color.Transparent), m, r * 4.5f), r * 4.5f, m)
        drawCircle(y.renk.copy(alpha = al), r, m)
    }
}

private class Bulut(val x: Float, val y: Float, val r: Float, val a: Float, val parca: List<FloatArray>)

// Her bulut, yan yana binen yumuşak öbeklerden oluşur: üstü kabarık, altı düz.
private val BULUTLAR: List<Bulut> by lazy {
    val rnd = java.util.Random(23)
    listOf(
        floatArrayOf(0.20f, 0.19f, 0.17f, 0.15f), floatArrayOf(0.74f, 0.27f, 0.13f, 0.13f),
        floatArrayOf(0.47f, 0.40f, 0.20f, 0.10f), floatArrayOf(1.02f, 0.11f, 0.11f, 0.10f),
        floatArrayOf(0.02f, 0.47f, 0.14f, 0.08f),
    ).map { b ->
        val n = 6 + rnd.nextInt(3)
        Bulut(b[0], b[1], b[2], b[3], List(n) { i ->
            val u = i / (n - 1f) * 2f - 1f
            val boy = 0.40f + (1f - u * u) * 0.38f + rnd.nextFloat() * 0.14f
            floatArrayOf(u * 1.25f + (rnd.nextFloat() - 0.5f) * 0.2f, -boy * 0.42f + 0.10f, boy)
        })
    }
}

private fun DrawScope.bulutlar(h: Atmosfer.Hal, t: Float, ufukY: Float) {
    val k = h.gunduz
    if (k <= 0f) return
    // Altın saatte bulutların altı ufkun rengini alır; gündüz beyaz, alacakaranlıkta soluk pembe-mor.
    val altin = 1f - adim(4f, 16f, h.gunes)
    val ust = lerp(Color.White, Color(0xFFFFE6D2), altin * 0.6f)
    val alt = lerp(Color(0xFFDCE6F0), lerp(h.ufuk, Color(0xFFFF9F7A), 0.25f), altin * 0.9f)
    val en = size.width
    for ((i, b) in BULUTLAR.withIndex()) {
        val hiz = 0.0030f + i * 0.0009f
        val x = (((b.x + t * hiz) % 1.35f) - 0.17f) * en
        val m = Offset(x, ufukY * b.y / 0.58f)
        val r = en * b.r
        val al = b.a * k * (1.3f - 0.3f * altin)
        // Düz taban
        scale(3.0f, 0.30f, m) {
            drawCircle(Brush.radialGradient(listOf(alt.copy(alpha = al * 0.8f), alt.copy(alpha = al * 0.3f), Color.Transparent), m, r), r, m)
        }
        for (p in b.parca) {
            val c = Offset(m.x + p[0] * r, m.y + p[1] * r)
            val pr = r * p[2]
            val renk = lerp(alt, ust, (0.5f - p[1]).coerceIn(0f, 1f))
            scale(1.35f, 0.82f, c) {
                drawCircle(Brush.radialGradient(0f to renk.copy(alpha = al), 0.55f to renk.copy(alpha = al * 0.55f),
                    1f to Color.Transparent, center = c - Offset(0f, pr * 0.15f), radius = pr), pr, c)
            }
        }
    }
}

/** Ay: hafif hale, evreye göre aydınlık kısım (sonlandırıcı elips), sönük toprak ışığı ve birkaç koyu leke. */
private fun DrawScope.ayCiz(h: Atmosfer.Hal, ufukY: Float?, r: Float, konum: Offset? = null) {
    val k = h.ayGorunur
    if (k <= 0f) return
    val m = konum ?: Offset(size.width * h.ayX, gokY(h.ay, ufukY ?: 0f, size.height * 0.08f))
    val ak = Color(0xFFEEF2FF)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFB4C8FF).copy(alpha = 0.20f * k), Color.Transparent), m, r * 5f), r * 5f, m)
    drawCircle(ak.copy(alpha = 0.07f * k), r, m)
    val e = h.ayEvresi
    val buyuyen = e < 0.5f
    val c = cos(2 * PI.toFloat() * e)
    val rx = r * kotlin.math.abs(c)
    val hilal = c > 0f // ilk ve son dördün arası değilse yarımdan az aydınlık
    val yol = Path().apply {
        moveTo(m.x, m.y - r)
        arcTo(Rect(m, r), -90f, 180f, false)
        arcTo(Rect(m.x - rx, m.y - r, m.x + rx, m.y + r), 90f, if (hilal) -180f else 180f, false)
        close()
    }
    val ayna: DrawScope.() -> Unit = {
        drawPath(yol, Brush.radialGradient(listOf(Color.White.copy(alpha = k), ak.copy(alpha = 0.92f * k)), m - Offset(r * 0.3f, r * 0.3f), r * 1.4f))
        clipPath(yol) {
            drawCircle(Color(0xFF8D96B0).copy(alpha = 0.22f * k), r * 0.26f, m + Offset(r * 0.25f, -r * 0.20f))
            drawCircle(Color(0xFF8D96B0).copy(alpha = 0.18f * k), r * 0.18f, m + Offset(-r * 0.15f, r * 0.32f))
            drawCircle(Color(0xFF8D96B0).copy(alpha = 0.14f * k), r * 0.12f, m + Offset(r * 0.42f, r * 0.30f))
        }
    }
    if (buyuyen) ayna() else scale(-1f, 1f, m) { ayna() }
}

/** Gece arada bir, üst kısımda kısa ve soluk bir kayan yıldız (yaklaşık 13 saniyede bir). */
private fun DrawScope.kayanYildiz(h: Atmosfer.Hal, t: Float, altY: Float) {
    if (h.gece < 0.6f || t <= 0f) return
    val dongu = 13f
    val n = (t / dongu).toInt()
    val u = (t - n * dongu) / 0.9f
    if (u > 1f) return
    val rnd = java.util.Random(n * 31L + 5)
    val bas = Offset(size.width * (0.25f + rnd.nextFloat() * 0.6f), altY * (0.08f + rnd.nextFloat() * 0.35f))
    val yon = Offset(-size.width * 0.32f, size.width * 0.14f)
    val bas2 = bas + yon * u
    val kuyruk = bas + yon * (u - 0.35f).coerceAtLeast(0f)
    val al = sin(PI.toFloat() * u) * 0.85f * h.gece
    drawLine(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = al)), kuyruk, bas2), kuyruk, bas2,
        strokeWidth = size.minDimension * 0.0045f, cap = StrokeCap.Round)
}
