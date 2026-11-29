package com.erkan.hat.ui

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
import com.erkan.hat.numaraAnahtari
import kotlinx.coroutines.delay

private enum class Katman { YOK, GELEN, GORUSME }

/**
 * Arama sürerken her şeyin üstüne çizilen katman: çalarken Gelen, sonra Görüşme ekranı.
 * Reddetme ve cevaplama patlaması bitene dek, aramanın durumu değişse de Gelen ekranda kalır.
 * [bos] katman çizecek bir şey kalmayınca çağrılır (GelenActivity kendini kapatır).
 */
@Composable
fun AramaKatmani(bos: (Boolean) -> Unit = {}) {
    val ctx = LocalContext.current
    val arama by Telefon.arama.collectAsStateWithLifecycle()
    val rehber by Telefon.rehber.collectAsStateWithLifecycle()
    val gecmis by Telefon.gecmis.collectAsStateWithLifecycle()
    val sessiz by Telefon.sessiz.collectAsStateWithLifecycle()
    val hoparlor by Telefon.hoparlor.collectAsStateWithLifecycle()
    val baglanma by Telefon.baglanma.collectAsStateWithLifecycle()
    val ek by Telefon.ek.collectAsStateWithLifecycle()

    // İlk çizimde de doğru olsun: GelenActivity boş katmanı görünce hemen kapanır.
    var gelenNumara by remember { mutableStateOf(Telefon.arama.value.numara) }
    var gelenAcik by remember { mutableStateOf(Telefon.arama.value.hal == AramaHali.CALIYOR) }
    var reddediyor by remember { mutableStateOf(false) }
    var cevapladi by remember { mutableStateOf(false) }
    var zilSessiz by remember { mutableStateOf(false) }

    LaunchedEffect(arama.hal) {
        when (arama.hal) {
            AramaHali.CALIYOR -> {
                if (!gelenAcik) { reddediyor = false; cevapladi = false; zilSessiz = false }
                gelenAcik = true; gelenNumara = arama.numara
            }
            AramaHali.ARANIYOR, AramaHali.GORUSMEDE -> {
                if (gelenAcik && cevapladi) delay(900) // patlama ve onay işareti görünsün
                gelenAcik = false
            }
            AramaHali.BOSTA -> if (!reddediyor) gelenAcik = false
        }
    }

    val gorunum = when {
        gelenAcik -> Katman.GELEN
        arama.hal == AramaHali.ARANIYOR || arama.hal == AramaHali.GORUSMEDE -> Katman.GORUSME
        else -> Katman.YOK
    }
    LaunchedEffect(gorunum) { bos(gorunum == Katman.YOK) }

    AnimatedContent(gorunum, transitionSpec = {
        (fadeIn(tween(320)) + scaleIn(tween(420), initialScale = 0.96f)) togetherWith fadeOut(tween(220))
    }, label = "arama") { g ->
        when (g) {
            Katman.GELEN -> {
                val numara = gelenNumara
                val ad = Telefon.kisiAdi(numara) ?: numara.ifBlank { ctx.getString(R.string.bilinmeyen) }
                val anahtar = numaraAnahtari(numara)
                val kacinci = gecmis.count { com.erkan.hat.ayniNumara(it.numara, numara) } + 1
                GelenEkrani(
                    ad = ad, numara = numara, kacinciArama = kacinci, sessiz = zilSessiz,
                    sessizDegistir = { if (!zilSessiz) { zilSessiz = true; Telefon.zilSustur() } },
                    mesaj = if (numara.isBlank()) null else ({ mesajGonder(ctx, numara) }),
                    hatirlat = {
                        Bildirim.hatirlatKur(ctx, numara)
                        Toast.makeText(ctx, R.string.hatirlat_kuruldu, Toast.LENGTH_SHORT).show()
                    },
                    cevapla = { cevapladi = true; Telefon.cevapla() },
                    reddet = { reddediyor = true; Telefon.kapat() },
                    gorusmeyeGec = { gelenAcik = false },
                    kapandi = { reddediyor = false; gelenAcik = false },
                )
            }
            Katman.GORUSME -> {
                val numara = arama.numara.ifBlank { if (cevapladi) gelenNumara else Telefon.sonAranan }
                val ad = Telefon.kisiAdi(numara) ?: numara.ifBlank { ctx.getString(R.string.bilinmeyen) }
                GorusmeEkrani(
                    ad = ad, numara = numara, baglandi = arama.hal == AramaHali.GORUSMEDE, baglanma = baglanma,
                    sessiz = sessiz, hoparlor = hoparlor,
                    sessizDegistir = Telefon::sessizDegistir, hoparlorDegistir = Telefon::hoparlorDegistir,
                    tusGonder = Telefon::tus, bitir = { Telefon.kapat() },
                    ek = ek, beklet = Telefon::beklet, aramaEkle = Telefon::aramaEkle,
                    degistir = Telefon::degistir, birlestir = Telefon::birlestir,
                )
            }
            Katman.YOK -> {}
        }
    }
    @Suppress("UNUSED_EXPRESSION") rehber
}

/** Arayana kısa mesaj: varsayılan mesaj uygulamasını bu numarayla açar. */
fun mesajGonder(c: android.content.Context, numara: String) {
    runCatching {
        c.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.fromParts("smsto", numara, null))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
