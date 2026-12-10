package com.erkan.hat.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.Image
import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.app.role.RoleManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.erkan.hat.Telefon
import androidx.compose.ui.graphics.toArgb
import com.erkan.hat.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Hat varsayılan telefon uygulaması mı (aramalar ancak öyleyse buraya gelir). */
fun varsayilanMi(c: Context): Boolean = c.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_DIALER)

/** Aramalar ekranındaki uyarı şeridinde adıyla gösterilen, ilk eksik zorunlu izin. */
enum class EksikIzin(val metin: Int) {
    VARSAYILAN(R.string.eksik_varsayilan), REHBER(R.string.eksik_rehber), GECMIS(R.string.eksik_gecmis),
    TELEFON(R.string.eksik_telefon), BILDIRIM(R.string.eksik_bildirim), TAM_EKRAN(R.string.eksik_tam_ekran),
    UST_GOSTER(R.string.eksik_ust_goster),
}

fun eksikIzin(c: Context): EksikIzin? = when {
    !varsayilanMi(c) -> EksikIzin.VARSAYILAN
    !izinVar(c, Manifest.permission.READ_CONTACTS) -> EksikIzin.REHBER
    !izinVar(c, Manifest.permission.READ_CALL_LOG) -> EksikIzin.GECMIS
    !izinVar(c, Manifest.permission.CALL_PHONE) -> EksikIzin.TELEFON
    !bildirimIzni(c) -> EksikIzin.BILDIRIM
    !tamEkranIzni(c) -> EksikIzin.TAM_EKRAN
    !ustGosterIzni(c) -> EksikIzin.UST_GOSTER
    else -> null
}

/** Zorunlu izinlerden biri eksikse ya da varsayılan değilse true; Aramalar ekranındaki uyarı şeridi için. */
fun izinEksik(c: Context): Boolean = eksikIzin(c) != null

/**
 * Bildirim ve tam ekran izni için doğrudan ilgili sistem ayarını açar (true döner); diğerleri Hat'ın Ayarlar'ından
 * istenir (false döner, çağıran Ayarlar'ı açar).
 */
fun eksikIzniSistemdeAc(c: Context, e: EksikIzin): Boolean = when (e) {
    EksikIzin.BILDIRIM -> runCatching {
        c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
    EksikIzin.TAM_EKRAN -> Build.VERSION.SDK_INT >= 34 && runCatching {
        c.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + c.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
    EksikIzin.UST_GOSTER -> ustGosterIzniIste(c)
    else -> false
}

/** Yüzer gelen arama kartı ve görüşme hapı için "diğer uygulamaların üzerinde göster" izni. */
fun ustGosterIzni(c: Context) = Settings.canDrawOverlays(c)

fun ustGosterIzniIste(c: Context): Boolean = runCatching {
    c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + c.packageName))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}.isSuccess

private fun pilSerbest(c: Context) =
    c.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)

