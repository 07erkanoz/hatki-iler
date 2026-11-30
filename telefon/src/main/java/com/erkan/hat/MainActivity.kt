package com.erkan.hat

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.ReportDrawnWhen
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
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.sp
import com.erkan.hat.ui.sure
import com.erkan.hat.ui.yazi
import com.erkan.hat.ui.mesajGonder
import kotlinx.coroutines.delay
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
import com.erkan.hat.ui.GelenEkrani
import com.erkan.hat.ui.GorusmeEkrani
import com.erkan.hat.ui.varsayilanMi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.preferredFrameRate
import com.erkan.hat.ui.izinEksik

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) isle(intent)
        setContent {
            val gecmisHazir by Telefon.gecmisHazir.collectAsStateWithLifecycle()
            ReportDrawnWhen { gecmisHazir }
            Uygulama()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        isle(intent)
    }

    /** Bildirimden gelen Geri ara; başka uygulamalardan gelen numara çevirme (DIAL) ve arama (CALL) istekleri. */
    private fun isle(i: Intent?) {
        when (i?.action) {
            Bildirim.EYLEM_GERI_ARA -> {
                CevapsizBildirim.okundu(applicationContext, i)
                i.getStringExtra(Bildirim.EK_NUMARA)?.let { if (it.isNotBlank()) Telefon.ara(it) }
            }
            CevapsizBildirim.EYLEM_MESAJ -> CevapsizBildirim.numara(this, i)?.let { mesajGonder(this, it) }
            Bildirim.EYLEM_SOHBET -> i.getStringExtra(Bildirim.EK_NUMARA)?.let { if (it.isNotBlank()) acilacakSohbet.value = it }
            Bildirim.EYLEM_CEVAPSIZLAR -> {
                CevapsizBildirim.okundu(applicationContext, i)
                acilacakAramalar.value = true
            }
            EYLEM_ARAMA_EKLE -> aramaEkleIstegi.value = true
            Intent.ACTION_DIAL, Intent.ACTION_VIEW -> cevrilecek.value = i.data?.schemeSpecificPart.orEmpty()
            Intent.ACTION_CALL -> i.data?.schemeSpecificPart?.let { if (it.isNotBlank()) Telefon.ara(it) }
        }
    }

    companion object {
        /** Tuş takımında açılacak numara (DIAL isteği); null: istek yok. */
        val cevrilecek = mutableStateOf<String?>(null)
        /** Bildirimden açılacak yazışma. */
        val acilacakSohbet = mutableStateOf<String?>(null)
        /** Cevapsız arama bildiriminden: Aramalar sayfası. */
        val acilacakAramalar = mutableStateOf(false)
        internal const val EYLEM_ARAMA_EKLE = "com.erkan.hat.ARAMA_EKLE"
        internal val aramaEkleIstegi = mutableStateOf(false)
    }
}

/** Yana kaydırılan sayfaların sırası. Tuş takımı ve Ayarlar kaydırmayla gelmez, ayrı açılır. */
private val Sayfalar = listOf(Sekme.FAVORILER, Sekme.ARAMALAR, Sekme.MESAJLAR)

