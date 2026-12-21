package com.erkan.hat.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.erkan.hat.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// İlk üç sırayı koru: önceki Hat sürümleri seçimleri ordinal ile saklıyor.
enum class GelenArka(@param:StringRes val ad: Int, @param:StringRes val aciklama: Int) {
    HALKA(R.string.arka_halka, R.string.arka_halka_aciklama),
    SADE(R.string.arka_sade, R.string.arka_sade_aciklama),
    FOTO(R.string.arka_foto, R.string.arka_foto_aciklama),
    YORUNGE(R.string.arka_yorunge, R.string.arka_yorunge_aciklama),
    ISIK(R.string.arka_isik, R.string.arka_isik_aciklama),
    /** Görüşme ekranındaki boydan boya çizgi gelen aramada zil gibi atar. Sona eklendi: sıra numaraları korunur. */
    HAT(R.string.arka_hat, R.string.arka_hat_aciklama),
    /** Arayan kişinin kendi Hat izi ([HatIzi]) ve rengi ekranı boydan boya keser, zil ritmiyle atar. */
    IZ(R.string.arka_iz, R.string.arka_iz_aciklama),
}

enum class GelenCevaplama(@param:StringRes val ad: Int) {
    KAYDIRICI(R.string.cevap_kaydirici),
    YUVARLAK(R.string.cevap_dugme),
    GENIS(R.string.cevap_genis),
    /** Yeni stiller sona eklenir: kayıtlı sıra numaraları korunur (mockup 80). */
    YUKARI(R.string.cevap_yukari),
    KAPSUL(R.string.cevap_kapsul),
    CEMBER(R.string.cevap_cember),
}

/** Önizlemelerde (numara yokken) çizilen örnek iz. */
internal const val ORNEK_IZ = "05323979400"

