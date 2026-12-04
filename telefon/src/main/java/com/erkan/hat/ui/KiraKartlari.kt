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

/** Hat'ın özetindeki "Geri ara" çipleriyle aynı: Yuzey2 zemin, seçiliyse vurgu renginde. */
@Composable
private fun NotCipi(ad: String, secili: Boolean = false, tikla: () -> Unit) {
    Text(ad, style = yazi(12.5.sp, 700, if (secili) Renk.Nane else Renk.Metin2), maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (secili) Renk.Nane.copy(alpha = 0.14f) else Renk.Yuzey2)
            .basinca(0.95f, tikla, ad).padding(horizontal = 11.dp, vertical = 7.dp))
}

@Composable
private fun NotBasligi(metin: String, modifier: Modifier = Modifier) =
    Text(metin.uppercase(java.util.Locale.forLanguageTag("tr")), style = yazi(11.sp, 800, Renk.Nane, 1.2.sp), modifier = modifier)

private fun kisaGun(ms: Long): String = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault())
    .format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.getDefault()))

/**
 * Kira'daki "Yeni Görüşme Notu" alanları, Hat'ın özet diliyle: kategori ve durum çip satırları, beklenen geliş için
 * hazır günler, alçak olmayan not alanı. Görüşme tarihi aramanın başladığı an; "Dün" ile değiştirilebilir.
 */
@Composable
internal fun KiraNotFormu(not: KiraNotu, degis: (KiraNotu) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bolge = java.time.ZoneId.systemDefault()
    val bugun = java.time.LocalDate.now()
    fun beklenen(gun: java.time.LocalDate) = degis(not.copy(beklenenMs = gun.atTime(12, 0).atZone(bolge).toInstant().toEpochMilli()))
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("odeme" to R.string.kira_k_odeme, "sozlesme" to R.string.kira_k_sozlesme, "diger" to R.string.kira_k_diger).forEach { (k, ad) ->
                NotCipi(stringResource(ad), not.kategori == k) { degis(not.copy(kategori = k)) }
            }
        }
        Row(Modifier.padding(top = 6.dp).fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("bekliyor" to R.string.kira_d_bekliyor, "geldi" to R.string.kira_d_geldi, "gelmedi" to R.string.kira_d_gelmedi).forEach { (k, ad) ->
                NotCipi(stringResource(ad), not.durum == k) {
                    degis(not.copy(durum = k, beklenenMs = if (k == "geldi" && not.beklenenMs <= 0) System.currentTimeMillis() else not.beklenenMs))
                }
            }
        }
        NotBasligi(stringResource(R.string.kira_beklenen), Modifier.padding(top = 14.dp, bottom = 8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val secili = not.beklenenMs.takeIf { it > 0 }?.let { java.time.Instant.ofEpochMilli(it).atZone(bolge).toLocalDate() }
            val hazir = listOf(R.string.kira_t_bugun to bugun, R.string.kira_t_yarin to bugun.plusDays(1),
                R.string.kira_t_hafta to bugun.plusWeeks(1), R.string.kira_t_ay_sonu to bugun.withDayOfMonth(bugun.lengthOfMonth()))
            hazir.forEach { (ad, gun) -> NotCipi(stringResource(ad), secili == gun) { if (secili == gun) degis(not.copy(beklenenMs = 0)) else beklenen(gun) } }
            // Hazır günlerden biri değilse seçilen tarih ayrı çipte; "Tarih" Android'in küçük tarih penceresini açar.
            if (secili != null && hazir.none { it.second == secili }) NotCipi("✓ " + kisaGun(not.beklenenMs), true) { degis(not.copy(beklenenMs = 0)) }
            val aktivite = remember(ctx) { generateSequence(ctx) { (it as? android.content.ContextWrapper)?.baseContext }.firstOrNull { it is android.app.Activity } }
            if (aktivite != null) NotCipi("📅 " + stringResource(R.string.gorev_tarih)) {
                val b = secili ?: bugun
                android.app.DatePickerDialog(aktivite, { _, y, a, g -> beklenen(java.time.LocalDate.of(y, a + 1, g)) },
                    b.year, b.monthValue - 1, b.dayOfMonth).show()
            }
        }
        androidx.compose.foundation.text.BasicTextField(not.not, { degis(not.copy(not = it.take(1000))) },
            textStyle = yazi(15.sp, 500, Renk.Metin), cursorBrush = androidx.compose.ui.graphics.SolidColor(Renk.Nane),
            modifier = Modifier.padding(top = 14.dp).fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(16.dp))
                .background(Renk.Yuzey2).padding(14.dp),
            decorationBox = { alan ->
                if (not.not.isEmpty()) Text(stringResource(R.string.kira_not_ipucu), style = yazi(15.sp, 500, Renk.Soluk))
                alan()
            })
        // Görüşme tarihi: çoğu zaman doğru (aramanın başladığı an); dün konuşulduysa tek dokunuş.
        val gorusmeGunu = java.time.Instant.ofEpochMilli(not.gorusmeMs).atZone(bolge)
        val dun = gorusmeGunu.toLocalDate() == bugun.minusDays(1)
        Text(stringResource(R.string.kira_gorusme_zamani, tarihYazisi(not.gorusmeMs, true)) + "  ·  " +
            stringResource(if (dun) R.string.kira_t_bugun else R.string.kira_t_dun), style = yazi(12.sp, 600, Renk.Soluk),
            modifier = Modifier.padding(top = 8.dp, start = 4.dp).clip(RoundedCornerShape(8.dp)).basinca(0.97f, {
                val gun = if (dun) bugun else bugun.minusDays(1)
                degis(not.copy(gorusmeMs = gorusmeGunu.with(gun).toInstant().toEpochMilli()))
            }).padding(vertical = 4.dp))
    }
}

