package com.erkan.hat.ui

import androidx.compose.runtime.collectAsState
import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.app.role.RoleManager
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.erkan.hat.Telefon
import androidx.compose.ui.graphics.toArgb
import com.erkan.hat.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Hat varsayılan telefon uygulaması mı (aramalar ancak öyleyse buraya gelir). */
fun varsayilanMi(c: Context): Boolean = c.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_DIALER)

/** Zorunlu izinlerden biri eksikse ya da varsayılan değilse true; Aramalar ekranındaki uyarı şeridi için. */
fun izinEksik(c: Context): Boolean = !varsayilanMi(c) || !izinVar(c, Manifest.permission.READ_CONTACTS) ||
    !izinVar(c, Manifest.permission.READ_CALL_LOG) || !izinVar(c, Manifest.permission.CALL_PHONE) ||
    !izinVar(c, Manifest.permission.POST_NOTIFICATIONS) || !tamEkranIzni(c)

private fun pilSerbest(c: Context) =
    c.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)

private fun izinVar(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
private fun tamEkranIzni(c: Context) =
    Build.VERSION.SDK_INT < 34 || c.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

/** Ayarlar: varsayılan uygulama, izinler, tema ve arama ekranlarının görünümü. [onizle] 1 gelen, 2 görüşme önizlemesi açar. */
@Composable
fun AyarlarEkrani(surum: String, onizle: (Int) -> Unit) {
    val ctx = LocalContext.current
    var yenile by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { yenile++; onPauseOrDispose { } }
    val izinIste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yenile++; Telefon.yenile() }
    val smsIste = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { yenile++; com.erkan.hat.Mesajlar.yenile() }
    val rolIste = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { yenile++; Telefon.yenile() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = AltBosluk)
    ) {
        Text(stringResource(R.string.ayarlar_baslik), style = yazi(34.sp, 800, Renk.Metin, (-1).sp), modifier = Modifier.yuksel())

        @Suppress("UNUSED_EXPRESSION") yenile
        val varsayilan = varsayilanMi(ctx)
        Baslik(stringResource(R.string.telefon_uygulamasi))
        Kart(Modifier.yuksel(60)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (varsayilan) CanliNokta() else CanliNokta(Renk.Sari)
                    Text(stringResource(if (varsayilan) R.string.varsayilan_evet else R.string.varsayilan_hayir), style = yazi(15.sp, 700))
                }
                Text(stringResource(R.string.varsayilan_aciklama), style = yazi(13.sp, 500, Renk.Soluk).copy(lineHeight = 19.sp),
                    modifier = Modifier.padding(top = 8.dp))
                if (!varsayilan) {
                    Spacer(Modifier.height(14.dp))
                    Dugme(stringResource(R.string.varsayilan_yap)) {
                        rolIste.launch(ctx.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_DIALER))
                    }
                }
            }
        }

        Baslik(stringResource(R.string.izinler))
        Kart(Modifier.yuksel(100)) {
            Column {
                IzinSatiri(stringResource(R.string.izin_rehber), stringResource(R.string.izin_rehber_neden),
                    izinVar(ctx, Manifest.permission.READ_CONTACTS)) { izinIste.launch(Manifest.permission.READ_CONTACTS) }
                Ayrac()
                IzinSatiri(stringResource(R.string.izin_gecmis), stringResource(R.string.izin_gecmis_neden),
                    izinVar(ctx, Manifest.permission.READ_CALL_LOG)) { izinIste.launch(Manifest.permission.READ_CALL_LOG) }
                Ayrac()
                IzinSatiri(stringResource(R.string.izin_telefon), stringResource(R.string.izin_telefon_neden),
                    izinVar(ctx, Manifest.permission.CALL_PHONE)) { izinIste.launch(Manifest.permission.CALL_PHONE) }
                Ayrac()
                IzinSatiri(stringResource(R.string.izin_sms), stringResource(R.string.izin_sms_neden),
                    izinVar(ctx, Manifest.permission.READ_SMS) && izinVar(ctx, Manifest.permission.SEND_SMS)) {
                    smsIste.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS))
                }
                Ayrac()
                IzinSatiri(stringResource(R.string.izin_bildirim), stringResource(R.string.izin_bildirim_neden),
                    izinVar(ctx, Manifest.permission.POST_NOTIFICATIONS)) { izinIste.launch(Manifest.permission.POST_NOTIFICATIONS) }
                Ayrac()
                IzinSatiri(stringResource(R.string.izin_tam_ekran), stringResource(R.string.izin_tam_ekran_neden), tamEkranIzni(ctx)) {
                    ac(ctx, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + ctx.packageName)))
                }
                Ayrac()
                // Pil kısıtlaması: sistem Hat'ı uykuya almasın, arama ve bildirimler gecikmesin.
                IzinSatiri(stringResource(R.string.izin_arka_plan), stringResource(R.string.izin_arka_plan_neden), pilSerbest(ctx)) {
                    ac(ctx, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)))
                }
            }
        }

        Baslik(stringResource(R.string.tema))
        Kart(Modifier.yuksel(140)) {
            Column(Modifier.padding(vertical = 16.dp)) {
                listOf(0..2, 3..5).forEach { satir ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        satir.forEach { i -> TemaKutusu(i, Gorunum.tema == i) { Gorunum.tema = i } }
                    }
                }
            }
        }

        Baslik(stringResource(R.string.vurgu_rengi))
        Kart(Modifier.yuksel(160)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                VurguRenkleri.indices.chunked(5).forEach { satir ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        satir.forEach { i -> VurguKutusu(i, Gorunum.vurgu == i) { Gorunum.vurgu = i } }
                    }
                }
                Text(stringResource(R.string.vurgu_aciklama), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
            }
        }

        ListeAyarlari()

        Baslik(stringResource(R.string.gelen_arama))
        Kart(Modifier.yuksel(180)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Secim(stringResource(R.string.secim_gosterim), listOf(R.string.gosterim_tam, R.string.gosterim_bildirim),
                    if (Gorunum.tamEkran) 0 else 1) { Gorunum.tamEkran = it == 0 }
                Secim(stringResource(R.string.secim_arka_plan), listOf(R.string.arka_halka, R.string.arka_sade, R.string.arka_foto),
                    Gorunum.gelenArka.ordinal) { Gorunum.gelenArka = GelenArka.entries[it] }
                Secim(stringResource(R.string.secim_cevaplama), listOf(R.string.cevap_kaydirici, R.string.cevap_dugme),
                    if (Gorunum.kaydirici) 0 else 1) { Gorunum.kaydirici = it == 0 }
                Secim(stringResource(R.string.secim_akan_yazi), listOf(R.string.acik, R.string.kapali),
                    if (Gorunum.akanYazi) 0 else 1) { Gorunum.akanYazi = it == 0 }
                Dugme(stringResource(R.string.onizle), ikincil = true) { onizle(1) }
            }
        }

        Baslik(stringResource(R.string.gorusme))
        Kart(Modifier.yuksel(220)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Secim(stringResource(R.string.secim_oto_hoparlor), listOf(R.string.acik, R.string.kapali),
                    if (Gorunum.otoHoparlor) 0 else 1) { Gorunum.otoHoparlor = it == 0 }
                Text(stringResource(R.string.oto_hoparlor_aciklama), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
                Secim(stringResource(R.string.secim_baglaninca_titres), listOf(R.string.acik, R.string.kapali),
                    if (Gorunum.baglanincaTitres) 0 else 1) { Gorunum.baglanincaTitres = it == 0 }
                Secim(stringResource(R.string.secim_isima), listOf(R.string.isima_kisi, R.string.isima_tema, R.string.kapali),
                    Gorunum.isima.ordinal) { Gorunum.isima = Isima.entries[it] }
                Secim(stringResource(R.string.secim_dugme), listOf(R.string.dugme_yuvarlak, R.string.dugme_kare),
                    if (Gorunum.yuvarlak) 0 else 1) { Gorunum.yuvarlak = it == 0 }
                Secim(stringResource(R.string.secim_avatar), listOf(R.string.avatar_buyuk, R.string.avatar_kucuk),
                    if (Gorunum.buyukAvatar) 0 else 1) { Gorunum.buyukAvatar = it == 0 }
                Dugme(stringResource(R.string.onizle), ikincil = true) { onizle(2) }
            }
        }

        Baslik(stringResource(R.string.engellenenler))
        Kart(Modifier.yuksel(240)) {
            val engelli by com.erkan.hat.Telefon.engelli.collectAsState()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                if (engelli.isEmpty()) Text(stringResource(R.string.engelli_yok), style = yazi(14.sp, 600, Renk.Soluk),
                    modifier = Modifier.padding(vertical = 10.dp))
                engelli.forEachIndexed { i, n ->
                    if (i > 0) Ayrac()
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(com.erkan.hat.Telefon.kisiAdi(n) ?: numaraBicimi(n), style = yazi(15.sp, 700))
                            Text(numaraBicimi(n), style = yazi(12.sp, 600, Renk.Soluk))
                        }
                        Text(stringResource(R.string.engeli_kaldir), style = yazi(13.sp, 800, Renk.Nane),
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).basinca(0.94f, { com.erkan.hat.Telefon.engelDegistir(n) })
                                .padding(horizontal = 10.dp, vertical = 8.dp))
                    }
                }
            }
        }

        Text(stringResource(R.string.surum, surum), style = yazi(12.sp, 600, Renk.Soluk2), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp))
    }
}