@Composable
internal fun GelenTemaZemini(
    tema: GelenArka,
    renk: Color,
    hareketli: Boolean,
    foto: ImageBitmap?,
    modifier: Modifier = Modifier,
    /** Yalnız temanın çizimi (ışık, yörünge, hat çizgisi), zeminsiz: genel videonun üstünde avatarla hizalı oynar. */
    yalnizCizim: Boolean = false,
    /** Geniş ekranda (Fold iç ekran) temanın çizileceği alan (sol sütun); null: bütün ekran. [odakMerkez]: avatarın merkezi. */
    odak: androidx.compose.ui.geometry.Rect? = null,
    odakMerkez: Offset? = null,
    /** Düğmeler buzlu camken: fotoğrafın altı tamamen kararmaz, cam altındaki fotoğrafı gösterir (video afişindeki gibi). */
    camliKarartma: Boolean = false,
    /** Hat izi temasında izi çizilecek numara; yoksa (ör. Ayarlar'daki küçük önizleme) örnek bir iz. */
    iz: String? = null,
) {
    val dalga = if (hareketli) {
        rememberInfiniteTransition(label = "çağrı teması").animateFloat(0f, 1f,
            infiniteRepeatable(tween(12_000, easing = LinearEasing)), label = "evre")
    } else null
    // Saydam arka planda temanın zemini saydam: ışık, halka ve hareketler duvar kâğıdı / Mica üstünde oynar.
    val zemin = if (Gorunum.saydam) Color.Transparent else lerp(Renk.Zemin, Color.Black, 0.35f)
    val temaRengi = when (tema) {
        GelenArka.IZ -> if (iz == null) HatIzi.renk(ORNEK_IZ) else renk
        // Yörünge ve Işık da arayan kişinin rengindedir (sabit mavi ve petrol yeşiliydi); ikinci ışık ve uydu eski tonlarda.
        else -> renk
    }
    // Hat çizgisi için kesintisiz zaman (12 sn'lik evre her turda başa sardığından çizgi zıplardı).
    val hatZamani = if (tema == GelenArka.HAT || tema == GelenArka.IZ) {
        val z = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        LaunchedEffect(hareketli) {
            if (!hareketli) return@LaunchedEffect
            val bas = androidx.compose.runtime.withFrameMillis { it }
            while (true) androidx.compose.runtime.withFrameMillis { z.floatValue = (it - bas) / 1000f }
        }
        z
    } else null
    // Atmosfer: zemin, saatin gökyüzü olur; temanın kendi çizimi (ışık, halka, iz) onun üstünde oynar.
    val gok = if (Gorunum.atmosfer && !yalnizCizim) rememberGok() else null
    Box((if (yalnizCizim) modifier else modifier.background(zemin))
        .then(if (gok != null) Modifier.atmosferGoku(gok, if (Gorunum.saydam) 0.62f else 1f) else Modifier).drawWithCache {
        val alan = odak ?: androidx.compose.ui.geometry.Rect(Offset.Zero, size)
        val merkez = odakMerkez ?: Offset(alan.left + alan.width * 0.5f, alan.top + alan.height * 0.40f)
        val yaricap = (alan.minDimension * 0.82f).coerceAtLeast(1f)
        val altZemin = Brush.verticalGradient(listOf(lerp(zemin, temaRengi, 0.13f), zemin, if (Gorunum.saydam) Color.Black.copy(alpha = 0.35f) else lerp(zemin, temaRengi, 0.045f)))
        val isik = yumusakIsik(temaRengi.copy(alpha = 0.26f), merkez, yaricap)
        val ikinciIsik = yumusakIsik(lerp(Color(0xFF7993BF), Renk.Nane, 0.35f).copy(alpha = 0.19f), merkez, yaricap)
        val cizgi = Stroke(1.dp.toPx(), cap = StrokeCap.Round)
        val oval = Size(alan.minDimension * 0.62f, alan.minDimension * 0.53f)
        val solUst = merkez - Offset(oval.width * 0.5f, oval.height * 0.5f)
        // Yörüngedeki ışığın kuyruğu; ışıkla birlikte döner (sabit durunca turun bir bölümünde görünmüyordu).
        val parlak = lerp(temaRengi, Color.White, 0.35f)
        val kuyruk = Brush.sweepGradient(0f to Color.Transparent, 0.52f to Color.Transparent,
            0.80f to temaRengi.copy(alpha = 0.28f), 1f to parlak.copy(alpha = 0.95f), center = merkez)
        val yaprak = oval.width * 0.5f
        val basiklik = oval.height / oval.width
        val hatCizgisi = HatCizgisi()
        onDrawBehind {
            val konum = dalga?.value ?: 0.14f
            val evre = konum * (2 * PI).toFloat()
            if (!yalnizCizim && gok == null) drawRect(altZemin)
            when (tema) {
                GelenArka.YORUNGE -> {
                    drawCircle(isik, yaricap, merkez)
                    rotate(-18f, merkez) {
                        drawOval(temaRengi.copy(alpha = 0.30f), solUst, oval, style = cizgi)
                        // Dış yörünge: daha soluk, küçük bir uydu ters yönde döner.
                        scale(1.24f, 1.24f, merkez) { drawOval(temaRengi.copy(alpha = 0.13f), solUst, oval, style = cizgi) }
                        withTransform({ scale(1f, basiklik, merkez); rotate(konum * 360f, merkez) }) {
                            drawCircle(kuyruk, yaprak, merkez, style = Stroke(2.6.dp.toPx()))
                        }
                        fun yer(aci: Float, k: Float) = Offset(merkez.x + yaprak * k * cos(aci), merkez.y + yaprak * basiklik * k * sin(aci))
                        val bas = yer(evre, 1f)
                        drawCircle(yumusakIsik(temaRengi.copy(alpha = 0.55f), bas, 15.dp.toPx()), 15.dp.toPx(), bas)
                        drawCircle(parlak, 3.6.dp.toPx(), bas)
                        val uydu = yer(2.2f - evre, 1.24f)
                        drawCircle(Color(0xFF849BCF).copy(alpha = 0.28f), 5.dp.toPx(), uydu)
                        drawCircle(Color(0xFFB4C6F2), 2.dp.toPx(), uydu)
                    }
                }
                GelenArka.ISIK -> {
                    // Hareket eden ışığın sınırı tamamen saydamdır; ekran boyutunda bir yüzey kaydırılmaz.
                    translate(alan.width * 0.12f * sin(evre), alan.height * 0.045f * cos(evre)) {
                        rotate(-22f, merkez) {
                            scale(1.65f, 0.48f, merkez) { drawCircle(isik, yaricap, merkez) }
                        }
                    }
                    translate(-alan.width * 0.18f * cos(evre), alan.height * 0.12f) {
                        rotate(24f, merkez) {
                            scale(1.42f, 0.56f, merkez) { drawCircle(ikinciIsik, yaricap, merkez) }
                        }
                    }
                }
                GelenArka.HAT -> {
                    drawCircle(isik, yaricap, merkez)
                    val t = hatZamani?.floatValue ?: 0.6f
                    // Zil ritmi: saniyede iki vuruş gibi genlik atar.
                    val zil = if (hareketli) 0.35f + 0.65f * sin(t * PI.toFloat() * 1.6f).let { it * it } else 0.7f
                    // Çizgi avatarın tam ortasından geçer ve ona yaklaşırken düzleşir.
                    hatCizgisi.ciz(this, alan.left, alan.width, merkez.y, minOf(75.dp.toPx(), alan.height * 0.25f), zil, t, Renk.Nane,
                        bosluk = if (odakMerkez != null) merkez.x to 60.dp.toPx() else null)
                }
                GelenArka.IZ -> {
                    drawCircle(isik, yaricap, merkez)
                    val t = hatZamani?.floatValue ?: 0f
                    val zil = if (hareketli) 0.45f + 0.55f * sin(t * PI.toFloat() * 1.6f).let { it * it } else 0.8f
                    val numara = iz ?: ORNEK_IZ
                    izCiz(numara, alan.left, alan.width, merkez.y, minOf(150.dp.toPx() * 0.5f, alan.height * 0.2f) * zil,
                        kalinlik = minOf(2.6.dp.toPx(), alan.height * 0.03f), t = if (hareketli) t else 0f, renk = temaRengi)
                }
                else -> drawCircle(isik, yaricap, merkez)
            }
        }
    }) {
        if (foto != null && !yalnizCizim) {
            val saydam = remember(foto) { Animatable(if (hareketli) 0f else 1f) }
            LaunchedEffect(saydam, hareketli) { saydam.animateTo(1f, tween(if (hareketli) 240 else 0)) }
            Image(foto, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val evre = (dalga?.value ?: 0f) * (2 * PI).toFloat()
                    val olcek = if (hareketli) 1.012f + 0.007f * (1f - cos(evre)) else 1f
                    scaleX = olcek
                    scaleY = olcek
                    alpha = saydam.value
                })
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.64f), 0.22f to Color.Black.copy(alpha = 0.10f),
                0.43f to Color.Transparent, 0.67f to Color(if (camliKarartma) 0x9008101D else 0xB008101D),
                1f to Color(if (camliKarartma) 0xB8080E1B else 0xFF080E1B))))
        }
    }
}
