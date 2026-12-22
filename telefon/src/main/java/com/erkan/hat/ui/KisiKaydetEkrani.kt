package com.erkan.hat.ui

import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Kartvizit
import com.erkan.hat.KartvizitOkuyucu
import com.erkan.hat.KisiKaydi
import com.erkan.hat.R
import com.erkan.hat.Telefon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Yuvarlak14 = RoundedCornerShape(14.dp)

/** Hesap türünün simge rengi ve harfi (Telefon, Samsung, Google, SIM). */
private fun KisiKaydi.Hesap.simge(): Triple<Color, Color, String> = when (turu) {
    KisiKaydi.HesapTuru.TELEFON -> Triple(Color(0xFF2FB67C), Color(0xFF04170E), "☎")
    KisiKaydi.HesapTuru.SAMSUNG -> Triple(Color(0xFF1428A0), Color.White, "S")
    KisiKaydi.HesapTuru.GOOGLE -> Triple(Color(0xFF1A73E8), Color.White, "G")
    KisiKaydi.HesapTuru.SIM -> Triple(Color(0xFF3A434E), Color(0xFFE8EDF2), "▤")
    KisiKaydi.HesapTuru.DIGER -> Triple(Color(0xFF3A434E), Color(0xFFE8EDF2), etiket.take(1).uppercase())
}

@Composable
private fun HesapSimgesi(h: KisiKaydi.Hesap?, boyut: Int = 34) {
    val (zemin, yazi, harf) = h?.simge() ?: Triple(Renk.Yuzey2, Renk.Soluk, "?")
    Box(Modifier.size(boyut.dp).clip(RoundedCornerShape((boyut / 3).dp)).background(zemin), contentAlignment = Alignment.Center) {
        Text(harf, style = yazi((boyut * 0.42f).sp, 900, yazi))
    }
}

@Composable
private fun hesapAltYazisi(h: KisiKaydi.Hesap, sayiIle: Boolean): String {
    val ilk = when {
        h.simMi -> stringResource(R.string.kayit_sim_aciklama)
        h.ad.isBlank() || h.turu == KisiKaydi.HesapTuru.TELEFON -> stringResource(R.string.kayit_cihaz)
        else -> h.ad
    }
    return if (sayiIle && h.sayi > 0) ilk + " · " + stringResource(R.string.kayit_kisi_sayisi, h.sayi) else ilk
}

/** Hesap listesi satırı (ayarlar ve kaydet ekranındaki seçim): simge, ad, alt yazı, sağda seçim halkası. */
@Composable
internal fun HesapSatiri(h: KisiKaydi.Hesap?, secili: Boolean, sayiIle: Boolean, varsayilan: Boolean = false, sec: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = sec).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HesapSimgesi(h, 36)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(h?.etiket ?: stringResource(R.string.kayit_sor), style = yazi(14.sp, 700, Renk.Metin), maxLines = 1)
                if (varsayilan) Text(stringResource(R.string.kayit_varsayilan_etiket), style = yazi(9.5.sp, 800, Renk.Nane),
                    modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(Renk.Nane.copy(alpha = 0.14f))
                        .padding(horizontal = 6.dp, vertical = 2.dp))
            }
            Text(if (h == null) stringResource(R.string.kayit_sor_aciklama) else hesapAltYazisi(h, sayiIle),
                style = yazi(11.5.sp, 500, Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(20.dp).clip(CircleShape).border(if (secili) 6.dp else 2.dp, if (secili) Renk.Nane else Renk.Cizgi, CircleShape))
    }
}

/** Telefondaki rehber hesapları (arka planda okunur). [gizlilerDahil]: Hat'ta kapatılanlar da (görünürlük ayarı için). */
@Composable
internal fun rehberHesaplari(gizlilerDahil: Boolean = false): List<KisiKaydi.Hesap>? {
    val ctx = LocalContext.current
    val gizli by com.erkan.hat.RehberHesaplari.akis.collectAsState()
    val l by produceState<List<KisiKaydi.Hesap>?>(null, gizli) { value = withContext(Dispatchers.IO) { KisiKaydi.hesaplar(ctx, gizlilerDahil) } }
    return l
}

/** Görünürlük ayarındaki hesap satırı (55): simge, ad, kişi sayısı, sağda anahtar. */
@Composable
internal fun HesapAnahtarSatiri(h: KisiKaydi.Hesap, acik: Boolean, enCok: Int = 0, degis: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { degis(!acik) }.padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HesapSimgesi(h, 36)
        Column(Modifier.weight(1f)) {
            Text(h.etiket, style = yazi(14.sp, 700, if (acik) Renk.Metin else Renk.Soluk), maxLines = 1)
            // Ayarlar'da (57): kişisi olmayan hesap açıkça yazılır; sayı ve oran çubuğu kapalı hesapta gri.
            Text(hesapAltYazisi(h, sayiIle = true), style = yazi(11.5.sp, 500, Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (enCok > 0 && h.sayi == 0) Text(stringResource(R.string.hesaplar_kisi_yok), style = yazi(11.5.sp, 600, Renk.Sari.copy(alpha = 0.85f)),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (enCok > 0) Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Renk.YuzeyCam)) {
                if (h.sayi > 0) Box(Modifier.fillMaxWidth((h.sayi.toFloat() / enCok).coerceIn(0.02f, 1f)).fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp)).background(if (acik) Renk.Nane else Renk.Soluk.copy(alpha = 0.6f)))
            }
        }
        AnahtarGorseli(acik)
    }
}

