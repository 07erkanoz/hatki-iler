@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.erkan.hat.ui

import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.horizontalScroll
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.produceState
import androidx.compose.runtime.collectAsState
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
import androidx.compose.foundation.shape.CircleShape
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
    /** Yalnız ekran görüntüsü testleri: ilişki şeridinin hazır verisi. */
    seritOrnek: SeritVerisi? = null,
    /** Yalnız ekran görüntüsü testleri: Folio müvekkili. */
    folioOrnek: Pair<com.erkan.hat.FolioKarti, com.erkan.hat.FolioAyrinti>? = null,
) {
    val ctx = LocalContext.current
    val renk = Renk.kisi(ad)
    val halo = rememberInfiniteTransition(label = "halo")
    val h by halo.animateFloat(0f, 1f, infiniteRepeatable(tween(3000), RepeatMode.Reverse), label = "h")
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        pop.animateTo(1f, keyframes { durationMillis = 600; 0f at 0; 1.04f at 360 using Yay; 1f at 600 })
    }
    val foto = kisiFotosu(ad, numara)
    var fotoAcik by remember { androidx.compose.runtime.mutableStateOf(false) }
    val rehber by com.erkan.hat.Telefon.rehber.collectAsState()
    val kisiId = remember(rehber, numara) { com.erkan.hat.Telefon.kisiBul(numara)?.kisiId ?: 0L }
    val wa by produceState(com.erkan.hat.WhatsApp(null, null, null), numara, kisiId) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.erkan.hat.Kisiler.whatsapp(ctx, numara, kisiId) }
    }
    val kopyalandi = stringResource(R.string.kopyalandi)
    val kopyala = {
        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("numara", numara))
        Toast.makeText(ctx, kopyalandi, Toast.LENGTH_SHORT).show()
    }
    val kaydirma = rememberScrollState()
    // Fotoğraf sayfayla birlikte yukarı kayar (yarı hızda) ve solar; geçmiş satırları üstüne binmez.
    fun Modifier.kaydirmayla(): Modifier = graphicsLayer {
        val k = kaydirma.value.toFloat()
        translationY = -k * 0.5f
        alpha = (1f - k / 440.dp.toPx()).coerceIn(0f, 1f)
    }
    if (fotoAcik && kisiId > 0) FotoGoruntuleyici(ad, numara, kisiId) { fotoAcik = false }
    Box(Modifier.fillMaxSize().background(Renk.Sayfa)) {
        if (foto != null) {
            // Fotoğraf varsa ekranın üstünü kaplar, alta doğru zemine karışır; ad ve numara üstüne biner.
            // One UI: fotoğraf ortada yuvarlak; arkada aynı fotoğraf bulanık ve soluk, aşağı doğru zemine karışır.
            // Alt kenar maskeyle yumuşakça kaybolur; saydam arka planda da (duvar kâğıdı / Mica) şerit kalmaz.
            androidx.compose.foundation.Image(foto, null, Modifier.fillMaxWidth().height(380.dp).kaydirmayla()
                .blur(40.dp).graphicsLayer {
                    alpha = 0.5f * pop.value.coerceAtMost(1f)
                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                }.drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(0.45f to Color.Black, 1f to Color.Transparent),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                },
                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Box(Modifier.fillMaxWidth().height(381.dp).kaydirmayla().background(Brush.verticalGradient(
                0f to Renk.Zemin.copy(alpha = 0.35f), 0.55f to Renk.Zemin.copy(alpha = 0.3f), 1f to Color.Transparent)))
        } else Canvas(Modifier.fillMaxWidth().height(320.dp).offset(y = (-120).dp).kaydirmayla()) {
            val r = 210.dp.toPx() * (1f + 0.08f * h)
            drawCircle(Brush.radialGradient(listOf(renk.copy(alpha = 0.30f * (0.7f + 0.3f * h)), Color.Transparent),
                center = Offset(size.width / 2, size.height / 2 + 60.dp.toPx()), radius = r),
                radius = r, center = Offset(size.width / 2, size.height / 2 + 60.dp.toPx()))
        }
        Column(Modifier.fillMaxSize().verticalScroll(kaydirma).statusBarsPadding().padding(top = 8.dp, bottom = 110.dp)) {
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // Hat izi açık ve fotoğraf yoksa: kişinin izi avatarın arkasından sayfayı boydan boya, soluk geçer.
                val sayfaIzi = foto == null && Gorunum.avatarIzi && bashHarfler(ad) != "#"
                val ekranEni = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
                Avatar(ad, 128.dp, CircleShape, 44.sp, Color(0xFF0A1A24), 800,
                    Modifier.kaydirmayla().graphicsLayer { alpha = pop.value.coerceAtMost(1f); val s = 0.82f + 0.18f * pop.value; scaleX = s; scaleY = s }
                        .then(if (sayfaIzi) Modifier.drawBehind {
                            val en = ekranEni.toPx()
                            izCiz(numara, size.width / 2 - en / 2, en, size.height / 2, 52.dp.toPx(), 2.6.dp.toPx(),
                                isik = false, saydamlik = 0.4f)
                        } else Modifier)
                        .shadow(18.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .then(if (kisiId > 0) Modifier.clip(CircleShape)
                            .basinca(0.96f, { fotoAcik = true }, stringResource(R.string.foto_buyut)) else Modifier), numara = numara)
                Spacer(Modifier.height(16.dp))
                Text(ad, style = yazi(30.sp, 800, Renk.Metin, (-0.9).sp), textAlign = TextAlign.Center,
                    modifier = Modifier.yuksel(100).padding(horizontal = 22.dp))
                // Numaraya dokununca kopyalanır.
                Text("${numaraBicimi(numara)} · ${stringResource(R.string.mobil)}", style = yazi(15.sp, 600, Renk.Soluk),
                    modifier = Modifier.padding(top = 6.dp).yuksel(100).clip(RoundedCornerShape(8.dp))
                        .basinca(0.96f, kopyala, stringResource(R.string.kopyala)).padding(horizontal = 6.dp, vertical = 2.dp))
            }
            Row(Modifier.padding(top = 26.dp, start = 18.dp, end = 18.dp).yuksel(180), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Eylem(Modifier.weight(1f), Simge.TELEFON, stringResource(R.string.ara), Renk.Nane, Renk.NaneKoyu, dolu = false, tikla = ara)
                if (mesaj != null) Eylem(Modifier.weight(1f), Simge.MESAJ, stringResource(R.string.mesaj), tikla = mesaj)
                // Operatör görüntülü araması yalnız hat destekliyorsa (One UI'daki gibi).
                val goruntulu = remember { com.erkan.hat.Telefon.goruntuluDestekli() }
                if (goruntulu) Eylem(Modifier.weight(1f), Simge.VIDEO, stringResource(R.string.goruntulu_kisa),
                    tikla = { com.erkan.hat.Telefon.ara(numara, goruntulu = true) })
                val fr by animateColorAsState(if (favori) Renk.Sari else Renk.Metin, label = "fav")
                Eylem(Modifier.weight(1f), Simge.YILDIZ, stringResource(if (favori) R.string.favori else R.string.favorile),
                    yaziRengi = fr, dolu = favori, tikla = favoriDegistir)
                // Rehberdeyse Hat'ın düzenleme ekranında açılır; değilse yeni kişi olarak eklenir.
                if (kisiId > 0) Eylem(Modifier.weight(1f), Simge.KALEM, stringResource(R.string.duzenle),
                    tikla = { com.erkan.hat.MainActivity.duzenlenecek.value = kisiId })
                else Eylem(Modifier.weight(1f), Simge.KISI_EKLE, stringResource(R.string.kisi_ekle),
                    tikla = { com.erkan.hat.Kisiler.yeni(ctx, numara) })
            }
            // Folio'da numarası olmayan bir müvekkilin adı bu kişiyle güçlü tutuyorsa: "AYLA TAŞ mı?"
            FolioIpucu(kisiId)
            // Numara kartı: dokununca kopyalanır, sağda mesaj.
            Row(Modifier.padding(top = 20.dp, start = 18.dp, end = 18.dp).fillMaxWidth().yuksel(190).clip(Yuvarlak22)
                .background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak22)
                .basinca(0.98f, kopyala, stringResource(R.string.kopyala)).padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(numaraBicimi(numara), style = yazi(16.sp, 700, Renk.Metin))
                    Text(stringResource(R.string.mobil), style = yazi(12.5.sp, 500, Renk.Soluk))
                }
                if (mesaj != null) Box(Modifier.size(44.dp).clip(CircleShape).basinca(0.9f, mesaj, stringResource(R.string.mesaj)),
                    contentAlignment = Alignment.Center) { Ikon(Simge.MESAJ, Renk.Soluk, 20.dp) }
            }
            if (wa.varMi) {
                Text("WhatsApp".uppercase(), style = BolumBasligi,
                    modifier = Modifier.padding(top = 22.dp, start = 22.dp, end = 22.dp, bottom = 8.dp).yuksel(200))
                Row(Modifier.padding(horizontal = 18.dp).yuksel(210), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val yesil = Color(0xFF25D366)
                    wa.mesaj?.let { Eylem(Modifier.weight(1f), Simge.MESAJ, stringResource(R.string.mesaj), yaziRengi = yesil,
                        tikla = { com.erkan.hat.Kisiler.ac(ctx, it) }) }
                    wa.sesli?.let { Eylem(Modifier.weight(1f), Simge.TELEFON, stringResource(R.string.sesli_arama), yaziRengi = yesil,
                        tikla = { com.erkan.hat.Kisiler.ac(ctx, it) }) }
                    wa.goruntulu?.let { Eylem(Modifier.weight(1f), Simge.VIDEO, stringResource(R.string.goruntulu_arama), yaziRengi = yesil,
                        tikla = { com.erkan.hat.Kisiler.ac(ctx, it) }) }
                }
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
            if (Gorunum.iliskiSeridi) IliskiSeridi(ad, numara, kisiId, kayitlar, ara, seritOrnek)
            AramaGrafigi(kayitlar)
            // Görevler, notlar ve son aramalar tek akışta (notlar burada silinir).
            KisiZamanCizelgesi(numara, kayitlar)
            AfisBolumu(ad, numara)
            // Folio müvekkiliyse: bu kişide Folio kartının görünümü (genel / özel / gösterme).
            FolioKisiBolumu(remember(rehber, numara, kisiId) {
                (listOf(numara) + if (kisiId != 0L) rehber.filter { it.kisiId == kisiId }.map { it.numara } else emptyList())
                    .filter { it.isNotBlank() }.distinctBy { com.erkan.hat.numaraAnahtari(it) }
            }, folioOrnek)
            ZilBolumu(numara, kisiId)
            if (kayitlar.isNotEmpty()) {
                Text(stringResource(R.string.arama_gecmisi).uppercase(), style = BolumBasligi,
                    modifier = Modifier.padding(top = 28.dp, start = 22.dp, end = 22.dp, bottom = 8.dp))
                Column(Modifier.padding(horizontal = 18.dp).clip(Yuvarlak22).background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak22)) {
                    // Sola kaydırılan kayıt tek başına silinir (birkaç saniye geri alınabilir).
                    kayitlar.take(30).forEachIndexed { i, k ->
                        androidx.compose.runtime.key(KayitSilme.anahtar(k)) {
                            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi3))
                            KaydirSil({ KayitSilme.sil(listOf(k)) }, zemin = Renk.Kart) {
                                GecmisSatiri(k, (300 + 50 * i).coerceAtMost(900))
                            }
                        }
                    }
                }
            }
            // Engelleme ve geçmişi silme: sayfanın altında (yanlışlıkla basılmasın diye küçük, yazılı düğmeler).
            val engelliler by com.erkan.hat.Telefon.engelli.collectAsState()
            val engelli = engelliler.any { com.erkan.hat.ayniNumara(it, numara) }
            Row(Modifier.padding(top = 26.dp, start = 18.dp, end = 18.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AltDugme(Modifier.weight(1f), Simge.ENGEL, stringResource(if (engelli) R.string.engeli_kaldir else R.string.engelle), Renk.KirmiziAcik) {
                    com.erkan.hat.Telefon.engelDegistir(numara)
                }
                if (kayitlar.isNotEmpty()) AltDugme(Modifier.weight(1f), Simge.SIL, stringResource(R.string.gecmisi_sil), Renk.Metin) {
                    com.erkan.hat.Telefon.kayitSil(numara, kayitlar.map { it.zaman })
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
    // One UI kişi sayfası: yuvarlak düğme, adı altında.
    val dolguRengi = if (zemin == Renk.Yuzey2) Renk.Yuzey2 else zemin
    Column(
        modifier.clip(Yuvarlak16).basinca(0.94f, tikla, ad).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(dolguRengi)
            .then(if (zemin == Renk.Yuzey2) Modifier.border(1.dp, Renk.Cizgi2, CircleShape) else Modifier),
            contentAlignment = Alignment.Center) {
            Ikon(simge, yaziRengi, 24.dp, dolu = dolu, kalinlik = 2.2f)
        }
        Text(ad, style = yazi(12.sp, 700, if (zemin == Renk.Yuzey2) yaziRengi else Renk.Metin), maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AltDugme(modifier: Modifier, simge: String, ad: String, renk: Color, tikla: () -> Unit) {
    Row(
        modifier.height(50.dp).clip(Yuvarlak22).background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak22).basinca(0.96f, tikla),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        Ikon(simge, renk, 18.dp, kalinlik = 2.2f)
        Spacer(Modifier.width(8.dp))
        Text(ad, style = yazi(14.sp, 700, renk))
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
        KayitTuru.GELEN -> Renk.Nane to Renk.Nane.copy(alpha = 0.14f)
        KayitTuru.GIDEN -> Renk.Mavi to Color(0xFF151C33)
        KayitTuru.ENGELLI -> Renk.Soluk to Renk.Yuzey2
        else -> Renk.KirmiziAcik to Color(0xFF2E1214)
    }
    val yol = when (k.tur) {
        KayitTuru.GELEN -> Simge.GELEN_OK
        KayitTuru.GIDEN -> Simge.GIDEN_OK
        KayitTuru.ENGELLI -> Simge.ENGEL
        else -> Simge.CEVAPSIZ_OK
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp).yuksel(gecikme, sureMs = 450),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(zemin), contentAlignment = Alignment.Center) {
            Ikon(yol, renk, 16.dp, kalinlik = 2.4f)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(turAdi(k.tur), style = yazi(15.sp, 700, when (k.tur) {
                KayitTuru.CEVAPSIZ -> Renk.KirmiziAcik
                KayitTuru.ENGELLI -> Renk.Soluk
                else -> Renk.Metin
            }))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HatRozeti(k.hat)
                Text(Instant.ofEpochMilli(k.zaman).atZone(ZoneId.systemDefault()).format(tarihSaat), style = yazi(13.sp, 500, Renk.Soluk))
            }
        }
        Text(if (k.sure > 0) sure(k.sure.toLong()) else "—", style = yazi(13.sp, 700, Renk.Metin2))
    }
}

