package com.erkan.hat.ui

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.preferredFrameRate
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erkan.hat.GecmisSayfasi
import com.erkan.hat.Kayit
import com.erkan.hat.KayitTuru
import com.erkan.hat.R
import com.erkan.hat.Telefon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Başlığın üstündeki satır: hat hazırsa yeşil nokta ve operatör adı, varsayılan değilse uyarı. */
@Composable
fun HatSatiri(hazir: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SabitNokta(if (hazir) Renk.Nane else Renk.Sari)
        Text(if (hazir) hatEtiketi() else stringResource(R.string.varsayilan_hayir), style = yazi(12.sp, 600, Renk.Soluk, 0.24.sp))
    }
}

/** Boş arama kutusunun sağındaki mikrofon: söylenen ad ya da numara kutuya yazılır. Ses tanıma yoksa çizilmez, false döner. */
@Composable
private fun SesliAramaDugmesi(soylendi: (String) -> Unit): Boolean {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val taniniyor = remember(ctx) { com.erkan.hat.SesliArama.varMi(ctx) }
    if (!taniniyor || androidx.activity.compose.LocalActivityResultRegistryOwner.current == null) return false
    val pencere = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { sonuc ->
        com.erkan.hat.SesliArama.sec(com.erkan.hat.SesliArama.sonuclar(sonuc.data), Telefon.rehber.value, Telefon.kisiEkleri.value)?.let(soylendi)
    }
    val dil = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].toLanguageTag()
    val istek = stringResource(R.string.ara_ipucu)
    Box(Modifier.size(40.dp).clip(CircleShape).basinca(0.9f, { runCatching { pencere.launch(com.erkan.hat.SesliArama.niyet(dil, istek)) } },
        stringResource(R.string.sesli_ara)), contentAlignment = Alignment.Center) { Ikon(Simge.MIKROFON, Renk.Nane, 20.dp, kalinlik = 2.2f) }
    return true
}

/** Arama kutularının klavyesi: kişi adları sözlükteki sözcüklere çevrilmesin diye otomatik düzeltme kapalı. */
internal val AramaKlavyesi = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.None,
    autoCorrectEnabled = false, imeAction = ImeAction.Search)

/**
 * Arama kutusu. Kendiliğinden odak almaz (açılışta klavye çıkmasın): yalnız dokununca yazılabilir olur.
 * Uygulama arka plana gidince [AramaTemizligi] artar ve kutu boşaltılır; doluyken sağda temizleme düğmesi durur.
 */
@Composable
fun AramaKutusu(deger: String, degis: (String) -> Unit, modifier: Modifier = Modifier) {
    val odak = remember { FocusRequester() }
    val odakYoneticisi = LocalFocusManager.current
    var etkin by remember { mutableStateOf(false) }
    val temizlik = AramaTemizligi.intValue
    var gorulenTemizlik by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(temizlik) }
    LaunchedEffect(temizlik) {
        if (temizlik != gorulenTemizlik) {
            gorulenTemizlik = temizlik
            if (deger.isNotEmpty()) degis("")
            if (etkin) { etkin = false; odakYoneticisi.clearFocus() }
        }
    }
    val klavye = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(etkin) {
        if (etkin) {
            kotlinx.coroutines.delay(16) // canFocus güncellendikten sonraki karede
            runCatching { odak.requestFocus() }
            klavye?.show()
        }
    }
    Row(
        modifier.fillMaxWidth().height(48.dp).clip(Yuvarlak16).background(Renk.YuzeyCam)
            .border(1.dp, Renk.Cizgi2, Yuvarlak16)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (etkin) runCatching { odak.requestFocus() } else etkin = true
            }
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Ikon(Simge.ARA, Renk.Soluk, 18.dp)
        Box(Modifier.weight(1f)) {
            if (deger.isEmpty()) Text(stringResource(R.string.ara_ipucu), style = yazi(15.sp, 500, Renk.Soluk))
            BasicTextField(deger, degis, singleLine = true, textStyle = yazi(15.sp, 500, Renk.Metin),
                cursorBrush = SolidColor(Renk.Nane),
                keyboardOptions = AramaKlavyesi,
                keyboardActions = KeyboardActions(onSearch = { odakYoneticisi.clearFocus() }),
                modifier = Modifier.fillMaxWidth().focusRequester(odak)
                    .focusProperties { canFocus = etkin }
                    .onFocusChanged { if (!it.isFocused && etkin && deger.isEmpty()) etkin = false })
            // Odak kapalıyken metin alanı dokunuşu yutar; bu katman dokunuşu alıp kutuyu yazılabilir yapar.
            if (!etkin) Box(Modifier.matchParentSize().clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null) { etkin = true })
        }
        if (deger.isNotEmpty()) Box(
            Modifier.size(40.dp).clip(CircleShape).clickable { degis(""); etkin = false; odakYoneticisi.clearFocus() },
            contentAlignment = Alignment.Center
        ) { Ikon(Simge.KAPAT, Renk.Soluk, 18.dp, kalinlik = 2.4f) }
        else if (!SesliAramaDugmesi { soz -> gorulenTemizlik = AramaTemizligi.intValue; degis(soz) }) Spacer(Modifier.width(10.dp))
    }
}

