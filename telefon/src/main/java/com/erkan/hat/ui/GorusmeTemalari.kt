package com.erkan.hat.ui

import android.provider.ContactsContract
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Görüşme ekranı temaları. HAT bugünkü görünümdür ve GorusmeEkrani'nda olduğu gibi çizilir; burada yalnız yeni temalar
 * var. Her tema iki parçadan oluşur: zemin (ekranın ya da iç ekranda sol yarının arkası) ve içerik (ad, süre, temanın
 * çizimi). Hiçbiri gerçek konuşma sesini dinlemez; hepsi geçen süreye göre ilerler.
 */

/** Saniye cinsinden kesintisiz zaman; [akiyor] kapalıyken durur. */
@Composable
private fun akanZaman(akiyor: Boolean): State<Float> {
    val z = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(akiyor) {
        if (!akiyor) return@LaunchedEffect
        val bas = withFrameMillis { it } - (z.floatValue * 1000).toLong()
        while (true) withFrameMillis { z.floatValue = (it - bas) / 1000f }
    }
    return z
}

/** Temanın zemini. HALKALAR, PANO ve KART'ın kendi zemini yok (sayfa zemini kalır). */
@Composable
internal fun GorusmeTemaZemini(tema: GorusmeTemasi, renk: Color, numara: String, gecen: Long, baglandi: Boolean,
                               akiyor: Boolean, modifier: Modifier = Modifier) {
    val saydam = Gorunum.saydam || LocalCagriVideosu.current != null
    when (tema) {
        GorusmeTemasi.YILDIZ -> {
            val zaman by akanZaman(akiyor)
            val yildizlar = remember(numara) { yildizAlani(numara) }
            val adet = if (baglandi) (1 + gecen / 60).toInt().coerceAtMost(yildizlar.sekil.size) else 0
            val yeniYildiz = remember(numara) { androidx.compose.animation.core.Animatable(1f) }
            LaunchedEffect(adet, akiyor) {
                if (akiyor && adet > 0 && gecen % 60 < 2 && gecen / 60 < yildizlar.sekil.size) {
                    yeniYildiz.snapTo(0f)
                    yeniYildiz.animateTo(1f, tween(1700, easing = Yay))
                } else yeniYildiz.snapTo(1f)
            }
            Canvas(modifier) {
                if (!saydam) drawRect(Brush.verticalGradient(listOf(Color(0xFF060A1A), Color(0xFF0B1230), Color(0xFF04060D))))
                val t = zaman
                yildizlar.arka.forEach { y ->
                    val parilti = 0.55f + 0.45f * sin(t * y.hiz + y.evre)
                    drawCircle(Color.White.copy(alpha = y.parlaklik * parilti), y.boy.dp.toPx(), Offset(y.x * size.width, y.y * size.height))
                }
                // Takımyıldız: dakikada bir yıldız yanar ve öncekine bağlanır.
                val yanan = adet
                val yeni = yeniYildiz.value
                val noktalar = yildizlar.sekil.map { Offset(it.x * size.width, it.y * size.height) }
                for (i in 1 until yanan) {
                    val a = if (i == yanan - 1) yeni else 1f
                    drawLine(Color(0xFFAABEFF).copy(alpha = 0.35f * a), noktalar[i - 1], androidx.compose.ui.geometry.lerp(noktalar[i - 1], noktalar[i], a), 1.dp.toPx())
                }
                noktalar.forEachIndexed { i, p ->
                    val a = when {
                        i < yanan - 1 -> 1f
                        i == yanan - 1 -> yeni
                        else -> 0f
                    }
                    if (a > 0f) {
                        drawCircle(Color(0xFFAABEFF).copy(alpha = 0.14f * a), 9.dp.toPx(), p)
                        drawCircle(Color(0xFFE6ECFF).copy(alpha = a), 2.8.dp.toPx(), p)
                    } else drawCircle(Color.White.copy(alpha = 0.28f), 1.7.dp.toPx(), p)
                }
            }
        }
        GorusmeTemasi.TOPO -> {
            val yol = remember { Path() }
            val zaman by akanZaman(akiyor)
            Canvas(modifier) {
                if (!saydam) drawRect(lerp(Color(0xFF070605), renk, 0.04f))
                val t = zaman * 0.05f
                val n = 15
                val aralik = size.height / (n - 1)
                for (k in 0 until n) {
                    yol.reset()
                    var x = 0f
                    val adim = 6.dp.toPx()
                    while (x <= size.width + adim) {
                        val u = x / size.width
                        val y = k * aralik + aralik * 0.45f * sin(u * 4.4f + k * 0.7f + t) +
                            aralik * 0.22f * sin(u * 9.1f + k * 1.3f - t * 1.6f)
                        if (x == 0f) yol.moveTo(x, y) else yol.lineTo(x, y)
                        x += adim
                    }
                    drawPath(yol, renk.copy(alpha = 0.16f + 0.08f * (k % 3)), style = Stroke(1.2.dp.toPx()))
                }
            }
        }
        GorusmeTemasi.KUM -> {
            val zaman by akanZaman(akiyor)
            val hedefSn = Gorunum.kumDakika * 60L
            val oran by animateFloatAsState(if (baglandi) (gecen.toFloat() / hedefSn).coerceIn(0f, 1f) else 0f, tween(if (akiyor) 1000 else 0, easing = androidx.compose.animation.core.LinearEasing), label = "kum")
            val dolu = baglandi && gecen >= hedefSn
            val gorunum = LocalView.current
            LaunchedEffect(dolu) { if (dolu) gorunum.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
            val hedefYazisi = stringResource(R.string.kum_hedef, Gorunum.kumDakika)
            val olcer = androidx.compose.ui.text.rememberTextMeasurer()
            Canvas(modifier) {
                val hedefY = size.height * 0.16f
                val yuzey = size.height - oran * (size.height - hedefY)
                val ust = if (dolu) Color(0xFF8F4A2A) else Color(0xFF2A6F8F)
                val alt = if (dolu) Color(0xFF331B0C) else Color(0xFF0C2233)
                val t = zaman
                fun dalga(kayma: Float, genlik: Float): Path = Path().apply {
                    moveTo(0f, size.height)
                    var x = 0f
                    val adim = 5.dp.toPx()
                    while (x <= size.width + adim) {
                        lineTo(x, yuzey + genlik * sin(x / 34.dp.toPx() + t * 0.9f + kayma) + genlik * 0.4f * sin(x / 13.dp.toPx() - t * 1.3f))
                        x += adim
                    }
                    lineTo(size.width, size.height); close()
                }
                if (oran > 0f) {
                    drawPath(dalga(2f, 4.dp.toPx()), Renk.Nane.copy(alpha = if (saydam) 0.10f else 0.16f))
                    drawPath(dalga(0f, 5.dp.toPx()), Brush.verticalGradient(listOf(ust, alt), yuzey, size.height),
                        alpha = if (saydam) 0.6f else 0.92f)
                }
                drawLine(Color.White.copy(alpha = 0.18f), Offset(0f, hedefY), Offset(size.width, hedefY), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx())))
                val olcu = olcer.measure(hedefYazisi, yazi(10.sp, 600, Renk.Soluk))
                drawText(olcu, topLeft = Offset(size.width - olcu.size.width - 14.dp.toPx(), hedefY - olcu.size.height - 4.dp.toPx()))
            }
        }
        else -> Unit
    }
}

