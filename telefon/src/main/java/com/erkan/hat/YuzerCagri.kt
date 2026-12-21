package com.erkan.hat

import android.app.KeyguardManager
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.erkan.hat.ui.Avatar
import com.erkan.hat.ui.Gorunum
import com.erkan.hat.ui.Ikon
import com.erkan.hat.ui.Renk
import com.erkan.hat.ui.SabitNokta
import com.erkan.hat.ui.Simge
import com.erkan.hat.ui.YanipSonen
import com.erkan.hat.ui.basinca
import com.erkan.hat.ui.numaraBicimi
import com.erkan.hat.ui.sure
import com.erkan.hat.ui.yazi
import com.erkan.hat.ui.isiltiliYol
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.animation.core.animateFloat
import com.erkan.hat.ui.GelenArka
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Sistem geneli yüzer çağrı katmanı (SYSTEM_ALERT_WINDOW izni varsa etkinleşir):
 * 1) Açık ekranda tam ekran açılmayan gelen aramalar için One UI tarzı mini açılır kart.
 * 2) Görüşme sürerken başka bir uygulamaya geçildiğinde kenara yapışan sürüklenebilir canlı süre hapı.
 */
internal class YuzerCagri(
    private val ctx: Context,
    /** Gelen arama kartı açılıp ekranda görünmezse çağrılır: hizmet sistemin üstten düşen bildirimine döner. */
    private val gelenGorunmedi: (String?) -> Unit = {},
) {
    private enum class Mod { YOK, GELEN, GORUSME }

    companion object {
        /** Yüzer gelen arama kartının giriş animasyonu bitti mi (pencere açıldı ama hiç çizilmediyse false kalır). */
        @Volatile var gelenKartiCizildi = false
    }

    private val wm = ctx.getSystemService(WindowManager::class.java)
    private var pencere: ComposeView? = null
    private var sahip: PencereSahibi? = null
    private var duzen: WindowManager.LayoutParams? = null
    private var etkinMod = Mod.YOK
    private var gizlenenGelenKimlik: String? = null
    private var gizlenenGorusmeKimlik: String? = null

    fun guncelle() {
        if (!Settings.canDrawOverlays(ctx)) {
            if (pencere != null || Telefon.arama.value.hal == AramaHali.CALIYOR) HataKaydi.olay("üstte göster izni yok")
            kapat()
            return
        }
        val calan = Telefon.arama.value.takeIf { it.hal == AramaHali.CALIYOR }
        val gorusme = Telefon.gorusme.value?.takeIf { it.hal == AramaHali.GORUSMEDE || it.hal == AramaHali.ARANIYOR }
        val ekranAcik = ctx.getSystemService(PowerManager::class.java).isInteractive &&
            !ctx.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val cagriEkraniAcik = Telefon.ekranGorunur.value
        val anaEkranAcik = Telefon.anaEkranGorunur.value

        if (calan == null) gizlenenGelenKimlik = null
        if (gorusme == null) gizlenenGorusmeKimlik = null

        val hedef = when {
            // Gelen arama kartı yalnız tek karar noktası "yüzer kart" dediyse (GelenGosterim.kt).
            calan != null && ekranAcik && !cagriEkraniAcik && calan.kimlik != gizlenenGelenKimlik &&
                Telefon.gelenKarari == (calan.kimlik to GelenYolu.YUZER_KART) -> Mod.GELEN
            gorusme != null && ekranAcik && !cagriEkraniAcik && !anaEkranAcik && gorusme.kimlik != gizlenenGorusmeKimlik -> Mod.GORUSME
            else -> Mod.YOK
        }
        if (hedef == Mod.YOK) {
            kapat()
            return
        }
        if (hedef != etkinMod || pencere == null) {
            kapat()
            ac(hedef)
        }
    }

    private fun ac(mod: Mod) {
        val yeniSahip = PencereSahibi().apply { baslat() }
        val tip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        }
        // Pencere içeriği kadar: geniş ekranda (Fold iç ekran) kart en fazla 420dp olur ve kenarlardaki boş alan
        // alttaki uygulamanın dokunuşlarını yutmaz. Kart küçük hapa inince pencere de onunla daralır.
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            tip,
            // Donanım hızlandırma: hizmetten eklenen pencerede varsayılan kapalı; kapalıyken kart ilk açılışta yarı
            // saydam kalıp ancak dokununca yeniden çiziliyor, gölge de pencere sınırında kare iz bırakıyordu.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = if (mod == Mod.GELEN) Gravity.TOP or Gravity.CENTER_HORIZONTAL else Gravity.TOP or Gravity.START
            x = if (mod == Mod.GELEN) 0 else 24
            if (mod == Mod.GORUSME) hapKonumu()?.let { (g, kx, ky) -> gravity = g; x = kx; y = ky }
            // Gölge payı (16 dp) içeride: kart durum çubuğunun 10 dp kadar altından, biraz nefes payıyla açılır.
            y = if (mod == Mod.GELEN) durumCubuguYuksekligi() else 220
        }
        val view = ComposeView(ctx).apply {
            setViewTreeLifecycleOwner(yeniSahip)
            setViewTreeSavedStateRegistryOwner(yeniSahip)
            setContent {
                when (mod) {
                    Mod.GELEN -> YuzerGelenKarti(
                        tamEkranAc = { kimlik ->
                            // Kart hemen kaldırılmaz: tam ekran gerçekten açılana kadar gizli bekler; açılmazsa geri gelir
                            // (arama kartsız ve ekransız kalmasın).
                            val v = this
                            val acildi = runCatching { ctx.startActivity(GelenActivity.niyet(ctx, kimlik)) }.isSuccess
                            if (!acildi) return@YuzerGelenKarti
                            v.visibility = android.view.View.INVISIBLE
                            v.postDelayed({
                                if (pencere !== v) return@postDelayed
                                if (Telefon.ekranGorunur.value || Telefon.arama.value.kimlik != kimlik) kapat()
                                else {
                                    HataKaydi.olay("karttan tam ekran açılmadı; kart geri getirildi")
                                    v.visibility = android.view.View.VISIBLE
                                }
                            }, 1500)
                        },
                    )
                    Mod.GORUSME -> YuzerGorusmeHapi(
                        // Hap hangi kenardaysa o kenara sabitlenir (sağda Gravity.END): büyüyüp küçülürken
                        // genişlik değişse de yapıştığı kenar yerinde kalır, ekran dışına taşıp geri itilmez.
                        surukle = { dx, dy ->
                            val p = duzen ?: return@YuzerGorusmeHapi
                            yapisma?.cancel()
                            val sagda = p.gravity and Gravity.END == Gravity.END
                            p.x += if (sagda) -dx.roundToInt() else dx.roundToInt()
                            p.y = (p.y + dy.roundToInt()).coerceAtLeast(48)
                            runCatching { wm.updateViewLayout(this, p) }
                        },
                        kenaraYapis = {
                            val p = duzen ?: return@YuzerGorusmeHapi
                            // Android 10'da currentWindowMetrics yok (çöküyordu); orada ekran genişliği.
                            val ekranEn = if (Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics.bounds.width()
                                else ctx.resources.displayMetrics.widthPixels
                            val sagda = p.gravity and Gravity.END == Gravity.END
                            val sol = if (sagda) ekranEn - p.x - width else p.x
                            val bosluk = ((20 - HAP_PAYI) * ctx.resources.displayMetrics.density).roundToInt()
                            val yeniSag = sol + width / 2 >= ekranEn / 2
                            p.gravity = Gravity.TOP or (if (yeniSag) Gravity.END else Gravity.START)
                            val ilkX = if (yeniSag) ekranEn - sol - width else sol
                            val ilkY = p.y
                            p.x = bosluk
                            // Güvenli alana sığdır ve bu ekran (kapak / iç) için hatırla.
                            val ekranBoy = if (Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics.bounds.height()
                                else ctx.resources.displayMetrics.heightPixels
                            p.y = p.y.coerceIn(durumCubuguYuksekligi(), (ekranBoy - height - 48 * ctx.resources.displayMetrics.density).roundToInt()
                                .coerceAtLeast(durumCubuguYuksekligi()))
                            hapKonumunuYaz(p.gravity, p.x, p.y)
                            kenaraKaydir(this, p, ilkX, ilkY)
                        },
                        gizle = { kimlik ->
                            gizlenenGorusmeKimlik = kimlik
                            kapat()
                        },
                        tamEkranAc = { kimlik ->
                            runCatching { ctx.startActivity(GelenActivity.niyet(ctx, kimlik, gorusme = true)) }
                            kapat()
                        },
                    )
                    Mod.YOK -> Unit
                }
            }
        }
        runCatching {
            wm.addView(view, params)
            pencere = view
            sahip = yeniSahip
            duzen = params
            etkinMod = mod
            HataKaydi.olay("yüzer pencere eklendi: $mod")
            // Tek pencere: kart açıldıktan sonra sistemin üstten düşen bildirimi hiç gösterilmez (iki ayrı yüzer pencere
            // çıkıyordu). Yalnız durum hata kaydına yazılır; sisteme dönüş sadece pencere hiç eklenemezse (aşağıda).
            if (mod == Mod.GELEN) {
                val kimlik = Telefon.arama.value.kimlik
                view.postDelayed({
                    if (pencere !== view) return@postDelayed
                    HataKaydi.olay("yüzer gelen kartı ${view.width}x${view.height} gösterilen=${view.isShown} " +
                        "bağlı=${view.isAttachedToWindow} girişBitti=$gelenKartiCizildi")
                    // Pencere eklendi ama ekranda değil: hâlâ çalıyorsa bir kez Android bildirimine dönülür.
                    val calan = Telefon.arama.value
                    if ((!view.isAttachedToWindow || view.width == 0 || view.height == 0) &&
                        calan.hal == AramaHali.CALIYOR && calan.kimlik == kimlik) {
                        kapat()
                        gelenGorunmedi(kimlik)
                    }
                }, 2000)
            }
        }.onFailure {
            yeniSahip.bitir()
            HataKaydi.olay("yüzer pencere açılamadı: ${it.javaClass.simpleName}: ${it.message}")
            if (mod == Mod.GELEN) gelenGorunmedi(Telefon.arama.value.kimlik)
        }
    }

    private var yapisma: android.animation.ValueAnimator? = null

    /** Hap bırakılınca kenara zıplamaz, kayarak yerleşir; [p]'deki konum hedeftir. */
    private fun kenaraKaydir(v: ComposeView, p: WindowManager.LayoutParams, ilkX: Int, ilkY: Int) {
        yapisma?.cancel()
        val hedefX = p.x
        val hedefY = p.y
        if (!com.erkan.hat.ui.cagriHareketli() || (ilkX == hedefX && ilkY == hedefY)) {
            runCatching { wm.updateViewLayout(v, p) }
            return
        }
        yapisma = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260
            interpolator = android.view.animation.DecelerateInterpolator(1.8f)
            addUpdateListener {
                if (pencere !== v) { cancel(); return@addUpdateListener }
                val o = it.animatedValue as Float
                p.x = (ilkX + (hedefX - ilkX) * o).roundToInt()
                p.y = (ilkY + (hedefY - ilkY) * o).roundToInt()
                runCatching { wm.updateViewLayout(v, p) }
            }
            start()
        }
    }

    /** Kapak ve iç ekran ayrı: o anki ekran genişliğine göre anahtar. */
    private fun hapAnahtari(): String {
        val enDp = ctx.resources.configuration.screenWidthDp
        return if (enDp >= 600) "hap_ic" else "hap_kapak"
    }

    private fun hapKonumu(): Triple<Int, Int, Int>? {
        val sp = ctx.getSharedPreferences("yuzer", Context.MODE_PRIVATE)
        val k = hapAnahtari()
        if (!sp.contains("${k}_y")) return null
        val ekranBoy = ctx.resources.displayMetrics.heightPixels
        val y = sp.getInt("${k}_y", 220).coerceIn(durumCubuguYuksekligi(), (ekranBoy * 0.85f).roundToInt())
        return Triple(sp.getInt("${k}_g", Gravity.TOP or Gravity.START), sp.getInt("${k}_x", 24), y)
    }

    private fun hapKonumunuYaz(g: Int, x: Int, y: Int) {
        val k = hapAnahtari()
        ctx.getSharedPreferences("yuzer", Context.MODE_PRIVATE).edit()
            .putInt("${k}_g", g).putInt("${k}_x", x).putInt("${k}_y", y).apply()
    }

    @android.annotation.SuppressLint("InternalInsetResource", "DiscouragedApi")
    private fun durumCubuguYuksekligi(): Int {
        val r = ctx.resources
        val kimlik = r.getIdentifier("status_bar_height", "dimen", "android")
        val cubuk = if (kimlik > 0) r.getDimensionPixelSize(kimlik) else (24 * r.displayMetrics.density).roundToInt()
        return cubuk + (2 * r.displayMetrics.density).roundToInt()
    }

    fun kapat() {
        yapisma?.cancel()
        yapisma = null
        pencere?.let { runCatching { wm.removeViewImmediate(it) } }
        sahip?.bitir()
        pencere = null
        sahip = null
        duzen = null
        etkinMod = Mod.YOK
    }

    private class PencereSahibi : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

        fun baslat() {
            saved.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun bitir() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
    }
}