/** Uygulama arka plana her gidişte artar; arama kutuları bunu görünce boşalır. */
val AramaTemizligi = androidx.compose.runtime.mutableIntStateOf(0)

@Composable
fun EksikIzinSeridi(tikla: () -> Unit) {
    // Hangi iznin eksik olduğu adıyla yazılır; bildirim ve tam ekran izni doğrudan sistem ayarında açılır.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val eksik = eksikIzin(ctx) ?: return
    Row(
        Modifier.padding(horizontal = 22.dp).fillMaxWidth().clip(Yuvarlak16).background(Renk.Sari.copy(alpha = 0.12f))
            .border(1.dp, Renk.Sari.copy(alpha = 0.28f), Yuvarlak16)
            .clickable { if (!eksikIzniSistemdeAc(ctx, eksik)) tikla() }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Ikon(Simge.UYARI, Renk.Sari, 18.dp)
        Text(stringResource(eksik.metin), style = yazi(13.sp, 700, Renk.Sari), modifier = Modifier.weight(1f))
        Text(stringResource(R.string.izin_ver), style = yazi(13.sp, 800, Renk.Metin))
    }
}

private fun gun(z: Long) = Instant.ofEpochMilli(z).atZone(ZoneId.systemDefault()).toLocalDate()

private data class Grup(val gun: String, val kayitlar: List<Kayit>)

@Composable
private fun gunAdi(zaman: Long): String {
    val g = Instant.ofEpochMilli(zaman).atZone(ZoneId.systemDefault()).toLocalDate()
    val bugun = LocalDate.now()
    return when (g) {
        bugun -> stringResource(R.string.bugun)
        bugun.minusDays(1) -> stringResource(R.string.dun)
        else -> g.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
    }
}

private val saatBicimi = DateTimeFormatter.ofPattern("HH:mm")
fun saat(zaman: Long): String = Instant.ofEpochMilli(zaman).atZone(ZoneId.systemDefault()).format(saatBicimi)

@Composable
fun turAdi(t: KayitTuru) = stringResource(when (t) {
    KayitTuru.GELEN -> R.string.gelen
    KayitTuru.GIDEN -> R.string.giden
    KayitTuru.CEVAPSIZ -> R.string.cevapsiz
    KayitTuru.REDDEDILEN -> R.string.reddedilen
    KayitTuru.ENGELLI -> R.string.engelli_aradi
})

@Composable
fun TurSimgesi(t: KayitTuru, boyut: androidx.compose.ui.unit.Dp = 14.dp) = when (t) {
    KayitTuru.GELEN -> Ikon(Simge.GELEN_OK, Renk.Nane, boyut, kalinlik = 2.2f)
    KayitTuru.GIDEN -> Ikon(Simge.GIDEN_OK, Renk.Mavi, boyut, kalinlik = 2.2f)
    KayitTuru.CEVAPSIZ, KayitTuru.REDDEDILEN -> Ikon(Simge.CEVAPSIZ_OK, Renk.Rozet, boyut, kalinlik = 2.2f)
    KayitTuru.ENGELLI -> Ikon(Simge.ENGEL, Renk.Soluk, boyut, kalinlik = 2.2f)
}

