package com.erkan.hat

import androidx.lifecycle.lifecycleScope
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.sp
import com.erkan.hat.ui.sure
import com.erkan.hat.ui.numaraBicimi
import com.erkan.hat.ui.BirakmaKatmani
import com.erkan.hat.ui.numaraBirakmaAlani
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
import com.erkan.hat.ui.RehberEkrani
import com.erkan.hat.ui.Renk
import com.erkan.hat.ui.Sekme
import com.erkan.hat.ui.TusTakimiDugmesi
import com.erkan.hat.ui.TuslarEkrani
import com.erkan.hat.ui.GelenEkrani
import com.erkan.hat.ui.GelenArka
import com.erkan.hat.ui.GelenCevaplama
import com.erkan.hat.ui.Gorunum
import com.erkan.hat.ui.arkaPlanZemini
import com.erkan.hat.ui.pencereArkaPlaniniUygula
import android.os.Build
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
    // Android 12 ve öncesinde uygulama içinden seçilen dil (13+ sistem kendisi uygular).
    override fun attachBaseContext(taban: android.content.Context) = super.attachBaseContext(Dil.sar(taban))

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        katlanirDurumuIzle(lifecycleScope) { durus.value = it }
        // Arka plan (düz / duvar kâğıdı / bulanık / Mica): ayar değişince pencere hemen güncellenir.
        if (Build.VERSION.SDK_INT >= 31) {
            Gorunum.bulaniklikDestekli.value = windowManager.isCrossWindowBlurEnabled
            windowManager.addCrossWindowBlurEnabledListener(mainExecutor, bulaniklikDinleyici)
        }
        lifecycleScope.launch {
            androidx.compose.runtime.snapshotFlow {
                listOf(Gorunum.arkaPlan, Gorunum.bulaniklik, Gorunum.bulaniklikDestekli.value, Gorunum.tema)
            }.collect { pencereArkaPlaniniUygula() }
        }
        ekranYonunuIzle()
        if (savedInstanceState == null) isle(intent)
        setContent {
            val gecmisHazir by Telefon.gecmisHazir.collectAsStateWithLifecycle()
            ReportDrawnWhen { gecmisHazir }
            Uygulama()
        }
    }

    private val bulaniklikDinleyici = java.util.function.Consumer<Boolean> { Gorunum.bulaniklikDestekli.value = it }

    override fun onResume() {
        super.onResume()
        ikondanCevapsizlariAc()
        // "Bu kaynaktan yüklemeye izin ver" açılıp dönüldüyse bekleyen güncelleme devam eder.
        Guncelleme.izinDonusu(this)
    }

    /**
     * Uygulama ikonundan (rozetli) ya da son uygulamalardan açıldı ve görülmemiş cevapsız bildirimi duruyorsa
     * Aramalar > Cevapsız açılır. Bildirim temizlendiği için yalnız bir kez olur.
     */
    private fun ikondanCevapsizlariAc() {
        val eylem = intent?.action
        if (eylem != null && eylem != Intent.ACTION_MAIN) return
        val bekliyor = runCatching {
            getSystemService(android.app.NotificationManager::class.java).activeNotifications
                .any { it.id == Bildirim.NO_CEVAPSIZ }
        }.getOrDefault(false)
        if (!bekliyor) return
        CevapsizBildirim.hepsiniTemizle(applicationContext)
        acilacakAramalar.value = true
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= 31) runCatching { windowManager.removeCrossWindowBlurEnabledListener(bulaniklikDinleyici) }
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        Gorunum.sayfaGorunur(this, true)
        Guncelleme.gerekirseDenetle()
        Telefon.anaEkranGorunurlugu(true)
    }

    override fun onStop() {
        // Yüzer pencereler aşağıdaki bildirimle açılabilir: önce saydamlık kalkar.
        Gorunum.sayfaGorunur(this, false)
        Telefon.anaEkranGorunurlugu(false)
        // Hat arka plana geçince silinmeyi bekleyen kişi hemen silinir (uygulama kapatılsa da yarım kalmasın).
        if (!isChangingConfigurations) com.erkan.hat.ui.KisiSilme.uygula()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        isle(intent)
    }

    /** Bildirimden gelen Geri ara; başka uygulamalardan gelen numara çevirme (DIAL) ve arama (CALL) istekleri. */
    private fun isle(i: Intent?) {
        when (i?.action) {
            Bildirim.EYLEM_GERI_ARA -> {
                CevapsizBildirim.hepsiniTemizle(applicationContext)
                i.getStringExtra(Bildirim.EK_NUMARA)?.let { if (it.isNotBlank()) Telefon.ara(it) }
            }
            CevapsizBildirim.EYLEM_MESAJ -> CevapsizBildirim.numara(this, i)?.let { mesajGonder(this, it) }
            Bildirim.EYLEM_CEVAPSIZLAR -> {
                CevapsizBildirim.hepsiniTemizle(applicationContext)
                acilacakAramalar.value = true
            }
            EYLEM_ARAMA_EKLE -> aramaEkleIstegi.value = true
            EYLEM_KISI_AC -> i.getStringExtra(Bildirim.EK_NUMARA)?.takeIf { it.isNotBlank() }?.let { acilacakKisi.value = it }
            Intent.ACTION_VIEW -> if (i.data?.scheme == "content") geriYuklenecek.value = i.data
                else { KiraTakip.numaraIstegi(i); cevrilecek.value = i.data?.schemeSpecificPart.orEmpty() }
            Intent.ACTION_DIAL -> { KiraTakip.numaraIstegi(i); cevrilecek.value = i.data?.schemeSpecificPart.orEmpty() }
            Intent.ACTION_CALL -> i.data?.schemeSpecificPart?.let { if (it.isNotBlank()) Telefon.ara(it) }
        }
    }

    companion object {
        /** Tuş takımında açılacak numara (DIAL isteği); null: istek yok. */
        val cevrilecek = mutableStateOf<String?>(null)
        /** Dokunulan Hat yedeği (.hat): geri yükleme sayfası açılır. */
        val geriYuklenecek = mutableStateOf<android.net.Uri?>(null)
        /** İstatistik sayfası açık mı (Aramalar başlığındaki düğme). */
        val istatistikAcik = mutableStateOf(false)
        /** Ayarlar › Folio › Rehberle eşleştir: bütün sayfaların üstünde açılır. */
        val folioEslestirme = mutableStateOf(false)
        /** Cevapsız arama bildiriminden: Aramalar sayfası. */
        val acilacakAramalar = mutableStateOf(false)
        internal const val EYLEM_ARAMA_EKLE = "com.erkan.hat.ARAMA_EKLE"
        /** Widget'tan: bu numaranın kişi sayfasını aç. */
        internal const val EYLEM_KISI_AC = "com.erkan.hat.KISI_AC"
        internal val acilacakKisi = mutableStateOf<String?>(null)
        /** Ayarlar > Arama görselleri'nde dokunulan kişinin afişli gelen arama önizlemesi (numarası). */
        internal val afisOnizlemesi = mutableStateOf<String?>(null)
        /** Hat'ın kendi kaydet ekranı istendi (numara, boş olabilir); [com.erkan.hat.Kisiler.yeni]. */
        internal val kaydedilecek = mutableStateOf<String?>(null)
        /** Kişi sayfasındaki Düzenle: Hat'ın düzenleme ekranında açılacak kişi kimliği. */
        internal val duzenlenecek = mutableStateOf<Long?>(null)
        /** Fold duruşu: yarı katlı masa duruşunda tuş takımı menteşenin iki yanına bölünür. */
        internal val durus = mutableStateOf(EkranDurusu.NORMAL)
        internal val aramaEkleIstegi = mutableStateOf(false)
    }
}

