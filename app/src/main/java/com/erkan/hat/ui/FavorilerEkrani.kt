package com.erkan.hat.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Kayit
import com.erkan.hat.R
import com.erkan.hat.numaraAnahtari

data class Favori(val ad: String, val numara: String, val sonArama: Kayit?)

@Composable
fun FavorilerEkrani(
    favoriler: List<Favori>, gecmis: List<Kayit>, adBul: (String) -> String,
    kisiAc: (String) -> Unit, ara: (String) -> Unit, cikar: (String) -> Unit,
) {
    var duzenle by rememberSaveable { mutableStateOf(false) }
    val sik = remember(gecmis) {
        val sinir = System.currentTimeMillis() - 30L * 24 * 3600 * 1000
        gecmis.filter { it.zaman >= sinir }.groupBy { numaraAnahtari(it.numara) }
            .map { (_, l) -> l.first() to l.size }.sortedByDescending { it.second }.take(6)
    }
    Column(Modifier.fillMaxSize().background(Renk.Zemin).verticalScroll(rememberScrollState())) {
        Row(
            Modifier.statusBarsPadding().padding(top = 18.dp, start = 22.dp, end = 22.dp).fillMaxWidth().yuksel(),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(stringResource(R.string.sekme_favoriler), style = yazi(34.sp, 800, Renk.Metin, (-1.02).sp),
                modifier = Modifier.weight(1f))
            Box(
                Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(Renk.Yuzey)
                    .border(1.dp, Renk.Cizgi, RoundedCornerShape(20.dp)).basinca(0.94f, { duzenle = !duzenle })
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(if (duzenle) R.string.bitti else R.string.duzenle),
                    style = yazi(13.sp, 700, if (duzenle) Renk.Nane else Renk.Metin))
            }
        }

        if (favoriler.isEmpty()) {
            Text(stringResource(R.string.favori_bos), style = yazi(14.sp, 600, Renk.Soluk2),
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 28.dp))
        } else {
            BoxWithConstraints(Modifier.padding(top = 20.dp, start = 22.dp, end = 22.dp).fillMaxWidth()) {
                val bosluk = 10.dp
                val sutun = (maxWidth - bosluk * 2) / 3
                val satir = 104.dp
                Column(verticalArrangement = Arrangement.spacedBy(bosluk)) {
                    val ilk = favoriler.first()
                    val yan = favoriler.drop(1).take(2)
                    Row(horizontalArrangement = Arrangement.spacedBy(bosluk)) {
                        Karo(ilk, true, sutun * 2 + bosluk, satir * 2 + bosluk, 80, duzenle, kisiAc, ara, cikar)
                        Column(verticalArrangement = Arrangement.spacedBy(bosluk)) {
                            yan.forEachIndexed { i, f -> Karo(f, false, sutun, satir, 140 + 60 * i, duzenle, kisiAc, ara, cikar) }
                        }
                    }
                    favoriler.drop(3).chunked(3).forEachIndexed { r, grup ->
                        Row(horizontalArrangement = Arrangement.spacedBy(bosluk)) {
                            grup.forEachIndexed { i, f ->
                                Karo(f, false, sutun, satir, 260 + 60 * (r * 3 + i), duzenle, kisiAc, ara, cikar)
                            }
                        }
                    }
                }
            }
        }

        if (sik.isNotEmpty()) {
            Row(
                Modifier.padding(top = 32.dp, start = 22.dp, end = 22.dp, bottom = 4.dp).fillMaxWidth().yuksel(450),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(stringResource(R.string.sik_arananlar).uppercase(), style = BolumBasligi, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.son_30_gun), style = yazi(12.sp, 600, Renk.Soluk2))
            }
            val enCok = sik.first().second.toFloat()
            sik.forEachIndexed { i, (k, adet) ->
                SikSatir(i + 1, k.ad.ifBlank { adBul(k.numara) }.ifBlank { k.numara }, adet, adet / enCok, 500 + 60 * i,
                    { kisiAc(k.numara) }, { ara(k.numara) })
            }
        }
        Spacer(Modifier.height(AltBosluk))
    }
}