@Composable
@OptIn(ExperimentalComposeUiApi::class)
fun AramalarEkrani(
    gecmis: List<Kayit>, rehber: List<com.erkan.hat.Kisi>, hazir: Boolean, eksikIzin: Boolean,
    sadeceCevapsiz: Boolean, filtreDegistir: (Boolean) -> Unit, arama: String, aramaDegistir: (String) -> Unit,
    kisiAc: (String) -> Unit, ayarlarAc: () -> Unit,
    /** Fold iç ekranda sağda açık olan kişi; listede vurgulanır. */
    seciliNumara: String? = null,
) {
    val liste = rememberLazyListState()
    val gorunum = Gorunum.liste(ListeTuru.ARAMALAR)
    // Kira Takip yüklüyse listedeki numaraların kiracı adı topluca sorulur (yalnız bellekte; Kira'da ayar kapalıysa boş).
    val kiraCtx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(gecmis) {
        val numaralar = gecmis.asSequence().take(300).map { it.numara }.filter { it.isNotBlank() }.toList()
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.erkan.hat.KiraTakip.adlariSor(kiraCtx, numaralar)
            com.erkan.hat.FolioBaglantisi.adlariSor(kiraCtx, numaralar)
        }
    }
    val cevapsizSayi = remember(gecmis) {
        val bugun = LocalDate.now()
        gecmis.count { it.tur == KayitTuru.CEVAPSIZ &&
            Instant.ofEpochMilli(it.zaman).atZone(ZoneId.systemDefault()).toLocalDate() == bugun }
    }
    var gecmisIzni by remember { mutableStateOf(Telefon.gecmisIzniVar()) }
    LifecycleResumeEffect(Unit) {
        gecmisIzni = Telefon.gecmisIzniVar()
        onPauseOrDispose { }
    }
    val sorgu = arama.trim()
    val araniyor = sorgu.isNotEmpty()
    var sayfa by remember(sorgu, rehber, gecmis, sadeceCevapsiz, gecmisIzni) { mutableStateOf(GecmisSayfasi(emptyList())) }
    var yukleniyor by remember(sorgu, rehber, gecmis, sadeceCevapsiz, gecmisIzni) { mutableStateOf(araniyor && gecmisIzni) }
    var hata by remember(sorgu, rehber, gecmis, sadeceCevapsiz, gecmisIzni) { mutableStateOf(false) }
    var sayfaIstegi by remember(sorgu, rehber, gecmis, sadeceCevapsiz, gecmisIzni) { mutableIntStateOf(0) }
    LaunchedEffect(sorgu, rehber, gecmis, sadeceCevapsiz, gecmisIzni, sayfaIstegi) {
        if (!araniyor || !gecmisIzni) return@LaunchedEffect
        yukleniyor = true
        hata = false
        try {
            if (sayfaIstegi == 0) delay(250)
            val yeni = Telefon.gecmisAra(sorgu, rehber, sadeceCevapsiz, sayfa.devam)
            coroutineContext.ensureActive()
            sayfa = yeni.copy(kayitlar = (sayfa.kayitlar + yeni.kayitlar).distinctBy { it.kimlik })
        } catch (iptal: CancellationException) {
            throw iptal
        } catch (_: SecurityException) {
            gecmisIzni = false
        } catch (_: Exception) {
            hata = true
        } finally {
            yukleniyor = false
        }
    }
    val gosterilen = when {
        !gecmisIzni -> emptyList()
        araniyor -> sayfa.kayitlar
        else -> gecmis
    }
    // Kaydırılarak silinen (geri alınabilir) kayıtlar listede görünmez.
    // Çift hatta SIM filtresi: null hepsi, değilse o hattın kayıtları.
    val hatlar by com.erkan.hat.Hatlar.liste.collectAsState()
    var simFiltre by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    // Zaman filtresi: 0 hepsi, 1 bugün, 7 / 30 son günler.
    var gunFiltre by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    val gorunur by remember(gosterilen, simFiltre, gunFiltre) { androidx.compose.runtime.derivedStateOf {
        val sinir = when (gunFiltre) {
            0 -> Long.MIN_VALUE
            1 -> LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            else -> System.currentTimeMillis() - gunFiltre * 86_400_000L
        }
        gosterilen.filter { !KayitSilme.gizliMi(it) && (simFiltre == null || it.hat == simFiltre) && it.zaman >= sinir }
    } }
    // Geri aranan ya da sonra konuşulan cevapsızlar kırmızı kalmaz (bütün geçmişe bakılır, günler arası da).
    val temaslar = remember(gecmis) { com.erkan.hat.sonTemaslar(gecmis) }
    val gruplar = remember(gorunur, sadeceCevapsiz) {
        gorunur.asSequence().filter { !sadeceCevapsiz || it.tur == KayitTuru.CEVAPSIZ }
            .groupBy { gun(it.zaman) }.mapValues { (_, kayitlar) ->
                // Aynı gün aynı kişiyle bütün aramalar tek satır (arada başka kişi olsa da; tür fark etmez). Satır o
                // kişinin günün en son aramasının yerinde durur ve içindeki bütün kayıtları taşır.
                val birlesik = ArrayList<Pair<Kayit, MutableList<Kayit>>>()
                val satirIndeksi = HashMap<String, Int>()
                for (kayit in kayitlar) {
                    val anahtar = com.erkan.hat.numaraAnahtari(kayit.numara)
                    val i = if (anahtar.isNotBlank()) satirIndeksi[anahtar] else null
                    if (i != null) birlesik[i].second.add(kayit)
                    else {
                        if (anahtar.isNotBlank()) satirIndeksi[anahtar] = birlesik.size
                        birlesik.add(kayit to mutableListOf(kayit))
                    }
                }
                birlesik
            }
    }
    val sikliklar = remember(rehber, gecmis) { com.erkan.hat.AkilliArama.sikliklar(rehber, gecmis) }
    val ekler by Telefon.kisiEkleri.collectAsStateWithLifecycle()
    val kisiEslesmeleri = remember(sorgu, rehber, sikliklar, ekler) {
        if (!araniyor) emptyList() else com.erkan.hat.AkilliArama.kisileriSirala(sorgu, rehber, sikliklar, ekler)
    }
    var tumKisiler by remember(sorgu) { mutableStateOf(false) }
    val kisiOnerileri = if (tumKisiler) kisiEslesmeleri else kisiEslesmeleri.take(6)

    val (baslikSolma, kucukBaslik) = liste.baslikDurumu()
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize().background(Renk.Sayfa)
        .semantics { testTagsAsResourceId = true }.testTag("hat_arama_gecmisi").then(
        if (liste.isScrollInProgress) Modifier.preferredFrameRate(FrameRateCategory.High) else Modifier
    ), state = liste, contentPadding = PaddingValues(bottom = AltBosluk + 60.dp)) {
        item(key = "baslik") {
            // One UI: ekranın üst kısmında büyük başlık ve günün özeti; kaydırınca üst çubuğa küçülür.
            BuyukBaslik(stringResource(R.string.sekme_aramalar), solma = baslikSolma, ust = { HatSatiri(hazir) }, sag = {
                // İstatistik: dönem özeti, hat dakikaları, CSV.
                Box(Modifier.size(40.dp).clip(CircleShape).background(Renk.Kart)
                    .basinca(0.9f, { com.erkan.hat.MainActivity.istatistikAcik.value = true }, stringResource(R.string.ist_baslik)),
                    contentAlignment = Alignment.Center) { Ikon("M5 20V10 M12 20V4 M19 20v-7", Renk.Metin2, 19.dp, kalinlik = 2.4f) }
            }, ozet = {
                if (cevapsizSayi > 0) Text(stringResource(R.string.bugun_cevapsiz, cevapsizSayi), style = yazi(14.sp, 700, Renk.KirmiziAcik))
                else Text(stringResource(R.string.bugun_cevapsiz_yok), style = yazi(14.sp, 600, Renk.Soluk))
            })
        }
        item(key = "guncelleme") { GuncellemeKarti() }
        if (eksikIzin) item { Spacer(Modifier.height(16.dp)); EksikIzinSeridi(ayarlarAc) }
        item {
            AramaKutusu(arama, aramaDegistir, Modifier.padding(top = 20.dp, start = 22.dp, end = 22.dp).yuksel(50))
        }
        if (kisiOnerileri.isNotEmpty()) {
            item { Text(stringResource(R.string.rehber).uppercase(), style = BolumBasligi,
                modifier = Modifier.padding(start = 22.dp, top = 22.dp, bottom = 4.dp)) }
            items(kisiOnerileri, key = { "r${it.kisiId}-${it.numara}" }) { k ->
                Row(Modifier.fillMaxWidth().clickable { kisiAc(k.numara) }.heightIn(min = 48.dp)
                    .padding(horizontal = 22.dp, vertical = gorunum.dikeyBosluk),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Avatar(k.ad, gorunum.avatarBoyutu, numara = k.numara)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(k.ad, style = gorunum.adStili(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(numaraBicimi(k.numara), ekler[k.kisiId]).joinToString(" · "), style = gorunum.ayrintiStili(),
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (kisiEslesmeleri.size > kisiOnerileri.size) item(key = "kisi-devam") {
                Text(stringResource(R.string.arama_kisi_daha, kisiEslesmeleri.size - kisiOnerileri.size), style = yazi(14.sp, 700, Renk.Nane),
                    modifier = Modifier.fillMaxWidth().clickable { tumKisiler = true }.heightIn(min = 48.dp)
                        .padding(horizontal = 22.dp, vertical = 14.dp))
            }
        }
        item {
            // Geciken ve bugünkü geri dönüş görevleri (yoksa hiç görünmez).
            GeriDonuslerBolumu(ara = { n -> Telefon.ara(n) }, kisiAc = kisiAc,
                modifier = Modifier.padding(top = 18.dp, start = 18.dp, end = 18.dp))
            // Kaydedilmiş görünümler: filtre birleşimi bir dokunuşla.
            GorunumCipleri(sadeceCevapsiz, simFiltre, gunFiltre, hatAdi = { k -> hatlar.firstOrNull { it.kimlik == k }?.ad },
                uygula = { g -> filtreDegistir(g.cevapsiz); simFiltre = g.hat; gunFiltre = g.gun },
                modifier = Modifier.padding(top = 18.dp, start = 22.dp, end = 22.dp))
            Row(
                Modifier.padding(top = 12.dp, start = 22.dp, end = 22.dp, bottom = 6.dp).fillMaxWidth().yuksel(200),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.gecmis).uppercase(), style = BolumBasligi, modifier = Modifier.weight(1f))
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(Renk.YuzeyCam)
                        .border(1.dp, Renk.Cizgi2, RoundedCornerShape(12.dp)).padding(3.dp)
                ) {
                    Segment(stringResource(R.string.tumu), !sadeceCevapsiz, Renk.Basili, Renk.Metin) { filtreDegistir(false) }
                    Segment(stringResource(R.string.cevapsiz) + if (cevapsizSayi > 0) " · $cevapsizSayi" else "",
                        sadeceCevapsiz, Color(0xFF3A1416), Renk.KirmiziAcik) { filtreDegistir(true) }
                }
            }
            Row(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 4.dp).fillMaxWidth()
                .horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to stringResource(R.string.her_zaman_zaman), 1 to stringResource(R.string.bugun),
                    7 to stringResource(R.string.son_gun, 7), 30 to stringResource(R.string.son_gun, 30)).forEach { (g, ad) ->
                    Segment(ad, gunFiltre == g, Renk.Basili, Renk.Metin) { gunFiltre = g }
                }
            }
            if (hatlar.size >= 2) Row(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 4.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Segment(stringResource(R.string.tum_hatlar), simFiltre == null, Renk.Basili, Renk.Metin) { simFiltre = null }
                hatlar.forEach { h ->
                    Segment("● " + h.ad, simFiltre == h.kimlik, Color(h.renk).copy(alpha = 0.22f), Color(h.renk)) {
                        simFiltre = if (simFiltre == h.kimlik) null else h.kimlik
                    }
                }
            }
        }
        val durum = when {
            !gecmisIzni -> R.string.gecmis_izni_eksik
            hata -> R.string.gecmis_arama_hatasi
            yukleniyor -> R.string.gecmis_araniyor
            gruplar.isEmpty() && araniyor -> R.string.gecmis_sonuc_yok
            gruplar.isEmpty() -> R.string.gecmis_bos
            else -> null
        }
        // Açık kalmış süzgeç aramada sonuçları gizlemesin: ne olduğu yazılır, bir dokunuşla bütün geçmişte aranır.
        if (araniyor && gecmisIzni && (sadeceCevapsiz || simFiltre != null || gunFiltre != 0)) item(key = "suzgec-acik") {
            Text(stringResource(R.string.arama_suzgec_acik), style = yazi(14.sp, 700, Renk.Nane),
                modifier = Modifier.fillMaxWidth().clickable { filtreDegistir(false); simFiltre = null; gunFiltre = 0 }
                    .heightIn(min = 48.dp).padding(horizontal = 22.dp, vertical = 14.dp))
        }
        if (durum != null) item(key = "gecmis-durum") {
            Text(stringResource(durum), style = yazi(14.sp, 600, Renk.Soluk2),
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp))
        }
        gruplar.forEach { (gun, satirlar) ->
            item(key = "g$gun") {
                Text(gunAdi(satirlar.first().first.zaman).uppercase(java.util.Locale.forLanguageTag("tr")), style = BolumBasligi,
                    modifier = Modifier.padding(start = 26.dp, top = 18.dp, bottom = 8.dp))
            }
            itemsIndexed(satirlar, key = { i, satir -> satir.first.kimlik ?: "onsuz-$gun-$i" }) { sira, (k, uyeler) ->
                // Gün gün gruplanmış yuvarlak kart: ilk ve son satırın köşeleri yuvarlak, aralarda ince çizgi.
                // Sola kaydırma sayfa değiştirir; silme uzun basınca açılan menüden.
                val sekil = kartSekli(sira == 0, sira == satirlar.lastIndex)
                Box(Modifier.animateItem().padding(horizontal = 12.dp).clip(sekil).background(Renk.Kart)) {
                    if (sira > 0) Box(Modifier.padding(start = 16.dp + gorunum.avatarBoyutu + 14.dp).fillMaxWidth().height(1.dp)
                        .background(Renk.Cizgi3))
                    var menu by remember { mutableStateOf(false) }
                    AramaSatiri(k, uyeler, temaslar, gorunum, (250 + 50 * sira).coerceAtMost(900),
                        secili = seciliNumara != null && k.numara.isNotBlank() && com.erkan.hat.ayniNumara(k.numara, seciliNumara),
                        uzunBas = { menu = true }) { kisiAc(k.numara) }
                    var kiraFormu by remember { mutableStateOf<com.erkan.hat.KiraSonu?>(null) }
                    val kiraAdlari by com.erkan.hat.KiraTakip.adlar.collectAsStateWithLifecycle()
                    val kiraKarti = k.numara.takeIf { it.isNotBlank() }?.let { kiraAdlari[com.erkan.hat.numaraAnahtari(it)] }
                    SatirMenusu(menu, { menu = false }, k.numara.takeIf { it.isNotBlank() }, uyeler.size,
                        kisiAc = { kisiAc(k.numara) }, sil = { KayitSilme.sil(uyeler.toList()) },
                        kiraNotAc = kiraKarti?.let { kart -> { kiraFormu = kiraSonuKayittan(kart, k) } })
                    kiraFormu?.let { f -> KiraNotPenceresi(f) { kiraFormu = null } }
                }
            }
        }
        if (araniyor && gecmisIzni && !yukleniyor && (sayfa.devam != null || hata)) {
            item(key = "gecmis-devam") {
                Text(stringResource(if (hata) R.string.gecmis_tekrar_dene else R.string.gecmis_daha_eski),
                    style = yazi(15.sp, 700, Renk.Nane), modifier = Modifier.fillMaxWidth().clickable { sayfaIstegi++ }
                        .heightIn(min = 48.dp).padding(horizontal = 22.dp, vertical = 14.dp))
            }
        }
    }
    KucukBaslik(kucukBaslik, stringResource(R.string.sekme_aramalar), Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun Segment(ad: String, secili: Boolean, seciliZemin: Color, seciliYazi: Color, tikla: () -> Unit) {
    val z by animateColorAsState(if (secili) seciliZemin else Color.Transparent, tween(250), label = "z")
    val y by animateColorAsState(if (secili) seciliYazi else Renk.Soluk, tween(250), label = "y")
    Box(
        Modifier.height(32.dp).clip(RoundedCornerShape(9.dp)).background(z).clickable(onClick = tikla)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(ad, style = yazi(12.sp, 700, y)) }
}

@Composable
private fun AramaSatiri(
    k: Kayit, uyeler: List<Kayit>, temaslar: Map<String, Long>, gorunum: ListeGorunumu, gecikme: Int, secili: Boolean = false,
    uzunBas: () -> Unit, tikla: () -> Unit,
) {
    val dokunma = androidx.compose.ui.platform.LocalHapticFeedback.current
    val kiraAdlari by com.erkan.hat.KiraTakip.adlar.collectAsStateWithLifecycle()
    val kiraKarti = if (k.ad.isBlank() && k.numara.isNotBlank()) kiraAdlari[com.erkan.hat.numaraAnahtari(k.numara)] else null
    val folioAdlari by com.erkan.hat.FolioBaglantisi.adlar.collectAsStateWithLifecycle()
    val folioKarti = if (k.ad.isBlank() && k.numara.isNotBlank() && kiraKarti == null) folioAdlari[com.erkan.hat.numaraAnahtari(k.numara)] else null
    // Rehber değişince (ör. numara yeni kaydedildi) satır da yenilensin: ad rehber akışına bağlı okunur.
    val rehber by com.erkan.hat.Telefon.rehber.collectAsStateWithLifecycle()
    val kayitliAd = remember(rehber, k.numara) { if (k.numara.isBlank()) null else com.erkan.hat.Telefon.kisiAdi(k.numara) }
    val ad = k.ad.ifBlank { kayitliAd ?: kiraKarti?.ad?.takeIf { it.isNotBlank() } ?: folioKarti?.ad?.takeIf { it.isNotBlank() }
        ?: k.numara.ifBlank { stringResource(R.string.bilinmeyen) } }
    val cevapsizVar = uyeler.any { com.erkan.hat.donulmemisCevapsiz(it, temaslar) }
    val tekTur = uyeler.all { it.tur == k.tur }
    val toplamSure = uyeler.sumOf { it.sure }
    // Tek arama: "Giden · 7 sn"; hepsi aynı tür: "Cevapsız · 2 kez"; karışık: "3 arama · 12 dk".
    val kayitsiz = k.ad.isBlank() && k.numara.isNotBlank() && kayitliAd == null
    val onEtiket = listOfNotNull(kayitEtiketi(k),
        if (kiraKarti != null) stringResource(R.string.kira_kiraci)
        else if (folioKarti != null && kayitliAd == null) stringResource(R.string.folio_muvekkil)
        else if (kayitsiz) numaraBilgisiYazisi(k.numara) else null)
    val tumMeta = when {
        uyeler.size == 1 -> turAdi(k.tur) + (if (k.tur != KayitTuru.CEVAPSIZ && k.sure > 0) " · " + sureMetni(k.sure) else "")
        tekTur -> turAdi(k.tur) + " · " + stringResource(R.string.kez, uyeler.size) +
            (if (toplamSure > 0) " · " + sureMetni(toplamSure) else "")
        else -> stringResource(R.string.arama_sayisi_kisa, uyeler.size) + (if (toplamSure > 0) " · " + sureMetni(toplamSure) else "")
    }
    val meta = (onEtiket + tumMeta).joinToString(" · ")
    val sekil = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().then(if (secili) Modifier.background(Renk.Nane.copy(alpha = 0.10f)) else Modifier)
            .combinedClickable(onClick = tikla, onLongClick = {
                dokunma.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); uzunBas()
            }).heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = gorunum.dikeyBosluk + 2.dp)
            .yuksel(gecikme, sureMs = 450),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Avatar(ad, gorunum.avatarBoyutu, numara = k.numara)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(ad, style = gorunum.adStili(if (cevapsizVar) Renk.KirmiziAcik else Renk.Metin),
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                // Her aramanın küçük tür simgesi (en yeniden eskiye, en çok dört); fazlası "+n".
                HatRozeti(k.hat, Modifier.padding(end = 3.dp))
                uyeler.take(4).forEach { TurSimgesi(it.tur) }
                if (uyeler.size > 4) Text("+${uyeler.size - 4}", style = gorunum.ayrintiStili())
                Text(meta, style = gorunum.ayrintiStili(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 3.dp))
            }
        }
        Text(saat(k.zaman), style = gorunum.ayrintiStili(Renk.Soluk))
    }
}