private fun turAdi(tur: Int): Int = when (tur) {
    Phone.TYPE_MOBILE -> R.string.kayit_cep
    Phone.TYPE_WORK -> R.string.kayit_is
    Phone.TYPE_HOME -> R.string.kayit_ev
    Phone.TYPE_FAX_WORK, Phone.TYPE_FAX_HOME -> R.string.kayit_faks
    else -> R.string.kayit_diger
}
private val TURLER = listOf(Phone.TYPE_MOBILE, Phone.TYPE_WORK, Phone.TYPE_HOME, Phone.TYPE_FAX_WORK, Phone.TYPE_OTHER)

/**
 * Hat'ta kişi kaydetme (53/53b) ve düzenleme (54). Kayıt yeri ayardaki varsayılanla gelir, buradan bu kayıt için
 * değiştirilir. Kartvizitten okuma formu doldurur; var olan kişiye ekleme ve Kişiler'de düzenleme de buradan.
 * [genis]: Fold iç ekranda sağ bölme. [kisiId] > 0 ise o kişi düzenlenir; [cikisIstegi] dışarıdan kapatma isteğidir
 * (değişiklik varsa önce sorulur, "Düzenlemeye dön"de [cikisIptal]).
 */
@Composable
fun KisiKaydetEkrani(numara: String, genis: Boolean, kapat: () -> Unit, kaydedildi: (String?) -> Unit, kisiId: Long = 0,
                     cikisIstegi: Boolean = false, cikisIptal: () -> Unit = {}, ornekHamlar: List<KisiKaydi.HamKayit>? = null,
                     silindi: () -> Unit = {}) {
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    val duzenleme = kisiId > 0
    val hesaplar = if (duzenleme) emptyList() else rehberHesaplari()
    val hamlar by produceState(ornekHamlar, kisiId) {
        if (duzenleme && ornekHamlar == null) value = withContext(Dispatchers.IO) { KisiKaydi.kisiOku(ctx, kisiId) }
    }
    var ham by remember(kisiId) { mutableStateOf<KisiKaydi.HamKayit?>(null) }
    val fotoSiniri by produceState(720) { value = withContext(Dispatchers.IO) { KisiKaydi.fotoSiniri(ctx) } }
    var hesap by remember { mutableStateOf<KisiKaydi.Hesap?>(null) }
    var hesapSecildi by remember { mutableStateOf(false) }
    var secimAcik by remember { mutableStateOf(false) }
    LaunchedEffect(hesaplar) {
        val l = hesaplar ?: return@LaunchedEffect
        if (!duzenleme && !hesapSecildi) {
            hesap = KisiKaydi.secili(l)
            hesapSecildi = true
            if (hesap == null && l.isNotEmpty()) secimAcik = true
        }
    }
    var form by remember(numara) {
        mutableStateOf(KisiKaydi.Form(numaralar = listOf(KisiKaydi.Numara(numara.takeIf { it.any(Char::isDigit) }?.let { Kartvizit.bicim(it) }.orEmpty()))))
    }
    var sirketAcik by remember { mutableStateOf(false) }
    var epostaAcik by remember { mutableStateOf(false) }
    var kaydediliyor by remember { mutableStateOf(false) }
    var ocr by remember { mutableStateOf<List<Kartvizit.Bulunan>?>(null) }
    var ocrGoruntu by remember { mutableStateOf<android.net.Uri?>(null) }
    var okunuyor by remember { mutableStateOf(false) }
    var varOlana by remember { mutableStateOf(false) }
    var kirpilacak by remember { mutableStateOf<android.net.Uri?>(null) }
    var cikisSor by remember { mutableStateOf(false) }
    var silSor by remember { mutableStateOf(false) }
    val sim = if (duzenleme) ham?.hesap?.simMi == true else hesap?.simMi == true
    val ilk = ham?.form
    val kirli = duzenleme && ilk != null && form != ilk
    fun hamSec(h: KisiKaydi.HamKayit) {
        ham = h; form = h.form
        sirketAcik = h.form.sirket.isNotBlank() || h.form.unvan.isNotBlank(); epostaAcik = h.form.eposta.isNotBlank()
    }
    LaunchedEffect(hamlar) {
        val l = hamlar ?: return@LaunchedEffect
        if (ham != null) return@LaunchedEffect
        val h = KisiKaydi.varsayilanHam(l)
        if (h == null) {
            uyariMetni(ctx, R.string.duzenle_okunamadi)
            com.erkan.hat.Kisiler.duzenle(ctx, kisiId); kapat()
        } else hamSec(h)
    }
    fun cik() { if (kirli) cikisSor = true else kapat() }
    LaunchedEffect(cikisIstegi) { if (cikisIstegi) { if (kirli) cikisSor = true else kapat() } }

    fun uyari(r: Int) = android.widget.Toast.makeText(ctx, r, android.widget.Toast.LENGTH_SHORT).show()

    fun okuGoruntu(u: android.net.Uri) {
        okunuyor = true
        kapsam.launch {
            val satirlar = KartvizitOkuyucu.oku(ctx, u)
            okunuyor = false
            when {
                satirlar == null -> uyari(R.string.ocr_hata)
                satirlar.isEmpty() -> uyari(R.string.ocr_yok)
                else -> { ocrGoruntu = u; ocr = Kartvizit.ayir(satirlar).ifEmpty { uyari(R.string.ocr_yok); null } }
            }
        }
    }
    val tarayici = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        KartvizitOkuyucu.sonucGoruntusu(r.data)?.let { okuGoruntu(it) }
    }
    val galeri = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> u?.let { okuGoruntu(it) } }
    val foto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) kirpilacak = u }
    var cekimDosyasi by remember { mutableStateOf<android.net.Uri?>(null) }
    val kamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tamam -> if (tamam) kirpilacak = cekimDosyasi }
    fun fotoCek() = runCatching {
        // Her çekim ayrı ad: kırpma ekranı eski görüntüyü önbellekten göstermesin.
        val d = java.io.File(ctx.cacheDir, "foto").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val u = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".dosya", java.io.File(d, "cekim-${System.currentTimeMillis()}.jpg"))
        cekimDosyasi = u
        kamera.launch(u)
    }.onFailure { uyari(R.string.kamera_yok) }
    fun fotoSec() = foto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    fun tara() {
        val a = ctx.bulActivity() ?: return
        kapsam.launch {
            val istek = KartvizitOkuyucu.tarayiciIstegi(a)
            if (istek != null) tarayici.launch(IntentSenderRequest.Builder(istek).build())
            else galeri.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    fun kaydet() {
        if (duzenleme) {
            val h = ham ?: return
            if (!kirli) { kaydedildi(numara); return }
            if (form.bos && form.numaralar.none { it.numara.isNotBlank() }) { uyari(R.string.kayit_bos); return }
            kaydediliyor = true
            kapsam.launch {
                val tamam = withContext(Dispatchers.IO) { KisiKaydi.guncelle(ctx, h, form) }
                kaydediliyor = false
                if (!tamam) { uyari(R.string.kayit_hata); return@launch }
                uyari(R.string.duzenle_tamam)
                Telefon.yenile()
                val kalan = form.numaralar.filter { it.numara.isNotBlank() }
                kaydedildi(if (kalan.any { com.erkan.hat.ayniNumara(it.numara, numara) }) numara else kalan.firstOrNull()?.numara ?: numara)
            }
            return
        }
        val h = hesap
        if (h == null) { secimAcik = true; return }
        if (form.bos) { uyari(R.string.kayit_bos); return }
        kaydediliyor = true
        kapsam.launch {
            val id = withContext(Dispatchers.IO) { KisiKaydi.kaydet(ctx, h, form) }
            kaydediliyor = false
            if (id == null) { uyari(R.string.kayit_hata); return@launch }
            uyari(R.string.kayit_tamam)
            Telefon.yenile()
            kaydedildi(form.numaralar.firstOrNull { it.numara.isNotBlank() }?.numara)
        }
    }

    BackHandler(duzenleme) { cik() }
    BackHandler(ocr != null || varOlana || secimAcik || kirpilacak != null || cikisSor) {
        when { cikisSor -> { cikisSor = false; cikisIptal() }; secimAcik -> secimAcik = false; varOlana -> varOlana = false
            kirpilacak != null -> kirpilacak = null; else -> ocr = null }
    }

    Box(Modifier.fillMaxSize().background(Renk.Sayfa)
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})) {
        val sutun = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .padding(horizontal = if (genis) 20.dp else 16.dp)
        when {
            duzenleme && ham == null -> Box(Modifier.fillMaxSize())
            kirpilacak != null -> FotoKirpma(kirpilacak!!, fotoSiniri, sutun, geri = { kirpilacak = null },
                yenidenCek = { fotoCek() }, galeri = { fotoSec() },
                ad = listOf(form.ad, form.soyad).filter { it.isNotBlank() }.joinToString(" ")) { v -> form = form.copy(foto = v); kirpilacak = null }
            ocr != null -> KartvizitSonucu(ocr!!, ocrGoruntu, numara, sutun, geri = { ocr = null },
                yeniden = { ocr = null; tara() }, galeridenSec = { ocr = null; galeri.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                degis = { ocr = it }, aktar = { l ->
                    form = Kartvizit.formaAktar(form, l)
                    if (form.sirket.isNotBlank() || form.unvan.isNotBlank()) sirketAcik = true
                    if (form.eposta.isNotBlank()) epostaAcik = true
                    ocr = null
                })
            varOlana -> VarOlanKisiSecimi(sutun, geri = { varOlana = false }) { k ->
                val n = form.numaralar.firstOrNull { it.numara.isNotBlank() } ?: return@VarOlanKisiSecimi
                kapsam.launch {
                    val tamam = withContext(Dispatchers.IO) { KisiKaydi.numaraEkle(ctx, k.kisiId, n) }
                    if (!tamam) { uyari(R.string.kayit_hata); return@launch }
                    android.widget.Toast.makeText(ctx, ctx.getString(R.string.numara_eklendi, k.ad), android.widget.Toast.LENGTH_SHORT).show()
                    Telefon.yenile()
                    kaydedildi(n.numara)
                }
            }
            else -> Column(sutun.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(bottom = 24.dp)) {
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Renk.Kart).basinca(0.9f, { cik() }, stringResource(R.string.vazgec)),
                            contentAlignment = Alignment.Center) { Ikon(Simge.KAPAT, Renk.Metin, 18.dp, kalinlik = 2.4f) }
                        Text(stringResource(if (duzenleme) R.string.duzenle_baslik else R.string.kayit_yeni_kisi), style = yazi(22.sp, 800, Renk.Metin), modifier = Modifier.weight(1f))
                        Box(Modifier.clip(RoundedCornerShape(20.dp)).background(if (kaydediliyor) Renk.Yuzey2 else Renk.Nane)
                            .basinca(0.95f, { if (!kaydediliyor) kaydet() }).padding(horizontal = 18.dp, vertical = 10.dp)) {
                            Text(stringResource(R.string.kaydet), style = yazi(14.5.sp, 800, if (kaydediliyor) Renk.Soluk else Renk.NaneKoyu))
                        }
                    }
                    // Kayıt yeri (düzenlemede: değişikliklerin yazılacağı hesap; kişi birden çok hesaptaysa değiştirilir).
                    val cokHesap = (hamlar?.size ?: 0) > 1
                    val gosterilenHesap = if (duzenleme) ham?.hesap else hesap
                    Row(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Renk.Nane.copy(alpha = 0.08f)).border(1.dp, Renk.Nane.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .clickable(enabled = !duzenleme || cokHesap) { secimAcik = true }.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HesapSimgesi(gosterilenHesap)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(if (duzenleme) R.string.duzenle_yazilacak else R.string.kayit_yeri), style = yazi(11.5.sp, 600, Renk.Soluk))
                            Text(gosterilenHesap?.let { h -> if (duzenleme && h.ad.isNotBlank() && h.turu == KisiKaydi.HesapTuru.GOOGLE) "Google · ${h.ad}" else h.etiket }
                                ?: stringResource(R.string.kayit_yer_sec), style = yazi(14.5.sp, 800, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!duzenleme || cokHesap) Text(stringResource(R.string.kayit_degistir) + " ▾", style = yazi(13.sp, 800, Renk.Nane))
                    }
                    if (duzenleme && cokHesap) Row(Modifier.padding(top = 6.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.duzenle_yerlerde, hamlar!!.size), style = yazi(11.sp, 700, Renk.Soluk))
                        hamlar!!.forEach { h ->
                            Text(h.hesap.simge().third + " · " + (if (h.hesap.turu == KisiKaydi.HesapTuru.GOOGLE && h.hesap.ad.isNotBlank()) h.hesap.ad else h.hesap.etiket),
                                style = yazi(11.sp, 800, Renk.Metin2), maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(9.dp))
                                    .background(Renk.YuzeyCam).border(1.dp, Renk.Cizgi2, RoundedCornerShape(9.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                    if (sim) Text(stringResource(R.string.kayit_sim_not), style = yazi(12.sp, 600, Renk.Sari), modifier = Modifier.padding(top = 8.dp, start = 4.dp))

                    val fotoKutusu: @Composable (Modifier) -> Unit = { m ->
                        val bmp = remember(form.foto) { form.foto?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
                        var menu by remember { mutableStateOf(false) }
                        val fotoDegisti = ilk != null && !form.foto.contentEquals(ilk.foto)
                        Box(m) {
                            Box(Modifier.size(84.dp).clip(CircleShape).background(Renk.YuzeyCam)
                                .border(if (fotoDegisti) 2.dp else 1.dp, if (fotoDegisti) Renk.Nane else Renk.Cizgi, CircleShape)
                                .basinca(0.95f, { menu = true }, stringResource(R.string.kayit_fotograf)),
                                contentAlignment = Alignment.Center) {
                                if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("📷", style = yazi(16.sp, 500, Renk.Soluk))
                                    Text(stringResource(R.string.kayit_fotograf), style = yazi(10.5.sp, 600, Renk.Soluk))
                                }
                            }
                            DropdownMenu(menu, { menu = false }, containerColor = Renk.KartOpak) {
                                DropdownMenuItem({ Text("📷  " + stringResource(R.string.foto_kamera), style = yazi(14.sp, 600, Renk.Metin)) }, { menu = false; fotoCek() })
                                DropdownMenuItem({ Text("🖼  " + stringResource(R.string.foto_galeri), style = yazi(14.sp, 600, Renk.Metin)) }, { menu = false; fotoSec() })
                                if (form.foto != null) DropdownMenuItem({ Text("✕  " + stringResource(R.string.foto_kaldir), style = yazi(14.sp, 700, Renk.KirmiziAcik)) },
                                    { menu = false; form = form.copy(foto = null) })
                            }
                        }
                    }
                    val adAlanlari: @Composable () -> Unit = {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Alan(stringResource(R.string.kayit_ad), form.ad, { form = form.copy(ad = it) }, Modifier.weight(1f),
                                degisti = ilk != null && form.ad != ilk.ad)
                            Alan(stringResource(R.string.kayit_soyad), form.soyad, { form = form.copy(soyad = it) }, Modifier.weight(1f),
                                degisti = ilk != null && form.soyad != ilk.soyad)
                        }
                    }
                    val numaralar: @Composable () -> Unit = {
                        val gosterilen = if (sim) form.numaralar.take(1) else form.numaralar
                        gosterilen.forEachIndexed { i, n ->
                            val eski = ilk?.numaralar?.firstOrNull { it.id == n.id && n.id > 0 }
                            NumaraAlani(n, if (sim) null else { t -> form = form.copy(numaralar = form.numaralar.toMutableList().also { it[i] = n.copy(tur = t) }) },
                                { v -> form = form.copy(numaralar = form.numaralar.toMutableList().also { it[i] = n.copy(numara = v) }) },
                                sil = if (duzenleme || form.numaralar.size > 1) ({ form = form.copy(numaralar = form.numaralar.filterIndexed { j, _ -> j != i }) }) else null,
                                degisti = ilk != null && n.numara.isNotBlank() && (eski == null || eski.numara != n.numara || eski.tur != n.tur))
                        }
                    }
                    if (genis && !sim) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        fotoKutusu(Modifier.padding(top = 22.dp))
                        Column(Modifier.weight(1f)) { adAlanlari(); numaralar() }
                    } else {
                        if (!sim) fotoKutusu(Modifier.padding(top = 14.dp).align(Alignment.CenterHorizontally))
                        adAlanlari(); numaralar()
                    }
                    if (!sim) {
                        if (sirketAcik) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Alan(stringResource(R.string.kayit_sirket), form.sirket, { form = form.copy(sirket = it) }, Modifier.weight(1f),
                                degisti = ilk != null && form.sirket != ilk.sirket)
                            Alan(stringResource(R.string.kayit_unvan), form.unvan, { form = form.copy(unvan = it) }, Modifier.weight(1f),
                                degisti = ilk != null && form.unvan != ilk.unvan)
                        }
                        if (epostaAcik) Alan(stringResource(R.string.kayit_eposta), form.eposta, { form = form.copy(eposta = it) },
                            klavye = KeyboardType.Email, degisti = ilk != null && form.eposta != ilk.eposta)
                        Row(Modifier.padding(top = 10.dp, start = 2.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            EkDugmesi(stringResource(R.string.kayit_numara_ekle)) { form = form.copy(numaralar = form.numaralar + KisiKaydi.Numara("")) }
                            if (!sirketAcik) EkDugmesi(stringResource(R.string.kayit_sirket_ekle)) { sirketAcik = true }
                            if (!epostaAcik) EkDugmesi(stringResource(R.string.kayit_eposta_ekle)) { epostaAcik = true }
                        }
                        if (KisiKaydi.kartvizit) Row(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .border(1.dp, Renk.Nane.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .basinca(0.97f, { if (!okunuyor) tara() }).padding(horizontal = 13.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("⌗", style = yazi(18.sp, 800, Renk.Nane))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(if (okunuyor) R.string.ocr_okunuyor else R.string.kayit_kartvizit), style = yazi(13.5.sp, 800, Renk.Nane))
                                Text(stringResource(R.string.kayit_kartvizit_aciklama), style = yazi(11.sp, 500, Renk.Soluk))
                            }
                        }
                    }
                    if (duzenleme) Row(Modifier.padding(top = 12.dp).fillMaxWidth().clip(Yuvarlak14).background(Renk.YuzeyCam)
                        .border(1.dp, Renk.Cizgi2, Yuvarlak14).basinca(0.98f, { com.erkan.hat.Kisiler.duzenle(ctx, kisiId); kapat() })
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("⋯", style = yazi(16.sp, 800, Renk.Soluk))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.duzenle_diger), style = yazi(13.sp, 700, Renk.Metin))
                            Text(stringResource(R.string.duzenle_diger_aciklama) + " ›", style = yazi(11.sp, 500, Renk.Soluk))
                        }
                    }
                    // Kişiyi sil (56): formun en altında, onayla.
                    if (duzenleme) Box(Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 46.dp).clip(Yuvarlak14)
                        .background(Renk.Kirmizi.copy(alpha = 0.08f)).border(1.dp, Renk.Kirmizi.copy(alpha = 0.45f), Yuvarlak14)
                        .basinca(0.98f, { silSor = true }).padding(11.dp), contentAlignment = Alignment.Center) {
                        Text("🗑  " + stringResource(R.string.kisi_sil), style = yazi(13.5.sp, 800, Renk.KirmiziAcik))
                    }
                    if (!duzenleme) Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IkincilDugme(stringResource(R.string.kayit_var_olana), Modifier.weight(1f)) {
                            if (form.numaralar.any { it.numara.isNotBlank() }) varOlana = true else uyari(R.string.kayit_numara)
                        }
                        IkincilDugme(stringResource(R.string.kayit_kisilerde) + " ›", Modifier.weight(1f)) {
                            com.erkan.hat.Kisiler.sistemdeYeni(ctx, form.numaralar.firstOrNull()?.numara.orEmpty()); kapat()
                        }
                    }
                }
            }
        }
        if (secimAcik && duzenleme) hamlar?.let { l ->
            HamSecimi(l, ham, genis, kapat = { secimAcik = false }) { h -> if (h != ham) hamSec(h); secimAcik = false }
        }
        if (silSor) SilmeSorusu(listOf(ilk?.ad, ilk?.soyad).filter { !it.isNullOrBlank() }.joinToString(" ").ifBlank { numara },
            hamlar.orEmpty(), false, vazgec = { silSor = false }) {
            // Hemen listelerden kalkar; telefonun rehberinden "Geri al" süresi dolunca silinir.
            silSor = false
            KisiSilme.sil(ctx, kisiId, listOf(ilk?.ad, ilk?.soyad).filter { !it.isNullOrBlank() }.joinToString(" ").ifBlank { numara },
                hamlar.orEmpty().map { h -> if (h.hesap.turu == KisiKaydi.HesapTuru.GOOGLE && h.hesap.ad.isNotBlank()) h.hesap.ad else h.hesap.etiket }
                    .distinct().joinToString(" · "))
            silindi()
        }
        if (cikisSor) KaydedilmediSorusu(kaydet = { cikisSor = false; kaydet() }, at = { cikisSor = false; kapat() },
            don = { cikisSor = false; cikisIptal() })
        if (secimAcik && !duzenleme && hesaplar != null) HesapSecimi(hesaplar, hesap, genis, kapat = { secimAcik = false }) { h, varsayilanYap ->
            hesap = h
            if (varsayilanYap) KisiKaydi.varsayilan = h.anahtar
            secimAcik = false
        }
    }
}

