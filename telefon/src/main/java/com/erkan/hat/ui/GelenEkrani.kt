@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.erkan.hat.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.collectAsState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

internal const val GELEN_CAGRI_GECISI_MS = 240
private val CevapRengi = Color(0xFF8ADBB1)
private val CevapMetni = Color(0xFF10271D)
private val RetRengi = Color(0xFFF2A8AE)
private val RetZemini = Color(0xFF46272E)

/**
 * Gelen arama (tasarim/Gelen.dc.html): 64 çubuklu ses halkası, dönen tarama, akan büyük yazılar ve
 * sağa cevaplama / sola reddetme kaydırıcısı.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GelenEkrani(
    ad: String, numara: String, kacinciArama: Int, sessiz: Boolean,
    sessizDegistir: () -> Unit, mesaj: (() -> Unit)?, hatirlat: () -> Unit,
    cevapla: () -> Unit, reddet: () -> Unit, gorusmeyeGec: () -> Unit, kapandi: () -> Unit,
    arka: GelenArka = Gorunum.gelenArka,
    cevaplama: GelenCevaplama = Gorunum.gelenCevaplama(arka),
    onizlemedenCik: (() -> Unit)? = null,
    hat: String = "",
    hatKimligi: String = "",
    mesajlaReddet: ((String) -> Unit)? = null,
    /** Operatörün numara doğrulaması: 1 doğrulandı, 2 doğrulanamadı (yalnız rehberde olmayanlarda gösterilir). */
    dogrulama: Int = 0,
    /** Kira Takip kiracısıysa kart (kilitliyken tutarlar gizli). */
    kira: com.erkan.hat.KiraKarti? = null,
    /** Folio müvekkiliyse kart ve ayrıntı (kilitliyken ayara göre yalnız "Folio · müvekkil"). */
    folio: com.erkan.hat.FolioKarti? = null,
    folioAyrinti: com.erkan.hat.FolioAyrinti? = null,
    /** Numara birden çok müvekkile çıktıysa adaylar; kart avukat seçince açılır. */
    folioAdaylar: List<com.erkan.hat.FolioKarti> = emptyList(),
    folioAdaySec: ((com.erkan.hat.FolioKarti) -> Unit)? = null,
    /** Yalnız ekran görüntüsü testleri: genel videonun kapağı yerine bu resimle çizilir. */
    genelOrnek: androidx.compose.ui.graphics.ImageBitmap? = null,
    /** Yalnız ekran görüntüsü testleri: kişiye özel resim afişi yerine bu resimle çizilir. */
    ozelOrnek: androidx.compose.ui.graphics.ImageBitmap? = null,
    /**
     * Giden arama (karşı taraf açana kadar): ekran gelen aramanın afiş düzeniyle çizilir, yalnız kabul et kaydırıcısı
     * ve Mesaj/Sessize al/Hatırlat yerine bu görüşme düğmeleri gelir. Parametre geniş (iç ekran) düzende mi.
     */
    giden: (@Composable (Boolean) -> Unit)? = null,
) {
    val renk = if (arka == GelenArka.IZ) HatIzi.renk(numara) else isikRengi(Renk.kisi(ad))
    val yogunluk = LocalDensity.current
    val dokunma = LocalHapticFeedback.current
    val gorunum = LocalView.current
    val kapsam = rememberCoroutineScope()
    val MAX = with(yogunluk) { 128.dp.toPx() }
    val ESIK = with(yogunluk) { 104.dp.toPx() }

    val dx = remember { Animatable(0f) }
    var surukluyor by remember { mutableStateOf(false) }
    // Geniş ekranda tema çizimi avatara hizalanır: ekranın, sol sütunun ve avatarın konumu.
    var ekranKoord by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    var odak by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var odakMerkez by remember { mutableStateOf<Offset?>(null) }
    var sonuc by remember { mutableIntStateOf(0) } // 0 sürüyor, 1 cevaplandı, -1 reddedildi
    var hizliYanitAcik by remember { mutableStateOf(false) }
    var gecen by remember { mutableLongStateOf(0L) }
    LaunchedEffect(sonuc) { while (sonuc == 0) { delay(1000); gecen++ } }
    val hareketli = cagriHareketli()
    LaunchedEffect(sonuc, hareketli) {
        if (sonuc != 0) {
            if (hareketli) delay(GELEN_CAGRI_GECISI_MS.toLong())
            if (sonuc > 0) gorusmeyeGec() else kapandi()
        }
    }

    // dx yalnız çizimde okunur: kaydırırken bütün ekran her karede yeniden kurulmasın.

    fun bitir(v: Int, reddetEylemi: () -> Unit = reddet) {
        sonuc = v
        if (Build.VERSION.SDK_INT >= 30) {
            gorunum.performHapticFeedback(if (v == 1) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT)
        } else {
            dokunma.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        if (hareketli) kapsam.launch { dx.animateTo(if (v == 1) MAX else -MAX, tween(150)) }
        if (v == 1) cevapla() else reddetEylemi()
    }

    val sonsuz = if (hareketli && arka == GelenArka.HALKA) rememberInfiniteTransition(label = "gelen") else null
    val flas = sonsuz?.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "flas")
    // Kişiye özel arama afişi: varsa onun görseli tam ekran gösterilir (rehber fotoğrafı, seçilen resim ya da renk).
    // Slayt: resimler Ayarlar'daki süreyle sırayla değişir. Video: kapak resmi altta, video hazır olunca üstünde oynar.
    val afis = if (genelOrnek != null) com.erkan.hat.Afis(com.erkan.hat.AfisTuru.VIDEO, numara = com.erkan.hat.Afisler.GENEL)
        else if (ozelOrnek != null) com.erkan.hat.Afis(com.erkan.hat.AfisTuru.RESIM, numara = numara)
        else gelenAfisi(numara)
    // Genel video herkes için aynı: arkada oynar, önde kişinin fotoğrafı ve temanın avatar animasyonu durur.
    // Kişiye özel görselde ise görsel tam ekrandır, isim alta iner.
    val genelMi = afis?.numara == com.erkan.hat.Afisler.GENEL
    // Genel videoda dosyalar "_genel" adıyla durur; kişinin kendi afişinde kişinin numarasıyla.
    val afisKaynagi = if (afis?.numara == com.erkan.hat.Afisler.GENEL) com.erkan.hat.Afisler.GENEL else numara
    val ortak = LocalCagriVideosu.current
    val afisGorsel by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, afisKaynagi, afis, ortak) {
        value = if (ortak != null) ortak.kapak else genelOrnek ?: ozelOrnek ?: afis?.let { com.erkan.hat.Afisler.gorsel(afisKaynagi, it)?.asImageBitmap() }
    }
    val slayt = slaytResimleri(numara, afis)
    val slaytSira = slaytSirasi(slayt.size)
    val rehberFotosu = if (arka == GelenArka.FOTO || afis?.tur == com.erkan.hat.AfisTuru.FOTO) kisiFotosu(ad, numara, portre = true) else null
    val foto = slayt.getOrNull(slaytSira) ?: afisGorsel ?: rehberFotosu
    val video = if (LocalCagriHareketi.current != null) ortak?.dosya else remember(numara, afis) {
        if (afis?.tur == com.erkan.hat.AfisTuru.VIDEO && com.erkan.hat.Afisler.videoOynasin())
            com.erkan.hat.Afisler.videoDosyasi(afisKaynagi).takeIf { it.exists() } else null
    }

    // Kişiye özel afiş (genel video değil): görünümü Ayarlar > Arama görselleri > Afiş ekranı belirler.
    val stil = if (afis != null && !genelMi && foto != null) com.erkan.hat.Afisler.ekranStili else null
    val afisTonu = if (stil != null && com.erkan.hat.Afisler.afisRengi) remember(foto) { foto?.let(::baskinRenk) } else null
    val vurgu = afisTonu ?: temaVurgusu(arka, renk)
    // Fold açık iç ekran / geniş pencere: sol yarı kişi ve temanın animasyonu, sağ yarı karar alanı (son aramalar,
    // not, hızlı yanıt ve cevaplama). Dar ekranda eskisi gibi tek sütun.
    val yapilandirma = androidx.compose.ui.platform.LocalConfiguration.current
    val genis = yapilandirma.screenWidthDp >= 600 && yapilandirma.screenHeightDp >= 460 && onizlemedenCik == null
    // Geniş ekranda afiş sol sütuna, yüz ortaya gelecek şekilde yerleşir.
    val yuzOdakli = stil != null && genis && com.erkan.hat.Afisler.yuzuOneAl

    // Video oynarken (ya da testte örnek kapakla) ve kişiye özel resim/slayt afişinde düğmeler buzlu cam olur.
    // Düğmelerin camı her zeminde: video ya da afiş varsa onun görüntüsünden, videosuz temada temanın kendi çiziminden
    // (arkaKatman) bulanık. Genel videonun kapağı da afiş sayılır; video oynamasa da (kilit, pil) cam kalır.
    val arkaKatman = androidx.compose.ui.graphics.rememberGraphicsLayer()
    val cam = remember(video, foto, genelOrnek, renk, afisTonu, afis) {
        if (video != null || genelOrnek != null || (afis != null && foto != null))
            VideoCami(foto, lerp(Color(0xFF0B0F15), afisTonu ?: renk, if (afisTonu != null) 0.30f else 0.16f).copy(alpha = 0.62f))
        else VideoCami(null, lerp(Color(0xFF0B0F15), renk, 0.18f).copy(alpha = if (Build.VERSION.SDK_INT >= 31) 0.42f else 0.74f),
            arka = arkaKatman)
    }
    androidx.compose.runtime.DisposableEffect(ortak, cam) {
        ortak?.cam = cam
        onDispose { if (ortak?.cam === cam) ortak?.cam = null }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalVideoCami provides cam, LocalAfisTonu provides afisTonu) {
    Box(Modifier.fillMaxSize().onGloballyPositioned { ekranKoord = it; cam.ekran = it }.background(if (ortak == null) Renk.Sayfa else Color.Transparent).then(
        if (surukluyor || dx.isRunning) Modifier.preferredFrameRate(FrameRateCategory.High) else Modifier
    )) {
        if (ortak == null) {
            Box(Modifier.fillMaxSize().then(if (cam.arka != null) Modifier.drawWithContent {
                arkaKatman.record { this@drawWithContent.drawContent() }
                drawLayer(arkaKatman)
            } else Modifier)) {
                GelenTemaZemini(arka, renk, hareketli && arka != GelenArka.HALKA && arka != GelenArka.SADE,
                    if (yuzOdakli) null else foto, Modifier.fillMaxSize(), odak = odak, odakMerkez = odakMerkez,
                    camliKarartma = stil != null, iz = numara)
            }
            if (yuzOdakli && foto != null) {
                // Video yalnız sol tarafta oynar; düğmelerin camı ekranı dolduran kapak resminden alınır.
                YuzOdakliAfis(foto, video, afis?.baslangicMs ?: 0, Modifier.fillMaxSize())
                AfisKarartmasi(Modifier.fillMaxSize(), cam = true)
            } else if (video != null) AfisVideosu(video, Modifier.fillMaxSize(), baslangicMs = afis?.baslangicMs ?: 0, cam = cam)
        } else if (yuzOdakli) AfisKarartmasi(Modifier.fillMaxSize(), cam = true)
        if (genelMi && foto != null) AfisKarartmasi(Modifier.fillMaxSize(), orta = true, cam = true)
        else if (video != null && !yuzOdakli) AfisKarartmasi(Modifier.fillMaxSize(), cam = true)
        // Atmosfer "Afiş ve videoda da": afişin ya da videonun üstüne yalnız saatin ışığı (video ayrı katmanda oynar).
        if (ortak == null && foto != null && Gorunum.atmosfer && Gorunum.atmosferAfis) AtmosferIsigi(Modifier.fillMaxSize())
        // Afişin üstünde de seçili temanın animasyonu oynar (fotoğraf temanın kendi çizimini örter). Genel videoda
        // avatar ortada durduğu için temanın kendi çizimi (yörünge, hat çizgisi, ışık) zeminsiz olarak, normal
        // temadaki yerinde çizilir; halka ve nabız avatarın çevresinde zaten çizilir.
        if (genelMi && foto != null) GelenTemaZemini(arka, renk, hareketli && arka != GelenArka.HALKA && arka != GelenArka.SADE,
            null, Modifier.fillMaxSize(), yalnizCizim = true, odak = odak, odakMerkez = odakMerkez, iz = numara)
        else if (stil == com.erkan.hat.AfisEkrani.KLASIK) AfisAnimasyonu(arka, renk, hareketli, Modifier.fillMaxSize(), numara)
        else if (stil == com.erkan.hat.AfisEkrani.KENAR) KenarIsigi(vurgu, hareketli, Modifier.fillMaxSize())
        if (flas != null) Box(Modifier.fillMaxSize().drawBehind {
            val evre = flas.value
            val parlama = when {
                evre < 0.08f -> evre / 0.08f * 0.06f
                evre < 0.20f -> (0.20f - evre) / 0.12f * 0.06f
                else -> 0f
            }
            drawRect(renk.copy(alpha = parlama))
        })
        Box(Modifier.fillMaxSize().drawBehind {
            val d = dx.value
            if (d != 0f) drawRect((if (d > 0) CevapRengi else RetRengi).copy(alpha = 0.08f * min(1f, abs(d) / ESIK)))
        })

        // Yeni afiş görünümlerinde yüzün üstünden akan büyük yazılar da kalkar.
        if (hareketli && Gorunum.akanYazi && arka == GelenArka.HALKA && (stil == null || stil == com.erkan.hat.AfisEkrani.KLASIK)) {
            AkanYazi((ad.uppercase() + " · ").repeat(2), renk.copy(alpha = 0.16f), 16_000, ters = false,
                Modifier.offset(y = 118.dp))
            AkanYazi((stringResource(R.string.ariyor) + " · ").repeat(3), Renk.Nane.copy(alpha = 0.12f), 22_000, ters = true,
                Modifier.offset(y = 452.dp))
        }

        // Kapak ekranına geçince tema yine bütün ekrana göre çizilir.
        LaunchedEffect(genis) { if (!genis) odak = null }
        val ustSatir: @Composable () -> Unit = {
            Row(
                Modifier.padding(top = 12.dp, start = 20.dp, end = 20.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey.copy(alpha = 0.8f))
                        .border(1.dp, Renk.Cizgi, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hareketli) YanipSonen() else Box(Modifier.size(6.dp).clip(CircleShape).background(Renk.Nane))
                    HatRozeti(hatKimligi)
                    Text(if (onizlemedenCik == null) hat.ifBlank { hatEtiketi() } else stringResource(R.string.onizle),
                        style = yazi(12.sp, 700, Renk.Metin2), maxLines = 1)
                }
                Spacer(Modifier.weight(1f))
                if (onizlemedenCik != null) {
                    Cip(Simge.KAPAT, stringResource(R.string.kapat), Renk.Metin, onizlemedenCik)
                } else Text(stringResource(if (giden != null) R.string.araniyor_sure else R.string.caliyor, sure(gecen)),
                    style = yazi(13.sp, 700, Color(0xFFDDE6F3)))
                if (stil == com.erkan.hat.AfisEkrani.KENAR) {
                    Spacer(Modifier.width(8.dp))
                    ZilDalgasi(vurgu, hareketli)
                }
            }

        }
        // Görsel tam ekran mı (kişiye özel görsel ya da tam ekran portre); genel videoda değil, avatar görünür.
        val tamEkranGorsel = foto != null && !genelMi
        val merkez: @Composable (Modifier) -> Unit = { m ->
            BoxWithConstraints(m.fillMaxWidth().padding(horizontal = 16.dp),
                contentAlignment = if (tamEkranGorsel) Alignment.BottomCenter else Alignment.Center) {
                val kisa = maxHeight < 238.dp
                // Folio kartı varken avatar küçülür: kartın duruşma, iş ve süre satırlarına yer kalsın.
                val folioVar = folio != null || (folioAdaySec != null && folioAdaylar.isNotEmpty())
                val gorselBoyut = minOf(if (folioVar) 170.dp else 300.dp, maxWidth, maxHeight * if (folioVar) 0.28f else 0.66f)
                val alanBoyu = maxHeight
                val avatarGoster = !tamEkranGorsel && maxHeight >= 140.dp
                val sadeAvatar = arka == GelenArka.FOTO || arka == GelenArka.YORUNGE || arka == GelenArka.ISIK || arka == GelenArka.HAT || arka == GelenArka.IZ
                // Hat izi temasında fotoğrafsız kişinin avatarı yok: ekranı boydan boya kesen iz onun yerini alır.
                val izYalniz = arka == GelenArka.IZ && kisiFotosu(ad, numara) == null
                Column(Modifier.padding(bottom = if (tamEkranGorsel) 24.dp else 8.dp).widthIn(max = 580.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (avatarGoster) {
                        val avatarBoyut = minOf(if (sadeAvatar) 120.dp else 148.dp, gorselBoyut * 0.60f)
                        Box(
                            Modifier.size(gorselBoyut)
                                // Temanın çizimi (yörünge, hat çizgisi, ışık) her ekranda avatarın tam ortasına oturur.
                                .onGloballyPositioned { c ->
                                    ekranKoord?.takeIf { it.isAttached }?.let { e ->
                                        val m = e.localBoundingBoxOf(c).center
                                        if (odakMerkez != m) odakMerkez = m
                                    }
                                }
                                .graphicsLayer {
                                    translationX = dx.value * 0.12f
                                    val s = 1f + 0.04f * min(1f, abs(dx.value) / ESIK)
                                    scaleX = s; scaleY = s
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (arka == GelenArka.HALKA && hareketli) SesHalkasi(Modifier.fillMaxSize())
                            val donus = sonsuz?.animateFloat(0f, 360f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "d1")
                            val tersDonus = sonsuz?.animateFloat(0f, -360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "d2")
                            val yorunge = sonsuz?.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "d3")
                            if (arka == GelenArka.HALKA) Canvas(Modifier.size(gorselBoyut * 0.68f)) {
                                rotate(donus?.value ?: 28f) {
                                    drawCircle(
                                        Brush.sweepGradient(0f to Color.Transparent, 250f / 360f to Color.Transparent, 1f to Renk.Nane.copy(alpha = 0.95f)),
                                        radius = size.minDimension / 2 - 1.5.dp.toPx(), style = Stroke(3.dp.toPx())
                                    )
                                }
                            }
                            if (arka == GelenArka.SADE) Nabiz(renk, hareketli)
                            if (arka == GelenArka.HALKA) Canvas(Modifier.size(gorselBoyut * 0.77f)) {
                                rotate(tersDonus?.value ?: 0f) {
                                    drawCircle(Renk.Bebek.copy(alpha = 0.28f), style = Stroke(1.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))))
                                }
                                rotate(yorunge?.value ?: 36f) {
                                    val c = Offset(size.width / 2, 0f)
                                    drawCircle(Renk.Nane.copy(alpha = 0.35f), radius = 8.dp.toPx(), center = c)
                                    drawCircle(Renk.Nane, radius = 4.dp.toPx(), center = c)
                                }
                            }
                            val vurus = sonsuz?.animateFloat(1f, 1f, infiniteRepeatable(keyframes {
                                durationMillis = 1200
                                1f at 0; 1.025f at 200; 1f at 625; 1f at 1200
                            }), label = "vurus")
                            if (!izYalniz) Box(
                                Modifier.size(avatarBoyut).cagriAvatari().graphicsLayer {
                                    val olcek = vurus?.value ?: 1f
                                    scaleX = olcek
                                    scaleY = olcek
                                }.shadow(22.dp, CircleShape, ambientColor = renk, spotColor = renk)
                                    .clip(CircleShape).background(Renk.Zemin).padding(5.dp)
                            ) {
                                if (sadeAvatar) SadeCagriAvatari(ad, numara, renk, avatarBoyut, fotoGoster = genelMi || arka != GelenArka.FOTO)
                                else Avatar(ad, avatarBoyut, yaziBoyutu = if (kisa) 32.sp else 44.sp,
                                    yaziRengi = Color(0xFF0A1A24), kalinlik = 800, numara = numara)
                            }
                        }
                    }
                    if (stil == com.erkan.hat.AfisEkrani.HALKA && !kisa) {
                        AfisMiniHalka(arka, renk, vurgu, hareketli, 92.dp) {
                            SadeCagriAvatari(ad, numara, renk, 55.dp, fotoGoster = true)
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    val baslik = if (kisa) 28.sp else if (tamEkranGorsel) 42.sp else 36.sp
                    val adGolgesi = afisTonu?.let { androidx.compose.ui.graphics.Shadow(it.copy(alpha = 0.6f), Offset.Zero, 28f) }
                    Text(ad, style = yazi(baslik, 900, if (afisTonu != null) lerp(Color.White, afisTonu, 0.16f) else Color.White, (-0.7).sp)
                        .copy(lineHeight = baslik * 1.08f, shadow = adGolgesi),
                        textAlign = TextAlign.Center, maxLines = if (kisa) 1 else 2, overflow = TextOverflow.Ellipsis)
                    val kayitsiz = remember(numara) { numara.isNotBlank() && com.erkan.hat.Telefon.kisiBul(numara) == null }
                    val tur = if (kayitsiz) numaraBilgisiYazisi(numara).orEmpty() else stringResource(R.string.mobil)
                    // Ad zaten numaraysa ikinci kez yazılmaz.
                    val numaraYazisi = if (kayitsiz && com.erkan.hat.numaraAnahtari(ad) == com.erkan.hat.numaraAnahtari(numara)) "" else numaraBicimi(numara)
                    Text(listOf(numaraYazisi, tur, if (kayitsiz || giden != null) "" else "$kacinciArama.")
                        .filter(String::isNotBlank).joinToString(" · "),
                        style = yazi(14.sp, 650, Color(0xFFCEDBEA).afisTonuyla(afisTonu, 0.35f)), textAlign = TextAlign.Center,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                    if (giden != null) CalmaCizgisi(hareketli, Modifier.padding(top = 12.dp))
                    if (kayitsiz && kira == null && !folioVar && giden == null) KayitsizBilgisi(numara, dogrulama, kisa)
                    if (kira != null) KiraKartiGorunumu(kira, Modifier.padding(top = 12.dp).widthIn(max = 420.dp), kilitliMi(),
                        adGoster = kira.ad.isNotBlank() && kira.ad != ad)
                    if (folio != null) FolioKartiGorunumu(folio, folioAyrinti, FolioAyar.gorunum(folio.mid),
                        Modifier.padding(top = if (kira != null) 8.dp else 12.dp).widthIn(max = 420.dp), kilitliMi(),
                        enCokBoy = alanBoyu * if (kira != null) 0.30f else 0.52f,
                        adGoster = folio.ad.isNotBlank() && folio.ad != ad && kira == null, kisa = kira != null || kisa)
                    else if (folioAdaySec != null && folioAdaylar.isNotEmpty()) FolioAdaySecimi(folioAdaylar, folioAdaySec,
                        Modifier.padding(top = if (kira != null) 8.dp else 12.dp).widthIn(max = 420.dp), kilitliMi())
                    // Kilit açıkken: bu kişiyle açık görev ya da son not.
                    if (!kisa) gelenHatirlatma(numara)?.let { satir ->
                        Text(satir, style = yazi(12.5.sp, 650, Color(0xFFD8FBF3)), textAlign = TextAlign.Center,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(14.dp))
                                .background(Renk.Nane.copy(alpha = 0.12f)).border(1.dp, Renk.Nane.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
            }

        }
        val hareketliGezinme = remember { runCatching {
            android.provider.Settings.Secure.getInt(gorunum.context.contentResolver, "navigation_mode", 0) == 2 }.getOrDefault(false) }
        val altKontroller: @Composable () -> Unit = {
            if (giden != null) Box(Modifier.widthIn(max = 500.dp).fillMaxWidth()) { giden(genis) }
            else Column(Modifier.widthIn(max = 500.dp).fillMaxWidth()) {
                androidx.compose.foundation.layout.FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (mesaj != null) Cip(Simge.MESAJ, stringResource(if (genis) R.string.mesajla_yanitla else R.string.mesaj), Renk.Metin) {
                        if (sonuc == 0) {
                            if (mesajlaReddet != null) hizliYanitAcik = true
                            else { mesaj(); bitir(-1) }
                        }
                    }
                    Cip(Simge.SESSIZ, stringResource(if (sessiz) R.string.sessiz else R.string.sessize_al),
                        if (sessiz) Renk.Sari else Renk.Metin, sessizDegistir)
                    Cip(Simge.SAAT, stringResource(R.string.hatirlat), Renk.Metin) { if (sonuc == 0) { hatirlat(); bitir(-1) } }
                }
                Spacer(Modifier.height(14.dp))
                val esikTitret: () -> Unit = {
                    if (Build.VERSION.SDK_INT >= 34) gorunum.performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE)
                    else dokunma.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                if (cevaplama == GelenCevaplama.GENIS) {
                    GenisDugmeler(cevapla = { if (sonuc == 0) bitir(1) }, reddet = { if (sonuc == 0) bitir(-1) })
                } else if (cevaplama == GelenCevaplama.YUKARI) {
                    YukariKaydir(hareketli, sessiz, sessizDegistir, esikTitret,
                        cevapla = { if (sonuc == 0) bitir(1) }, reddet = { if (sonuc == 0) bitir(-1) })
                } else if (cevaplama == GelenCevaplama.KAPSUL) {
                    Kapsul(cevapla = { if (sonuc == 0) bitir(1) }, reddet = { if (sonuc == 0) bitir(-1) }, esikTitret = esikTitret, hareketli = hareketli)
                } else if (cevaplama == GelenCevaplama.CEMBER) {
                    Cember(esikTitret, cevapla = { if (sonuc == 0) bitir(1) }, reddet = { if (sonuc == 0) bitir(-1) },
                        mesaj = if (mesaj == null) null else ({
                            if (sonuc == 0) { if (mesajlaReddet != null) hizliYanitAcik = true else { mesaj(); bitir(-1) } }
                        }),
                        hatirlat = { if (sonuc == 0) { hatirlat(); bitir(-1) } }, hareketli = hareketli)
                } else if (cevaplama == GelenCevaplama.YUVARLAK) {
                    IkiDugme(hareketli, cevapla = { if (sonuc == 0) bitir(1) }, reddet = { if (sonuc == 0) bitir(-1) })
                } else {
                    Kaydirici(dx, ESIK, hareketli,
                        basla = { surukluyor = true },
                        surukle = { d ->
                            if (sonuc != 0) return@Kaydirici
                            val once = abs(dx.value) >= ESIK
                            val yeni = (dx.value + d).coerceIn(-MAX, MAX)
                            kapsam.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { dx.snapTo(yeni) }
                            if (!once && abs(yeni) >= ESIK) {
                                if (Build.VERSION.SDK_INT >= 34) gorunum.performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE)
                                else dokunma.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        birak = {
                            surukluyor = false
                            if (sonuc != 0) return@Kaydirici
                            when {
                                dx.value >= ESIK -> bitir(1)
                                dx.value <= -ESIK -> bitir(-1)
                                else -> kapsam.launch {
                                    if (hareketli) dx.animateTo(0f, spring(dampingRatio = 0.76f, stiffness = 420f))
                                    else dx.snapTo(0f)
                                }
                            }
                        },
                        cevapla = { if (sonuc == 0) bitir(1) }, reddet = { if (sonuc == 0) bitir(-1) })
                    Spacer(Modifier.height(16.dp))
                }
                // Telefon hareketle gezinmedeyse ekranın en altı "ana ekrana dön" bölgesidir: düğmeler ondan uzak durur.
                if (hareketliGezinme) Spacer(Modifier.height(if (cevaplama == GelenCevaplama.YUKARI) 36.dp else 14.dp))
            }
        }
        val katlanma = katlanmaGecisi(genis)
        if (genis) {
            Row(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Column(Modifier.weight(1f).fillMaxHeight().sutunGecisi(katlanma, -1).onGloballyPositioned { c ->
                    ekranKoord?.takeIf { it.isAttached }?.let { e ->
                        val r = e.localBoundingBoxOf(c)
                        if (odak != r) odak = r
                    }
                }, horizontalAlignment = Alignment.CenterHorizontally) {
                    ustSatir()
                    merkez(Modifier.weight(1f))
                    Spacer(Modifier.height(24.dp))
                }
                Column(Modifier.weight(1f).fillMaxHeight().sutunGecisi(katlanma, 1).padding(start = 12.dp, end = 28.dp, top = 56.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    GorusmeBilgiPaneli(ad, numara, Modifier.weight(1f).fillMaxWidth().yuksel(120, 20.dp))
                    Spacer(Modifier.height(16.dp))
                    altKontroller()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().sutunGecisi(katlanma, 0).statusBarsPadding().navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally) {
                ustSatir()
                merkez(Modifier.weight(1f))
                altKontroller()
            }
        }

        if (sonuc != 0 && hareketli && (sonuc < 0 || onizlemedenCik != null)) CagriSonucu(sonuc == 1)

        if (hizliYanitAcik && sonuc == 0) {
            val sablonlar = gelenHizliYanitlari()
            ModalBottomSheet(
                onDismissRequest = { hizliYanitAcik = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Renk.Yuzey2,
                contentColor = Renk.Metin,
            ) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.hizli_yanit_baslik), style = yazi(17.sp, 750, Renk.Metin),
                        modifier = Modifier.padding(bottom = 4.dp))
                    // Toplantının adı yalnız burada görünür, mesaja girmez.
                    suAnkiEtkinlik()?.let { e ->
                        Text("📅 " + stringResource(R.string.takvim_etkinlik, e.baslik.ifBlank { "—" },
                            com.erkan.hat.Takvim.saat(e.baslangic), com.erkan.hat.Takvim.saat(e.bitis)),
                            style = yazi(12.5.sp, 700, Renk.Nane), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    sablonlar.forEach { metin ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.Kart)
                                .border(1.dp, Renk.Cizgi, RoundedCornerShape(16.dp))
                                .basinca(0.97f, {
                                    hizliYanitAcik = false
                                    bitir(-1) { mesajlaReddet?.invoke(metin) ?: reddet() }
                                }).padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(metin, style = yazi(14.sp, 600, Renk.Metin))
                        }
                    }
                    if (mesaj != null) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.Nane.copy(alpha = 0.14f))
                                .border(1.dp, Renk.Nane.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                .basinca(0.97f, {
                                    hizliYanitAcik = false
                                    mesaj()
                                    bitir(-1)
                                }).padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Ikon(Simge.MESAJ, Renk.Nane, 18.dp)
                            Text(stringResource(R.string.hizli_yanit_ozel), style = yazi(14.sp, 700, Renk.Nane))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
    }
}

@Composable
private fun SadeCagriAvatari(ad: String, numara: String, renk: Color, boyut: androidx.compose.ui.unit.Dp, fotoGoster: Boolean) {
    val foto = if (fotoGoster) kisiFotosu(ad, numara) else null
    val onRenk = lerp(renk, Color.White, 0.78f)
    val harfler = bashHarfler(ad)
    val iz = foto == null && harfler != "#" && Gorunum.avatarIzi
    Box(Modifier.fillMaxSize().clip(CircleShape).background(if (iz) izZemini(numara) else lerp(Color(0xFF161C29), renk, 0.17f))
        .border(1.dp, (if (iz) HatIzi.renk(numara) else onRenk).copy(alpha = 0.20f), CircleShape), contentAlignment = Alignment.Center) {
        when {
            foto != null -> Image(foto, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            iz -> IzAvatarIci(numara, boyut, Modifier.fillMaxSize())
            harfler == "#" -> Ikon(Simge.KISI_DOLU, onRenk, boyut * 0.38f, dolu = true)
            else -> Text(harfler, style = yazi((boyut.value * 0.32f).sp, 650, onRenk))
        }
    }
}

@Composable
private fun GenisDugmeler(cevapla: () -> Unit, reddet: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(false, true).forEach { cevap ->
            val ad = stringResource(if (cevap) R.string.cevapla else R.string.reddet)
            val zemin = if (cevap) CevapRengi else RetZemini
            val onRenk = if (cevap) CevapMetni else RetRengi
            val cam = !cevap && LocalVideoCami.current != null
            Box(Modifier.weight(1f).heightIn(min = 64.dp).cagriDugmesi(cevap)
                .then(if (cam) Modifier.videoCami(RoundedCornerShape(22.dp), RetZemini.copy(alpha = 0.45f))
                    else Modifier.clip(RoundedCornerShape(22.dp)).background(zemin))
                .then(if (cevap) Modifier else Modifier.border(1.dp, RetRengi.copy(alpha = 0.25f), RoundedCornerShape(22.dp)))
                .basinca(0.96f, if (cevap) cevapla else reddet, ad), contentAlignment = Alignment.Center) {
                Ikon(Simge.TELEFON, onRenk, 29.dp, dolu = true,
                    modifier = Modifier.graphicsLayer { rotationZ = if (cevap) 0f else 135f })
            }
        }
    }
}

/** Cam zeminli yuvarlak düğme (yeni cevaplama stillerinde reddet, sessiz, mesaj, hatırlat). */
@Composable
private fun CamDaire(boyut: androidx.compose.ui.unit.Dp, simge: String, renk: Color, donus: Float, etiket: String,
                     tikla: () -> Unit, modifier: Modifier = Modifier, zemin: Color? = null) {
    Box(modifier.size(boyut).videoCami(CircleShape, zemin).border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
        .basinca(0.92f, tikla, etiket), contentAlignment = Alignment.Center) {
        Ikon(simge, renk, boyut * 0.4f, dolu = simge == Simge.TELEFON, modifier = Modifier.graphicsLayer { rotationZ = donus })
    }
}

/** Hedefe canlandırarak gider; hareket kapalıysa hemen oturur. */
private suspend fun <T, V : androidx.compose.animation.core.AnimationVector> Animatable<T, V>.git(
    hedef: T, hareketli: Boolean, bicim: androidx.compose.animation.core.AnimationSpec<T>) {
    if (hareketli) animateTo(hedef, bicim) else snapTo(hedef)
}

/** Yukarı kaydır (mockup 80): cam rayda yeşil düğme yukarı itilince cevaplar; solda reddet, sağda sessize al. */
@Composable
private fun YukariKaydir(hareketli: Boolean, sessiz: Boolean, sessizDegistir: () -> Unit, esikTitret: () -> Unit,
                         cevapla: () -> Unit, reddet: () -> Unit) {
    val yogunluk = LocalDensity.current
    val enCok = with(yogunluk) { 104.dp.toPx() }
    val esik = with(yogunluk) { 80.dp.toPx() }
    // Yukarı çekilen mesafe (px, pozitif). Sürüklerken doğrudan, bırakınca yay ile değişir: parmağı aynı karede izler.
    val cek = remember { Animatable(0f) }
    var bitti by remember { mutableStateOf(false) }
    val kapsam = rememberCoroutineScope()
    val zaman = if (hareketli) rememberInfiniteTransition(label = "yukari")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "ipucu") else null
    val aciklama = stringResource(R.string.yukari_kaydir_ipucu)
    // Yalnız çizimde okunur (sürüklerken yeniden kurulmaz).
    fun ilerleme() = (cek.value / esik).coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(aciklama, style = yazi(12.5.sp, 650, Color.White.copy(alpha = 0.82f)),
            modifier = Modifier.padding(bottom = 10.dp).graphicsLayer { alpha = 1f - ilerleme() })
        Row(Modifier.fillMaxWidth().padding(horizontal = 34.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom) {
            val yanSaydam = Modifier.padding(bottom = 50.dp).graphicsLayer {
                val p = ilerleme()
                alpha = 1f - 0.65f * p; val s = 1f - 0.12f * p; scaleX = s; scaleY = s
            }
            CamDaire(62.dp, Simge.TELEFON, RetRengi, 135f, stringResource(R.string.reddet), reddet, yanSaydam,
                RetZemini.copy(alpha = 0.45f))
            // Kaydırma rayın her yerinden başlar: düğmeyi tam tutturmak gerekmez.
            Box(Modifier.width(92.dp).height(196.dp).videoCami(RoundedCornerShape(46.dp))
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { kapsam.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { cek.stop() } },
                        onDragEnd = {
                            if (cek.value >= esik) {
                                bitti = true
                                // Eylem hareketi beklemez: ekran o sırada değişirse (Fold) cevap kaybolmasın.
                                kapsam.launch { cek.git(enCok, hareketli, tween(140, easing = Yay)) }
                                cevapla()
                            } else kapsam.launch { cek.git(0f, hareketli, spring(dampingRatio = 0.55f, stiffness = 380f)) }
                        },
                        onDragCancel = { kapsam.launch { cek.git(0f, hareketli, spring(dampingRatio = 0.55f, stiffness = 380f)) } },
                        onVerticalDrag = { c, d ->
                            c.consume()
                            if (bitti) return@detectVerticalDragGestures
                            val once = cek.value >= esik
                            // Eşikten sonra direnç: düğme rayın ucuna yaklaştıkça yavaşlar.
                            val adim = -d * (if (cek.value > esik) 0.35f else 1f)
                            val yeni = (cek.value + adim).coerceIn(0f, enCok)
                            kapsam.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { cek.snapTo(yeni) }
                            if (!once && yeni >= esik) esikTitret()
                        })
                }) {
                // Oklar ve iz ayrı katmanda: her karede yalnız onlar çizilir, camın bulanıklığı yeniden kaydedilmez.
                Box(Modifier.matchParentSize().graphicsLayer {}.drawBehind {
                    val ilerleme = ilerleme()
                    // Düğmenin altından yükselen yeşil iz ve rayın içinde yukarı akan oklar.
                    val dugmeUst = size.height - 8.dp.toPx() - 76.dp.toPx() - cek.value
                    if (cek.value > 0f) drawRect(Brush.verticalGradient(
                        listOf(CevapRengi.copy(alpha = 0f), CevapRengi.copy(alpha = 0.38f * ilerleme + 0.08f)),
                        startY = dugmeUst - 20.dp.toPx(), endY = size.height), Offset(0f, dugmeUst - 20.dp.toPx()),
                        Size(size.width, size.height - dugmeUst + 20.dp.toPx()))
                    val t = zaman?.value ?: 0.5f
                    val cx = size.width / 2
                    for (i in 0..2) {
                        val evre = ((t + i / 3f) % 1f)
                        val y = dugmeUst - 14.dp.toPx() - evre * 46.dp.toPx()
                        if (y < 10.dp.toPx()) continue
                        val a = sin(evre * PI.toFloat()) * 0.75f * (1f - ilerleme)
                        val w = 9.dp.toPx(); val h = 5.dp.toPx()
                        drawLine(Color.White.copy(alpha = a), Offset(cx - w, y + h), Offset(cx, y), 2.dp.toPx(), StrokeCap.Round)
                        drawLine(Color.White.copy(alpha = a), Offset(cx, y), Offset(cx + w, y + h), 2.dp.toPx(), StrokeCap.Round)
                    }
                    val kalem = 1.dp.toPx()
                    drawRoundRect(lerp(Color.White.copy(alpha = 0.18f), CevapRengi, ilerleme * 0.8f), Offset(kalem / 2, kalem / 2),
                        Size(size.width - kalem, size.height - kalem),
                        androidx.compose.ui.geometry.CornerRadius(46.dp.toPx() - kalem / 2), Stroke(kalem))
                })
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).size(76.dp)
                    .graphicsLayer {
                        // Boşta: her 2,4 sn'de iki kısa sıçrayış (ilki büyük) ipucu verir.
                        val t = zaman?.value ?: 1f
                        val zipla = if (cek.value == 0f && !bitti) when {
                            t < 0.16f -> sin(t / 0.16f * PI.toFloat()) * 12.dp.toPx()
                            t < 0.26f -> sin((t - 0.16f) / 0.10f * PI.toFloat()) * 4.dp.toPx()
                            else -> 0f
                        } else 0f
                        translationY = -cek.value - zipla
                        val s = 1f + 0.08f * ilerleme()
                        scaleX = s; scaleY = s
                    }
                    .cagriDugmesi()
                    .graphicsLayer {
                        shadowElevation = (22 + 18 * ilerleme()).dp.toPx(); shape = CircleShape; clip = true
                        ambientShadowColor = CevapRengi; spotShadowColor = CevapRengi
                    }
                    .background(CevapRengi)
                    .semantics { contentDescription = aciklama; onClick { cevapla(); true } },
                    contentAlignment = Alignment.Center) {
                    Ikon(Simge.TELEFON, CevapMetni, 30.dp, dolu = true,
                        modifier = Modifier.graphicsLayer { rotationZ = -14f * ilerleme() })
                }
            }
            CamDaire(62.dp, Simge.SESSIZ, if (sessiz) Renk.Sari else Color.White,
                0f, stringResource(if (sessiz) R.string.sessiz else R.string.sessize_al), sessizDegistir, yanSaydam)
        }
    }
}

/**
 * Kapsül (mockup 80): tek cam kapsülün solu reddet, sağı dolu yeşil cevapla. Dokununca seçilen taraf kapsülü
 * doldurur (eylem hemen yapılır); kapsül sağa ya da sola kaydırılarak da cevaplanır/reddedilir.
 */
@Composable
private fun Kapsul(cevapla: () -> Unit, reddet: () -> Unit, esikTitret: () -> Unit = {}, hareketli: Boolean = true) {
    val sekil = RoundedCornerShape(42.dp)
    val kapsam = rememberCoroutineScope()
    val dolum = remember { Animatable(0f) } // -1 reddet kapsülü doldurdu, 1 cevapla doldurdu
    val kayma = remember { Animatable(0f) }
    var secildi by remember { mutableStateOf(false) }
    val yogunluk = LocalDensity.current
    val esik = with(yogunluk) { 70.dp.toPx() }
    fun sec(cevap: Boolean) {
        if (secildi) return
        secildi = true
        kapsam.launch { kayma.git(0f, hareketli, tween(160)) }
        kapsam.launch { dolum.git(if (cevap) 1f else -1f, hareketli, tween(230, easing = Yay)) }
        if (cevap) cevapla() else reddet()
    }
    BoxWithConstraints(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp).fillMaxWidth().height(84.dp)
        .graphicsLayer { translationX = kayma.value * 0.35f }
        .videoCami(sekil).border(1.dp, Color.White.copy(alpha = 0.18f), sekil)
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    when {
                        kayma.value >= esik -> sec(true)
                        kayma.value <= -esik -> sec(false)
                        else -> kapsam.launch { kayma.git(0f, hareketli, spring(dampingRatio = 0.55f, stiffness = 380f)) }
                    }
                },
                onDragCancel = { kapsam.launch { kayma.git(0f, hareketli, spring()) } },
                onHorizontalDrag = { c, d ->
                    c.consume()
                    if (secildi) return@detectHorizontalDragGestures
                    val once = kotlin.math.abs(kayma.value) >= esik
                    val yeni = (kayma.value + d).coerceIn(-esik * 1.4f, esik * 1.4f)
                    kapsam.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { kayma.snapTo(yeni) }
                    if (!once && kotlin.math.abs(yeni) >= esik) esikTitret()
                })
        }
        .padding(7.dp)) {
        val yarim = maxWidth / 2
        fun sag() = (kayma.value / esik).coerceIn(0f, 1f)
        fun sol() = (-kayma.value / esik).coerceIn(0f, 1f)
        // Cevapla yarısı: sağa kaydırınca parlar, seçilince bütün kapsülü kaplar.
        val cevapEn = yarim + (maxWidth - yarim) * dolum.value.coerceAtLeast(0f)
        val retEn = yarim + (maxWidth - yarim) * (-dolum.value).coerceAtLeast(0f)
        if (dolum.value < 0f) Box(Modifier.align(Alignment.CenterStart).width(retEn.coerceAtMost(maxWidth)).fillMaxHeight()
            .clip(RoundedCornerShape(35.dp)).background(RetRengi.copy(alpha = 0.85f)))
        else Box(Modifier.align(Alignment.CenterStart).width(yarim).fillMaxHeight()
            .clip(RoundedCornerShape(35.dp)).drawBehind { drawRect(RetRengi.copy(alpha = 0.25f * sol())) })
        Box(Modifier.align(Alignment.CenterEnd).width(cevapEn).fillMaxHeight()
            .graphicsLayer { alpha = if (dolum.value < 0f) 1f + dolum.value else 1f; scaleY = 1f + 0.04f * sag() }
            .cagriDugmesi().graphicsLayer {
                shadowElevation = (18 + 16 * sag()).dp.toPx(); shape = RoundedCornerShape(35.dp); clip = true
                ambientShadowColor = CevapRengi; spotShadowColor = CevapRengi
            }.background(CevapRengi))
        Row(Modifier.fillMaxSize()) {
            listOf(false, true).forEach { cevap ->
                val ad = stringResource(if (cevap) R.string.cevapla else R.string.reddet)
                val renk = if (cevap) CevapMetni else if (dolum.value < 0f) Color(0xFF2A0E12) else RetRengi
                Row(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(35.dp)).basinca(0.96f, { sec(cevap) }, ad),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Ikon(Simge.TELEFON, renk, 22.dp, dolu = true,
                        modifier = Modifier.graphicsLayer { rotationZ = if (cevap) -14f * sag() else 135f + 20f * sol() })
                    Text(ad, style = yazi(16.sp, 800, renk), modifier = Modifier.padding(start = 9.dp))
                }
            }
        }
    }
}