@Suppress("unused")
private fun kullanilmayan(c: Context) = c

/**
 * Son 30 günün arama grafiği: her gün bir çubuk (yüksekliği o günkü konuşma süresi), cevapsız günlerin üstünde kırmızı
 * nokta. Altında toplam süre, görüşme sayısı, ortalama ve en çok konuşulan iki saatlik aralık. Çubuklar açılırken yükselir.
 */
@Composable
private fun AramaGrafigi(kayitlar: List<Kayit>) {
    val bolge = ZoneId.systemDefault()
    val bugun = java.time.LocalDate.now(bolge)
    val ozet = remember(kayitlar) {
        val ilk = bugun.minusDays(29)
        val son30 = kayitlar.filter { !Instant.ofEpochMilli(it.zaman).atZone(bolge).toLocalDate().isBefore(ilk) }
        val sure = IntArray(30)
        val cevapsizGun = BooleanArray(30)
        val saatler = IntArray(24)
        for (k in son30) {
            val an = Instant.ofEpochMilli(k.zaman).atZone(bolge)
            val gun = java.time.temporal.ChronoUnit.DAYS.between(ilk, an.toLocalDate()).toInt().coerceIn(0, 29)
            sure[gun] += k.sure
            if (k.tur == KayitTuru.CEVAPSIZ) cevapsizGun[gun] = true
            if (k.sure > 0) saatler[an.hour] += k.sure
        }
        val konusulan = son30.filter { it.sure > 0 }
        val enCokSaat = (0 until 24 step 2).maxByOrNull { saatler[it] + saatler[it + 1] }
            ?.takeIf { saatler[it] + saatler[it + 1] > 0 }
        GrafikOzeti(sure, cevapsizGun, son30.size, son30.count { it.tur == KayitTuru.CEVAPSIZ },
            sure.sum(), if (konusulan.isEmpty()) 0 else konusulan.sumOf { it.sure } / konusulan.size, enCokSaat)
    }
    if (ozet.adet == 0) return
    val acilis = remember { Animatable(0f) }
    LaunchedEffect(Unit) { acilis.animateTo(1f, tween(900, 150, Yay)) }
    val enFazla = (ozet.sure.maxOrNull() ?: 0).coerceAtLeast(60)
    val tarih = DateTimeFormatter.ofPattern("d MMM")

    Text(stringResource(R.string.son_30_gun_baslik).uppercase(), style = BolumBasligi,
        modifier = Modifier.padding(top = 28.dp, start = 22.dp, end = 22.dp, bottom = 8.dp))
    Column(Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart)
        .border(1.dp, Renk.Cizgi3, Yuvarlak22).padding(16.dp)) {
        Text(sureUzun(ozet.toplam), style = yazi(28.sp, 300, Renk.Metin, (-0.8).sp))
        Text(stringResource(R.string.grafik_alt, ozet.adet, ozet.cevapsiz), style = yazi(12.sp, 500, Renk.Soluk),
            modifier = Modifier.padding(top = 2.dp))
        val vurgu = Renk.Nane
        val kirmizi = Renk.KirmiziAcik
        Canvas(Modifier.padding(top = 14.dp).fillMaxWidth().height(110.dp)) {
            val bw = size.width / 30f
            val tavan = size.height - 10.dp.toPx()
            for (i in 0 until 30) {
                val oran = (acilis.value * 1.4f - i / 45f).coerceIn(0f, 1f)
                val h = maxOf(3.dp.toPx(), ozet.sure[i].toFloat() / enFazla * tavan) * oran
                val renk = if (i == 29) vurgu else vurgu.copy(alpha = 0.5f)
                drawRoundRect(renk, Offset(i * bw + bw * 0.18f, size.height - h),
                    androidx.compose.ui.geometry.Size(bw * 0.64f, h),
                    androidx.compose.ui.geometry.CornerRadius(minOf(3.dp.toPx(), bw / 3f)))
                if (ozet.cevapsizGun[i]) drawCircle(kirmizi, 2.5.dp.toPx(), Offset(i * bw + bw / 2, size.height - h - 6.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(bugun.minusDays(29), bugun.minusDays(14)).forEach { Text(it.format(tarih), style = yazi(10.5.sp, 500, Renk.Soluk2)) }
            Text(stringResource(R.string.bugun), style = yazi(10.5.sp, 500, Renk.Soluk2))
        }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GrafikKutusu(Modifier.weight(1f), stringResource(R.string.ortalama), if (ozet.ortalama > 0) sureUzun(ozet.ortalama) else "—")
            GrafikKutusu(Modifier.weight(1f), stringResource(R.string.en_cok),
                ozet.enCokSaat?.let { "%02d–%02d".format(it, (it + 2) % 24) } ?: "—")
        }
    }
}

private class GrafikOzeti(
    val sure: IntArray, val cevapsizGun: BooleanArray, val adet: Int, val cevapsiz: Int,
    val toplam: Int, val ortalama: Int, val enCokSaat: Int?,
)

@Composable
private fun GrafikKutusu(modifier: Modifier, ad: String, deger: String) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey2).padding(12.dp)) {
        Text(ad, style = yazi(11.5.sp, 600, Renk.Soluk))
        Text(deger, style = yazi(16.sp, 700, Renk.Metin), modifier = Modifier.padding(top = 4.dp))
    }
}

