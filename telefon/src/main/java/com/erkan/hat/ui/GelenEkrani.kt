package com.erkan.hat.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val Patlama = CubicBezierEasing(0.6f, 0f, 0.2f, 1f)

/**
 * Gelen arama (tasarim/Gelen.dc.html): 64 çubuklu ses halkası, dönen tarama, akan büyük yazılar ve
 * sağa cevaplama / sola reddetme kaydırıcısı. Bırakınca topuzdan ekrana renk patlaması yayılır.
 */
@Composable
fun GelenEkrani(
    ad: String, numara: String, kacinciArama: Int, sessiz: Boolean,
    sessizDegistir: () -> Unit, mesaj: (() -> Unit)?, hatirlat: () -> Unit,
    cevapla: () -> Unit, reddet: () -> Unit, gorusmeyeGec: () -> Unit, kapandi: () -> Unit,
) {
    val renk = Renk.kisi(ad)
    val yogunluk = LocalDensity.current
    val dokunma = LocalHapticFeedback.current
    val kapsam = rememberCoroutineScope()
    val MAX = with(yogunluk) { 128.dp.toPx() }
    val ESIK = with(yogunluk) { 104.dp.toPx() }

    val dx = remember { Animatable(0f) }
    var surukluyor by remember { mutableStateOf(false) }
    var sonuc by remember { mutableIntStateOf(0) } // 0 sürüyor, 1 cevaplandı, -1 reddedildi
    var gecen by remember { mutableLongStateOf(0L) }
    LaunchedEffect(sonuc) { while (sonuc == 0) { delay(1000); gecen++ } }
    LaunchedEffect(sonuc) { if (sonuc == -1) { delay(1400); kapandi() } }

    val k = min(1f, abs(dx.value) / ESIK)
    val sag = dx.value > 0
    val gecti = abs(dx.value) >= ESIK
    val yon = if (sag) Renk.Nane else Renk.Kirmizi

    fun bitir(v: Int) {
        sonuc = v
        dokunma.performHapticFeedback(HapticFeedbackType.LongPress)
        kapsam.launch { dx.animateTo(if (v == 1) MAX else -MAX, tween(150)) }
        if (v == 1) cevapla() else reddet()
    }

    val sonsuz = rememberInfiniteTransition(label = "gelen")
    val flas by sonsuz.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "flas")

    Box(Modifier.fillMaxSize().background(Renk.Zemin).then(
        if (surukluyor || dx.isRunning) Modifier.preferredFrameRate(FrameRateCategory.High) else Modifier
    )) {
        // Zil vuruşunda kısa renk parlaması ve sürükleme yönünün rengi.
        Box(Modifier.fillMaxSize().drawBehind {
            val parlama = when {
                flas < 0.08f -> flas / 0.08f * 0.14f
                flas < 0.20f -> (0.20f - flas) / 0.12f * 0.14f
                else -> 0f
            }
            drawRect(renk.copy(alpha = parlama))
        })
        Box(Modifier.fillMaxSize().background(yon.copy(alpha = 0.16f * k)))

        val arka = Gorunum.gelenArka
        if (arka == GelenArka.FOTO) {
            // Kişinin fotoğrafı bütün ekranı kaplar, alta doğru zemine karışır; fotoğraf yoksa kişi rengi.
            val foto = kisiFotosu(ad, numara)
            if (foto != null) androidx.compose.foundation.Image(foto, null, Modifier.fillMaxWidth().height(560.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop, alpha = 0.75f)
            else Box(Modifier.fillMaxWidth().height(560.dp).background(renk.copy(alpha = 0.32f)))
            Box(Modifier.fillMaxWidth().height(560.dp).background(Brush.verticalGradient(
                0f to Renk.Zemin.copy(alpha = 0.55f), 0.35f to Color.Transparent, 1f to Renk.Zemin)))
        }
        if (Gorunum.akanYazi) {
            AkanYazi((ad.uppercase() + " · ").repeat(2), renk.copy(alpha = 0.16f), 16_000, ters = false,
                Modifier.offset(y = 118.dp))
            AkanYazi((stringResource(R.string.ariyor) + " · ").repeat(3), Renk.Nane.copy(alpha = 0.12f), 22_000, ters = true,
                Modifier.offset(y = 452.dp))
        }

        Row(
            Modifier.statusBarsPadding().padding(top = 14.dp, start = 20.dp, end = 20.dp).fillMaxWidth().yuksel(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey.copy(alpha = 0.8f))
                    .border(1.dp, Renk.Cizgi, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                YanipSonen()
                Text(hatEtiketi(), style = yazi(12.sp, 700, Renk.Metin2))
            }
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.caliyor, sure(gecen)), style = yazi(13.sp, 700, Renk.Soluk))
        }

        // Halka: çubuklar, tarama, kesikli halka, yörüngedeki nokta, kişi.
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 160.dp).size(320.dp)
                .graphicsLayer {
                    translationX = dx.value * 0.12f
                    val s = 1f + 0.04f * k
                    scaleX = s; scaleY = s
                },
            contentAlignment = Alignment.Center
        ) {
            if (arka == GelenArka.HALKA) SesHalkasi(Modifier.fillMaxSize())
            val donus by sonsuz.animateFloat(0f, 360f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "d1")
            val tersDonus by sonsuz.animateFloat(0f, -360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "d2")
            val yorunge by sonsuz.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "d3")
            if (arka == GelenArka.HALKA) Canvas(Modifier.size(204.dp)) {
                rotate(donus) {
                    drawCircle(
                        Brush.sweepGradient(0f to Color.Transparent, 250f / 360f to Color.Transparent, 1f to Renk.Nane.copy(alpha = 0.95f)),
                        radius = size.minDimension / 2 - 1.5.dp.toPx(), style = Stroke(3.dp.toPx())
                    )
                }
            }
            if (arka == GelenArka.SADE) Nabiz(renk)
            if (arka == GelenArka.HALKA) Canvas(Modifier.size(228.dp)) {
                rotate(tersDonus) {
                    drawCircle(Renk.Bebek.copy(alpha = 0.28f), style = Stroke(1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))))
                }
                rotate(yorunge) {
                    val c = Offset(size.width / 2, 0f)
                    drawCircle(Renk.Nane.copy(alpha = 0.35f), radius = 8.dp.toPx(), center = c)
                    drawCircle(Renk.Nane, radius = 4.dp.toPx(), center = c)
                }
            }
            val vurus by sonsuz.animateFloat(1f, 1f, infiniteRepeatable(keyframes {
                durationMillis = 1200
                1f at 0; 1.07f at 144; 0.98f at 288; 1.04f at 432; 1f at 624; 1f at 1200
            }), label = "vurus")
            Box(
                Modifier.size(176.dp).graphicsLayer { scaleX = vurus; scaleY = vurus }
                    .shadow(40.dp, CircleShape, ambientColor = renk, spotColor = renk)
                    .clip(CircleShape).background(Renk.Zemin).padding(8.dp)
            ) {
                Avatar(ad, 160.dp, yaziBoyutu = 50.sp, yaziRengi = Color(0xFF0A1A24), kalinlik = 900, numara = numara)
            }
        }

        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 500.dp).padding(horizontal = 20.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val parca = ad.trim().split(' ', limit = 2)
            Text(if (parca.size == 2) parca[0] + "\n" + parca[1] else ad, style = yazi(34.sp, 900, Renk.Metin, (-0.7).sp)
                .copy(lineHeight = 36.sp), textAlign = TextAlign.Center, modifier = Modifier.yuksel(80, 22.dp, 550))
            Text("${numaraBicimi(numara)} · ${stringResource(R.string.mobil)} · $kacinciArama.",
                style = yazi(15.sp, 600, Renk.Soluk), modifier = Modifier.padding(top = 12.dp).yuksel(140, 22.dp, 550))
        }

        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).yuksel(200, 22.dp, 550),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                if (mesaj != null) Cip(Simge.MESAJ, stringResource(R.string.mesaj), Renk.Metin) { if (sonuc == 0) { mesaj(); bitir(-1) } }
                Cip(Simge.SESSIZ, stringResource(if (sessiz) R.string.sessiz else R.string.sessize_al),
                    if (sessiz) Renk.Sari else Renk.Metin, sessizDegistir)
                Cip(Simge.SAAT, stringResource(R.string.hatirlat), Renk.Metin) { if (sonuc == 0) { hatirlat(); bitir(-1) } }
            }
            Spacer(Modifier.height(30.dp))
            if (!Gorunum.kaydirici) {
                IkiDugme(cevapla = { if (sonuc == 0) bitir(1) }, reddet = { if (sonuc == 0) bitir(-1) })
            } else {
            Kaydirici(dx.value, k, sag, gecti, surukluyor,
                basla = { surukluyor = true },
                surukle = { d ->
                    if (sonuc != 0) return@Kaydirici
                    val once = abs(dx.value) >= ESIK
                    val yeni = (dx.value + d).coerceIn(-MAX, MAX)
                    kapsam.launch { dx.snapTo(yeni) }
                    if (!once && abs(yeni) >= ESIK) dokunma.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                birak = {
                    surukluyor = false
                    if (sonuc != 0) return@Kaydirici
                    when {
                        dx.value >= ESIK -> bitir(1)
                        dx.value <= -ESIK -> bitir(-1)
                        else -> kapsam.launch { dx.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 380f)) }
                    }
                },
                cevapla = { if (sonuc == 0) bitir(1) }, reddet = { if (sonuc == 0) bitir(-1) })
            val ipucu = when {
                dx.value == 0f -> stringResource(R.string.kaydir)
                gecti -> stringResource(if (sag) R.string.birak_cevapla else R.string.birak_reddet)
                sag -> stringResource(R.string.cevapla).uppercase() + " →"
                else -> "← " + stringResource(R.string.reddet).uppercase()
            }
            Text(ipucu, style = yazi(12.sp, 800, if (dx.value == 0f) Renk.Soluk else if (sag) Renk.Nane else Renk.KirmiziAcik, 1.7.sp),
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 22.dp))
            }
        }

        if (sonuc != 0) Patlama(sonuc == 1, gorusmeyeGec)
    }
}

