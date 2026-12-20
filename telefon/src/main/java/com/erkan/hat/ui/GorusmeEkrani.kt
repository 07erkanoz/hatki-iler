package com.erkan.hat.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.widthIn
import com.erkan.hat.Arama
import com.erkan.hat.EkranDurusu
import com.erkan.hat.KonferansKatilimcisi
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.erkan.hat.R
import com.erkan.hat.SesCikisi
import com.erkan.hat.SesCikisiDurumu
import com.erkan.hat.SesTuru
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.rotate

/**
 * Süren görüşme: kişi, süre, akan dalga, mikrofon / hoparlör / tuşlar ve bitir. Gelen ekranındaki halka ve renklerle
 * aynı dil. Işıma, düğme biçimi ve avatar boyu Ayarlar'dan seçilir ([Gorunum]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GorusmeEkrani(
    ad: String, numara: String, baglandi: Boolean, baglanma: Long, sessiz: Boolean,
    sessizDegistir: () -> Unit, tusGonder: ((Char) -> Unit)?, bitir: () -> Unit,
    sesCikisi: SesCikisiDurumu = SesCikisiDurumu(), sesCikisiSec: ((String) -> Unit)? = null,
    ek: com.erkan.hat.Ek = com.erkan.hat.Ek(), beklet: (() -> Unit)? = null, aramaEkle: (() -> Unit)? = null,
    degistir: (() -> Unit)? = null, birlestir: (() -> Unit)? = null,
    tusIstegi: Int = 0, tusIstegiTamamlandi: () -> Unit = {},
    hd: Boolean = false, wifi: Boolean = false,
    hat: String = "", konferans: Boolean = false, hatKimligi: String = "",
    bekleyenGelen: Arama? = null,
    bekletVeCevapla: (() -> Unit)? = null,
    kapatVeCevapla: (() -> Unit)? = null,
    bekleyenReddet: (() -> Unit)? = null,
    digerKapat: (() -> Unit)? = null,
    konferansAyir: ((String) -> Unit)? = null,
    konferansKapat: ((String) -> Unit)? = null,
    ekranDurusu: EkranDurusu = EkranDurusu.NORMAL,
    /** Testler için: Ayarlar'daki görüşme teması yerine bu tema. */
    temaOrnek: GorusmeTemasi? = null,
    /** Bekleyen gelen aramayı hazır mesajla reddet (iki arama yan yana düzeninde). */
    bekleyenMesajla: ((String) -> Unit)? = null,
    /** Başka uygulamadan sürüklenen numara bırakılınca: arama ekle. null ise bırakma kapalı. */
    numaraBirak: ((String) -> Unit)? = null,
    /** Testler için: Ayarlar ve çoklu pencere yerine. */
    ikiAramaOrnek: Boolean? = null, darOrnek: Boolean? = null,
    sagPanelOrnek: SagPanelOrnegi? = null,
    /** Kira Takip kiracısıysa kart ve görüşme notu (yalnız o zaman çizilir; yoksa ekran aynen kalır). */
    kira: com.erkan.hat.KiraKarti? = null,
    kiraNot: com.erkan.hat.KiraNotu? = null,
    kiraNotDegis: ((com.erkan.hat.KiraNotu) -> Unit)? = null,
    /** Folio müvekkiliyse kart, ayrıntı ve görüşme notu (yalnız o zaman çizilir; yoksa ekran aynen kalır). */
    folio: com.erkan.hat.FolioKarti? = null,
    folioAyrinti: com.erkan.hat.FolioAyrinti? = null,
    folioNot: com.erkan.hat.FolioNotu? = null,
    folioNotDegis: ((com.erkan.hat.FolioNotu) -> Unit)? = null,
    /** Numara birden çok müvekkile çıktıysa adaylar; kart ve not, avukat seçince açılır. */
    folioAdaylar: List<com.erkan.hat.FolioKarti> = emptyList(),
    folioAdaySec: ((com.erkan.hat.FolioKarti) -> Unit)? = null,
    /** Testler için: müvekkil sayfası açık başlasın (1 sayfa, 2 görüşme notu). */
    folioSayfaOrnek: Int = 0,
    /** Testler için: kişinin afişi yerine bu resim (giden aramanın afişli ekranı). */
    afisOrnek: androidx.compose.ui.graphics.ImageBitmap? = null,
) {
    val renk = Renk.kisi(ad)
    val isik = when (Gorunum.isima) { Isima.KISI -> renk; Isima.TEMA -> Renk.Nane; Isima.YOK -> null }
    // Ayarlar: düğme biçimi (yuvarlak / köşeli), avatar boyu ve ışıma.
    val sekil = if (Gorunum.yuvarlak) CircleShape else RoundedCornerShape(16.dp)
    var gecen by remember { mutableLongStateOf(0L) }
    LaunchedEffect(baglandi, baglanma) {
        if (baglandi) while (true) {
            gecen = if (baglanma > 0) ((System.currentTimeMillis() - baglanma) / 1000).coerceAtLeast(0) else gecen + 1
            delay(1000)
        }
    }
    var tuslar by rememberSaveable { mutableStateOf(false) }
    // Görüşme sürerken not: açılınca yazma alanı çıkar, kaydedilen not kişinin notlarına eklenir.
    var notAcik by rememberSaveable { mutableStateOf(false) }
    BackHandler(notAcik) { notAcik = false }
    var basilan by rememberSaveable { mutableStateOf("") }
    var konferansSayfasi by remember { mutableStateOf(false) }
    var kiraNotAcik by remember { mutableStateOf(false) }
    // Folio müvekkil sayfası: 0 kapalı, 1 sekmeler, 2 görüşme notu.
    var folioSayfa by remember { mutableIntStateOf(folioSayfaOrnek) }
    BackHandler(folioSayfa != 0) { folioSayfa = 0 }
    LaunchedEffect(tusIstegi) {
        if (tusIstegi != 0) {
            tuslar = true
            tusIstegiTamamlandi()
        }
    }
    BackHandler(tuslar) { tuslar = false }

    var gorunur by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        gorunur = true
        onPauseOrDispose { gorunur = false }
    }

    // Hat: ekranı boydan boya kesen titreşen çizgi. Konuşma gibi patlamalarla genliği değişir; mikrofon kapalıyken
    // ve beklemede düzleşir. Zaman yalnız çizim aşamasında okunur, ekran yeniden oluşturulmaz.
    val beklemede = ek.beklemede
    val cizgiRengi by animateColorAsState(when {
        beklemede -> Renk.Sari
        !baglandi || sessiz -> Renk.Soluk
        else -> Renk.Nane
    }, tween(500), label = "cizgi")
    val genlik = remember { Animatable(0f) }
    val zaman = remember { mutableFloatStateOf(0f) }
    val akiyor = gorunur && !tuslar && cagriHareketli()
    // Temaların kendi hareketi: Ayarlar'da animasyon kapalıysa ya da sistemde animasyonlar kapalıysa durur.
    val temaAkiyor = akiyor
    LaunchedEffect(akiyor, baglandi, sessiz, beklemede) {
        if (!akiyor) return@LaunchedEffect
        when {
            beklemede -> { genlik.animateTo(0.02f, tween(600)); return@LaunchedEffect }
            !baglandi -> genlik.animateTo(0.18f, tween(600))
            sessiz -> genlik.animateTo(0.05f, tween(400))
        }
        if (baglandi && !sessiz) while (true) {
            val hedef = if (kotlin.random.Random.nextFloat() < 0.22f) 0.08f else 0.3f + kotlin.random.Random.nextFloat() * 0.7f
            genlik.animateTo(hedef, tween(260 + kotlin.random.Random.nextInt(420)))
            delay(80L + kotlin.random.Random.nextInt(260))
        }
    }
    LaunchedEffect(akiyor, beklemede) {
        if (!akiyor || beklemede) return@LaunchedEffect
        val bas = withFrameMillis { it } - (zaman.floatValue * 1000).toLong()
        while (true) withFrameMillis { zaman.floatValue = (it - bas) / 1000f }
    }

    var birakUzerinde by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().numaraBirakmaAlani(numaraBirak) { birakUzerinde = it }) {
    val videoVar = LocalCagriVideosu.current != null
    Box(Modifier.fillMaxSize().background(if (videoVar) Color.Transparent else Renk.Sayfa)) {
        // Genişlik kararı her yapılandırma değişiminde yeniden okunan gerçek pencere genişliğinden: Fold kapatılınca
        // katlanma bilgisi pencere kapak boyutuna geçmeden gelebiliyor; o anki genişliğe güvenilirse kapakta iç ekran
        // düzeni (iki sütun) kalıyordu. Kitap ve masaüstü duruşları da ancak yeterince geniş pencerede geçerlidir.
        val pencereEni = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
        val genis = pencereEni >= 600
        val masaustu = ekranDurusu == EkranDurusu.MASAUSTU && pencereEni >= 480
        val ciftBolme = genis && !masaustu
        // Görüşme teması: Hat (bugünkü görünüm) dışındakiler kapakta ve iç ekranın sol yarısında çizilir. Masaüstü
        // duruşunda ve çok kişili konferansta her zaman Hat kullanılır.
        val tema = if (masaustu || (konferans && ek.katilimcilar.size > 1)) GorusmeTemasi.HAT else (temaOrnek ?: Gorunum.gorusmeTemasi)
        val yeniTema = tema != GorusmeTemasi.HAT
        // Fold: iç ekranda iki arama yan yana (Ayarlar'dan, varsayılan kapalı) ve bölünmüş ekranda dar düzen.
        // Tek aramalı iç ekran ve kapak düzeni bunlardan etkilenmez.
        val ikiArama = ciftBolme && (ikiAramaOrnek ?: Gorunum.ikiAramaYanYana) && (bekleyenGelen != null || ek.diger != null)
        val pencereBoyu = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
        val dar = !ciftBolme && (darOrnek ?: (cokluPencerede() && (pencereEni < 360 || pencereBoyu < 520)))
        if (videoVar && (ikiArama || dar)) Box(Modifier.fillMaxSize().background(Renk.Zemin.copy(alpha = .78f)))
        if (ikiArama) {
            IkiAramaYanYana(ad, numara, baglandi, gecen, beklemede, sessiz, sessizDegistir, sesCikisi, sesCikisiSec,
                tusGonder, bitir, ek, bekleyenGelen, bekletVeCevapla, kapatVeCevapla, bekleyenReddet, bekleyenMesajla,
                digerKapat, degistir, birlestir?.takeIf { ek.birlesebilir && baglandi })
            return@Box
        }
        if (dar) {
            DarGorusme(ad, numara, baglandi, gecen, beklemede, sessiz, sessizDegistir, sesCikisi, sesCikisiSec,
                tusGonder, bitir, beklet, ek, degistir, bekleyenGelen, bekletVeCevapla, kapatVeCevapla, bekleyenReddet)
            return@Box
        }
        val gidenAfisi = kisiAfisi(numara)?.takeIf {
            it.tur == com.erkan.hat.AfisTuru.VIDEO || it.tur == com.erkan.hat.AfisTuru.RESIM || it.tur == com.erkan.hat.AfisTuru.SLAYT
        }
        val gidenGoster = (gidenAfisi != null || afisOrnek != null) && !baglandi && !masaustu && !konferans &&
            ek.diger == null && bekleyenGelen == null && !tuslar && !notAcik && !kiraNotAcik && folioSayfa == 0
        // Afiş ve görüşme denetimleri tek video yüzeyinin üzerinde yer değiştirir.
        val gecisMs = if (cagriHareketli()) GECIS_MS else 0
        val panel by androidx.compose.animation.core.animateFloatAsState(
            if (videoVar && gidenGoster) 0f else 1f, tween(gecisMs, easing = Yay), label = "gorusmePaneli")
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = panel; translationY = (1f - panel) * 18.dp.toPx() }
            .then(if (gidenGoster) Modifier.clearAndSetSemantics { } else Modifier)) {
        if (videoVar) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            listOf(Renk.Zemin.copy(alpha = .62f), Renk.Zemin.copy(alpha = .38f), Renk.Zemin.copy(alpha = .89f)))))
        // Fotoğraflı kişi: ekranın üst yarısında bulanık fotoğraf, aşağı doğru zemine karışır. Geniş düzen kendi zeminini çizer.
        val foto = kisiFotosu(ad, numara)
        // Saydam arka planda (duvar kâğıdı / Mica) zemin zaten görünür; bulanık kişi fotoğrafı ve ışık çizilmez.
        if (yeniTema && !ciftBolme) GorusmeTemaZemini(tema, isik ?: renk, numara, gecen, baglandi, temaAkiyor, Modifier.fillMaxSize())
        else if (ciftBolme || Gorunum.saydam || videoVar) Unit
        else if (foto != null) {
            androidx.compose.foundation.Image(foto, null,
                Modifier.fillMaxWidth().fillMaxHeight(0.62f).blur(36.dp).graphicsLayer { alpha = 0.55f },
                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.62f).background(Brush.verticalGradient(
                0f to Renk.Zemin.copy(alpha = 0.35f), 0.55f to Renk.Zemin.copy(alpha = 0.55f), 1f to Renk.Zemin)))
        }
        // Fotoğraf yoksa kişinin renginden sağ üst köşeye düşen yumuşak ışık.
        else if (isik != null) Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.86f, 150.dp.toPx())
            val r = 260.dp.toPx()
            drawCircle(Brush.radialGradient(listOf(isik.copy(alpha = 0.16f), Color.Transparent), c, r), r, c)
        }

        val etiketSatiri: @Composable () -> Unit = {
            // Hat etiketi: nokta, operatör ve HD / Wi-Fi tek satırda.
            Row(Modifier.padding(top = 18.dp, start = 24.dp, end = 24.dp).yuksel(),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SabitNokta(if (beklemede) Renk.Sari else if (baglandi) Renk.Nane else Renk.Soluk)
                HatRozeti(hatKimligi)
                val etiket = buildList {
                    add(hat.ifBlank { hatEtiketi() })
                    if (baglandi && hd) add(stringResource(R.string.gorusme_hd))
                    if (baglandi && wifi) add(stringResource(R.string.gorusme_wifi))
                }.joinToString("  ·  ").uppercase(java.util.Locale.forLanguageTag("tr"))
                Text(etiket, style = yazi(11.sp, 700, if (beklemede) Renk.Sari else Renk.Nane, 1.6.sp), maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (konferans && ek.katilimcilar.isNotEmpty()) {
                    Row(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(Renk.Nane.copy(alpha = 0.16f))
                            .border(1.dp, Renk.Nane.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .basinca(0.95f, { konferansSayfasi = true })
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Ikon(Simge.KISILER, Renk.Nane, 13.dp)
                        Text(stringResource(R.string.konferans_baslik, ek.katilimcilar.size),
                            style = yazi(11.sp, 700, Renk.Nane))
                    }
                }
            }
        }
        val ustBilgi: @Composable () -> Unit = {
            etiketSatiri()

            // Kişi: büyük, sola yaslı ad; sağda fotoğraf ya da harf avatarı.
            Row(Modifier.padding(top = if (masaustu) 10.dp else 20.dp, start = 24.dp, end = 24.dp).fillMaxWidth(),
                verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(ad, style = yazi(if (tuslar && !ciftBolme) 26.sp else if (masaustu) 30.sp else 40.sp, 800, Renk.Metin, (-1.2).sp)
                        .copy(lineHeight = if (tuslar && !ciftBolme) 30.sp else if (masaustu) 34.sp else 43.sp),
                        maxLines = if (tuslar && !ciftBolme || masaustu) 1 else 3, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.yuksel(60, 18.dp, 550))
                    if (numaraBicimi(numara) != ad) Text(numaraBicimi(numara), style = yazi(14.sp, 500, Renk.Soluk, 0.3.sp),
                        modifier = Modifier.padding(top = 6.dp).yuksel(110))
                }
                val avatarBoyu by animateDpAsState(if (tuslar && !ciftBolme) 52.dp else if (masaustu) 56.dp else if (Gorunum.buyukAvatar) 84.dp else 60.dp, label = "ab")
                if (konferans && ek.katilimcilar.size > 1) YiginAvatar(ek.katilimcilar, avatarBoyu * 0.8f, Modifier.yuksel(140))
                else AfisAvatari(ad, numara, avatarBoyu, RoundedCornerShape(avatarBoyu * 0.3f), Modifier.cagriAvatari())
            }
        }

        val dalgaVeSure: @Composable () -> Unit = {
            Canvas(Modifier.fillMaxWidth().height(if (masaustu) 72.dp else 120.dp)) {
                val orta = size.height / 2
                val g = genlik.value
                val t = zaman.floatValue
                drawLine(cizgiRengi.copy(alpha = 0.14f), Offset(0f, orta), Offset(size.width, orta), 1.dp.toPx())
                val yol = Path()
                val adim = 240
                for (i in 0..adim) {
                    val x = size.width * i / adim
                    val u = i / adim.toFloat()
                    val zarf = sin(PI.toFloat() * u)
                    val dalga = sin(u * 42f + t * 6.2f) * sin(u * 9.4f - t * 1.7f + 1f) + 0.39f * sin(u * 126f + t * 11f)
                    val y = orta + zarf * g * dalga * orta * 0.62f
                    if (i == 0) yol.moveTo(x, y) else yol.lineTo(x, y)
                }
                drawPath(yol, cizgiRengi.copy(alpha = 0.18f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
                drawPath(yol, cizgiRengi, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
            }
            Column(Modifier.padding(start = 22.dp, end = 24.dp, top = 2.dp)) {
                if (beklemede) Text(stringResource(R.string.beklemede).uppercase(java.util.Locale.forLanguageTag("tr")),
                    style = yazi(12.sp, 700, Renk.Sari, 1.6.sp), modifier = Modifier.padding(start = 2.dp))
                Text(if (baglandi) sure(gecen) else stringResource(R.string.araniyor),
                    style = yazi(if (baglandi) (if (masaustu) 44.sp else 64.sp) else 30.sp, 300,
                        if (beklemede) Renk.Sari else if (baglandi) Renk.Metin else Renk.Soluk,
                        (-1.5).sp).copy(fontFeatureSettings = "tnum"),
                    maxLines = 1)
            }
        }

        val tusTakimiPaneli: @Composable (Modifier) -> Unit = { m ->
            Column(m.verticalScroll(rememberScrollState()).padding(horizontal = if (ciftBolme) 20.dp else 40.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(basilan.takeLast(18), style = yazi(26.sp, 400, Renk.Metin, 1.sp), modifier = Modifier.height(34.dp))
                listOf("123", "456", "789", "*0#").forEach { s ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        s.forEach { d ->
                            Box(Modifier.weight(1f).height(52.dp).clip(if (Gorunum.yuvarlak) RoundedCornerShape(26.dp) else RoundedCornerShape(16.dp)).background(Renk.Yuzey2)
                                .basinca(0.92f, { basilan += d; tusGonder?.invoke(d) }, d.toString()),
                                contentAlignment = Alignment.Center) { Text(d.toString(), style = yazi(22.sp, 500)) }
                        }
                    }
                }
            }
        }

        // Kira Takip kartı: yalnız kiracı aramasında; "Görüşme notu" formu görüşmeden çıkmadan açar.
        val kiraKilitli = kilitliMi()
        val kiraNotuAcilir = kira != null && kiraNot != null && kiraNotDegis != null
        val folioAcilir = folio != null && folioAyrinti != null
        val folioSecim = folio == null && folioAdaySec != null && folioAdaylar.isNotEmpty()
        val folioGorunumu = folio?.let { FolioAyar.gorunum(it.mid) }
        val kiraKarti: @Composable (Modifier) -> Unit = { m ->
            if (kira != null) KiraKartiGorunumu(kira, m, kiraKilitli, adGoster = kira.ad.isNotBlank() && kira.ad != ad,
                notAc = if (kiraNotuAcilir) ({ kiraNotAcik = true; folioSayfa = 0; tuslar = false; notAcik = false }) else null)
            if (folio != null && folioGorunumu != null) FolioKartiGorunumu(folio, folioAyrinti, folioGorunumu,
                if (kira != null) m.padding(top = 6.dp) else m, kiraKilitli,
                adGoster = folio.ad.isNotBlank() && folio.ad != ad && kira == null,
                // Telefonda görüşme ekranı bozulmasın: kısa kart, dokununca müvekkil sayfası alttan açılır.
                kisa = kira != null || !ciftBolme,
                notAc = if (folioAcilir && folioNot != null && folioNotDegis != null) ({ folioSayfa = 2; kiraNotAcik = false; tuslar = false; notAcik = false }) else null,
                ac = if (folioAcilir) ({ folioSayfa = 1; kiraNotAcik = false; tuslar = false; notAcik = false }) else null)
            else if (folioSecim) FolioAdaySecimi(folioAdaylar, folioAdaySec,
                if (kira != null) m.padding(top = 6.dp) else m, kiraKilitli)
        }
        val folioSayfasi: @Composable (Modifier) -> Unit = { m ->
            if (folio != null && folioAyrinti != null && folioGorunumu != null) FolioMuvekkilSayfasi(folio, folioAyrinti, folioGorunumu,
                folioNot, folioNotDegis, if (baglandi) sure(gecen) else stringResource(R.string.araniyor), { folioSayfa = 0 }, m,
                notIle = folioSayfa == 2)
        }

        // İki arama varken: konuşulan ve bekleyen birlikte, altlarında Değiştir / Birleştir. Konferansta kişiler listesi.
        val digerAramaKarti: @Composable () -> Unit = {
            if (ek.diger != null) IkiAramaBolumu(
                ad = ad, numara = numara, gecen = gecen, beklemede = beklemede, ek = ek,
                bitir = bitir, digerKapat = digerKapat, degistir = degistir,
                birlestir = birlestir?.takeIf { ek.birlesebilir && baglandi },
                modifier = Modifier.padding(bottom = 10.dp, start = if (ciftBolme) 0.dp else 14.dp, end = if (ciftBolme) 0.dp else 14.dp),
            )
            else if (konferans && ek.katilimcilar.isNotEmpty() && ciftBolme) KonferansBolumu(
                ek.katilimcilar, ayir = { id -> konferansAyir?.invoke(id) }, kapat = { id -> konferansKapat?.invoke(id) },
                modifier = Modifier.padding(bottom = 10.dp, start = if (ciftBolme) 0.dp else 14.dp, end = if (ciftBolme) 0.dp else 14.dp),
            )
        }

        val kontrolVeBitir: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    Modifier.padding(horizontal = 12.dp).widthIn(max = 400.dp)
                        .fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(Renk.Yuzey.copy(alpha = 0.7f)).border(1.dp, Renk.Cizgi, RoundedCornerShape(28.dp))
                        .padding(vertical = 12.dp, horizontal = 8.dp).yuksel(200),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Kontrol(if (sessiz) Simge.MIKROFON_KAPALI else Simge.MIKROFON,
                        stringResource(if (sessiz) R.string.sesi_ac else R.string.sessiz_kisa), sessiz, sekil, sessizDegistir,
                        modifier = Modifier.weight(1f))
                    SesCikisiKontrolu(sesCikisi, sekil, sesCikisiSec, modifier = Modifier.weight(1f))
                    Kontrol(Simge.TUS_TAKIMI, stringResource(R.string.tuslar), tuslar, sekil,
                        kalinlik = 3.2f, tikla = tusGonder?.let { { tuslar = !tuslar; if (tuslar) notAcik = false } }, modifier = Modifier.weight(1f))
                    Kontrol(Simge.BEKLET, stringResource(if (beklemede) R.string.devam else R.string.beklet), beklemede, sekil,
                        tikla = beklet?.takeIf { baglandi && (ek.bekletilebilir || beklemede) }, modifier = Modifier.weight(1f))
                    Kontrol(Simge.ARTI, stringResource(R.string.ekle_kisa), false, sekil,
                        tikla = aramaEkle?.takeIf { baglandi && ek.diger == null && ek.eklenebilir }, modifier = Modifier.weight(1f))
                    Kontrol(Simge.KALEM, stringResource(R.string.not_kisa), notAcik, sekil,
                        tikla = numara.takeIf { it.isNotBlank() }?.let { { notAcik = !notAcik; if (notAcik) tuslar = false } },
                        modifier = Modifier.weight(1f))
                }
                Row(
                    Modifier.padding(top = 14.dp, bottom = 22.dp).width(196.dp).height(58.dp).cagriDugmesi()
                        .clip(RoundedCornerShape(29.dp)).background(Renk.Kirmizi)
                        .basinca(0.95f, bitir, stringResource(R.string.bitir)).padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                ) {
                    Ikon(Simge.TELEFON, Renk.KirmiziKoyu, 24.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = 135f })
                    Text(stringResource(R.string.bitir), style = yazi(17.sp, 700, Renk.KirmiziKoyu, 0.2.sp))
                }
            }
        }

        val katlanma = katlanmaGecisi(ciftBolme)
        if (ciftBolme) {
            // Galaxy Z Fold açık iç ekran / geniş pencere. Sol yarı kişiye ait: bulanık fotoğraf (ya da kişi renginde
            // süzülen ışık) zemin, ortada sese tepki veren halkalı büyük fotoğraf, ad, Hat çizgisi ve iri ince süre.
            // Sağ yarı işe ait: bu kişiyle son aramalar ve not (tuşlar açılınca yerini tuş takımı alır), 3×2 büyük
            // düğme ve geniş Bitir.
            val hareketli = temaAkiyor
            val sonsuz = if (hareketli) rememberInfiniteTransition(label = "genis") else null
            val donus = sonsuz?.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "donus")
            val nefes = sonsuz?.animateFloat(0f, 1f, infiniteRepeatable(tween(3400, easing = LinearEasing)), label = "nefes")
            val genisEtiket: @Composable () -> Unit = {
                Row(Modifier.padding(horizontal = 24.dp).yuksel(),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SabitNokta(if (beklemede) Renk.Sari else if (baglandi) Renk.Nane else Renk.Soluk)
                    HatRozeti(hatKimligi)
                    val etiket = buildList {
                        add(hat.ifBlank { hatEtiketi() })
                        if (baglandi && hd) add(stringResource(R.string.gorusme_hd))
                        if (baglandi && wifi) add(stringResource(R.string.gorusme_wifi))
                    }.joinToString("  ·  ").uppercase(java.util.Locale.forLanguageTag("tr"))
                    Text(etiket, style = yazi(12.sp, 700, if (beklemede) Renk.Sari else Renk.Nane, 1.8.sp), maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                }
            }
            Row(Modifier.fillMaxSize()) {
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().sutunGecisi(katlanma, -1).clipToBounds()) {
                    if (yeniTema) GorusmeTemaZemini(tema, isik ?: renk, numara, gecen, baglandi, temaAkiyor, Modifier.matchParentSize())
                    else if (Gorunum.saydam || videoVar) Unit
                    else if (foto != null) {
                        androidx.compose.foundation.Image(foto, null,
                            Modifier.matchParentSize().blur(48.dp).graphicsLayer {
                                alpha = 0.5f
                                val o = if (hareketli) 1.08f + 0.03f * sin((nefes?.value ?: 0f) * 2f * PI.toFloat()) else 1.08f
                                scaleX = o; scaleY = o
                            },
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                            0f to Renk.Zemin.copy(alpha = 0.45f), 0.6f to Renk.Zemin.copy(alpha = 0.6f), 1f to Renk.Zemin)))
                    } else if (isik != null) Canvas(Modifier.matchParentSize()) {
                        // İki yumuşak ışık yavaşça yer değiştirir.
                        val a1 = if (hareketli) (nefes?.value ?: 0f) * 2f * PI.toFloat() else 0f
                        val c1 = Offset(size.width * (0.5f + 0.18f * sin(a1)), size.height * (0.34f + 0.06f * sin(a1 * 2f)))
                        val c2 = Offset(size.width * (0.5f - 0.2f * sin(a1 + 1.4f)), size.height * (0.72f + 0.05f * sin(a1 + 0.6f)))
                        val r = size.minDimension * 0.62f
                        drawCircle(Brush.radialGradient(listOf(isik.copy(alpha = 0.20f), Color.Transparent), c1, r), r, c1)
                        drawCircle(Brush.radialGradient(listOf(Renk.Nane.copy(alpha = 0.08f), Color.Transparent), c2, r * 0.8f), r * 0.8f, c2)
                    }
                    val bolmeBoyu = maxHeight
                    val alcak = bolmeBoyu < 560.dp
                    val kartli = kira != null || folio != null || folioSecim
                    val avatarBoyu = (bolmeBoyu * if (kartli) 0.15f else 0.24f).coerceIn(if (kartli) 72.dp else 96.dp, 188.dp)
                    val halkaBoyu = avatarBoyu * 1.42f
                    if (yeniTema) Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(vertical = 12.dp)) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { genisEtiket() }
                        GorusmeTemaIcerigi(tema, ad, numara, gecen, baglandi, beklemede, isik ?: renk, temaAkiyor,
                            genis = true, kartBloklari = false, modifier = Modifier.weight(1f).fillMaxWidth())
                        kiraKarti(Modifier.padding(horizontal = 22.dp, vertical = 8.dp))
                    } else
                    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        // Hat etiketi ortada.
                        Row(Modifier.padding(horizontal = 24.dp).yuksel(),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SabitNokta(if (beklemede) Renk.Sari else if (baglandi) Renk.Nane else Renk.Soluk)
                            HatRozeti(hatKimligi)
                            val etiket = buildList {
                                add(hat.ifBlank { hatEtiketi() })
                                if (baglandi && hd) add(stringResource(R.string.gorusme_hd))
                                if (baglandi && wifi) add(stringResource(R.string.gorusme_wifi))
                            }.joinToString("  ·  ").uppercase(java.util.Locale.forLanguageTag("tr"))
                            Text(etiket, style = yazi(12.sp, 700, if (beklemede) Renk.Sari else Renk.Nane, 1.8.sp), maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (konferans && ek.katilimcilar.isNotEmpty()) {
                                Text(stringResource(R.string.konferans_baslik, ek.katilimcilar.size), style = yazi(11.sp, 700, Renk.Nane),
                                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Renk.Nane.copy(alpha = 0.16f))
                                        .basinca(0.95f, { konferansSayfasi = true }).padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }
                        // Fotoğraf ve sese tepki veren halka: çubuklar dalganın genliğiyle uzar, ince bir ışık halkada döner.
                        Box(Modifier.padding(top = 10.dp).size(halkaBoyu).yuksel(80, 24.dp, 650), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.matchParentSize()) {
                                val m = Offset(size.width / 2, size.height / 2)
                                val r = size.minDimension * 0.385f
                                val g = genlik.value
                                val t = zaman.floatValue
                                val n = 72
                                for (i in 0 until n) {
                                    val u = i.toFloat() / n
                                    val k = kotlin.math.abs(sin(u * 18.8f + t * 3.1f) * sin(u * 6.3f - t * 1.2f + 0.7f))
                                    val boy = 3.dp.toPx() + g * size.minDimension * 0.09f * (0.3f + 0.7f * k)
                                    rotate(360f * u, m) {
                                        drawLine(cizgiRengi.copy(alpha = 0.22f + 0.6f * k * (0.3f + g)),
                                            Offset(m.x, m.y - r), Offset(m.x, m.y - r - boy), 2.6.dp.toPx(), StrokeCap.Round)
                                    }
                                }
                                rotate(donus?.value ?: 0f, m) {
                                    drawCircle(Brush.sweepGradient(listOf(Color.Transparent, cizgiRengi.copy(alpha = 0.55f),
                                        Color.Transparent, Color.Transparent), m), r - 7.dp.toPx(), m, style = Stroke(1.6.dp.toPx()))
                                }
                            }
                            if (konferans && ek.katilimcilar.size > 1) YiginAvatar(ek.katilimcilar, avatarBoyu * 0.78f)
                            else AfisAvatari(ad, numara, avatarBoyu, RoundedCornerShape(avatarBoyu * 0.32f),
                                yaziBoyutu = (avatarBoyu.value * 0.34f).sp,
                                modifier = Modifier.cagriAvatari().graphicsLayer {
                                    val o = if (hareketli && baglandi && !beklemede) 1f + 0.018f * sin((nefes?.value ?: 0f) * 2f * PI.toFloat()) else 1f
                                    scaleX = o; scaleY = o
                                }.shadow(28.dp, RoundedCornerShape(avatarBoyu * 0.32f), ambientColor = Color.Black, spotColor = Color.Black))
                        }
                        Text(ad, style = yazi(if (alcak) 32.sp else 42.sp, 800, Renk.Metin, (-1.2).sp)
                            .copy(lineHeight = 46.sp), textAlign = TextAlign.Center,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp, start = 28.dp, end = 28.dp).yuksel(160, 18.dp, 550))
                        if (numaraBicimi(numara) != ad) Text(numaraBicimi(numara), style = yazi(15.sp, 500, Renk.Metin2, 0.3.sp),
                            modifier = Modifier.padding(top = 6.dp).yuksel(210))
                        if (kira == null && folio == null && !folioSecim) Canvas(Modifier.padding(top = 14.dp).fillMaxWidth().height(if (alcak) 64.dp else 96.dp).yuksel(260)) {
                            val orta = size.height / 2
                            val g = genlik.value
                            val t = zaman.floatValue
                            drawLine(cizgiRengi.copy(alpha = 0.14f), Offset(0f, orta), Offset(size.width, orta), 1.dp.toPx())
                            val yol = Path()
                            val adim = 220
                            for (i in 0..adim) {
                                val x = size.width * i / adim
                                val u = i / adim.toFloat()
                                val zarf = sin(PI.toFloat() * u)
                                val dalga = sin(u * 36f + t * 6.2f) * sin(u * 8.4f - t * 1.7f + 1f) + 0.39f * sin(u * 110f + t * 11f)
                                val y = orta + zarf * g * dalga * orta * 0.66f
                                if (i == 0) yol.moveTo(x, y) else yol.lineTo(x, y)
                            }
                            drawPath(yol, cizgiRengi.copy(alpha = 0.18f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
                            drawPath(yol, cizgiRengi, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
                        }
                        if (beklemede) Text(stringResource(R.string.beklemede).uppercase(java.util.Locale.forLanguageTag("tr")),
                            style = yazi(12.sp, 700, Renk.Sari, 1.8.sp), modifier = Modifier.padding(top = 6.dp))
                        androidx.compose.animation.AnimatedContent(baglandi, label = "sure",
                            transitionSpec = { cagriGecisi(hareketli, false) }) { b ->
                            Text(if (b) sure(gecen) else stringResource(R.string.araniyor),
                                style = yazi(if (b) (if (kira != null || folio != null || folioSecim) 34.sp else if (alcak) 54.sp else 72.sp) else 30.sp, 300,
                                    if (beklemede) Renk.Sari else if (b) Renk.Metin else Renk.Soluk, (-2).sp)
                                    .copy(fontFeatureSettings = "tnum"), maxLines = 1)
                        }
                        kiraKarti(Modifier.padding(start = 22.dp, end = 22.dp, top = 12.dp))
                    }
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(Renk.Cizgi))
                Column(
                    Modifier.weight(1f).fillMaxHeight().sutunGecisi(katlanma, 1).statusBarsPadding().navigationBarsPadding()
                        .padding(start = 28.dp, end = 28.dp, top = 20.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    digerAramaKarti()
                    androidx.compose.animation.AnimatedContent(if (tuslar) 1 else if (notAcik) 2 else if (kiraNotAcik && kiraNotuAcilir) 3
                        else if (folioSayfa != 0 && folioAcilir) 3 + folioSayfa else 0, Modifier.weight(1f).fillMaxWidth(), label = "sag",
                        transitionSpec = { cagriGecisi(gecisMs > 0, false) }) { t ->
                        when (t) {
                            1 -> tusTakimiPaneli(Modifier.fillMaxSize())
                            4, 5 -> folioSayfasi(Modifier.fillMaxSize())
                            3 -> if (kiraNot != null && kiraNotDegis != null) KiraNotSayfasi(kiraNot, kiraNotDegis,
                                if (baglandi) sure(gecen) else stringResource(R.string.araniyor), { kiraNotAcik = false }, Modifier.fillMaxSize())
                            2 -> Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
                                GorusmeNotu(numara, { notAcik = false }, Modifier)
                            }
                            else -> SagPanelSekmeleri(ad, if (konferans) "" else numara, Modifier.fillMaxSize(), sagPanelOrnek) { m ->
                                if (tema == GorusmeTemasi.KART) KisiKartiBloklari(ad, numara, m,
                                    notEkle = numara.takeIf { it.isNotBlank() }?.let { { notAcik = true; tuslar = false } })
                                else GorusmeBilgiPaneli(ad, numara, m,
                                    notEkle = numara.takeIf { it.isNotBlank() }?.let { { notAcik = true; tuslar = false } })
                            }
                        }
                    }
                    // 3×2 büyük düğme; sırayla aşağıdan gelir.
                    val ctx = LocalContext.current
                    val buyuk = 68.dp
                    Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Kontrol(if (sessiz) Simge.MIKROFON_KAPALI else Simge.MIKROFON,
                                stringResource(if (sessiz) R.string.sesi_ac else R.string.sessiz_kisa), sessiz, sekil, sessizDegistir,
                                boyut = buyuk, modifier = Modifier.weight(1f).yuksel(220, 22.dp))
                            SesCikisiKontrolu(sesCikisi, sekil, sesCikisiSec, boyut = buyuk, modifier = Modifier.weight(1f).yuksel(260, 22.dp))
                            Kontrol(Simge.TUS_TAKIMI, stringResource(R.string.tuslar), tuslar, sekil,
                                kalinlik = 3.2f, tikla = tusGonder?.let { { tuslar = !tuslar } }, boyut = buyuk,
                                modifier = Modifier.weight(1f).yuksel(300, 22.dp))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Kontrol(Simge.BEKLET, stringResource(if (beklemede) R.string.devam else R.string.beklet), beklemede, sekil,
                                tikla = beklet?.takeIf { baglandi && (ek.bekletilebilir || beklemede) }, boyut = buyuk,
                                modifier = Modifier.weight(1f).yuksel(340, 22.dp))
                            Kontrol(Simge.ARTI, stringResource(R.string.arama_ekle), false, sekil,
                                tikla = aramaEkle?.takeIf { baglandi && ek.diger == null && ek.eklenebilir }, boyut = buyuk,
                                modifier = Modifier.weight(1f).yuksel(380, 22.dp))
                            Kontrol(Simge.KISI, stringResource(R.string.gorusme_kisi), false, sekil,
                                tikla = numara.takeIf { it.isNotBlank() }?.let { n -> {
                                    runCatching {
                                        ctx.startActivity(android.content.Intent(ctx, com.erkan.hat.MainActivity::class.java)
                                            .setAction(com.erkan.hat.MainActivity.EYLEM_KISI_AC)
                                            .putExtra(com.erkan.hat.Bildirim.EK_NUMARA, n)
                                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                    Unit
                                } }, boyut = buyuk, modifier = Modifier.weight(1f).yuksel(420, 22.dp))
                        }
                    }
                    // Geniş Bitir: üzerinden yavaşça ışık geçer.
                    val parilti = sonsuz?.animateFloat(-0.4f, 1.4f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "parilti")
                    Row(
                        Modifier.padding(top = 22.dp).widthIn(max = 460.dp).fillMaxWidth().height(64.dp).cagriDugmesi()
                            .shadow(18.dp, RoundedCornerShape(32.dp), ambientColor = Renk.Kirmizi, spotColor = Renk.Kirmizi)
                            .clip(RoundedCornerShape(32.dp)).background(Renk.Kirmizi)
                            .then(if (hareketli) Modifier.drawWithContent {
                                drawContent()
                                val x = size.width * (parilti?.value ?: -0.4f)
                                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent),
                                    Offset(x - size.height * 1.6f, 0f), Offset(x + size.height * 1.6f, size.height)))
                            } else Modifier)
                            .basinca(0.97f, bitir, stringResource(R.string.bitir)).padding(horizontal = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                    ) {
                        Ikon(Simge.TELEFON, Renk.KirmiziKoyu, 26.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = 135f })
                        Text(stringResource(if (konferans && ek.katilimcilar.isNotEmpty()) R.string.konferansi_bitir else R.string.bitir),
                            style = yazi(19.sp, 700, Renk.KirmiziKoyu, 0.2.sp))
                    }
                }
            }
        } else if (masaustu) {
            // Galaxy Z Fold Flex Mode (yarı katlı masaüstü): üst yarıda kişi/dalga, alt yarıda dokunmatik kontroller.
            Column(Modifier.fillMaxSize().sutunGecisi(katlanma, 0).statusBarsPadding().navigationBarsPadding()) {
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceBetween) {
                    Column { ustBilgi(); kiraKarti(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                    Column(Modifier.padding(bottom = 12.dp)) { dalgaVeSure() }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi))
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Bottom) {
                    digerAramaKarti()
                    if (tuslar) tusTakimiPaneli(Modifier.weight(1f).fillMaxWidth())
                    else if (notAcik) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        GorusmeNotu(numara, { notAcik = false }, Modifier.padding(horizontal = 16.dp).imePadding())
                    }
                    else Spacer(Modifier.weight(1f))
                    kontrolVeBitir()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().sutunGecisi(katlanma, 0).statusBarsPadding().navigationBarsPadding()) {
                if (yeniTema && !tuslar && !notAcik) etiketSatiri() else ustBilgi()
                Column(Modifier.weight(1f).fillMaxWidth()) {
                    if (notAcik) {
                        Text(if (baglandi) sure(gecen) else stringResource(R.string.araniyor),
                            style = yazi(15.sp, 600, Renk.Nane, 0.5.sp).copy(fontFeatureSettings = "tnum"),
                            modifier = Modifier.padding(start = 24.dp, top = 6.dp))
                        Spacer(Modifier.weight(1f))
                        GorusmeNotu(numara, { notAcik = false }, Modifier.padding(horizontal = 16.dp).imePadding())
                        Spacer(Modifier.height(12.dp))
                    } else if (!tuslar && yeniTema) {
                        GorusmeTemaIcerigi(tema, ad, numara, gecen, baglandi, beklemede, isik ?: renk, temaAkiyor,
                            genis = false, kartBloklari = true, modifier = Modifier.weight(1f).fillMaxWidth())
                        kiraKarti(Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                        digerAramaKarti()
                    } else if (!tuslar) {
                        Spacer(Modifier.weight(0.8f))
                        dalgaVeSure()
                        Spacer(Modifier.weight(1f))
                        kiraKarti(Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                        digerAramaKarti()
                    } else {
                        Text(if (baglandi) sure(gecen) else stringResource(R.string.araniyor),
                            style = yazi(15.sp, 600, Renk.Nane, 0.5.sp).copy(fontFeatureSettings = "tnum"),
                            modifier = Modifier.padding(start = 24.dp, top = 6.dp))
                        tusTakimiPaneli(Modifier.weight(1f).fillMaxWidth())
                    }
                }
                kontrolVeBitir()
            }
        }

        if (folioSayfa != 0 && folioAcilir && !ciftBolme) {
            ModalBottomSheet(
                onDismissRequest = { folioSayfa = 0 },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Renk.KartOpak,
                contentColor = Renk.Metin,
            ) {
                folioSayfasi(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp).imePadding())
            }
        }

        if (kiraNotAcik && kiraNotuAcilir && !ciftBolme) {
            ModalBottomSheet(
                onDismissRequest = { kiraNotAcik = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Renk.Yuzey2,
                contentColor = Renk.Metin,
            ) {
                KiraNotSayfasi(kiraNot, kiraNotDegis, if (baglandi) sure(gecen) else stringResource(R.string.araniyor),
                    { kiraNotAcik = false }, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp).imePadding())
            }
        }

        }
        AnimatedVisibility(gidenGoster, enter = fadeIn(tween(gecisMs / 2)), exit = fadeOut(tween(gecisMs * 2 / 3))) {
            val ctx = LocalContext.current
            androidx.compose.runtime.CompositionLocalProvider(LocalGidenAfis provides true) {
                // Altındaki görüşme düzenine dokunma geçmesin.
                Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
                    GelenEkrani(ad, numara, 0, sessiz, sessizDegistir, mesaj = null, hatirlat = {}, cevapla = {}, reddet = {},
                        gorusmeyeGec = {}, kapandi = {}, hat = hat, hatKimligi = hatKimligi, ozelOrnek = afisOrnek,
                        giden = { genisDuzen ->
                            val tusAc = tusGonder?.let { { tuslar = true; notAcik = false } }
                            if (genisDuzen) Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                val buyuk = 68.dp
                                Column(Modifier.widthIn(max = 460.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        Kontrol(if (sessiz) Simge.MIKROFON_KAPALI else Simge.MIKROFON,
                                            stringResource(if (sessiz) R.string.sesi_ac else R.string.sessiz_kisa), sessiz, sekil, sessizDegistir,
                                            boyut = buyuk, modifier = Modifier.weight(1f))
                                        SesCikisiKontrolu(sesCikisi, sekil, sesCikisiSec, boyut = buyuk, modifier = Modifier.weight(1f))
                                        Kontrol(Simge.TUS_TAKIMI, stringResource(R.string.tuslar), false, sekil,
                                            kalinlik = 3.2f, tikla = tusAc, boyut = buyuk, modifier = Modifier.weight(1f))
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        Kontrol(Simge.BEKLET, stringResource(R.string.beklet), false, sekil, tikla = null,
                                            boyut = buyuk, modifier = Modifier.weight(1f))
                                        Kontrol(Simge.ARTI, stringResource(R.string.arama_ekle), false, sekil, tikla = null,
                                            boyut = buyuk, modifier = Modifier.weight(1f))
                                        Kontrol(Simge.KISI, stringResource(R.string.gorusme_kisi), false, sekil,
                                            tikla = numara.takeIf { it.isNotBlank() }?.let { n -> {
                                                runCatching {
                                                    ctx.startActivity(android.content.Intent(ctx, com.erkan.hat.MainActivity::class.java)
                                                        .setAction(com.erkan.hat.MainActivity.EYLEM_KISI_AC)
                                                        .putExtra(com.erkan.hat.Bildirim.EK_NUMARA, n)
                                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                                                }
                                                Unit
                                            } }, boyut = buyuk, modifier = Modifier.weight(1f))
                                    }
                                }
                                Row(
                                    Modifier.padding(top = 22.dp).widthIn(max = 460.dp).fillMaxWidth().height(64.dp)
                                        .shadow(18.dp, RoundedCornerShape(32.dp), ambientColor = Renk.Kirmizi, spotColor = Renk.Kirmizi)
                                        .clip(RoundedCornerShape(32.dp)).background(Renk.Kirmizi)
                                        .basinca(0.97f, bitir, stringResource(R.string.bitir)).padding(horizontal = 22.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                                ) {
                                    Ikon(Simge.TELEFON, Renk.KirmiziKoyu, 26.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = 135f })
                                    Text(stringResource(R.string.bitir), style = yazi(19.sp, 700, Renk.KirmiziKoyu, 0.2.sp))
                                }
                            } else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(
                                    Modifier.padding(horizontal = 12.dp).widthIn(max = 400.dp).fillMaxWidth()
                                        .afisCami(RoundedCornerShape(28.dp)).padding(vertical = 12.dp, horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    Kontrol(if (sessiz) Simge.MIKROFON_KAPALI else Simge.MIKROFON,
                                        stringResource(if (sessiz) R.string.sesi_ac else R.string.sessiz_kisa), sessiz, sekil, sessizDegistir,
                                        modifier = Modifier.weight(1f))
                                    SesCikisiKontrolu(sesCikisi, sekil, sesCikisiSec, modifier = Modifier.weight(1f))
                                    Kontrol(Simge.TUS_TAKIMI, stringResource(R.string.tuslar), false, sekil,
                                        kalinlik = 3.2f, tikla = tusAc, modifier = Modifier.weight(1f))
                                    Kontrol(Simge.BEKLET, stringResource(R.string.beklet), false, sekil, tikla = null, modifier = Modifier.weight(1f))
                                    Kontrol(Simge.ARTI, stringResource(R.string.ekle_kisa), false, sekil, tikla = null, modifier = Modifier.weight(1f))
                                    Kontrol(Simge.KALEM, stringResource(R.string.not_kisa), false, sekil,
                                        tikla = numara.takeIf { it.isNotBlank() }?.let { { notAcik = true; tuslar = false } },
                                        modifier = Modifier.weight(1f))
                                }
                                Row(
                                    Modifier.padding(top = 14.dp, bottom = 22.dp).width(196.dp).height(58.dp)
                                        .clip(RoundedCornerShape(29.dp)).background(Renk.Kirmizi)
                                        .basinca(0.95f, bitir, stringResource(R.string.bitir)).padding(horizontal = 22.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                                ) {
                                    Ikon(Simge.TELEFON, Renk.KirmiziKoyu, 24.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = 135f })
                                    Text(stringResource(R.string.bitir), style = yazi(17.sp, 700, Renk.KirmiziKoyu, 0.2.sp))
                                }
                            }
                        })
                }
            }
        }

        // Görüşme sırasında gelen 2. çağrı: mevcut görüşmeyi gizlemeden üstte cam kart olarak açılır.
        AnimatedVisibility(
            visible = bekleyenGelen != null,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp, start = 14.dp, end = 14.dp),
            enter = fadeIn(tween(gecisMs / 2)) + slideInVertically(tween(gecisMs, easing = Yay)) { -it / 3 },
            exit = fadeOut(tween(gecisMs / 2)) + slideOutVertically(tween(gecisMs / 2)) { -it / 3 },
        ) {
            bekleyenGelen?.let { gelen ->
                BekleyenGelenKarti(
                    gelen = gelen,
                    bekletVeCevapla = bekletVeCevapla,
                    kapatVeCevapla = kapatVeCevapla,
                    reddet = bekleyenReddet,
                )
            }
        }

        if (konferansSayfasi && ek.katilimcilar.isNotEmpty()) {
            ModalBottomSheet(
                onDismissRequest = { konferansSayfasi = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Renk.Yuzey2,
                contentColor = Renk.Metin,
            ) {
                KonferansKatilimciSayfasi(
                    katilimcilar = ek.katilimcilar,
                    ayir = { id -> konferansSayfasi = false; konferansAyir?.invoke(id) },
                    kapat = { id -> konferansKapat?.invoke(id) },
                    bitir = { konferansSayfasi = false; bitir() },
                )
            }
        }
    }
    BirakmaKatmani(birakUzerinde, stringResource(R.string.birak_arama_ekle))
    }
}