/** 8040 sn → "2 sa 14 dk"; 446 sn → "7 dk 26 sn". */
private fun sureUzun(sn: Int): String = when {
    sn >= 3600 -> "${sn / 3600} sa ${(sn % 3600) / 60} dk"
    sn >= 60 -> "${sn / 60} dk ${sn % 60} sn"
    else -> "$sn sn"
}

/** Görüşme sonrası özetten eklenen notlar; en yenisi üstte, sağdaki çarpıyla silinir. */
@Composable
private fun KisiNotlari(numara: String) {
    val surum by com.erkan.hat.Notlar.surum.collectAsState()
    val notlar = remember(numara, surum) { com.erkan.hat.Notlar.oku(numara) }
    if (notlar.isEmpty()) return
    Text(stringResource(R.string.notlar).uppercase(), style = BolumBasligi,
        modifier = Modifier.padding(top = 28.dp, start = 22.dp, end = 22.dp, bottom = 8.dp))
    Column(Modifier.padding(horizontal = 18.dp).clip(Yuvarlak22).background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak22)) {
        notlar.forEachIndexed { i, n ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi3))
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(n.metin, style = yazi(14.5.sp, 500, Renk.Metin))
                    Text(Instant.ofEpochMilli(n.zaman).atZone(ZoneId.systemDefault()).format(tarihSaat),
                        style = yazi(12.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 4.dp))
                }
                Box(Modifier.size(36.dp).clip(CircleShape).basinca(0.9f, { com.erkan.hat.Notlar.sil(numara, n.zaman) },
                    stringResource(R.string.sil)), contentAlignment = Alignment.Center) {
                    Ikon(Simge.KAPAT, Renk.Soluk, 16.dp, kalinlik = 2.2f)
                }
            }
        }
    }
}

