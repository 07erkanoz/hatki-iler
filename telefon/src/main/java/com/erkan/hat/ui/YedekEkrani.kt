package com.erkan.hat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.R
import com.erkan.hat.Yedek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun Yedek.Parca.ad(): Int = when (this) {
    Yedek.Parca.GECMIS -> R.string.yedek_p_gecmis
    Yedek.Parca.GORSELLER -> R.string.yedek_p_gorseller
    Yedek.Parca.ZILLER -> R.string.yedek_p_ziller
    Yedek.Parca.NOTLAR -> R.string.yedek_p_notlar
    Yedek.Parca.KURALLAR -> R.string.yedek_p_kurallar
    Yedek.Parca.AYARLAR -> R.string.yedek_p_ayarlar
}

internal fun yedekTarihi(ms: Long): String =
    java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", java.util.Locale.getDefault()))

/**
 * Geri yükleme: dosya adı ve içindekiler, tek düğme "Hepsini geri yükle". İsteyen parçaları tek tek seçer.
 * Dosyaya Dosyalar / Drive / WhatsApp'tan dokununca ya da Ayarlar > Yedekleme'den açılır. [ornek]: yalnız testler.
 */
@Composable
internal fun GeriYuklemeSayfasi(kaynak: android.net.Uri?, kapat: () -> Unit, ornek: Yedek.Ozet? = null, ornekAd: String? = null) {
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    val ozet by produceState(ornek, kaynak) {
        if (ornek == null && kaynak != null) value = withContext(Dispatchers.IO) { Yedek.ozetOku(ctx, kaynak) }
    }
    val dosyaAdi = remember(kaynak) {
        ornekAd ?: kaynak?.let { u ->
            runCatching {
                ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }.getOrNull()
        } ?: "Hat-yedek.hat"
    }
    var secim by remember { mutableStateOf(false) }
    var secilenler by remember { mutableStateOf(Yedek.Parca.entries.toSet()) }
    var yukleniyor by remember { mutableStateOf(false) }
    val sekil = RoundedCornerShape(28.dp)
    androidx.compose.ui.window.Dialog(onDismissRequest = { if (!yukleniyor) kapat() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(16.dp).widthIn(max = 520.dp).fillMaxWidth().clip(sekil).background(Renk.KartOpak)
            .border(1.dp, Renk.Cizgi, sekil).verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.geri_baslik), style = yazi(22.sp, 800, Renk.Metin))
            Box(Modifier.padding(top = 18.dp).size(76.dp).clip(RoundedCornerShape(22.dp)).background(Renk.Nane.copy(alpha = 0.14f))
                .border(1.dp, Renk.Nane.copy(alpha = 0.45f), RoundedCornerShape(22.dp)), contentAlignment = Alignment.Center) {
                Ikon("M3 7h6l2 2h10v10H3z", Renk.Nane, 34.dp, kalinlik = 2f)
            }
            Text(dosyaAdi, style = yazi(17.sp, 800, Renk.Metin), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            val o = ozet
            if (o == null) {
                Text(stringResource(R.string.geri_okunamadi), style = yazi(13.sp, 600, Renk.KirmiziAcik), modifier = Modifier.padding(top = 10.dp))
                return@Column
            }
            Text(listOf(o.cihaz, yedekTarihi(o.tarih), if (o.boyut > 0) android.text.format.Formatter.formatShortFileSize(ctx, o.boyut) else "")
                .filter { it.isNotBlank() }.joinToString(" · "), style = yazi(12.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 4.dp))
            Column(Modifier.padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Renk.Yuzey2).padding(14.dp)) {
                Text(stringResource(R.string.geri_icinde), style = yazi(13.sp, 800, Renk.Metin))
                Text(o.sayilar.keys.sortedBy { it.ordinal }.joinToString(" · ") { p ->
                    ctx.getString(p.ad()) + (o.sayilar[p]?.takeIf { it > 1 }?.let { " ($it)" } ?: "")
                }, style = yazi(12.5.sp, 500, Renk.Metin2), modifier = Modifier.padding(top = 4.dp))
            }
            AnimatedVisibility(secim) {
                Column(Modifier.padding(top = 10.dp)) {
                    o.sayilar.keys.sortedBy { it.ordinal }.forEach { p ->
                        Anahtar(stringResource(p.ad()), null, p in secilenler) { secilenler = if (it) secilenler + p else secilenler - p }
                    }
                }
            }
            Box(Modifier.padding(top = 20.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(if (yukleniyor) Renk.Yuzey2 else Renk.Nane)
                .basinca(0.97f, {
                    if (yukleniyor || kaynak == null) return@basinca
                    yukleniyor = true
                    kapsam.launch {
                        withContext(Dispatchers.IO) { runCatching { Yedek.geriYukle(ctx, kaynak, if (secim) secilenler else o.sayilar.keys) } }
                        Yedek.yenidenBaslat(ctx)
                    }
                }).padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(if (yukleniyor) R.string.geri_yukleniyor else if (secim) R.string.geri_baslik else R.string.geri_hepsi),
                    style = yazi(16.sp, 800, if (yukleniyor) Renk.Soluk else Renk.NaneKoyu))
            }
            if (!secim && !yukleniyor) Text(stringResource(R.string.geri_sec) + " ›", style = yazi(13.5.sp, 750, Renk.Nane),
                modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).basinca(0.96f, { secim = true }).padding(8.dp))
            Text(stringResource(R.string.geri_not), style = yazi(12.sp, 500, Renk.Soluk), textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp))
        }
    }
}