/** Sade arka plan: kişi renginde, avatarın çevresinden dışa yayılan iki halka. */
@Composable
private fun Nabiz(renk: Color) {
    val t = rememberInfiniteTransition(label = "nabiz")
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "a")
    Canvas(Modifier.size(320.dp)) {
        for (i in 0..1) {
            val p = (a + i * 0.5f) % 1f
            drawCircle(renk.copy(alpha = 0.45f * (1f - p)), radius = 88.dp.toPx() + 70.dp.toPx() * p, style = Stroke(2.dp.toPx()))
        }
        drawCircle(Renk.Nane.copy(alpha = 0.5f), radius = 96.dp.toPx(), style = Stroke(1.5.dp.toPx()))
    }
}

/** Kaydırıcı yerine iki dokunmalık düğme: solda reddet, sağda cevapla (cevapla hafifçe nabız atar). */
@Composable
private fun IkiDugme(cevapla: () -> Unit, reddet: () -> Unit) {
    val t = rememberInfiniteTransition(label = "iki")
    val n by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600)), label = "n")
    Row(Modifier.fillMaxWidth().padding(horizontal = 48.dp).padding(bottom = 40.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(false, true).forEach { cevap ->
            val zemin = if (cevap) Renk.Nane else Renk.Kirmizi
            val ad = stringResource(if (cevap) R.string.cevapla else R.string.reddet)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                    if (cevap) Box(Modifier.fillMaxSize().graphicsLayer { val s = 1f + 0.5f * n; scaleX = s; scaleY = s; alpha = 0.6f * (1f - n) }
                        .border(2.dp, zemin, CircleShape))
                    Box(Modifier.size(76.dp).shadow(22.dp, CircleShape, ambientColor = zemin, spotColor = zemin).clip(CircleShape)
                        .background(zemin).basinca(0.92f, if (cevap) cevapla else reddet, ad), contentAlignment = Alignment.Center) {
                        Ikon(Simge.TELEFON, if (cevap) Renk.NaneKoyu else Renk.KirmiziKoyu, 30.dp, dolu = true,
                            modifier = Modifier.graphicsLayer { rotationZ = if (cevap) 0f else 135f })
                    }
                }
                Text(ad.uppercase(), style = yazi(12.sp, 800, if (cevap) Renk.Nane else Renk.KirmiziAcik, 1.7.sp))
            }
        }
    }
}

