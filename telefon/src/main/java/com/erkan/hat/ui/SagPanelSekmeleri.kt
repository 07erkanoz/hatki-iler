package com.erkan.hat.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.KisiAyrintilari
import com.erkan.hat.KisiAyrintisi
import com.erkan.hat.Kisiler
import com.erkan.hat.PanelMesaji
import com.erkan.hat.R
import com.erkan.hat.SmsGecmisi
import com.erkan.hat.Telefon
import com.erkan.hat.WhatsappMesajlari
import com.erkan.hat.numaraAnahtari
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Ekran görüntüsü testleri için sabit veri: rehber, SMS ve bildirim erişimi olmadan sekmeleri çizer. */
internal data class SagPanelOrnegi(
    val sekme: Int,
    val kisi: KisiAyrintisi? = null,
    val mesajlar: List<PanelMesaji> = emptyList(),
    val smsIzni: Boolean = true,
    val waIzni: Boolean = true,
    val whatsapp: Boolean = true,
)

/**
 * Geniş görüşme ekranının sağ paneli: Geçmiş (bugünkü panel, her görüşmede seçili gelir) · Kişi · Mesajlar.
 * Renkler temanın kendi değerleri: kartlar saydam / bulanık / Mica arka planda camlaşır, vurgu temanın rengi.
 */
