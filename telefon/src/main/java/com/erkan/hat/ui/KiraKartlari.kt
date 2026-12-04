package com.erkan.hat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.KiraKarti
import com.erkan.hat.KiraNotu
import com.erkan.hat.R

/** Telefon kilitli mi (kilitliyken Kira kartında tutarlar ve not gösterilmez). */
@Composable
internal fun kilitliMi(): Boolean {
    val ctx = LocalContext.current
    return remember { ctx.getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked == true }
}

/**
 * Kira Takip kartı: mülk, kalan / geciken / sıradaki ve son not. Renkler temanın (kart saydam arka planda camlaşır).
 * [adGoster]: kiracının adı kartta da yazsın (ekranın başlığı başka bir adsa). [notAc]: "Görüşme notu" düğmesi.
 */
@Composable
internal fun KiraKartiGorunumu(
    kart: KiraKarti, modifier: Modifier = Modifier, kilitli: Boolean = false, adGoster: Boolean = false,
    notAc: (() -> Unit)? = null,
) {
    val sekil = RoundedCornerShape(20.dp)
    Column(modifier.fillMaxWidth().clip(sekil).background(Renk.Kart).border(1.dp, Renk.Cizgi, sekil)
        .padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.kira_baslik).uppercase(java.util.Locale.forLanguageTag("tr")),
                style = yazi(11.sp, 800, Renk.Nane, 1.3.sp), modifier = Modifier.weight(1f))
            if (notAc != null && !kilitli) Text("✎ " + stringResource(R.string.kira_gorusme_notu), style = yazi(12.5.sp, 800, Renk.NaneKoyu),
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Renk.Nane).basinca(0.95f, notAc)
                    .padding(horizontal = 10.dp, vertical = 6.dp))
        }
        if (adGoster && kart.ad.isNotBlank()) Text(kart.ad, style = yazi(18.sp, 800, Renk.Metin), maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        if (kart.mulk.isNotBlank()) Text(kart.mulk, style = yazi(13.sp, 600, if (adGoster) Renk.Metin2 else Renk.Metin), maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = if (adGoster) 2.dp else 6.dp))
        if (kilitli) {
            Text(stringResource(R.string.kira_kilitli), style = yazi(12.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 6.dp))
            return@Column
        }
        val kutular = listOfNotNull(
            kart.kalan.takeIf { it.isNotBlank() }?.let { Triple(R.string.kira_kalan, it, "") },
            kart.geciken.takeIf { it.isNotBlank() }?.let { Triple(R.string.kira_geciken, it, kart.gecikenAdet) },
            kart.siradaki.takeIf { it.isNotBlank() }?.let { s ->
                // "€4.500 · 31.03.2027": tutar üstte, tarih altta.
                Triple(R.string.kira_siradaki, s.substringBefore(" · "), s.substringAfter(" · ", ""))
            },
        )
        if (kutular.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            kutular.forEach { (baslik, deger, alt) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Renk.Yuzey2).padding(horizontal = 9.dp, vertical = 8.dp)) {
                    Text(stringResource(baslik).uppercase(java.util.Locale.forLanguageTag("tr")), style = yazi(9.5.sp, 800, Renk.Soluk, 0.8.sp))
                    Text(deger, style = yazi(15.sp, 800, if (baslik == R.string.kira_geciken) Renk.KirmiziAcik else Renk.Metin),
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                    if (alt.isNotBlank()) Text(alt, style = yazi(10.5.sp, 500, Renk.Soluk), maxLines = 1)
                }
            }
        }
        if (kart.sonNot.isNotBlank()) Text(stringResource(R.string.kira_son_not, kart.sonNot), style = yazi(12.sp, 500, Renk.Metin2),
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 9.dp))
        val eski = kart.guncellemeMs > 0 && System.currentTimeMillis() - kart.guncellemeMs > 60 * 60 * 1000L
        if (eski) Text(stringResource(R.string.kira_ozet_zamani,
            android.text.format.DateUtils.getRelativeTimeSpanString(kart.guncellemeMs).toString()),
            style = yazi(10.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 6.dp))
    }
}

private fun tarihYazisi(ms: Long, saatli: Boolean): String {
    val z = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault())
    return z.format(java.time.format.DateTimeFormatter.ofPattern(if (saatli) "dd.MM.yyyy · HH:mm" else "dd.MM.yyyy"))
}