/**
 * Kişiye özel arama afişi düzenleyicisi: arka plan (Varsayılan / Fotoğraf / Resim seç / Renk), renk paleti ve
 * gelen arama animasyonu. Soldaki küçük önizleme seçimle anında değişir; kayıt hemen yapılır.
 */
@Composable
private fun AfisBolumu(ad: String, numara: String) {
    if (numara.isBlank()) return
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    val surum by com.erkan.hat.Afisler.surum.collectAsState()
    val afis = remember(numara, surum) { com.erkan.hat.Afisler.oku(numara) }
    val rehberFotosu = kisiFotosu(ad, numara, portre = true)
    val gorsel by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, numara, afis, surum) {
        value = afis?.let { com.erkan.hat.Afisler.gorsel(numara, it)?.asImageBitmap() }
    }
    val onizleme = gorsel ?: if (afis?.tur == com.erkan.hat.AfisTuru.FOTO) rehberFotosu else null
    val sec = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) kapsam.launch {
            if (com.erkan.hat.Afisler.resimKaydet(numara, uri))
                com.erkan.hat.Afisler.yaz(numara, com.erkan.hat.Afis(com.erkan.hat.AfisTuru.RESIM, afis?.palet ?: 0, afis?.tema))
            else Toast.makeText(ctx, R.string.afis_resim_hata, Toast.LENGTH_SHORT).show()
        }
    }
    fun yaz(yeni: com.erkan.hat.Afis?) = com.erkan.hat.Afisler.yaz(numara, yeni)
    // Slayt: birden çok resim seçilir, mevcutların sonuna eklenir. Video: tek video, sessiz döngüde oynar.
    val slaytSec = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia(com.erkan.hat.Afisler.SLAYT_EN_COK)) { uriler ->
        if (uriler.isNotEmpty()) kapsam.launch {
            val mevcut = if (afis?.tur == com.erkan.hat.AfisTuru.SLAYT) afis.adet else 0
            val adet = com.erkan.hat.Afisler.slaytEkle(numara, uriler, mevcut)
            if (adet != null) yaz(com.erkan.hat.Afis(com.erkan.hat.AfisTuru.SLAYT, afis?.palet ?: 0, afis?.tema, adet))
            else Toast.makeText(ctx, R.string.afis_resim_hata, Toast.LENGTH_SHORT).show()
        }
    }
    val videoSec = rememberVideoSecici { uri ->
        kapsam.launch {
            if (com.erkan.hat.Afisler.videoKaydet(numara, uri))
                yaz(com.erkan.hat.Afis(com.erkan.hat.AfisTuru.VIDEO, afis?.palet ?: 0, afis?.tema, videoAdi = dosyaAdi(ctx, uri)))
            else Toast.makeText(ctx, R.string.afis_video_hata, Toast.LENGTH_LONG).show()
        }
    }
    // Rehber fotoğrafı yap: seçilen resmi (slaytta ilkini) telefonun rehberine yazar.
    fun rehbereYaz() = kapsam.launch {
        val dosya = when (afis?.tur) {
            com.erkan.hat.AfisTuru.RESIM -> com.erkan.hat.Afisler.resimDosyasi(numara)
            com.erkan.hat.AfisTuru.SLAYT -> com.erkan.hat.Afisler.slaytDosyasi(numara, 0)
            com.erkan.hat.AfisTuru.VIDEO -> com.erkan.hat.Afisler.kapakDosyasi(numara)
            else -> null
        } ?: return@launch
        val tamam = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.erkan.hat.Foto.rehbereYaz(ctx, numara, dosya) }
        Toast.makeText(ctx, if (tamam) R.string.afis_rehber_yapildi else R.string.afis_rehber_hata, Toast.LENGTH_SHORT).show()
        if (tamam) com.erkan.hat.Telefon.yenile()
    }
    val yazmaIzni = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { verildi -> if (verildi) rehbereYaz() }

    var acik by remember { androidx.compose.runtime.mutableStateOf(false) }
    val videoBilgisi by produceState<com.erkan.hat.VideoBilgisi?>(null, numara, afis?.tur, surum) {
        value = if (afis?.tur == com.erkan.hat.AfisTuru.VIDEO) com.erkan.hat.Afisler.videoBilgisi(numara) else null
    }
    val videoSecAc = videoSec
    val temaAdi = afis?.tema?.let { stringResource(it.ad) }
    val turAdi = when (afis?.tur) {
        null -> stringResource(R.string.varsayilan)
        com.erkan.hat.AfisTuru.FOTO -> stringResource(R.string.afis_fotograf)
        com.erkan.hat.AfisTuru.RESIM -> stringResource(R.string.afis_resim)
        com.erkan.hat.AfisTuru.RENK -> stringResource(R.string.afis_renk)
        com.erkan.hat.AfisTuru.SLAYT -> stringResource(R.string.afis_slayt_ozet, afis.adet)
        com.erkan.hat.AfisTuru.VIDEO -> stringResource(R.string.afis_video)
    }
    // Kişi sayfasında tek satır: küçük önizleme ve seçili afiş; dokununca alttan düzenleme sayfası açılır.
    val vurgulu = afis != null
    Row(
        Modifier.padding(top = 14.dp, start = 18.dp, end = 18.dp).fillMaxWidth().clip(Yuvarlak22)
            .background(if (vurgulu) Brush.horizontalGradient(listOf(Renk.Nane.copy(alpha = 0.08f), Renk.Kart))
                else Brush.horizontalGradient(listOf(Renk.Kart, Renk.Kart)))
            .border(1.dp, if (vurgulu) Renk.Nane.copy(alpha = 0.3f) else Renk.Cizgi3, Yuvarlak22)
            .basinca(0.98f, { acik = true }, stringResource(R.string.arama_afisi)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AfisOnizleme(ad, numara, onizleme, Modifier.size(32.dp, 54.dp), kucuk = true)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.arama_afisi), style = yazi(14.5.sp, 700, Renk.Metin))
            Text(listOfNotNull(turAdi, temaAdi).joinToString(" · "), style = yazi(12.5.sp, 600, if (vurgulu) Renk.Nane else Renk.Soluk),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Ikon(Simge.SAG_OK, Renk.Soluk, 16.dp)
    }

    if (acik) androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = { acik = false },
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Renk.KartOpak, contentColor = Renk.Metin,
    ) {
        Column(Modifier.fillMaxWidth().then(Modifier.navigationBarsPadding()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            Text(stringResource(R.string.arama_afisi), style = yazi(18.sp, 800, Renk.Metin))
            Text(stringResource(R.string.afis_aciklama, ad.substringBefore(' ')), style = yazi(13.sp, 500, Renk.Soluk),
                modifier = Modifier.padding(top = 2.dp))
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val videoMu = afis?.tur == com.erkan.hat.AfisTuru.VIDEO
                AfisOnizleme(ad, numara, onizleme, if (videoMu) Modifier.size(112.dp, 202.dp) else Modifier.size(104.dp, 188.dp),
                    kucuk = false, video = if (videoMu) com.erkan.hat.Afisler.videoDosyasi(numara).takeIf { it.exists() } else null,
                    baslangicMs = afis?.baslangicMs ?: 0)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.afis_arka_plan), style = yazi(12.sp, 600, Renk.Soluk))
                    val tur = afis?.tur
                    AfisCipleri(buildList {
                        add(Triple(stringResource(R.string.varsayilan), tur == null) { yaz(null) })
                        if (rehberFotosu != null) add(Triple(stringResource(R.string.afis_fotograf), tur == com.erkan.hat.AfisTuru.FOTO) {
                            yaz(com.erkan.hat.Afis(com.erkan.hat.AfisTuru.FOTO, afis?.palet ?: 0, afis?.tema))
                        })
                        add(Triple(stringResource(R.string.afis_resim_sec), tur == com.erkan.hat.AfisTuru.RESIM) {
                            sec.launch(androidx.activity.result.PickVisualMediaRequest(
                                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                        })
                        add(Triple(stringResource(R.string.afis_slayt), tur == com.erkan.hat.AfisTuru.SLAYT) {
                            if (tur != com.erkan.hat.AfisTuru.SLAYT) slaytSec.launch(androidx.activity.result.PickVisualMediaRequest(
                                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                        })
                        add(Triple(stringResource(R.string.afis_video), tur == com.erkan.hat.AfisTuru.VIDEO) {
                            if (tur != com.erkan.hat.AfisTuru.VIDEO) videoSecAc()
                        })
                        add(Triple(stringResource(R.string.afis_renk), tur == com.erkan.hat.AfisTuru.RENK) {
                            yaz(com.erkan.hat.Afis(com.erkan.hat.AfisTuru.RENK, afis?.palet ?: 0, afis?.tema))
                        })
                    })
                    if (tur == com.erkan.hat.AfisTuru.SLAYT) SlaytDuzenleyici(numara, afis, ekle = {
                        slaytSec.launch(androidx.activity.result.PickVisualMediaRequest(
                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, sil = { i ->
                        kapsam.launch {
                            val kalan = com.erkan.hat.Afisler.slaytSil(numara, i, afis.adet)
                            yaz(if (kalan == 0) null else afis.copy(adet = kalan))
                        }
                    })
                    if (tur == com.erkan.hat.AfisTuru.VIDEO) VideoKarti(afis.videoAdi, videoBilgisi, videoSecAc)
                    val rehberde = com.erkan.hat.Telefon.kisiBul(numara) != null
                    if (rehberde && tur in setOf(com.erkan.hat.AfisTuru.RESIM, com.erkan.hat.AfisTuru.SLAYT, com.erkan.hat.AfisTuru.VIDEO))
                        Text(stringResource(R.string.afis_rehber_yap), style = yazi(12.5.sp, 750, Renk.Nane),
                            modifier = Modifier.clip(RoundedCornerShape(16.dp)).basinca(0.95f, {
                                if (ctx.checkSelfPermission(android.Manifest.permission.WRITE_CONTACTS) ==
                                    android.content.pm.PackageManager.PERMISSION_GRANTED) rehbereYaz()
                                else yazmaIzni.launch(android.Manifest.permission.WRITE_CONTACTS)
                            }).padding(vertical = 6.dp))
                    if (tur == com.erkan.hat.AfisTuru.RENK) androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        com.erkan.hat.AfisPaletleri.forEachIndexed { i, p ->
                            val secili = afis.palet == i
                            Box(Modifier.size(30.dp).then(if (secili) Modifier.border(2.dp, Renk.Metin, CircleShape) else Modifier)
                                .padding(if (secili) 4.dp else 0.dp).clip(CircleShape)
                                .background(Brush.radialGradient(listOf(Color(p[0]), Color(p[1]), Color(p[2]))))
                                .basinca(0.9f, { yaz(afis.copy(palet = i)) }))
                        }
                    }
                }
            }
            val sure = videoBilgisi?.sureMs ?: 0
            if (afis?.tur == com.erkan.hat.AfisTuru.VIDEO && sure > 0) VideoSecimleri(numara, afis, videoBilgisi!!) { yaz(it) }
            if (afis?.tur == com.erkan.hat.AfisTuru.VIDEO && sure > 0) VideoZilSecenegi(numara, afis) { yaz(it) }
            if (afis != null) {
                Text(stringResource(R.string.afis_animasyon), style = yazi(12.sp, 600, Renk.Soluk),
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                AfisCipleri(buildList {
                    add(Triple(stringResource(R.string.varsayilan), afis.tema == null) { yaz(afis.copy(tema = null)) })
                    GelenArka.entries.filter { it != GelenArka.FOTO }.forEach { t ->
                        add(Triple(stringResource(t.ad), afis.tema == t) { yaz(afis.copy(tema = t)) })
                    }
                })
            }
            Row(Modifier.padding(top = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (afis != null) Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp)).background(Renk.Yuzey2)
                    .basinca(0.97f, { yaz(null); acik = false }, stringResource(R.string.kaldir)), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.kaldir), style = yazi(14.5.sp, 700, Renk.KirmiziAcik))
                }
                Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp)).background(Renk.Nane)
                    .basinca(0.97f, { acik = false }, stringResource(R.string.tamam)), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.tamam), style = yazi(14.5.sp, 800, Renk.NaneKoyu))
                }
            }
        }
    }
}