@Composable
internal fun BekleyenGelenKarti(
    gelen: Arama,
    bekletVeCevapla: (() -> Unit)?,
    kapatVeCevapla: (() -> Unit)?,
    reddet: (() -> Unit)?,
) {
    val gelenAd = com.erkan.hat.Telefon.kisiAdi(gelen.numara) ?: gelen.numara.ifBlank { stringResource(R.string.bilinmeyen) }
    val sekil = RoundedCornerShape(24.dp)
    Column(
        Modifier.widthIn(max = 460.dp).fillMaxWidth()
            .shadow(20.dp, sekil, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(sekil).background(Renk.Yuzey2.copy(alpha = 0.96f))
            .border(1.dp, Renk.Nane.copy(alpha = 0.40f), sekil)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(gelenAd, 46.dp, numara = gelen.numara)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    YanipSonen()
                    Text(stringResource(R.string.ikinci_gelen_arama), style = yazi(11.sp, 700, Renk.Nane, 0.5.sp))
                }
                Text(gelenAd, style = yazi(17.sp, 800, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (numaraBicimi(gelen.numara) != gelenAd && gelen.numara.isNotBlank()) {
                    Text(numaraBicimi(gelen.numara), style = yazi(12.sp, 500, Renk.Soluk), maxLines = 1)
                }
            }
            if (reddet != null) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(Renk.Kirmizi.copy(alpha = 0.18f))
                    .basinca(0.92f, reddet, stringResource(R.string.reddet)),
                    contentAlignment = Alignment.Center) {
                    Ikon(Simge.TELEFON, Renk.Kirmizi, 20.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = 135f })
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (bekletVeCevapla != null) {
                Row(
                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Nane)
                        .basinca(0.96f, bekletVeCevapla).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    Ikon(Simge.TELEFON, Renk.NaneKoyu, 16.dp, dolu = true)
                    Text(stringResource(R.string.beklet_ve_cevapla), style = yazi(12.sp, 800, Renk.NaneKoyu),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (kapatVeCevapla != null) {
                Row(
                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Kart)
                        .border(1.dp, Renk.Cizgi, RoundedCornerShape(16.dp))
                        .basinca(0.96f, kapatVeCevapla).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    Text(stringResource(R.string.kapat_ve_cevapla), style = yazi(12.sp, 700, Renk.Metin),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun KonferansKatilimciSayfasi(
    katilimcilar: List<KonferansKatilimcisi>,
    ayir: (String) -> Unit,
    kapat: (String) -> Unit,
    bitir: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.konferans_baslik, katilimcilar.size), style = yazi(17.sp, 750, Renk.Metin))
        katilimcilar.forEach { k ->
            val kad = com.erkan.hat.Telefon.kisiAdi(k.numara) ?: k.numara.ifBlank { stringResource(R.string.bilinmeyen) }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Renk.Kart)
                    .border(1.dp, Renk.Cizgi, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Avatar(kad, 40.dp, numara = k.numara)
                Column(Modifier.weight(1f)) {
                    Text(kad, style = yazi(15.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (numaraBicimi(k.numara) != kad && k.numara.isNotBlank()) {
                        Text(numaraBicimi(k.numara), style = yazi(12.sp, 500, Renk.Soluk), maxLines = 1)
                    }
                }
                KatilimciEylemleri(k, kad, ayir, kapat)
            }
        }
        if (bitir != null) Row(
            Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp)).background(Renk.Kirmizi)
                .basinca(0.97f, bitir, stringResource(R.string.konferansi_bitir)),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) { Text(stringResource(R.string.konferansi_bitir), style = yazi(15.sp, 750, Renk.KirmiziKoyu)) }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun GorusmeRozeti(ad: String) {
    Text(ad, style = yazi(12.sp, 700, Renk.Metin2), textAlign = TextAlign.Center,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Renk.Yuzey2)
            .padding(horizontal = 10.dp, vertical = 5.dp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SesCikisiKontrolu(
    durum: SesCikisiDurumu, sekil: androidx.compose.ui.graphics.Shape, sec: ((String) -> Unit)?,
    modifier: Modifier = Modifier, boyut: androidx.compose.ui.unit.Dp = 48.dp,
) {
    var menuAcik by remember { mutableStateOf(false) }
    val etkin = durum.etkin
    val etkinAd = etkin?.let { sesCikisiAdi(it, aygitAdi = false) } ?: stringResource(R.string.ses_kisa)
    val menuEtkin = durum.secenekler.isNotEmpty() && sec != null
    val ctx = LocalContext.current
    val hata = stringResource(R.string.ses_cikisi_degismedi)
    LaunchedEffect(durum.hata) {
        if (durum.hata) Toast.makeText(ctx, hata, Toast.LENGTH_SHORT).show()
    }
    LaunchedEffect(menuEtkin) { if (!menuEtkin) menuAcik = false }

    val tekGecis = durum.secenekler.size == 2 &&
        durum.secenekler.any { it.tur == SesTuru.AHIZE } && durum.secenekler.any { it.tur == SesTuru.HOPARLOR }

    Box(modifier, contentAlignment = Alignment.Center) {
        Kontrol(
            sesCikisiSimgesi(etkin?.tur),
            etkinAd,
            etkin?.tur == SesTuru.HOPARLOR || etkin?.tur == SesTuru.BLUETOOTH,
            sekil,
            erisilebilirAd = if (etkin == null) etkinAd else stringResource(R.string.ses_cikisi_etkin, sesCikisiAdi(etkin)),
            tikla = if (menuEtkin) ({
                if (tekGecis) {
                    val hedef = durum.secenekler.firstOrNull { it.kimlik != etkin?.kimlik }
                    hedef?.let { sec?.invoke(it.kimlik) }
                } else menuAcik = true
            }) else null,
        )
        if (menuAcik && menuEtkin) {
            ModalBottomSheet(
                onDismissRequest = { menuAcik = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Renk.Yuzey2,
                contentColor = Renk.Metin,
            ) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.ses_cikisi_sec), style = yazi(17.sp, 750, Renk.Metin),
                        modifier = Modifier.padding(bottom = 4.dp))
                    for (cikis in durum.secenekler) {
                        val secili = cikis.kimlik == etkin?.kimlik
                        val bekliyor = cikis.kimlik == durum.bekleyen?.kimlik
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                                .background(if (secili) Renk.Nane.copy(alpha = 0.14f) else Renk.Kart)
                                .border(1.dp, if (secili) Renk.Nane.copy(alpha = 0.45f) else Renk.Cizgi, RoundedCornerShape(18.dp))
                                .semantics { selected = secili }
                                .basinca(0.97f, {
                                    sec?.invoke(cikis.kimlik)
                                    menuAcik = false
                                }).padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Ikon(sesCikisiSimgesi(cikis.tur), if (secili) Renk.Nane else Renk.Metin, 21.dp)
                            Column(Modifier.weight(1f)) {
                                Text(sesCikisiAdi(cikis), style = yazi(15.sp, 700, if (secili) Renk.Nane else Renk.Metin),
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (bekliyor) Text(stringResource(R.string.baglaniyor), style = yazi(12.sp, 500, Renk.Soluk))
                            }
                            if (secili) Ikon(Simge.TAMAM, Renk.Nane, 18.dp, kalinlik = 2.6f)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

private fun sesCikisiSimgesi(tur: SesTuru?): String = when (tur) {
    SesTuru.AHIZE -> Simge.TELEFON
    SesTuru.BLUETOOTH -> Simge.BLUETOOTH
    SesTuru.KABLOLU -> Simge.KULAKLIK
    else -> Simge.HOPARLOR
}

@Composable
internal fun sesCikisiAdi(cikis: SesCikisi, aygitAdi: Boolean = true): String =
    if (aygitAdi && cikis.ad != null) cikis.ad else stringResource(when (cikis.tur) {
        SesTuru.AHIZE -> R.string.ses_ahize
        SesTuru.HOPARLOR -> R.string.hoparlor
        SesTuru.KABLOLU -> R.string.ses_kablolu
        SesTuru.BLUETOOTH -> R.string.ses_bluetooth
        SesTuru.DIGER -> R.string.ses_cikisi
    })

@Composable
private fun Kontrol(
    simge: String, ad: String, acik: Boolean, sekil: androidx.compose.ui.graphics.Shape, tikla: (() -> Unit)?,
    erisilebilirAd: String = ad, kalinlik: Float = 2.2f, modifier: Modifier = Modifier,
    boyut: androidx.compose.ui.unit.Dp = 48.dp,
) {
    val zemin by animateColorAsState(if (acik) Renk.Metin else Renk.Yuzey2, label = "kz")
    val on by animateColorAsState(if (acik) Renk.Siyah10 else Renk.Metin, label = "ko")
    val buyuk = boyut > 48.dp
    Column(modifier.widthIn(min = 52.dp, max = if (buyuk) boyut + 52.dp else 66.dp).graphicsLayer { alpha = if (tikla == null) 0.35f else 1f },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (buyuk) 10.dp else 7.dp)) {
        Box(Modifier.size(boyut)
            .then(if (LocalGidenAfis.current && !acik) Modifier.afisCami(sekil) else Modifier.clip(sekil).background(zemin))
            .then(if (tikla != null) Modifier.basinca(0.92f, tikla, erisilebilirAd) else Modifier.semantics { contentDescription = erisilebilirAd }),
            contentAlignment = Alignment.Center) { Ikon(simge, on, if (buyuk) 28.dp else 22.dp, kalinlik = kalinlik) }
        Text(ad, style = yazi(if (buyuk) 14.sp else 11.sp, 600, Renk.Metin2), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Geniş görüşme ekranının sağ üstü: bu kişiyle son üç arama ve en son not. Hiçbiri yoksa sade bir ilk görüşme yazısı. */
@Composable
internal fun GorusmeBilgiPaneli(ad: String, numara: String, modifier: Modifier, notEkle: (() -> Unit)? = null) {
    val gecmis by com.erkan.hat.Telefon.gecmis.collectAsState()
    val son = remember(gecmis, numara) {
        if (numara.isBlank()) emptyList() else gecmis.asSequence().filter { com.erkan.hat.ayniNumara(it.numara, numara) }.take(3).toList()
    }
    val notSurum by com.erkan.hat.Notlar.surum.collectAsState()
    val not = remember(numara, notSurum) { com.erkan.hat.Notlar.oku(numara).firstOrNull() }
    val ilkAd = ad.trim().substringBefore(' ').ifBlank { ad }
    val tr = java.util.Locale.forLanguageTag("tr")
    if (son.isEmpty() && not == null) {
        Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.gorusme_ilk), style = yazi(14.sp, 500, Renk.Soluk), textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().yuksel(120))
            if (notEkle != null) NotEkleDugmesi(notEkle, Modifier.padding(top = 14.dp))
        }
        return
    }
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {

        if (son.isNotEmpty()) {
            Text(stringResource(R.string.gorusme_son_aramalar, ilkAd).uppercase(tr), style = BolumBasligi,
                modifier = Modifier.padding(top = 6.dp, start = 2.dp).yuksel(100))
            Column(Modifier.fillMaxWidth().yuksel(140, 18.dp).clip(RoundedCornerShape(22.dp)).background(Renk.Kart)
                .border(1.dp, Renk.Cizgi, RoundedCornerShape(22.dp))) {
                son.forEachIndexed { i, k ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TurSimgesi(k.tur, 17.dp)
                        Text(turAdi(k.tur), style = yazi(15.sp, 600, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f))
                        HatRozeti(k.hat)
                        Text(gorusmeTarihi(k.zaman), style = yazi(13.sp, 500, Renk.Soluk), maxLines = 1)
                        Text(if (k.sure > 0) sure(k.sure.toLong()) else "—", style = yazi(14.sp, 700, Renk.Metin)
                            .copy(fontFeatureSettings = "tnum"), textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 48.dp))
                    }
                }
            }
        }
        if (notEkle != null && not == null) NotEkleDugmesi(notEkle, Modifier.padding(top = 10.dp))
        if (not != null) {
            Row(Modifier.padding(top = 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.not_baslik).uppercase(tr), style = BolumBasligi,
                    modifier = Modifier.weight(1f).padding(start = 2.dp).yuksel(180))
                if (notEkle != null) NotEkleDugmesi(notEkle)
            }
            Text(not.metin, style = yazi(15.sp, 500, Renk.Metin), maxLines = 4, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().yuksel(220, 18.dp).clip(RoundedCornerShape(20.dp)).background(Renk.Kart)
                    .border(1.dp, Renk.Cizgi, RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 14.dp))
        }
    }
}

@Composable
private fun gorusmeTarihi(zaman: Long): String {
    val z = java.time.Instant.ofEpochMilli(zaman).atZone(java.time.ZoneId.systemDefault())
    val bugun = java.time.LocalDate.now()
    return when (z.toLocalDate()) {
        bugun -> stringResource(R.string.bugun) + " " + saat(zaman)
        bugun.minusDays(1) -> stringResource(R.string.dun) + " " + saat(zaman)
        else -> z.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", androidx.compose.ui.platform.LocalConfiguration.current.locales[0]))
    }
}

@Composable
internal fun NotEkleDugmesi(tikla: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(Renk.Nane.copy(alpha = 0.16f))
        .basinca(0.95f, tikla, stringResource(R.string.not_ekle)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Ikon(Simge.KALEM, Renk.Nane, 15.dp, kalinlik = 2.4f)
        Text(stringResource(R.string.not_ekle), style = yazi(13.sp, 800, Renk.Nane))
    }
}

/** Görüşme sürerken not yazma alanı: açılınca klavye gelir; Kaydet notu kişinin notlarına ekler. */
@Composable
private fun GorusmeNotu(numara: String, kapat: () -> Unit, modifier: Modifier) {
    val ctx = LocalContext.current
    var metin by rememberSaveable { mutableStateOf("") }
    val odak = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { odak.requestFocus() } }
    val sekil = RoundedCornerShape(24.dp)
    Column(modifier.widthIn(max = 520.dp).fillMaxWidth().clip(sekil).background(Renk.KartOpak).border(1.dp, Renk.Cizgi, sekil)
        .padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.gorusme_notu), style = yazi(13.sp, 800, Renk.Soluk, 1.sp))
        androidx.compose.foundation.text.BasicTextField(metin, { metin = it },
            textStyle = yazi(16.sp, 500, Renk.Metin), cursorBrush = androidx.compose.ui.graphics.SolidColor(Renk.Nane),
            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey2)
                .padding(14.dp).focusRequester(odak),
            decorationBox = { alan ->
                if (metin.isEmpty()) Text(stringResource(R.string.not_ipucu), style = yazi(16.sp, 500, Renk.Soluk))
                alan()
            })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            Text(stringResource(R.string.vazgec), style = yazi(14.sp, 700, Renk.Metin),
                modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Renk.Yuzey2)
                    .basinca(0.95f, kapat).padding(horizontal = 18.dp, vertical = 10.dp))
            Text(stringResource(R.string.kaydet), style = yazi(14.sp, 800, if (metin.isBlank()) Renk.Soluk else Renk.NaneKoyu),
                modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(if (metin.isBlank()) Renk.Yuzey2 else Renk.Nane)
                    .basinca(0.95f, {
                        if (metin.isNotBlank()) {
                            com.erkan.hat.Notlar.ekle(numara, metin)
                            Toast.makeText(ctx, R.string.not_kaydedildi, Toast.LENGTH_SHORT).show()
                            metin = ""
                            kapat()
                        }
                    }).padding(horizontal = 18.dp, vertical = 10.dp))
        }
    }
}