private fun izinVar(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
private fun bildirimIzni(c: Context) = c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
private fun tamEkranIzni(c: Context) =
    Build.VERSION.SDK_INT < 34 || c.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

/** Ayarlar ekranında kendi Ayarlar tuşlarında eksik sayılan izinler; sarı şerit ve İzinler satırının özeti için. */
private fun eksikIzinSayisi(c: Context): Int = listOf(
    varsayilanMi(c), izinVar(c, Manifest.permission.READ_CONTACTS), izinVar(c, Manifest.permission.READ_CALL_LOG),
    izinVar(c, Manifest.permission.CALL_PHONE), bildirimIzni(c), tamEkranIzni(c), ustGosterIzni(c),
).count { !it }

/**
 * Ayarlar: bölümler dört başlık altında kısa satırlar. Dar ekranda (kapak) bir bölüme girilir, geri ile dönülür.
 * Geniş ekranda (Fold iç ekran) ekranın tamamını kaplar: solda bölümler, sağda seçilenin içeriği, içerik iki sütuna yayılır.
 * [onizle] 1 gelen, 2 görüşme önizlemesi açar. [kapat] verilirse geniş ekranda sağ üstte ✕ görünür.
 */
@Composable
fun AyarlarEkrani(surum: String, onizlemeAcik: Boolean, kapat: (() -> Unit)? = null,
                  onizle: (Int, GelenArka?, GelenCevaplama?) -> Unit) = AyarlarEkrani(surum, onizlemeAcik, kapat, null, onizle)

/** [ilkBolum]: açılışta seçili bölüm (ekran görüntüsü testleri için). */
@Composable
internal fun AyarlarEkrani(surum: String, onizlemeAcik: Boolean, kapat: (() -> Unit)?, ilkBolum: AyarBolumu?,
                           onizle: (Int, GelenArka?, GelenCevaplama?) -> Unit) {
    val ctx = LocalContext.current
    var bolum by rememberSaveable { mutableStateOf(ilkBolum) }

    var yenile by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { yenile++; onPauseOrDispose { } }
    val izinIste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yenile++; Telefon.yenile() }
    val rolIste = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { yenile++; Telefon.yenile() }

    @Suppress("UNUSED_EXPRESSION") yenile
    val varsayilan = varsayilanMi(ctx)
    val eksik = eksikIzinSayisi(ctx)
    val hatListesi by com.erkan.hat.Hatlar.liste.collectAsState()
    val engelli by Telefon.engelli.collectAsState()
    val gelenTema = Gorunum.gelenArka
    val afisSurum by com.erkan.hat.Afisler.surum.collectAsState()
    val afisler = remember(afisSurum) { com.erkan.hat.Afisler.hepsi() }
    val rehberHesaplari = rehberHesaplari()
    val tumHesaplar = rehberHesaplari(gizlilerDahil = true)
    val gizliHesaplar by com.erkan.hat.RehberHesaplari.akis.collectAsState()
    val rehberListesi by com.erkan.hat.Telefon.rehber.collectAsState()
    val gorunenKisi = remember(rehberListesi) { rehberListesi.mapNotNullTo(HashSet()) { it.kisiId.takeIf { k -> k > 0 } }.size }
    var kayitYeri by remember { mutableStateOf(com.erkan.hat.KisiKaydi.varsayilan) }
    var kayitSonra by remember { mutableIntStateOf(com.erkan.hat.KisiKaydi.sonra) }
    var kartvizit by remember { mutableStateOf(com.erkan.hat.KisiKaydi.kartvizit) }
    val ozet: @Composable (AyarBolumu) -> String? = { b ->
        when (b) {
            AyarBolumu.HESAPLAR -> tumHesaplar?.let { l ->
                val g = gizliHesaplar.orEmpty()
                stringResource(R.string.ayar_hesaplar_ozet, l.size, l.count { it.anahtar !in g }, gorunenKisi)
            }
            AyarBolumu.KAYIT -> if (kayitYeri == com.erkan.hat.KisiKaydi.SOR) stringResource(R.string.kayit_sor)
                else rehberHesaplari?.let { com.erkan.hat.KisiKaydi.secili(it, kayitYeri) }?.let { stringResource(R.string.ayar_kayit_ozet, it.etiket) }
            AyarBolumu.GELEN -> stringResource(gelenTema.ad) + " · " + stringResource(Gorunum.gelenCevaplama(gelenTema).ad)
            AyarBolumu.GORUSME -> stringResource(if (Gorunum.otoHoparlor) R.string.ayar_hoparlor_acik else R.string.ayar_hoparlor_kapali)
            AyarBolumu.SONRASI -> stringResource(R.string.ayar_sonrasi_ozet)
            AyarBolumu.HATLAR -> hatListesi.joinToString(" · ") { it.ad }.ifBlank { null }
            AyarBolumu.ENGEL -> if (engelli.isEmpty()) null else stringResource(R.string.engelli_sayisi, engelli.size)
            AyarBolumu.GORSELLER -> if (afisler.isEmpty()) stringResource(R.string.ayar_gorseller_bos)
                else stringResource(R.string.ayar_gorseller_ozet, afisler.size)
            AyarBolumu.FOLIO -> if (FolioAyar.kartGoster) stringResource(R.string.folio_ayar_ozet) else stringResource(R.string.folio_kapali)
            AyarBolumu.TEMA -> stringResource(R.string.ayar_tema_ozet)
            AyarBolumu.LISTE -> stringResource(R.string.ayar_liste_ozet)
            AyarBolumu.IZIN -> if (eksik > 0) stringResource(R.string.izin_eksik_sayisi, eksik) else stringResource(R.string.izinler_tamam)
            AyarBolumu.YEDEK -> com.erkan.hat.Yedek.sonYedek.takeIf { it > 0 }?.let { stringResource(R.string.yedek_son, yedekTarihi(it)) }
                ?: stringResource(R.string.yedek_yok)
            AyarBolumu.GUNCELLEME -> stringResource(R.string.surum, surum) +
                (com.erkan.hat.BuildConfig.DERLEME.takeIf { it != "yerel" }?.let { " · $it" } ?: "")
            AyarBolumu.HAKKINDA -> stringResource(R.string.hakkinda_ozet)
            AyarBolumu.DIL -> dilOzeti()
        }
    }

    // Bir bölümün içeriği, birbirinden bağımsız bloklar olarak: geniş ekranda iki sütuna dağıtılır.
    val bloklar: @Composable (AyarBolumu) -> List<@Composable () -> Unit> = { b ->
        when (b) {
            AyarBolumu.GELEN -> listOf(
                {
                    Baslik(stringResource(R.string.ayar_gosterim))
                    Grup {
                        Secim(stringResource(R.string.secim_gosterim), listOf(R.string.gosterim_bildirim, R.string.gosterim_tam),
                            if (Gorunum.tamEkran) 1 else 0) { Gorunum.tamEkran = it == 1 }
                        Anahtar(stringResource(R.string.gelen_hareket), null, Gorunum.gelenHareket) { Gorunum.gelenHareket = it }
                        Anahtar(stringResource(R.string.secim_akan_yazi), null, Gorunum.akanYazi) { Gorunum.akanYazi = it }
                        Anahtar(stringResource(R.string.atmosfer), stringResource(R.string.atmosfer_aciklama), Gorunum.atmosfer) { Gorunum.atmosfer = it }
                        if (Gorunum.atmosfer) Anahtar(stringResource(R.string.atmosfer_afis), stringResource(R.string.atmosfer_afis_aciklama),
                            Gorunum.atmosferAfis) { Gorunum.atmosferAfis = it }
                        @Suppress("UNUSED_VARIABLE") val zilSurum = com.erkan.hat.ZilAyarlari.surum.collectAsState().value
                        Anahtar(stringResource(R.string.ters_sus), stringResource(R.string.ters_sus_aciklama),
                            com.erkan.hat.ZilAyarlari.tersSus) { com.erkan.hat.ZilAyarlari.tersSus = it }
                    }
                },
                {
                    Baslik(stringResource(R.string.gelen_temasi))
                    Grup { GelenTemaSecimi { tema, cevaplama -> onizle(1, tema, cevaplama) } }
                },
                {
                    Baslik(stringResource(R.string.hizli_yanit_baslik))
                    Grup { HizliYanitDuzenleyici() }
                },
                {
                    Baslik(stringResource(R.string.ayar_grup_kisiler))
                    Kart { AyarBolumSatiri(AyarBolumu.GORSELLER, ozet(AyarBolumu.GORSELLER), false) { bolum = AyarBolumu.GORSELLER } }
                },
            )
            AyarBolumu.HESAPLAR -> listOf(
                {
                    Baslik(stringResource(R.string.hesaplar_gorunen))
                    Kart {
                        Column {
                            val g = gizliHesaplar.orEmpty()
                            val enCok = tumHesaplar.orEmpty().maxOfOrNull { it.sayi }?.coerceAtLeast(1) ?: 1
                            tumHesaplar.orEmpty().forEach { h ->
                                HesapAnahtarSatiri(h, h.anahtar !in g, enCok) { com.erkan.hat.RehberHesaplari.degistir(h.anahtar, it) }
                            }
                            Text(stringResource(R.string.hesaplar_birlesik), style = yazi(11.5.sp, 500, Renk.Soluk),
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp))
                        }
                    }
                },
                {
                    Baslik(stringResource(R.string.hesaplar_kapali_baslik))
                    Kart {
                        Text(stringResource(R.string.hesaplar_kapali_aciklama), style = yazi(12.5.sp, 500, Renk.Metin2).copy(lineHeight = 20.sp),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                    }
                },
            )
            AyarBolumu.KAYIT -> listOf(
                {
                    Baslik(stringResource(R.string.ayar_kisi_sayfasi))
                    Grup {
                        Anahtar(stringResource(R.string.iliski_seridi), stringResource(R.string.iliski_seridi_aciklama),
                            Gorunum.iliskiSeridi) { Gorunum.iliskiSeridi = it }
                    }
                    Baslik(stringResource(R.string.kayit_varsayilan_yer))
                    Kart {
                        Column {
                            Text(stringResource(R.string.kayit_varsayilan_yer_aciklama), style = yazi(12.sp, 500, Renk.Soluk),
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp))
                            val l = rehberHesaplari.orEmpty()
                            val secili = if (kayitYeri == com.erkan.hat.KisiKaydi.SOR) null else com.erkan.hat.KisiKaydi.secili(l, kayitYeri)
                            l.forEach { h -> HesapSatiri(h, h == secili, sayiIle = true) { kayitYeri = h.anahtar; com.erkan.hat.KisiKaydi.varsayilan = h.anahtar } }
                            HesapSatiri(null, kayitYeri == com.erkan.hat.KisiKaydi.SOR, sayiIle = false) {
                                kayitYeri = com.erkan.hat.KisiKaydi.SOR; com.erkan.hat.KisiKaydi.varsayilan = com.erkan.hat.KisiKaydi.SOR
                            }
                        }
                    }
                },
                {
                    Baslik(stringResource(R.string.kaydet))
                    Grup {
                        Secim(stringResource(R.string.kayit_sonra), listOf(R.string.kayit_sonra_kisi, R.string.kayit_sonra_liste), kayitSonra) {
                            kayitSonra = it; com.erkan.hat.KisiKaydi.sonra = it
                        }
                        Anahtar(stringResource(R.string.kayit_kartvizit_ayar), stringResource(R.string.kayit_kartvizit_ayar_aciklama), kartvizit) {
                            kartvizit = it; com.erkan.hat.KisiKaydi.kartvizit = it
                        }
                    }
                },
            )
            AyarBolumu.FOLIO -> folioAyarBloklari()
            AyarBolumu.GORSELLER -> listOf(
                {
                    Spacer(Modifier.height(12.dp))
                    Grup {
                        Anahtar(stringResource(R.string.gorsel_kullan), stringResource(R.string.gorsel_kullan_aciklama),
                            com.erkan.hat.Afisler.kullan) { com.erkan.hat.Afisler.kullan = it }
                    }
                    GenelVideo()
                    Baslik(stringResource(R.string.gorsel_varsayilanlar))
                    Grup {
                        Secim(stringResource(R.string.gorsel_sure), listOf(R.string.sure_3, R.string.sure_4, R.string.sure_6, R.string.sure_8),
                            com.erkan.hat.Afisler.sureSecimi) { com.erkan.hat.Afisler.sureSecimi = it }
                        Anahtar(stringResource(R.string.gorsel_gorusmede), stringResource(R.string.gorsel_gorusmede_aciklama),
                            com.erkan.hat.Afisler.gorusmede) { com.erkan.hat.Afisler.gorusmede = it }
                        Anahtar(stringResource(R.string.gorsel_kilitte), null, com.erkan.hat.Afisler.kilitte) { com.erkan.hat.Afisler.kilitte = it }
                        Anahtar(stringResource(R.string.gorsel_pilde), stringResource(R.string.gorsel_pilde_aciklama),
                            com.erkan.hat.Afisler.pilde) { com.erkan.hat.Afisler.pilde = it }
                    }
                },
                { AfisEkraniSecimi(); GorselKisileri(afisler) },
            )
            AyarBolumu.GORUSME -> listOf(
                {
                    Baslik(stringResource(R.string.ayar_ses))
                    Grup {
                        Anahtar(stringResource(R.string.secim_oto_hoparlor), stringResource(R.string.oto_hoparlor_aciklama), Gorunum.otoHoparlor) {
                            Gorunum.otoHoparlor = it
                            Telefon.otomatikHoparloruGuncelle()
                        }
                        Anahtar(stringResource(R.string.secim_baglaninca_titres), null, Gorunum.baglanincaTitres) { Gorunum.baglanincaTitres = it }
                    }
                },
                {
                    Baslik(stringResource(R.string.ayar_gorunus))
                    Grup {
                        GorusmeTemaSecimi()
                        Secim(stringResource(R.string.secim_isima), listOf(R.string.isima_kisi, R.string.isima_tema, R.string.kapali),
                            Gorunum.isima.ordinal) { Gorunum.isima = Isima.entries[it] }
                        Secim(stringResource(R.string.secim_dugme), listOf(R.string.dugme_yuvarlak, R.string.dugme_kare),
                            if (Gorunum.yuvarlak) 0 else 1) { Gorunum.yuvarlak = it == 0 }
                        Secim(stringResource(R.string.secim_avatar), listOf(R.string.avatar_buyuk, R.string.avatar_kucuk),
                            if (Gorunum.buyukAvatar) 0 else 1) { Gorunum.buyukAvatar = it == 0 }
                        Dugme(stringResource(R.string.onizle), ikincil = true) { onizle(2, null, null) }
                    }
                },
            )
            AyarBolumu.SONRASI -> listOf(
                {
                    Baslik(stringResource(R.string.ozet_ayari))
                    Grup {
                        Secim(stringResource(R.string.ozet_ayari), listOf(R.string.ozet_her_zaman, R.string.ozet_basarisiz, R.string.kapali),
                            Gorunum.ozetModu) { Gorunum.ozetModu = it }
                    }
                },
                {
                    Baslik(stringResource(R.string.ayar_tekrar))
                    Grup {
                        Secim(stringResource(R.string.oto_tekrar_ayari), listOf(R.string.kapali, R.string.bir_kez, R.string.iki_kez, R.string.uc_kez),
                            Gorunum.otoTekrar, aciklama = stringResource(R.string.oto_tekrar_aciklama)) { Gorunum.otoTekrar = it }
                    }
                },
            )
            AyarBolumu.HATLAR -> listOf({ HatAyarlari() })
            AyarBolumu.ENGEL -> listOf({ SessizSaatAyarlari() }, { KuralAyarlari() }, { SpamAyarlari() }, {
                Baslik(stringResource(R.string.engellenenler))
                EngelliListesi()
            })
            AyarBolumu.TEMA -> listOf(
                {
                    Baslik(stringResource(R.string.tema))
                    Grup {
                        listOf(0..2, 3..5).forEach { satir ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                satir.forEach { i -> TemaKutusu(i, Gorunum.tema == i) { Gorunum.tema = i } }
                            }
                        }
                    }
                    Baslik(stringResource(R.string.vurgu_rengi))
                    Grup {
                        VurguRenkleri.indices.chunked(5).forEach { satir ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                satir.forEach { i -> VurguKutusu(i, Gorunum.vurgu == i) { Gorunum.vurgu = i } }
                            }
                        }
                        Text(stringResource(R.string.vurgu_aciklama), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
                        DuvarVurgusuSatiri()
                    }
                    Baslik(stringResource(R.string.kisi_gorseli))
                    Grup {
                        Secim(stringResource(R.string.secim_fotosuz), listOf(R.string.fotosuz_harf, R.string.fotosuz_iz),
                            if (Gorunum.avatarIzi) 1 else 0, aciklama = stringResource(R.string.fotosuz_aciklama)) { Gorunum.avatarIzi = it == 1 }
                        if (Gorunum.avatarIzi) IzOrnekleri()
                    }
                },
                { ArkaPlanAyarlari() },
                {
                    Baslik(stringResource(R.string.ekran))
                    Grup {
                        Anahtar(stringResource(R.string.hep_dik), stringResource(R.string.hep_dik_aciklama), Gorunum.hepDik) { Gorunum.hepDik = it }
                        Anahtar(stringResource(R.string.iki_arama_yan_yana), stringResource(R.string.iki_arama_yan_yana_aciklama),
                            Gorunum.ikiAramaYanYana) { Gorunum.ikiAramaYanYana = it }
                    }
                },
            )
            AyarBolumu.LISTE -> listOf({ ListeAyarlari() })
            AyarBolumu.IZIN -> listOf(
                {
                    Baslik(stringResource(R.string.telefon_uygulamasi))
                    Grup {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (varsayilan) CanliNokta() else CanliNokta(Renk.Sari)
                            Text(stringResource(if (varsayilan) R.string.varsayilan_evet else R.string.varsayilan_hayir), style = yazi(15.sp, 700))
                        }
                        Text(stringResource(R.string.varsayilan_aciklama), style = yazi(13.sp, 500, Renk.Soluk).copy(lineHeight = 19.sp))
                        if (!varsayilan) Dugme(stringResource(R.string.varsayilan_yap)) {
                            rolIste.launch(ctx.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_DIALER))
                        }
                    }
                    Baslik(stringResource(R.string.izin_grup_arama))
                    IzinGrubu {
                        IzinSatiri(stringResource(R.string.izin_rehber), stringResource(R.string.izin_rehber_neden),
                            izinVar(ctx, Manifest.permission.READ_CONTACTS)) { izinIste.launch(Manifest.permission.READ_CONTACTS) }
                        Ayrac()
                        IzinSatiri(stringResource(R.string.izin_gecmis), stringResource(R.string.izin_gecmis_neden),
                            izinVar(ctx, Manifest.permission.READ_CALL_LOG)) { izinIste.launch(Manifest.permission.READ_CALL_LOG) }
                        Ayrac()
                        IzinSatiri(stringResource(R.string.izin_telefon), stringResource(R.string.izin_telefon_neden),
                            izinVar(ctx, Manifest.permission.CALL_PHONE)) { izinIste.launch(Manifest.permission.CALL_PHONE) }
                        Ayrac()
                        IzinSatiri(stringResource(R.string.izin_takvim), stringResource(R.string.izin_takvim_neden),
                            izinVar(ctx, Manifest.permission.READ_CALENDAR)) { izinIste.launch(Manifest.permission.READ_CALENDAR) }
                    }
                },
                {
                    Baslik(stringResource(R.string.izin_grup_gelen))
                    IzinGrubu {
                        IzinSatiri(stringResource(R.string.izin_bildirim), stringResource(R.string.izin_bildirim_neden), bildirimIzni(ctx)) {
                            if (Build.VERSION.SDK_INT >= 33 && !izinVar(ctx, Manifest.permission.POST_NOTIFICATIONS)) {
                                izinIste.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else eksikIzniSistemdeAc(ctx, EksikIzin.BILDIRIM)
                        }
                        if (Build.VERSION.SDK_INT >= 34) {
                            Ayrac()
                            IzinSatiri(stringResource(R.string.izin_tam_ekran), stringResource(R.string.izin_tam_ekran_neden),
                                tamEkranIzni(ctx)) { eksikIzniSistemdeAc(ctx, EksikIzin.TAM_EKRAN) }
                        }
                        Ayrac()
                        IzinSatiri(stringResource(R.string.izin_ust_goster), stringResource(R.string.izin_ust_goster_neden),
                            ustGosterIzni(ctx)) { ustGosterIzniIste(ctx) }
                        Ayrac()
                        IzinSatiri(stringResource(R.string.izin_kullanim), stringResource(R.string.izin_kullanim_neden),
                            com.erkan.hat.kullanimIzni(ctx)) { com.erkan.hat.kullanimIzniIste(ctx) }
                    }
                    Baslik(stringResource(R.string.izin_grup_arka))
                    IzinGrubu {
                        // Pil kısıtlaması: sistem Hat'ı uykuya almasın, arama ve bildirimler gecikmesin.
                        IzinSatiri(stringResource(R.string.izin_arka_plan), stringResource(R.string.izin_arka_plan_neden), pilSerbest(ctx)) {
                            ac(ctx, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)))
                        }
                        if (Build.VERSION.SDK_INT >= 31) {
                            Ayrac()
                            IzinSatiri(stringResource(R.string.izin_yakin), stringResource(R.string.izin_yakin_neden),
                                izinVar(ctx, Manifest.permission.BLUETOOTH_CONNECT)) { izinIste.launch(Manifest.permission.BLUETOOTH_CONNECT) }
                        }
                    }
                },
            )
            AyarBolumu.YEDEK -> listOf({ YedekAyarlari() })
            AyarBolumu.GUNCELLEME -> listOf(
                { GuncellemeAyari() },
                { HataKaydiKarti() },
            )
            AyarBolumu.HAKKINDA -> listOf({ Hakkinda(surum) { bolum = AyarBolumu.GUNCELLEME } })
            AyarBolumu.DIL -> listOf({ DilSecimi() })
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val genis = maxWidth >= 600.dp
        BackHandler(!genis && bolum != null && !onizlemeAcik) { bolum = null }
        val folioVar = remember { com.erkan.hat.FolioBaglantisi.yuklu(ctx) || ilkBolum == AyarBolumu.FOLIO }
        val bolumListesi: @Composable (AyarBolumu?) -> Unit = { secili ->
            if (eksik > 0) IzinSeridi(eksikIzin(ctx)) { bolum = AyarBolumu.IZIN }
            AyarGrubu.entries.forEach { g ->
                Baslik(stringResource(g.baslik))
                Kart {
                    Column {
                        AyarBolumu.entries.filter { it.grup == g && (it != AyarBolumu.FOLIO || folioVar) }.forEachIndexed { i, b ->
                            if (i > 0) Ayrac()
                            AyarBolumSatiri(b, ozet(b), secili == b) { bolum = b }
                        }
                    }
                }
            }
        }
        if (!genis) {
            key(bolum) {
                Column(Modifier.widthIn(max = 620.dp).fillMaxWidth()
                    .statusBarsPadding().verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = AltBosluk)) {
                    val seciliBolum = bolum
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (seciliBolum != null) {
                            val geri = stringResource(R.string.ayarlar_baslik)
                            Box(Modifier.size(48.dp).clip(CircleShape).background(Renk.Yuzey2)
                                .basinca(0.94f, { bolum = null }, geri), contentAlignment = Alignment.Center) {
                                Ikon("M15 5l-7 7 7 7", Renk.Metin, 22.dp, kalinlik = 2.4f)
                            }
                        }
                        Text(stringResource(seciliBolum?.baslik ?: R.string.ayarlar_baslik),
                            style = yazi(if (seciliBolum == null) 34.sp else 26.sp, 800, Renk.Metin, (-0.6).sp))
                    }
                    if (seciliBolum == null) bolumListesi(null)
                    else Column(Modifier.yuksel(120)) { bloklar(seciliBolum).forEach { it() } }
                }
            }
        } else {
            val secili = bolum ?: AyarBolumu.GELEN
            Row(Modifier.fillMaxSize().statusBarsPadding()) {
                Column(Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 28.dp)) {
                    Text(stringResource(R.string.ayarlar_baslik), style = yazi(30.sp, 800, Renk.Metin, (-0.6).sp),
                        modifier = Modifier.padding(bottom = 6.dp))
                    bolumListesi(secili)
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(Renk.Cizgi3))
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                    val ikiSutun = maxWidth >= 560.dp
                    key(secili) {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 28.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(secili.baslik), style = yazi(26.sp, 800, Renk.Metin, (-0.6).sp))
                                    ozet(secili)?.let { Text(it, style = yazi(13.sp, 550, Renk.Soluk)) }
                                }
                                if (kapat != null) Box(Modifier.size(44.dp).clip(CircleShape).background(Renk.Yuzey2)
                                    .basinca(0.94f, kapat, stringResource(R.string.kapat)), contentAlignment = Alignment.Center) {
                                    Ikon(Simge.KAPAT, Renk.Metin, 20.dp, kalinlik = 2.4f)
                                }
                            }
                            val liste = bloklar(secili)
                            if (ikiSutun && liste.size > 1) {
                                Row(Modifier.yuksel(80), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Column(Modifier.weight(1f)) { liste.filterIndexed { i, _ -> i % 2 == 0 }.forEach { it() } }
                                    Column(Modifier.weight(1f)) { liste.filterIndexed { i, _ -> i % 2 == 1 }.forEach { it() } }
                                }
                            } else Column(Modifier.yuksel(80)) { liste.forEach { it() } }
                        }
                    }
                }
            }
        }
    }
}