@Composable
internal fun SagPanelSekmeleri(
    ad: String, numara: String, modifier: Modifier,
    ornek: SagPanelOrnegi? = null,
    gecmis: @Composable (Modifier) -> Unit,
) {
    if (numara.isBlank() || numaraAnahtari(numara).length < 4) { gecmis(modifier); return }
    var sekme by rememberSaveable(numara) { mutableIntStateOf(ornek?.sekme ?: 0) }
    Column(modifier) {
        SekmeCubugu(sekme) { sekme = it }
        AnimatedContent(sekme, Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp), label = "sekme",
            transitionSpec = { fadeIn(tween(220, 40)) togetherWith fadeOut(tween(120)) }) { s ->
            when (s) {
                1 -> KisiSekmesi(numara, Modifier.fillMaxSize(), ornek)
                2 -> MesajlarSekmesi(ad, numara, Modifier.fillMaxSize(), ornek)
                else -> gecmis(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun SekmeCubugu(secili: Int, sec: (Int) -> Unit) {
    val sekil = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().clip(sekil).background(Renk.Kart).border(1.dp, Renk.Cizgi, sekil).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(R.string.sekme_gecmis, R.string.sekme_kisi, R.string.sekme_mesajlar).forEachIndexed { i, ad ->
            val on = i == secili
            val ic = RoundedCornerShape(14.dp)
            Box(Modifier.weight(1f).height(38.dp).clip(ic)
                .background(if (on) Renk.Nane.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent)
                .then(if (on) Modifier.border(1.dp, Renk.Nane.copy(alpha = 0.45f), ic) else Modifier)
                .basinca(0.96f, { sec(i) }), contentAlignment = Alignment.Center) {
                Text(stringResource(ad), style = yazi(14.sp, 800, if (on) Renk.Nane else Renk.Metin2), maxLines = 1)
            }
        }
    }
}

/** Ekran geri gelince (izin ayarından dönüş) yeniden okumak için artan sayaç. */
@Composable
private fun donusSayaci(): Int {
    var n by remember { mutableIntStateOf(0) }
    val sahip = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(sahip) {
        val g = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) n++ }
        sahip.lifecycle.addObserver(g)
        onDispose { sahip.lifecycle.removeObserver(g) }
    }
    return n
}

@Composable
private fun KisiSekmesi(numara: String, modifier: Modifier, ornek: SagPanelOrnegi?) {
    val ctx = LocalContext.current
    val etiketler = kisiEtiketleri()
    val donus = donusSayaci()
    val kisi by produceState(ornek?.kisi, numara, donus) {
        if (ornek == null) value = withContext(Dispatchers.IO) {
            runCatching { KisiAyrintilari.oku(ctx, numara, etiketler) }.getOrNull()
        }
    }
    val k = kisi
    if (k == null || k.satirlar.isEmpty()) {
        Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.kisi_rehberde_yok), style = yazi(14.sp, 500, Renk.Soluk), textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            PanelDugmesi(stringResource(R.string.kisi_ekle)) { Kisiler.yeni(ctx, numara) }
        }
        return
    }
    val pano = LocalClipboardManager.current
    val kopyalandi = stringResource(R.string.kopyalandi_genel)
    val sekil = RoundedCornerShape(22.dp)
    Column(modifier.verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().clip(sekil).background(Renk.Kart).border(1.dp, Renk.Cizgi, sekil)) {
            k.satirlar.forEachIndexed { i, (etiket, deger) ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi))
                val dogum = etiket == etiketler("dogum", 0, null)
                val gosterim = if (dogum) dogumGunuYazisi(deger) else deger
                Row(Modifier.fillMaxWidth().basinca(0.98f, {
                        pano.setText(AnnotatedString(deger))
                        Toast.makeText(ctx, kopyalandi, Toast.LENGTH_SHORT).show()
                    }).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(etiket, style = yazi(13.sp, 600, Renk.Soluk), maxLines = 1, modifier = Modifier.padding(top = 1.dp))
                    Text(gosterim, style = yazi(15.sp, 600, Renk.Metin), textAlign = TextAlign.End,
                        maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** "1990-03-14" → "14 Mart 1990", yılsız "--03-14" → "14 Mart". Okunamazsa olduğu gibi. */
internal fun dogumGunuYazisi(tarih: String, yerel: java.util.Locale = java.util.Locale.getDefault()): String {
    val p = tarih.trim().removePrefix("--").split('-')
    if (p.size < 2) return tarih
    val ay = p[p.size - 2].toIntOrNull() ?: return tarih
    val gun = p[p.size - 1].take(2).toIntOrNull() ?: return tarih
    val yil = if (p.size >= 3) p[0].toIntOrNull()?.takeIf { it in 1800..2200 } else null
    val md = runCatching { java.time.MonthDay.of(ay, gun) }.getOrNull() ?: return tarih
    val ayAdi = java.time.Month.of(md.monthValue).getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, yerel)
    return listOfNotNull("${md.dayOfMonth} $ayAdi", yil?.toString()).joinToString(" ")
}

@Composable
private fun kisiEtiketleri(): (String, Int, String?) -> String {
    val cep = stringResource(R.string.ky_cep); val ev = stringResource(R.string.ky_ev); val is_ = stringResource(R.string.ky_is)
    val tel = stringResource(R.string.ky_telefon); val eposta = stringResource(R.string.ky_eposta)
    val sirket = stringResource(R.string.ky_sirket); val adres = stringResource(R.string.ky_adres)
    val dogum = stringResource(R.string.ky_dogum); val not = stringResource(R.string.ky_not)
    return remember(cep) {
        { tur, alt, ozel ->
            when (tur) {
                "telefon" -> when (alt) { 0 -> ozel?.takeIf { it.isNotBlank() } ?: tel; 1 -> ev; 2 -> cep; 3 -> is_; else -> tel }
                "eposta" -> eposta
                "sirket" -> sirket
                "adres" -> adres
                "dogum" -> dogum
                else -> not
            }
        }
    }
}

@Composable
private fun MesajlarSekmesi(ad: String, numara: String, modifier: Modifier, ornek: SagPanelOrnegi?) {
    val ctx = LocalContext.current
    val donus = donusSayaci()
    val waSurum by WhatsappMesajlari.surum.collectAsState()
    val smsIzni = ornek?.smsIzni ?: remember(donus) { SmsGecmisi.izinVar(ctx) }
    val waIzni = ornek?.waIzni ?: remember(donus) { WhatsappMesajlari.erisimVar(ctx) }
    val whatsapp = ornek?.whatsapp ?: remember { Kisiler.whatsappVar(ctx) }
    val mesajlar by produceState(ornek?.mesajlar ?: emptyList(), numara, donus, waSurum, smsIzni, waIzni) {
        if (ornek != null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val rehberAdi = Telefon.kisiBul(numara)?.ad
                val sms = if (smsIzni) SmsGecmisi.oku(ctx, numara) else emptyList()
                val wa = if (waIzni) WhatsappMesajlari.kisininki(ctx, numara, rehberAdi)
                    .map { PanelMesaji(true, it.metin, it.zaman, grup = it.grup) } else emptyList()
                (sms + wa).sortedByDescending { it.zaman }.take(40)
            }.getOrDefault(emptyList())
        }
    }
    val aktivite = remember(ctx) { aktiviteBul(ctx) }
    val smsIste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { verildi ->
        // Android artık sormuyorsa (iki kez reddedildi ya da "kısıtlı ayar") uygulama bilgisi açılır.
        if (!verildi && aktivite != null && !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(
                aktivite, android.Manifest.permission.READ_SMS)) uygulamaBilgisi(ctx)
    }
    val smsDugmesi: @Composable () -> Unit = {
        PanelDugmesi(stringResource(R.string.mesaj_sms_izin), tamEn = true) { smsIste.launch(android.Manifest.permission.READ_SMS) }
    }
    val waDugmesi: @Composable () -> Unit = {
        PanelDugmesi(stringResource(R.string.mesaj_wa_izin), tamEn = true) { WhatsappMesajlari.erisimIste(ctx) }
    }
    val waAc: (@Composable () -> Unit)? = if (whatsapp) ({
        PanelDugmesi(stringResource(R.string.whatsapp_ac), tamEn = true) { Kisiler.whatsappMesaj(ctx, numara) }
    }) else null

    if (!smsIzni && !waIzni) {
        Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.mesaj_bos_baslik), style = yazi(16.sp, 700, Renk.Metin), textAlign = TextAlign.Center)
            Text(stringResource(R.string.mesaj_bos_aciklama), style = yazi(13.sp, 500, Renk.Soluk), textAlign = TextAlign.Center)
            Spacer(Modifier.height(2.dp))
            waAc?.invoke()
            smsDugmesi()
            waDugmesi()
            Text(stringResource(R.string.mesaj_kisitli), style = yazi(11.sp, 500, Renk.Soluk), textAlign = TextAlign.Center)
        }
        return
    }
    if (mesajlar.isEmpty()) {
        val ilkAd = ad.trim().substringBefore(' ').ifBlank { ad }
        Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.panel_mesaj_yok, ilkAd), style = yazi(16.sp, 700, Renk.Metin), textAlign = TextAlign.Center)
            val neden = listOfNotNull(
                if (smsIzni) stringResource(R.string.mesaj_yok_sms) else null,
                if (waIzni) stringResource(R.string.mesaj_yok_wa) else null).joinToString(" ")
            Text(neden, style = yazi(13.sp, 500, Renk.Soluk), textAlign = TextAlign.Center)
            Spacer(Modifier.height(2.dp))
            waAc?.invoke()
            if (!smsIzni) smsDugmesi()
            if (!waIzni) waDugmesi()
        }
        return
    }
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        mesajlar.forEach { m -> MesajBalonu(m) { if (m.whatsapp) Kisiler.whatsappMesaj(ctx, numara) } }
        Spacer(Modifier.height(2.dp))
        waAc?.invoke()
        if (!smsIzni) smsDugmesi()
        if (!waIzni) waDugmesi()
    }
}