/** Gelen arama ekranının oranında afiş önizlemesi; [kucuk] satır içi minik hali (yazısız). */
@Composable
internal fun AfisOnizleme(ad: String, numara: String, onizleme: androidx.compose.ui.graphics.ImageBitmap?, modifier: Modifier, kucuk: Boolean,
                         video: java.io.File? = null, baslangicMs: Long = 0) {
    val sekil = RoundedCornerShape(if (kucuk) 9.dp else 20.dp)
    val ilerleme = remember(video) { androidx.compose.runtime.mutableFloatStateOf(0f) }
    Box(modifier.clip(sekil).background(Renk.Yuzey2).border(1.dp, Renk.Cizgi, sekil)) {
        if (onizleme != null) androidx.compose.foundation.Image(onizleme, null, Modifier.matchParentSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        else Box(Modifier.align(Alignment.Center)) { Avatar(ad, if (kucuk) 22.dp else 48.dp, numara = numara) }
        // Video seçiliyse önizleme sessizce oynar: seçili 15 sn, altta ilerleme çizgisi.
        if (!kucuk && video != null) {
            AfisVideosu(video, Modifier.matchParentSize(), baslangicMs, ilerleme)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.3f), 0.35f to Color.Transparent, 0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))))
            Row(Modifier.align(Alignment.TopStart).padding(7.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.55f))
                .padding(start = 6.dp, end = 7.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Renk.Kirmizi))
                Text(stringResource(R.string.afis_video).uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]), style = yazi(10.sp, 800, Color.White))
            }
            Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center) { Ikon(Simge.SESSIZ, Color.White, 12.dp, kalinlik = 2.2f) }
            Text(ad, style = yazi(15.sp, 800, Color.White, (-0.4).sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 6.dp, bottom = 20.dp))
            Box(Modifier.align(Alignment.BottomCenter).padding(start = 10.dp, end = 10.dp, bottom = 9.dp).fillMaxWidth().height(3.dp)
                .clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(ilerleme.floatValue).background(Renk.Nane))
            }
        } else if (!kucuk) {
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.3f), 0.35f to Color.Transparent, 0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))))
            Text(ad, style = yazi(15.sp, 800, Color.White, (-0.4).sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 9.dp, end = 6.dp, bottom = 22.dp))
            Box(Modifier.align(Alignment.BottomCenter).padding(start = 8.dp, end = 8.dp, bottom = 7.dp).fillMaxWidth().height(10.dp)
                .clip(RoundedCornerShape(5.dp)).background(Color.Black.copy(alpha = 0.45f)))
        }
    }
}