/** 64 çubuk; her biri halkada kendi açısında, dalga gibi sırayla uzayıp kısalır. */
@Composable
private fun SesHalkasi(modifier: Modifier) {
    var zaman by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val bas = withFrameMillis { it }
        while (true) withFrameMillis { zaman = (it - bas) / 1000f }
    }
    Canvas(modifier) {
        val n = 64
        val merkez = Offset(size.width / 2, size.height / 2)
        val yaricap = 112.dp.toPx()
        val boy = 24.dp.toPx()
        val en = 3.dp.toPx()
        for (i in 0 until n) {
            val kk = ((sin(i.toFloat() / n * 2 * PI) + 1) / 2).toFloat()
            val renk = lerp(Renk.Bebek, Renk.Nane, kk)
            val sure = 0.5f + ((i * 7) % 5) * 0.08f
            val p = ((zaman + i.toFloat() / n * 1.2f) / sure) % 2f
            val ucgen = if (p < 1f) p else 2f - p
            val e = ucgen * ucgen * (3 - 2 * ucgen) // ease-in-out
            val olcek = 0.25f + 1.35f * e
            val saydam = 0.35f + 0.65f * e
            rotate(360f / n * i, merkez) {
                val h = boy * olcek
                drawLine(renk.copy(alpha = saydam), Offset(merkez.x, merkez.y - yaricap),
                    Offset(merkez.x, merkez.y - yaricap - h), en, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun AkanYazi(metin: String, renk: Color, sureMs: Int, ters: Boolean, modifier: Modifier) {
    var genislik by remember { mutableFloatStateOf(1f) }
    val t = rememberInfiniteTransition(label = "akan")
    val f by t.animateFloat(0f, 1f, infiniteRepeatable(tween(sureMs, easing = LinearEasing)), label = "f")
    val kayma = if (ters) -genislik * (1f - f) else -genislik * f
    Row(modifier.wrapContentWidth(unbounded = true, align = Alignment.Start).graphicsLayer { translationX = kayma }) {
        repeat(3) { i ->
            Text(metin, style = yazi(112.sp, 900, renk).copy(drawStyle = Stroke(1.dp.value * 2.6f)), maxLines = 1,
                softWrap = false, modifier = Modifier.padding(end = 40.dp)
                    .then(if (i == 0) Modifier.onSizeChanged { genislik = it.width.toFloat() + 40.dp.value * 2.6f } else Modifier))
        }
    }
}

@Composable
private fun Cip(simge: String, ad: String, renk: Color, tikla: () -> Unit) {
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(Renk.Yuzey.copy(alpha = 0.85f))
            .border(1.dp, Renk.Cizgi, RoundedCornerShape(20.dp)).basinca(0.95f, tikla).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Ikon(simge, renk, 16.dp)
        Text(ad, style = yazi(13.sp, 700, renk))
    }
}

@Composable
private fun Kaydirici(
    dx: Float, k: Float, sag: Boolean, gecti: Boolean, surukluyor: Boolean,
    basla: () -> Unit, surukle: (Float) -> Unit, birak: () -> Unit, cevapla: () -> Unit, reddet: () -> Unit,
) {
    val sonsuz = rememberInfiniteTransition(label = "kaydirici")
    val ipucuKayma by sonsuz.animateFloat(0f, 0f, infiniteRepeatable(keyframes {
        durationMillis = 3200
        0f at 0; 0f at 1984; 16f at 2240; -4f at 2496; -16f at 2688; 4f at 2944; 0f at 3200
    }), label = "ipucu")
    val halka by sonsuz.animateFloat(0f, 1f, infiniteRepeatable(tween(1600)), label = "halka")
    val supur by sonsuz.animateFloat(0f, 1f, infiniteRepeatable(tween(1400)), label = "supur")
    val bosta = dx == 0f && !surukluyor
    val topuz = when {
        dx > 0 -> lerp(Renk.Metin, Renk.Nane, k)
        dx < 0 -> lerp(Renk.Metin, Renk.Kirmizi, k)
        else -> Renk.Metin
    }
    val cerceve = if (gecti) (if (sag) Renk.Nane else Renk.Kirmizi) else Renk.Cizgi
    val sekil = RoundedCornerShape(48.dp)
    BoxWithConstraints(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(96.dp).clip(sekil).background(Renk.Kart.copy(alpha = 0.92f))
            .border(1.dp, cerceve, sekil)
    ) {
        val yarim = constraints.maxWidth / 2f
        // Merkezden yana dolan renk.
        Box(Modifier.fillMaxSize().drawBehind {
            val ekle = 40.dp.toPx()
            if (dx > 0) drawRect(Brush.horizontalGradient(listOf(Renk.Nane.copy(alpha = 0.05f), Renk.Nane.copy(alpha = 0.55f)),
                startX = yarim, endX = yarim + dx + ekle), Offset(yarim, 0f), Size(dx + ekle, size.height))
            if (dx < 0) drawRect(Brush.horizontalGradient(listOf(Renk.Kirmizi.copy(alpha = 0.55f), Renk.Kirmizi.copy(alpha = 0.05f)),
                startX = yarim + dx - ekle, endX = yarim), Offset(yarim + dx - ekle, 0f), Size(-dx + ekle, size.height))
        })
        UcDugme(Modifier.align(Alignment.CenterStart).padding(start = 10.dp), Renk.KirmiziAcik, Renk.Kirmizi,
            if (dx < 0) 1f + 0.18f * k else 1f, 135f, stringResource(R.string.reddet), reddet)
        UcDugme(Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), Renk.Nane, Renk.Nane,
            if (dx > 0) 1f + 0.18f * k else 1f, 0f, stringResource(R.string.cevapla), cevapla)
        if (bosta) {
            val e = supur
            val a = if (e < 0.4f) e / 0.4f else 1f - (e - 0.4f) / 0.6f
            Box(Modifier.align(Alignment.Center).offset(x = (-100).dp).graphicsLayer { translationX = (30f - 90f * e) * density; alpha = a }
                .size(22.dp, 3.dp).clip(RoundedCornerShape(2.dp)).background(Renk.KirmiziAcik))
            Box(Modifier.align(Alignment.Center).offset(x = 100.dp).graphicsLayer { translationX = (-30f + 90f * e) * density; alpha = a }
                .size(22.dp, 3.dp).clip(RoundedCornerShape(2.dp)).background(Renk.Nane))
        }
        Box(
            Modifier.align(Alignment.Center).size(80.dp)
                .graphicsLayer { translationX = dx + if (bosta) ipucuKayma * density else 0f }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { basla() }, onDragEnd = { birak() }, onDragCancel = { birak() },
                        onHorizontalDrag = { c, d -> c.consume(); surukle(d) })
                }
                .semantics {
                    contentDescription = "Kaydır: sağa cevapla, sola reddet"
                    onClick { cevapla(); true }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.fillMaxSize().graphicsLayer { val s = 1f + 0.9f * halka; scaleX = s; scaleY = s; alpha = 0.6f * (1f - halka) }
                .border(2.dp, topuz, CircleShape))
            Box(
                Modifier.fillMaxSize().shadow(if (dx == 0f) 18.dp else 28.dp, CircleShape,
                    ambientColor = if (dx == 0f) Renk.Metin else topuz, spotColor = if (dx == 0f) Renk.Metin else topuz)
                    .clip(CircleShape).background(topuz),
                contentAlignment = Alignment.Center
            ) {
                val donus = if (dx < 0) 135f * k else -12f * k
                Ikon(Simge.TELEFON, Renk.Siyah10, 32.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = donus })
            }
        }
    }
}