internal enum class AyarGrubu(val baslik: Int) {
    ARAMALAR(R.string.ayar_grup_aramalar), KISILER(R.string.ayar_grup_kisiler), GORUNUM(R.string.ayar_grup_gorunum),
    SISTEM(R.string.ayar_grup_sistem),
}

internal enum class AyarBolumu(val baslik: Int, val simge: String, val grup: AyarGrubu) {
    GELEN(R.string.gelen_arama, Simge.TELEFON, AyarGrubu.ARAMALAR),
    GORUSME(R.string.ayar_gorusme_ekrani, Simge.HOPARLOR, AyarGrubu.ARAMALAR),
    SONRASI(R.string.ayar_arama_sonrasi, Simge.SAAT, AyarGrubu.ARAMALAR),
    HATLAR(R.string.hatlar, "M7 3h7l5 5v13H7z M10 12h6 M10 16h6", AyarGrubu.ARAMALAR),
    ENGEL(R.string.engel_filtre, Simge.ENGEL, AyarGrubu.ARAMALAR),
    HESAPLAR(R.string.ayar_rehber_hesaplari, "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z M12 8a3 3 0 1 0 0 6a3 3 0 1 0 0-6z M6.5 18a6 6 0 0 1 11 0", AyarGrubu.KISILER),
    KAYIT(R.string.ayar_kisi_kaydetme, Simge.KISI_EKLE, AyarGrubu.KISILER),
    GORSELLER(R.string.ayar_gorseller, "M4 5h16v14H4z M4 15l4-4 5 5 3-3 4 4 M15 9h.01", AyarGrubu.KISILER),
    /** Bağlı uygulama: Folio müvekkil kartı (yalnız Folio yüklüyse listelenir). */
    FOLIO(R.string.folio_baslik, "M12 3v18 M5 21h14 M6 7h12 M6 7l-3 7a3 3 0 0 0 6 0z M18 7l-3 7a3 3 0 0 0 6 0z", AyarGrubu.KISILER),
    TEMA(R.string.ayar_tema_renkler, "M12 22a10 10 0 1 1 10-10c0 2.8-2.2 4-4 4h-2a2 2 0 0 0-1 3.7A2 2 0 0 1 12 22z M7.5 10.5h.01 M12 7.5h.01 M16.5 10.5h.01", AyarGrubu.GORUNUM),
    LISTE(R.string.ayar_listeler, "M8 6h13 M8 12h13 M8 18h13 M3 6h.01 M3 12h.01 M3 18h.01", AyarGrubu.GORUNUM),
    IZIN(R.string.ayar_izinler_bildirimler, "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z", AyarGrubu.SISTEM),
    DIL(R.string.ayar_dil, "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z M2 12h20 M12 2a15 15 0 0 1 0 20 M12 2a15 15 0 0 0 0 20", AyarGrubu.SISTEM),
    YEDEK(R.string.ayar_yedek, "M4 7h16v12H4z M4 7l2-3h12l2 3 M9 12h6", AyarGrubu.SISTEM),
    GUNCELLEME(R.string.ayar_guncelleme, "M12 3v12 M7 10l5 5 5-5 M5 21h14", AyarGrubu.SISTEM),
    HAKKINDA(R.string.hakkinda, "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z M12 16v-5 M12 8h.01", AyarGrubu.SISTEM),
}

@Composable
private fun AyarBolumu.renk(): Color = when (grup) {
    AyarGrubu.ARAMALAR -> Renk.Nane
    AyarGrubu.KISILER -> Color(0xFFC4B5FD)
    AyarGrubu.GORUNUM -> Renk.Mavi
    AyarGrubu.SISTEM -> if (this == AyarBolumu.IZIN) Renk.Sari else Renk.Soluk
}

/** Bölüm satırı: simge, ad, kısa özet. Geniş ekranda seçili olan vurgulu. */
@Composable
private fun AyarBolumSatiri(bolum: AyarBolumu, ozet: String?, secili: Boolean, ac: () -> Unit) {
    val baslik = stringResource(bolum.baslik)
    val renk = bolum.renk()
    Row(Modifier.fillMaxWidth().background(if (secili) Renk.Nane.copy(alpha = 0.12f) else Color.Transparent)
        .basinca(0.97f, ac, baslik).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(renk.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center) {
            Ikon(bolum.simge, renk, 19.dp, kalinlik = 1.9f)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(baslik, style = yazi(15.sp, 750, if (secili) Renk.Nane else Renk.Metin))
            if (ozet != null) Text(ozet, style = yazi(12.sp, 550, Renk.Soluk), maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        if (!secili) Ikon("M9 5l7 7-7 7", Renk.Soluk2, 16.dp, kalinlik = 2f)
    }
}

/** Eksik izin şeridi: ilk eksik izni adıyla söyler, dokununca İzinler açılır. */
@Composable
private fun IzinSeridi(e: EksikIzin?, ac: () -> Unit) {
    val sekil = RoundedCornerShape(16.dp)
    Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(sekil).background(Renk.Sari.copy(alpha = 0.12f))
        .border(1.dp, Renk.Sari.copy(alpha = 0.35f), sekil).basinca(0.97f, ac).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Ikon(Simge.UYARI, Renk.Sari, 18.dp, kalinlik = 2.2f)
        Text(stringResource(e?.metin ?: R.string.eksik_izin), style = yazi(13.sp, 700, Renk.Metin).copy(lineHeight = 17.sp),
            modifier = Modifier.weight(1f))
        Text(stringResource(R.string.duzelt), style = yazi(13.sp, 800, Renk.Sari))
    }
}

/** Ayarlar > Arama görselleri > Afiş ekranı: kişiye özel afişli gelen aramanın görünümü. Genel videoyu etkilemez. */
@Composable
private fun AfisEkraniSecimi() {
    val a = com.erkan.hat.Afisler
    Baslik(stringResource(R.string.afis_ekrani))
    Grup {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            com.erkan.hat.AfisEkrani.entries.forEach { st ->
                val secili = st == a.ekranStili
                val sekil = RoundedCornerShape(16.dp)
                Row(Modifier.fillMaxWidth().clip(sekil).background(if (secili) Renk.Yuzey2 else Renk.Yuzey)
                    .border(1.dp, if (secili) Renk.Nane else Renk.Cizgi, sekil)
                    .selectable(selected = secili, role = Role.RadioButton) { a.ekranStili = st }.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AfisEkraniKucuk(st)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(stringResource(st.ad), style = yazi(14.sp, 800))
                        Text(stringResource(st.aciklama), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
                    }
                    if (secili) Ikon(Simge.TAMAM, Renk.Nane, 18.dp, kalinlik = 3f)
                }
            }
        }
        Anahtar(stringResource(R.string.afis_rengi), stringResource(R.string.afis_rengi_aciklama), a.afisRengi) { a.afisRengi = it }
        Anahtar(stringResource(R.string.afis_yuzu_one_al), stringResource(R.string.afis_yuzu_one_al_aciklama), a.yuzuOneAl) { a.yuzuOneAl = it }
        Text(stringResource(R.string.afis_ekrani_not), style = yazi(11.5.sp, 500, Renk.Soluk).copy(lineHeight = 16.sp))
    }
}