/** Açılır kartın açık / koyu sistem temasına göre renkleri; her ikisinde de metin kontrastı yüksek tutulur. */
private data class KartRenkleri(
    val zemin: Color, val kenar: Color, val metin: Color, val ikinci: Color, val hafif: Color,
    val simZemin: Color, val simMetin: Color, val koyu: Boolean,
)

private fun kartRenkleri(koyu: Boolean) = if (koyu) KartRenkleri(
    zemin = Color(0xF51D1F25), kenar = Color.White.copy(alpha = 0.11f), metin = Color(0xFFF4F6F8),
    ikinci = Color(0xFFC3CAD2), hafif = Color.White.copy(alpha = 0.08f),
    simZemin = Color(0x3860A5FA), simMetin = Color(0xFFA8CCFF), koyu = true,
) else KartRenkleri(
    zemin = Color(0xF8FCFCFD), kenar = Color.Black.copy(alpha = 0.07f), metin = Color(0xFF111317),
    ikinci = Color(0xFF4C535C), hafif = Color.Black.copy(alpha = 0.05f),
    simZemin = Color(0x293B82F6), simMetin = Color(0xFF1D4ED8), koyu = false,
)

private val RetKirmizi = Color(0xFFE5383B)
private val CevapYesil = Color(0xFF16A34A)