/**
 * Temanın içeriği: ad, süre ve temanın kendi çizimi. [kartBloklari]: KART temasında not / son görüşmeler / yaklaşan
 * blokları da burada gösterilsin mi (iç ekranda sağ yarıya gider).
 */
@Composable
internal fun GorusmeTemaIcerigi(
    tema: GorusmeTemasi, ad: String, numara: String, gecen: Long, baglandi: Boolean, beklemede: Boolean,
    renk: Color, akiyor: Boolean, genis: Boolean, kartBloklari: Boolean, modifier: Modifier = Modifier,
) {
    val sureMetni = if (baglandi) sure(gecen) else stringResource(R.string.araniyor)
    val sureRengi = if (beklemede) Renk.Sari else if (baglandi) Renk.Metin else Renk.Soluk
    val numaraMetni = numaraBicimi(numara).takeIf { it != ad }
    val beklemeYazisi: @Composable () -> Unit = {
        if (beklemede) Text(stringResource(R.string.beklemede).uppercase(java.util.Locale.forLanguageTag("tr")),
            style = yazi(12.sp, 700, Renk.Sari, 1.6.sp), modifier = Modifier.padding(top = 6.dp))
    }
    when (tema) {
        GorusmeTemasi.HALKALAR -> BoxWithConstraints(modifier) {
            val alan = minOf(maxWidth - 40.dp, maxHeight * 0.58f, 360.dp)
            val avatar = (alan * 0.34f).coerceIn(64.dp, 140.dp)
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(alan), contentAlignment = Alignment.Center) {
                    DakikaHalkalari(gecen, baglandi, beklemede, akiyor, avatar, Modifier.fillMaxSize())
                    AfisAvatari(ad, numara, avatar, CircleShape, modifier = Modifier.cagriAvatari(), yaziBoyutu = (avatar.value * 0.32f).sp)
                }
                AdVeNumara(ad, numaraMetni, if (genis) 34 else 28, Alignment.CenterHorizontally, Modifier.padding(top = 14.dp))
                Text(sureMetni, style = yazi(if (baglandi) (if (genis) 52.sp else 44.sp) else 26.sp, 300, sureRengi, (-1).sp)
                    .copy(fontFeatureSettings = "tnum"), maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                if (baglandi) Text(stringResource(R.string.halka_sayisi, (gecen / 60).toInt()), style = yazi(12.sp, 600, Renk.Soluk))
                beklemeYazisi()
            }
        }
        GorusmeTemasi.PANO -> BoxWithConstraints(modifier) {
            val alanEni = maxWidth
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(0.35f))
                AdVeNumara(ad, numaraMetni, if (genis) 34 else 30, Alignment.CenterHorizontally)
                Spacer(Modifier.weight(0.3f))
                if (baglandi) {
                    val metin = sure(gecen)
                    val rakamlar = metin.filter { it.isDigit() }
                    val en = minOf((alanEni - 64.dp) / (rakamlar.length + 0.6f), 74.dp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        metin.forEach { c ->
                            if (c.isDigit()) PanoRakami(c, en, en * 1.42f, akiyor, Modifier.padding(horizontal = 3.dp))
                            else Text(":", style = yazi((en.value * 0.6f).sp, 300, Renk.Soluk), modifier = Modifier.padding(horizontal = 2.dp))
                        }
                    }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(en * 1.6f)) {
                        Text(stringResource(R.string.pano_dakika), style = yazi(10.sp, 700, Renk.Soluk2, 3.sp))
                        Text(stringResource(R.string.pano_saniye), style = yazi(10.sp, 700, Renk.Soluk2, 3.sp))
                    }
                } else Text(sureMetni, style = yazi(26.sp, 300, Renk.Soluk))
                beklemeYazisi()
                Spacer(Modifier.weight(0.6f))
            }
        }
        GorusmeTemasi.YILDIZ -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1.15f))
            AdVeNumara(ad, numaraMetni, if (genis) 34 else 28, Alignment.CenterHorizontally)
            Text(sureMetni, style = yazi(if (baglandi) (if (genis) 60.sp else 50.sp) else 26.sp, 300, sureRengi, (-1).sp)
                .copy(fontFeatureSettings = "tnum"), maxLines = 1, modifier = Modifier.padding(top = 10.dp))
            beklemeYazisi()
            Spacer(Modifier.weight(0.5f))
        }
        GorusmeTemasi.TOPO -> Column(modifier.padding(horizontal = 26.dp)) {
            Spacer(Modifier.weight(1f))
            Text(ad, style = yazi(if (genis) 40.sp else 34.sp, 800, Renk.Metin, (-1.2).sp).copy(lineHeight = if (genis) 44.sp else 37.sp),
                maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (numaraMetni != null) Text(numaraMetni, style = yazi(14.sp, 500, Renk.Metin2, 0.3.sp), modifier = Modifier.padding(top = 6.dp))
            Text(sureMetni, style = yazi(if (baglandi) (if (genis) 64.sp else 54.sp) else 26.sp, 300, sureRengi, (-1.5).sp)
                .copy(fontFeatureSettings = "tnum"), maxLines = 1, modifier = Modifier.padding(top = 4.dp))
            beklemeYazisi()
            Spacer(Modifier.height(if (genis) 40.dp else 18.dp))
        }
        GorusmeTemasi.KUM -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(0.42f))
            AdVeNumara(ad, numaraMetni, if (genis) 34 else 28, Alignment.CenterHorizontally)
            Text(sureMetni, style = yazi(if (baglandi) (if (genis) 62.sp else 54.sp) else 26.sp, 300, sureRengi, (-1).sp)
                .copy(fontFeatureSettings = "tnum"), maxLines = 1, modifier = Modifier.padding(top = 8.dp))
            if (baglandi) {
                val hedef = Gorunum.kumDakika * 60L
                Text(if (gecen < hedef) stringResource(R.string.kum_kalan, (gecen * 100 / hedef).toInt(), dakikaSaniye(hedef - gecen))
                    else stringResource(R.string.kum_doldu, dakikaSaniye(gecen - hedef)),
                    style = yazi(12.5.sp, 600, if (gecen < hedef) Renk.Metin2 else Renk.Sari))
            }
            beklemeYazisi()
            Spacer(Modifier.weight(1f))
        }
        GorusmeTemasi.KART -> Column(modifier.padding(horizontal = 18.dp)) {
            if (genis && !kartBloklari) {
                // İç ekran sol yarı: büyük avatar, ad, şirket, süre; bloklar sağ yarıda.
                val ek = kisiEkBilgisi(numara)
                Spacer(Modifier.weight(1f))
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    AfisAvatari(ad, numara, 132.dp, RoundedCornerShape(40.dp), modifier = Modifier.cagriAvatari(), yaziBoyutu = 44.sp)
                    AdVeNumara(ad, listOfNotNull(ek.sirket, numaraMetni).joinToString(" · ").ifBlank { null }, 38,
                        Alignment.CenterHorizontally, Modifier.padding(top = 18.dp))
                    Text(sureMetni, style = yazi(if (baglandi) 64.sp else 26.sp, 300, sureRengi, (-1.5).sp)
                        .copy(fontFeatureSettings = "tnum"), maxLines = 1, modifier = Modifier.padding(top = 10.dp))
                    beklemeYazisi()
                }
                Spacer(Modifier.weight(1f))
            } else {
                val ek = kisiEkBilgisi(numara)
                Row(Modifier.padding(top = 18.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AfisAvatari(ad, numara, 64.dp, RoundedCornerShape(20.dp), modifier = Modifier.cagriAvatari(), yaziBoyutu = 22.sp)
                    Column(Modifier.weight(1f)) {
                        Text(ad, style = yazi(24.sp, 800, Renk.Metin, (-0.6).sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val alt = listOfNotNull(ek.sirket, numaraMetni.takeIf { ek.sirket == null }).joinToString(" · ")
                            if (alt.isNotBlank()) Text("$alt · ", style = yazi(13.sp, 500, Renk.Soluk), maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Text(sureMetni, style = yazi(20.sp, 300, sureRengi).copy(fontFeatureSettings = "tnum"), maxLines = 1)
                        }
                    }
                }
                beklemeYazisi()
                KisiKartiBloklari(ad, numara, Modifier.padding(top = 14.dp).weight(1f).fillMaxWidth())
            }
        }
        GorusmeTemasi.HAT -> Unit
    }
}