/** Seçeneğin küçük resmi: afişli dikey ekran; kenar ışığı, adın üstünde halka ya da üstte halka. */
@Composable
private fun AfisEkraniKucuk(st: com.erkan.hat.AfisEkrani) {
    val sekil = RoundedCornerShape(10.dp)
    Box(Modifier.size(40.dp, 66.dp).clip(sekil)
        .background(Brush.linearGradient(listOf(Color(0xFFE8A66A), Color(0xFF3E8F88), Color(0xFF14212B))))
        .then(if (st == com.erkan.hat.AfisEkrani.KENAR) Modifier.border(1.5.dp, Renk.Nane, sekil) else Modifier)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xE6080E1B))))
        if (st == com.erkan.hat.AfisEkrani.KENAR) Box(Modifier.fillMaxSize().drawBehind {
            val k = 7.dp.toPx()
            drawRect(Brush.verticalGradient(listOf(Renk.Nane.copy(alpha = 0.45f), Color.Transparent), 0f, k))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Renk.Nane.copy(alpha = 0.45f)), size.height - k, size.height))
        })
        val halka = when (st) {
            com.erkan.hat.AfisEkrani.HALKA -> 33.dp to 12.dp
            com.erkan.hat.AfisEkrani.KLASIK -> 9.dp to 20.dp
            else -> null
        }
        if (halka != null) Box(Modifier.align(Alignment.TopCenter).padding(top = halka.first).size(halka.second)
            .border(1.5.dp, Color(0xFF9CC8FF), CircleShape))
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 13.dp).size(20.dp, 3.dp).clip(CircleShape).background(Color.White))
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size(28.dp, 5.dp).clip(CircleShape)
            .background(Color.White.copy(alpha = 0.3f)))
    }
}

/** Ayarlar > Arama görselleri: görsel seçilmiş kişiler afiş kutuları olarak. Dokununca önizleme, basılı tutunca kişinin sayfası. */
@Composable
private fun GorselKisileri(afisler: List<com.erkan.hat.Afis>) {
    Baslik(stringResource(R.string.gorsel_kisiler))
    Kart {
        if (afisler.isEmpty()) Text(stringResource(R.string.gorsel_kisi_yok), style = yazi(13.sp, 550, Renk.Soluk).copy(lineHeight = 18.sp),
            modifier = Modifier.padding(16.dp))
        else BoxWithConstraints(Modifier.fillMaxWidth().padding(12.dp)) {
            val sutun = ((maxWidth + 10.dp) / 106.dp).toInt().coerceIn(3, 6)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                afisler.chunked(sutun).forEach { sira ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        sira.forEach { AfisKutusu(it, Modifier.weight(1f)) }
                        repeat(sutun - sira.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    if (afisler.isNotEmpty()) Text(stringResource(R.string.afis_vitrin_ipucu), style = yazi(12.sp, 550, Renk.Soluk),
        modifier = Modifier.padding(top = 10.dp, start = 6.dp))
    val alan = remember(afisler) { com.erkan.hat.Afisler.kullanilanAlan() }
    if (alan > 0) Text(stringResource(R.string.gorsel_alan, android.text.format.Formatter.formatShortFileSize(LocalContext.current, alan)),
        style = yazi(12.sp, 550, Renk.Soluk), modifier = Modifier.padding(top = 4.dp, start = 6.dp))
}

/** Tek kişinin afiş kutusu: 9:16, kapak resmi, türü ve adı. */
@Composable
private fun AfisKutusu(a: com.erkan.hat.Afis, modifier: Modifier) {
    val ad = Telefon.kisiAdi(a.numara) ?: numaraBicimi(a.numara)
    val surum = com.erkan.hat.Afisler.surum.collectAsState().value
    val gorsel by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, a, surum) {
        value = com.erkan.hat.Afisler.gorsel(a.numara, a)?.asImageBitmap()
    }
    val tur = when (a.tur) {
        com.erkan.hat.AfisTuru.FOTO -> stringResource(R.string.afis_fotograf)
        com.erkan.hat.AfisTuru.RESIM -> stringResource(R.string.afis_resim)
        com.erkan.hat.AfisTuru.RENK -> stringResource(R.string.afis_renk)
        com.erkan.hat.AfisTuru.SLAYT -> stringResource(R.string.afis_slayt_ozet, a.adet)
        com.erkan.hat.AfisTuru.VIDEO -> stringResource(R.string.afis_video)
    }
    val sekil = RoundedCornerShape(14.dp)
    Box(modifier.aspectRatio(9f / 16f).clip(sekil).background(Renk.Yuzey2).border(1.dp, Renk.Cizgi3, sekil)
        .combinedClickable(onClickLabel = ad,
            onLongClick = { com.erkan.hat.MainActivity.acilacakKisi.value = a.numara },
            onClick = { com.erkan.hat.MainActivity.afisOnizlemesi.value = a.numara })) {
        val g = gorsel
        if (g != null) Image(g, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Avatar(ad, 48.dp, numara = a.numara) }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color(0xC8000000))))
        Row(Modifier.padding(6.dp).clip(RoundedCornerShape(7.dp)).background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (a.tur == com.erkan.hat.AfisTuru.VIDEO) Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFFEF5350)))
            Text(tur.uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]),
                style = yazi(9.sp, 800, Color.White), maxLines = 1)
        }
        Text(ad, style = yazi(12.5.sp, 800, Color.White), maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
    }
}

/** Ayarlar > Engelleme ve filtre > Sessiz saatler: saat, günler ve bu saatlerde kimlerin çalacağı. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SessizSaatAyarlari() {
    val k = com.erkan.hat.AramaKurallari
    @Suppress("UNUSED_VARIABLE") val surum = k.surum.collectAsState().value
    var secilen by remember { mutableStateOf(0) } // 0 yok, 1 başlangıç, 2 bitiş
    fun saat(dk: Int) = "%02d:%02d".format(dk / 60, dk % 60)
    Baslik(stringResource(R.string.sessiz_saatler))
    Grup {
        val simdi = k.sessizSaatte(java.time.LocalDateTime.now())
        Anahtar(stringResource(R.string.sessiz_saatler),
            if (!k.sessizSaat) stringResource(R.string.sessiz_kapali) else if (simdi) stringResource(R.string.sessiz_su_an, saat(k.sessizBitis))
            else stringResource(R.string.sessiz_araligi, saat(k.sessizBaslangic), saat(k.sessizBitis)), k.sessizSaat) { k.sessizSaat = it }
        if (k.sessizSaat) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(1 to (R.string.sessiz_baslangic to k.sessizBaslangic), 2 to (R.string.sessiz_bitis to k.sessizBitis)).forEach { (i, d) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey2).clickable { secilen = i }
                        .padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(d.first), style = yazi(11.5.sp, 600, Renk.Soluk))
                        Text(saat(d.second), style = yazi(24.sp, 800, Renk.Metin).copy(fontFeatureSettings = "tnum"))
                    }
                }
            }
            val gunAdlari = java.time.DayOfWeek.entries.map {
                it.getDisplayName(java.time.format.TextStyle.SHORT, androidx.compose.ui.platform.LocalConfiguration.current.locales[0])
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                gunAdlari.forEachIndexed { i, ad ->
                    val on = k.sessizGunler and (1 shl i) != 0
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) Renk.Nane.copy(alpha = 0.16f) else Renk.Yuzey2)
                        .clickable { k.sessizGunler = k.sessizGunler xor (1 shl i) }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(ad, style = yazi(11.5.sp, 800, if (on) Renk.Nane else Renk.Soluk), maxLines = 1)
                    }
                }
            }
            Secim(stringResource(R.string.sessiz_kimler), listOf(R.string.sessiz_onemliler, R.string.sessiz_rehber, R.string.sessiz_kimse),
                k.sessizKimler, aciklama = stringResource(R.string.sessiz_aciklama)) { k.sessizKimler = it }
        }
    }
    if (secilen != 0) {
        val ilk = if (secilen == 1) k.sessizBaslangic else k.sessizBitis
        val durum = androidx.compose.material3.rememberTimePickerState(ilk / 60, ilk % 60, is24Hour = true)
        androidx.compose.ui.window.Dialog({ secilen = 0 }) {
            Column(Modifier.clip(RoundedCornerShape(26.dp)).background(Renk.KartOpak).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                androidx.compose.material3.TimePicker(durum, colors = androidx.compose.material3.TimePickerDefaults.colors(
                    clockDialColor = Renk.Yuzey2, selectorColor = Renk.Nane, timeSelectorSelectedContainerColor = Renk.Nane.copy(alpha = 0.2f),
                    timeSelectorSelectedContentColor = Renk.Nane, timeSelectorUnselectedContainerColor = Renk.Yuzey2,
                    timeSelectorUnselectedContentColor = Renk.Metin, clockDialSelectedContentColor = Renk.NaneKoyu,
                    clockDialUnselectedContentColor = Renk.Metin))
                Dugme(stringResource(R.string.tamam)) {
                    val dk = durum.hour * 60 + durum.minute
                    if (secilen == 1) k.sessizBaslangic = dk else k.sessizBitis = dk
                    secilen = 0
                }
            }
        }
    }
}

/** Ayarlar > Engelleme ve filtre: kimler çalsın ve ön ek kuralları. */
@Composable
private fun KuralAyarlari() {
    val kurallar = com.erkan.hat.AramaKurallari
    val surum = kurallar.surum.collectAsState().value
    val eylemler = listOf(R.string.eylem_calsin, R.string.eylem_sessiz, R.string.eylem_reddet)
    Baslik(stringResource(R.string.kimler_calsin))
    Grup {
        Secim(stringResource(R.string.kural_gizli), eylemler, kurallar.gizli.ordinal) { kurallar.gizli = com.erkan.hat.AramaKurallari.Eylem.entries[it] }
        Secim(stringResource(R.string.kural_rehbersiz), eylemler, kurallar.rehberdeYok.ordinal) {
            kurallar.rehberdeYok = com.erkan.hat.AramaKurallari.Eylem.entries[it]
        }
        Anahtar(stringResource(R.string.kural_tekrar), stringResource(R.string.kural_tekrar_aciklama), kurallar.tekrarGecsin) { kurallar.tekrarGecsin = it }
        Text(stringResource(R.string.kural_aciklama), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
    }
    Baslik(stringResource(R.string.onek_baslik))
    Grup {
        val l = kurallar.onekler
        var ekleniyor by remember { mutableStateOf(false) }
        var metin by remember { mutableStateOf("") }
        var eylem by remember { mutableStateOf(com.erkan.hat.AramaKurallari.Eylem.SESSIZ) }
        if (l.isEmpty() && !ekleniyor) Text(stringResource(R.string.onek_bos), style = yazi(13.sp, 600, Renk.Soluk))
        l.forEach { k ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(k.onek, style = yazi(15.sp, 800, Renk.Metin).copy(fontFeatureSettings = "tnum"), modifier = Modifier.weight(1f))
                Text(stringResource(if (k.eylem == com.erkan.hat.AramaKurallari.Eylem.REDDET) R.string.eylem_reddet else R.string.eylem_sessiz),
                    style = yazi(13.sp, 750, Renk.Nane), modifier = Modifier.clip(RoundedCornerShape(12.dp)).basinca(0.95f, {
                        kurallar.onEkEkle(k.onek, if (k.eylem == com.erkan.hat.AramaKurallari.Eylem.REDDET)
                            com.erkan.hat.AramaKurallari.Eylem.SESSIZ else com.erkan.hat.AramaKurallari.Eylem.REDDET)
                    }).padding(horizontal = 10.dp, vertical = 6.dp))
                Text(stringResource(R.string.sil), style = yazi(13.sp, 750, Renk.KirmiziAcik),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).basinca(0.95f, { kurallar.onEkSil(k.onek) })
                        .padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
        if (ekleniyor) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Yuzey2).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    if (metin.isEmpty()) Text(stringResource(R.string.onek_ipucu), style = yazi(14.sp, 500, Renk.Soluk))
                    androidx.compose.foundation.text.BasicTextField(metin, { metin = it.take(12) }, singleLine = true,
                        textStyle = yazi(15.sp, 700, Renk.Metin), cursorBrush = androidx.compose.ui.graphics.SolidColor(Renk.Nane),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth())
                }
                Text(stringResource(if (eylem == com.erkan.hat.AramaKurallari.Eylem.REDDET) R.string.eylem_reddet else R.string.eylem_sessiz),
                    style = yazi(13.sp, 750, Renk.Nane), modifier = Modifier.clip(RoundedCornerShape(12.dp)).basinca(0.95f, {
                        eylem = if (eylem == com.erkan.hat.AramaKurallari.Eylem.REDDET) com.erkan.hat.AramaKurallari.Eylem.SESSIZ
                            else com.erkan.hat.AramaKurallari.Eylem.REDDET
                    }).padding(horizontal = 8.dp, vertical = 6.dp))
                val onek = kurallar.onEkDuzelt(metin)
                Text(stringResource(R.string.kaydet), style = yazi(13.sp, 800, if (onek != null) Renk.Nane else Renk.Soluk2),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).basinca(0.95f, {
                        if (onek != null) { kurallar.onEkEkle(onek, eylem); ekleniyor = false; metin = "" }
                    }).padding(horizontal = 8.dp, vertical = 6.dp))
            }
        } else Text("＋ " + stringResource(R.string.onek_ekle), style = yazi(14.sp, 750, Renk.Nane),
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).basinca(0.96f, { ekleniyor = true; metin = "" }).padding(vertical = 6.dp))
    }
}

