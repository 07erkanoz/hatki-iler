package com.erkan.hat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.R
import kotlinx.coroutines.delay

/**
 * Süren görüşme: kişi, süre, karşı tarafın sesinden çizilen dalga, mikrofon / hoparlör / tuşlar ve bitir.
 * Gelen ekranındaki halka ve renklerle aynı dil.
 */
@Composable
fun GorusmeEkrani(
    ad: String, numara: String, baglandi: Boolean, sesGeliyor: Boolean, sesAcik: Boolean,
    seviye: Float, sessiz: Boolean, hoparlor: Boolean,
    sessizDegistir: () -> Unit, hoparlorDegistir: () -> Unit, tusGonder: ((Char) -> Unit)?, bitir: () -> Unit,
) {
    val renk = Renk.kisi(ad)
    var gecen by remember { mutableLongStateOf(0L) }
    LaunchedEffect(baglandi) { if (baglandi) { gecen = 0; while (true) { delay(1000); gecen++ } } }
    var tuslar by remember { mutableStateOf(false) }
    var basilan by remember { mutableStateOf("") }
    BackHandler(tuslar) { tuslar = false }

    // Son 48 ses düzeyi; dalga sağdan akar.
    val dalga = remember { mutableStateListOf<Float>().apply { repeat(48) { add(0f) } } }
    LaunchedEffect(Unit) {
        while (true) { delay(70); dalga.removeAt(0); dalga.add(seviyeOku()) }
    }
    sonSeviye = seviye

    val sonsuz = rememberInfiniteTransition(label = "gorusme")
    val nefes by sonsuz.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "n")

    Box(Modifier.fillMaxSize().background(Renk.Zemin)) {
        Canvas(Modifier.fillMaxWidth().height(520.dp)) {
            val c = Offset(size.width / 2, 250.dp.toPx())
            val r = 230.dp.toPx() * (1f + 0.25f * seviye)
            drawCircle(Brush.radialGradient(listOf(renk.copy(alpha = 0.22f + 0.2f * seviye), Color.Transparent), c, r), r, c)
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.padding(top = 14.dp, start = 20.dp, end = 20.dp).fillMaxWidth().yuksel(),
                verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xCC0E0E10))
                        .border(1.dp, Renk.Cizgi, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CanliNokta(if (baglandi) Renk.Nane else Renk.Sari)
                    Text(stringResource(R.string.samsung_hatti), style = yazi(12.sp, 700, Renk.Metin2))
                }
            }
            val ustBosluk by animateDpAsState(if (tuslar) 18.dp else 54.dp, label = "ub")
            Column(Modifier.fillMaxWidth().padding(top = ustBosluk), horizontalAlignment = Alignment.CenterHorizontally) {
                // Tuş takımı açıkken avatar ve dalga gizlenir; tuşlar ve düğmeler ekrana sığar.
                AnimatedVisibility(!tuslar, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(196.dp)) {
                        val a = 0.5f * (1f - nefes)
                        drawCircle(renk.copy(alpha = a * (0.4f + seviye)), radius = size.minDimension / 2 * (0.8f + 0.2f * nefes),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                    }
                    Box(Modifier.size(148.dp).graphicsLayer { val s = 1f + 0.05f * seviye; scaleX = s; scaleY = s }
                        .shadow(30.dp, CircleShape, ambientColor = renk, spotColor = renk).clip(CircleShape)) {
                        Avatar(ad, 148.dp, yaziBoyutu = 46.sp, yaziRengi = Color(0xFF0A1A24), kalinlik = 900, numara = numara)
                    }
                }
                Spacer(Modifier.height(26.dp))
                }
                }
                Text(ad, style = yazi(32.sp, 900, Renk.Metin, (-0.7).sp), textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp).yuksel(80, 22.dp, 550))
                Text(numaraBicimi(numara), style = yazi(15.sp, 600, Renk.Soluk), modifier = Modifier.padding(top = 8.dp).yuksel(120))
                Spacer(Modifier.height(18.dp))
                val durum = when {
                    !baglandi -> stringResource(R.string.araniyor)
                    !sesAcik || !sesGeliyor -> stringResource(if (gecen > 6 && !sesGeliyor) R.string.ses_yok else R.string.ses_bekleniyor)
                    else -> sure(gecen)
                }
                val durumRengi by animateColorAsState(
                    if (baglandi && sesGeliyor) Renk.Nane else if (baglandi && gecen > 6) Renk.KirmiziAcik else Renk.Soluk, label = "dr")
                Text(durum, style = yazi(if (baglandi && sesGeliyor) 22.sp else 15.sp, 800, durumRengi, 0.5.sp),
                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
            }

            AnimatedVisibility(!tuslar, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Canvas(Modifier.padding(top = 30.dp, start = 28.dp, end = 28.dp).fillMaxWidth().height(64.dp)) {
                val n = dalga.size
                val adim = size.width / n
                val orta = size.height / 2
                for (i in 0 until n) {
                    val v = dalga[i]
                    val h = (4.dp.toPx() + v * size.height * 0.9f) / 2
                    val a = 0.25f + 0.75f * (i.toFloat() / n)
                    drawLine(Renk.Nane.copy(alpha = a), Offset(i * adim + adim / 2, orta - h), Offset(i * adim + adim / 2, orta + h),
                        3.dp.toPx(), StrokeCap.Round)
                }
            }
            }

            Spacer(Modifier.weight(1f))

            AnimatedVisibility(tuslar, enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut() + slideOutVertically { it / 3 }) {
                Column(Modifier.padding(horizontal = 46.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(basilan.takeLast(18), style = yazi(24.sp, 700, Renk.Metin), modifier = Modifier.height(32.dp))
                    listOf("123", "456", "789", "*0#").forEach { s ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            s.forEach { d ->
                                Box(Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF0F0F12))
                                    .basinca(0.92f, { basilan += d; tusGonder?.invoke(d) }, d.toString()),
                                    contentAlignment = Alignment.Center) { Text(d.toString(), style = yazi(24.sp, 600)) }
                            }
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 18.dp).yuksel(200),
                horizontalArrangement = Arrangement.SpaceEvenly) {
                Kontrol(if (sessiz) Simge.MIKROFON_KAPALI else Simge.MIKROFON, stringResource(R.string.mikrofon), sessiz, sessizDegistir)
                Kontrol(Simge.HOPARLOR, stringResource(R.string.hoparlor), hoparlor, hoparlorDegistir)
                if (tusGonder != null) Kontrol(Simge.AYAR, stringResource(R.string.tuslar), tuslar) { tuslar = !tuslar }
            }
            Box(Modifier.fillMaxWidth().padding(bottom = 30.dp, top = 6.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(80.dp).shadow(26.dp, CircleShape, ambientColor = Renk.Kirmizi, spotColor = Renk.Kirmizi)
                        .clip(CircleShape).background(Renk.Kirmizi).basinca(0.92f, bitir, stringResource(R.string.bitir)),
                    contentAlignment = Alignment.Center
                ) { Ikon(Simge.TELEFON, Renk.KirmiziKoyu, 32.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = 135f }) }
            }
        }
    }
}

@Volatile private var sonSeviye = 0f
private fun seviyeOku() = sonSeviye

@Composable
private fun Kontrol(simge: String, ad: String, acik: Boolean, tikla: () -> Unit) {
    val zemin by animateColorAsState(if (acik) Renk.Metin else Renk.Yuzey2, label = "kz")
    val on by animateColorAsState(if (acik) Renk.Siyah10 else Renk.Metin, label = "ko")
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(68.dp).clip(CircleShape).background(zemin).border(1.dp, Renk.Cizgi, CircleShape).basinca(0.92f, tikla, ad),
            contentAlignment = Alignment.Center) { Ikon(simge, on, 26.dp, kalinlik = 2.2f) }
        Text(ad, style = yazi(12.sp, 700, Renk.Soluk))
    }
}