/**
 * Kira'daki "Yeni Görüşme Notu" alanları: görüşme tarihi, beklenen geliş tarihi, kategori, durum, not. Tarihler
 * formun içinde açılan takvimle seçilir (yüzer pencerede de çalışsın diye ayrı pencere açılmaz).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun KiraNotFormu(not: KiraNotu, degis: (KiraNotu) -> Unit, modifier: Modifier = Modifier) {
    var takvim by remember { mutableStateOf(0) } // 0 kapalı, 1 görüşme tarihi, 2 beklenen geliş
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TarihAlani(stringResource(R.string.kira_gorusme_kisa), tarihYazisi(not.gorusmeMs, true), Modifier.weight(1f), secili = takvim == 1) { takvim = if (takvim == 1) 0 else 1 }
            TarihAlani(stringResource(R.string.kira_beklenen_kisa), if (not.beklenenMs > 0) tarihYazisi(not.beklenenMs, false)
                else stringResource(R.string.kira_seciniz), Modifier.weight(1f), bos = not.beklenenMs <= 0, secili = takvim == 2) { takvim = if (takvim == 2) 0 else 2 }
        }
        // Takvim küçük: hazır günler (Bugün, Yarın, 1 hafta…) ve gerekirse tarihi yazarak girme.
        AnimatedVisibility(takvim != 0) {
            val bugun = java.time.LocalDate.now()
            val bolge = java.time.ZoneId.systemDefault()
            fun gunSec(gun: java.time.LocalDate) {
                if (takvim == 1) {
                    val eski = java.time.Instant.ofEpochMilli(not.gorusmeMs).atZone(bolge)
                    degis(not.copy(gorusmeMs = eski.with(gun).toInstant().toEpochMilli()))
                } else degis(not.copy(beklenenMs = gun.atTime(12, 0).atZone(bolge).toInstant().toEpochMilli()))
                takvim = 0
            }
            var yaz by remember { mutableStateOf(false) }
            Column(Modifier.clip(RoundedCornerShape(14.dp)).background(Renk.Kart).border(1.dp, Renk.Cizgi, RoundedCornerShape(14.dp)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val hazir = if (takvim == 1) listOf(R.string.kira_t_bugun to bugun, R.string.kira_t_dun to bugun.minusDays(1))
                    else listOf(R.string.kira_t_bugun to bugun, R.string.kira_t_yarin to bugun.plusDays(1),
                        R.string.kira_t_3gun to bugun.plusDays(3), R.string.kira_t_hafta to bugun.plusWeeks(1),
                        R.string.kira_t_ay_sonu to bugun.withDayOfMonth(bugun.lengthOfMonth()))
                Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    hazir.forEach { (ad, gun) -> KucukCip(stringResource(ad)) { gunSec(gun) } }
                    KucukCip(stringResource(R.string.kira_t_yaz), secili = yaz) { yaz = !yaz }
                    if (takvim == 2 && not.beklenenMs > 0) KucukCip(stringResource(R.string.kira_t_kaldir)) {
                        degis(not.copy(beklenenMs = 0)); takvim = 0
                    }
                }
                if (yaz) {
                    val ilk = if (takvim == 1) not.gorusmeMs else not.beklenenMs.takeIf { it > 0 } ?: System.currentTimeMillis()
                    val durum = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = ilk,
                        initialDisplayMode = androidx.compose.material3.DisplayMode.Input)
                    androidx.compose.material3.DatePicker(durum, title = null, headline = null, showModeToggle = false,
                        colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = Renk.Yuzey2))
                    KucukCip(stringResource(R.string.tamam), secili = true) {
                        durum.selectedDateMillis?.let { gunSec(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()) }
                    }
                }
            }
        }
        CipSecimi(stringResource(R.string.kira_kategori), listOf("odeme" to R.string.kira_k_odeme, "sozlesme" to R.string.kira_k_sozlesme,
            "diger" to R.string.kira_k_diger), not.kategori) { degis(not.copy(kategori = it)) }
        CipSecimi(stringResource(R.string.kira_durum), listOf("bekliyor" to R.string.kira_d_bekliyor, "geldi" to R.string.kira_d_geldi, "gelmedi" to R.string.kira_d_gelmedi),
            not.durum) {
            // "Geldi" seçilince beklenen geliş tarihi boşsa bugün olur.
            degis(not.copy(durum = it, beklenenMs = if (it == "geldi" && not.beklenenMs <= 0) System.currentTimeMillis() else not.beklenenMs))
        }
        androidx.compose.foundation.text.BasicTextField(not.not, { degis(not.copy(not = it.take(1000))) },
            textStyle = yazi(14.sp, 500, Renk.Metin), cursorBrush = androidx.compose.ui.graphics.SolidColor(Renk.Nane),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).background(Renk.Kart)
                .border(1.dp, Renk.Cizgi, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
            decorationBox = { alan ->
                if (not.not.isEmpty()) Text(stringResource(R.string.kira_not_ipucu), style = yazi(14.sp, 500, Renk.Soluk))
                alan()
            })
    }
}

@Composable
private fun TarihAlani(baslik: String, deger: String, modifier: Modifier, bos: Boolean = false, secili: Boolean = false, tikla: () -> Unit) {
    val sekil = RoundedCornerShape(12.dp)
    Column(modifier.clip(sekil).background(if (secili) Renk.Nane.copy(alpha = 0.12f) else Renk.Kart)
        .border(1.dp, if (secili) Renk.Nane else Renk.Cizgi, sekil)
        .basinca(0.97f, tikla).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(baslik, style = yazi(10.5.sp, 700, Renk.Soluk), maxLines = 1)
        Text(deger, style = yazi(13.sp, 700, if (bos) Renk.Soluk else Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Etiketli tek satır seçim: "Kategori  [Ödeme] [Sözleşme] [Diğer]". */