/** Spam: Hat'ta işaretlenenler ve Android'in "arayan kimliği ve spam" uygulaması (Samsung, Truecaller…). */
@Composable
private fun SpamAyarlari() {
    val ctx = LocalContext.current
    val kurallar = com.erkan.hat.AramaKurallari
    val surum = kurallar.surum.collectAsState().value
    val gecmis by Telefon.gecmis.collectAsState()
    val sonEngelleyen = remember(gecmis) { gecmis.firstOrNull { it.engelleyen != null && it.engelleyen != ctx.getString(R.string.app_name) }?.engelleyen }
    Baslik(stringResource(R.string.spam_etiket))
    Grup {
        val sayi = remember(surum) { kurallar.spamSayisi() }
        if (sayi > 0) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.spam_sayisi, sayi), style = yazi(14.sp, 700, Renk.Metin), modifier = Modifier.weight(1f))
            Text(stringResource(R.string.spam_temizle), style = yazi(13.sp, 750, Renk.KirmiziAcik),
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).basinca(0.95f, { kurallar.spamTemizle() }).padding(8.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(R.string.spam_uygulamasi), style = yazi(14.sp, 700, Renk.Metin))
            Text(stringResource(R.string.spam_uygulamasi_aciklama), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
            if (sonEngelleyen != null) Text(stringResource(R.string.spam_son_engelleyen, sonEngelleyen), style = yazi(12.sp, 650, Renk.Nane))
        }
        Dugme(stringResource(R.string.spam_uygulamasi_sec), ikincil = true) { ac(ctx, Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
    }
}

/** Ayarlar > Engelleme ve filtre > Engellenen numaralar (Android'in ortak listesi). */
@Composable
private fun EngelliListesi() {
    val engelli by Telefon.engelli.collectAsState()
    Kart {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            if (engelli.isEmpty()) Text(stringResource(R.string.engelli_yok), style = yazi(14.sp, 600, Renk.Soluk),
                modifier = Modifier.padding(vertical = 10.dp))
            engelli.forEachIndexed { i, n ->
                if (i > 0) Ayrac()
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(Telefon.kisiAdi(n) ?: numaraBicimi(n), style = yazi(15.sp, 700))
                        Text(numaraBicimi(n), style = yazi(12.sp, 600, Renk.Soluk))
                    }
                    Text(stringResource(R.string.engeli_kaldir), style = yazi(13.sp, 800, Renk.Nane),
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).basinca(0.94f, { Telefon.engelDegistir(n) })
                            .padding(horizontal = 10.dp, vertical = 8.dp))
                }
            }
        }
    }
}

/** Ayarlar > Tema ve renkler: arka plan, koyuluk, bulanıklık. */
@Composable
private fun ArkaPlanAyarlari() {
    Baslik(stringResource(R.string.arka_plan))
    Grup {
        Secim(stringResource(R.string.arka_plan_sec),
            listOf(R.string.arka_duz, R.string.arka_duvar, R.string.arka_bulanik, R.string.arka_mica),
            Gorunum.arkaPlan.ordinal) { Gorunum.arkaPlan = ArkaPlan.entries[it] }
        Text(stringResource(when (Gorunum.arkaPlan) {
            ArkaPlan.DUZ -> R.string.arka_duz_aciklama
            ArkaPlan.DUVAR -> R.string.arka_duvar_aciklama
            ArkaPlan.BULANIK -> R.string.arka_bulanik_aciklama
            ArkaPlan.MICA -> R.string.arka_mica_aciklama
        }), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
        if (Gorunum.arkaPlan != ArkaPlan.DUZ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.koyuluk), style = yazi(14.sp, 700, Renk.Metin), modifier = Modifier.weight(1f))
                    Text("%${Gorunum.koyuluk}", style = yazi(13.sp, 800, Renk.Nane))
                }
                androidx.compose.material3.Slider(Gorunum.koyuluk.toFloat(), { Gorunum.koyuluk = it.toInt() },
                    valueRange = KOYULUK_EN_AZ.toFloat()..KOYULUK_EN_COK.toFloat(),
                    colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Renk.Metin,
                        activeTrackColor = Renk.Nane, inactiveTrackColor = Renk.Yuzey2))
                Text(stringResource(R.string.koyuluk_aciklama, KOYULUK_EN_AZ), style = yazi(12.sp, 500, Renk.Soluk))
            }
        }
        if (Gorunum.arkaPlan == ArkaPlan.BULANIK) {
            Secim(stringResource(R.string.bulaniklik), listOf(R.string.hafif, R.string.orta, R.string.yogun),
                Gorunum.bulaniklik) { Gorunum.bulaniklik = it }
            if (!Gorunum.bulaniklikDestekli.value) Text(stringResource(R.string.bulaniklik_kapali),
                style = yazi(12.sp, 600, Renk.Sari).copy(lineHeight = 17.sp))
        }
    }
}

@Composable
private fun GelenTemaSecimi(onizle: (GelenArka, GelenCevaplama) -> Unit) {
    val uygulanan = Gorunum.gelenArka
    var secim by rememberSaveable(uygulanan) { mutableStateOf(uygulanan) }
    val kayitliCevaplama = Gorunum.gelenCevaplama(secim)
    var cevaplama by rememberSaveable(secim, kayitliCevaplama) { mutableStateOf(kayitliCevaplama) }
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GelenArka.entries.forEach { tema ->
            val secili = tema == secim
            val sekil = RoundedCornerShape(16.dp)
            Row(Modifier.fillMaxWidth().clip(sekil).background(if (secili) Renk.Yuzey2 else Renk.Yuzey)
                .border(1.dp, if (secili) Renk.Nane else Renk.Cizgi, sekil)
                .selectable(selected = secili, role = Role.RadioButton) { secim = tema }.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp).clip(RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                    GelenTemaZemini(tema, Renk.Nane, hareketli = false, foto = null, modifier = Modifier.fillMaxSize())
                    val simge = if (tema == GelenArka.FOTO) Simge.KISI_DOLU else Simge.TELEFON
                    Ikon(simge, Color(0xFFEAF4FF), 19.dp, dolu = true)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(stringResource(tema.ad), style = yazi(14.sp, 800))
                    Text(stringResource(tema.aciklama), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
                    if (tema == uygulanan) Text(stringResource(R.string.gelen_tema_etkin), style = yazi(11.sp, 800, Renk.Nane))
                }
                if (secili) Ikon(Simge.TAMAM, Renk.Nane, 18.dp, kalinlik = 3f)
            }
        }
    }
    Secim(stringResource(R.string.secim_cevaplama), GelenCevaplama.entries.map { it.ad }, cevaplama.ordinal) {
        cevaplama = GelenCevaplama.entries[it]
    }
    Dugme(stringResource(R.string.onizle), ikincil = true) { onizle(secim, cevaplama) }
    Dugme(stringResource(R.string.gelen_tema_uygula), etkin = secim != uygulanan || cevaplama != kayitliCevaplama) {
        Gorunum.gelenTemasiniUygula(secim, cevaplama)
    }
}

@Composable
private fun ListeAyarlari() {
    var tur by rememberSaveable { mutableStateOf(ListeTuru.REHBER) }
    val gorunum = Gorunum.liste(tur)
    Baslik(stringResource(R.string.liste_duzeni))
    Kart {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Secim(stringResource(R.string.liste_sec), ListeTuru.entries.map { it.baslik }, tur.ordinal) {
                tur = ListeTuru.entries[it]
            }
            Secim(stringResource(R.string.liste_font), ListeFontu.entries.map { it.baslik }, gorunum.font.ordinal) {
                Gorunum.listeGuncelle(tur, gorunum.copy(font = ListeFontu.entries[it]))
            }
            Secim(stringResource(R.string.liste_boyut), ListeBoyutu.entries.map { it.baslik }, gorunum.boyut.ordinal) {
                Gorunum.listeGuncelle(tur, gorunum.copy(boyut = ListeBoyutu.entries[it]))
            }
            Secim(stringResource(R.string.liste_yogunluk), ListeYogunlugu.entries.map { it.baslik }, gorunum.yogunluk.ordinal) {
                Gorunum.listeGuncelle(tur, gorunum.copy(yogunluk = ListeYogunlugu.entries[it]))
            }
            Column(Modifier.fillMaxWidth().clip(Yuvarlak16).background(Renk.Yuzey2)
                .padding(horizontal = 14.dp, vertical = gorunum.dikeyBosluk)) {
                Text(stringResource(R.string.liste_ornek_ad), style = gorunum.adStili())
                Text(if (tur == ListeTuru.REHBER) numaraBicimi("05550000000") else stringResource(R.string.cevapsiz),
                    style = gorunum.ayrintiStili())
            }
        }
    }
}

/** Temanın küçük önizlemesi: zemin, yüzey şeridi ve vurgu noktası; altında adı. */
@Composable
private fun TemaKutusu(i: Int, secili: Boolean, sec: () -> Unit) {
    val t = Temalar[i]
    val ad = stringResource(t.ad)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.basinca(0.94f, sec, ad)) {
        Box(
            Modifier.size(72.dp, 92.dp).clip(Yuvarlak16).background(t.zemin)
                .border(if (secili) 2.dp else 1.dp, if (secili) t.vurgu else Renk.Cizgi, Yuvarlak16)
        ) {
            Box(Modifier.padding(top = 14.dp).size(24.dp).align(Alignment.TopCenter).clip(CircleShape).background(t.vurgu))
            Box(Modifier.padding(top = 46.dp, start = 10.dp, end = 10.dp).fillMaxWidth().height(8.dp)
                .clip(RoundedCornerShape(4.dp)).background(t.metin.copy(alpha = 0.8f)))
            Box(Modifier.padding(top = 60.dp, start = 10.dp, end = 22.dp).fillMaxWidth().height(6.dp)
                .clip(RoundedCornerShape(3.dp)).background(t.soluk.copy(alpha = 0.6f)))
            Box(Modifier.align(Alignment.BottomCenter).padding(10.dp).fillMaxWidth().height(10.dp)
                .clip(RoundedCornerShape(5.dp)).background(t.yuzey2))
            if (secili) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp).clip(CircleShape).background(t.vurgu),
                contentAlignment = Alignment.Center) { Ikon(Simge.TAMAM, t.vurguKoyu, 12.dp, kalinlik = 3f) }
        }
        Text(ad, style = yazi(12.sp, 700, if (secili) Renk.Metin else Renk.Soluk))
    }
}

/** Vurgu rengi dairesi; ilki temanın kendi rengi (yarısı tema vurgusu, yarısı zemin). */
@Composable
private fun VurguKutusu(i: Int, secili: Boolean, sec: () -> Unit) {
    val renk = if (i == 0) Gorunum.renk.vurgu else VurguRenkleri[i]
    val ad = if (i == 0) stringResource(R.string.vurgu_tema) else "#" + Integer.toHexString(renk.toArgb()).takeLast(6)
    Box(
        Modifier.size(46.dp).clip(CircleShape).border(2.dp, if (secili) Renk.Metin else Color.Transparent, CircleShape)
            .padding(5.dp).clip(CircleShape).background(renk).basinca(0.9f, sec, ad),
        contentAlignment = Alignment.Center
    ) {
        if (i == 0) Text("T", style = yazi(14.sp, 900, Gorunum.renk.vurguKoyu))
        else if (secili) Ikon(Simge.TAMAM, androidx.compose.ui.graphics.lerp(renk, Color.Black, 0.85f), 18.dp, kalinlik = 3f)
    }
}