/** Aramalar satırına uzun basınca: ara, kişiyi aç ve (kırmızı, en altta) kaydı sil. */
@Composable
private fun SatirMenusu(acik: Boolean, kapat: () -> Unit, numara: String?, adet: Int, kisiAc: () -> Unit, sil: () -> Unit,
    kiraNotAc: (() -> Unit)? = null) {
    androidx.compose.material3.DropdownMenu(acik, kapat, containerColor = Renk.Yuzey2,
        offset = androidx.compose.ui.unit.DpOffset(72.dp, 0.dp)) {
        if (numara != null) androidx.compose.material3.DropdownMenuItem(
            text = { Text(stringResource(R.string.ara), style = yazi(15.sp, 600)) },
            leadingIcon = { Ikon(Simge.TELEFON, Renk.Nane, 18.dp, dolu = true) },
            onClick = { kapat(); Telefon.ara(numara) })
        if (numara != null) NumaraMenuOgeleri(numara, kapat)
        androidx.compose.material3.DropdownMenuItem(
            text = { Text(stringResource(R.string.kisiyi_ac), style = yazi(15.sp, 600)) },
            leadingIcon = { Ikon(Simge.KISI, Renk.Metin, 18.dp, kalinlik = 2.2f) },
            onClick = { kapat(); kisiAc() })
        // Engelle / engeli kaldır: Android'in sistem engel listesine yazar (Samsung ayarlarıyla ortak).
        if (numara != null) {
            val engelliler by Telefon.engelli.collectAsStateWithLifecycle()
            val engelli = engelliler.any { com.erkan.hat.ayniNumara(it, numara) }
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(stringResource(if (engelli) R.string.engeli_kaldir else R.string.engelle), style = yazi(15.sp, 600)) },
                leadingIcon = { Ikon(Simge.ENGEL, if (engelli) Renk.Metin else Renk.KirmiziAcik, 18.dp, kalinlik = 2.2f) },
                onClick = { kapat(); Telefon.engelDegistir(numara) })
            // Spam işareti: yalnız rehberde olmayanlar; işaretlenen numara bir daha sessiz geçer.
            if (Telefon.kisiAdi(numara) == null) {
                val spam = com.erkan.hat.AramaKurallari.surum.collectAsStateWithLifecycle().value.let { com.erkan.hat.AramaKurallari.spamMi(numara) }
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(if (spam) R.string.spam_kaldir else R.string.spam_isaretle), style = yazi(15.sp, 600)) },
                    leadingIcon = { Ikon(Simge.ENGEL, if (spam) Renk.Metin else Renk.Sari, 18.dp, kalinlik = 2.2f) },
                    onClick = { kapat(); com.erkan.hat.AramaKurallari.spamDegistir(numara) })
            }
        }
        if (kiraNotAc != null) androidx.compose.material3.DropdownMenuItem(
            text = { Text(stringResource(R.string.kira_menu_not), style = yazi(15.sp, 600)) },
            leadingIcon = { Ikon(Simge.KALEM, Renk.Nane, 18.dp, kalinlik = 2.2f) },
            onClick = { kapat(); kiraNotAc() })
        Box(Modifier.padding(horizontal = 12.dp, vertical = 2.dp).fillMaxWidth().height(1.dp).background(Renk.Cizgi))
        androidx.compose.material3.DropdownMenuItem(
            text = { Text(if (adet > 1) androidx.compose.ui.res.pluralStringResource(R.plurals.kayitlari_sil, adet, adet)
                else stringResource(R.string.kaydi_sil), style = yazi(15.sp, 700, Renk.KirmiziAcik)) },
            leadingIcon = { Ikon(Simge.COP, Renk.KirmiziAcik, 18.dp, kalinlik = 2.2f) },
            onClick = { kapat(); sil() })
    }
}

