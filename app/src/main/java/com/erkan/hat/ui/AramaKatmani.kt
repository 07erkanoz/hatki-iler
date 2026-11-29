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
import com.erkan.hat.Kopru
import com.erkan.hat.R
import com.erkan.hat.Ses
import com.erkan.hat.numaraAnahtari
import kotlinx.coroutines.delay

private enum class Gorunum { YOK, GELEN, GORUSME }

/**
 * Arama sürerken her şeyin üstüne çizilen katman: çalarken Gelen, sonra Görüşme ekranı.
 * Reddetme ve cevaplama patlaması bitene dek, Samsung'un durumu değişse de Gelen ekranda kalır.
 * [bos] katman çizecek bir şey kalmayınca çağrılır (GelenActivity kendini kapatır).
 */
@Composable
fun AramaKatmani(bos: (Boolean) -> Unit = {}) {
    val ctx = LocalContext.current
    val arama by Kopru.arama.collectAsStateWithLifecycle()
    val rehber by Kopru.rehber.collectAsStateWithLifecycle()
    val gecmis by Kopru.gecmis.collectAsStateWithLifecycle()
    val sesAcik by Ses.acik.collectAsStateWithLifecycle()
    val sesGeliyor by Ses.geliyor.collectAsStateWithLifecycle()
    val seviye by Ses.seviye.collectAsStateWithLifecycle()
    val sessiz by Ses.sessiz.collectAsStateWithLifecycle()
    val hoparlor by Ses.hoparlor.collectAsStateWithLifecycle()

    // İlk çizimde de doğru olsun: GelenActivity boş katmanı görünce hemen kapanır.
    var gelenNumara by remember { mutableStateOf(Kopru.arama.value.numara) }
    var gelenAcik by remember { mutableStateOf(Kopru.arama.value.hal == AramaHali.CALIYOR) }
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
        gelenAcik -> Gorunum.GELEN
        arama.hal == AramaHali.ARANIYOR || arama.hal == AramaHali.GORUSMEDE -> Gorunum.GORUSME
        else -> Gorunum.YOK
    }
    LaunchedEffect(gorunum) { bos(gorunum == Gorunum.YOK) }

    AnimatedContent(gorunum, transitionSpec = {
        (fadeIn(tween(320)) + scaleIn(tween(420), initialScale = 0.96f)) togetherWith fadeOut(tween(220))
    }, label = "arama") { g ->
        when (g) {
            Gorunum.GELEN -> {
                val numara = gelenNumara
                val ad = Kopru.kisiAdi(numara) ?: numara.ifBlank { ctx.getString(R.string.bilinmeyen) }
                val anahtar = numaraAnahtari(numara)
                val kacinci = gecmis.count { numaraAnahtari(it.numara) == anahtar } + 1
                GelenEkrani(
                    ad = ad, numara = numara, kacinciArama = kacinci, sessiz = zilSessiz,
                    sessizDegistir = { if (!zilSessiz) { zilSessiz = true; Bildirim.zilSustur(ctx, numara) } },
                    mesaj = null, // SMS Samsung tarafında gelince açılacak
                    hatirlat = {
                        Bildirim.hatirlatKur(ctx, numara)
                        Toast.makeText(ctx, R.string.hatirlat_kuruldu, Toast.LENGTH_SHORT).show()
                    },
                    cevapla = { cevapladi = true; Kopru.cevapla() },
                    reddet = { reddediyor = true; Kopru.kapat() },
                    gorusmeyeGec = { gelenAcik = false },
                    kapandi = { reddediyor = false; gelenAcik = false },
                )
            }
            Gorunum.GORUSME -> {
                val numara = arama.numara.ifBlank { if (cevapladi) gelenNumara else Kopru.sonAranan }
                val ad = Kopru.kisiAdi(numara) ?: numara.ifBlank { ctx.getString(R.string.bilinmeyen) }
                GorusmeEkrani(
                    ad = ad, numara = numara, baglandi = arama.hal == AramaHali.GORUSMEDE,
                    sesGeliyor = sesGeliyor, sesAcik = sesAcik, seviye = seviye, sessiz = sessiz, hoparlor = hoparlor,
                    sessizDegistir = Ses::sessizDegistir, hoparlorDegistir = Ses::hoparlorDegistir,
                    tusGonder = Kopru::tus, bitir = { Kopru.kapat() },
                )
            }
            Gorunum.YOK -> {}
        }
    }
    @Suppress("UNUSED_EXPRESSION") rehber
}