@Composable
private fun ListeAyarlari() {
    var tur by rememberSaveable { mutableStateOf(ListeTuru.REHBER) }
    val gorunum = Gorunum.liste(tur)
    Baslik(stringResource(R.string.liste_duzeni))
    Kart {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Secim(stringResource(R.string.liste_sec), ListeTuru.entries.map { it.baslik }, tur.ordinal) {
                tur = ListeTuru.entries[it]
            }
            Secim(stringResource(R.string.liste_font), ListeFontu.entries.map { it.baslik }, gorunum.font.ordinal) {
                Gorunum.listeGuncelle(tur, gorunum.copy(font = ListeFontu.entries[it]))
            }
            Secim(stringResource(R.string.liste_boyut), ListeBoyutu.entries.map { it.baslik }, gorunum.boyut.ordinal) {
                Gorunum.listeGuncelle(tur, gorunum.copy(boyut = ListeBoyutu.entries[it]))
            }
            Secim(stringResource(R.string.liste_yogunluk), ListeYogunlugu.entries.map { it.baslik }, gorunum.yogunluk.ordinal) {
                Gorunum.listeGuncelle(tur, gorunum.copy(yogunluk = ListeYogunlugu.entries[it]))
            }
            Column(Modifier.fillMaxWidth().clip(Yuvarlak16).background(Renk.Yuzey2)
                .padding(horizontal = 14.dp, vertical = gorunum.dikeyBosluk)) {
                Text(stringResource(R.string.liste_ornek_ad), style = gorunum.adStili())
                Text(if (tur == ListeTuru.REHBER) numaraBicimi("05550000000") else stringResource(R.string.cevapsiz),
                    style = gorunum.ayrintiStili())
            }
        }
    }
}

