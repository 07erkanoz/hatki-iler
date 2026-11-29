package com.erkan.hat.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Kayit
import com.erkan.hat.KayitTuru
import com.erkan.hat.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val tarihSaat = DateTimeFormatter.ofPattern("d MMMM HH:mm")

@Composable
fun KisiEkrani(
    ad: String, numara: String, kayitlar: List<Kayit>, favori: Boolean,
    geri: () -> Unit, ara: () -> Unit, mesaj: (() -> Unit)?, favoriDegistir: () -> Unit,
) {
    val ctx = LocalContext.current
    val renk = Renk.kisi(ad)
    val halo = rememberInfiniteTransition(label = "halo")
    val h by halo.animateFloat(0f, 1f, infiniteRepeatable(tween(3000), RepeatMode.Reverse), label = "h")
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        pop.animateTo(1f, keyframes { durationMillis = 600; 0f at 0; 1.04f at 360 using Yay; 1f at 600 })
    }
    Box(Modifier.fillMaxSize().background(Renk.Zemin)) {
        Canvas(Modifier.fillMaxWidth().height(320.dp).offset(y = (-120).dp)) {
            val r = 210.dp.toPx() * (1f + 0.08f * h)
            drawCircle(Brush.radialGradient(listOf(renk.copy(alpha = 0.30f * (0.7f + 0.3f * h)), Color.Transparent),
                center = Offset(size.width / 2, size.height / 2 + 60.dp.toPx()), radius = r),
                radius = r, center = Offset(size.width / 2, size.height / 2 + 60.dp.toPx()))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(top = 8.dp, bottom = 40.dp)) {
            Row(Modifier.padding(horizontal = 16.dp)) {
                YuvarlakDugme(Simge.GERI, stringResource(R.string.geri), Color(0xB3141418), geri)
            }
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(ad, 128.dp, RoundedCornerShape(44.dp), 44.sp, Color(0xFF0A1A24), 800,
                    Modifier.graphicsLayer { alpha = pop.value.coerceAtMost(1f); val s = 0.82f + 0.18f * pop.value; scaleX = s; scaleY = s }, numara = numara)
                Spacer(Modifier.height(14.dp))
                Text(ad, style = yazi(30.sp, 800, Renk.Metin, (-0.9).sp), textAlign = TextAlign.Center,
                    modifier = Modifier.yuksel(100).padding(horizontal = 22.dp))
                Text("${numaraBicimi(numara)} · ${stringResource(R.string.mobil)}", style = yazi(15.sp, 600, Renk.Soluk),
                    modifier = Modifier.padding(top = 6.dp).yuksel(100))
            }
            Row(Modifier.padding(top = 26.dp, start = 18.dp, end = 18.dp).yuksel(180), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Eylem(Modifier.weight(1f), Simge.TELEFON, stringResource(R.string.ara), Renk.Nane, Renk.NaneKoyu, dolu = false, tikla = ara)
                if (mesaj != null) Eylem(Modifier.weight(1f), Simge.MESAJ, stringResource(R.string.mesaj), tikla = mesaj)
                val fr by animateColorAsState(if (favori) Renk.Sari else Renk.Metin, label = "fav")
                Eylem(Modifier.weight(1f), Simge.YILDIZ, stringResource(if (favori) R.string.favori else R.string.favorile),
                    yaziRengi = fr, dolu = favori, tikla = favoriDegistir)
                Eylem(Modifier.weight(1f), Simge.KOPYALA, stringResource(R.string.kopyala), tikla = {
                    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("numara", numara))
                    Toast.makeText(ctx, ctx.getString(R.string.kopyalandi), Toast.LENGTH_SHORT).show()
                })
            }
            val toplam = kayitlar.sumOf { it.sure }
            val cevapsiz = kayitlar.count { it.tur == KayitTuru.CEVAPSIZ }
            Row(
                Modifier.padding(top = 26.dp, start = 18.dp, end = 18.dp).fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart)
                    .border(1.dp, Renk.Cizgi3, Yuvarlak22).yuksel(250)
            ) {
                Sayi(Modifier.weight(1f), "${kayitlar.size}", stringResource(R.string.toplam_arama))
                Box(Modifier.size(1.dp, 74.dp).background(Renk.Cizgi3))
                Sayi(Modifier.weight(1f), if (toplam >= 3600) "${toplam / 3600} sa" else "${toplam / 60} dk", stringResource(R.string.toplam_sure))
                Box(Modifier.size(1.dp, 74.dp).background(Renk.Cizgi3))
                Sayi(Modifier.weight(1f), "$cevapsiz", stringResource(R.string.cevapsiz).lowercase(), Renk.KirmiziAcik)
            }
            if (kayitlar.isNotEmpty()) {
                Text(stringResource(R.string.arama_gecmisi).uppercase(), style = BolumBasligi,
                    modifier = Modifier.padding(top = 28.dp, start = 22.dp, end = 22.dp, bottom = 8.dp))
                Column(Modifier.padding(horizontal = 18.dp).clip(Yuvarlak22).background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak22)) {
                    kayitlar.take(30).forEachIndexed { i, k ->
                        if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi3))
                        GecmisSatiri(k, (300 + 50 * i).coerceAtMost(900))
                    }
                }
            }
        }
    }
}

