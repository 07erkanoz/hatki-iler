package com.erkan.hat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Guncelleme
import com.erkan.hat.R

/** Güncelleme sayfası açık mı (kart, Ayarlar ve bildirimden açılır). */
val GuncellemeSayfasiAcik = mutableStateOf(false)

private fun Guncelleme.Durum.surum(): Guncelleme.Surum? = when (this) {
    is Guncelleme.Durum.Var -> surum
    is Guncelleme.Durum.Indiriliyor -> surum
    is Guncelleme.Durum.Kuruluyor -> surum
    is Guncelleme.Durum.Hata -> surum
    else -> null
}

/** Aramalar'ın üstünde ince "Yeni sürüm hazır" kartı; × bu sürüm için gizler. */
@Composable
fun GuncellemeKarti(modifier: Modifier = Modifier) {
    val durum by Guncelleme.durum.collectAsState()
    val surum = durum.surum()
    val goster = surum != null && (durum !is Guncelleme.Durum.Var || surum.etiket != Guncelleme.gizlenen)
    AnimatedVisibility(goster, modifier, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        val s = surum ?: return@AnimatedVisibility
        val sekil = RoundedCornerShape(22.dp)
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().clip(sekil)
                .background(Brush.linearGradient(listOf(Renk.Nane.copy(alpha = 0.16f), Renk.Bebek.copy(alpha = 0.14f))))
                .border(1.dp, Renk.Nane.copy(alpha = 0.3f), sekil)
                .basinca(0.98f, { GuncellemeSayfasiAcik.value = true }, stringResource(R.string.guncelleme_hazir))
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GuncellemeIkonu(38.dp, (durum as? Guncelleme.Durum.Indiriliyor)?.oran)
            Column(Modifier.weight(1f)) {
                Text(stringResource(when (durum) {
                    is Guncelleme.Durum.Indiriliyor -> R.string.guncelleme_indiriliyor
                    is Guncelleme.Durum.Kuruluyor -> R.string.guncelleme_kuruluyor
                    is Guncelleme.Durum.Hata -> R.string.guncelleme_hata
                    else -> R.string.guncelleme_hazir
                }), style = yazi(14.sp, 800, Renk.Metin), maxLines = 1)
                Text(s.notlar.firstOrNull() ?: s.etiket, style = yazi(12.sp, 500, Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (durum is Guncelleme.Durum.Var) Box(Modifier.size(36.dp).clip(CircleShape)
                .basinca(0.9f, { Guncelleme.gizlenen = s.etiket; Guncelleme.vazgec() }, stringResource(R.string.kapat)),
                contentAlignment = Alignment.Center) { Ikon(Simge.KAPAT, Renk.Soluk, 16.dp, kalinlik = 2.4f) }
        }
    }
}

/** Uygulama simgesi ve çevresinde indirme ilerlemesi halkası. */
@Composable
private fun GuncellemeIkonu(boyut: androidx.compose.ui.unit.Dp, oran: Float?) {
    val gorunen by animateFloatAsState(oran ?: 0f, tween(300), label = "oran")
    Box(Modifier.size(boyut), contentAlignment = Alignment.Center) {
        if (oran != null) Canvas(Modifier.fillMaxSize()) {
            val en = 3.dp.toPx()
            drawCircle(Renk.Yuzey2, size.minDimension / 2 - en / 2, style = Stroke(en))
            drawArc(Renk.Nane, -90f, 360f * gorunen, false,
                topLeft = androidx.compose.ui.geometry.Offset(en / 2, en / 2),
                size = androidx.compose.ui.geometry.Size(size.width - en, size.height - en), style = Stroke(en, cap = StrokeCap.Round))
        }
        Box(Modifier.size(if (oran != null) boyut * 0.74f else boyut).clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0xFF7CF5C9), Color(0xFF1FBF94), Color(0xFF0E8F78)))),
            contentAlignment = Alignment.Center) { Ikon(Simge.TELEFON, Color.White, boyut * 0.4f, dolu = true) }
    }
}