@Composable
private fun Karo(
    f: Favori, buyuk: Boolean, en: Dp, boy: Dp, gecikme: Int, duzenle: Boolean,
    kisiAc: (String) -> Unit, ara: (String) -> Unit, cikar: (String) -> Unit,
) {
    val renk = Renk.kisi(f.ad)
    val giris = remember { Animatable(0f) }
    LaunchedEffect(Unit) { giris.animateTo(1f, tween(600, gecikme, Yay)) }
    val sekil = RoundedCornerShape(26.dp)
    Box(
        Modifier.size(en, boy)
            .graphicsLayer {
                alpha = giris.value
                translationY = (1f - giris.value) * 20.dp.toPx()
                val s = 0.92f + 0.08f * giris.value
                scaleX = s; scaleY = s
            }
            .clip(sekil).background(renk)
            .basinca(0.97f, { kisiAc(f.numara) }, f.ad)
    ) {
        // Köşeden taşan büyük, soluk baş harfler.
        Text(bashHarfler(f.ad), style = yazi(if (buyuk) 150.sp else 64.sp, 900, Color(0x210A0A0A), (-4).sp),
            maxLines = 1, softWrap = false,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = if (buyuk) (-34).dp else (-14).dp))
        if (buyuk) EsitleyiciCubuklar(Modifier.align(Alignment.TopStart).padding(18.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp).padding(end = if (buyuk) 56.dp else 40.dp)) {
            Text(f.ad.split(' ').first(), style = yazi(if (buyuk) 26.sp else 15.sp, 800, Renk.Siyah10, (-0.4).sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (buyuk && f.sonArama != null) {
                Text(stringResource(R.string.son_arama, saat(f.sonArama.zaman)) +
                    if (f.sonArama.sure > 0) " · " + sureMetni(f.sonArama.sure) else "",
                    style = yazi(13.sp, 700, Color(0xA80A0A0A)), modifier = Modifier.padding(top = 4.dp))
            }
        }
        val dugme = if (buyuk) 48.dp else 36.dp
        Box(
            Modifier.align(Alignment.BottomEnd).padding(10.dp).size(dugme).clip(CircleShape).background(Renk.Siyah10)
                .basinca(0.88f, { ara(f.numara) }, stringResource(R.string.ara) + " " + f.ad),
            contentAlignment = Alignment.Center
        ) { Ikon(Simge.TELEFON, renk, 18.dp, dolu = true) }
        if (duzenle) {
            Box(
                Modifier.align(Alignment.TopStart).padding(10.dp).size(30.dp).clip(CircleShape).background(Renk.Siyah10)
                    .clickable { cikar(f.numara) },
                contentAlignment = Alignment.Center
            ) { Ikon(Simge.EKSI, Renk.KirmiziAcik, 14.dp, kalinlik = 3f) }
        }
    }
}

/** Büyük karodaki dört siyah çubuk (bar): aşağıdan büyüyüp küçülür. */
@Composable
private fun EsitleyiciCubuklar(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "cubuk")
    Row(modifier.height(18.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        listOf(0, 200, 400, 100).forEach { g ->
            val s by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(800, g), RepeatMode.Reverse,
                androidx.compose.animation.core.StartOffset(g)), label = "s$g")
            Box(Modifier.width(3.dp).fillMaxHeight().graphicsLayer {
                scaleY = s; transformOrigin = TransformOrigin(0.5f, 1f)
            }.clip(RoundedCornerShape(2.dp)).background(Renk.Siyah10))
        }
    }
}

@Composable
private fun SikSatir(sira: Int, ad: String, adet: Int, oran: Float, gecikme: Int, ac: () -> Unit, ara: () -> Unit) {
    val dolum = remember { Animatable(0f) }
    LaunchedEffect(Unit) { dolum.animateTo(1f, tween(800, gecikme, Yay)) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = ac).padding(horizontal = 22.dp, vertical = 12.dp)
            .yuksel(gecikme, sureMs = 450),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("$sira", style = yazi(13.sp, 900, Renk.Soluk2), modifier = Modifier.width(18.dp))
        Avatar(ad, 44.dp, yaziBoyutu = 15.sp, kalinlik = 800)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row {
                Text(ad, style = yazi(15.sp, 700), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.arama_sayisi, adet), style = yazi(12.sp, 700, Renk.Soluk))
            }
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF17171B))) {
                Box(Modifier.fillMaxWidth(oran).fillMaxHeight().graphicsLayer {
                    scaleX = dolum.value; transformOrigin = TransformOrigin(0f, 0.5f)
                }.clip(RoundedCornerShape(2.dp)).background(Renk.kisi(ad)))
            }
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Renk.Yuzey2).border(1.dp, Color(0xFF222227), CircleShape)
                .basinca(0.88f, ara, stringResource(R.string.ara) + " " + ad),
            contentAlignment = Alignment.Center
        ) { Ikon(Simge.TELEFON, Renk.Nane, 18.dp, dolu = true) }
    }
}
