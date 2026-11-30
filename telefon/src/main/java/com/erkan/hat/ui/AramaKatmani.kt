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

/** GelenActivity'nin tek çağrı katmanı. Geçişte çıkan ekran kendi çağrı kimliğini korur. */
@Composable
internal fun AramaKatmani(seciliGorusme: String?, tusIstegi: Int, tusIstegiTamamlandi: () -> Unit, bos: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val asilArama by Telefon.arama.collectAsStateWithLifecycle()
    val gorusme by Telefon.gorusme.collectAsStateWithLifecycle()
    val arama = gorusme?.takeIf { it.kimlik == seciliGorusme } ?: asilArama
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
    LaunchedEffect(gorunum.hal) { bos(gorunum.hal == AramaHali.BOSTA) }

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
                    hatirlat = {
                        Bildirim.hatirlatKur(ctx, numara)
                        Toast.makeText(ctx, R.string.hatirlat_kuruldu, Toast.LENGTH_SHORT).show()
                    },
                    cevapla = { uygula(CagriEylemi.CEVAPLA) },
                    reddet = { uygula(CagriEylemi.REDDET) },
                    gorusmeyeGec = {}, kapandi = {},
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
                    tusIstegi = if (aktifEkran) tusIstegi else 0, tusIstegiTamamlandi = tusIstegiTamamlandi,
                )
            }
            AramaHali.BOSTA -> Unit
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