/**
 * One UI tarzı açılır gelen arama kartı. Üstte yüzer; dokununca tam ekran açılır, yukarı çekince küçük hapa iner
 * (zil çalmaya devam eder), hapa dokununca ya da aşağı çekince geri açılır. "Mesaj" hazır yanıtları kartın içinde
 * açar. Seçili gelen arama temasının animasyonu avatarın çevresinde küçültülmüş olarak oynar.
 */
@Composable
internal fun YuzerGelenKarti(tamEkranAc: (String) -> Unit) {
    val arama by Telefon.arama.collectAsStateWithLifecycle()
    val kimlik = arama.kimlik ?: return
    if (arama.hal != AramaHali.CALIYOR) return
    val ctx = LocalContext.current
    val kiraKartlari by KiraTakip.kartlar.collectAsStateWithLifecycle()
    val kira = kiraKartlari[kimlik]
    val folioKartlari by FolioBaglantisi.kartlar.collectAsStateWithLifecycle()
    val folio = folioKartlari[kimlik]
    val ad = Telefon.kisiAdi(arama.numara) ?: kira?.ad?.takeIf { it.isNotBlank() } ?: folio?.ad?.takeIf { it.isNotBlank() }
        ?: arama.numara.ifBlank { stringResource(R.string.bilinmeyen) }
    val p = kartRenkleri(androidx.compose.foundation.isSystemInDarkTheme())
    val tema = remember(arama.numara) { Afisler.gelenAfisi(arama.numara)?.tema } ?: Gorunum.gelenArka
    val renk = if (tema == GelenArka.IZ) com.erkan.hat.ui.HatIzi.renk(arama.numara) else com.erkan.hat.ui.isikRengi(Renk.kisi(ad))
    val hareketli = Gorunum.gelenHareket
    var kucuk by remember(kimlik) { mutableStateOf(false) }
    var yanitlar by remember(kimlik) { mutableStateOf(false) }
    var sessiz by remember(kimlik) { mutableStateOf(false) }
    val kapsam = androidx.compose.runtime.rememberCoroutineScope()

    // Giriş: yukarıdan yaylanarak iner.
    val giris = remember(kimlik) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(kimlik) {
        // Hızlı giriş: ilk karede görünür, 220 ms'de yerine oturur (yaylı giriş kartı geç açılmış gibi gösteriyordu).
        giris.animateTo(1f, tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        // Giriş bitti: kart gerçekten çizildi (pencere denetimi bunu bekler).
        YuzerCagri.gelenKartiCizildi = true
    }
    val surukleme = remember { androidx.compose.animation.core.Animatable(0f) }
    // Yalnız çizimde okunur: kart her karede yeniden kurulmaz.
    val zaman = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(hareketli) {
        if (!hareketli) return@LaunchedEffect
        val bas = androidx.compose.runtime.withFrameMillis { it }
        while (true) androidx.compose.runtime.withFrameMillis { zaman.floatValue = (it - bas) / 1000f }
    }
    // Görüşme sürerken gelen ikinci arama: kimle konuşulduğu ve Beklet / Kapat ve cevapla seçenekleri.
    val surenGorusme by Telefon.gorusme.collectAsStateWithLifecycle()
    val suren = surenGorusme?.takeIf { it.kimlik != kimlik && (it.hal == AramaHali.GORUSMEDE || it.hal == AramaHali.ARANIYOR) }
    val surenAd = suren?.let { Telefon.kisiAdi(it.numara) ?: numaraBicimi(it.numara).ifBlank { stringResource(R.string.bilinmeyen) } }
    val reddet = { Telefon.cagriEylemi(kimlik, CagriEylemi.REDDET); Unit }
    val cevapla = { Telefon.cagriEylemi(kimlik, CagriEylemi.CEVAPLA); Unit }

    Box(
        Modifier.padding(horizontal = 30.dp, vertical = 16.dp).graphicsLayer {
            // Giriş pencerenin dışına taşmaz: kart yukarı kaydırılarak değil, üst kenarından hafifçe büyüyerek açılır.
            // Eskiden -36 dp yukarıdan iniyordu; pencere içeriği kadar olduğundan üst kısım kesiliyordu ve giriş
            // animasyonu ilk karede takılırsa (yüzer pencerede kare saati bazen ancak dokununca işliyor) kart
            // sürüklenene kadar üstü kesik kalıyordu.
            val o = 0.94f + 0.06f * giris.value
            scaleX = o; scaleY = o
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
            translationY = surukleme.value
            alpha = 1f
        }.pointerInput(kimlik) {
            val esik = 48.dp.toPx()
            detectVerticalDragGestures(
                onVerticalDrag = { degisim, d ->
                    degisim.consume()
                    val yeni = surukleme.value + if (d < 0 || surukleme.value < 0) d else d * 0.25f
                    kapsam.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { surukleme.snapTo(yeni) }
                },
                onDragEnd = {
                    val dy = surukleme.value
                    if (!kucuk && dy < -esik) { kucuk = true; yanitlar = false }
                    else if (kucuk && dy > esik / 2) kucuk = false
                    kapsam.launch { surukleme.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f)) }
                },
                onDragCancel = { kapsam.launch { surukleme.animateTo(0f) } },
            )
        },
    ) {
        AnimatedContent(kucuk, transitionSpec = {
            (fadeIn(tween(220)) + androidx.compose.animation.scaleIn(tween(320), initialScale = 0.85f)) togetherWith
                (fadeOut(tween(160)) + androidx.compose.animation.scaleOut(tween(200), targetScale = 0.9f)) using
                androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() }
        }, contentAlignment = Alignment.TopCenter, label = "acilir") { hap ->
            if (hap) GelenHap(ad, arama.numara, p, ac = { kucuk = false }, reddet = reddet, cevapla = cevapla,
                cevaplaAdi = stringResource(if (suren != null) R.string.beklet_ve_cevapla else R.string.cevapla))
            else {
                val sekil = RoundedCornerShape(30.dp)
                Column(
                    Modifier.widthIn(max = 380.dp).fillMaxWidth()
                        .shadow(12.dp, sekil, ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(sekil).background(com.erkan.hat.ui.yuzerKartZemini(p.zemin)).border(1.dp, p.kenar, sekil)
                        .drawBehind {
                            // Kartın içinde kişinin (ya da temanın) renginden hafif bir ışık; Yörünge ve Işık'ta kayar.
                            val tc = renk
                            val kayan = tema == GelenArka.YORUNGE || tema == GelenArka.ISIK
                            val evre = if (kayan) (zaman.floatValue / 6f) * 2f * PI.toFloat() else 0f
                            val merkez = if (kayan) Offset(size.width * (0.5f + 0.35f * sin(evre)), size.height * 0.4f)
                                else Offset(42.dp.toPx(), 46.dp.toPx())
                            val r = size.width * (if (kayan) 0.6f else 0.55f)
                            drawCircle(com.erkan.hat.ui.yumusakIsik(tc.copy(alpha = if (p.koyu) 0.26f else 0.14f), merkez, r), r, merkez)
                        }
                        .clickable { tamEkranAc(kimlik) }
                        .padding(start = 15.dp, end = 10.dp, top = 15.dp, bottom = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                            TemaHalkasi(tema, renk, arama.numara, { zaman.floatValue }, Modifier.requiredSize(86.dp))
                            Avatar(ad, 48.dp, numara = arama.numara)
                        }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                com.erkan.hat.ui.HatRozeti(arama.hatKimligi)
                                if (arama.hat.isNotBlank()) Text(arama.hat, style = yazi(10.5.sp, 700, p.simMetin, 0.2.sp),
                                    maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(p.simZemin)
                                        .padding(horizontal = 6.dp, vertical = 1.dp))
                                if (suren != null) Text(stringResource(R.string.gorusmede_gelen), style = yazi(11.5.sp, 800, Renk.Nane),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                else Text(stringResource(R.string.gelen_baslik), style = yazi(12.sp, 600, p.ikinci), maxLines = 1)
                            }
                            Text(ad, style = yazi(18.sp, 700, p.metin, (-0.1).sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 3.dp))
                            val alt = listOf(stringResource(R.string.mobil), numaraBicimi(arama.numara).takeIf { it != ad }.orEmpty())
                                .filter(String::isNotBlank).joinToString(" · ")
                            if (arama.numara.isNotBlank()) Text(alt, style = yazi(12.5.sp, 500, p.ikinci), maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            // Kira Takip kiracısı: tek satır, mülk ve geciken (kart yalnız kilit açıkken çıkar).
                            if (kira != null) Text(listOf(stringResource(R.string.kira_kiraci), kira.mulk,
                                kira.geciken.takeIf { it.isNotBlank() }?.let { stringResource(R.string.kira_geciken).lowercase() + " " + it }.orEmpty())
                                .filter(String::isNotBlank).joinToString(" · "), style = yazi(11.5.sp, 750, Renk.Nane), maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                            // Folio müvekkili: tek satır, dosya sayısı (ayrıntı yalnız tam ekranda).
                            if (folio != null) Text("⚖ " + listOf(stringResource(R.string.folio_muvekkil),
                                stringResource(R.string.folio_dosya_sayisi, folio.dosya)).joinToString(" · "),
                                style = yazi(11.5.sp, 750, com.erkan.hat.ui.FolioRenk), maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                            // Açık görev ya da son not (kart zaten yalnız kilit açıkken çıkar).
                            else com.erkan.hat.ui.gelenHatirlatma(arama.numara)?.let { satir ->
                                Text(satir, style = yazi(11.5.sp, 650, Renk.Nane), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 3.dp))
                            }
                        }
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).basinca(0.9f, { tamEkranAc(kimlik) },
                                stringResource(R.string.tam_ekran_ac)),
                            contentAlignment = Alignment.Center,
                        ) { Ikon(Simge.BUYUT, p.ikinci, 19.dp, kalinlik = 2.2f) }
                    }
                    if (suren != null && surenAd != null) {
                        Row(Modifier.padding(top = 12.dp, end = 5.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.hafif)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Ikon(Simge.TELEFON, Renk.Nane, 14.dp, dolu = true)
                            Text(stringResource(R.string.su_an_konusulan, surenAd), style = yazi(12.5.sp, 650, p.metin),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(Modifier.padding(top = 12.dp, end = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KartDugmesi(Modifier.weight(0.75f), stringResource(R.string.reddet), RetKirmizi, 135f, reddet)
                            KartDugmesi(Modifier.weight(1.5f), stringResource(R.string.beklet_ve_cevapla), CevapYesil, 0f, cevapla)
                        }
                        Text(stringResource(R.string.kapat_ve_cevapla_kisi, surenAd), style = yazi(13.5.sp, 700, p.metin),
                            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(top = 8.dp, end = 5.dp).fillMaxWidth().clip(RoundedCornerShape(21.dp))
                                .border(1.dp, p.kenar, RoundedCornerShape(21.dp))
                                .basinca(0.97f, { Telefon.kapatVeCevapla(kimlik, suren?.kimlik) }).padding(vertical = 11.dp))
                    } else Row(Modifier.padding(top = 15.dp, end = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KartDugmesi(Modifier.weight(1f), stringResource(R.string.reddet), RetKirmizi, 135f, reddet)
                        KartDugmesi(Modifier.weight(1f), stringResource(R.string.cevapla), CevapYesil, 0f, cevapla,
                            uzunBas = { Telefon.hoparlorleCevapla(kimlik) })
                    }
                    androidx.compose.animation.AnimatedVisibility(suren == null && yanitlar && arama.numara.isNotBlank(),
                        enter = androidx.compose.animation.expandVertically() + fadeIn(),
                        exit = androidx.compose.animation.shrinkVertically() + fadeOut()) {
                        Column(Modifier.padding(top = 10.dp, end = 5.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            com.erkan.hat.ui.gelenHizliYanitlari().forEach { metin ->
                                    Text(metin, style = yazi(13.sp, 550, p.metin), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.hafif)
                                            .basinca(0.98f, { Telefon.reddetMesajla(kimlik, metin) }, metin)
                                            .padding(horizontal = 14.dp, vertical = 10.dp))
                                }
                        }
                    }
                    if (suren == null) Row(Modifier.fillMaxWidth().padding(top = 8.dp, end = 5.dp), horizontalArrangement = Arrangement.SpaceAround) {
                        if (arama.numara.isNotBlank()) Kisayol(Simge.MESAJ, stringResource(R.string.mesaj),
                            if (yanitlar) p.metin else p.ikinci) { yanitlar = !yanitlar }
                        Kisayol(Simge.SESSIZ, stringResource(if (sessiz) R.string.sessiz else R.string.sessize_al),
                            if (sessiz) Renk.Sari else p.ikinci) {
                            if (!sessiz) { sessiz = true; Telefon.zilSustur() }
                        }
                        if (arama.numara.isNotBlank()) Kisayol(Simge.SAAT, stringResource(R.string.hatirlat), p.ikinci) {
                            Bildirim.hatirlatKur(ctx, arama.numara)
                            android.widget.Toast.makeText(ctx, R.string.hatirlat_kuruldu, android.widget.Toast.LENGTH_SHORT).show()
                            reddet()
                        }
                    }
                    // Tutamak: yukarı çekilebildiğini gösterir.
                    Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp, end = 5.dp).size(38.dp, 4.5.dp)
                        .clip(CircleShape).background(p.ikinci.copy(alpha = 0.4f)))
                }
            }
        }
    }
}

