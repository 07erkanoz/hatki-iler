package com.erkan.hat.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.erkan.hat.Baglanti
import com.erkan.hat.Kopru
import com.erkan.hat.R
import com.erkan.hat.Tercih
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zorunlu izinlerden biri eksikse true; Aramalar ekranındaki uyarı şeridi için. */
fun izinEksik(c: Context): Boolean = !bildirimIzni(c) || !mikrofonIzni(c) || !tamEkranIzni(c) || !pilMuaf(c)

private fun bildirimIzni(c: Context) =
    c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
private fun mikrofonIzni(c: Context) =
    c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
private fun tamEkranIzni(c: Context) =
    Build.VERSION.SDK_INT < 34 || c.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
private fun pilMuaf(c: Context) = c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)

private enum class Adim { BOSTA, ARANIYOR, KOD, GONDERILIYOR, TAMAM }

@Composable
fun AyarlarEkrani(baglanti: Baglanti, surum: String) {
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var yenile by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { yenile++; onPauseOrDispose { } }

    val izinIste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yenile++ }

    var adim by remember { mutableStateOf(Adim.BOSTA) }
    var kod by remember { mutableStateOf("") }
    var hata by remember { mutableStateOf<String?>(null) }
    val eslesmis = Tercih.anahtar.isNotEmpty() && baglanti != Baglanti.ANAHTAR_YANLIS

    fun baslat() {
        hata = null; kod = ""; adim = Adim.ARANIYOR
        kapsam.launch {
            when (val s = withContext(Dispatchers.IO) { Kopru.eslesmeBaslat() }) {
                is Kopru.EslesmeSonucu.KodBekleniyor -> adim = Adim.KOD
                is Kopru.EslesmeSonucu.Hata -> {
                    adim = Adim.BOSTA
                    hata = if (s.neden == "bulunamadı") ctx.getString(R.string.eslesme_bulunamadi)
                    else ctx.getString(R.string.eslesme_hata, s.neden)
                }
                else -> adim = Adim.BOSTA
            }
        }
    }

    fun gonder() {
        if (kod.length != 6) return
        adim = Adim.GONDERILIYOR
        kapsam.launch {
            when (val s = withContext(Dispatchers.IO) { Kopru.kodGonder(kod) }) {
                is Kopru.EslesmeSonucu.Tamam -> { adim = Adim.TAMAM; hata = null }
                is Kopru.EslesmeSonucu.Hata -> {
                    adim = Adim.BOSTA
                    hata = if (s.neden == "kod") ctx.getString(R.string.eslesme_kod_yanlis) else ctx.getString(R.string.eslesme_hata, s.neden)
                }
                else -> adim = Adim.BOSTA
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = AltBosluk)
    ) {
        Text(stringResource(R.string.ayarlar_baslik), style = yazi(34.sp, 800, Renk.Metin, (-1).sp), modifier = Modifier.yuksel())

        Baslik(stringResource(R.string.eslesme))
        Kart(Modifier.yuksel(60)) {
            Column(Modifier.padding(18.dp)) {
                if (eslesmis && adim != Adim.KOD && adim != Adim.GONDERILIYOR) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (baglanti == Baglanti.BAGLI) CanliNokta() else CanliNokta(Renk.Sari)
                        Text(stringResource(R.string.eslesildi, Tercih.adres.ifEmpty { "—" }), style = yazi(15.sp, 700))
                    }
                    Text(stringResource(when (baglanti) {
                        Baglanti.BAGLI -> R.string.durum_bagli
                        Baglanti.BAGLANIYOR -> R.string.durum_baglaniyor
                        else -> R.string.durum_kapali
                    }), style = yazi(13.sp, 600, Renk.Soluk), modifier = Modifier.padding(top = 6.dp))
                    if (adim == Adim.TAMAM) Text(stringResource(R.string.eslesme_tamam), style = yazi(13.sp, 700, Renk.Nane),
                        modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(14.dp))
                    Dugme(stringResource(R.string.yeniden_eslestir), ikincil = true) { baslat() }
                } else {
                    if (baglanti == Baglanti.ANAHTAR_YANLIS) Text(stringResource(R.string.anahtar_yanlis), style = yazi(14.sp, 700, Renk.KirmiziAcik),
                        modifier = Modifier.padding(bottom = 8.dp))
                    Text(stringResource(R.string.eslesme_aciklama), style = yazi(14.sp, 500, Renk.Soluk).copy(lineHeight = 21.sp))
                    Spacer(Modifier.height(14.dp))
                    AnimatedContent(adim, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "adim") { a ->
                        when (a) {
                            Adim.BOSTA, Adim.TAMAM -> Dugme(stringResource(R.string.eslesme_baslat)) { baslat() }
                            Adim.ARANIYOR -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CanliNokta(Renk.Sari); Text(stringResource(R.string.eslesme_araniyor), style = yazi(14.sp, 700, Renk.Metin2))
                            }
                            Adim.KOD, Adim.GONDERILIYOR -> Column {
                                Text(stringResource(R.string.eslesme_kod), style = yazi(13.sp, 700, Renk.Soluk))
                                Spacer(Modifier.height(10.dp))
                                KodAlani(kod) { kod = it.filter(Char::isDigit).take(6); if (kod.length == 6) gonder() }
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.weight(1f)) { Dugme(stringResource(R.string.vazgec), ikincil = true) { Kopru.eslesmeBitir(); adim = Adim.BOSTA } }
                                    Box(Modifier.weight(1f)) { Dugme(stringResource(R.string.eslesme_gonder), etkin = kod.length == 6 && a == Adim.KOD) { gonder() } }
                                }
                            }
                        }
                    }
                }
                hata?.let { Text(it, style = yazi(13.sp, 700, Renk.KirmiziAcik), modifier = Modifier.padding(top = 12.dp)) }
            }
        }

        Baslik(stringResource(R.string.izinler))
        @Suppress("UNUSED_EXPRESSION") yenile
        Kart(Modifier.yuksel(120)) {
            Column {
                IzinSatiri(stringResource(R.string.izin_bildirim), stringResource(R.string.izin_bildirim_neden), bildirimIzni(ctx)) {
                    izinIste.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                Ayrac()
                IzinSatiri(stringResource(R.string.izin_mikrofon), stringResource(R.string.izin_mikrofon_neden), mikrofonIzni(ctx)) {
                    izinIste.launch(Manifest.permission.RECORD_AUDIO)
                }
                Ayrac()
                IzinSatiri(stringResource(R.string.izin_tam_ekran), stringResource(R.string.izin_tam_ekran_neden), tamEkranIzni(ctx)) {
                    ac(ctx, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + ctx.packageName)))
                }
                Ayrac()
                IzinSatiri(stringResource(R.string.izin_pil), stringResource(R.string.izin_pil_neden), pilMuaf(ctx)) {
                    @Suppress("BatteryLife")
                    ac(ctx, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)))
                }
                Ayrac()
                IzinSatiri(stringResource(R.string.izin_otomatik), stringResource(R.string.izin_otomatik_neden), null) {
                    ac(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
                }
            }
        }

        Baslik(stringResource(R.string.pil_baslik))
        Kart(Modifier.yuksel(180)) {
            Text(stringResource(R.string.pil_aciklama), style = yazi(14.sp, 500, Renk.Soluk).copy(lineHeight = 21.sp),
                modifier = Modifier.padding(18.dp))
        }

        Text(stringResource(R.string.surum, surum), style = yazi(12.sp, 600, Renk.Soluk2), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp))
    }
}