/** Yana kaydırılan sayfaların sırası. Tuş takımı ve Ayarlar kaydırmayla gelmez, ayrı açılır. */
private val Sayfalar = listOf(Sekme.FAVORILER, Sekme.ARAMALAR, Sekme.REHBER)

@Composable
private fun Uygulama() {
    val ctx = LocalContext.current
    val rehber by Telefon.rehber.collectAsStateWithLifecycle()
    val gecmis by Telefon.gecmis.collectAsStateWithLifecycle()
    val gorusme by Telefon.gorusme.collectAsStateWithLifecycle()
    // Arama sürerken (çalıyor dışında: aranıyor ya da görüşmede) üstte "Görüşmeye dön" şeridi durur.
    val devamEden = gorusme?.takeIf { it.hal == AramaHali.GORUSMEDE || it.hal == AramaHali.ARANIYOR }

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
    var kisi by rememberSaveable { mutableStateOf<String?>(null) }
    /** Açık kaydet ekranının numarası (boş: numarasız yeni kişi); null kapalı. */
    var yeniKisi by rememberSaveable { mutableStateOf<String?>(null) }
    /** Açık düzenleme ekranının kişi kimliği; 0 kapalı. Kişi sayfası ([kisi]) üstünde açılır. */
    var duzenleId by rememberSaveable { mutableLongStateOf(0L) }
    var duzenleCikis by remember { mutableStateOf(false) }
    var bekleyenKisi by remember { mutableStateOf<String?>(null) }
    var favoriSurum by remember { mutableIntStateOf(0) }
    var eksik by remember { mutableStateOf(false) }
    var hazir by remember { mutableStateOf(true) }
    var onizleme by remember { mutableIntStateOf(0) }
    var gelenOnizlemeTemasi by rememberSaveable { mutableStateOf<GelenArka?>(null) }
    var gelenOnizlemeCevabi by rememberSaveable { mutableStateOf<GelenCevaplama?>(null) }
    var ilkNumara by rememberSaveable { mutableStateOf("") }
    var aramaEkle by rememberSaveable { mutableStateOf(false) }
    var sadeceCevapsiz by rememberSaveable { mutableStateOf(false) }
    // Cevapsız süzgeci bildirimden ya da rozetli ikondan açılışta kendiliğinden açıldıysa: uygulama arka plana
    // gidince ya da başka sekmeye geçilince kalkar; kullanıcı kendisi seçtiyse dokunulmaz.
    var kendiligindenCevapsiz by rememberSaveable { mutableStateOf(false) }
    val cevapsizSec: (Boolean) -> Unit = { sadeceCevapsiz = it; kendiligindenCevapsiz = false }
    fun cevapsizSuzgeciniKaldir() { if (kendiligindenCevapsiz) { sadeceCevapsiz = false; kendiligindenCevapsiz = false } }
    var gecmisSorgusu by rememberSaveable { mutableStateOf("") }
    val odakYoneticisi = androidx.compose.ui.platform.LocalFocusManager.current
    LifecycleResumeEffect(Unit) {
        eksik = izinEksik(ctx); hazir = varsayilanMi(ctx); Telefon.izinleriGuncelle()
        onPauseOrDispose { }
    }
    // Arka plana gidince arama kutuları boşalır ve klavye kapanır; dönüşte temiz bir ekran açılır.
    androidx.lifecycle.compose.LifecycleStartEffect(Unit) {
        onStopOrDispose {
            odakYoneticisi.clearFocus(force = true)
            gecmisSorgusu = ""
            com.erkan.hat.ui.AramaTemizligi.intValue++
            cevapsizSuzgeciniKaldir()
        }
    }
    // Aramalar sayfası ekrandayken cevapsızlar görülmüş sayılır: bildirim kalkar, geçmişte okundu olur.
    val aramalarGorunur = !ayarlar && kisi == null && sekme == Sekme.ARAMALAR
    LifecycleResumeEffect(aramalarGorunur) {
        if (aramalarGorunur) CevapsizBildirim.hepsiniTemizle(ctx.applicationContext)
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
    val kaydetIstegi = MainActivity.kaydedilecek.value
    LaunchedEffect(kaydetIstegi) {
        if (kaydetIstegi != null) {
            ayarlar = false; tuslar = false; ilkNumara = ""; aramaEkle = false
            yeniKisi = kaydetIstegi; MainActivity.kaydedilecek.value = null
        }
    }
    val kaydedildi: (String?) -> Unit = { n -> yeniKisi = null; if (n != null && com.erkan.hat.KisiKaydi.sonra == 0) kisi = n }
    val duzenlemeIstegi = MainActivity.duzenlenecek.value
    LaunchedEffect(duzenlemeIstegi) {
        if (duzenlemeIstegi != null) { duzenleId = duzenlemeIstegi; duzenleCikis = false; MainActivity.duzenlenecek.value = null }
    }
    val duzenlemeKapat: () -> Unit = {
        duzenleId = 0L; duzenleCikis = false
        bekleyenKisi?.let { kisi = it; bekleyenKisi = null }
    }
    val duzenlendi: (String?) -> Unit = { n -> duzenleId = 0L; duzenleCikis = false; kisi = bekleyenKisi ?: n ?: kisi; bekleyenKisi = null }
    val duzenlemeIptal: () -> Unit = { duzenleCikis = false; bekleyenKisi = null }
    val kisiSilindi: () -> Unit = { duzenleId = 0L; duzenleCikis = false; bekleyenKisi = null; kisi = null }
    // Fold'da kaydet ekranı açıkken soldan başka bir kişiye dokunulursa ekran kapanır, o kişi açılır. Düzenleme açıksa
    // seçim bekletilir: değişiklik varsa önce sorulur.
    var oncekiKisi by remember { mutableStateOf(kisi) }
    LaunchedEffect(kisi) {
        if (kisi != oncekiKisi) {
            if (kisi != null && yeniKisi != null) yeniKisi = null
            if (duzenleId != 0L) {
                if (kisi == null) duzenleId = 0L
                else { bekleyenKisi = kisi; kisi = oncekiKisi; duzenleCikis = true; return@LaunchedEffect }
            }
            oncekiKisi = kisi
        }
    }
    val kisiIstegi = MainActivity.acilacakKisi.value
    LaunchedEffect(kisiIstegi) {
        if (kisiIstegi != null) { ayarlar = false; tuslar = false; kisi = kisiIstegi; MainActivity.acilacakKisi.value = null }
    }
    val aramalarIstegi = MainActivity.acilacakAramalar.value
    LaunchedEffect(aramalarIstegi) {
        if (aramalarIstegi) {
            kisi = null
            tuslar = false
            aramaEkle = false
            onizleme = 0
            sadeceCevapsiz = true
            kendiligindenCevapsiz = true
            gecmisSorgusu = ""
            sekmeyeGit(Sekme.ARAMALAR)
            MainActivity.acilacakAramalar.value = false
        }
    }

    // Yalnız Aramalar'dan ayrılınca: Ayarlar'dan cevapsızlara gelirken sekme kısa süre başka sayfa görünebilir.
    var oncekiSekme by remember { mutableStateOf(sekme) }
    LaunchedEffect(sekme) {
        if (oncekiSekme == Sekme.ARAMALAR && sekme != Sekme.ARAMALAR) cevapsizSuzgeciniKaldir()
        oncekiSekme = sekme
    }

    val bilinmeyenAd = androidx.compose.ui.res.stringResource(R.string.bilinmeyen)
    fun adBul(n: String) = Telefon.kisiAdi(n) ?: gecmis.firstOrNull { numaraAnahtari(it.numara) == numaraAnahtari(n) && it.ad.isNotBlank() }?.ad
        ?: n.ifBlank { bilinmeyenAd }
    val ara: (String) -> Unit = { Telefon.ara(it) }

    fun tuslariKapat() {
        tuslar = false
        ilkNumara = ""
        aramaEkle = false
    }

    val afisOnizlemesi = MainActivity.afisOnizlemesi.value
    BackHandler(afisOnizlemesi != null) { MainActivity.afisOnizlemesi.value = null }
    BackHandler(onizleme != 0 || kisi != null || tuslar || ayarlar || yeniKisi != null || duzenleId != 0L) {
        when {
            duzenleId != 0L -> duzenleCikis = true
            yeniKisi != null -> yeniKisi = null
            aramaEkle -> tuslariKapat()
            onizleme != 0 -> onizleme = 0; kisi != null -> kisi = null; tuslar -> tuslariKapat()
            else -> ayarlar = false
        }
    }

    // Ayarlar sayfaların üstünde açılır; saydam arka planda (duvar kâğıdı / Mica) altındaki liste görünmesin diye
    // sayfalar Ayarlar ya da İstatistik açıkken gizlenir (İstatistik'in zemini de saydam; alttaki liste görünmesin).
    val ustSayfa = MainActivity.istatistikAcik.value || MainActivity.folioEslestirme.value
    val sayfaGorunurluk by androidx.compose.animation.core.animateFloatAsState(if (ayarlar || ustSayfa) 0f else 1f, tween(200), label = "sayfa")
    // Eşleştirme ekranı Ayarlar'ın üstünde açılır; saydam arka planda Ayarlar arkadan görünmesin.
    val ayarGorunurluk by androidx.compose.animation.core.animateFloatAsState(if (MainActivity.folioEslestirme.value) 0f else 1f, tween(200), label = "ayar")
    val icerik: @Composable BoxScope.() -> Unit = {
        // Dar ekranda kişi sayfası ve Ayarlar'daki arama ekranı önizlemesi listenin üstünde açılır; saydam arka planda
        // alttaki liste, Ayarlar ve alt çubuk görünmesin diye bunlar açıkken gizlenir.
        val altGorunurluk by androidx.compose.animation.core.animateFloatAsState(
            if ((kisi != null && !aramaEkle) || onizleme != 0 || ustSayfa || yeniKisi != null || duzenleId != 0L) 0f else 1f, tween(220), label = "alt")
        // Sayfalar yana kaydırılarak da değişir; alttaki çubuk aynı sayfaları gösterir.
        CompositionLocalProvider(LocalAcilis provides remember { SystemClock.uptimeMillis() }) {
          HorizontalPager(sayfa, Modifier.fillMaxSize().graphicsLayer { alpha = sayfaGorunurluk * altGorunurluk }.then(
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
                    sadeceCevapsiz, cevapsizSec, gecmisSorgusu, { gecmisSorgusu = it }, kisiAc = { kisi = it },
                    ayarlarAc = { sekmeyeGit(Sekme.AYARLAR) })
                Sekme.REHBER -> RehberEkrani(rehber, kisiAc = { kisi = it }, ara = ara)
                else -> {}
            }
          }
        }

        // Ayarlar kaydırmayla gelmez: çubuktan açılır, geri ya da başka sekmeyle kapanır.
        AnimatedVisibility(ayarlar, enter = fadeIn(tween(240)) + slideInVertically(tween(320)) { it / 30 },
            exit = fadeOut(tween(180))) {
            CompositionLocalProvider(LocalAcilis provides remember { SystemClock.uptimeMillis() }) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = altGorunurluk }.background(Renk.Sayfa)) {
                    AyarlarEkrani(BuildConfig.VERSION_NAME, onizlemeAcik = onizleme != 0) { ekran, tema, cevaplama ->
                        gelenOnizlemeTemasi = tema
                        gelenOnizlemeCevabi = cevaplama
                        onizleme = ekran
                    }
                }
            }
        }

        // Listeler çubuğun arkasında zemine karışarak kaybolur.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().height(84.dp)
            .graphicsLayer { alpha = altGorunurluk }.background(
            androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.65f to (if (Gorunum.saydam) Color.Black.copy(alpha = 0.45f) else Renk.Zemin))))
        // Ada: solda yüzen sekme hapı, sağda tuş takımı.
        // Sekme hapı ve tuş takımı düğmesi yan yana, aralarında boşluk: hap genişlese de düğmeye yapışmaz.
        // Gizliyken (kişi sayfası açık) dokunuşları da almasın.
        if (altGorunurluk > 0.01f) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
            .graphicsLayer { alpha = altGorunurluk }
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            GezinmeCubugu(sekme, { if (it == Sekme.TUSLAR) tuslar = true else sekmeyeGit(it) }, Modifier.weight(1f, fill = false))
            TusTakimiDugmesi({ tuslar = true }, Modifier.padding(start = 14.dp))
        }

        // Tuş takımından kişi açılınca takım altta açık kalır (geri ile dönülür); saydam arka planda kişi, kaydet ve
        // düzenleme sayfalarının arkasından görünmesin diye bunlar açıkken gizlenir.
        val tusGorunurluk by androidx.compose.animation.core.animateFloatAsState(
            if ((kisi != null && !aramaEkle) || yeniKisi != null || duzenleId != 0L) 0f else 1f, tween(220), label = "tus")
        AnimatedVisibility(tuslar, Modifier.graphicsLayer { alpha = tusGorunurluk }, enter = fadeIn(tween(240)), exit = fadeOut(tween(240))) {
            TuslarEkrani(rehber, ilkNumara, geri = ::tuslariKapat, kisiAc = { kisi = it; aramaEkle = false },
                ara = { tuslariKapat(); ara(it) },
                rehberAc = { tuslariKapat(); sekmeyeGit(Sekme.REHBER) },
                araHat = { n, h -> tuslariKapat(); Telefon.ara(n, h) },
                masaustu = MainActivity.durus.value == EkranDurusu.MASAUSTU)
        }

        AnimatedVisibility(kisi != null && !aramaEkle, enter = slideInHorizontally(tween(340)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(260)) { it } + fadeOut()) {
            val n = kisi ?: return@AnimatedVisibility
            val k = numaraAnahtari(n)
            @Suppress("UNUSED_EXPRESSION") favoriSurum
            // Düzenleme ekranı kişi sayfasının üstünde açılır; saydam arka planda (Mica / duvar kâğıdı) iki sayfa üst üste
            // binmesin diye düzenleme açıkken kişi sayfası gizlenir.
            val kisiGorunurluk by androidx.compose.animation.core.animateFloatAsState(
                if (duzenleId != 0L || yeniKisi != null) 0f else 1f, tween(220), label = "kisi")
            CompositionLocalProvider(LocalAcilis provides remember(n) { SystemClock.uptimeMillis() }) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = kisiGorunurluk }) {
            KisiEkrani(adBul(n), n, gecmis.filter { ayniNumara(it.numara, n) && !com.erkan.hat.ui.KayitSilme.gizliMi(it) }, Telefon.favoriMi(n),
                geri = { kisi = null }, ara = { ara(n) }, mesaj = { mesajGonder(ctx, n) },
                favoriDegistir = { Telefon.favoriDegistir(n); favoriSurum++ })
            }
            }
        }

        // Hat'ın kaydet ekranı (dar ekranda tam sayfa; alttaki sayfalar gizlenir).
        AnimatedVisibility(yeniKisi != null, enter = slideInHorizontally(tween(340)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(260)) { it } + fadeOut()) {
            val n = yeniKisi ?: return@AnimatedVisibility
            com.erkan.hat.ui.KisiKaydetEkrani(n, genis = false, kapat = { yeniKisi = null }, kaydedildi = kaydedildi)
        }

        // Hat'ın düzenleme ekranı (dar ekranda kişi sayfasının üstünde tam sayfa).
        AnimatedVisibility(duzenleId != 0L && kisi != null, enter = slideInHorizontally(tween(340)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(260)) { it } + fadeOut()) {
            val n = kisi ?: return@AnimatedVisibility
            val id = duzenleId.takeIf { it != 0L } ?: return@AnimatedVisibility
            androidx.compose.runtime.key(id) {
                com.erkan.hat.ui.KisiKaydetEkrani(n, genis = false, kapat = duzenlemeKapat, kaydedildi = duzenlendi, kisiId = id,
                    cikisIstegi = duzenleCikis, cikisIptal = duzenlemeIptal, silindi = kisiSilindi)
            }
        }

        // Görüşme sürerken altta "Görüşmeye dön" kartı (ekranın üstü dokunmaya kapalı olabilir). Alt çubuk olan
        // sayfalarda çubuğun hemen üstünde, kişi detayında en altta; tuş takımı açıkken gizli.
        val kartTabani = if (kisi != null) 14.dp else 88.dp
        AnimatedVisibility(devamEden != null && !tuslar && onizleme == 0,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = kartTabani),
            enter = fadeIn(tween(220)) + slideInVertically(tween(320)) { it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 2 }) {
            var son by remember { mutableStateOf<Arama?>(null) }
            if (devamEden != null) son = devamEden
            son?.let { GorusmeKarti(it) }
        }

        // Kaydırarak silinen kayıt için "Geri al": alt çubuğun (ve varsa görüşme kartının) üstünde.
        com.erkan.hat.ui.GeriAlCubugu(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
            .padding(bottom = kartTabani + if (devamEden != null) 66.dp else 0.dp))

        // Ayarlar'daki önizleme: seçilen görünümle örnek bir arama; düğmeler yalnızca önizlemeyi kapatır.
        if (onizleme != 0 && !aramaEkle) {
            val ornek = stringResource(R.string.ornek_kisi)
            if (onizleme == 1) {
                val tema = gelenOnizlemeTemasi ?: Gorunum.gelenArka
                val portre = if (tema == GelenArka.FOTO) remember(rehber) { rehber.firstOrNull { it.foto && it.kisiId > 0 } } else null
                var sessiz by remember { mutableStateOf(false) }
                GelenEkrani(ad = portre?.ad ?: ornek, numara = portre?.numara ?: "05550000000", kacinciArama = 1, sessiz = sessiz,
                    sessizDegistir = { sessiz = !sessiz }, mesaj = null, hatirlat = {}, cevapla = {}, reddet = {},
                    gorusmeyeGec = { onizleme = 2 }, kapandi = { onizleme = 0 }, arka = tema,
                    cevaplama = gelenOnizlemeCevabi ?: Gorunum.gelenCevaplama(tema), onizlemedenCik = { onizleme = 0 })
            } else {
                // Önizlemede düğmeler yalnız görünümü değiştirir; gerçek çağrıya dokunmaz.
                var ornekSessiz by remember { mutableStateOf(false) }
                var ornekBekle by remember { mutableStateOf(false) }
                // Fotoğraflı bir kişi varsa onunla: arka plandaki fotoğraf da önizlensin.
                val fotolu = remember(rehber) { rehber.firstOrNull { it.foto && it.kisiId > 0 } }
                GorusmeEkrani(ad = fotolu?.ad ?: ornek, numara = fotolu?.numara ?: "05550000000", baglandi = true, baglanma = remember { System.currentTimeMillis() },
                    sessiz = ornekSessiz, sessizDegistir = { ornekSessiz = !ornekSessiz }, tusGonder = {}, bitir = { onizleme = 0 },
                    ek = com.erkan.hat.Ek(beklemede = ornekBekle, bekletilebilir = true),
                    beklet = { ornekBekle = !ornekBekle }, aramaEkle = {})
            }
        }
        // Kişinin kendi afişiyle (seçili afiş ekranı görünümünde) örnek gelen arama.
        if (afisOnizlemesi != null && !aramaEkle) {
            var sessiz by remember { mutableStateOf(false) }
            val kapat = { MainActivity.afisOnizlemesi.value = null }
            GelenEkrani(ad = Telefon.kisiAdi(afisOnizlemesi) ?: numaraBicimi(afisOnizlemesi), numara = afisOnizlemesi,
                kacinciArama = 1, sessiz = sessiz, sessizDegistir = { sessiz = !sessiz }, mesaj = null, hatirlat = {},
                cevapla = {}, reddet = {}, gorusmeyeGec = kapat, kapandi = kapat, onizlemedenCik = kapat)
        }
    }
    // Görüşme kartı görünürken alttaki yüzen düğmeler (Yeni kişi, Bitti) kart kadar yukarı kalkar.
    CompositionLocalProvider(com.erkan.hat.ui.LocalAltEk provides if (devamEden != null && !tuslar) 66.dp else 0.dp) {
        // Başka uygulamadan (bölünmüş ekranda) sürüklenen numara bırakılınca tuş takımına yazılır.
        var birakUzerinde by remember { mutableStateOf(false) }
        BoxWithConstraints(Modifier.fillMaxSize().arkaPlanZemini()
            .numaraBirakmaAlani({ n -> MainActivity.cevrilecek.value = n }) { birakUzerinde = it }) {
            val genis = maxWidth >= 600.dp
            // İç ekran açılınca sağ bölme boş kalmasın: kimse seçili değilse en son aranan kişi gösterilir.
            // İç ekranda sağ bölme, kişi seçili değilken o sekmenin panosunu gösterir. Sekme değişince açık kişi kapanır,
            // yeni sekmenin panosu gelir. Ayarlar açıkken son sekmenin panosu kalır.
            var panoSekmesi by remember { mutableStateOf(Sekme.ARAMALAR) }
            LaunchedEffect(genis, sekme) {
                if (!genis || sekme == Sekme.AYARLAR) return@LaunchedEffect
                if (sekme != panoSekmesi) { panoSekmesi = sekme; kisi = null }
            }
            // İç ekranda iki bölme her zaman korunur: tuş takımı sol bölmede açılır, kişi sağda kalır. Ayarlar tam sayfa açılır.
            if (genis && onizleme == 0) {
                // Ayarlar tam sayfa açıkken alttaki iki bölme gizlenir: saydam arka planda (duvar kağıdı, bulanık, Mica)
                // Ayarlar'ın zemini saydam olduğundan kişi ve pano içeriğin arkasından görünürdü.
                Row(Modifier.fillMaxSize().graphicsLayer { alpha = sayfaGorunurluk }) {
                    Box(Modifier.weight(0.48f).fillMaxHeight()) {
                        CompositionLocalProvider(LocalAcilis provides remember { SystemClock.uptimeMillis() }) {
                            HorizontalPager(sayfa, Modifier.fillMaxSize().graphicsLayer { alpha = sayfaGorunurluk }.then(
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
                                        sadeceCevapsiz, cevapsizSec, gecmisSorgusu, { gecmisSorgusu = it }, kisiAc = { kisi = it },
                                        ayarlarAc = { sekmeyeGit(Sekme.AYARLAR) }, seciliNumara = kisi ?: yeniKisi?.takeIf { it.isNotBlank() })
                                    Sekme.REHBER -> RehberEkrani(rehber, kisiAc = { kisi = it }, ara = ara, seciliNumara = kisi ?: yeniKisi?.takeIf { it.isNotBlank() })
                                    else -> {}
                                }
                            }
                        }
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().height(84.dp).background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.65f to (if (Gorunum.saydam) Color.Black.copy(alpha = 0.45f) else Renk.Zemin))))
                        // Sekme hapı ve tuş takımı düğmesi yan yana, aralarında boşluk: hap genişlese de düğmeye yapışmaz.
                        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
                            GezinmeCubugu(sekme, { if (it == Sekme.TUSLAR) tuslar = true else sekmeyeGit(it) }, Modifier.weight(1f, fill = false))
                            TusTakimiDugmesi({ tuslar = true }, Modifier.padding(start = 14.dp))
                        }
                        androidx.compose.animation.AnimatedVisibility(devamEden != null && !tuslar,
                            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 88.dp),
                            enter = fadeIn(tween(220)) + slideInVertically(tween(320)) { it / 2 },
                            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 2 }) {
                            devamEden?.let { GorusmeKarti(it) }
                        }
                        // Tuş takımı sol bölmenin üstünde yüzer; sağdaki kişi açık kalır.
                        androidx.compose.animation.AnimatedVisibility(tuslar, enter = fadeIn(tween(240)), exit = fadeOut(tween(240))) {
                            TuslarEkrani(rehber, ilkNumara, geri = ::tuslariKapat, kisiAc = { kisi = it; aramaEkle = false },
                                ara = { tuslariKapat(); ara(it) },
                                rehberAc = { tuslariKapat(); sekmeyeGit(Sekme.REHBER) },
                                araHat = { n, h -> tuslariKapat(); Telefon.ara(n, h) },
                masaustu = MainActivity.durus.value == EkranDurusu.MASAUSTU)
                        }
                        com.erkan.hat.ui.GeriAlCubugu(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                            .padding(bottom = 88.dp + if (devamEden != null) 66.dp else 0.dp))
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight().background(Renk.Cizgi))
                    Box(Modifier.weight(0.52f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        val secili = kisi
                        val kaydedilen = yeniKisi
                        if (kaydedilen != null) {
                            com.erkan.hat.ui.KisiKaydetEkrani(kaydedilen, genis = true, kapat = { yeniKisi = null }, kaydedildi = kaydedildi)
                        } else if (secili != null && duzenleId != 0L) {
                            androidx.compose.runtime.key(duzenleId) {
                                com.erkan.hat.ui.KisiKaydetEkrani(secili, genis = true, kapat = duzenlemeKapat, kaydedildi = duzenlendi,
                                    kisiId = duzenleId, cikisIstegi = duzenleCikis, cikisIptal = duzenlemeIptal, silindi = kisiSilindi)
                            }
                        } else if (secili != null) {
                            @Suppress("UNUSED_EXPRESSION") favoriSurum
                            CompositionLocalProvider(LocalAcilis provides remember(secili) { SystemClock.uptimeMillis() }) {
                                KisiEkrani(adBul(secili), secili,
                                    gecmis.filter { ayniNumara(it.numara, secili) && !com.erkan.hat.ui.KayitSilme.gizliMi(it) },
                                    Telefon.favoriMi(secili),
                                    geri = { kisi = null }, ara = { ara(secili) }, mesaj = { mesajGonder(ctx, secili) },
                                    favoriDegistir = { Telefon.favoriDegistir(secili); favoriSurum++ })
                            }
                            com.erkan.hat.ui.PanoyaDonDugmesi(Modifier.align(Alignment.TopEnd)) { kisi = null }
                        } else {
                            androidx.compose.animation.AnimatedContent(panoSekmesi, label = "pano",
                                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) }) { ps ->
                                when (ps) {
                                    Sekme.REHBER -> com.erkan.hat.ui.RehberPanosu(rehber, gecmis, kisiAc = { kisi = it })
                                    Sekme.FAVORILER -> com.erkan.hat.ui.FavorilerPanosu(gecmis, favoriSurum, kisiAc = { kisi = it },
                                        favorile = { Telefon.favoriDegistir(it); favoriSurum++ })
                                    else -> com.erkan.hat.ui.AramalarPanosu(gecmis, kisiAc = { kisi = it }, ara = ara)
                                }
                            }
                        }
                    }
                }
                // İç ekranda Ayarlar iki bölmenin üstünde tam sayfa açılır: solda bölümler, sağda içerik; ✕ ile kapanır.
                androidx.compose.animation.AnimatedVisibility(ayarlar, enter = fadeIn(tween(240)) + slideInVertically(tween(320)) { it / 30 },
                    exit = fadeOut(tween(180))) {
                    CompositionLocalProvider(LocalAcilis provides remember { SystemClock.uptimeMillis() }) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = ayarGorunurluk }.background(Renk.Sayfa)) {
                            AyarlarEkrani(BuildConfig.VERSION_NAME, onizlemeAcik = onizleme != 0, kapat = { ayarlar = false }) { ekran, tema, cevaplama ->
                                gelenOnizlemeTemasi = tema
                                gelenOnizlemeCevabi = cevaplama
                                onizleme = ekran
                            }
                            androidx.compose.animation.AnimatedVisibility(devamEden != null,
                                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp),
                                enter = fadeIn(tween(220)), exit = fadeOut(tween(180))) {
                                devamEden?.let { GorusmeKarti(it) }
                            }
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxSize(), content = icerik)
            }
            com.erkan.hat.ui.GuncellemeSayfasi()
            // Giden arama tercihi "her seferinde sor" ise: hangi hatla?
            val hatSorusu by Telefon.hatSorusu.collectAsStateWithLifecycle()
            val hatlar by Hatlar.liste.collectAsStateWithLifecycle()
            hatSorusu?.let { n ->
                com.erkan.hat.ui.HatSecimSayfasi(n, hatlar, sec = { h, hatirla -> Telefon.hatlaAra(n, h, hatirla) },
                    vazgec = Telefon::hatSorusunuKapat)
            }
            if (MainActivity.istatistikAcik.value) com.erkan.hat.ui.IstatistikEkrani({ MainActivity.istatistikAcik.value = false })
            if (MainActivity.folioEslestirme.value) com.erkan.hat.ui.FolioEslestirmeEkrani({ MainActivity.folioEslestirme.value = false })
            MainActivity.geriYuklenecek.value?.let { u -> com.erkan.hat.ui.GeriYuklemeSayfasi(u, { MainActivity.geriYuklenecek.value = null }) }
            BirakmaKatmani(birakUzerinde, stringResource(R.string.birak_tuslara))
        }
    }
}