/** Süre metni: [baglanma] zamanından bu yana, saniyede bir güncellenir. */
@Composable
internal fun gecenSure(baglanma: Long): Long {
    var gecen by remember(baglanma) { mutableLongStateOf(0L) }
    LaunchedEffect(baglanma) {
        if (baglanma <= 0) return@LaunchedEffect
        while (true) { gecen = ((System.currentTimeMillis() - baglanma) / 1000).coerceAtLeast(0); delay(1000) }
    }
    return gecen
}

/** İki arama: konuşulan (yeşil) ve bekleyen (sarı) satır; bekleyene dokununca ona geçilir. */
@Composable
private fun IkiAramaBolumu(
    ad: String, numara: String, gecen: Long, beklemede: Boolean, ek: com.erkan.hat.Ek,
    bitir: () -> Unit, digerKapat: (() -> Unit)?, degistir: (() -> Unit)?, birlestir: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val diger = ek.diger ?: return
    val digerAd = com.erkan.hat.Telefon.kisiAdi(diger) ?: numaraBicimi(diger).ifBlank { stringResource(R.string.bilinmeyen) }
    val digerGecen = gecenSure(ek.digerBaglanma)
    val sekil = RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().clip(sekil).background(Renk.Yuzey2).border(1.dp, Renk.Cizgi, sekil)) {
        AramaSatiri(ad, numara, if (beklemede) stringResource(R.string.beklemede) + " · " + sure(gecen)
            else stringResource(R.string.konusuluyor) + " · " + sure(gecen), !beklemede, bitir,
            tikla = if (beklemede) degistir else null)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi))
        AramaSatiri(digerAd, diger, (if (ek.digerBeklemede) stringResource(R.string.beklemede) else stringResource(R.string.konusuluyor)) +
            (if (ek.digerBaglanma > 0) " · " + sure(digerGecen) else ""), !ek.digerBeklemede, digerKapat,
            tikla = if (ek.digerBeklemede) degistir else null)
        if (degistir != null || birlestir != null) Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (degistir != null) BolumDugmesi(Simge.DEGISTIR, stringResource(R.string.degistir), Renk.Nane, degistir, Modifier.weight(1f))
            if (birlestir != null) BolumDugmesi(Simge.BIRLESTIR, stringResource(R.string.birlestir), Renk.Mavi, birlestir, Modifier.weight(1f))
        }
    }
}