/** Temanın küçük önizlemesi: zemin, yüzey şeridi ve vurgu noktası; altında adı. */
@Composable
private fun TemaKutusu(i: Int, secili: Boolean, sec: () -> Unit) {
    val t = Temalar[i]
    val ad = stringResource(t.ad)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.basinca(0.94f, sec, ad)) {
        Box(
            Modifier.size(72.dp, 92.dp).clip(Yuvarlak16).background(t.zemin)
                .border(if (secili) 2.dp else 1.dp, if (secili) t.vurgu else Renk.Cizgi, Yuvarlak16)
        ) {
            Box(Modifier.padding(top = 14.dp).size(24.dp).align(Alignment.TopCenter).clip(CircleShape).background(t.vurgu))
            Box(Modifier.padding(top = 46.dp, start = 10.dp, end = 10.dp).fillMaxWidth().height(8.dp)
                .clip(RoundedCornerShape(4.dp)).background(t.metin.copy(alpha = 0.8f)))
            Box(Modifier.padding(top = 60.dp, start = 10.dp, end = 22.dp).fillMaxWidth().height(6.dp)
                .clip(RoundedCornerShape(3.dp)).background(t.soluk.copy(alpha = 0.6f)))
            Box(Modifier.align(Alignment.BottomCenter).padding(10.dp).fillMaxWidth().height(10.dp)
                .clip(RoundedCornerShape(5.dp)).background(t.yuzey2))
            if (secili) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp).clip(CircleShape).background(t.vurgu),
                contentAlignment = Alignment.Center) { Ikon(Simge.TAMAM, t.vurguKoyu, 12.dp, kalinlik = 3f) }
        }
        Text(ad, style = yazi(12.sp, 700, if (secili) Renk.Metin else Renk.Soluk))
    }
}

