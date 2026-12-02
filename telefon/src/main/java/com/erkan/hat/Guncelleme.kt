package com.erkan.hat

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

/**
 * Uygulama içi güncelleme: GitHub'daki son yayına bakar, yeni sürüm varsa APK'yı uygulamanın içinde indirir ve
 * Android'in kurulum onayıyla kurar. Kullanıcının her seferinde GitHub'dan elle indirmesi gerekmez.
 * İsteklere kişisel veri eklenmez (yalnız herkese açık yayın listesi okunur).
 */
object Guncelleme {
    // GitHub bu listeyi tarihe göre sıralamıyor; hepsi alınıp en yeni yayın seçilir.
    private const val YAYINLAR = "https://api.github.com/repos/07erkanoz/hatki-iler/releases?per_page=50"
    private const val GUN_MS = 24L * 3600 * 1000

    data class Surum(val etiket: String, val derleme: String, val tarih: String, val notlar: List<String>,
                     val apk: String, val boyut: Long, val zaman: Long = 0)

    sealed interface Durum {
        data object Yok : Durum
        data object Denetleniyor : Durum
        data class Var(val surum: Surum) : Durum
        data class Indiriliyor(val surum: Surum, val oran: Float) : Durum
        data class Kuruluyor(val surum: Surum) : Durum
        data class Hata(val surum: Surum?, val neden: String) : Durum
        data object Guncel : Durum
    }

    private val _durum = MutableStateFlow<Durum>(Durum.Yok)
    val durum: StateFlow<Durum> = _durum
    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var indirme: Job? = null
    /** İndirilip kurulmakta olan sürüm (kurulum sonucu gelince hangi sürüm olduğu buradan bilinir). */
    private var kurulan: Surum? = null
    /** Uygulama yükleme izni için Ayarlar'a gönderildiyse beklenen sürüm; dönünce indirme kendiliğinden başlar. */
    private var izinBekleyen: Surum? = null
    private val _izinGerekli = MutableStateFlow(false)
    /** Android "bilinmeyen uygulamaları yükle" izni henüz verilmedi (güncelleme sayfasında açıklama görünür). */
    val izinGerekli: StateFlow<Boolean> = _izinGerekli

    /** Hat'ın kendini güncelleyebilmesi için gereken "bu kaynaktan yüklemeye izin ver" ayarı açık mı. */
    fun yuklemeIzniVar(c: Context): Boolean = c.packageManager.canRequestPackageInstalls()

