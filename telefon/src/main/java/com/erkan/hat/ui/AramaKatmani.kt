package com.erkan.hat.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBarsPadding
import android.animation.ValueAnimator
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erkan.hat.AramaHali
import com.erkan.hat.Bildirim
import com.erkan.hat.R
import com.erkan.hat.Telefon
import com.erkan.hat.Arama
import com.erkan.hat.CagriEylemi
import kotlinx.coroutines.delay

import android.telecom.DisconnectCause
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.CagriSonu
import com.erkan.hat.EkranDurusu
import com.erkan.hat.KatlanirBilgi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer

/** GelenActivity'nin tek çağrı katmanı. Geçişte çıkan ekran kendi çağrı kimliğini korur. */
@Composable
internal fun AramaKatmani(
    seciliGorusme: String?,
    tusIstegi: Int,
    tusIstegiTamamlandi: () -> Unit,
    katlanir: KatlanirBilgi = KatlanirBilgi(),
    bos: (Boolean) -> Unit,
) {
    val ctx = LocalContext.current
    val asilArama by Telefon.arama.collectAsStateWithLifecycle()
    val gorusme by Telefon.gorusme.collectAsStateWithLifecycle()
    val bekleyenGelen by Telefon.bekleyenGelen.collectAsStateWithLifecycle()
    val sonBiten by Telefon.sonBiten.collectAsStateWithLifecycle()
    // Aktif görüşme varken 2. çağrı gelirse tam ekranı bozma; GorusmeEkrani üstünde kart olarak göster.
    val arama = gorusme?.takeIf { it.kimlik == seciliGorusme || bekleyenGelen != null } ?: asilArama
    val rehber by Telefon.rehber.collectAsStateWithLifecycle()
    val gecmis by Telefon.gecmis.collectAsStateWithLifecycle()
    val sessiz by Telefon.sessiz.collectAsStateWithLifecycle()
    val sesCikisi by Telefon.sesCikisi.collectAsStateWithLifecycle()
    val ek by Telefon.ek.collectAsStateWithLifecycle()
    var sonGelen by remember { mutableStateOf<Arama?>(null) }
    var sonEylem by remember { mutableStateOf<CagriEylemi?>(null) }

    LaunchedEffect(arama.kimlik, arama.hal) {
        if (arama.hal == AramaHali.CALIYOR) {
            if (sonGelen?.kimlik != arama.kimlik) sonEylem = null
        } else {
            val gecis = if (Gorunum.gelenHareket && ValueAnimator.areAnimatorsEnabled()) GELEN_CAGRI_GECISI_MS.toLong() else 0L
            when (sonEylem) {
                CagriEylemi.CEVAPLA -> if (arama.kimlik == sonGelen?.kimlik) delay(gecis)
                CagriEylemi.REDDET -> if (arama.hal == AramaHali.BOSTA) delay(gecis)
                else -> Unit
            }
            sonEylem = null
            sonGelen = null
        }
    }

    val gorunum = if (arama.hal == AramaHali.CALIYOR || sonEylem == null) arama else sonGelen ?: arama
    LaunchedEffect(gorunum.hal, sonBiten) {
        if (gorunum.hal == AramaHali.BOSTA) {
            // Özet kartı açıkken pencere kapanmaz; kart kendi süresi dolunca ya da kapatılınca sonBiten'i temizler.
            if (sonBiten == null) bos(true)
        } else {
            bos(false)
        }
    }

    val bilinmeyen = stringResource(R.string.bilinmeyen)
    if (katlanir.pipModu && gorunum.hal != AramaHali.BOSTA) {
        val pipAd = remember(rehber, gorunum.numara) { Telefon.kisiAdi(gorunum.numara) }
            ?: gorunum.numara.ifBlank { bilinmeyen }
        PipCagriKarti(pipAd, gorunum, ek.beklemede)
        return
    }

    AnimatedContent(gorunum, transitionSpec = {
        (fadeIn(tween(320)) + scaleIn(tween(420), initialScale = 0.96f)) togetherWith fadeOut(tween(220))
    }, contentKey = { it.kimlik to (it.hal == AramaHali.CALIYOR) }, label = "arama") { ekran ->
        val numara = ekran.numara
        val kimlik = ekran.kimlik
        val kiraKartlari by com.erkan.hat.KiraTakip.kartlar.collectAsStateWithLifecycle()
        val kiraNotlari by com.erkan.hat.KiraTakip.notlar.collectAsStateWithLifecycle()
        val kira = kimlik?.let { kiraKartlari[it] }
        // Rehberde yoksa kiracının adı Kira Takip'ten gelir.
        val ad = remember(rehber, numara) { Telefon.kisiAdi(numara) } ?: kira?.ad?.takeIf { it.isNotBlank() } ?: numara.ifBlank { bilinmeyen }
        when (ekran.hal) {
            AramaHali.CALIYOR -> {
                var zilSessiz by remember { mutableStateOf(false) }
                val kacinci = remember(gecmis, numara) {
                    gecmis.count { com.erkan.hat.ayniNumara(it.numara, numara) } + 1
                }
                fun uygula(eylem: CagriEylemi) {
                    if (Telefon.cagriEylemi(kimlik, eylem)) {
                        sonGelen = ekran
                        sonEylem = eylem
                    }
                }
                GelenEkrani(
                    ad = ad, numara = numara, kacinciArama = kacinci, sessiz = zilSessiz,
                    arka = remember(numara) { com.erkan.hat.Afisler.gelenAfisi(numara)?.tema } ?: com.erkan.hat.ui.Gorunum.gelenArka,
                    sessizDegistir = {
                        if (!zilSessiz && Telefon.arama.value.kimlik == kimlik &&
                            Telefon.arama.value.hal == AramaHali.CALIYOR) {
                            zilSessiz = true
                            Telefon.zilSustur()
                        }
                    },
                    mesaj = if (numara.isBlank()) null else ({ mesajGonder(ctx, numara) }),
                    dogrulama = ekran.dogrulama,
                    kira = kira,
                    mesajlaReddet = if (numara.isBlank()) null else ({ metin ->
                        if (Telefon.reddetMesajla(kimlik, metin)) {
                            sonGelen = ekran
                            sonEylem = CagriEylemi.REDDET
                        }
                    }),
                    hatirlat = {
                        Bildirim.hatirlatKur(ctx, numara)
                        Toast.makeText(ctx, R.string.hatirlat_kuruldu, Toast.LENGTH_SHORT).show()
                    },
                    cevapla = { uygula(CagriEylemi.CEVAPLA) },
                    reddet = { uygula(CagriEylemi.REDDET) },
                    gorusmeyeGec = {}, kapandi = {},
                    hat = ekran.hat, hatKimligi = ekran.hatKimligi,
                )
            }
            AramaHali.ARANIYOR, AramaHali.GORUSMEDE -> {
                val aktifEkran = kimlik == arama.kimlik
                GorusmeEkrani(
                    ad = ad, numara = numara, baglandi = ekran.hal == AramaHali.GORUSMEDE, baglanma = ekran.baglanma,
                    sessiz = sessiz, sesCikisi = sesCikisi,
                    sessizDegistir = Telefon::sessizDegistir, sesCikisiSec = { Telefon.sesCikisiSec(it, kimlik) },
                    tusGonder = { Telefon.tus(kimlik, it) }, bitir = { Telefon.cagriEylemi(kimlik, CagriEylemi.KAPAT) },
                    ek = ek, beklet = { Telefon.beklet(kimlik) }, aramaEkle = Telefon::aramaEkle,
                    degistir = Telefon::degistir, birlestir = Telefon::birlestir,
                    hd = ekran.hd, wifi = ekran.wifi,
                    hat = ekran.hat, konferans = ekran.konferans, hatKimligi = ekran.hatKimligi,
                    bekleyenGelen = if (aktifEkran) bekleyenGelen else null,
                    bekletVeCevapla = bekleyenGelen?.kimlik?.let { gid -> { Telefon.cagriEylemi(gid, CagriEylemi.CEVAPLA) } },
                    kapatVeCevapla = bekleyenGelen?.kimlik?.let { gid -> { Telefon.kapatVeCevapla(gid, gorusme?.kimlik) } },
                    bekleyenReddet = bekleyenGelen?.kimlik?.let { gid -> { Telefon.cagriEylemi(gid, CagriEylemi.REDDET) } },
                    bekleyenMesajla = bekleyenGelen?.let { g -> g.kimlik?.takeIf { g.numara.isNotBlank() }?.let { gid -> { m: String -> Telefon.reddetMesajla(gid, m); Unit } } },
                    kira = kira, kiraNot = kimlik?.let { kiraNotlari[it] },
                    kiraNotDegis = kimlik?.let { k -> { n: com.erkan.hat.KiraNotu -> com.erkan.hat.KiraTakip.notDegisti(ctx, k, n) } },
                    numaraBirak = if (ek.diger == null && ek.eklenebilir && ekran.hal == AramaHali.GORUSMEDE) ({ n -> Telefon.ara(n) }) else null,
                    digerKapat = ek.digerKimlik?.let { did -> { Telefon.cagriEylemi(did, CagriEylemi.KAPAT) } },
                    konferansAyir = Telefon::konferanstanAyir,
                    konferansKapat = Telefon::konferanstanCikar,
                    ekranDurusu = katlanir.durus,
                    tusIstegi = if (aktifEkran) tusIstegi else 0, tusIstegiTamamlandi = tusIstegiTamamlandi,
                )
            }
            AramaHali.BOSTA -> {
                sonBiten?.let { GorusmeOzeti(it, kapat = Telefon::sonBiteniTemizle) }
            }
        }
    }
}