/** Gelen arama temasının avatar çevresindeki küçük hali (tam ekrandaki süre ve değerlerle). */
@Composable
private fun TemaHalkasi(tema: GelenArka, renk: Color, numara: String, zaman: () -> Float, modifier: Modifier) {
    val cizgi = remember { com.erkan.hat.ui.HatCizgisi() }
    androidx.compose.foundation.Canvas(modifier) {
        val t = zaman()
        val m = center
        val avR = 24.dp.toPx()
        when (tema) {
            GelenArka.HALKA -> {
                val r = avR + 4.dp.toPx()
                val boy = 7.dp.toPx()
                for (i in 0 until 64) {
                    val kk = ((sin(i / 64f * 2 * PI) + 1) / 2).toFloat()
                    val sure = 0.5f + ((i * 7) % 5) * 0.08f
                    val q = ((t + i / 64f * 1.2f) / sure) % 2f
                    val u = if (q < 1f) q else 2f - q
                    val e = u * u * (3 - 2 * u)
                    val a = (i / 64f * 2 * PI - PI / 2).toFloat()
                    val h = boy * (0.25f + 1.35f * e)
                    drawLine(androidx.compose.ui.graphics.lerp(Renk.Bebek, Renk.Nane, kk).copy(alpha = (0.22f + 0.48f * e) * 0.95f),
                        Offset(m.x + kotlin.math.cos(a) * r, m.y + sin(a) * r),
                        Offset(m.x + kotlin.math.cos(a) * (r + h), m.y + sin(a) * (r + h)),
                        2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                }
            }
            GelenArka.SADE, GelenArka.FOTO -> for (i in 0..1) {
                val q = ((t / 3.6f) + i * 0.5f) % 1f
                drawCircle(renk.copy(alpha = 0.55f * (1f - q)), avR + 4.dp.toPx() + 13.dp.toPx() * q, m,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx()))
            }
            // Yörünge: kuyruklu ışık avatarın çevresinde döner.
            GelenArka.YORUNGE -> {
                val tc = renk
                val parlak = androidx.compose.ui.graphics.lerp(tc, Color.White, 0.35f)
                val r = avR + 10.dp.toPx()
                drawCircle(tc.copy(alpha = 0.35f), r, m, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                val tur = t / 3f % 1f
                rotate(tur * 360f, m) {
                    drawCircle(Brush.sweepGradient(0f to Color.Transparent, 0.5f to Color.Transparent, 1f to parlak, center = m), r, m,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(2.2.dp.toPx()))
                }
                val o = tur * 2f * PI.toFloat()
                val n = Offset(m.x + kotlin.math.cos(o) * r, m.y + sin(o) * r)
                drawCircle(com.erkan.hat.ui.yumusakIsik(tc.copy(alpha = 0.7f), n, 9.dp.toPx()), 9.dp.toPx(), n)
                drawCircle(parlak, 2.8.dp.toPx(), n)
            }
            // Işık: avatarın arkasında nefes alan hale.
            GelenArka.ISIK -> {
                val tc = renk
                val r = avR + 18.dp.toPx() + 2.dp.toPx() * sin(t * 2f)
                drawCircle(com.erkan.hat.ui.yumusakIsik(androidx.compose.ui.graphics.lerp(tc, Color.White, 0.2f)
                    .copy(alpha = 0.75f + 0.2f * sin(t * 2f)), m, r), r, m)
            }
            // Hat ve Hat izi: tam ekrandaki çizgi avatarın iki yanından zil gibi atarak geçer.
            GelenArka.HAT, GelenArka.IZ -> {
                val en = size.width - 9.dp.toPx() // ada değmeden biter
                val zil = 0.45f + 0.55f * sin(t * PI.toFloat() * 1.6f).let { it * it }
                if (tema == GelenArka.HAT) cizgi.ciz(this, 0f, en, m.y, 26.dp.toPx(), zil, t, Renk.Nane, kalinlik = 1.6.dp.toPx())
                else isiltiliYol(com.erkan.hat.ui.HatIzi.yol(com.erkan.hat.ui.HatIzi.ozellik(numara), 0f, en, m.y,
                    20.dp.toPx() * zil, adim = 60, t = t), renk, 1.6.dp.toPx())
            }
        }
    }
}

@Composable
private fun KartDugmesi(modifier: Modifier, ad: String, zemin: Color, donus: Float, tikla: () -> Unit, uzunBas: (() -> Unit)? = null) {
    val sekil = RoundedCornerShape(25.dp)
    Row(
        modifier.height(50.dp).shadow(10.dp, sekil, ambientColor = zemin, spotColor = zemin).clip(sekil).background(zemin)
            .combinedClickable(onClick = tikla, onLongClick = uzunBas, onClickLabel = ad, role = androidx.compose.ui.semantics.Role.Button),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Ikon(Simge.TELEFON, Color.White, 20.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = donus })
        Text(ad, style = yazi(15.sp, 700, Color.White))
    }
}