/** Vurgu rengi dairesi; ilki temanın kendi rengi (yarısı tema vurgusu, yarısı zemin). */
@Composable
private fun VurguKutusu(i: Int, secili: Boolean, sec: () -> Unit) {
    val renk = if (i == 0) Gorunum.renk.vurgu else VurguRenkleri[i]
    val ad = if (i == 0) stringResource(R.string.vurgu_tema) else "#" + Integer.toHexString(renk.toArgb()).takeLast(6)
    Box(
        Modifier.size(46.dp).clip(CircleShape).border(2.dp, if (secili) Renk.Metin else Color.Transparent, CircleShape)
            .padding(5.dp).clip(CircleShape).background(renk).basinca(0.9f, sec, ad),
        contentAlignment = Alignment.Center
    ) {
        if (i == 0) Text("T", style = yazi(14.sp, 900, Gorunum.renk.vurguKoyu))
        else if (secili) Ikon(Simge.TAMAM, androidx.compose.ui.graphics.lerp(renk, Color.Black, 0.85f), 18.dp, kalinlik = 3f)
    }
}

/** Başlık ve yan yana seçenekler (tek seçim). */
@Composable
private fun Secim(baslik: String, secenekler: List<Int>, secili: Int, sec: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(baslik, style = yazi(13.sp, 700, Renk.Soluk))
        Row(
            Modifier.fillMaxWidth().selectableGroup().clip(RoundedCornerShape(14.dp)).background(Renk.Yuzey)
                .border(1.dp, Renk.Cizgi2, RoundedCornerShape(14.dp)).padding(3.dp)
        ) {
            secenekler.forEachIndexed { i, r ->
                val on = i == secili
                val ad = stringResource(r)
                val zemin by animateColorAsState(if (on) Renk.Nane else Color.Transparent, label = "sz")
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(11.dp)).background(zemin)
                        .selectable(selected = on, role = Role.RadioButton, onClick = { sec(i) })
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) { Text(ad, style = yazi(13.sp, 800, if (on) Renk.NaneKoyu else Renk.Metin2), textAlign = TextAlign.Center) }
            }
        }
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

@Composable
private fun IzinSatiri(ad: String, neden: String, verildi: Boolean?, iste: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(ad, style = yazi(15.sp, 700))
            Text(neden, style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
        }
        if (verildi == true) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(17.dp)).background(Renk.Nane.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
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