/**
 * Çember (mockup 80): ortadaki beyaz düğme bir yöne sürüklenir; sağ cevapla, sol reddet, yukarı mesaj, aşağı hatırlat.
 * Hedefe yaklaşınca düğme ona doğru çekilir (mıknatıs), renk alır ve bırakınca hedefe oturur. Hedeflere dokunmak da olur.
 */
@Composable
private fun Cember(esikTitret: () -> Unit, cevapla: () -> Unit, reddet: () -> Unit, mesaj: (() -> Unit)?, hatirlat: () -> Unit,
                   hareketli: Boolean = true) {
    val yogunluk = LocalDensity.current
    val enCok = with(yogunluk) { 76.dp.toPx() }
    val esik = with(yogunluk) { 50.dp.toPx() }
    val hedefUzaklik = with(yogunluk) { 91.dp.toPx() }
    val ham = remember { mutableStateOf(Offset.Zero) }
    val konum = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val kapsam = rememberCoroutineScope()
    var bitti by remember { mutableStateOf(false) }
    val aciklama = stringResource(R.string.cember_ipucu)
    // 0 sağ (cevapla), 1 sol (reddet), 2 yukarı (mesaj), 3 aşağı (hatırlat); -1 hiçbiri.
    fun yon(o: Offset): Int = when {
        kotlin.math.abs(o.x) >= kotlin.math.abs(o.y) && kotlin.math.abs(o.x) >= esik -> if (o.x > 0) 0 else 1
        kotlin.math.abs(o.y) > kotlin.math.abs(o.x) && kotlin.math.abs(o.y) >= esik -> if (o.y < 0) (if (mesaj != null) 2 else -1) else 3
        else -> -1
    }
    fun merkez(y: Int) = when (y) { 0 -> Offset(hedefUzaklik, 0f); 1 -> Offset(-hedefUzaklik, 0f)
        2 -> Offset(0f, -hedefUzaklik); 3 -> Offset(0f, hedefUzaklik); else -> Offset.Zero }
    fun eylem(y: Int): (() -> Unit)? = when (y) { 0 -> cevapla; 1 -> reddet; 2 -> mesaj; 3 -> hatirlat; else -> null }
    val renkler = listOf(CevapRengi, RetRengi, Color.White, Color.White)
    val mesajVar = mesaj != null
    val secili by remember(esik, mesajVar) { androidx.compose.runtime.derivedStateOf { yon(konum.value) } }
    fun ilerleme() = (konum.value.getDistance() / esik).coerceIn(0f, 1f)
    val dugmeRengi = if (secili >= 0) lerp(Color.White, renkler[secili], 0.85f) else Color.White
    val dalga = if (hareketli) rememberInfiniteTransition(label = "cember").animateFloat(0f, 1f,
        infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "dalga") else null
    fun birak() {
        val y = yon(konum.value)
        val e = eylem(y)
        if (e != null) {
            if (y <= 1) bitti = true
            kapsam.launch {
                konum.git(merkez(y), hareketli, tween(150, easing = Yay))
                if (y >= 2) konum.git(Offset.Zero, hareketli, spring(dampingRatio = 0.6f, stiffness = 380f))
            }
            e()
        } else kapsam.launch { konum.git(Offset.Zero, hareketli, spring(dampingRatio = 0.55f, stiffness = 380f)) }
        ham.value = Offset.Zero
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(aciklama, style = yazi(12.5.sp, 650, Color.White.copy(alpha = 0.82f)),
            modifier = Modifier.padding(bottom = 10.dp).graphicsLayer { alpha = 1f - ilerleme() })
        Box(Modifier.size(236.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(184.dp).videoCami(CircleShape).border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)) {
                // Ayrı katman: iz çizilirken camın bulanıklığı yeniden kaydedilmez.
                Box(Modifier.matchParentSize().graphicsLayer {}.drawBehind {
                    drawCircle(Color.White.copy(alpha = 0.22f), size.minDimension / 2 - 14.dp.toPx(),
                        style = Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                            floatArrayOf(6.dp.toPx(), 6.dp.toPx()))))
                    // Merkezden düğmeye uzanan renkli iz.
                    val o = konum.value
                    if (o != Offset.Zero) {
                        val m = Offset(size.width / 2, size.height / 2)
                        val r = if (secili >= 0) renkler[secili] else Color.White
                        drawLine(Brush.linearGradient(listOf(r.copy(alpha = 0f), r.copy(alpha = 0.55f * ilerleme())), m, m + o),
                            m, m + o, 10.dp.toPx(), StrokeCap.Round)
                    }
                })
            }
            val hedefler = listOfNotNull(
                Triple(0, Alignment.CenterEnd, Triple(Simge.TELEFON, CevapRengi, 0f)),
                Triple(1, Alignment.CenterStart, Triple(Simge.TELEFON, RetRengi, 135f)),
                if (mesaj != null) Triple(2, Alignment.TopCenter, Triple(Simge.MESAJ, Color.White, 0f)) else null,
                Triple(3, Alignment.BottomCenter, Triple(Simge.SAAT, Color.White, 0f)),
            )
            hedefler.forEach { (y, hiza, gorunum) ->
                val (simge, renk, donus) = gorunum
                val buyu by androidx.compose.animation.core.animateFloatAsState(if (secili == y) 1.2f else if (secili >= 0) 0.9f else 1f,
                    spring(dampingRatio = 0.6f, stiffness = 500f), label = "hedef$y")
                val ad = stringResource(when (y) { 0 -> R.string.cevapla; 1 -> R.string.reddet; 2 -> R.string.mesaj; else -> R.string.hatirlat })
                CamDaire(54.dp, simge, renk, donus, ad, { eylem(y)?.invoke() },
                    Modifier.align(hiza).graphicsLayer { scaleX = buyu; scaleY = buyu; alpha = if (secili >= 0 && secili != y) 0.55f else 1f },
                    when (y) { 0 -> CevapRengi.copy(alpha = if (secili == 0) 0.55f else 0.30f); 1 -> RetZemini.copy(alpha = if (secili == 1) 0.8f else 0.45f); else -> null })
            }
            Box(Modifier.size(74.dp)
                .graphicsLayer {
                    translationX = konum.value.x; translationY = konum.value.y
                    // Boşta hafif nefes; sürüklerken hedefe göre biraz küçülür.
                    val nefes = if (dalga != null && konum.value == Offset.Zero && !bitti) 1f + 0.035f * sin(dalga.value * 2f * PI.toFloat()) else 1f
                    val s = nefes * (1f - 0.08f * ilerleme())
                    scaleX = s; scaleY = s
                }
                .drawBehind {
                    if (dalga != null && konum.value == Offset.Zero && !bitti) {
                        val p = dalga.value
                        drawCircle(Color.White.copy(alpha = 0.22f * (1f - p)), size.minDimension / 2 * (1f + 0.45f * p),
                            style = Stroke(2.dp.toPx()))
                    }
                }
                .graphicsLayer {
                    shadowElevation = (18 + 14 * ilerleme()).dp.toPx(); shape = CircleShape; clip = true
                    ambientShadowColor = dugmeRengi; spotShadowColor = dugmeRengi
                }.background(dugmeRengi)
                .border(8.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { ham.value = konum.value },
                        onDragEnd = { birak() },
                        onDragCancel = { kapsam.launch { konum.git(Offset.Zero, hareketli, spring()) }; ham.value = Offset.Zero },
                        onDrag = { c, d ->
                            c.consume()
                            if (bitti) return@detectDragGestures
                            val once = yon(konum.value)
                            var h = ham.value + d
                            if (h.getDistance() > enCok * 1.3f) h = h * (enCok * 1.3f / h.getDistance())
                            ham.value = h
                            // Mıknatıs: eşik geçilince düğme hedefin eksenine çekilir.
                            val y = yon(h)
                            val gercek = if (y >= 0) {
                                val eksen = if (y <= 1) Offset(h.x, h.y * 0.35f) else Offset(h.x * 0.35f, h.y)
                                if (eksen.getDistance() > enCok) eksen * (enCok / eksen.getDistance()) else eksen
                            } else if (h.getDistance() > enCok) h * (enCok / h.getDistance()) else h
                            kapsam.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { konum.snapTo(gercek) }
                            if (y >= 0 && y != once) esikTitret()
                        })
                }
                .semantics { contentDescription = aciklama; onClick { cevapla(); true } },
                contentAlignment = Alignment.Center) {
                val ikon = when (secili) { 1 -> Simge.TELEFON; 2 -> Simge.MESAJ; 3 -> Simge.SAAT; else -> Simge.TELEFON }
                Ikon(ikon, Color(0xFF0B1220), 28.dp, dolu = ikon == Simge.TELEFON,
                    modifier = Modifier.graphicsLayer { rotationZ = if (secili == 1) 135f else if (secili == 0) -14f else 0f })
            }
        }
    }
}