@Composable
private fun Kisayol(simge: String, ad: String, renk: Color, tikla: () -> Unit) {
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(14.dp)).basinca(0.95f, tikla, ad).padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Ikon(simge, renk, 17.dp, kalinlik = 2.1f)
        Text(ad, style = yazi(12.sp, 600, renk), maxLines = 1)
    }
}

/** Küçültülmüş gelen arama: üstte hap; dokununca kart geri açılır, iki küçük düğme doğrudan reddeder / cevaplar. */
@Composable
private fun GelenHap(ad: String, numara: String, p: KartRenkleri, ac: () -> Unit, reddet: () -> Unit, cevapla: () -> Unit,
                     cevaplaAdi: String) {
    val sekil = RoundedCornerShape(26.dp)
    Row(
        Modifier.height(52.dp).shadow(18.dp, sekil, ambientColor = Color.Black, spotColor = Color.Black).clip(sekil)
            .background(com.erkan.hat.ui.yuzerKartZemini(p.zemin)).border(1.dp, p.kenar, sekil).clickable(onClick = ac).padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Avatar(ad, 38.dp, numara = numara)
        Text(ad, style = yazi(14.sp, 650, p.metin), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 160.dp))
        val reddetAdi = stringResource(R.string.reddet)
        listOf(Triple(RetKirmizi, 135f, reddet), Triple(CevapYesil, 0f, cevapla)).forEach { (zemin, donus, eylem) ->
            Box(Modifier.size(38.dp).clip(CircleShape).background(zemin)
                .basinca(0.9f, eylem, if (eylem === reddet) reddetAdi else cevaplaAdi), contentAlignment = Alignment.Center) {
                Ikon(Simge.TELEFON, Color.White, 18.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = donus })
            }
        }
    }
}