    private fun izinSayfasiniAc(c: Context) {
        runCatching {
            c.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                android.net.Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Ayarlar'dan dönünce (MainActivity.onResume): izin verildiyse bekleyen güncelleme indirilir. */
    fun izinDonusu(c: Context) {
        val s = izinBekleyen ?: return
        if (!yuklemeIzniVar(c)) return
        izinBekleyen = null
        _izinGerekli.value = false
        indir(c, s)
    }

    /** Yayının görünen adı: "v0.3.2-64882e0" → "0.3.2 · 64882e0". */
    fun surumAdi(s: Surum): String = s.etiket.removePrefix("v").substringBeforeLast('-') + " · " + s.derleme

    /** Kartı kapatan kullanıcı bu sürüm için bir daha kart görmez (Ayarlar'dan yine güncellenebilir). */
    var gizlenen: String
        get() = Tercih.metin("guncelleme_gizli")
        set(v) = Tercih.metinYaz("guncelleme_gizli", v)

    var otomatik: Boolean
        get() = Tercih.sayi("guncelleme_otomatik", 1) == 1
        set(v) = Tercih.sayiYaz("guncelleme_otomatik", if (v) 1 else 0)

    /** Uygulama öne gelince: otomatik denetim açıksa ve son denetimden 12 saat geçtiyse. */
    fun gerekirseDenetle() {
        if (!otomatik) return
        val son = Tercih.sayi("guncelleme_son_saat", 0).toLong() * 3600_000L
        if (System.currentTimeMillis() - son < GUN_MS / 2) return
        denetle()
    }

    fun denetle() {
        if (_durum.value is Durum.Indiriliyor || _durum.value is Durum.Kuruluyor) return
        if (BuildConfig.DERLEME == "yerel") { _durum.value = Durum.Guncel; return }
        _durum.value = Durum.Denetleniyor
        kapsam.launch {
            val sonuc = runCatching {
                val metin = (URL(YAYINLAR).openConnection() as HttpURLConnection).run {
                    connectTimeout = 10_000; readTimeout = 15_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Hat-Android")
                    inputStream.bufferedReader().use { it.readText() }
                }
                val dizi = JSONArray(metin)
                (0 until dizi.length()).asSequence().map { dizi.getJSONObject(it) }
                    .filter { !it.optBoolean("draft") }
                    .mapNotNull { y ->
                        val etiket = y.optString("tag_name")
                        val varlik = y.optJSONArray("assets")?.let { a ->
                            (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.optString("name").endsWith(".apk") }
                        } ?: return@mapNotNull null
                        val zaman = runCatching { java.time.Instant.parse(y.optString("published_at")).toEpochMilli() }.getOrDefault(0L)
                        Surum(etiket, etiket.substringAfterLast('-'), y.optString("published_at").take(10),
                            y.optString("body").lines().map { it.trim() }.filter { it.startsWith("- ") }.map { it.removePrefix("- ") }.take(8),
                            varlik.optString("browser_download_url"), varlik.optLong("size"), zaman)
                    }.maxByOrNull { it.zaman }
            }
            Tercih.sayiYaz("guncelleme_son_saat", (System.currentTimeMillis() / 3600_000L).toInt())
            _durum.value = sonuc.fold(
                onSuccess = { s ->
                    // Yalnız bu derlemeden sonra yayımlanmış ve farklı bir sürüm güncellemedir; eskisine inilmez
                    // (Android daha eski sürüm kodunu kurmuyor, "tamamlanamadı" hatası buydu).
                    val yeni = s != null && !s.derleme.equals(BuildConfig.DERLEME, ignoreCase = true) &&
                        (BuildConfig.DERLEME_ZAMANI == 0L || s.zaman > BuildConfig.DERLEME_ZAMANI)
                    if (yeni) Durum.Var(s!!) else Durum.Guncel
                },
                onFailure = {
                    HataKaydi.olay("güncelleme denetlenemedi: ${it.javaClass.simpleName}")
                    Durum.Hata(null, it.message ?: it.javaClass.simpleName)
                },
            )
        }
    }

    /** APK'yı indirir (ilerleme durumda), bitince Android'in kurulum onayını açar. */
    fun indir(c: Context, s: Surum) {
        if (indirme?.isActive == true) return
        val ctx = c.applicationContext
        // İzin yokken indirip kurmaya çalışınca Android onay sırasında izni sorar, izin verilince de oturumu
        // "User rejected permissions" diye iptal eder. Önce izin alınır, dönünce indirme kendiliğinden başlar.
        if (!yuklemeIzniVar(ctx)) {
            izinBekleyen = s
            _izinGerekli.value = true
            _durum.value = Durum.Var(s)
            HataKaydi.olay("güncelleme: yükleme izni isteniyor")
            izinSayfasiniAc(c)
            return
        }
        _izinGerekli.value = false
        kurulan = s
        _durum.value = Durum.Indiriliyor(s, 0f)
        indirme = kapsam.launch {
            runCatching {
                val baglanti = (URL(s.apk).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000; readTimeout = 30_000; instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Hat-Android")
                }
                val toplam = baglanti.contentLengthLong.takeIf { it > 0 } ?: s.boyut
                val yukleyici = ctx.packageManager.packageInstaller
                val parametre = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(ctx.packageName)
                    if (android.os.Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
                val oturumNo = yukleyici.createSession(parametre)
                yukleyici.openSession(oturumNo).use { oturum ->
                    baglanti.inputStream.use { giris ->
                        oturum.openWrite("hat.apk", 0, if (toplam > 0) toplam else -1).use { cikis ->
                            val tampon = ByteArray(64 * 1024)
                            var okunan = 0L
                            var son = 0L
                            while (true) {
                                val n = giris.read(tampon)
                                if (n < 0) break
                                cikis.write(tampon, 0, n)
                                okunan += n
                                if (toplam > 0 && okunan - son > 96 * 1024) {
                                    son = okunan
                                    _durum.value = Durum.Indiriliyor(s, (okunan.toFloat() / toplam).coerceIn(0f, 1f))
                                }
                            }
                            oturum.fsync(cikis)
                        }
                    }
                    _durum.value = Durum.Kuruluyor(s)
                    val geri = PendingIntent.getBroadcast(ctx, 77, Intent(ctx, GuncellemeAlici::class.java),
                        PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                    oturum.commit(geri.intentSender)
                }
                HataKaydi.olay("güncelleme indirildi: ${s.etiket}")
            }.onFailure {
                HataKaydi.olay("güncelleme indirilemedi: ${it.javaClass.simpleName}: ${it.message}")
                _durum.value = Durum.Hata(s, it.message ?: it.javaClass.simpleName)
            }
        }
    }

    fun vazgec() { indirme?.cancel(); indirme = null; _durum.value = Durum.Yok }

    internal fun kurulumSonucu(c: Context, i: Intent) {
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android'in "Bu uygulamayı güncellemek istiyor musunuz?" onayı (ilk seferde kaynak izni de sorar).
                @Suppress("DEPRECATION")
                val onay = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                runCatching { c.startActivity(onay?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> { HataKaydi.olay("güncelleme kuruldu"); _durum.value = Durum.Guncel }
            else -> {
                val neden = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                HataKaydi.olay("güncelleme kurulamadı: $neden")
                // Sürüm bilinmeden hata gösterilirse sayfa "Hat güncel" der; kurulan sürüm saklanır.
                val s = kurulan ?: (_durum.value as? Durum.Kuruluyor)?.surum
                val kod = i.getIntExtra(PackageInstaller.EXTRA_STATUS, 0)
                val iptal = kod == PackageInstaller.STATUS_FAILURE_ABORTED || neden.contains("rejected", ignoreCase = true)
                if (iptal && !yuklemeIzniVar(c) && s != null) { izinBekleyen = s; _izinGerekli.value = true }
                _durum.value = if (s != null && iptal) Durum.Var(s)
                else Durum.Hata(s, when (kod) {
                    PackageInstaller.STATUS_FAILURE_CONFLICT -> c.getString(R.string.guncelleme_hata_cakisma)
                    PackageInstaller.STATUS_FAILURE_STORAGE -> c.getString(R.string.guncelleme_hata_yer)
                    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> c.getString(R.string.guncelleme_hata_uyumsuz)
                    PackageInstaller.STATUS_FAILURE_BLOCKED -> c.getString(R.string.guncelleme_hata_engel)
                    else -> neden.ifBlank { c.getString(R.string.guncelleme_hata) }
                })
            }
        }
    }
}

class GuncellemeAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = Guncelleme.kurulumSonucu(c, i)
}