/** Sade arka plan: kişi renginde, avatarın çevresinden dışa yayılan iki halka. */
@Composable
internal fun Nabiz(renk: Color, hareketli: Boolean) {
    val a = if (hareketli) rememberInfiniteTransition(label = "nabiz")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "a") else null
    Canvas(Modifier.fillMaxSize()) {
        val k = size.minDimension
        drawCircle(yumusakIsik(renk.copy(alpha = 0.22f), center, k * 0.5f), k * 0.5f)
        // Üç halka: hızlı çıkar, dışa doğru yavaşlayıp incelerek söner.
        for (i in 0..2) {
            val p = ((a?.value ?: 0.24f) + i / 3f) % 1f
            val yol = 1f - (1f - p) * (1f - p)
            drawCircle(renk.copy(alpha = 0.40f * (1f - p) * yumusat(p * 6f)), radius = k * (0.29f + 0.205f * yol),
                style = Stroke((2.2f - 1.4f * p).dp.toPx()))
        }
        drawCircle(Renk.Nane.copy(alpha = 0.5f), radius = k * 0.31f, style = Stroke(1.5.dp.toPx()))
    }
}

/** Kaydırıcı yerine iki dokunmalık düğme: solda reddet, sağda cevapla (cevapla hafifçe nabız atar). */
@Composable
private fun IkiDugme(hareketli: Boolean, cevapla: () -> Unit, reddet: () -> Unit) {
    val n = if (hareketli) rememberInfiniteTransition(label = "iki")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1600)), label = "n") else null
    Row(Modifier.fillMaxWidth().padding(horizontal = 36.dp).padding(bottom = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(false, true).forEach { cevap ->
            val zemin = if (cevap) CevapRengi else RetZemini
            val ad = stringResource(if (cevap) R.string.cevapla else R.string.reddet)
            Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                if (cevap && n != null) Box(Modifier.fillMaxSize().graphicsLayer {
                    val evre = n.value
                    val s = 1f + 0.23f * evre
                    scaleX = s
                    scaleY = s
                    alpha = 0.22f * (1f - evre)
                }
                    .border(2.dp, zemin, CircleShape))
                val cam = !cevap && LocalVideoCami.current != null
                Box(Modifier.size(76.dp).cagriDugmesi(cevap).then(if (cam) Modifier.videoCami(CircleShape, RetZemini.copy(alpha = 0.45f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    else Modifier.shadow(22.dp, CircleShape, ambientColor = zemin, spotColor = zemin).clip(CircleShape)
                    .background(zemin)).basinca(0.92f, if (cevap) cevapla else reddet, ad), contentAlignment = Alignment.Center) {
                    Ikon(Simge.TELEFON, if (cevap) CevapMetni else RetRengi, 30.dp, dolu = true,
                        modifier = Modifier.graphicsLayer { rotationZ = if (cevap) 0f else 135f })
                }
            }
        }
    }
}

/** 64 çubuk; her biri halkada kendi açısında, dalga gibi sırayla uzayıp kısalır. */
@Composable
internal fun SesHalkasi(modifier: Modifier) {
    var zaman by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val bas = withFrameMillis { it }
        while (true) withFrameMillis { zaman = (it - bas) / 1000f }
    }
    Canvas(modifier) {
        val n = 64
        val merkez = Offset(size.width / 2, size.height / 2)
        val yaricap = size.minDimension * 0.35f
        val boy = size.minDimension * 0.075f
        val en = 3.dp.toPx()
        for (i in 0 until n) {
            val kk = ((sin(i.toFloat() / n * 2 * PI) + 1) / 2).toFloat()
            val renk = lerp(Renk.Bebek, Renk.Nane, kk)
            val sure = 0.5f + ((i * 7) % 5) * 0.08f
            val p = ((zaman + i.toFloat() / n * 1.2f) / sure) % 2f
            val ucgen = if (p < 1f) p else 2f - p
            val e = ucgen * ucgen * (3 - 2 * ucgen) // ease-in-out
            val olcek = 0.25f + 1.35f * e
            val saydam = 0.22f + 0.48f * e
            rotate(360f / n * i, merkez) {
                val h = boy * olcek
                drawLine(renk.copy(alpha = saydam), Offset(merkez.x, merkez.y - yaricap),
                    Offset(merkez.x, merkez.y - yaricap - h), en, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun AkanYazi(metin: String, renk: Color, sureMs: Int, ters: Boolean, modifier: Modifier) {
    var genislik by remember { mutableFloatStateOf(1f) }
    val t = rememberInfiniteTransition(label = "akan")
    val f by t.animateFloat(0f, 1f, infiniteRepeatable(tween(sureMs, easing = LinearEasing)), label = "f")
    Row(modifier.wrapContentWidth(unbounded = true, align = Alignment.Start).graphicsLayer {
        translationX = if (ters) -genislik * (1f - f) else -genislik * f
    }) {
        repeat(3) { i ->
            Text(metin, style = yazi(112.sp, 900, renk).copy(drawStyle = Stroke(1.dp.value * 2.6f)), maxLines = 1,
                softWrap = false, modifier = Modifier.padding(end = 40.dp)
                    .then(if (i == 0) Modifier.onSizeChanged { genislik = it.width.toFloat() + 40.dp.value * 2.6f } else Modifier))
        }
    }
}

@Composable
private fun Cip(simge: String, ad: String, renk: Color, tikla: () -> Unit) {
    Row(
        Modifier.height(40.dp).then(if (LocalVideoCami.current != null) Modifier.videoCami(RoundedCornerShape(20.dp))
            .border(1.dp, (LocalAfisTonu.current?.copy(alpha = 0.38f) ?: Color.White.copy(alpha = 0.16f)), RoundedCornerShape(20.dp))
        else Modifier.clip(RoundedCornerShape(20.dp)).background(Renk.Yuzey.copy(alpha = 0.85f).afisTonuyla(LocalAfisTonu.current)))
            .then(if (LocalVideoCami.current != null) Modifier
                else Modifier.border(1.dp, LocalAfisTonu.current?.copy(alpha = 0.38f) ?: Renk.Cizgi, RoundedCornerShape(20.dp)))
            .basinca(0.95f, tikla).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Ikon(simge, renk, 16.dp)
        Text(ad, style = yazi(13.sp, 700, renk), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun Kaydirici(
    dx: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>, esik: Float, hareketli: Boolean,
    basla: () -> Unit, surukle: (Float) -> Unit, birak: () -> Unit, cevapla: () -> Unit, reddet: () -> Unit,
) {
    val halka = if (hareketli) rememberInfiniteTransition(label = "kaydırıcı")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2700)), label = "halka") else null
    // dx çizimde okunur; yalnız eşik geçilince (çerçeve rengi) yeniden kurulur.
    fun k() = min(1f, abs(dx.value) / esik)
    fun topuz() = dx.value.let { if (it > 0) lerp(Renk.Metin, CevapRengi, k()) else if (it < 0) lerp(Renk.Metin, RetRengi, k()) else Renk.Metin }
    val gecis by remember(esik) { androidx.compose.runtime.derivedStateOf { if (dx.value >= esik) 1 else if (dx.value <= -esik) -1 else 0 } }
    val gecti = gecis != 0
    val cerceve = when (gecis) { 1 -> CevapRengi; -1 -> RetRengi; else -> Renk.Cizgi }
    val sekil = RoundedCornerShape(48.dp)
    val kaydirmaAciklamasi = stringResource(R.string.kaydir)
    BoxWithConstraints(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(96.dp)
            .then(if (LocalVideoCami.current != null) Modifier.videoCami(sekil)
                .border(1.dp, if (gecti) cerceve else LocalAfisTonu.current?.copy(alpha = 0.42f) ?: Color.White.copy(alpha = 0.16f), sekil)
            else Modifier.clip(sekil).background(Renk.Kart.copy(alpha = 0.92f).afisTonuyla(LocalAfisTonu.current, 0.26f))
                .border(1.dp, if (gecti) cerceve else LocalAfisTonu.current?.copy(alpha = 0.42f) ?: cerceve, sekil))
    ) {
        val yarim = constraints.maxWidth / 2f
        // Işık izi: merkezden topuza doğru koyulaşan iz ve topuzun çevresinde yumuşak, yuvarlak parıltı.
        // Kenarı keskin dikdörtgen çizme; topuz yaylanıp iki yana salınırken kare kutu gibi görünüyor.
        Box(Modifier.fillMaxSize().graphicsLayer {}.drawBehind {
            val dx = dx.value
            val k = k()
            if (dx == 0f) return@drawBehind
            val isik = if (dx > 0) CevapRengi else RetRengi
            val topuzX = yarim + dx
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, isik.copy(alpha = 0.30f * k)),
                startX = yarim, endX = topuzX), Offset(min(yarim, topuzX), 0f), Size(abs(dx), size.height))
            val parilti = 64.dp.toPx()
            val merkez = Offset(topuzX, size.height / 2)
            drawCircle(yumusakIsik(isik.copy(alpha = 0.5f * k), merkez, parilti),
                radius = parilti, center = merkez)
        })
        UcDugme(Modifier.align(Alignment.CenterStart).padding(start = 10.dp), RetRengi, RetRengi,
            { if (dx.value < 0) 1f + 0.18f * k() else 1f }, 135f, stringResource(R.string.reddet), reddet)
        UcDugme(Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), CevapRengi, CevapRengi,
            { if (dx.value > 0) 1f + 0.18f * k() else 1f }, 0f, stringResource(R.string.cevapla), cevapla)
        Box(
            Modifier.align(Alignment.Center).size(80.dp)
                .graphicsLayer { translationX = dx.value }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { basla() }, onDragEnd = { birak() }, onDragCancel = { birak() },
                        onHorizontalDrag = { c, d -> c.consume(); surukle(d) })
                }
                .semantics {
                    contentDescription = kaydirmaAciklamasi
                    onClick { cevapla(); true }
                },
            contentAlignment = Alignment.Center
        ) {
            if (halka != null) Box(Modifier.fillMaxSize().graphicsLayer {
                val evre = halka.value
                val s = 1f + 0.27f * evre
                scaleX = s
                scaleY = s
                alpha = 0.22f * (1f - evre)
            }
                .drawBehind { drawCircle(topuz(), size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx())) })
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    shadowElevation = (if (dx.value == 0f) 18.dp else 28.dp).toPx(); shape = CircleShape; clip = true
                    ambientShadowColor = topuz(); spotShadowColor = topuz()
                }.drawBehind { drawRect(topuz()) },
                contentAlignment = Alignment.Center
            ) {
                Ikon(Simge.TELEFON, Renk.Siyah10, 32.dp, dolu = true,
                    modifier = Modifier.graphicsLayer { rotationZ = if (dx.value < 0) 135f * k() else -12f * k() })
            }
        }
    }
}