@Composable
private fun MesajBalonu(m: PanelMesaji, tikla: () -> Unit) {
    val sekil = if (m.ben) RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.ben) Arrangement.End else Arrangement.Start) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(0.86f).clip(sekil)
            .background(if (m.ben) Renk.Nane.copy(alpha = 0.14f) else Renk.Kart)
            .border(1.dp, if (m.ben) Renk.Nane.copy(alpha = 0.3f) else Renk.Cizgi, sekil)
            .then(if (m.whatsapp) Modifier.basinca(0.98f, tikla) else Modifier)
            .padding(horizontal = 14.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val rozet = if (m.whatsapp) WHATSAPP_YESILI else Renk.Metin2
                Text(if (m.whatsapp) "WhatsApp" else "SMS", style = yazi(10.sp, 800, rozet, 0.4.sp),
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(rozet.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 1.dp))
                m.grup?.let { Text(it, style = yazi(11.sp, 700, Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Spacer(Modifier.weight(1f))
                Text(kisaZaman(m.zaman), style = yazi(11.sp, 500, Renk.Soluk), maxLines = 1)
            }
            Text(m.metin, style = yazi(15.sp, 500, Renk.Metin), maxLines = 6, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** WhatsApp rozeti: markanın yeşili, temadan bağımsız (hangi kaynak olduğu bir bakışta anlaşılsın). */
private val WHATSAPP_YESILI = androidx.compose.ui.graphics.Color(0xFF3DDC97)

@Composable
private fun PanelDugmesi(metin: String, tamEn: Boolean = false, tikla: () -> Unit) {
    val renk = Renk.Nane
    val sekil = RoundedCornerShape(16.dp)
    Box(Modifier.then(if (tamEn) Modifier.widthIn(max = 460.dp).fillMaxWidth() else Modifier).height(44.dp).clip(sekil)
        .background(renk.copy(alpha = 0.14f)).border(1.dp, renk.copy(alpha = 0.45f), sekil)
        .basinca(0.96f, tikla, metin).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
        Text(metin, style = yazi(14.sp, 800, renk), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun aktiviteBul(c: android.content.Context): android.app.Activity? {
    var x: android.content.Context? = c
    while (x is android.content.ContextWrapper) {
        if (x is android.app.Activity) return x
        x = x.baseContext
    }
    return null
}

private fun uygulamaBilgisi(c: android.content.Context) {
    runCatching {
        c.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", c.packageName, null)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