@Composable
private fun PipCagriKarti(ad: String, arama: Arama, beklemede: Boolean) {
    var gecen by remember(arama.baglanma) { mutableLongStateOf(0L) }
    LaunchedEffect(arama.baglanma, arama.hal) {
        if (arama.hal == AramaHali.GORUSMEDE && arama.baglanma > 0L) {
            while (true) {
                val ms = (System.currentTimeMillis() - arama.baglanma).coerceAtLeast(0L)
                gecen = ms / 1000L
                delay(1000L - ms % 1000L)
            }
        }
    }
    val vurgu = if (beklemede) Renk.Sari else Renk.Nane
    Box(Modifier.fillMaxSize().background(Renk.Zemin).padding(12.dp), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(ad, 44.dp, numara = arama.numara)
            Column(Modifier.weight(1f, fill = false)) {
                Text(ad, style = yazi(15.sp, 800, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SabitNokta(vurgu)
                    Text(
                        when {
                            arama.hal != AramaHali.GORUSMEDE -> stringResource(R.string.araniyor)
                            beklemede -> stringResource(R.string.beklemede) + " · " + sure(gecen)
                            else -> sure(gecen)
                        },
                        style = yazi(13.sp, 700, vurgu).copy(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Görüşme sonrası özet: alttan çıkan kart. Kişi, sonuç (süre ya da meşgul / cevap yok) ve Geri ara, Mesaj, Not ekle,
 * Favori. Dokunulmazsa 6 sn sonra kendiliğinden kapanır; avatarın çevresindeki halka geri sayımı gösterir. Not yazarken
 * ya da herhangi bir düğmeye dokununca geri sayım durur.
 */
@Composable
private fun GorusmeOzeti(sonu: CagriSonu, kapat: () -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(Renk.Sayfa)) {
        if (maxWidth >= 600.dp) { OzetKarti(sonu, kapat, Modifier.fillMaxSize(), genis = true); return@BoxWithConstraints }
        // Arkada soluk büyük süre: kartın neyin özeti olduğunu gösterir.
        Column(Modifier.align(Alignment.TopCenter).padding(top = 120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.gorusme_sona_erdi), style = yazi(15.sp, 500, Renk.Soluk))
            if (sonu.sureSn > 0L) Text(sure(sonu.sureSn), style = yazi(56.sp, 300, Renk.Metin.copy(alpha = 0.35f), (-2).sp)
                .copy(fontFeatureSettings = "tnum"), modifier = Modifier.padding(top = 6.dp))
        }
        OzetKarti(sonu, kapat, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

/**
 * Özet kartının kendisi. Görüşme ekranında tam ekran özetin altında; görüşme başka bir yerde (Hat'ın ana ekranı, başka
 * bir uygulama) bitince yüzer pencerede tek başına gösterilir ([com.erkan.hat.OzetPenceresi]).
 */
@Composable
internal fun OzetKarti(sonu: CagriSonu, kapat: () -> Unit, modifier: Modifier = Modifier, kiraAcik: Boolean = false, genis: Boolean = false) {
    val ctx = LocalContext.current
    val ad = Telefon.kisiAdi(sonu.numara) ?: sonu.kira?.kart?.ad?.takeIf { it.isNotBlank() }
        ?: sonu.numara.ifBlank { stringResource(R.string.bilinmeyen) }
    val basarisiz = sonu.sureSn == 0L && sonu.nedenKodu in setOf(DisconnectCause.BUSY, DisconnectCause.MISSED,
        DisconnectCause.REJECTED, DisconnectCause.ERROR, DisconnectCause.RESTRICTED)
    val altMetin = when {
        sonu.nedenKodu == DisconnectCause.BUSY -> stringResource(R.string.neden_mesgul)
        sonu.nedenKodu == DisconnectCause.MISSED -> stringResource(R.string.neden_cevap_yok)
        sonu.nedenKodu == DisconnectCause.REJECTED -> stringResource(R.string.neden_reddedildi)
        sonu.nedenKodu == DisconnectCause.ERROR || sonu.nedenKodu == DisconnectCause.RESTRICTED -> stringResource(R.string.neden_ulasilamiyor)
        sonu.sureSn > 0L -> stringResource(R.string.gorusme_sona_erdi) + " · " + sure(sonu.sureSn)
        else -> stringResource(R.string.gorusme_sona_erdi)
    }
    val gecmis by Telefon.gecmis.collectAsStateWithLifecycle()
    val haftalik = remember(gecmis, sonu.numara) {
        val sinir = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
        gecmis.filter { it.zaman >= sinir && com.erkan.hat.ayniNumara(it.numara, sonu.numara) }
    }
    var tutuldu by remember { mutableStateOf(false) }
    var notAcik by remember { mutableStateOf(false) }
    var notMetni by remember { mutableStateOf("") }
    var favori by remember { mutableStateOf(sonu.numara.isNotBlank() && Telefon.favoriMi(sonu.numara)) }
    val geri = remember { androidx.compose.animation.core.Animatable(1f) }
    // Otomatik tekrar aramada 5 sn geri sayım sonunda numara yeniden aranır; kullanıcı dokunursa (Vazgeç, not,
    // favori) geri sayım durur ve tekrar arama yapılmaz.
    val tekrar = sonu.tekrarDenemesi > 0 && sonu.numara.isNotBlank()
    LaunchedEffect(tutuldu) {
        if (tutuldu) return@LaunchedEffect
        geri.animateTo(0f, tween(((if (tekrar) 5000 else 6000) * geri.value).toInt(), easing = androidx.compose.animation.core.LinearEasing))
        kapat()
        if (tekrar) Telefon.tekrarAra(sonu)
    }
    val giris = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { giris.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 320f)) }
    val sekil = RoundedCornerShape(32.dp)
    // Geri sayım halkalı avatar (kart ve Fold'daki geniş düzen ortak).
    val halka: @Composable (androidx.compose.ui.unit.Dp, androidx.compose.ui.unit.Dp) -> Unit = { kutu, avatar ->
        Box(Modifier.size(kutu), contentAlignment = Alignment.Center) {
            val vurgu = Renk.Nane
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val en = 2.5.dp.toPx()
                drawCircle(Renk.Metin.copy(alpha = 0.12f), size.minDimension / 2 - en, style = androidx.compose.ui.graphics.drawscope.Stroke(en))
                if (!tutuldu) drawArc(vurgu, -90f, 360f * geri.value, false,
                    topLeft = androidx.compose.ui.geometry.Offset(en, en),
                    size = androidx.compose.ui.geometry.Size(size.width - 2 * en, size.height - 2 * en),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(en, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
            Avatar(ad, avatar, numara = sonu.numara)
        }
    }
    // Düğmeler, geri ara, Kira Takip, not ve haftalık özet.
    val govde: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        if (sonu.numara.isNotBlank()) Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            OzetDugmesi(Simge.TELEFON, stringResource(R.string.geri_ara), Color(0xFF16A34A), Color.White, dolu = true) {
                kapat(); Telefon.tekrarAra(sonu)
            }
            OzetDugmesi(Simge.MESAJ, stringResource(R.string.mesaj), Renk.Yuzey2, Renk.Metin) { kapat(); mesajGonder(ctx, sonu.numara) }
            OzetDugmesi(Simge.KALEM, stringResource(R.string.not_ekle), if (notAcik) Renk.Metin else Renk.Yuzey2,
                if (notAcik) Renk.Siyah10 else Renk.Metin) { tutuldu = true; notAcik = !notAcik }
            OzetDugmesi(Simge.YILDIZ, stringResource(if (favori) R.string.favori else R.string.favorile), Renk.Yuzey2,
                if (favori) Renk.Sari else Renk.Metin, dolu = favori) {
                tutuldu = true; Telefon.favoriDegistir(sonu.numara); favori = !favori
            }
        }
        // Geri ara görevi: hazır süreler ya da tarih; metni o an yazılmış not.
        if (sonu.numara.isNotBlank()) GeriAraSecimi(sonu.numara, { notMetni }) { tutuldu = true; Telefon.tekrardanVazgec(sonu.numara) }
        // Kira Takip: isteğe bağlı tek satır; dokunulmazsa kart bugünkü gibi kendiliğinden kapanır.
        sonu.kira?.let { k -> KiraOzetBolumu(k, tutuldu = { tutuldu = true }, bitti = kapat, acikBasla = kiraAcik) }
        androidx.compose.animation.AnimatedVisibility(notAcik) {
            Column(Modifier.padding(top = 14.dp)) {
                androidx.compose.foundation.text.BasicTextField(notMetni, { notMetni = it },
                    textStyle = yazi(15.sp, 500, Renk.Metin), cursorBrush = androidx.compose.ui.graphics.SolidColor(Renk.Nane),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(16.dp))
                        .background(Renk.Yuzey2).padding(14.dp),
                    decorationBox = { alan ->
                        if (notMetni.isEmpty()) Text(stringResource(R.string.not_ipucu), style = yazi(15.sp, 500, Renk.Soluk))
                        alan()
                    })
                Text(stringResource(R.string.kaydet), style = yazi(14.sp, 700, if (notMetni.isBlank()) Renk.Soluk else Renk.NaneKoyu),
                    modifier = Modifier.align(Alignment.End).padding(top = 10.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (notMetni.isBlank()) Renk.Yuzey2 else Renk.Nane)
                        .basinca(0.95f, {
                            if (notMetni.isNotBlank()) {
                                com.erkan.hat.Notlar.ekle(sonu.numara, notMetni)
                                Toast.makeText(ctx, R.string.not_kaydedildi, Toast.LENGTH_SHORT).show()
                                kapat()
                            }
                        }).padding(horizontal = 18.dp, vertical = 9.dp))
            }
        }
        if (haftalik.size > 1) Row(
            Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey2)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Ikon(Simge.SAAT, Renk.Soluk, 17.dp)
            Text(stringResource(R.string.haftalik_ozet, haftalik.size, haftalik.sumOf { it.sure } / 60),
                style = yazi(12.5.sp, 500, Renk.Metin2))
        }
    }

    if (genis) {
        // Fold açık ekran: görüşme ekranının iki yarılı düzeni; solda kişi, sağda düğmeler ve not.
        Row(modifier.fillMaxSize().graphicsLayer { alpha = giris.value.coerceIn(0f, 1f) }) {
            Column(Modifier.weight(1f).fillMaxHeight().statusBarsPadding().navigationBarsPadding().padding(24.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                halka(150.dp, 128.dp)
                Text(ad, style = yazi(32.sp, 800, Renk.Metin, (-0.8).sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
                Text(altMetin, style = yazi(15.sp, 600, if (basarisiz) Renk.KirmiziAcik else Renk.Metin2)
                    .copy(fontFeatureSettings = "tnum"), modifier = Modifier.padding(top = 6.dp))
                if (tekrar && !tutuldu) Text(stringResource(R.string.tekrar_aranacak, sonu.tekrarDenemesi, sonu.tekrarSiniri),
                    style = yazi(14.sp, 800, Renk.Nane), modifier = Modifier.padding(top = 6.dp))
                sonu.kira?.kart?.let { KiraKartiGorunumu(it, Modifier.padding(top = 18.dp).widthIn(max = 440.dp), kilitliMi()) }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Renk.Cizgi))
            Column(Modifier.weight(1f).fillMaxHeight().statusBarsPadding().navigationBarsPadding().imePadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 20.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (tekrar && !tutuldu) Text(stringResource(R.string.vazgec), style = yazi(13.sp, 800, Renk.Metin),
                        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey2)
                            .basinca(0.95f, { Telefon.tekrardanVazgec(sonu.numara); tutuldu = true; kapat() }, stringResource(R.string.vazgec))
                            .padding(horizontal = 14.dp, vertical = 8.dp))
                    else Box(Modifier.size(40.dp).clip(CircleShape).basinca(0.9f, { Telefon.tekrardanVazgec(sonu.numara); kapat() },
                        stringResource(R.string.kapat)), contentAlignment = Alignment.Center) { Ikon(Simge.KAPAT, Renk.Soluk, 20.dp, kalinlik = 2.2f) }
                }
                govde()
            }
        }
        return
    }

    run {
        Column(
            modifier.imePadding().padding(10.dp).widthIn(max = 520.dp).fillMaxWidth()
                .shadow(10.dp, sekil, ambientColor = Color.Black, spotColor = Color.Black)
                .graphicsLayer { translationY = (1f - giris.value) * size.height; alpha = giris.value.coerceIn(0f, 1f) }
                .clip(sekil).background(yuzerKartZemini(Renk.KartOpak)).border(1.dp, Renk.Cizgi, sekil)
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(38.dp, 4.5.dp).clip(RoundedCornerShape(3.dp))
                .background(Renk.Soluk.copy(alpha = 0.4f)))
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                halka(64.dp, 52.dp)
                Column(Modifier.weight(1f).padding(start = 13.dp)) {
                    Text(ad, style = yazi(19.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(altMetin, style = yazi(13.sp, 600, if (basarisiz) Renk.KirmiziAcik else Renk.Metin2)
                        .copy(fontFeatureSettings = "tnum"), modifier = Modifier.padding(top = 3.dp))
                    if (tekrar && !tutuldu) Text(stringResource(R.string.tekrar_aranacak, sonu.tekrarDenemesi, sonu.tekrarSiniri),
                        style = yazi(13.sp, 800, Renk.Nane), modifier = Modifier.padding(top = 3.dp))
                }
                if (tekrar && !tutuldu) Text(stringResource(R.string.vazgec), style = yazi(13.sp, 800, Renk.Metin),
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey2)
                        .basinca(0.95f, { Telefon.tekrardanVazgec(sonu.numara); tutuldu = true; kapat() }, stringResource(R.string.vazgec))
                        .padding(horizontal = 14.dp, vertical = 8.dp))
                else Box(Modifier.size(40.dp).clip(CircleShape).basinca(0.9f, { Telefon.tekrardanVazgec(sonu.numara); kapat() },
                    stringResource(R.string.kapat)),
                    contentAlignment = Alignment.Center) { Ikon(Simge.KAPAT, Renk.Soluk, 20.dp, kalinlik = 2.2f) }
            }
            govde()
        }
    }
}

@Composable
private fun OzetDugmesi(simge: String, ad: String, zemin: Color, renk: Color, dolu: Boolean = false, tikla: () -> Unit) {
    Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(54.dp).clip(CircleShape).background(zemin).basinca(0.92f, tikla, ad), contentAlignment = Alignment.Center) {
            Ikon(simge, renk, 23.dp, dolu = dolu, kalinlik = 2.2f)
        }
        Text(ad, style = yazi(11.5.sp, 600, Renk.Metin2), maxLines = 1)
    }
}

/** Arayana kısa mesaj: varsayılan mesaj uygulamasını bu numarayla açar. */
fun mesajGonder(c: android.content.Context, numara: String) {
    runCatching {
        c.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.fromParts("smsto", numara, null))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