/** Altta, görüşmeye geri dönüş kartı: kişi, süre ve "Dön". Kartın tamamı dokunulabilir. */
@Composable
internal fun GorusmeKarti(arama: Arama) {
    val kimlik = arama.kimlik ?: return
    val ctx = LocalContext.current
    val ek by Telefon.ek.collectAsStateWithLifecycle()
    var gecen by remember(arama.baglanma) { mutableStateOf(0L) }
    LaunchedEffect(arama.baglanma) {
        if (arama.baglanma <= 0L) return@LaunchedEffect
        while (true) {
            val sureMs = (System.currentTimeMillis() - arama.baglanma).coerceAtLeast(0L)
            gecen = sureMs / 1000L
            delay(1000L - sureMs % 1000L)
        }
    }
    val ad = Telefon.kisiAdi(arama.numara) ?: arama.numara.ifBlank { stringResource(R.string.bilinmeyen) }
    val durum = when {
        arama.hal != AramaHali.GORUSMEDE -> stringResource(R.string.araniyor)
        ek.beklemede -> stringResource(R.string.beklemede) + " · " + sure(gecen)
        else -> stringResource(R.string.gorusmede) + " · " + sure(gecen)
    }
    val sekil = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
    androidx.compose.foundation.layout.Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(56.dp)
            .androidx_shadow(sekil).clip(sekil)
            .background((if (ek.beklemede) Renk.Sari else Renk.Nane).let { r -> androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(androidx.compose.ui.graphics.lerp(r, androidx.compose.ui.graphics.Color.White, 0.16f), r)) })
            .clickable(role = Role.Button) {
                if (Telefon.cagri(kimlik) != null) ctx.startActivity(GelenActivity.niyet(ctx, kimlik, gorusme = true))
            }
            .padding(start = 9.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
    ) {
        com.erkan.hat.ui.Avatar(ad, 38.dp, numara = arama.numara)
        Column(Modifier.weight(1f)) {
            Text(ad, style = yazi(14.sp, 800, Renk.NaneKoyu), maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(durum, style = yazi(12.sp, 600, Renk.NaneKoyu.copy(alpha = 0.75f)).copy(fontFeatureSettings = "tnum"), maxLines = 1)
        }
        androidx.compose.foundation.layout.Row(
            Modifier.height(40.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(Renk.NaneKoyu)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        ) {
            Text(stringResource(R.string.don), style = yazi(13.sp, 800, if (ek.beklemede) Renk.Sari else Renk.Nane))
            com.erkan.hat.ui.Ikon(com.erkan.hat.ui.Simge.GIDEN_OK, if (ek.beklemede) Renk.Sari else Renk.Nane, 15.dp, kalinlik = 2.6f)
        }
    }
}

private fun Modifier.androidx_shadow(sekil: androidx.compose.ui.graphics.Shape) =
    this.then(Modifier.shadow(16.dp, sekil, ambientColor = androidx.compose.ui.graphics.Color.Black,
        spotColor = androidx.compose.ui.graphics.Color.Black))