/**
 * Tek seçim. Üç ya da daha az seçenek: başlığın altında küçük yan yana düğmeler. Daha fazlası: başlığın sağında
 * seçili değer, dokununca açılan liste.
 */
@Composable
private fun Secim(baslik: String, secenekler: List<Int>, secili: Int, aciklama: String? = null, sec: (Int) -> Unit) {
    if (secenekler.size > 3) {
        var acik by remember { mutableStateOf(false) }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.DropdownList) { acik = true }
                .heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(baslik, style = yazi(14.sp, 700, Renk.Metin), modifier = Modifier.weight(1f).padding(end = 10.dp))
                Box {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(secenekler[secili.coerceIn(secenekler.indices)]), style = yazi(13.sp, 750, Renk.Nane))
                        Ikon("M8 9l4-4 4 4 M8 15l4 4 4-4", Renk.Soluk, 15.dp, kalinlik = 2f)
                    }
                    androidx.compose.material3.DropdownMenu(acik, { acik = false }, containerColor = Renk.Yuzey2) {
                        secenekler.forEachIndexed { i, r ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(r), style = yazi(14.sp, if (i == secili) 800 else 600,
                                    if (i == secili) Renk.Nane else Renk.Metin)) },
                                onClick = { acik = false; sec(i) })
                        }
                    }
                }
            }
            if (aciklama != null) Text(aciklama, style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(baslik, style = yazi(14.sp, 700, Renk.Metin))
        Row(
            Modifier.fillMaxWidth().selectableGroup().clip(RoundedCornerShape(13.dp)).background(Renk.Yuzey)
                .border(1.dp, Renk.Cizgi2, RoundedCornerShape(13.dp)).padding(3.dp)
        ) {
            secenekler.forEachIndexed { i, r ->
                val on = i == secili
                val ad = stringResource(r)
                val zemin by animateColorAsState(if (on) Renk.Nane.copy(alpha = 0.16f) else Color.Transparent, label = "sz")
                Box(
                    Modifier.weight(1f).heightIn(min = 38.dp).clip(RoundedCornerShape(10.dp)).background(zemin)
                        .selectable(selected = on, role = Role.RadioButton, onClick = { sec(i) })
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) { Text(ad, style = yazi(12.5.sp, 800, if (on) Renk.Nane else Renk.Metin2), textAlign = TextAlign.Center) }
            }
        }
        if (aciklama != null) Text(aciklama, style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
    }
}

/** Açık/kapalı ayarı: solda ad ve açıklama, sağda anahtar. Satırın tamamı dokunulabilir. */
@Composable
internal fun Anahtar(baslik: String, aciklama: String?, acik: Boolean, degis: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .toggleable(acik, role = Role.Switch, onValueChange = degis).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(baslik, style = yazi(14.sp, 700, Renk.Metin))
            if (aciklama != null) Text(aciklama, style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
        }
        AnahtarGorseli(acik)
    }
}

@Composable
internal fun AnahtarGorseli(acik: Boolean) {
    val zemin by animateColorAsState(if (acik) Renk.Nane else Renk.Yuzey2, label = "anahtar")
    val kayma by androidx.compose.animation.core.animateDpAsState(if (acik) 20.dp else 0.dp, label = "kayma")
    Box(Modifier.size(46.dp, 26.dp).clip(RoundedCornerShape(13.dp)).background(zemin).padding(3.dp)) {
        Box(Modifier.offset(x = kayma).size(20.dp).clip(CircleShape).background(if (acik) Renk.NaneKoyu else Renk.Soluk))
    }
}

/** Ayar grubu: başlığın altındaki kart, içindeki ayarlar alt alta. */
@Composable
private fun Grup(icerik: @Composable () -> Unit) {
    Kart {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { icerik() }
    }
}

/** İzin satırlarının kartı (satırlar kendi boşluğunu taşır). */
@Composable
private fun IzinGrubu(icerik: @Composable () -> Unit) {
    Kart { Column { icerik() } }
}

private fun ac(c: Context, i: Intent) {
    runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
        c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun Baslik(t: String) = Text(t.uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]),
    style = yazi(11.5.sp, 800, Renk.Nane, 1.3.sp), modifier = Modifier.padding(top = 20.dp, bottom = 8.dp, start = 6.dp))

@Composable
private fun Kart(modifier: Modifier = Modifier, icerik: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak22)) { icerik() }
}

@Composable
private fun Ayrac() = Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi3))

@Composable
private fun Dugme(ad: String, ikincil: Boolean = false, etkin: Boolean = true, tikla: () -> Unit) {
    val zemin = when { !etkin -> Renk.Yuzey2; ikincil -> Renk.Yuzey2; else -> Renk.Nane }
    val yaziRengi = when { !etkin -> Renk.Soluk2; ikincil -> Renk.Metin; else -> Renk.NaneKoyu }
    Box(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(zemin)
            .then(if (ikincil || !etkin) Modifier.border(1.dp, Renk.Cizgi, RoundedCornerShape(25.dp)) else Modifier)
            .basinca(0.96f, { if (etkin) tikla() }, ad),
        contentAlignment = Alignment.Center
    ) { Text(ad, style = yazi(15.sp, 800, yaziRengi)) }
}

@Composable
private fun IzinSatiri(ad: String, neden: String, verildi: Boolean?, iste: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(ad, style = yazi(14.sp, 700))
            Text(neden, style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
        }
        if (verildi == true) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(17.dp)).background(Renk.Nane.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Ikon(Simge.TAMAM, Renk.Nane, 18.dp, kalinlik = 2.6f)
            }
        } else {
            Box(
                Modifier.height(34.dp).clip(RoundedCornerShape(17.dp))
                    .background(if (verildi == false) Renk.Nane else Renk.Yuzey2)
                    .then(if (verildi == null) Modifier.border(1.dp, Renk.Cizgi, RoundedCornerShape(17.dp)) else Modifier)
                    .basinca(0.94f, iste, ad).padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(if (verildi == null) R.string.ayari_ac else R.string.izin_ver),
                    style = yazi(13.sp, 800, if (verildi == false) Renk.NaneKoyu else Renk.Metin))
            }
        }
    }
}

/** "Duvar kağıdından": açıkken vurgu rengi duvar kağıdından alınır; sağda alınan renk ve anahtar. */
@Composable
private fun DuvarVurgusuSatiri() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { Gorunum.duvarRenginiOku(ctx) }
    val acik = Gorunum.duvarVurgu
    val duvar = Gorunum.duvarRengi
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).basinca(0.98f, {
        Gorunum.duvarRenginiOku(ctx); Gorunum.duvarVurgu = !acik
    }).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.duvardan), style = yazi(15.sp, 600, Renk.Metin))
            Text(stringResource(if (duvar == null) R.string.duvardan_yok else R.string.duvardan_aciklama),
                style = yazi(12.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 2.dp))
        }
        if (duvar != null) Box(Modifier.padding(end = 12.dp).size(26.dp).clip(CircleShape).background(duvar))
        AnahtarGorseli(acik)
    }
}

/** Ayarlar > Hatlar: SIM / eSIM listesi ve renkleri, giden arama tercihi, kişiye özel hat, eSIM yönetimi. */
@Composable
private fun HatAyarlari() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { com.erkan.hat.Hatlar.yenile() }
    val hatlar by com.erkan.hat.Hatlar.liste.collectAsState()
    var giden by remember { mutableStateOf(com.erkan.hat.Hatlar.giden) }
    var kisiye by remember { mutableStateOf(com.erkan.hat.Hatlar.kisiyeOzel) }
    var renkAcik by remember { mutableStateOf<String?>(null) }

    Baslik(stringResource(R.string.sim_kartlar))
    Kart {
        Column {
            if (hatlar.isEmpty()) Text(stringResource(R.string.hat_yok), style = yazi(14.sp, 500, Renk.Soluk), modifier = Modifier.padding(16.dp))
            hatlar.forEachIndexed { i, h ->
                if (i > 0) Ayrac()
                Row(Modifier.fillMaxWidth().clickable { renkAcik = if (renkAcik == h.kimlik) null else h.kimlik }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HatNumarasi(h, boyut = 34.dp)
                    Column(Modifier.weight(1f)) {
                        Text(h.ad, style = yazi(15.sp, 700, Renk.Metin))
                        Text(listOfNotNull(numaraBicimi(h.numara).takeIf { h.numara.isNotBlank() },
                            stringResource(if (h.esim) R.string.esim else R.string.fiziksel_sim)).joinToString(" · "),
                            style = yazi(12.5.sp, 500, Renk.Soluk))
                    }
                    Box(Modifier.size(22.dp).clip(CircleShape).background(Color(h.renk)))
                }
                if (renkAcik == h.kimlik) Row(Modifier.fillMaxWidth().padding(start = 62.dp, end = 16.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.erkan.hat.Hatlar.Renkler.forEach { r ->
                        Box(Modifier.size(30.dp).clip(CircleShape).background(Color(r))
                            .then(if (r == h.renk) Modifier.border(2.dp, Renk.Metin, CircleShape) else Modifier)
                            .clickable { com.erkan.hat.Hatlar.renkDegistir(h.kimlik, r) })
                    }
                }
            }
        }
    }
    if (hatlar.size >= 2) {
        Baslik(stringResource(R.string.giden_aramalar))
        Kart {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Secim(stringResource(R.string.giden_hat), listOf(R.string.giden_sistem, R.string.giden_sor, R.string.giden_sim1,
                    R.string.giden_sim2, R.string.giden_son), giden.ordinal) {
                    giden = com.erkan.hat.GidenHat.entries[it]; com.erkan.hat.Hatlar.giden = giden
                }
                Anahtar(stringResource(R.string.kisiye_ozel_hat), stringResource(R.string.kisiye_ozel_hat_aciklama), kisiye) {
                    kisiye = it; com.erkan.hat.Hatlar.kisiyeOzel = it
                }
            }
        }
    }
    // Hat seçim sayfasının önizlemesi: tek hatlı cihazda örnek ikinci hatla.
    var onizle by remember { mutableStateOf(false) }
    Spacer(Modifier.height(12.dp))
    Dugme(stringResource(R.string.hat_secim_onizle), ikincil = true) { onizle = true }
    if (onizle) {
        val ornekler = if (hatlar.size >= 2) hatlar else hatlar + listOfNotNull(hatlar.firstOrNull()?.copy(kimlik = "ornek",
            sira = 2, ad = "Vodafone", numara = "05425551022", esim = true, renk = com.erkan.hat.Hatlar.Renkler[1]))
        androidx.compose.ui.window.Dialog({ onizle = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            HatSecimSayfasi("05321234567", ornekler.ifEmpty { emptyList() }, sec = { _, _ -> onizle = false }, vazgec = { onizle = false })
        }
    }
    Baslik(stringResource(R.string.esim))
    Kart {
        Row(Modifier.fillMaxWidth().clickable { com.erkan.hat.Hatlar.esimAyarlariniAc(ctx) }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Ikon(Simge.ARTI, Renk.Nane, 20.dp, kalinlik = 2.4f)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.esim_yonet), style = yazi(15.sp, 650, Renk.Metin))
                Text(stringResource(R.string.esim_aciklama), style = yazi(12.sp, 500, Renk.Soluk))
            }
        }
    }
}

/** Uzaktan test için: son çökme ve yüzer pencere gibi olayların kaydı; kopyalanıp gönderilebilir. */
@Composable
private fun HataKaydiKarti() {
    val ctx = LocalContext.current
    var surum by remember { mutableIntStateOf(0) }
    val metin = remember(surum) { com.erkan.hat.HataKaydi.metin() }
    if (metin.isBlank()) return
    Baslik(stringResource(R.string.hata_kaydi))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Renk.Kart)
        .border(1.dp, Renk.Cizgi, RoundedCornerShape(20.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(metin.takeLast(1800), style = yazi(11.sp, 500, Renk.Soluk).copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
            maxLines = 18, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.kopyala), style = yazi(13.sp, 800, Renk.NaneKoyu),
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Renk.Nane).clickable {
                    ctx.getSystemService(android.content.ClipboardManager::class.java)
                        .setPrimaryClip(android.content.ClipData.newPlainText("Hat hata kaydı", metin))
                    android.widget.Toast.makeText(ctx, R.string.kayit_kopyalandi, android.widget.Toast.LENGTH_SHORT).show()
                }.padding(horizontal = 16.dp, vertical = 9.dp))
            Text(stringResource(R.string.temizle), style = yazi(13.sp, 700, Renk.Metin),
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey2).clickable {
                    com.erkan.hat.HataKaydi.temizle(); surum++
                }.padding(horizontal = 16.dp, vertical = 9.dp))
        }
    }
}