@Composable
private fun EkDugmesi(ad: String, tikla: () -> Unit) =
    Text(ad, style = yazi(13.sp, 800, Renk.Nane), modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = tikla).padding(4.dp))

@Composable
private fun IkincilDugme(ad: String, modifier: Modifier, tikla: () -> Unit) {
    Box(modifier.heightIn(min = 46.dp).clip(Yuvarlak14).background(Renk.YuzeyCam).border(1.dp, Renk.Cizgi2, Yuvarlak14)
        .basinca(0.97f, tikla).padding(horizontal = 10.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(ad, style = yazi(13.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Etiketli metin alanı (sayfanın üstünde cam yüzey). */
@Composable
private fun Alan(etiket: String, deger: String, degis: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth(),
                 klavye: KeyboardType = KeyboardType.Text, degisti: Boolean = false, sag: (@Composable () -> Unit)? = null) {
    Column(modifier.padding(top = 10.dp)) {
        Row(Modifier.padding(start = 4.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(etiket, style = yazi(11.5.sp, 700, Renk.Soluk))
            if (degisti) Text(stringResource(R.string.duzenle_degisti), style = yazi(9.5.sp, 800, Renk.Nane, 0.6.sp), modifier = Modifier.padding(start = 6.dp))
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(Yuvarlak14).background(Renk.YuzeyCam)
            .border(1.dp, if (degisti) Renk.Nane.copy(alpha = 0.6f) else Renk.Cizgi2, Yuvarlak14)
            .padding(start = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(deger, degis, singleLine = true, textStyle = yazi(15.sp, 500, Renk.Metin), cursorBrush = SolidColor(Renk.Nane),
                keyboardOptions = KeyboardOptions(keyboardType = klavye), modifier = Modifier.weight(1f).padding(vertical = 12.dp))
            sag?.invoke()
        }
    }
}

@Composable
private fun NumaraAlani(n: KisiKaydi.Numara, turDegis: ((Int) -> Unit)?, degis: (String) -> Unit, sil: (() -> Unit)?, degisti: Boolean = false) {
    var menu by remember { mutableStateOf(false) }
    Alan(stringResource(R.string.kayit_numara), n.numara, degis, klavye = KeyboardType.Phone, degisti = degisti, sag = {
        if (turDegis != null) Box {
            Text(stringResource(turAdi(n.tur)) + " ▾", style = yazi(12.sp, 800, Renk.Nane), modifier = Modifier.clip(RoundedCornerShape(9.dp))
                .background(Renk.Nane.copy(alpha = 0.12f)).clickable { menu = true }.padding(horizontal = 8.dp, vertical = 5.dp))
            DropdownMenu(menu, { menu = false }, containerColor = Renk.KartOpak) {
                TURLER.forEach { t -> DropdownMenuItem({ Text(stringResource(turAdi(t)), style = yazi(14.sp, 600, Renk.Metin)) }, { turDegis(t); menu = false }) }
            }
        }
        if (sil != null) Box(Modifier.padding(start = 4.dp).size(32.dp).clip(CircleShape).clickable(onClick = sil), contentAlignment = Alignment.Center) {
            Ikon(Simge.KAPAT, Renk.Soluk, 15.dp, kalinlik = 2.4f)
        }
    })
}

/** Kayıt yeri seçimi: dar ekranda alttan açılan sayfa, geniş ekranda (Fold sağ bölme) formun üstünde açılır liste. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun HesapSecimi(l: List<KisiKaydi.Hesap>, secili: KisiKaydi.Hesap?, genis: Boolean, kapat: () -> Unit,
                        sec: (KisiKaydi.Hesap, Boolean) -> Unit) {
    var varsayilanYap by remember { mutableStateOf(false) }
    val varsayilan = remember(l) { KisiKaydi.secili(l, KisiKaydi.varsayilan.takeIf { it != KisiKaydi.SOR } ?: "") }
    val icerik: @Composable () -> Unit = {
        Text(stringResource(R.string.kayit_nereye), style = yazi(17.sp, 800, Renk.Metin), modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 8.dp))
        if (l.isEmpty()) Text(stringResource(R.string.kayit_hesap_yok), style = yazi(13.sp, 500, Renk.Soluk), modifier = Modifier.padding(16.dp))
        l.forEach { h -> HesapSatiri(h, h == secili, sayiIle = false, varsayilan = KisiKaydi.varsayilan != KisiKaydi.SOR && h == varsayilan) { sec(h, varsayilanYap) } }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Anahtar(stringResource(R.string.kayit_varsayilan_yap), stringResource(R.string.kayit_varsayilan_yap_aciklama), varsayilanYap) { varsayilanYap = it }
        }
    }
    SecimKabi(genis, kapat, icerik)
}

/** Düzenlemede kişinin hesap kayıtları arasından seçim (54 · 2); seçince form o hesaptaki bilgilerle yeniden dolar. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun HamSecimi(l: List<KisiKaydi.HamKayit>, secili: KisiKaydi.HamKayit?, genis: Boolean, kapat: () -> Unit, sec: (KisiKaydi.HamKayit) -> Unit) {
    val ad = secili?.form?.let { listOf(it.ad, it.soyad).filter(String::isNotBlank).joinToString(" ") }.orEmpty()
    val icerik: @Composable () -> Unit = {
        Text(stringResource(R.string.duzenle_nereye), style = yazi(17.sp, 800, Renk.Metin), modifier = Modifier.padding(start = 16.dp, top = 6.dp))
        Text(stringResource(R.string.duzenle_birlesik, ad, l.size), style = yazi(12.sp, 500, Renk.Soluk),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp))
        l.forEach { h ->
            val parca = buildList {
                if (h.form.ad.isNotBlank() || h.form.soyad.isNotBlank()) add(stringResource(R.string.ozet_ad))
                if (h.numaraSayisi > 0) add(stringResource(R.string.ozet_numara, h.numaraSayisi))
                if (h.sirketVar) add(stringResource(R.string.ozet_sirket))
                if (h.epostaVar) add(stringResource(R.string.ozet_eposta))
                if (h.fotoVar) add(stringResource(R.string.ozet_foto))
            }.joinToString(", ")
            Row(Modifier.fillMaxWidth().clickable { sec(h) }.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HesapSimgesi(h.hesap, 36)
                Column(Modifier.weight(1f)) {
                    Text(if (h.hesap.turu == KisiKaydi.HesapTuru.GOOGLE && h.hesap.ad.isNotBlank()) "Google · ${h.hesap.ad}" else h.hesap.etiket,
                        style = yazi(14.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(parca, style = yazi(11.5.sp, 500, Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val on = h.id == secili?.id
                Box(Modifier.size(20.dp).clip(CircleShape).border(if (on) 6.dp else 2.dp, if (on) Renk.Nane else Renk.Cizgi, CircleShape))
            }
        }
        Text(stringResource(R.string.duzenle_oburu), style = yazi(11.sp, 500, Renk.Soluk), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
    SecimKabi(genis, kapat, icerik)
}

/** Seçim listelerinin kabı: dar ekranda alttan açılan sayfa, geniş ekranda formun üstünde açılır panel. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SecimKabi(genis: Boolean, kapat: () -> Unit, icerik: @Composable () -> Unit) {
    if (genis) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = kapat)) {
        Column(Modifier.statusBarsPadding().padding(top = 112.dp, start = 20.dp, end = 20.dp).widthIn(max = 640.dp).fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)).background(Renk.KartOpak).border(1.dp, Renk.Cizgi, RoundedCornerShape(20.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}).padding(vertical = 8.dp)) { icerik() }
    } else androidx.compose.material3.ModalBottomSheet(onDismissRequest = kapat,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Renk.KartOpak, contentColor = Renk.Metin) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) { icerik() }
    }
}

/** Kişiyi silme onayı (56 · 7): silineceği hesaplar gösterilir. */
@Composable
private fun SilmeSorusu(ad: String, hamlar: List<KisiKaydi.HamKayit>, siliniyor: Boolean, vazgec: () -> Unit, sil: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = vazgec), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp).widthIn(max = 460.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Renk.KartOpak)
            .border(1.dp, Renk.Cizgi, RoundedCornerShape(22.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}).padding(18.dp)) {
            Text(stringResource(R.string.kisi_sil_soru, ad), style = yazi(17.sp, 800, Renk.Metin))
            if (hamlar.isNotEmpty()) {
                Text(stringResource(R.string.kisi_sil_hesaplar), style = yazi(12.5.sp, 500, Renk.Metin2), modifier = Modifier.padding(top = 8.dp))
                androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    hamlar.forEach { h ->
                        Text(h.hesap.simge().third + " · " + (if (h.hesap.turu == KisiKaydi.HesapTuru.GOOGLE && h.hesap.ad.isNotBlank()) h.hesap.ad else h.hesap.etiket),
                            style = yazi(11.sp, 800, Renk.Metin2), maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(9.dp))
                                .background(Renk.YuzeyCam).border(1.dp, Renk.Cizgi2, RoundedCornerShape(9.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
            Text(stringResource(R.string.kisi_sil_aciklama), style = yazi(12.sp, 500, Renk.Soluk).copy(lineHeight = 18.sp), modifier = Modifier.padding(top = 10.dp))
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).heightIn(min = 46.dp).clip(Yuvarlak14).border(1.dp, Renk.Cizgi2, Yuvarlak14).basinca(0.97f, vazgec)
                    .padding(8.dp), contentAlignment = Alignment.Center) { Text(stringResource(R.string.vazgec), style = yazi(13.5.sp, 700, Renk.Metin)) }
                Box(Modifier.weight(1f).heightIn(min = 46.dp).clip(Yuvarlak14).background(if (siliniyor) Renk.Yuzey2 else Renk.Kirmizi)
                    .basinca(0.97f, { if (!siliniyor) sil() }).padding(8.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sil), style = yazi(13.5.sp, 800, if (siliniyor) Renk.Soluk else Color.White))
                }
            }
        }
    }
}

/** Kaydedilmemiş değişiklikle çıkarken (54 · 3). */
@Composable
private fun KaydedilmediSorusu(kaydet: () -> Unit, at: () -> Unit, don: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = don), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp).widthIn(max = 440.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Renk.KartOpak)
            .border(1.dp, Renk.Cizgi, RoundedCornerShape(22.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}).padding(18.dp)) {
            Text(stringResource(R.string.duzenle_kaydedilmedi), style = yazi(16.sp, 800, Renk.Metin))
            Text(stringResource(R.string.duzenle_kaydedilmedi_aciklama), style = yazi(12.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).heightIn(min = 46.dp).clip(Yuvarlak14).border(1.dp, Renk.Cizgi2, Yuvarlak14).basinca(0.97f, at)
                    .padding(8.dp), contentAlignment = Alignment.Center) { Text(stringResource(R.string.duzenle_kaydetme), style = yazi(13.sp, 700, Renk.KirmiziAcik)) }
                Box(Modifier.weight(1f).heightIn(min = 46.dp).clip(Yuvarlak14).border(1.dp, Renk.Cizgi2, Yuvarlak14).basinca(0.97f, don)
                    .padding(8.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.duzenle_don), style = yazi(13.sp, 700, Renk.Metin), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                Box(Modifier.weight(1f).heightIn(min = 46.dp).clip(Yuvarlak14).background(Renk.Nane).basinca(0.97f, kaydet)
                    .padding(8.dp), contentAlignment = Alignment.Center) { Text(stringResource(R.string.kaydet), style = yazi(13.sp, 800, Renk.NaneKoyu)) }
            }
        }
    }
}