@Composable
private fun AdVeNumara(ad: String, alt: String?, boy: Int, hiza: Alignment.Horizontal, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 24.dp), horizontalAlignment = hiza) {
        Text(ad, style = yazi(boy.sp, 800, Renk.Metin, (-0.8).sp).copy(lineHeight = (boy * 1.12f).sp),
            textAlign = if (hiza == Alignment.CenterHorizontally) TextAlign.Center else TextAlign.Start,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (alt != null) Text(alt, style = yazi(13.sp, 500, Renk.Metin2, 0.3.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun dakikaSaniye(sn: Long): String = stringResource(R.string.dk_sn, (sn / 60).toInt(), (sn % 60).toInt())

/** Halkalar: her dakika bir halka; dıştaki yay bu dakikanın saniyeleriyle dolar. */
@Composable
private fun DakikaHalkalari(gecen: Long, baglandi: Boolean, beklemede: Boolean, akiyor: Boolean, avatar: Dp, modifier: Modifier) {
    val saniye by animateFloatAsState(if (baglandi) (gecen % 60).toFloat() else 0f,
        if (!akiyor || gecen % 60 == 0L) tween(0) else tween(1000, easing = androidx.compose.animation.core.LinearEasing), label = "saniye")
    val renk = if (beklemede) Renk.Sari else if (baglandi) Renk.Nane else Renk.Soluk
    Canvas(modifier) {
        val m = Offset(size.width / 2, size.height / 2)
        val r0 = avatar.toPx() / 2 + 10.dp.toPx()
        val rMax = size.minDimension / 2 - 8.dp.toPx()
        val dakika = if (baglandi) (gecen / 60).toInt() else 0
        val aralik = minOf(13.dp.toPx(), (rMax - r0) / (dakika + 1).coerceAtLeast(1))
        for (i in 0 until dakika) {
            val r = r0 + aralik * (i + 0.5f)
            drawCircle(renk.copy(alpha = 0.2f + 0.4f * (i + 1) / dakika), r, m, style = Stroke(1.4.dp.toPx()))
        }
        val rYay = r0 + aralik * (dakika + 0.5f)
        drawCircle(renk.copy(alpha = 0.08f), rYay, m, style = Stroke(3.dp.toPx()))
        if (baglandi) {
            val aci = 360f * saniye / 60f
            drawArc(renk, -90f, aci, false, Offset(m.x - rYay, m.y - rYay), Size(rYay * 2, rYay * 2),
                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            val a = (aci - 90f) * PI.toFloat() / 180f
            val uc = Offset(m.x + rYay * cos(a), m.y + rYay * sin(a))
            drawCircle(renk.copy(alpha = 0.25f), 9.dp.toPx(), uc)
            drawCircle(renk, 4.5.dp.toPx(), uc)
        }
    }
}

/** Pano saati rakamı: değişince üst yarı aşağı katlanır, yeni rakamın alt yarısı açılır. */
@Composable
private fun PanoRakami(c: Char, en: Dp, boy: Dp, akiyor: Boolean, modifier: Modifier = Modifier) {
    val onceki = remember { androidx.compose.runtime.mutableStateOf(c) }
    val su = remember { androidx.compose.runtime.mutableStateOf(c) }
    val donus = remember { Animatable(1f) }
    LaunchedEffect(c) {
        if (c == su.value) return@LaunchedEffect
        onceki.value = su.value
        su.value = c
        donus.snapTo(0f)
        donus.animateTo(1f, tween(if (akiyor) GECIS_MS else 0))
    }
    val sekil = RoundedCornerShape(en * 0.16f)
    val yaziBoyu = (boy.value * 0.74f).sp
    val yarim: @Composable (Char, Boolean, Modifier) -> Unit = { k, ust, m ->
        Box(m.width(en).height(boy / 2).clipToBounds().background(if (ust) Color(0xFF1D2229) else Color(0xFF161A20)),
            contentAlignment = if (ust) Alignment.TopCenter else Alignment.BottomCenter) {
            Box(Modifier.wrapContentHeight(if (ust) Alignment.Top else Alignment.Bottom, unbounded = true).height(boy).width(en),
                contentAlignment = Alignment.Center) {
                Text(k.toString(), style = yazi(yaziBoyu, 600, Color(0xFFF1F3F5)).copy(fontFeatureSettings = "tnum"))
            }
        }
    }
    Box(modifier.size(en, boy).clip(sekil)) {
        Column {
            yarim(su.value, true, Modifier)
            yarim(onceki.value.takeIf { donus.value < 0.5f } ?: su.value, false, Modifier)
        }
        // Katlanan kapak: ilk yarıda eski rakamın üstü aşağı döner, ikinci yarıda yeni rakamın altı yerine oturur.
        if (donus.value < 1f) {
            if (donus.value < 0.5f) {
                yarim(onceki.value, true, Modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    rotationX = -180f * donus.value
                    cameraDistance = 12f * density
                })
            } else {
                yarim(su.value, false, Modifier.padding(top = boy / 2).graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    rotationX = 180f * (1f - donus.value)
                    cameraDistance = 12f * density
                })
            }
        }
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(1.5.dp).background(Color.Black))
    }
}

/** Kişi kartı blokları: not, son görüşmeler, yaklaşan doğum günü. Hiçbiri yoksa "ilk görüşme". */
@Composable
internal fun KisiKartiBloklari(ad: String, numara: String, modifier: Modifier, notEkle: (() -> Unit)? = null) {
    val gecmis by com.erkan.hat.Telefon.gecmis.collectAsState()
    val son = remember(gecmis, numara) {
        if (numara.isBlank()) emptyList() else gecmis.asSequence().filter { com.erkan.hat.ayniNumara(it.numara, numara) }.take(3).toList()
    }
    val notSurum by com.erkan.hat.Notlar.surum.collectAsState()
    val not = remember(numara, notSurum) { if (numara.isBlank()) null else com.erkan.hat.Notlar.oku(numara).firstOrNull() }
    val ek = kisiEkBilgisi(numara)
    val tr = java.util.Locale.forLanguageTag("tr")
    if (son.isEmpty() && not == null && ek.dogumGunuKalan == null) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.gorusme_ilk), style = yazi(14.sp, 500, Renk.Soluk), textAlign = TextAlign.Center)
                if (notEkle != null) NotEkleDugmesi(notEkle, Modifier.padding(top = 14.dp))
            }
        }
        return
    }
    val blok: @Composable (String, @Composable () -> Unit) -> Unit = { baslik, icerik ->
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Renk.Kart)
            .border(1.dp, Renk.Cizgi, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(baslik.uppercase(tr), style = yazi(11.sp, 800, Renk.Nane, 1.2.sp))
            Spacer(Modifier.height(5.dp))
            icerik()
        }
    }
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (not == null && notEkle != null) NotEkleDugmesi(notEkle)
        if (not != null) blok(stringResource(R.string.not_baslik)) {
            Text(not.metin, style = yazi(15.sp, 500, Renk.Metin), maxLines = 5, overflow = TextOverflow.Ellipsis)
        }
        if (son.isNotEmpty()) blok(stringResource(R.string.kart_son_gorusmeler)) {
            son.forEach { k ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TurSimgesi(k.tur, 14.dp)
                    Text(kartTarihi(k.zaman), style = yazi(14.sp, 600, Renk.Metin), modifier = Modifier.weight(1f), maxLines = 1)
                    Text(if (k.sure > 0) sure(k.sure.toLong()) else "—", style = yazi(14.sp, 600, Renk.Metin2)
                        .copy(fontFeatureSettings = "tnum"))
                }
            }
        }
        val kalan = ek.dogumGunuKalan
        if (kalan != null) blok(stringResource(R.string.kart_yaklasan)) {
            Text(if (kalan == 0) stringResource(R.string.kart_dogum_gunu_bugun)
                else stringResource(R.string.kart_dogum_gunu, ek.dogumGunuYazisi.orEmpty(), kalan),
                style = yazi(15.sp, 500, Renk.Metin))
        }
    }
}