@Composable
internal fun YuzerGorusmeHapi(
    surukle: (Float, Float) -> Unit,
    kenaraYapis: () -> Unit,
    gizle: (String?) -> Unit,
    tamEkranAc: (String) -> Unit,
) {
    val gorusme by Telefon.gorusme.collectAsStateWithLifecycle()
    val ek by Telefon.ek.collectAsStateWithLifecycle()
    val sessiz by Telefon.sessiz.collectAsStateWithLifecycle()
    val sesCikisi by Telefon.sesCikisi.collectAsStateWithLifecycle()
    val arama = gorusme ?: return
    val kimlik = arama.kimlik ?: return
    val kisiAdi = Telefon.kisiAdi(arama.numara) ?: arama.numara.ifBlank { stringResource(R.string.bilinmeyen) }
    // Konferansta ad yerine "Konferans · N kişi".
    val ad = if (arama.konferans && ek.katilimcilar.isNotEmpty()) stringResource(R.string.konferans_kisi, ek.katilimcilar.size) else kisiAdi
    var acik by remember { mutableStateOf(false) }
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
    val hoparlorAcik = sesCikisi.etkin?.tur == SesTuru.HOPARLOR
    val vurgu = if (ek.beklemede) Renk.Sari else Renk.Nane
    val sekil = RoundedCornerShape(28.dp)

    Box(
        // Gölge pencerenin içinde kalır: pay gölgeden küçükken pencere sınırında düz kesiliyordu.
        Modifier.padding(HAP_PAYI.dp)
            .shadow(9.dp, sekil, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(sekil)
            // Mica / bulanık arka planda hap da duvar kâğıdının tonunu taşır (gelen arama kartı gibi).
            .background(com.erkan.hat.ui.yuzerKartZemini(Renk.KartOpak))
            .border(1.dp, vurgu.copy(alpha = 0.48f), sekil)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { kenaraYapis() },
                    onDragCancel = { kenaraYapis() },
                    onDrag = { change, amount ->
                        change.consume()
                        surukle(amount.x, amount.y)
                    },
                )
            },
    ) {
        // Boyut kare kare canlandırılmaz: yüzer pencere her karede yeniden yerleşip titriyordu. Boyut tek seferde
        // değişir, içerik yumuşakça belirir.
        AnimatedContent(acik, transitionSpec = {
            fadeIn(tween(180, delayMillis = 40)) togetherWith fadeOut(tween(90)) using
                androidx.compose.animation.SizeTransform(clip = true) { _, _ -> androidx.compose.animation.core.snap() }
        }, label = "yuzer") { genis ->
            if (!genis) Column {
                Row(
                    Modifier.clickable { acik = true }.padding(start = 7.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HapAvatari(ad, arama, vurgu)
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            SabitNokta(vurgu)
                            Text(
                                if (arama.hal == AramaHali.GORUSMEDE) sure(gecen) else stringResource(R.string.araniyor),
                                style = yazi(13.sp, 800, vurgu).copy(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(ad, style = yazi(11.sp, 600, Renk.Metin2), maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 110.dp))
                            com.erkan.hat.ui.HatRozeti(arama.hatKimligi, boyut = 14.dp)
                        }
                    }
                }
                BekleyenSatiri(ek, Modifier.padding(start = 7.dp, end = 12.dp, bottom = 6.dp))
            } else {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HapAvatari(ad, arama, vurgu)
                        Column(Modifier.widthIn(min = 90.dp, max = 140.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(ad, style = yazi(13.sp, 800, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false))
                                com.erkan.hat.ui.HatRozeti(arama.hatKimligi, boyut = 14.dp)
                            }
                            Text(
                                if (ek.beklemede) stringResource(R.string.beklemede) + " · " + sure(gecen)
                                else if (arama.hal == AramaHali.GORUSMEDE) sure(gecen) else stringResource(R.string.araniyor),
                                style = yazi(11.sp, 700, vurgu).copy(fontFeatureSettings = "tnum"),
                            )
                        }
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(Renk.KartOpak)
                                .basinca(0.92f, { acik = false }),
                            contentAlignment = Alignment.Center,
                        ) { Ikon(Simge.EKSI, Renk.Metin2, 14.dp) }
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(Renk.KartOpak)
                                .basinca(0.92f, { gizle(kimlik) }, stringResource(R.string.kapat)),
                            contentAlignment = Alignment.Center,
                        ) { Ikon(Simge.KAPAT, Renk.Soluk, 14.dp) }
                    }
                    BekleyenSatiri(ek, Modifier)
                    // İki görüşme: Değiştir her zaman, Birleştir yalnız Android birleştirilebilir derse.
                    if (ek.diger != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PanelDugmesi(stringResource(R.string.degistir), Renk.Metin, Modifier.weight(1f)) { Telefon.degistir() }
                        if (ek.birlesebilir) PanelDugmesi(stringResource(R.string.birlestir), Renk.Nane, Modifier.weight(1f)) { Telefon.birlestir() }
                    }
                    // Ses çıkışı: ahize, hoparlör, kulaklık / Bluetooth aygıtı adıyla.
                    if (sesCikisi.secenekler.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        sesCikisi.secenekler.forEach { s ->
                            val secili = sesCikisi.etkin?.kimlik == s.kimlik
                            Text(com.erkan.hat.ui.sesCikisiAdi(s), style = yazi(11.5.sp, 700, if (secili) Renk.Nane else Renk.Metin2),
                                maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(14.dp))
                                    .background(if (secili) Renk.Nane.copy(alpha = 0.16f) else Renk.KartOpak)
                                    .basinca(0.95f, { Telefon.sesCikisiSec(s.kimlik, kimlik) }).padding(horizontal = 10.dp, vertical = 7.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MiniDugme(if (sessiz) Simge.MIKROFON_KAPALI else Simge.MIKROFON, sessiz) { Telefon.sessizDegistir() }
                        MiniDugme(Simge.HOPARLOR, hoparlorAcik) {
                            val hedefTur = if (hoparlorAcik) SesTuru.AHIZE else SesTuru.HOPARLOR
                            sesCikisi.secenekler.firstOrNull { it.tur == hedefTur }?.let { Telefon.sesCikisiSec(it.kimlik, kimlik) }
                        }
                        MiniDugme(Simge.BUYUT, false) { tamEkranAc(kimlik) }
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(Renk.Kirmizi)
                                .basinca(0.92f, { Telefon.cagriEylemi(kimlik, CagriEylemi.KAPAT) }, stringResource(R.string.bitir)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Ikon(Simge.TELEFON, Renk.KirmiziKoyu, 17.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = 135f })
                        }
                    }
                }
            }
        }
    }
}