private fun uyariMetni(c: android.content.Context, r: Int) = android.widget.Toast.makeText(c, r, android.widget.Toast.LENGTH_SHORT).show()

private val ALANLAR = listOf(Kartvizit.Alan.AD to R.string.kayit_ad, Kartvizit.Alan.SIRKET to R.string.kayit_sirket,
    Kartvizit.Alan.CEP to R.string.kayit_cep, Kartvizit.Alan.IS to R.string.kayit_is, Kartvizit.Alan.EV to R.string.kayit_ev,
    Kartvizit.Alan.FAKS to R.string.kayit_faks, Kartvizit.Alan.EPOSTA to R.string.kayit_eposta)

/** Kartvizitten okunanlar: üstte fotoğraf, altta etiketli satırlar; etikete dokununca değişir ya da çıkarılır. */
@Composable
private fun KartvizitSonucu(l: List<Kartvizit.Bulunan>, goruntu: android.net.Uri?, numara: String, modifier: Modifier, geri: () -> Unit,
                            yeniden: () -> Unit, galeridenSec: () -> Unit, degis: (List<Kartvizit.Bulunan>) -> Unit,
                            aktar: (List<Kartvizit.Bulunan>) -> Unit) {
    val ctx = LocalContext.current
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, goruntu) {
        value = goruntu?.let { u -> withContext(Dispatchers.IO) {
            runCatching {
                val k = android.graphics.ImageDecoder.createSource(ctx.contentResolver, u)
                android.graphics.ImageDecoder.decodeBitmap(k) { d, b, _ ->
                    val o = 1200f / maxOf(b.size.width, b.size.height)
                    if (o < 1f) d.setTargetSize((b.size.width * o).toInt(), (b.size.height * o).toInt())
                }.asImageBitmap()
            }.getOrNull()
        } }
    }
    Column(modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(bottom = 24.dp)) {
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Renk.Kart).basinca(0.9f, geri, stringResource(R.string.geri)),
                    contentAlignment = Alignment.Center) { Ikon(Simge.GERI, Renk.Metin, 20.dp, kalinlik = 2.2f) }
                Text(stringResource(R.string.ocr_baslik), style = yazi(20.sp, 800, Renk.Metin), modifier = Modifier.weight(1f))
            }
            bmp?.let { Image(it, null, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(max = 260.dp).clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Fit) }
            Text(stringResource(R.string.ocr_bulunanlar).uppercase(), style = yazi(11.5.sp, 800, Renk.Nane, 1.3.sp),
                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp, start = 6.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Renk.Kart).border(1.dp, Renk.Cizgi3, RoundedCornerShape(18.dp))) {
                l.forEachIndexed { i, b ->
                    var menu by remember(b) { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(listOf(b.metin, b.unvan).filter { it.isNotBlank() }.joinToString(" · "), style = yazi(13.5.sp, 600, Renk.Metin))
                            if (b.alan in setOf(Kartvizit.Alan.CEP, Kartvizit.Alan.IS, Kartvizit.Alan.EV) && numara.isNotBlank() && com.erkan.hat.ayniNumara(b.metin, numara))
                                Text(stringResource(R.string.ocr_ayni) + " ✓", style = yazi(10.5.sp, 500, Renk.Soluk))
                        }
                        Box {
                            Text(stringResource(ALANLAR.first { it.first == b.alan }.second), style = yazi(11.sp, 800, Renk.Nane),
                                modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(Renk.Nane.copy(alpha = 0.14f))
                                    .border(1.dp, Renk.Nane.copy(alpha = 0.5f), RoundedCornerShape(9.dp)).clickable { menu = true }
                                    .padding(horizontal = 8.dp, vertical = 5.dp))
                            DropdownMenu(menu, { menu = false }, containerColor = Renk.KartOpak) {
                                ALANLAR.forEach { (a, ad) -> DropdownMenuItem({ Text(stringResource(ad), style = yazi(14.sp, 600, Renk.Metin)) },
                                    { degis(l.toMutableList().also { it[i] = b.copy(alan = a) }); menu = false }) }
                                DropdownMenuItem({ Text(stringResource(R.string.ocr_cikar), style = yazi(14.sp, 700, Renk.KirmiziAcik)) },
                                    { degis(l.filterIndexed { j, _ -> j != i }); menu = false })
                            }
                        }
                    }
                    if (i < l.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi3))
                }
            }
            Text(stringResource(R.string.ocr_aciklama), style = yazi(11.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 8.dp, start = 6.dp))
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Renk.Nane)
                .basinca(0.97f, { aktar(l) }).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.ocr_aktar), style = yazi(15.sp, 800, Renk.NaneKoyu))
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IkincilDugme("↻ " + stringResource(R.string.ocr_yeniden), Modifier.weight(1f), yeniden)
                IkincilDugme(stringResource(R.string.ocr_galeri), Modifier.weight(1f), galeridenSec)
            }
        }
    }
}