/** Alttan açılan "Hat güncellemesi" sayfası: yenilikler, boyut, indirme ilerlemesi ve Güncelle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuncellemeSayfasi() {
    if (!GuncellemeSayfasiAcik.value) return
    val ctx = LocalContext.current
    val durum by Guncelleme.durum.collectAsState()
    val s = durum.surum()
    ModalBottomSheet(onDismissRequest = { GuncellemeSayfasiAcik.value = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Renk.KartOpak, contentColor = Renk.Metin) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                GuncellemeIkonu(58.dp, (durum as? Guncelleme.Durum.Indiriliyor)?.oran)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.guncelleme_baslik), style = yazi(19.sp, 800, Renk.Metin))
                    Text(if (s == null) stringResource(if (durum is Guncelleme.Durum.Denetleniyor) R.string.guncelleme_denetleniyor
                        else R.string.guncelleme_guncel)
                    else listOf(s.tarih, if (s.boyut > 0) "%.1f MB".format(s.boyut / 1_048_576f) else "").filter { it.isNotBlank() }
                        .joinToString(" · "), style = yazi(12.5.sp, 500, Renk.Soluk))
                }
            }
            // Bütün test sürümleri "0.3.2" diye görünüyor; hangisinin yüklü, hangisinin yeni olduğu derleme koduyla ayrılır.
            SurumKarsilastirma(s)
            if (s != null && s.notlar.isNotEmpty()) {
                Text(stringResource(R.string.yenilikler).uppercase(java.util.Locale.forLanguageTag("tr")), style = BolumBasligi,
                    modifier = Modifier.padding(top = 18.dp, bottom = 8.dp, start = 2.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Renk.Yuzey2).padding(vertical = 4.dp)) {
                    s.notlar.forEach { n ->
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Ikon(Simge.TAMAM, Renk.Nane, 16.dp, kalinlik = 2.8f)
                            Text(n, style = yazi(13.5.sp, 600, Renk.Metin))
                        }
                    }
                }
            }
            val izinGerekli by Guncelleme.izinGerekli.collectAsState()
            if (izinGerekli && durum is Guncelleme.Durum.Var) Text(stringResource(R.string.guncelleme_izin_aciklama),
                style = yazi(13.sp, 600, Renk.Sari).copy(lineHeight = 19.sp), modifier = Modifier.padding(top = 14.dp))
            when (durum) {
                is Guncelleme.Durum.Indiriliyor -> {
                    val oran = (durum as Guncelleme.Durum.Indiriliyor).oran
                    Text(stringResource(R.string.guncelleme_indiriliyor_oran, (oran * 100).toInt()), style = yazi(13.sp, 600, Renk.Soluk),
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp))
                    Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Renk.Yuzey2)) {
                        Box(Modifier.fillMaxWidth(oran).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Renk.Nane))
                    }
                }
                is Guncelleme.Durum.Hata -> Text(stringResource(R.string.guncelleme_hata_aciklama) + "\n" +
                    (durum as Guncelleme.Durum.Hata).neden, style = yazi(13.sp, 600, Renk.KirmiziAcik),
                    modifier = Modifier.padding(top = 14.dp))
                else -> Unit
            }
            Row(Modifier.padding(top = 18.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val indiriyor = durum is Guncelleme.Durum.Indiriliyor || durum is Guncelleme.Durum.Kuruluyor
                Box(Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(25.dp)).background(Renk.Yuzey2)
                    .basinca(0.97f, { GuncellemeSayfasiAcik.value = false }), contentAlignment = Alignment.Center) {
                    Text(stringResource(if (indiriyor) R.string.arka_planda else R.string.sonra), style = yazi(15.sp, 800, Renk.Metin))
                }
                val etkin = s != null && !indiriyor
                Row(Modifier.weight(1.4f).height(50.dp).clip(RoundedCornerShape(25.dp))
                    .background(if (etkin) Renk.Nane else Renk.Yuzey2)
                    .basinca(0.97f, {
                        if (s != null && !indiriyor) Guncelleme.indir(ctx, s)
                        else if (s == null && durum !is Guncelleme.Durum.Denetleniyor) Guncelleme.denetle()
                    }),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    Text(stringResource(when {
                        durum is Guncelleme.Durum.Kuruluyor -> R.string.guncelleme_kuruluyor_kisa
                        indiriyor -> R.string.guncelleme_indiriliyor_kisa
                        s == null -> R.string.guncelleme_denetle
                        durum is Guncelleme.Durum.Hata -> R.string.tekrar_dene
                        else -> R.string.guncelle
                    }), style = yazi(15.sp, 800, if (etkin) Renk.NaneKoyu else Renk.Metin))
                }
            }
        }
    }
}

/** Yüklü derleme ve (varsa) yeni derleme: "0.3.2 · 838e898 → 0.3.2 · 64882e0". */
@Composable
private fun SurumKarsilastirma(s: Guncelleme.Surum?) {
    val yuklu = com.erkan.hat.BuildConfig.VERSION_NAME + " · " + com.erkan.hat.BuildConfig.DERLEME
    Column(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey2)
        .padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Text(stringResource(R.string.guncelleme_yuklu), style = yazi(13.sp, 600, Renk.Soluk), modifier = Modifier.weight(1f))
            Text(yuklu, style = yazi(13.sp, 700, Renk.Metin))
        }
        if (s != null) Row {
            Text(stringResource(R.string.guncelleme_yeni), style = yazi(13.sp, 600, Renk.Soluk), modifier = Modifier.weight(1f))
            Text(Guncelleme.surumAdi(s), style = yazi(13.sp, 800, Renk.Nane))
        }
    }
}