@Composable
private fun Eylem(
    modifier: Modifier, simge: String, ad: String, zemin: Color = Renk.Yuzey2, yaziRengi: Color = Renk.Metin,
    dolu: Boolean = false, tikla: () -> Unit,
) {
    val cerceve = if (zemin == Renk.Yuzey2) Modifier.border(1.dp, Color(0xFF222227), Yuvarlak22) else Modifier
    Column(
        modifier.height(76.dp).clip(Yuvarlak22).background(zemin).then(cerceve).basinca(0.94f, tikla),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Ikon(simge, yaziRengi, 22.dp, dolu = dolu, kalinlik = 2.2f)
        Spacer(Modifier.height(6.dp))
        Text(ad, style = yazi(12.sp, if (zemin == Renk.Nane) 800 else 700, yaziRengi))
    }
}

@Composable
private fun Sayi(modifier: Modifier, deger: String, ad: String, renk: Color = Renk.Metin) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(deger, style = yazi(22.sp, 800, renk))
        Text(ad, style = yazi(12.sp, 600, Renk.Soluk))
    }
}

@Composable
private fun GecmisSatiri(k: Kayit, gecikme: Int) {
    val (renk, zemin) = when (k.tur) {
        KayitTuru.GELEN -> Renk.Nane to Color(0xFF0F2A22)
        KayitTuru.GIDEN -> Renk.Mavi to Color(0xFF151C33)
        else -> Renk.KirmiziAcik to Color(0xFF2E1214)
    }
    val yol = when (k.tur) {
        KayitTuru.GELEN -> Simge.GELEN_OK
        KayitTuru.GIDEN -> Simge.GIDEN_OK
        else -> Simge.CEVAPSIZ_OK
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp).yuksel(gecikme, sureMs = 450),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(zemin), contentAlignment = Alignment.Center) {
            Ikon(yol, renk, 16.dp, kalinlik = 2.4f)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(turAdi(k.tur), style = yazi(15.sp, 700, if (k.tur == KayitTuru.CEVAPSIZ) Renk.KirmiziAcik else Renk.Metin))
            Text(Instant.ofEpochMilli(k.zaman).atZone(ZoneId.systemDefault()).format(tarihSaat), style = yazi(13.sp, 500, Renk.Soluk))
        }
        Text(if (k.sure > 0) sure(k.sure.toLong()) else "—", style = yazi(13.sp, 700, Renk.Metin2))
    }
}

@Suppress("unused")
private fun kullanilmayan(c: Context) = c
