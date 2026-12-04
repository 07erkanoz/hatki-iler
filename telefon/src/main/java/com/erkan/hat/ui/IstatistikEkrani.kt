package com.erkan.hat.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Hatlar
import com.erkan.hat.Istatistik
import com.erkan.hat.R
import com.erkan.hat.Telefon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Süre: "6 sa 12 dk" / "47 dk". */
@Composable
private fun uzunSure(sn: Int): String {
    val dk = sn / 60
    return if (dk >= 60) stringResource(R.string.ist_sa_dk, dk / 60, dk % 60) else stringResource(R.string.ist_dk, dk)
}

/**
 * İstatistik: hafta / bu ay / 3 ay özeti, hat başına bu dönemin dakikası (paket girilirse doluluk), en çok
 * konuşulanlar ve CSV. Aramalar başlığındaki düğmeden açılır. [ornek]: yalnız ekran testleri.
 */
@Composable
internal fun IstatistikEkrani(kapat: () -> Unit, ornek: List<Istatistik.Satir>? = null) {
    BackHandler(onBack = kapat)
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var donem by remember { mutableIntStateOf(1) } // 0 hafta, 1 bu ay, 2 üç ay
    var yenile by remember { mutableIntStateOf(0) }
    val ucAyOnce = remember { System.currentTimeMillis() - 92L * 24 * 3600 * 1000 }
    val hepsi by produceState(ornek ?: emptyList(), yenile) {
        if (ornek == null) value = withContext(Dispatchers.IO) { Istatistik.oku(ctx, ucAyOnce.coerceAtMost(
            Hatlar.liste.value.minOfOrNull { Istatistik.donemBasiMs(it.kimlik) } ?: ucAyOnce)) }
    }
    val baslangic = remember(donem) {
        val bugun = java.time.LocalDate.now()
        when (donem) {
            0 -> bugun.minusDays(6)
            1 -> bugun.withDayOfMonth(1)
            else -> bugun.minusMonths(3)
        }.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    val rehber by Telefon.rehber.collectAsState()
    val ozet = remember(hepsi, baslangic, rehber) { Istatistik.ozet(hepsi.filter { it.zaman >= baslangic }) { Telefon.kisiAdi(it) } }
    val hatlar by Hatlar.liste.collectAsState()
    val turAdlari = mapOf(com.erkan.hat.KayitTuru.GELEN to stringResource(R.string.gelen), com.erkan.hat.KayitTuru.GIDEN to stringResource(R.string.giden),
        com.erkan.hat.KayitTuru.CEVAPSIZ to stringResource(R.string.cevapsiz), com.erkan.hat.KayitTuru.REDDEDILEN to stringResource(R.string.reddedilen),
        com.erkan.hat.KayitTuru.ENGELLI to stringResource(R.string.engellendi))
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) kapsam.launch {
            val tamam = withContext(Dispatchers.IO) { runCatching { Istatistik.csvYaz(ctx, uri) { turAdlari[it].orEmpty() } }.isSuccess }
            android.widget.Toast.makeText(ctx, if (tamam) R.string.ist_csv_tamam else R.string.yedek_hata, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    // Saydam temada zemin uygulamanın tema arka planıdır (alttaki sayfalar gizlenir); dokunuşlar alta geçmesin.
    Box(Modifier.fillMaxSize().background(Renk.Sayfa)
        .clickable(interactionSource = null, indication = null, onClick = {})) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                Row(Modifier.padding(top = 10.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(Renk.Kart).basinca(0.9f, kapat, stringResource(R.string.geri)),
                        contentAlignment = Alignment.Center) { Ikon(Simge.GERI, Renk.Metin, 20.dp, kalinlik = 2.2f) }
                    Text(stringResource(R.string.ist_baslik), style = yazi(26.sp, 800, Renk.Metin), modifier = Modifier.padding(start = 12.dp))
                }
                // Dönem seçimi.
                val sekil = RoundedCornerShape(16.dp)
                Row(Modifier.fillMaxWidth().clip(sekil).background(Renk.Kart).border(1.dp, Renk.Cizgi, sekil).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(R.string.ist_hafta, R.string.ist_bu_ay, R.string.ist_uc_ay).forEachIndexed { i, ad ->
                        val on = i == donem
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (on) Renk.Nane.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent)
                            .basinca(0.96f, { donem = i }).padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(ad), style = yazi(13.5.sp, 800, if (on) Renk.Nane else Renk.Metin2))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SayiKutusu(uzunSure(ozet.toplamSure), stringResource(R.string.ist_toplam_konusma), Modifier.weight(1f))
                    SayiKutusu(ozet.arama.toString(), stringResource(R.string.ist_arama_cevapsiz, ozet.cevapsiz), Modifier.weight(1f))
                }
                if (hatlar.isNotEmpty()) {
                    Text(stringResource(R.string.ist_hat_dakikalari).uppercase(java.util.Locale.forLanguageTag("tr")), style = BolumBasligi,
                        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp, start = 4.dp))
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Renk.Kart).border(1.dp, Renk.Cizgi, RoundedCornerShape(20.dp))) {
                        hatlar.forEachIndexed { i, h ->
                            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi))
                            HatDakikasi(h, hepsi) { yenile++ }
                        }
                    }
                }
                if (ozet.enCok.isNotEmpty()) {
                    Text(stringResource(R.string.ist_en_cok).uppercase(java.util.Locale.forLanguageTag("tr")), style = BolumBasligi,
                        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp, start = 4.dp))
                    val enUzun = ozet.enCok.first().sure.coerceAtLeast(1)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Renk.Kart).border(1.dp, Renk.Cizgi, RoundedCornerShape(20.dp))) {
                        ozet.enCok.forEachIndexed { i, k ->
                            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi))
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Avatar(k.ad, 36.dp, numara = k.numara)
                                Column(Modifier.weight(1f)) {
                                    Text(k.ad, style = yazi(14.5.sp, 700), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Cubuk(k.sure.toFloat() / enUzun, Modifier.padding(top = 6.dp))
                                }
                                Text(uzunSure(k.sure), style = yazi(13.sp, 700, Renk.Metin2))
                            }
                        }
                    }
                }
                Box(Modifier.padding(top = 18.dp, bottom = 24.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Renk.Kart)
                    .border(1.dp, Renk.Cizgi, RoundedCornerShape(24.dp))
                    .basinca(0.97f, { csv.launch("Hat-aramalar-" + java.time.LocalDate.now() + ".csv") }).padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.ist_csv), style = yazi(15.sp, 800, Renk.Metin))
                }
            }
        }
    }
}