@Composable
private fun kartTarihi(zaman: Long): String {
    val z = java.time.Instant.ofEpochMilli(zaman).atZone(java.time.ZoneId.systemDefault())
    val bugun = java.time.LocalDate.now()
    return when (z.toLocalDate()) {
        bugun -> stringResource(R.string.bugun) + " " + saat(zaman)
        bugun.minusDays(1) -> stringResource(R.string.dun) + " " + saat(zaman)
        else -> z.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", androidx.compose.ui.platform.LocalConfiguration.current.locales[0]))
    }
}

internal data class KisiEkBilgisi(val sirket: String? = null, val dogumGunuKalan: Int? = null, val dogumGunuYazisi: String? = null)

/** Rehberden şirket ve doğum günü (30 gün içindeyse). İzin ya da kayıt yoksa boş döner. */
@Composable
internal fun kisiEkBilgisi(numara: String): KisiEkBilgisi {
    val ctx = LocalContext.current
    val bilgi by produceState(KisiEkBilgisi(), numara) {
        value = withContext(Dispatchers.IO) { runCatching { ekBilgiOku(ctx, numara) }.getOrNull() ?: KisiEkBilgisi() }
    }
    return bilgi
}

private fun ekBilgiOku(c: android.content.Context, numara: String): KisiEkBilgisi {
    if (numara.isBlank() || c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) !=
        android.content.pm.PackageManager.PERMISSION_GRANTED) return KisiEkBilgisi()
    val cr = c.contentResolver
    val arama = android.net.Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, android.net.Uri.encode(numara))
    val id = cr.query(arama, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)?.use {
        if (it.moveToFirst()) it.getLong(0) else null
    } ?: return KisiEkBilgisi()
    var sirket: String? = null
    var dogum: String? = null
    cr.query(ContactsContract.Data.CONTENT_URI,
        arrayOf(ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1, ContactsContract.Data.DATA2),
        "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} IN (?, ?)",
        arrayOf(id.toString(), ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE), null)?.use { k ->
        while (k.moveToNext()) {
            when (k.getString(0)) {
                ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE ->
                    if (sirket == null) sirket = k.getString(1)?.takeIf { it.isNotBlank() }
                ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE ->
                    if (k.getInt(2) == ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY) dogum = k.getString(1)
            }
        }
    }
    val (kalan, yazi) = dogum?.let { dogumGunuKalan(it) } ?: (null to null)
    return KisiEkBilgisi(sirket, kalan, yazi)
}

