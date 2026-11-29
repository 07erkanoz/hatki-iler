package com.erkan.hat

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erkan.hat.ui.AramaKatmani
import com.erkan.hat.ui.AramalarEkrani
import com.erkan.hat.ui.AyarlarEkrani
import com.erkan.hat.ui.Favori
import com.erkan.hat.ui.FavorilerEkrani
import com.erkan.hat.ui.GezinmeCubugu
import com.erkan.hat.ui.KisiEkrani
import com.erkan.hat.ui.LocalAcilis
import com.erkan.hat.ui.MesajlarEkrani
import com.erkan.hat.ui.RehberEkrani
import com.erkan.hat.ui.Renk
import com.erkan.hat.ui.Sekme
import com.erkan.hat.ui.TusTakimiDugmesi
import com.erkan.hat.ui.TuslarEkrani
import com.erkan.hat.ui.izinEksik

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Renk.Zemin.toArgb()), SystemBarStyle.dark(Renk.Zemin.toArgb()))
        super.onCreate(savedInstanceState)
        KopruServisi.baslat(this)
        if (savedInstanceState == null) isle(intent)
        setContent { Uygulama() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        isle(intent)
    }

    /** Bildirimden gelen Cevapla / Geri ara. */
    private fun isle(i: Intent?) {
        when (i?.action) {
            Bildirim.EYLEM_CEVAPLA -> Kopru.cevapla()
            Bildirim.EYLEM_GERI_ARA -> i.getStringExtra(Bildirim.EK_NUMARA)?.let { if (it.isNotBlank()) Kopru.ara(it) }
        }
    }
}

@Composable
private fun Uygulama() {
    val ctx = LocalContext.current
    val baglanti by Kopru.baglanti.collectAsStateWithLifecycle()
    val rehber by Kopru.rehber.collectAsStateWithLifecycle()
    val gecmis by Kopru.gecmis.collectAsStateWithLifecycle()

    var sekme by rememberSaveable { mutableStateOf(if (Tercih.anahtar.isEmpty()) Sekme.AYARLAR else Sekme.ARAMALAR) }
    var tuslar by rememberSaveable { mutableStateOf(false) }
    var rehberAcik by rememberSaveable { mutableStateOf(false) }
    var kisi by rememberSaveable { mutableStateOf<String?>(null) }
    var favoriSurum by remember { mutableIntStateOf(0) }
    var eksik by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) { eksik = izinEksik(ctx); onPauseOrDispose { } }

    fun adBul(n: String) = Kopru.kisiAdi(n) ?: gecmis.firstOrNull { numaraAnahtari(it.numara) == numaraAnahtari(n) && it.ad.isNotBlank() }?.ad
        ?: n.ifBlank { ctx.getString(R.string.bilinmeyen) }
    val ara: (String) -> Unit = { Kopru.ara(it) }

    BackHandler(kisi != null || tuslar || rehberAcik) {
        when { kisi != null -> kisi = null; tuslar -> tuslar = false; else -> rehberAcik = false }
    }

    Box(Modifier.fillMaxSize().background(Renk.Zemin)) {
        AnimatedContent(sekme, transitionSpec = {
            (fadeIn(tween(260)) + slideInVertically(tween(320)) { it / 40 }) togetherWith fadeOut(tween(160))
        }, label = "sekme") { s ->
          CompositionLocalProvider(LocalAcilis provides remember(s) { SystemClock.uptimeMillis() }) {
            when (s) {
                Sekme.FAVORILER -> {
                    @Suppress("UNUSED_EXPRESSION") favoriSurum
                    val favoriler = Tercih.favoriler.map { n ->
                        val k = numaraAnahtari(n)
                        Favori(adBul(n), n, gecmis.firstOrNull { numaraAnahtari(it.numara) == k })
                    }
                    FavorilerEkrani(favoriler, gecmis, ::adBul, kisiAc = { kisi = it }, ara = ara,
                        cikar = { Tercih.favoriDegistir(it); favoriSurum++ })
                }
                Sekme.ARAMALAR -> AramalarEkrani(gecmis, rehber, baglanti, eksik, kisiAc = { kisi = it },
                    ayarlarAc = { sekme = Sekme.AYARLAR }, rehberAc = { rehberAcik = true })
                Sekme.MESAJLAR -> MesajlarEkrani()
                Sekme.AYARLAR -> AyarlarEkrani(baglanti, BuildConfig.VERSION_NAME)
                Sekme.TUSLAR -> {}
            }
          }
        }

        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp)) {
            GezinmeCubugu(sekme, 0, { if (it == Sekme.TUSLAR) tuslar = true else sekme = it })
            TusTakimiDugmesi({ tuslar = true }, Modifier.align(Alignment.TopCenter).offset(y = (-22).dp))
        }

        AnimatedVisibility(rehberAcik, enter = slideInHorizontally(tween(340)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(260)) { it } + fadeOut()) {
            CompositionLocalProvider(LocalAcilis provides remember { SystemClock.uptimeMillis() }) {
                RehberEkrani(rehber, geri = { rehberAcik = false }, kisiAc = { kisi = it }, ara = ara)
            }
        }

        AnimatedVisibility(tuslar, enter = slideInVertically(tween(380)) { it } + fadeIn(),
            exit = slideOutVertically(tween(280)) { it } + fadeOut()) {
            TuslarEkrani(rehber, geri = { tuslar = false }, kisiAc = { kisi = it }, ara = { tuslar = false; ara(it) },
                rehberAc = { rehberAcik = true })
        }

        AnimatedVisibility(kisi != null, enter = slideInHorizontally(tween(340)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(260)) { it } + fadeOut()) {
            val n = kisi ?: return@AnimatedVisibility
            val k = numaraAnahtari(n)
            @Suppress("UNUSED_EXPRESSION") favoriSurum
            CompositionLocalProvider(LocalAcilis provides remember(n) { SystemClock.uptimeMillis() }) {
            KisiEkrani(adBul(n), n, gecmis.filter { numaraAnahtari(it.numara) == k }, Tercih.favoriMi(n),
                geri = { kisi = null }, ara = { ara(n) }, mesaj = null,
                favoriDegistir = { Tercih.favoriDegistir(n); favoriSurum++ })
            }
        }

        AramaKatmani()
    }
}