@Composable
private fun SayiKutusu(deger: String, etiket: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(Renk.Kart).border(1.dp, Renk.Cizgi, RoundedCornerShape(20.dp))
        .padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(deger, style = yazi(24.sp, 800, Renk.Metin), maxLines = 1)
        Text(etiket, style = yazi(12.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun Cubuk(oran: Float, modifier: Modifier = Modifier, renk: androidx.compose.ui.graphics.Color = Renk.Nane) {
    Box(modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(Renk.Yuzey2)) {
        Box(Modifier.fillMaxWidth(oran.coerceIn(0f, 1f)).height(7.dp).clip(RoundedCornerShape(4.dp)).background(renk))
    }
}

/** Bir hattın bu dönemdeki giden dakikası; dokununca paket ve dönem günü girilir. */
@Composable
private fun HatDakikasi(h: com.erkan.hat.SimHat, hepsi: List<Istatistik.Satir>, degisti: () -> Unit) {
    var acik by remember { mutableStateOf(false) }
    var paket by remember(h.kimlik) { mutableIntStateOf(Istatistik.paket(h.kimlik)) }
    var gun by remember(h.kimlik) { mutableIntStateOf(Istatistik.donemGunu(h.kimlik)) }
    val basi = remember(gun) { Istatistik.donemBasiMs(h.kimlik) }
    val dk = remember(hepsi, basi) { Istatistik.gidenDakika(hepsi, h.kimlik, basi) }
    Column(Modifier.fillMaxWidth().basinca(0.99f, { acik = !acik }).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HatRozeti(h.kimlik, Modifier.padding(end = 8.dp))
            Text(h.ad, style = yazi(14.5.sp, 700), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (paket > 0) stringResource(R.string.ist_dk_paket, dk, paket) else stringResource(R.string.ist_dk, dk),
                style = yazi(13.sp, 700, if (paket > 0 && dk * 100 >= paket * 80) Renk.Sari else Renk.Metin2))
        }
        if (paket > 0) Cubuk(dk.toFloat() / paket, Modifier.padding(top = 8.dp), if (dk * 100 >= paket * 80) Renk.Sari else Renk.Nane)
        else if (!acik) Text(stringResource(R.string.ist_paket_yok), style = yazi(11.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 3.dp))
        if (acik) Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Ayarlayici(stringResource(R.string.ist_paket), if (paket > 0) stringResource(R.string.ist_dk, paket) else "—",
                { paket = (paket - 50).coerceAtLeast(0); Istatistik.paketYaz(h.kimlik, paket); degisti() },
                { paket += 50; Istatistik.paketYaz(h.kimlik, paket); degisti() })
            Ayarlayici(stringResource(R.string.ist_donem_gunu), stringResource(R.string.ist_ayin_gunu, gun),
                { gun = (gun - 1).coerceAtLeast(1); Istatistik.donemGunuYaz(h.kimlik, gun); degisti() },
                { gun = (gun + 1).coerceAtMost(28); Istatistik.donemGunuYaz(h.kimlik, gun); degisti() })
        }
    }
}

@Composable
private fun Ayarlayici(ad: String, deger: String, azalt: () -> Unit, arttir: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(ad, style = yazi(13.sp, 600, Renk.Metin2), modifier = Modifier.weight(1f))
        Box(Modifier.size(34.dp).clip(CircleShape).background(Renk.Yuzey2).basinca(0.9f, azalt, "−"), contentAlignment = Alignment.Center) {
            Text("−", style = yazi(18.sp, 700))
        }
        Text(deger, style = yazi(14.sp, 800), modifier = Modifier.padding(horizontal = 12.dp))
        Box(Modifier.size(34.dp).clip(CircleShape).background(Renk.Yuzey2).basinca(0.9f, arttir, "+"), contentAlignment = Alignment.Center) {
            Text("+", style = yazi(18.sp, 700))
        }
    }
    Spacer(Modifier.height(0.dp))
}
