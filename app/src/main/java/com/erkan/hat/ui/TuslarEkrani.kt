package com.erkan.hat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Kisi
import com.erkan.hat.R

private val harfler = mapOf('2' to "ABC", '3' to "DEF", '4' to "GHI", '5' to "JKL", '6' to "MNO",
    '7' to "PQRS", '8' to "TUV", '9' to "WXYZ", '0' to "+")

/** 0500 000 00 00 biçimi. */
fun numaraBicimi(ham: String): String {
    val d = ham.filter { !it.isWhitespace() }
    if (d.startsWith("+") || d.any { it == '*' || it == '#' }) return d
    return listOf(d.take(4), d.drop(4).take(3), d.drop(7).take(2), d.drop(9).take(2), d.drop(11))
        .filter { it.isNotEmpty() }.joinToString(" ")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TuslarEkrani(rehber: List<Kisi>, geri: () -> Unit, kisiAc: (String) -> Unit, ara: (String) -> Unit, rehberAc: () -> Unit) {
    var numara by rememberSaveable { mutableStateOf("") }
    val dokunma = LocalHapticFeedback.current
    val eslesen = remember(numara, rehber) {
        val q = numara.filter { it.isDigit() }
        if (q.length < 3) null else rehber.firstOrNull { it.numara.filter { c -> c.isDigit() }.contains(q) }
    }
    Column(
        Modifier.fillMaxSize().background(Renk.Zemin).statusBarsPadding().navigationBarsPadding()
            .padding(top = 12.dp, bottom = 34.dp)
    ) {
        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            YuvarlakDugme(Simge.GERI, stringResource(R.string.geri), tikla = geri)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey)
                    .border(1.dp, Renk.Cizgi2, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Ikon(Simge.TELEFON_KUCUK, Renk.Nane, 14.dp, kalinlik = 2.2f)
                Text(stringResource(R.string.samsung_hattiyla), style = yazi(12.sp, 700, Renk.Soluk))
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(44.dp))
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Text(
                if (numara.isEmpty()) stringResource(R.string.numara_gir) else numaraBicimi(numara),
                style = yazi(40.sp, 700, if (numara.isEmpty()) Renk.Soluk2 else Renk.Metin, (-0.4).sp),
                textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.heightIn(min = 54.dp)
            )
            Spacer(Modifier.height(12.dp))
            AnimatedVisibility(eslesen != null, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
                val k = eslesen ?: return@AnimatedVisibility
                Row(
                    Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(Renk.Yuzey)
                        .border(1.dp, Renk.Cizgi2, RoundedCornerShape(22.dp)).basinca(0.96f, { kisiAc(k.numara) })
                        .padding(start = 6.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Avatar(k.ad, 32.dp, yaziBoyutu = 12.sp, kalinlik = 800, numara = k.numara)
                    Text(k.ad, style = yazi(14.sp, 700))
                    Text(stringResource(R.string.mobil), style = yazi(13.sp, 600, Renk.Soluk))
                }
            }
        }

        val tuslar = listOf('1', '2', '3', '4', '5', '6', '7', '8', '9', '*', '0', '#')
        Column(Modifier.padding(horizontal = 46.dp).yuksel(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            tuslar.chunked(3).forEach { s ->
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    s.forEach { d ->
                        Tus(d, harfler[d].orEmpty(), Modifier.weight(1f),
                            bas = { dokunma.performHapticFeedback(HapticFeedbackType.TextHandleMove); if (numara.length < 16) numara += d },
                            uzun = { if (d == '0') numara += '+' else numara += d })
                    }
                }
            }
        }

        Row(Modifier.padding(start = 46.dp, end = 46.dp, top = 22.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(Modifier.size(56.dp).clip(CircleShape).basinca(0.9f, rehberAc, stringResource(R.string.rehber)),
                    contentAlignment = Alignment.Center) { Ikon(Simge.KISI, Renk.Soluk, 24.dp) }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(76.dp).shadow(24.dp, CircleShape, ambientColor = Renk.Nane, spotColor = Renk.Nane)
                        .clip(CircleShape).background(Renk.Nane)
                        .basinca(0.94f, { if (numara.isNotEmpty()) ara(numara) }, stringResource(R.string.ara)),
                    contentAlignment = Alignment.Center
                ) { Ikon(Simge.TELEFON, Renk.NaneKoyu, 30.dp, dolu = true) }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape)
                        .combinedClickable(onClick = { numara = numara.dropLast(1) }, onLongClick = { numara = "" })
                        .semantics { contentDescription = "Sil" },
                    contentAlignment = Alignment.Center
                ) { Ikon(Simge.SIL, Renk.Soluk, 26.dp) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tus(d: Char, l: String, modifier: Modifier, bas: () -> Unit, uzun: () -> Unit) {
    val k = remember { MutableInteractionSource() }
    val basili by k.collectIsPressedAsState()
    Column(
        modifier.height(76.dp).graphicsLayer { val s = if (basili) 0.92f else 1f; scaleX = s; scaleY = s }
            .clip(RoundedCornerShape(38.dp)).background(if (basili) Renk.Basili else Color(0xFF0F0F12))
            .combinedClickable(interactionSource = k, indication = null, onClick = bas, onLongClick = uzun)
            .semantics { contentDescription = d.toString() },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text(d.toString(), style = yazi(30.sp, 600))
        Text(l, style = yazi(10.sp, 700, Renk.Soluk2, 1.8.sp), modifier = Modifier.heightIn(min = 12.dp))
    }
}
