package com.erkan.hat.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/*
 * Çağrı ekranlarının ortak ışık ve çizgi efektleri: gelen, giden, süren arama ve yüzer kart aynı dili konuşsun diye
 * tek yerde durur. Renkler hep çağırandan gelir (tema ya da kişi rengi).
 */

/** 0..1 arasını başta ve sonda yavaşlatır. */
internal fun yumusat(x: Float): Float = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** Kenarı görünmeyen geçiş: doğrusal geçişte ışığın bittiği yer çember gibi seçiliyordu. */
internal fun yumusakGecis(renk: Color, ters: Boolean = false): Array<Pair<Float, Color>> = Array(9) { i ->
    val t = i / 8f
    t to renk.copy(alpha = renk.alpha * yumusat(if (ters) t else 1f - t))
}

/** Çağrı efektlerinde kişinin rengi: rehberde olmayan numaranın rengi koyu gridir, ışık olarak seçilmez; tema rengine kayar. */
internal fun isikRengi(kisi: Color): Color = if (kisi.luminance() < 0.12f) lerp(Color(0xFF93A0B4), Renk.Nane, 0.5f) else kisi

/** Merkezden dışa sönen yumuşak ışık. */
internal fun yumusakIsik(renk: Color, merkez: Offset, yaricap: Float): Brush =
    Brush.radialGradient(*yumusakGecis(renk), center = merkez, radius = yaricap.coerceAtLeast(1f))

/** Verilen noktalardan geçen pürüzsüz eğri (köşesiz); [yol] yeniden kullanılır. */
internal inline fun puruzsuz(yol: Path, adet: Int, nokta: (Int) -> Offset) {
    yol.reset()
    var once = nokta(0)
    yol.moveTo(once.x, once.y)
    for (i in 1..adet) {
        val n = nokta(i)
        yol.quadraticTo(once.x, once.y, (once.x + n.x) / 2f, (once.y + n.y) / 2f)
        once = n
    }
    yol.lineTo(once.x, once.y)
}

/** Yolu ışıltılı çizer: geniş soluk hale, dar hale, çizginin kendisi ve içinde ince parlak öz. */
internal fun DrawScope.isiltiliYol(yol: Path, renk: Color, kalinlik: Float = 2.2.dp.toPx(), saydamlik: Float = 1f) {
    fun cizgi(k: Float) = Stroke(k, cap = StrokeCap.Round, join = StrokeJoin.Round)
    // Kat kat incelen hale: tek kat kalın çizgi kenarlı bir şerit gibi görünüyordu.
    drawPath(yol, renk.copy(alpha = 0.035f * saydamlik), style = cizgi(kalinlik * 7.5f))
    drawPath(yol, renk.copy(alpha = 0.05f * saydamlik), style = cizgi(kalinlik * 5.2f))
    drawPath(yol, renk.copy(alpha = 0.08f * saydamlik), style = cizgi(kalinlik * 3.4f))
    drawPath(yol, renk.copy(alpha = 0.14f * saydamlik), style = cizgi(kalinlik * 2f))
    drawPath(yol, renk.copy(alpha = saydamlik), style = cizgi(kalinlik))
    drawPath(yol, lerp(renk, Color.White, 0.55f).copy(alpha = 0.55f * saydamlik), style = cizgi(kalinlik * 0.38f))
}

/**
 * Hat'ın boydan boya çizgisi. Gelen aramada zil, görüşmede konuşma gibi [genlik] ile kabarır. Yol her karede yeniden
 * ayrılmaz; bir çizim alanı bir nesne tutar.
 */
internal class HatCizgisi {
    private val yol = Path()

    /**
     * [bosluk]: avatarın merkezi (x) ve yarıçapı; çizgi avatara yaklaşırken düzleşir, altından sivri uç çıkmaz.
     * [vuru]: 0..1, numara çevrilirken çizgide ilerleyen ışığın yeri; null yok.
     */
    fun ciz(alan: DrawScope, sol: Float, en: Float, orta: Float, yukseklik: Float, genlik: Float, t: Float, renk: Color,
            kalinlik: Float = 0f, bosluk: Pair<Float, Float>? = null, vuru: Float? = null, vuruRengi: Color = renk) = with(alan) {
        val adet = (en / 2.5.dp.toPx()).toInt().coerceIn(40, 420)
        puruzsuz(yol, adet) { i ->
            val u = i / adet.toFloat()
            val x = sol + en * u
            val zarf = sin(PI.toFloat() * u) *
                (bosluk?.let { (mx, r) -> yumusat((abs(x - mx) - r * 0.8f) / (r * 0.9f)) } ?: 1f)
            val d = sin(u * 42f + t * 6.2f) * sin(u * 9.4f - t * 1.7f + 1f) + 0.39f * sin(u * 126f + t * 11f)
            Offset(x, orta + zarf * genlik * d * yukseklik * 0.62f)
        }
        drawLine(renk.copy(alpha = 0.14f), Offset(sol, orta), Offset(sol + en, orta), 1.dp.toPx())
        isiltiliYol(yol, renk, if (kalinlik > 0f) kalinlik else 2.2.dp.toPx())
        if (vuru != null) {
            val yari = en * 0.2f
            val m = sol - yari + (en + 2 * yari) * vuru
            val firca = { a: Float -> Brush.horizontalGradient(0f to Color.Transparent, 0.65f to vuruRengi.copy(alpha = a),
                1f to Color.Transparent, startX = m - yari, endX = m + yari) }
            drawPath(yol, firca(0.28f), style = Stroke(9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(yol, firca(1f), style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