@Composable
internal fun AfisCipleri(cipler: List<Triple<String, Boolean, () -> Unit>>) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        cipler.forEach { (ad, secili, tikla) ->
            Text(ad, style = yazi(12.5.sp, 650, if (secili) Renk.Siyah10 else Renk.Metin), maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (secili) Renk.Metin else Renk.Yuzey2)
                    .basinca(0.95f, tikla, ad).padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}

/** Slayt resimleri: küçük kareler, dokununca o resim çıkar; sonda yeni resim ekleme. */
@Composable
private fun SlaytDuzenleyici(numara: String, afis: com.erkan.hat.Afis, ekle: () -> Unit, sil: (Int) -> Unit) {
    val resimler = slaytResimleri(numara, afis, sinir = 200)
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        resimler.forEachIndexed { i, r ->
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).basinca(0.92f, { sil(i) }, stringResource(R.string.kaldir))) {
                androidx.compose.foundation.Image(r, null, Modifier.matchParentSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(14.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center) { Ikon(Simge.KAPAT, Color.White, 9.dp, kalinlik = 3f) }
            }
        }
        if (afis.adet < com.erkan.hat.Afisler.SLAYT_EN_COK) Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp))
            .border(1.dp, Renk.Cizgi, RoundedCornerShape(10.dp)).basinca(0.92f, ekle, stringResource(R.string.afis_slayt_ekle)),
            contentAlignment = Alignment.Center) { Ikon(Simge.ARTI, Renk.Soluk, 18.dp) }
    }
    Text(stringResource(R.string.afis_slayt_ipucu), style = yazi(11.5.sp, 500, Renk.Soluk).copy(lineHeight = 15.sp))
}

/** Seçilen videonun dosya adı (bilinmiyorsa boş). */
internal fun dosyaAdi(c: android.content.Context, uri: android.net.Uri): String = runCatching {
    c.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }
}.getOrNull().orEmpty()

internal fun sureYazisi(ms: Long): String { val sn = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(sn / 60, sn % 60) }

