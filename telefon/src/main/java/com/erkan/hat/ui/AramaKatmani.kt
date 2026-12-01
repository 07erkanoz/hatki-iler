package com.erkan.hat.ui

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
            if (sonBiten != null) {
                delay(1500)
                Telefon.sonBiteniTemizle()
            }
            bos(true)
        } else {
            bos(false)
        }
    }

    if (katlanir.pipModu && gorunum.hal != AramaHali.BOSTA) {
        val pipAd = remember(rehber, gorunum.numara) { Telefon.kisiAdi(gorunum.numara) }
            ?: gorunum.numara.ifBlank { ctx.getString(R.string.bilinmeyen) }
        PipCagriKarti(pipAd, gorunum, ek.beklemede)
        return
    }

    AnimatedContent(gorunum, transitionSpec = {
        (fadeIn(tween(320)) + scaleIn(tween(420), initialScale = 0.96f)) togetherWith fadeOut(tween(220))
    }, contentKey = { it.kimlik to (it.hal == AramaHali.CALIYOR) }, label = "arama") { ekran ->
        val numara = ekran.numara
        val kimlik = ekran.kimlik
        val ad = remember(rehber, numara) { Telefon.kisiAdi(numara) } ?: numara.ifBlank { ctx.getString(R.string.bilinmeyen) }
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
                    sessizDegistir = {
                        if (!zilSessiz && Telefon.arama.value.kimlik == kimlik &&
                            Telefon.arama.value.hal == AramaHali.CALIYOR) {
                            zilSessiz = true
                            Telefon.zilSustur()
                        }
                    },
                    mesaj = if (numara.isBlank()) null else ({ mesajGonder(ctx, numara) }),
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
                    hat = ekran.hat,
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
                    hat = ekran.hat, konferans = ekran.konferans,
                    bekleyenGelen = if (aktifEkran) bekleyenGelen else null,
                    bekletVeCevapla = bekleyenGelen?.kimlik?.let { gid -> { Telefon.cagriEylemi(gid, CagriEylemi.CEVAPLA) } },
                    kapatVeCevapla = bekleyenGelen?.kimlik?.let { gid -> { Telefon.kapatVeCevapla(gid) } },
                    bekleyenReddet = bekleyenGelen?.kimlik?.let { gid -> { Telefon.cagriEylemi(gid, CagriEylemi.REDDET) } },
                    digerKapat = ek.digerKimlik?.let { did -> { Telefon.cagriEylemi(did, CagriEylemi.KAPAT) } },
                    konferansAyir = Telefon::konferanstanAyir,
                    konferansKapat = Telefon::konferanstanCikar,
                    ekranDurusu = katlanir.durus,
                    tusIstegi = if (aktifEkran) tusIstegi else 0, tusIstegiTamamlandi = tusIstegiTamamlandi,
                )
            }
            AramaHali.BOSTA -> {
                sonBiten?.let { CagriSonuEkrani(it) }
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

@Composable
private fun CagriSonuEkrani(sonu: CagriSonu) {
    val ad = Telefon.kisiAdi(sonu.numara) ?: sonu.numara.ifBlank { stringResource(R.string.bilinmeyen) }
    val altMetin = when {
        sonu.nedenKodu == DisconnectCause.BUSY -> stringResource(R.string.neden_mesgul)
        sonu.nedenKodu == DisconnectCause.MISSED -> stringResource(R.string.neden_cevap_yok)
        sonu.nedenKodu == DisconnectCause.REJECTED -> stringResource(R.string.neden_reddedildi)
        sonu.nedenKodu == DisconnectCause.ERROR || sonu.nedenKodu == DisconnectCause.RESTRICTED -> stringResource(R.string.neden_ulasilamiyor)
        sonu.sureSn > 0L -> stringResource(R.string.gorusme_sona_erdi) + " · " + sure(sonu.sureSn)
        else -> stringResource(R.string.gorusme_sona_erdi)
    }
    Box(Modifier.fillMaxSize().background(Renk.Zemin), contentAlignment = Alignment.Center) {
        Column(
            Modifier.clip(RoundedCornerShape(28.dp)).background(Renk.Yuzey)
                .border(1.dp, Renk.Cizgi, RoundedCornerShape(28.dp))
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(ad, 68.dp, numara = sonu.numara)
            Text(ad, style = yazi(20.sp, 800, Renk.Metin))
            Text(altMetin, style = yazi(14.sp, 600, Renk.KirmiziAcik).copy(fontFeatureSettings = "tnum"))
        }
    }
}

/** Arayana kısa mesaj: varsayılan mesaj uygulamasını bu numarayla açar. */
fun mesajGonder(c: android.content.Context, numara: String) {
    runCatching {
        c.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.fromParts("smsto", numara, null))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