/** Uzun basınca açılan menülerde ortak: WhatsApp'tan mesaj, numarayı kopyala, paylaş. */
@Composable
internal fun NumaraMenuOgeleri(numara: String, kapat: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val wa = remember { com.erkan.hat.Kisiler.whatsappVar(ctx) }
    if (wa) androidx.compose.material3.DropdownMenuItem(
        text = { Text(stringResource(R.string.whatsapp_mesaj), style = yazi(15.sp, 600)) },
        leadingIcon = { Ikon(Simge.MESAJ, Color(0xFF25D366), 18.dp, kalinlik = 2.2f) },
        onClick = { kapat(); com.erkan.hat.Kisiler.whatsappMesaj(ctx, numara) })
    androidx.compose.material3.DropdownMenuItem(
        text = { Text(stringResource(R.string.numarayi_kopyala), style = yazi(15.sp, 600)) },
        leadingIcon = { Ikon(Simge.YAPISTIR, Renk.Metin, 18.dp, kalinlik = 2.2f) },
        onClick = {
            kapat()
            ctx.getSystemService(android.content.ClipboardManager::class.java)
                .setPrimaryClip(android.content.ClipData.newPlainText("numara", numara))
            android.widget.Toast.makeText(ctx, R.string.kopyalandi, android.widget.Toast.LENGTH_SHORT).show()
        })
    androidx.compose.material3.DropdownMenuItem(
        text = { Text(stringResource(R.string.paylas), style = yazi(15.sp, 600)) },
        leadingIcon = { Ikon(Simge.PAYLAS, Renk.Metin, 18.dp, kalinlik = 2.2f) },
        onClick = { kapat(); com.erkan.hat.Kisiler.numaraPaylas(ctx, com.erkan.hat.Telefon.kisiAdi(numara), numara) })
}