/** Video afişinin bilgi satırı: dosya adı, süre ve boyut; yanında başka video seçmek için "Değiştir". */
@Composable
internal fun VideoKarti(videoAdi: String, bilgi: com.erkan.hat.VideoBilgisi?, degistir: () -> Unit) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey2).padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(videoAdi.ifBlank { stringResource(R.string.afis_video) }, style = yazi(13.sp, 650, Renk.Metin), maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            if (bilgi != null) Text(sureYazisi(bilgi.sureMs) + " · " + android.text.format.Formatter.formatShortFileSize(ctx, bilgi.boyut),
                style = yazi(11.5.sp, 550, Renk.Soluk), modifier = Modifier.padding(top = 2.dp))
        }
        Text(stringResource(R.string.degistir), style = yazi(12.5.sp, 750, Renk.Nane),
            modifier = Modifier.clip(RoundedCornerShape(14.dp)).basinca(0.95f, degistir, stringResource(R.string.degistir))
                .padding(horizontal = 8.dp, vertical = 8.dp))
    }
}

/**
 * Video afişinin altı: hangi 15 saniyenin oynayacağı (film şeridinde sürüklenen pencere) ve kapak karesi
 * (kilit ekranında, pil tasarrufunda ve rehber fotoğrafında kullanılır).
 */
@Composable
internal fun VideoSecimleri(numara: String, afis: com.erkan.hat.Afis, bilgi: com.erkan.hat.VideoBilgisi, yaz: (com.erkan.hat.Afis) -> Unit) {
    val kapsam = rememberCoroutineScope()
    val sure = bilgi.sureMs
    val serit = remember(sure) { (0 until 10).map { sure * (2 * it + 1) / 20 } }
    val kapaklar = remember(sure) { (0..4).map { (sure * it / 4).coerceAtMost((sure - 200).coerceAtLeast(0)) } }
    val kareler by produceState<List<androidx.compose.ui.graphics.ImageBitmap?>>(emptyList(), numara, bilgi) {
        value = com.erkan.hat.Afisler.videoKareleri(numara, serit + kapaklar, 200).map { it?.asImageBitmap() }
    }
    val guncelAfis by androidx.compose.runtime.rememberUpdatedState(afis)
    VideoSecimGorunumu(sure, kareler, afis.baslangicMs, afis.kapakMs, bolumSec = { yaz(guncelAfis.copy(baslangicMs = it)) }) { ms ->
        kapsam.launch { if (com.erkan.hat.Afisler.kapakYap(numara, ms)) yaz(guncelAfis.copy(kapakMs = ms)) }
    }
}