/** "1990-12-12" ya da yılsız "--12-12": bugünden kaç gün sonra (30 gün içindeyse) ve "12 Aralık". */
internal fun dogumGunuKalan(tarih: String, bugun: java.time.LocalDate = java.time.LocalDate.now()): Pair<Int?, String?> {
    val p = tarih.trim().removePrefix("--").split('-')
    if (p.size < 2) return null to null
    val ay = p[p.size - 2].toIntOrNull() ?: return null to null
    val gun = p[p.size - 1].take(2).toIntOrNull() ?: return null to null
    val md = runCatching { java.time.MonthDay.of(ay, gun) }.getOrNull() ?: return null to null
    var sonraki = runCatching { md.atYear(bugun.year) }.getOrNull() ?: return null to null
    if (sonraki.isBefore(bugun)) sonraki = md.atYear(bugun.year + 1)
    val kalan = java.time.temporal.ChronoUnit.DAYS.between(bugun, sonraki).toInt()
    if (kalan > 30) return null to null
    val yazi = sonraki.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.getDefault()))
    return kalan to yazi
}

private class Yildiz(val x: Float, val y: Float, val boy: Float, val parlaklik: Float, val hiz: Float, val evre: Float)
private class YildizAlani(val arka: List<Yildiz>, val sekil: List<Yildiz>)

/** Kişiye özgü (numaradan tohumlu) yıldız alanı: arka plan yıldızları ve 12 yıldızlık takımyıldız. */
private fun yildizAlani(numara: String): YildizAlani {
    val r = kotlin.random.Random(numara.hashCode())
    val arka = List(80) {
        Yildiz(r.nextFloat(), r.nextFloat() * 0.92f, 0.5f + r.nextFloat() * 0.6f, 0.15f + r.nextFloat() * 0.4f,
            0.4f + r.nextFloat() * 1.2f, r.nextFloat() * 6.28f)
    }
    // Takımyıldız üst bölgede: soldan sağa ilerleyen, aşağı yukarı salınan bir zincir.
    val n = 12
    val sekil = List(n) { i ->
        val x = 0.1f + 0.8f * (i + r.nextFloat() * 0.6f) / n
        val y = 0.14f + 0.26f * (0.5f + 0.5f * sin(i * 1.3f + r.nextFloat() * 2f))
        Yildiz(x, y, 1f, 1f, 0f, 0f)
    }
    return YildizAlani(arka, sekil)
}