/** Hakkında: güncellemeleri denetle ve otomatik denetimi aç/kapat. */
@Composable
private fun GuncellemeAyari() {
    val durum by com.erkan.hat.Guncelleme.durum.collectAsState()
    var otomatik by remember { mutableStateOf(com.erkan.hat.Guncelleme.otomatik) }
    Spacer(Modifier.height(14.dp))
    Column(Modifier.fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart)
        .border(1.dp, Renk.Cizgi3, Yuvarlak22).padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.guncelleme_baslik), style = yazi(14.sp, 800, Renk.Metin))
                Text(stringResource(when (durum) {
                    is com.erkan.hat.Guncelleme.Durum.Denetleniyor -> R.string.guncelleme_denetleniyor
                    is com.erkan.hat.Guncelleme.Durum.Guncel -> R.string.guncelleme_guncel
                    is com.erkan.hat.Guncelleme.Durum.Var -> R.string.guncelleme_hazir
                    is com.erkan.hat.Guncelleme.Durum.Indiriliyor -> R.string.guncelleme_indiriliyor
                    is com.erkan.hat.Guncelleme.Durum.Kuruluyor -> R.string.guncelleme_kuruluyor
                    is com.erkan.hat.Guncelleme.Durum.Hata -> R.string.guncelleme_hata
                    else -> R.string.guncelleme_denetlenmedi
                }), style = yazi(12.sp, 500, Renk.Soluk))
            }
            Text(stringResource(if (durum is com.erkan.hat.Guncelleme.Durum.Var) R.string.guncelle else R.string.guncelleme_denetle),
                style = yazi(13.sp, 800, Renk.NaneKoyu),
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Renk.Nane).clickable {
                    if (durum is com.erkan.hat.Guncelleme.Durum.Var) GuncellemeSayfasiAcik.value = true
                    else { com.erkan.hat.Guncelleme.denetle(); GuncellemeSayfasiAcik.value = true }
                }.padding(horizontal = 16.dp, vertical = 9.dp))
        }
        Anahtar(stringResource(R.string.guncelleme_otomatik), null, otomatik) {
            otomatik = it; com.erkan.hat.Guncelleme.otomatik = it
        }
    }
}

/** Ayarlar > Hakkında: uygulama, sürüm, geliştiren, haklar. */
@Composable
private fun Hakkinda(surum: String, guncelleme: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // Simgenin iki katmanı: nane zemin (başlatıcıdaki gibi, burada daire) ve ön katman. Daire görünür alanın
        // boyunda: 108'lik tuvalin ortadaki 72'si.
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(112.dp * 72f / 108f).clip(CircleShape), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.ic_arka), null,
                    Modifier.requiredSize(112.dp))
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.ic_on), null,
                    Modifier.requiredSize(112.dp))
            }
        }
        Text(stringResource(R.string.app_name), style = yazi(26.sp, 800))
        Text(stringResource(R.string.surum, surum) + " · " + com.erkan.hat.BuildConfig.DERLEME,
            style = yazi(13.5.sp, 550, Renk.Soluk), modifier = Modifier.padding(top = 4.dp))
        Text(stringResource(R.string.hakkinda_ucretsiz), style = yazi(13.sp, 750, Renk.Nane),
            modifier = Modifier.padding(top = 14.dp).clip(RoundedCornerShape(20.dp)).background(Renk.Nane.copy(alpha = 0.13f))
                .padding(horizontal = 14.dp, vertical = 6.dp))
    }
    Spacer(Modifier.height(18.dp))
    Kart {
        Column {
            HakkindaSatiri(stringResource(R.string.hakkinda_gelistiren), "Erkan Öz")
            Ayrac()
            HakkindaSatiri(stringResource(R.string.hakkinda_parcasi), "LifeOS")
            Ayrac()
            HakkindaSatiri(stringResource(R.string.hakkinda_web), "lifeos.com.tr ↗", Renk.Nane) {
                ac(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://lifeos.com.tr")))
            }
            Ayrac()
            HakkindaSatiri(stringResource(R.string.hakkinda_denetle), "›", Renk.Nane, guncelleme)
        }
    }
    Text(stringResource(R.string.hakkinda_haklar), style = yazi(12.5.sp, 550, Renk.Soluk).copy(lineHeight = 19.sp),
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 16.dp))
    Text(stringResource(R.string.hakkinda_telif, java.time.Year.now().value.coerceAtLeast(2026).let { if (it == 2026) "2026" else "2026–$it" }),
        style = yazi(12.sp, 600, Renk.Soluk2), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
}

@Composable
private fun HakkindaSatiri(ad: String, deger: String, renk: Color = Renk.Soluk, tikla: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().let { if (tikla != null) it.clickable(onClick = tikla) else it }
        .padding(horizontal = 18.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(ad, style = yazi(15.sp, 600), modifier = Modifier.weight(1f))
        Text(deger, style = yazi(14.sp, 600, renk))
    }
}

/**
 * Ayarlar > Arama görselleri > Genel video: kendine özel görseli olmayan herkes arayınca oynar.
 * Seçilince kişi sayfasındakiyle aynı düzenleyici açılır (bölüm, kapak karesi, animasyon).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun GenelVideo() {
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    val G = com.erkan.hat.Afisler.GENEL
    val surum by com.erkan.hat.Afisler.surum.collectAsState()
    val afis = remember(surum) { com.erkan.hat.Afisler.genel() }
    var duzenle by remember { mutableStateOf(false) }
    val kapak by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, afis, surum) {
        value = afis?.let { com.erkan.hat.Afisler.gorsel(G, it)?.asImageBitmap() }
    }
    val bilgi by androidx.compose.runtime.produceState<com.erkan.hat.VideoBilgisi?>(null, afis, surum) {
        value = afis?.let { com.erkan.hat.Afisler.videoBilgisi(G) }
    }
    val videoSec = rememberVideoSecici { uri ->
        kapsam.launch {
            if (com.erkan.hat.Afisler.videoKaydet(G, uri)) {
                com.erkan.hat.Afisler.yaz(G, com.erkan.hat.Afis(com.erkan.hat.AfisTuru.VIDEO, tema = afis?.tema, videoAdi = dosyaAdi(ctx, uri)))
                duzenle = true
            } else android.widget.Toast.makeText(ctx, R.string.afis_video_hata, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    val arayan = stringResource(R.string.afis_arayan)

    Baslik(stringResource(R.string.genel_video))
    Kart {
        Column {
            if (afis == null) Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.genel_video_aciklama), style = yazi(13.sp, 500, Renk.Soluk).copy(lineHeight = 19.sp))
                Dugme(stringResource(R.string.genel_video_sec)) { videoSec() }
            } else Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AfisOnizleme(arayan, "", kapak, Modifier.size(92.dp, 164.dp), kucuk = false,
                    video = com.erkan.hat.Afisler.videoDosyasi(G).takeIf { it.exists() }, baslangicMs = afis.baslangicMs)
                Column(Modifier.weight(1f).height(164.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(afis.videoAdi.ifBlank { stringResource(R.string.afis_video) }, style = yazi(15.sp, 750, Renk.Metin), maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    bilgi?.let { b ->
                        Text(listOf(sureYazisi(b.sureMs), android.text.format.Formatter.formatShortFileSize(ctx, b.boyut),
                            sureYazisi(afis.baslangicMs) + "–" + sureYazisi(minOf(b.sureMs, afis.baslangicMs + com.erkan.hat.Afisler.VIDEO_SURE_MS)))
                            .joinToString(" · "), style = yazi(12.sp, 550, Renk.Soluk))
                    }
                    Text(stringResource(R.string.genel_video_aciklama), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text(stringResource(R.string.duzenle), style = yazi(13.sp, 750, Renk.Nane),
                            modifier = Modifier.clickable { duzenle = true }.padding(vertical = 4.dp))
                        Text(stringResource(R.string.kaldir), style = yazi(13.sp, 750, Renk.KirmiziAcik),
                            modifier = Modifier.clickable { com.erkan.hat.Afisler.yaz(G, null) }.padding(vertical = 4.dp))
                    }
                }
            }
            Ayrac()
            Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Anahtar(stringResource(R.string.genel_video_kayitsiz), stringResource(R.string.genel_video_kayitsiz_aciklama),
                    com.erkan.hat.Afisler.genelKayitsiz) { com.erkan.hat.Afisler.genelKayitsiz = it }
            }
        }
    }

    if (duzenle && afis != null) androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = { duzenle = false },
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Renk.KartOpak, contentColor = Renk.Metin,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            Text(stringResource(R.string.genel_video), style = yazi(18.sp, 800, Renk.Metin))
            Text(stringResource(R.string.genel_video_herkes), style = yazi(13.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 2.dp))
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                AfisOnizleme(arayan, "", kapak, Modifier.size(112.dp, 202.dp), kucuk = false,
                    video = com.erkan.hat.Afisler.videoDosyasi(G).takeIf { it.exists() }, baslangicMs = afis.baslangicMs)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoKarti(afis.videoAdi, bilgi, videoSec)
                    Text(stringResource(R.string.afis_animasyon), style = yazi(12.sp, 600, Renk.Soluk), modifier = Modifier.padding(top = 6.dp))
                    AfisCipleri(buildList {
                        add(Triple(stringResource(R.string.varsayilan), afis.tema == null) { com.erkan.hat.Afisler.yaz(G, afis.copy(tema = null)) })
                        GelenArka.entries.filter { it != GelenArka.FOTO }.forEach { t ->
                            add(Triple(stringResource(t.ad), afis.tema == t) { com.erkan.hat.Afisler.yaz(G, afis.copy(tema = t)) })
                        }
                    })
                }
            }
            bilgi?.takeIf { it.sureMs > 0 }?.let { b -> VideoSecimleri(G, afis, b) { com.erkan.hat.Afisler.yaz(G, it) } }
            Row(Modifier.padding(top = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp)).background(Renk.Yuzey2)
                    .clickable { com.erkan.hat.Afisler.yaz(G, null); duzenle = false }, contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.kaldir), style = yazi(14.5.sp, 700, Renk.KirmiziAcik))
                }
                Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp)).background(Renk.Nane)
                    .clickable { duzenle = false }, contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.tamam), style = yazi(14.5.sp, 800, Renk.NaneKoyu))
                }
            }
        }
    }
}

/** Dilin kendi dilindeki adı, baş harfi büyük: "Türkçe", "English". */
private fun dilAdi(l: java.util.Locale): String = l.getDisplayLanguage(l).replaceFirstChar { it.titlecase(l) }

@Composable
private fun dilOzeti(): String {
    val ctx = LocalContext.current
    return when (com.erkan.hat.Dil.secim) {
        com.erkan.hat.Dil.Secim.TELEFON -> stringResource(R.string.dil_telefon) + " · " + dilAdi(com.erkan.hat.Dil.telefonDili(ctx))
        com.erkan.hat.Dil.Secim.TR -> "Türkçe"
        com.erkan.hat.Dil.Secim.EN -> "English"
    }
}