@Composable
private fun UcDugme(modifier: Modifier, renk: Color, zemin: Color, olcek: () -> Float, donus: Float, etiket: String, tikla: () -> Unit) {
    Box(
        modifier.size(76.dp).cagriDugmesi(donus == 0f).graphicsLayer { val s = olcek(); scaleX = s; scaleY = s }.clip(CircleShape)
            .background(zemin.copy(alpha = 0.12f)).basinca(0.92f, tikla, etiket),
        contentAlignment = Alignment.Center
    ) { Ikon(Simge.TELEFON, renk, 28.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = donus }) }
}

/** Çağrı eyleminin kısa görsel onayı. */
@Composable
private fun CagriSonucu(cevap: Boolean) {
    val saydam = remember { Animatable(0f) }
    LaunchedEffect(saydam) { saydam.animateTo(1f, tween(130)) }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = saydam.value }
        .background(Color(0xFF080E1B).copy(alpha = 0.58f)), contentAlignment = Alignment.Center) {
        Row(Modifier.clip(RoundedCornerShape(28.dp)).background(Color(0xFF19212B)).padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            val renk = if (cevap) CevapRengi else RetRengi
            Ikon(if (cevap) Simge.TAMAM else Simge.KAPAT, renk, 21.dp, kalinlik = 2.4f)
            Text(stringResource(if (cevap) R.string.baglaniyor else R.string.reddedildi), style = yazi(16.sp, 750, Color.White))
        }
    }
}