/** Görüşme sonrası özette: "Geri ara" gibi başlık ve tek satır; dokununca form açılır. Kaydet Kira'ya kaydeder, Atla siler. */
@Composable
internal fun KiraOzetBolumu(sonu: com.erkan.hat.KiraSonu, tutuldu: () -> Unit, bitti: () -> Unit, acikBasla: Boolean = false) {
    val ctx = LocalContext.current
    var acik by remember { mutableStateOf(acikBasla) }
    var s by remember { mutableStateOf(sonu) }
    NotBasligi(stringResource(R.string.kira_baslik), Modifier.padding(top = 16.dp, bottom = 8.dp))
    if (!acik) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey2)
            .basinca(0.98f, { acik = true; tutuldu() }).padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Ikon(Simge.KALEM, Renk.Nane, 16.dp, kalinlik = 2.4f)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.kira_not_ekle_kisa), style = yazi(13.5.sp, 750, Renk.Metin))
                Text(stringResource(if (s.not.dokunuldu) R.string.kira_kaydedilecek else R.string.kira_istege_bagli),
                    style = yazi(11.5.sp, 500, Renk.Soluk), maxLines = 2)
            }
        }
        return
    }
    KiraNotFormu(s.not, { yeni -> s = com.erkan.hat.KiraTakip.sonrakiNotDegisti(ctx, s, yeni) })
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Text(stringResource(R.string.kira_atla), style = yazi(14.sp, 700, Renk.Metin),
            modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Renk.Yuzey2)
                .basinca(0.95f, { com.erkan.hat.KiraTakip.taslakSil(ctx, s); bitti() }).padding(horizontal = 18.dp, vertical = 9.dp))
        Text(stringResource(R.string.kaydet), style = yazi(14.sp, 700, Renk.NaneKoyu),
            modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Renk.Nane)
                .basinca(0.95f, { com.erkan.hat.KiraTakip.kaydet(ctx, s); bitti() }).padding(horizontal = 18.dp, vertical = 9.dp))
    }
}

/** Görüşme sürerken not formu: telefonda alttan açılan sayfada, Fold açıkken sağ yarıda. */
@Composable
internal fun KiraNotSayfasi(not: KiraNotu, degis: (KiraNotu) -> Unit, sureYazisi: String, kapat: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState())) {
        NotBasligi(stringResource(R.string.kira_gorusme_notu) + " · " + sureYazisi, Modifier.padding(bottom = 10.dp))
        KiraNotFormu(not, degis)
        Text(stringResource(R.string.kira_yaziyor), style = yazi(11.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 10.dp))
        Text(stringResource(R.string.kira_gorusmeye_don), style = yazi(14.sp, 700, Renk.NaneKoyu),
            modifier = Modifier.padding(top = 12.dp).align(Alignment.End).clip(RoundedCornerShape(18.dp)).background(Renk.Nane)
                .basinca(0.95f, kapat).padding(horizontal = 18.dp, vertical = 9.dp))
    }
}

