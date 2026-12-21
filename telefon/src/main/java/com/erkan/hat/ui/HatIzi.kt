package com.erkan.hat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/**
 * Hat izi: her numaradan hep aynı çıkan bir dalga çizgisi ve renk. Numaranın son on hanesinden bir tohum alınır
 * (+90 ile 0'lı yazım aynı izi verir); ondan üç dalganın sıklığı, kayması, zarfı ve renk tonu üretilir.
 * İnternet ya da kayıt yok, her seferinde yeniden hesaplanır.
 */
object HatIzi {
    class Ozellik(
        val f1: Float, val f2: Float, val f3: Float, val a: Float,
        val p1: Float, val p2: Float, val p3: Float,
        val ton: Float, val keskin: Float, val b: Float, val c: Int,
    )

    private val onbellek = HashMap<String, Ozellik>()

    /**
     * İzin anahtarı: numaranın başında 0 olan on bir haneli yazımı (0532…; +90 ile yazılan da aynı izi verir).
     * On haneden kısa numarada rakamların kendisi, rakam yoksa (ör. yalnız ad) metnin kendisi.
     */
    fun anahtar(numara: String): String {
        val k = com.erkan.hat.numaraAnahtari(numara)
        return when {
            k.length == 10 -> "0$k"
            k.isNotEmpty() -> k
            else -> numara
        }
    }

    private fun tohum(anahtar: String): Int {
        var h = 0x811C9DC5.toInt()
        for (c in anahtar) { h = h xor c.code; h *= 16777619 }
        return h
    }

    fun ozellik(numara: String): Ozellik = synchronized(onbellek) {
        val k = anahtar(numara)
        onbellek.getOrPut(k) {
            var t = tohum(k)
            fun r(): Float {
                t += 0x6D2B79F5
                var x = (t xor (t ushr 15)) * (1 or t)
                x = (x + (x xor (x ushr 7)) * (61 or x)) xor x
                return ((x xor (x ushr 14)).toLong() and 0xFFFFFFFFL).toFloat() / 4294967296f
            }
            Ozellik(
                f1 = 14 + r() * 26, f2 = 3 + r() * 7, f3 = 45 + r() * 80, a = 0.22f + r() * 0.35f,
                p1 = r() * 6.28f, p2 = r() * 6.28f, p3 = r() * 6.28f,
                ton = (r() * 360).toInt().toFloat(), keskin = 0.6f + r() * 0.8f, b = r() * 0.7f, c = 2 + (r() * 3).toInt(),
            )
        }
    }

    /** İzin rengi; [acik] HSL açıklığı (koyu zemin için 0.72). */
    fun renk(numara: String, acik: Float = 0.72f): Color = Color.hsl(ozellik(numara).ton, 0.78f, acik)

    /**
     * u (0..1) noktasında izin yüksekliği, yaklaşık -1.4..1.4. [t] saniye: verilirse yalnız en ince dalga kayar,
     * çizginin tanınan biçimi değişmez.
     */
    fun deger(o: Ozellik, u: Float, t: Float = 0f): Float {
        val zarf = sin(PI.toFloat() * u).coerceAtLeast(0f).pow(o.keskin) *
            (1 - o.b + o.b * abs(sin(PI.toFloat() * u * o.c)))
        val v = sin(u * o.f1 + o.p1) * sin(u * o.f2 + o.p2) + o.a * sin(u * o.f3 + o.p3 - t * 9f)
        return zarf * v
    }

    fun yol(o: Ozellik, sol: Float, en: Float, orta: Float, genlik: Float, adim: Int = 240, t: Float = 0f): Path {
        val p = Path()
        puruzsuz(p, adim) { i ->
            val u = i / adim.toFloat()
            Offset(sol + en * u, orta + deger(o, u, t) * genlik)
        }
        return p
    }
}

/** İzi verilen alana çizer: soluk orta çizgi, ışıltı ve çizginin kendisi. */
internal fun DrawScope.izCiz(numara: String, sol: Float, en: Float, orta: Float, genlik: Float, kalinlik: Float,
                             isik: Boolean = true, t: Float = 0f, renk: Color = HatIzi.renk(numara), saydamlik: Float = 1f) {
    val o = HatIzi.ozellik(numara)
    val yol = HatIzi.yol(o, sol, en, orta, genlik, adim = if (en > 400f) 260 else 120, t = t)
    drawLine(renk.copy(alpha = 0.14f * saydamlik), Offset(sol, orta), Offset(sol + en, orta), kalinlik * 0.5f)
    // Büyük çizimde (arama ekranı, kişi sayfası) kat kat ışıltı; listedeki küçük avatarlarda tek kat yeter.
    if (isik && en > 400f) { isiltiliYol(yol, renk, kalinlik, saydamlik); return }
    if (isik) drawPath(yol, renk.copy(alpha = 0.22f * saydamlik),
        style = Stroke(kalinlik * 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(yol, renk.copy(alpha = saydamlik), style = Stroke(kalinlik, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Avatarın içi: fotoğrafı olmayan kişide harfler yerine iz. */
@Composable
internal fun IzAvatarIci(numara: String, boyut: Dp, modifier: Modifier = Modifier) {
    val isik = remember(boyut) { boyut.value >= 30f }
    Canvas(modifier) {
        val en = size.width * 0.80f
        izCiz(numara, (size.width - en) / 2f, en, size.height / 2f, size.height * 0.24f,
            kalinlik = (size.minDimension * 0.045f).coerceIn(1.2f, 7f), isik = isik)
    }
}

/** Avatarın iz hâlindeki zemini: izin renginden çok koyu bir ton. */
internal fun izZemini(numara: String): Color =
    androidx.compose.ui.graphics.lerp(HatIzi.renk(numara), Color(0xFF0B1014), 0.86f)