/**
 * Arama afişinin üstünde temanın animasyonu: ekranın üst üçte birinde Halka'nın ses halkası, Sade'nin nabzı ya da
 * Hat'ın çizgisi. Açık renkli görsellerde de görünsün diye arkasında yumuşak koyu bir hale vardır.
 */
@Composable
private fun AfisAnimasyonu(tema: GelenArka, renk: Color, hareketli: Boolean, modifier: Modifier, numara: String = "") {
    BoxWithConstraints(modifier) {
        val merkezY = maxHeight * 0.30f
        when (tema) {
            GelenArka.HALKA, GelenArka.SADE -> Box(
                Modifier.align(Alignment.TopCenter).offset(y = merkezY - 130.dp).size(260.dp)
                    .drawBehind {
                        drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.32f), Color.Transparent)),
                            size.minDimension * 0.62f)
                    }
            ) {
                if (tema == GelenArka.HALKA) { if (hareketli) SesHalkasi(Modifier.fillMaxSize()) }
                else Nabiz(renk, hareketli)
            }
            GelenArka.HAT, GelenArka.IZ -> {
                var t by remember { mutableFloatStateOf(0.6f) }
                LaunchedEffect(hareketli) {
                    if (!hareketli) return@LaunchedEffect
                    val bas = withFrameMillis { it }
                    while (true) withFrameMillis { t = (it - bas) / 1000f }
                }
                val cizgi = remember { HatCizgisi() }
                Canvas(Modifier.fillMaxWidth().height(160.dp).align(Alignment.TopCenter).offset(y = merkezY - 80.dp)) {
                    val orta = size.height / 2
                    // Açık renkli görselde de okunsun diye çizginin arkasında yumuşak koyu şerit.
                    drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.5f to Color.Black.copy(alpha = 0.22f), 1f to Color.Transparent))
                    val zil = if (hareketli) 0.35f + 0.65f * sin(t * PI.toFloat() * 1.6f).let { it * it } else 0.7f
                    if (tema == GelenArka.IZ) {
                        val o = HatIzi.ozellik(numara)
                        val izYolu = HatIzi.yol(o, 0f, size.width, orta, orta * 0.62f * zil, t = if (hareketli) t else 0f)
                        isiltiliYol(izYolu, HatIzi.renk(numara), 2.4.dp.toPx())
                        return@Canvas
                    }
                    cizgi.ciz(this, 0f, size.width, orta, orta, zil, t, Renk.Nane, kalinlik = 2.4.dp.toPx())
                }
            }
            else -> Unit
        }
    }
}