private fun ac(c: Context, i: Intent) {
    runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
        c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun Baslik(t: String) = Text(t.uppercase(), style = BolumBasligi, modifier = Modifier.padding(top = 26.dp, bottom = 8.dp, start = 4.dp))

@Composable
private fun Kart(modifier: Modifier = Modifier, icerik: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak22)) { icerik() }
}

@Composable
private fun Ayrac() = Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi3))

@Composable
private fun Dugme(ad: String, ikincil: Boolean = false, etkin: Boolean = true, tikla: () -> Unit) {
    val zemin = when { !etkin -> Renk.Yuzey2; ikincil -> Renk.Yuzey2; else -> Renk.Nane }
    val yaziRengi = when { !etkin -> Renk.Soluk2; ikincil -> Renk.Metin; else -> Renk.NaneKoyu }
    Box(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(zemin)
            .then(if (ikincil || !etkin) Modifier.border(1.dp, Renk.Cizgi, RoundedCornerShape(25.dp)) else Modifier)
            .basinca(0.96f, { if (etkin) tikla() }, ad),
        contentAlignment = Alignment.Center
    ) { Text(ad, style = yazi(15.sp, 800, yaziRengi)) }
}

/** Altı kutulu kod alanı; tek bir gizli metin alanı yazar, kutular onu gösterir. */
@Composable
private fun KodAlani(kod: String, degis: (String) -> Unit) {
    BasicTextField(
        kod, degis, singleLine = true, cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        textStyle = yazi(1.sp, 400, Color.Transparent),
        decorationBox = { ic ->
            Box {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(6) { i ->
                        val dolu = i < kod.length
                        val sira = i == kod.length
                        Box(
                            Modifier.weight(1f).height(56.dp).clip(Yuvarlak16).background(Renk.Yuzey2)
                                .border(if (sira) 2.dp else 1.dp, if (sira) Renk.Nane else Renk.Cizgi, Yuvarlak16),
                            contentAlignment = Alignment.Center
                        ) { if (dolu) Text(kod[i].toString(), style = yazi(24.sp, 800)) }
                    }
                }
                Box(Modifier.size(1.dp)) { ic() }
            }
        }
    )
}

@Composable
private fun IzinSatiri(ad: String, neden: String, verildi: Boolean?, iste: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(ad, style = yazi(15.sp, 700))
            Text(neden, style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
        }
        if (verildi == true) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(17.dp)).background(Color(0xFF0F2A22)), contentAlignment = Alignment.Center) {
                Ikon(Simge.TAMAM, Renk.Nane, 18.dp, kalinlik = 2.6f)
            }
        } else {
            Box(
                Modifier.height(34.dp).clip(RoundedCornerShape(17.dp))
                    .background(if (verildi == false) Renk.Nane else Renk.Yuzey2)
                    .then(if (verildi == null) Modifier.border(1.dp, Renk.Cizgi, RoundedCornerShape(17.dp)) else Modifier)
                    .basinca(0.94f, iste, ad).padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(if (verildi == null) R.string.ayari_ac else R.string.izin_ver),
                    style = yazi(13.sp, 800, if (verildi == false) Renk.NaneKoyu else Renk.Metin))
            }
        }
    }
}