/** Hap penceresinin gölge payı (dp). */
private const val HAP_PAYI = 12

/** Hapın avatarı: çevresinde durum renginde ince halka; numara çevrilirken halkada ışık döner (bağlanınca durur). */
@Composable
private fun HapAvatari(ad: String, arama: Arama, vurgu: Color) {
    val donus = if (arama.hal != AramaHali.GORUSMEDE && com.erkan.hat.ui.cagriHareketli())
        androidx.compose.animation.core.rememberInfiniteTransition(label = "hap").animateFloat(0f, 360f,
            androidx.compose.animation.core.infiniteRepeatable(tween(1500, easing = androidx.compose.animation.core.LinearEasing)), label = "d") else null
    Box(Modifier.size(40.dp).drawBehind {
        val kalem = 1.8.dp.toPx()
        val r = size.minDimension / 2 - kalem / 2
        val cizgi = androidx.compose.ui.graphics.drawscope.Stroke(kalem)
        drawCircle(vurgu.copy(alpha = if (donus != null) 0.22f else 0.6f), r, style = cizgi)
        if (donus != null) rotate(donus.value) {
            drawCircle(Brush.sweepGradient(0f to Color.Transparent, 0.45f to Color.Transparent, 1f to vurgu), r, style = cizgi)
        }
    }, contentAlignment = Alignment.Center) { Avatar(ad, 33.dp, numara = arama.numara) }
}