/** Var olan kişiye numara ekleme: rehber listesi, akıllı aramayla. */
@Composable
private fun VarOlanKisiSecimi(modifier: Modifier, geri: () -> Unit, sec: (com.erkan.hat.Kisi) -> Unit) {
    val rehber by Telefon.rehber.collectAsState()
    var sorgu by remember { mutableStateOf("") }
    val tekil = remember(rehber) {
        val k = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("tr")).apply { strength = java.text.Collator.PRIMARY }
        rehber.filter { it.kisiId > 0 }.sortedWith { a, b -> k.compare(a.ad, b.ad) }
    }
    val ekler by Telefon.kisiEkleri.collectAsState()
    val liste = remember(tekil, sorgu, ekler) { com.erkan.hat.AkilliArama.kisileriSirala(sorgu, tekil, emptyMap(), ekler) }
    Column(modifier) {
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Renk.Kart).basinca(0.9f, geri, stringResource(R.string.geri)),
                contentAlignment = Alignment.Center) { Ikon(Simge.GERI, Renk.Metin, 20.dp, kalinlik = 2.2f) }
            Text(stringResource(R.string.kisi_sec_baslik), style = yazi(20.sp, 800, Renk.Metin))
        }
        AramaKutusu(sorgu, { sorgu = it }, Modifier.padding(top = 12.dp))
        LazyColumn(Modifier.padding(top = 8.dp).fillMaxWidth()) {
            items(liste, key = { it.kisiId }) { k ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { sec(k) }.padding(horizontal = 6.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(k.ad, 40.dp, numara = k.numara)
                    Column(Modifier.weight(1f)) {
                        Text(k.ad, style = yazi(15.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(numaraBicimi(k.numara), style = yazi(12.sp, 500, Renk.Soluk))
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp).width(1.dp)) }
        }
    }
}

private fun android.content.Context.bulActivity(): android.app.Activity? {
    var c: android.content.Context? = this
    while (c is android.content.ContextWrapper) { if (c is android.app.Activity) return c; c = c.baseContext }
    return null
}