@Composable
private fun AramaSatiri(ad: String, numara: String, durum: String, konusulan: Boolean, kapat: (() -> Unit)?, tikla: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().then(if (konusulan) Modifier.background(Renk.Nane.copy(alpha = 0.07f)) else Modifier)
            .then(if (tikla != null) Modifier.basinca(0.98f, tikla, stringResource(R.string.degistir)) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(ad, 38.dp, numara = numara, modifier = Modifier.graphicsLayer { alpha = if (konusulan) 1f else 0.75f })
        Column(Modifier.weight(1f)) {
            Text(ad, style = yazi(15.sp, if (konusulan) 800 else 650, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(durum, style = yazi(12.sp, 700, if (konusulan) Renk.Nane else Renk.Sari).copy(fontFeatureSettings = "tnum"), maxLines = 1)
        }
        if (kapat != null) Box(Modifier.size(34.dp).clip(CircleShape).background(Renk.Kirmizi.copy(alpha = 0.16f))
            .basinca(0.92f, kapat, stringResource(R.string.kapat)), contentAlignment = Alignment.Center) {
            Ikon(Simge.TELEFON, Renk.Kirmizi, 16.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = 135f })
        }
    }
}

@Composable
private fun BolumDugmesi(simge: String, metin: String, renk: Color, tikla: () -> Unit, modifier: Modifier) {
    Row(modifier.height(46.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Kart).basinca(0.96f, tikla, metin),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
        Ikon(simge, renk, 18.dp, kalinlik = 2.4f)
        Text(metin, style = yazi(13.5.sp, 800, Renk.Metin), maxLines = 1)
    }
}

/** Konferans: kişiler ekranda listelenir; Ayır o kişiyle ayrı konuşur, kırmızı yalnız onu çıkarır. */
@Composable
private fun KonferansBolumu(katilimcilar: List<KonferansKatilimcisi>, ayir: (String) -> Unit, kapat: (String) -> Unit,
    modifier: Modifier = Modifier) {
    val sekil = RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().heightIn(max = 240.dp).clip(sekil).background(Renk.Yuzey2).border(1.dp, Renk.Cizgi, sekil)
        .verticalScroll(rememberScrollState())) {
        katilimcilar.forEachIndexed { i, k ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi))
            val kad = com.erkan.hat.Telefon.kisiAdi(k.numara) ?: numaraBicimi(k.numara).ifBlank { stringResource(R.string.bilinmeyen) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Avatar(kad, 34.dp, numara = k.numara)
                Text(kad, style = yazi(14.5.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                KatilimciEylemleri(k, kad, ayir, kapat)
            }
        }
    }
}