/** Ayarlar > Dil: telefonun dili, Türkçe ya da English. Seçince uygulama hemen o dile geçer. */
@Composable
private fun DilSecimi() {
    val ctx = LocalContext.current
    val secili = com.erkan.hat.Dil.secim
    Baslik(stringResource(R.string.dil_uygulama))
    Kart {
        Column(Modifier.selectableGroup()) {
            listOf(
                Triple(com.erkan.hat.Dil.Secim.TELEFON, stringResource(R.string.dil_telefon),
                    stringResource(R.string.dil_su_an, dilAdi(com.erkan.hat.Dil.telefonDili(ctx)))),
                Triple(com.erkan.hat.Dil.Secim.TR, "Türkçe", null),
                Triple(com.erkan.hat.Dil.Secim.EN, "English", null),
            ).forEachIndexed { i, (s, ad, alt) ->
                if (i > 0) Ayrac()
                Row(Modifier.fillMaxWidth().selectable(secili == s, role = Role.RadioButton) { com.erkan.hat.Dil.sec(ctx, s) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(32.dp, 24.dp).clip(RoundedCornerShape(6.dp)).background(Renk.Nane.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center) {
                        if (s == com.erkan.hat.Dil.Secim.TELEFON) Ikon("M7 2h10v20H7z M11 18h2", Renk.Nane, 14.dp, kalinlik = 2f)
                        else Text(s.etiket!!.uppercase(java.util.Locale.ROOT), style = yazi(11.5.sp, 800, Renk.Nane))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(ad, style = yazi(15.sp, 650, Renk.Metin))
                        if (alt != null) Text(alt, style = yazi(12.sp, 550, Renk.Soluk), modifier = Modifier.padding(top = 2.dp))
                    }
                    Box(Modifier.size(22.dp).clip(CircleShape).border(if (secili == s) 6.dp else 2.dp,
                        if (secili == s) Renk.Nane else Renk.Soluk2, CircleShape))
                }
            }
        }
    }
    Text(stringResource(R.string.dil_not), style = yazi(12.5.sp, 500, Renk.Soluk).copy(lineHeight = 19.sp),
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 14.dp))
}

/** Ayarlar > Görüşme ekranı: tema ızgarası. Hat (bugünkü görünüm) ilk sırada ve varsayılan. */
@Composable
private fun GorusmeTemaSecimi() {
    Text(stringResource(R.string.gorusme_temasi), style = yazi(14.sp, 700, Renk.Metin))
    GorusmeTemasi.entries.chunked(4).forEach { satir ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            satir.forEach { t -> GorusmeTemaKutusu(t, Gorunum.gorusmeTemasi == t, Modifier.weight(1f)) { Gorunum.gorusmeTemasi = t } }
            repeat(4 - satir.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    if (Gorunum.gorusmeTemasi == GorusmeTemasi.KUM) {
        val secenekler = listOf(5, 10, 15, 30)
        Secim(stringResource(R.string.kum_suresi), listOf(R.string.kum_5, R.string.kum_10, R.string.kum_15, R.string.kum_30),
            secenekler.indexOf(Gorunum.kumDakika).coerceAtLeast(0), aciklama = stringResource(R.string.kum_aciklama)) {
            Gorunum.kumDakika = secenekler[it]
        }
    }
}

@Composable
private fun GorusmeTemaKutusu(tema: GorusmeTemasi, secili: Boolean, modifier: Modifier, sec: () -> Unit) {
    val ad = stringResource(when (tema) {
        GorusmeTemasi.HAT -> R.string.gtema_hat
        GorusmeTemasi.HALKALAR -> R.string.gtema_halkalar
        GorusmeTemasi.PANO -> R.string.gtema_pano
        GorusmeTemasi.YILDIZ -> R.string.gtema_yildiz
        GorusmeTemasi.KART -> R.string.gtema_kart
        GorusmeTemasi.TOPO -> R.string.gtema_topo
        GorusmeTemasi.KUM -> R.string.gtema_kum
    })
    val sekil = RoundedCornerShape(14.dp)
    Column(modifier.basinca(0.95f, sec, ad), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(78.dp).clip(sekil).background(Renk.Sayfa)
            .border(if (secili) 2.dp else 1.dp, if (secili) Renk.Nane else Renk.Cizgi, sekil)) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height; val m = Offset(w / 2, h * 0.5f)
                when (tema) {
                    GorusmeTemasi.HAT -> {
                        val yol = androidx.compose.ui.graphics.Path()
                        for (i in 0..40) {
                            val u = i / 40f
                            val y = h * 0.5f + h * 0.2f * kotlin.math.sin(u * 14f) * kotlin.math.sin(u * 3.1f)
                            if (i == 0) yol.moveTo(0f, y) else yol.lineTo(w * u, y)
                        }
                        drawPath(yol, Renk.Nane, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                    }
                    GorusmeTemasi.HALKALAR -> {
                        drawCircle(Color(0xFFC99B85), h * 0.16f, m)
                        for (i in 1..3) drawCircle(Renk.Nane.copy(alpha = 0.2f + 0.12f * i), h * (0.16f + 0.07f * i), m,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()))
                        drawArc(Renk.Nane, -90f, 110f, false, Offset(m.x - h * 0.42f, m.y - h * 0.42f),
                            androidx.compose.ui.geometry.Size(h * 0.84f, h * 0.84f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx()))
                    }
                    GorusmeTemasi.PANO -> listOf(-1, 0, 1).forEach { k ->
                        if (k != 0) {
                            val en = h * 0.32f; val boy = h * 0.46f
                            val x = m.x + k * en * 0.62f - en / 2 + (if (k < 0) -en * 0.1f else en * 0.1f)
                            drawRoundRect(Color(0xFF1D2229), Offset(x, m.y - boy / 2), androidx.compose.ui.geometry.Size(en, boy),
                                androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
                            drawLine(Color.Black, Offset(x, m.y), Offset(x + en, m.y), 1.5.dp.toPx())
                        }
                    }
                    GorusmeTemasi.YILDIZ -> {
                        drawRect(Color(0xFF0B1230))
                        val p = listOf(0.12f to 0.6f, 0.3f to 0.35f, 0.5f to 0.5f, 0.7f to 0.28f, 0.88f to 0.55f).map { Offset(w * it.first, h * it.second) }
                        for (i in 1 until p.size) drawLine(Color(0xFFAABEFF).copy(alpha = 0.5f), p[i - 1], p[i], 1.dp.toPx())
                        p.forEach { drawCircle(Color(0xFFE6ECFF), 2.dp.toPx(), it) }
                    }
                    GorusmeTemasi.KART -> listOf(0.22f, 0.5f).forEach { y ->
                        drawRoundRect(Renk.Kart, Offset(w * 0.12f, h * y), androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.22f),
                            androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
                        drawRoundRect(Renk.Nane, Offset(w * 0.18f, h * (y + 0.07f)), androidx.compose.ui.geometry.Size(w * 0.18f, h * 0.05f),
                            androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
                    }
                    GorusmeTemasi.TOPO -> for (k in 0..5) {
                        val yol = androidx.compose.ui.graphics.Path()
                        for (i in 0..30) {
                            val u = i / 30f
                            val y = h * (0.08f + k * 0.17f) + h * 0.06f * kotlin.math.sin(u * 6f + k)
                            if (i == 0) yol.moveTo(0f, y) else yol.lineTo(w * u, y)
                        }
                        drawPath(yol, Color(0xFFF4A261).copy(alpha = 0.4f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                    }
                    GorusmeTemasi.KUM -> {
                        val yol = androidx.compose.ui.graphics.Path().apply {
                            moveTo(0f, h)
                            for (i in 0..30) { val u = i / 30f; lineTo(w * u, h * 0.55f + h * 0.04f * kotlin.math.sin(u * 9f)) }
                            lineTo(w, h); close()
                        }
                        drawPath(yol, Color(0xFF2A6F8F))
                    }
                }
            }
            if (tema == GorusmeTemasi.HAT) Text(stringResource(R.string.varsayilan).uppercase(java.util.Locale.forLanguageTag("tr")),
                style = yazi(7.sp, 800, Renk.NaneKoyu, 0.3.sp), maxLines = 1, softWrap = false,
                modifier = Modifier.padding(4.dp).clip(RoundedCornerShape(4.dp)).background(Renk.Nane).padding(horizontal = 4.dp, vertical = 1.dp))
        }
        Text(ad, style = yazi(11.5.sp, 700, if (secili) Renk.Metin else Renk.Soluk), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 5.dp))
    }
}

/** Ayarlar > Yedekleme: şimdi yedekle, geri yükle, haftalık otomatik yedek ve yedeğe girecekler. */
@Composable
private fun YedekAyarlari() {
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var son by remember { mutableStateOf(com.erkan.hat.Yedek.sonYedek) }
    var klasor by remember { mutableStateOf(com.erkan.hat.Yedek.otomatikKlasor) }
    var geriKaynak by remember { mutableStateOf<Uri?>(null) }
    var calisiyor by remember { mutableStateOf(false) }
    val tumu = com.erkan.hat.Yedek.Parca.entries
    var secili by remember {
        mutableStateOf(com.erkan.hat.Tercih.metin("yedek_parcalar").split(',').mapNotNull { a -> tumu.firstOrNull { it.name == a } }.toSet()
            .ifEmpty { tumu.toSet() })
    }
    val olustur = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(com.erkan.hat.Yedek.MIME)) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        calisiyor = true
        kapsam.launch {
            val tamam = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { com.erkan.hat.Yedek.yaz(ctx, uri, secili) }.isSuccess
            }
            calisiyor = false
            if (tamam) { com.erkan.hat.Yedek.sonYedek = System.currentTimeMillis(); son = com.erkan.hat.Yedek.sonYedek }
            android.widget.Toast.makeText(ctx, if (tamam) R.string.yedek_tamam else R.string.yedek_hata, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val ac = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) geriKaynak = uri }
    val klasorSec = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        com.erkan.hat.Yedek.otomatikKlasor = uri.toString(); klasor = uri.toString()
        com.erkan.hat.Yedek.otomatikPlanla(ctx, true)
    }
    Spacer(Modifier.height(12.dp))
    Grup {
        Text(if (son > 0) stringResource(R.string.yedek_son, yedekTarihi(son)) else stringResource(R.string.yedek_yok),
            style = yazi(15.sp, 700, Renk.Metin))
        Dugme(stringResource(R.string.yedek_simdi), etkin = !calisiyor) { olustur.launch(com.erkan.hat.Yedek.dosyaAdi()) }
        Dugme(stringResource(R.string.yedek_geri), ikincil = true) { ac.launch(arrayOf(com.erkan.hat.Yedek.MIME, "application/zip", "application/octet-stream")) }
        Text(stringResource(R.string.yedek_rehber_notu), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 17.sp))
    }
    Baslik(stringResource(R.string.yedek_otomatik))
    Grup {
        Anahtar(stringResource(R.string.yedek_otomatik), stringResource(R.string.yedek_otomatik_aciklama), klasor.isNotBlank()) { acik ->
            if (acik) klasorSec.launch(null)
            else { com.erkan.hat.Yedek.otomatikKlasor = ""; klasor = ""; com.erkan.hat.Yedek.otomatikPlanla(ctx, false) }
        }
        if (klasor.isNotBlank()) Text(Uri.parse(klasor).lastPathSegment?.substringAfter(':').orEmpty().ifBlank { klasor } +
            "  ·  " + stringResource(R.string.yedek_klasor_degistir), style = yazi(12.5.sp, 700, Renk.Nane),
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { klasorSec.launch(null) }.padding(vertical = 4.dp))
    }
    Baslik(stringResource(R.string.yedek_neler))
    Grup {
        tumu.forEach { p ->
            Anahtar(stringResource(p.ad()), null, p in secili) { acik ->
                secili = if (acik) secili + p else (secili - p).ifEmpty { secili }
                com.erkan.hat.Tercih.metinYaz("yedek_parcalar", secili.joinToString(",") { it.name })
            }
        }
    }
    geriKaynak?.let { GeriYuklemeSayfasi(it, { geriKaynak = null }) }
}

/** Hat izi seçiliyken birkaç örnek numaranın izi: seçeneğin neye benzediği görünsün. */
@Composable
private fun IzOrnekleri() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf("05323979400", "05447428205", "05368608991", "05321112233", "05301112233").forEach { n ->
            Box(Modifier.size(46.dp).clip(CircleShape).background(izZemini(n))
                .border(1.dp, HatIzi.renk(n).copy(alpha = 0.33f), CircleShape)) {
                IzAvatarIci(n, 46.dp, Modifier.matchParentSize())
            }
        }
    }
}