@Composable
private fun PanelDugmesi(ad: String, renk: Color, modifier: Modifier, tikla: () -> Unit) {
    Box(modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(renk.copy(alpha = 0.14f)).basinca(0.95f, tikla, ad),
        contentAlignment = Alignment.Center) { Text(ad, style = yazi(12.sp, 800, renk), maxLines = 1) }
}

@Composable
private fun MiniDugme(simge: String, etkin: Boolean, tikla: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape)
            .background(if (etkin) Renk.Metin else Renk.KartOpak)
            .basinca(0.92f, tikla),
        contentAlignment = Alignment.Center,
    ) {
        Ikon(simge, if (etkin) Renk.Siyah10 else Renk.Metin, 17.dp)
    }
}

/** Hapta öteki (bekleyen) arama: dokununca ona geçilir, şimdiki beklemeye alınır. */
@Composable
private fun BekleyenSatiri(ek: com.erkan.hat.Ek, modifier: Modifier) {
    val diger = ek.diger ?: return
    val ad = Telefon.kisiAdi(diger) ?: numaraBicimi(diger).ifBlank { stringResource(R.string.bilinmeyen) }
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).basinca(0.96f, { Telefon.degistir() }, stringResource(R.string.degistir))
            .graphicsLayer { alpha = 0.85f },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Avatar(ad, 28.dp, numara = diger)
        Column {
            Text(ad, style = yazi(11.5.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 120.dp))
            Text((if (ek.digerBeklemede) stringResource(R.string.beklemede) else stringResource(R.string.konusuluyor)) +
                " · " + stringResource(R.string.degistir), style = yazi(10.5.sp, 700, if (ek.digerBeklemede) Renk.Sari else Renk.Nane),
                maxLines = 1)
        }
    }
}