/** Konferans: katılımcıların avatarları üst üste (en çok 3, fazlası +N). */
@Composable
private fun YiginAvatar(katilimcilar: List<KonferansKatilimcisi>, boyut: Dp, modifier: Modifier = Modifier) {
    val gosterilen = katilimcilar.take(3)
    val fazla = katilimcilar.size - gosterilen.size
    val adim = boyut * 0.62f
    val adet = gosterilen.size + if (fazla > 0) 1 else 0
    val bilinmeyen = stringResource(R.string.bilinmeyen)
    Box(modifier.size(width = boyut + adim * (adet - 1), height = boyut)) {
        gosterilen.forEachIndexed { i, k ->
            val kad = com.erkan.hat.Telefon.kisiAdi(k.numara) ?: numaraBicimi(k.numara).ifBlank { bilinmeyen }
            Box(Modifier.offset(x = adim * i).size(boyut).clip(CircleShape).background(Renk.Sayfa).padding(3.dp)) {
                Avatar(kad, boyut - 6.dp, numara = k.numara)
            }
        }
        if (fazla > 0) Box(Modifier.offset(x = adim * gosterilen.size).size(boyut).clip(CircleShape).background(Renk.Sayfa).padding(3.dp)
            .clip(CircleShape).background(Renk.Yuzey2), contentAlignment = Alignment.Center) {
            Text("+$fazla", style = yazi((boyut.value * 0.3f).sp, 800, Renk.Metin))
        }
    }
}

/** Katılımcı eylemleri: hedefi adıyla duyurulur (TalkBack); operatör izin vermiyorsa o eylem görünmez. */
@Composable
private fun KatilimciEylemleri(k: KonferansKatilimcisi, kad: String, ayir: (String) -> Unit, kapat: (String) -> Unit) {
    if (k.ayrilabilir) Text(stringResource(R.string.ayri_konus), style = yazi(12.sp, 800, Renk.Nane), maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Renk.Nane.copy(alpha = 0.14f))
            .basinca(0.95f, { ayir(k.kimlik) }, stringResource(R.string.ayri_konus_hedef, kad)).padding(horizontal = 10.dp, vertical = 7.dp))
    if (k.cikarilabilir) Text(stringResource(R.string.cikar), style = yazi(12.sp, 800, Renk.Kirmizi), maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Renk.Kirmizi.copy(alpha = 0.14f))
            .basinca(0.95f, { kapat(k.kimlik) }, stringResource(R.string.konferanstan_cikar, kad)).padding(horizontal = 10.dp, vertical = 7.dp))
}