@Composable
private fun CipSecimi(etiket: String, secenekler: List<Pair<String, Int>>, secili: String, sec: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(etiket, style = yazi(11.sp, 700, Renk.Soluk), maxLines = 1, modifier = Modifier.width(62.dp))
        secenekler.forEach { (k, ad) ->
            val on = k == secili
            val sekil = RoundedCornerShape(10.dp)
            Text(stringResource(ad), style = yazi(12.5.sp, 750, if (on) Renk.Nane else Renk.Metin), maxLines = 1,
                modifier = Modifier.clip(sekil).background(if (on) Renk.Nane.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent)
                    .border(1.dp, if (on) Renk.Nane else Renk.Cizgi, sekil).basinca(0.95f, { sec(k) })
                    .padding(horizontal = 10.dp, vertical = 6.dp))
        }
    }
}

/** Görüşme sonrası özetteki tek satır; dokununca form açılır. Kaydet Kira'yı açar, Atla hiçbir şey göndermez. */
@Composable
internal fun KiraOzetBolumu(sonu: com.erkan.hat.KiraSonu, tutuldu: () -> Unit, bitti: () -> Unit) {
    val ctx = LocalContext.current
    var acik by remember { mutableStateOf(false) }
    var s by remember { mutableStateOf(sonu) }
    val sekil = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).clip(sekil).background(Renk.Yuzey2.copy(alpha = 0.6f))
        .border(1.dp, Renk.Nane.copy(alpha = 0.35f), sekil)) {
        Row(Modifier.fillMaxWidth().basinca(0.98f, { acik = !acik; tutuldu() }).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.kira_not_ekle), style = yazi(14.5.sp, 800, Renk.Nane))
                if (!acik) Text(stringResource(if (s.not.dokunuldu) R.string.kira_kaydedilecek else R.string.kira_istege_bagli),
                    style = yazi(11.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 2.dp))
            }
            Text(if (acik) "⌃" else "›", style = yazi(18.sp, 700, Renk.Nane))
        }
        AnimatedVisibility(acik) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                KiraNotFormu(s.not, { yeni -> s = com.erkan.hat.KiraTakip.sonrakiNotDegisti(ctx, s, yeni) })
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Renk.Nane)
                        .basinca(0.96f, { com.erkan.hat.KiraTakip.kaydet(ctx, s); bitti() }).padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.kira_kaydet), style = yazi(14.5.sp, 800, Renk.NaneKoyu))
                    }
                    Box(Modifier.width(88.dp).clip(RoundedCornerShape(22.dp)).background(Renk.Yuzey2)
                        .basinca(0.96f, { com.erkan.hat.KiraTakip.taslakSil(ctx, s); bitti() }).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.kira_atla), style = yazi(14.sp, 700, Renk.Metin))
                    }
                }
            }
        }
    }
    Spacer(Modifier.padding(0.dp))
}

/** Görüşme sürerken not formu: telefonda alttan açılan sayfada, Fold açıkken sağ yarıda. */
@Composable
internal fun KiraNotSayfasi(not: KiraNotu, degis: (KiraNotu) -> Unit, sureYazisi: String, kapat: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState())) {
        Text(stringResource(R.string.kira_gorusme_notu).uppercase(java.util.Locale.forLanguageTag("tr")) + " · " + sureYazisi,
            style = yazi(11.5.sp, 800, Renk.Nane, 1.2.sp), modifier = Modifier.padding(bottom = 10.dp))
        KiraNotFormu(not, degis)
        Text(stringResource(R.string.kira_yaziyor), style = yazi(11.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 10.dp))
        Box(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Renk.Kart)
            .border(1.dp, Renk.Cizgi, RoundedCornerShape(22.dp)).basinca(0.97f, kapat).padding(vertical = 12.dp),
            contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.kira_gorusmeye_don), style = yazi(14.5.sp, 750, Renk.Metin))
        }
    }
}

@Composable
private fun KucukCip(ad: String, secili: Boolean = false, tikla: () -> Unit) {
    val sekil = RoundedCornerShape(12.dp)
    Text(ad, style = yazi(13.sp, 750, if (secili) Renk.Nane else Renk.Metin), maxLines = 1,
        modifier = Modifier.clip(sekil).background(if (secili) Renk.Nane.copy(alpha = 0.16f) else Renk.Kart)
            .border(1.dp, if (secili) Renk.Nane else Renk.Cizgi, sekil).basinca(0.95f, tikla).padding(horizontal = 12.dp, vertical = 8.dp))
}