/** Film şeridi ve kapak kareleri; [kareler] önce 10 şerit, sonra 5 kapak karesi. */
@Composable
internal fun VideoSecimGorunumu(sure: Long, kareler: List<androidx.compose.ui.graphics.ImageBitmap?>, baslangicMs: Long, kapakMs: Long,
                                bolumSec: (Long) -> Unit, kapakSec: (Long) -> Unit) {
    val pencere = com.erkan.hat.Afisler.VIDEO_SURE_MS
    val enCok = (sure - pencere).coerceAtLeast(0)
    val serit = remember(sure) { (0 until 10).map { sure * (2 * it + 1) / 20 } }
    val kapaklar = remember(sure) { (0..4).map { (sure * it / 4).coerceAtMost((sure - 200).coerceAtLeast(0)) } }
    val guncelSec by androidx.compose.runtime.rememberUpdatedState(bolumSec)
    var bas by remember(baslangicMs, sure) { androidx.compose.runtime.mutableFloatStateOf(baslangicMs.coerceIn(0, enCok).toFloat()) }
    val sekil = RoundedCornerShape(12.dp)

    Text(stringResource(R.string.afis_video_bolum), style = yazi(12.sp, 600, Renk.Soluk), modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(52.dp).clip(sekil).background(Renk.Yuzey2)
        .then(if (enCok > 0) Modifier.pointerInput(sure) {
            detectHorizontalDragGestures(
                onDragEnd = { guncelSec(bas.toLong()) }) { _, dx ->
                bas = (bas + dx / size.width * sure).coerceIn(0f, enCok.toFloat())
            }
        } else Modifier)) {
        Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            serit.indices.forEach { i ->
                Box(Modifier.weight(1f).fillMaxHeight().background(Renk.Kart)) {
                    kareler.getOrNull(i)?.let { androidx.compose.foundation.Image(it, null, Modifier.matchParentSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                }
            }
        }
        val oran = (pencere.toFloat() / sure).coerceAtMost(1f)
        val pencereEn = maxWidth * oran
        val sol = (maxWidth - pencereEn) * (if (enCok > 0) bas / enCok else 0f)
        // Pencerenin dışı kararır: tam dikdörtgenden yuvarlak pencere çıkarılır, köşelerde açık kalan yer olmaz.
        Box(Modifier.matchParentSize().drawBehind {
            val yaricap = 12.dp.toPx()
            val disi = androidx.compose.ui.graphics.Path().apply { addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height)) }
            val ici = androidx.compose.ui.graphics.Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(sol.toPx(), 0f, (sol + pencereEn).toPx(), size.height,
                    androidx.compose.ui.geometry.CornerRadius(yaricap)))
            }
            drawPath(androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, disi, ici),
                Color.Black.copy(alpha = 0.55f))
        })
        Box(Modifier.offset(x = sol).fillMaxHeight().width(pencereEn).border(3.dp, Renk.Nane, sekil)) {
            if (enCok > 0) listOf(Alignment.CenterStart, Alignment.CenterEnd).forEach { y ->
                Box(Modifier.align(y).padding(horizontal = 4.dp).size(4.dp, 20.dp).clip(RoundedCornerShape(2.dp)).background(Renk.Sayfa))
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text("0:00", style = yazi(11.5.sp, 550, Renk.Soluk))
        Text(if (enCok > 0) stringResource(R.string.afis_video_aralik, sureYazisi(bas.toLong()), sureYazisi(bas.toLong() + pencere), pencere / 1000)
            else stringResource(R.string.afis_video_tamami),
            style = yazi(11.5.sp, 750, Renk.Nane), textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f))
        Text(sureYazisi(sure), style = yazi(11.5.sp, 550, Renk.Soluk))
    }

    Row(Modifier.padding(top = 16.dp, bottom = 8.dp)) {
        Text(stringResource(R.string.afis_video_kapak), style = yazi(12.sp, 600, Renk.Soluk))
        Text(" (" + stringResource(R.string.afis_video_kapak_neden) + ")", style = yazi(12.sp, 500, Renk.Soluk2),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val secili = kapaklar.indices.minByOrNull { kotlin.math.abs(kapaklar[it] - kapakMs) } ?: 0
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        kapaklar.forEachIndexed { i, ms ->
            val ks = RoundedCornerShape(10.dp)
            Box(Modifier.size(46.dp, 70.dp).then(if (i == secili) Modifier.border(2.5.dp, Renk.Nane, RoundedCornerShape(13.dp)).padding(4.dp) else Modifier)
                .clip(ks).background(Renk.Kart).basinca(0.94f, {
                    if (i != secili) kapakSec(ms)
                }, sureYazisi(ms))) {
                kareler.getOrNull(serit.size + i)?.let { androidx.compose.foundation.Image(it, null, Modifier.matchParentSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
            }
        }
    }
}

/** Kişiye özel videoda: videonun sesi (seçili bölüm) kişinin zil sesi olsun. */
@Composable
internal fun VideoZilSecenegi(numara: String, afis: com.erkan.hat.Afis, yaz: (com.erkan.hat.Afis) -> Unit) {
    val durum = com.erkan.hat.VideoZili.durumlar[com.erkan.hat.numaraAnahtari(numara)]
    Text(stringResource(R.string.video_zil_bolum), style = yazi(12.sp, 600, Renk.Soluk),
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
    Anahtar(stringResource(R.string.video_zil), stringResource(R.string.video_zil_aciklama), afis.zilSesi) {
        com.erkan.hat.VideoZili.durumlar.remove(com.erkan.hat.numaraAnahtari(numara))
        yaz(afis.copy(zilSesi = it))
    }
    val not = when (durum) {
        com.erkan.hat.VideoZili.Durum.HAZIRLANIYOR -> R.string.video_zil_hazirlaniyor
        com.erkan.hat.VideoZili.Durum.SES_YOK -> R.string.video_zil_ses_yok
        com.erkan.hat.VideoZili.Durum.IZIN_YOK -> R.string.video_zil_izin_yok
        com.erkan.hat.VideoZili.Durum.KISI_YOK -> R.string.video_zil_kisi_yok
        com.erkan.hat.VideoZili.Durum.HATA -> R.string.video_zil_hata
        null -> null
    }
    if (not != null) Text(stringResource(not), style = yazi(12.sp, 600,
        if (durum == com.erkan.hat.VideoZili.Durum.HAZIRLANIYOR) Renk.Soluk else Renk.Sari),
        modifier = Modifier.padding(top = 6.dp))
}

/**
 * Video seçimi: önce nereden seçileceğini soran küçük pencere. Galeri, Android'in fotoğraf seçicisidir ve yalnız medya
 * kitaplığındaki videoları gösterir; Dosyalar, İndirilenler dahil her klasörü açar (galeride görünmeyen videolar için).
 * Dönen işlev pencereyi açar.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun rememberVideoSecici(sonuc: (android.net.Uri) -> Unit): () -> Unit {
    var acik by remember { androidx.compose.runtime.mutableStateOf(false) }
    val guncelSonuc by androidx.compose.runtime.rememberUpdatedState(sonuc)
    val galeri = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) guncelSonuc(uri) }
    val dosyalar = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) guncelSonuc(uri) }
    if (acik) androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = { acik = false },
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Renk.KartOpak, contentColor = Renk.Metin,
    ) {
        VideoKaynaklari(galeri = {
            acik = false
            galeri.launch(androidx.activity.result.PickVisualMediaRequest(
                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.VideoOnly))
        }, dosyalar = {
            acik = false
            runCatching { dosyalar.launch(arrayOf("video/*")) }
        })
    }
    return { acik = true }
}

/** Video kaynağı seçenekleri: Galeri ve Dosyalar. */
@Composable
internal fun VideoKaynaklari(galeri: () -> Unit, dosyalar: () -> Unit) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
        Text(stringResource(R.string.video_kaynak_baslik), style = yazi(18.sp, 800, Renk.Metin))
        Spacer(Modifier.height(12.dp))
        listOf(
            Triple("M4 5h16v14H4z M4 15l4-4 5 5 3-3 4 4 M15 9h.01", R.string.video_kaynak_galeri, R.string.video_kaynak_galeri_aciklama) to galeri,
            Triple("M3 6h7l2 2h9v11H3z", R.string.video_kaynak_dosyalar, R.string.video_kaynak_dosyalar_aciklama) to dosyalar,
        ).forEach { (bilgi, tikla) ->
            val (simge, ad, aciklama) = bilgi
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(Renk.Yuzey2)
                .basinca(0.97f, tikla, stringResource(ad)).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Renk.Nane.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center) { Ikon(simge, Renk.Nane, 20.dp) }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(ad), style = yazi(15.sp, 700, Renk.Metin))
                    Text(stringResource(aciklama), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 16.sp),
                        modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

/** Kişiye özel zil sesi (rehbere yazılır) ve "sessizdeyken de çalsın". */
@Composable
private fun ZilBolumu(numara: String, kisiId: Long) {
    if (numara.isBlank()) return
    val ctx = LocalContext.current
    var yenile by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val zil = remember(kisiId, yenile) { if (kisiId > 0) com.erkan.hat.KisiZili.oku(ctx, kisiId) else null }
    val zilAdi = remember(zil) { com.erkan.hat.KisiZili.ad(ctx, zil) } ?: stringResource(R.string.zil_varsayilan)
    val secici = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = r.data?.getParcelableExtra<android.net.Uri>(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            com.erkan.hat.KisiZili.yaz(ctx, kisiId, uri)
            yenile++
        }
    }
    val zilSurum = com.erkan.hat.ZilAyarlari.surum.collectAsState().value
    val sessizde = remember(numara, zilSurum) { com.erkan.hat.ZilAyarlari.sessizdeCalsin(numara) }
    Text(stringResource(R.string.zil_baslik).uppercase(), style = BolumBasligi,
        modifier = Modifier.padding(top = 28.dp, start = 22.dp, end = 22.dp, bottom = 8.dp))
    Column(Modifier.padding(horizontal = 18.dp).clip(Yuvarlak22).background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak22)) {
        // Zil sesi yalnız rehberdeki kişide seçilebilir (Android onu kişi kaydında tutar).
        if (kisiId > 0) {
            Row(Modifier.fillMaxWidth().basinca(0.98f, {
                    val i = android.content.Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_RINGTONE)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, zil)
                    runCatching { secici.launch(i) }
                }).padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.zil_sesi), style = yazi(15.sp, 700))
                    Text(zilAdi, style = yazi(12.5.sp, 500, Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Ikon(Simge.SAG_OK, Renk.Soluk, 16.dp)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi3))
        }
        Box(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            Anahtar(stringResource(R.string.sessizde_calsin), stringResource(R.string.sessizde_calsin_aciklama), sessizde) {
                com.erkan.hat.ZilAyarlari.sessizdeCalsinYaz(numara, it)
            }
        }
    }
}