/** Rehberde olmayan numara için: operatör doğrulaması, spam işareti ve daha önceki aramalar. */
@Composable
private fun KayitsizBilgisi(numara: String, dogrulama: Int, kisa: Boolean) {
    val surum = com.erkan.hat.AramaKurallari.surum.collectAsState().value
    val spam = remember(numara, surum) { com.erkan.hat.AramaKurallari.spamMi(numara) }
    if (dogrulama == 1 || dogrulama == 2) Text(stringResource(if (dogrulama == 1) R.string.dogrulandi else R.string.dogrulanamadi),
        style = yazi(13.sp, 700, if (dogrulama == 1) Renk.Nane else Renk.Sari), textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 8.dp))
    if (spam) Text(stringResource(R.string.spam_isaretli), style = yazi(12.5.sp, 750, Renk.KirmiziAcik),
        modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(Renk.Kirmizi.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 6.dp))
    if (kisa) return
    val gecmis by com.erkan.hat.Telefon.gecmis.collectAsState()
    val onceki = remember(gecmis, numara) { gecmis.filter { com.erkan.hat.ayniNumara(it.numara, numara) } }
    val son = onceki.firstOrNull() ?: return
    val ek = if (son.tur == com.erkan.hat.KayitTuru.CEVAPSIZ) " · " + turAdi(son.tur).lowercase() else ""
    Text(stringResource(R.string.daha_once_aradi, onceki.size, kisaZaman(son.zaman)) + ek,
        style = yazi(12.5.sp, 650, Color(0xFFD8E4F0)), textAlign = TextAlign.Center, maxLines = 2,
        modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 7.dp))
}