@Composable
private fun UcDugme(modifier: Modifier, renk: Color, zemin: Color, olcek: Float, donus: Float, etiket: String, tikla: () -> Unit) {
    Box(
        modifier.size(76.dp).graphicsLayer { scaleX = olcek; scaleY = olcek }.clip(CircleShape)
            .background(zemin.copy(alpha = 0.12f)).basinca(0.92f, tikla, etiket),
        contentAlignment = Alignment.Center
    ) { Ikon(Simge.TELEFON, renk, 28.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = donus }) }
}

/** Topuzdan ekrana yayılan renk; cevapta kendini çizen onay işareti ve "Bağlanıyor". */
@Composable
private fun Patlama(cevap: Boolean, gorusmeyeGec: () -> Unit) {
    val r = remember { Animatable(0.08f) }
    val icerik = remember { Animatable(0f) }
    val cizgi = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { r.animateTo(14f, tween(700, easing = Patlama)) }
        launch { icerik.animateTo(1f, tween(450, 450)) }
        launch { cizgi.animateTo(1f, tween(500, 600)) }
    }
    val renk = if (cevap) Renk.Nane else Renk.Kirmizi
    val yaziRengi = if (cevap) Renk.NaneKoyu else Renk.KirmiziKoyu
    Box(Modifier.fillMaxSize().then(if (cevap) Modifier.basinca(1f, gorusmeyeGec) else Modifier)) {
        Canvas(Modifier.fillMaxSize()) {
            val merkez = Offset(size.width / 2, size.height - 106.dp.toPx())
            drawCircle(renk, radius = 40.dp.toPx() * r.value, center = merkez)
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp).graphicsLayer {
                alpha = icerik.value; translationY = (1f - icerik.value) * 16.dp.toPx()
                val s = 0.96f + 0.04f * icerik.value; scaleX = s; scaleY = s
            },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            if (cevap) {
                Canvas(Modifier.size(88.dp)) {
                    val u = size.width / 24f
                    drawCircle(yaziRengi.copy(alpha = 0.25f), radius = 10f * u, style = Stroke(2.2f * u))
                    val yol = androidx.compose.ui.graphics.Path().apply {
                        moveTo(7f * u, 12.5f * u); lineTo(10.2f * u, 15.7f * u); lineTo(17f * u, 9f * u)
                    }
                    val olcer = androidx.compose.ui.graphics.PathMeasure().apply { setPath(yol, false) }
                    val parca = androidx.compose.ui.graphics.Path()
                    olcer.getSegment(0f, olcer.length * cizgi.value, parca, true)
                    drawPath(parca, yaziRengi, style = Stroke(2.2f * u, cap = StrokeCap.Round))
                }
                Spacer(Modifier.height(18.dp))
            }
            Text(stringResource(if (cevap) R.string.baglaniyor else R.string.reddedildi), style = yazi(30.sp, 900, yaziRengi))
            if (cevap) {
                Text(stringResource(R.string.bagladi_alt), style = yazi(15.sp, 700, yaziRengi.copy(alpha = 0.75f)),
                    modifier = Modifier.padding(top = 16.dp))
            }
        }
    }
}

@Suppress("unused") private fun yuvarla(f: Float) = f.roundToInt()
@Suppress("unused") private val bos = Modifier.width(0.dp)