@Composable
private fun Uygulama() {
    val ctx = LocalContext.current
    val rehber by Telefon.rehber.collectAsStateWithLifecycle()
    val gecmis by Telefon.gecmis.collectAsStateWithLifecycle()
    val gorusme by Telefon.gorusme.collectAsStateWithLifecycle()
    val devamEden = gorusme?.takeIf { it.hal == AramaHali.GORUSMEDE }
    val konusmalar by Mesajlar.konusmalar.collectAsStateWithLifecycle()
    val mesajlar by Mesajlar.mesajlar.collectAsStateWithLifecycle()
    var smsIzni by remember { mutableStateOf(Mesajlar.izinVar()) }
    val smsIste = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { smsIzni = Mesajlar.izinVar(); Mesajlar.yenile() }
    var sohbet by rememberSaveable { mutableStateOf<String?>(null) }

    val sayfa = rememberPagerState(initialPage = Sayfalar.indexOf(Sekme.ARAMALAR)) { Sayfalar.size }
    var ayarlar by rememberSaveable { mutableStateOf(izinEksik(ctx)) }
    val sekme = if (ayarlar) Sekme.AYARLAR else Sayfalar[sayfa.targetPage]
    val kapsam = rememberCoroutineScope()
    fun sekmeyeGit(s: Sekme) {
        if (s == Sekme.AYARLAR) { ayarlar = true; return }
        ayarlar = false
        kapsam.launch { sayfa.animateScrollToPage(Sayfalar.indexOf(s)) }
    }
    var tuslar by rememberSaveable { mutableStateOf(false) }
    var rehberAcik by rememberSaveable { mutableStateOf(false) }
    var kisi by rememberSaveable { mutableStateOf<String?>(null) }
    var favoriSurum by remember { mutableIntStateOf(0) }
    var eksik by remember { mutableStateOf(false) }
    var hazir by remember { mutableStateOf(true) }
    var onizleme by remember { mutableIntStateOf(0) }
    var ilkNumara by rememberSaveable { mutableStateOf("") }
    var aramaEkle by rememberSaveable { mutableStateOf(false) }
    var sadeceCevapsiz by rememberSaveable { mutableStateOf(false) }
    var gecmisSorgusu by rememberSaveable { mutableStateOf("") }
    LifecycleResumeEffect(Unit) {
        eksik = izinEksik(ctx); hazir = varsayilanMi(ctx); smsIzni = Mesajlar.izinVar(); Telefon.izinleriGuncelle(); Mesajlar.yenile()
        onPauseOrDispose { }
    }
    val istek = MainActivity.cevrilecek.value
    LaunchedEffect(istek) { if (istek != null) { ilkNumara = istek; tuslar = true; MainActivity.cevrilecek.value = null } }
    val eklemeIstegi = MainActivity.aramaEkleIstegi.value
    LaunchedEffect(eklemeIstegi) {
        if (eklemeIstegi) {
            tuslar = true
            aramaEkle = true
            MainActivity.aramaEkleIstegi.value = false
        }
    }
    val sohbetIstegi = MainActivity.acilacakSohbet.value
    LaunchedEffect(sohbetIstegi) {
        if (sohbetIstegi != null) { ayarlar = false; kisi = null; sohbet = sohbetIstegi; MainActivity.acilacakSohbet.value = null }
    }
    val aramalarIstegi = MainActivity.acilacakAramalar.value
    LaunchedEffect(aramalarIstegi) {
        if (aramalarIstegi) {
            sohbet = null
            kisi = null
            tuslar = false
            aramaEkle = false
            rehberAcik = false
            onizleme = 0
            sadeceCevapsiz = true
            gecmisSorgusu = ""
            sekmeyeGit(Sekme.ARAMALAR)
            MainActivity.acilacakAramalar.value = false
        }
    }

    fun adBul(n: String) = Telefon.kisiAdi(n) ?: gecmis.firstOrNull { numaraAnahtari(it.numara) == numaraAnahtari(n) && it.ad.isNotBlank() }?.ad
        ?: n.ifBlank { ctx.getString(R.string.bilinmeyen) }
    val ara: (String) -> Unit = { Telefon.ara(it) }

    fun tuslariKapat() {
        tuslar = false
        ilkNumara = ""
        aramaEkle = false
    }

    BackHandler(onizleme != 0 || kisi != null || tuslar || rehberAcik || ayarlar) {
        when {
            aramaEkle -> tuslariKapat()
            onizleme != 0 -> onizleme = 0; kisi != null -> kisi = null; tuslar -> tuslariKapat()
            rehberAcik -> rehberAcik = false; else -> ayarlar = false
        }
    }

    val icerik: @Composable BoxScope.() -> Unit = {
        // Sayfalar yana kaydırılarak da değişir; alttaki çubuk aynı sayfaları gösterir.
        CompositionLocalProvider(LocalAcilis provides remember { SystemClock.uptimeMillis() }) {
          HorizontalPager(sayfa, Modifier.fillMaxSize().then(
              if (sayfa.isScrollInProgress) Modifier.preferredFrameRate(FrameRateCategory.High) else Modifier
          ), beyondViewportPageCount = 1, key = { Sayfalar[it] }) { i ->
            when (Sayfalar[i]) {
                Sekme.FAVORILER -> {
                    val favoriler = remember(rehber, gecmis, favoriSurum) {
                        Telefon.favoriler().map { n ->
                            Favori(adBul(n), n, gecmis.firstOrNull { ayniNumara(it.numara, n) })
                        }
                    }
                    FavorilerEkrani(favoriler, gecmis, ::adBul, kisiAc = { kisi = it }, ara = ara,
                        cikar = { Telefon.favoriDegistir(it); favoriSurum++ },
                        tasi = { n, yon -> Telefon.favoriTasi(n, yon); favoriSurum++ },
                        tasiya = { n, h -> Telefon.favoriTasiya(n, h); favoriSurum++ })
                }
                Sekme.ARAMALAR -> AramalarEkrani(gecmis, rehber, hazir, eksik,
                    sadeceCevapsiz, { sadeceCevapsiz = it }, gecmisSorgusu, { gecmisSorgusu = it }, kisiAc = { kisi = it },
                    ayarlarAc = { sekmeyeGit(Sekme.AYARLAR) }, rehberAc = { rehberAcik = true })
                Sekme.MESAJLAR -> MesajlarEkrani(konusmalar, smsIzni,
                    izinIste = { smsIste.launch(arrayOf(android.Manifest.permission.READ_SMS, android.Manifest.permission.SEND_SMS)) },
                    ac = { sohbet = it })
                else -> {}
            }
          }
        }

        // Ayarlar kaydırmayla gelmez: çubuktan açılır, geri ya da başka sekmeyle kapanır.
        AnimatedVisibility(ayarlar, enter = fadeIn(tween(240)) + slideInVertically(tween(320)) { it / 30 },
            exit = fadeOut(tween(180))) {
            CompositionLocalProvider(LocalAcilis provides remember { SystemClock.uptimeMillis() }) {
                Box(Modifier.fillMaxSize().background(Renk.Zemin)) {
                    AyarlarEkrani(BuildConfig.VERSION_NAME) { onizleme = it }
                }
            }
        }

        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp)) {
            GezinmeCubugu(sekme, konusmalar.sumOf { it.okunmamis }, { if (it == Sekme.TUSLAR) tuslar = true else sekmeyeGit(it) })
            TusTakimiDugmesi({ tuslar = true }, Modifier.align(Alignment.TopCenter).offset(y = (-22).dp))
        }

        AnimatedVisibility(rehberAcik && !aramaEkle, enter = slideInHorizontally(tween(340)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(260)) { it } + fadeOut()) {
            CompositionLocalProvider(LocalAcilis provides remember { SystemClock.uptimeMillis() }) {
                RehberEkrani(rehber, geri = { rehberAcik = false }, kisiAc = { kisi = it }, ara = ara)
            }
        }

        AnimatedVisibility(tuslar, enter = fadeIn(tween(240)), exit = fadeOut(tween(240))) {
            TuslarEkrani(rehber, ilkNumara, geri = ::tuslariKapat, kisiAc = { kisi = it; aramaEkle = false },
                ara = { tuslariKapat(); ara(it) },
                rehberAc = { rehberAcik = true; aramaEkle = false })
        }

        AnimatedVisibility(kisi != null && !aramaEkle, enter = slideInHorizontally(tween(340)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(260)) { it } + fadeOut()) {
            val n = kisi ?: return@AnimatedVisibility
            val k = numaraAnahtari(n)
            @Suppress("UNUSED_EXPRESSION") favoriSurum
            CompositionLocalProvider(LocalAcilis provides remember(n) { SystemClock.uptimeMillis() }) {
            KisiEkrani(adBul(n), n, gecmis.filter { ayniNumara(it.numara, n) }, Telefon.favoriMi(n),
                geri = { kisi = null }, ara = { ara(n) }, mesaj = { sohbet = n },
                favoriDegistir = { Telefon.favoriDegistir(n); favoriSurum++ })
            }
        }

        AnimatedVisibility(sohbet != null && !aramaEkle, enter = slideInHorizontally(tween(320)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(240)) { it } + fadeOut()) {
            val n = sohbet ?: return@AnimatedVisibility
            com.erkan.hat.ui.KonusmaEkrani(n, mesajlar, geri = { sohbet = null }, ara = { ara(n) })
        }

        // Ayarlar'daki önizleme: seçilen görünümle örnek bir arama; düğmeler yalnızca önizlemeyi kapatır.
        AnimatedVisibility(onizleme != 0 && !aramaEkle, enter = fadeIn(tween(300)), exit = fadeOut(tween(220))) {
            val ornek = stringResource(R.string.ornek_kisi)
            if (onizleme == 1) GelenEkrani(ad = ornek, numara = "05550000000", kacinciArama = 1, sessiz = false,
                sessizDegistir = {}, mesaj = null, hatirlat = {}, cevapla = {}, reddet = {},
                gorusmeyeGec = { onizleme = 2 }, kapandi = { onizleme = 0 })
            else GorusmeEkrani(ad = ornek, numara = "05550000000", baglandi = true, baglanma = remember { System.currentTimeMillis() },
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = { onizleme = 0 })
        }
    }
    Column(Modifier.fillMaxSize().background(Renk.Zemin).then(
        if (devamEden != null) Modifier.statusBarsPadding() else Modifier
    )) {
        if (devamEden != null) GorusmeyeDon(devamEden)
        Box(Modifier.weight(1f).fillMaxWidth(), content = icerik)
    }
}

@Composable
private fun GorusmeyeDon(arama: Arama) {
    val kimlik = arama.kimlik ?: return
    val ctx = LocalContext.current
    var gecen by remember(arama.baglanma) { mutableStateOf(0L) }
    LaunchedEffect(arama.baglanma) {
        if (arama.baglanma <= 0L) return@LaunchedEffect
        while (true) {
            val sureMs = (System.currentTimeMillis() - arama.baglanma).coerceAtLeast(0L)
            gecen = sureMs / 1000L
            delay(1000L - sureMs % 1000L)
        }
    }
    val baslik = if (arama.baglanma > 0L) stringResource(R.string.gorusmeye_don_sure, sure(gecen))
        else stringResource(R.string.gorusmeye_don)
    Text(baslik, style = yazi(15.sp, 700, Renk.NaneKoyu),
        modifier = Modifier.fillMaxWidth().background(Renk.Nane).clickable(role = Role.Button) {
            if (Telefon.cagri(kimlik) != null) ctx.startActivity(GelenActivity.niyet(ctx, kimlik, gorusme = true))
        }.padding(horizontal = 20.dp, vertical = 14.dp))
}