/** Geçmişteki bir aramadan Kira görüşme notu (Aramalar'da uzun basınca "Kira Takip'e not ekle"). */
private fun kiraSonuKayittan(kart: com.erkan.hat.KiraKarti, k: Kayit): com.erkan.hat.KiraSonu {
    val cevaplandi = k.sure > 0
    val yon = if (k.tur == KayitTuru.GIDEN) "giden" else "gelen"
    val bitis = when (k.tur) {
        KayitTuru.CEVAPSIZ -> "cevapsiz"
        KayitTuru.REDDEDILEN, KayitTuru.ENGELLI -> "reddedildi"
        else -> if (cevaplandi) "normal" else "cevapsiz"
    }
    return com.erkan.hat.KiraSonu(kart, com.erkan.hat.KiraNotu(k.zaman),
        com.erkan.hat.KiraMeta(k.sure.toLong(), k.zaman, cevaplandi, yon, "", bitis, 0), com.erkan.hat.Taslak(), "kayit-${k.kimlik ?: k.zaman}")
}

/** Kira görüşme notu penceresi (Aramalar'dan): Kaydet Kira'yı açar, Vazgeç hiçbir şey göndermez. */
@Composable
private fun KiraNotPenceresi(ilk: com.erkan.hat.KiraSonu, kapat: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var s by remember { mutableStateOf(ilk) }
    androidx.compose.ui.window.Dialog(onDismissRequest = kapat) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Renk.KartOpak).border(1.dp, Renk.Cizgi, RoundedCornerShape(26.dp))
            .verticalScroll(rememberScrollState()).padding(18.dp)) {
            Text(s.kart.ad.ifBlank { stringResource(R.string.kira_kiraci) }, style = yazi(18.sp, 800, Renk.Metin))
            if (s.kart.mulk.isNotBlank()) Text(s.kart.mulk, style = yazi(12.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(bottom = 12.dp))
            KiraNotFormu(s.not, { s = s.copy(not = it.copy(dokunuldu = true)) })
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Renk.Nane)
                    .basinca(0.96f, { com.erkan.hat.KiraTakip.kaydet(ctx, s); kapat() }).padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center) { Text(stringResource(R.string.kira_kaydet), style = yazi(14.5.sp, 800, Renk.NaneKoyu)) }
                Box(Modifier.clip(RoundedCornerShape(22.dp)).background(Renk.Yuzey2).basinca(0.96f, kapat)
                    .padding(horizontal = 22.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.vazgec), style = yazi(14.sp, 700, Renk.Metin))
                }
            }
        }
    }
}
