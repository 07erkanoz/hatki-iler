package com.erkan.hat

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.PrintWriter
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Samsung'daki köprü hizmetiyle (Kopru.java, TCP 47800) tek, kalıcı bağlantı.
 * Boşta hiçbir şey sorgulanmaz: Samsung arama olaylarını kendisi iter. Bağlantının
 * yaşadığını anlamak için üç dakikada bir "durum" gönderilir.
 */
object Kopru {
    private const val TAG = "Kopru"
    private const val PORT = 47800
    private const val YOKLAMA_MS = 180_000L

    private val _baglanti = MutableStateFlow(Baglanti.AYAR_YOK)
    val baglanti: StateFlow<Baglanti> = _baglanti
    private val _arama = MutableStateFlow(Arama(AramaHali.BOSTA))
    val arama: StateFlow<Arama> = _arama
    private val _kopruAcik = MutableStateFlow(false)
    val kopruAcik: StateFlow<Boolean> = _kopruAcik
    private val _rehber = MutableStateFlow<List<Kisi>>(emptyList())
    val rehber: StateFlow<List<Kisi>> = _rehber
    private val _gecmis = MutableStateFlow<List<Kayit>>(emptyList())
    val gecmis: StateFlow<List<Kayit>> = _gecmis

    @Volatile var sunucu: InetAddress? = null
        private set

    private val giden = LinkedBlockingQueue<String>()
    private val kilit = Object()
    @Volatile private var soket: Socket? = null
    @Volatile private var basladi = false
    @Volatile private var bekleme = 1000L

    @Volatile private var uygulama: Context? = null

    fun baslat(c: Context) {
        if (basladi) return
        basladi = true
        uygulama = c.applicationContext
        _rehber.value = Tercih.rehberOku()
        _gecmis.value = Tercih.gecmisOku()
        thread(name = "kopru", isDaemon = true) { dongu() }
        val cm = c.getSystemService(ConnectivityManager::class.java)
        cm.registerNetworkCallback(
            NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { if (_baglanti.value != Baglanti.BAGLI) uyandir() }
                override fun onLost(network: Network) { runCatching { soket?.close() } }
            })
    }

    /** Ayarlar değişti ya da ağ geldi: beklemeyi kes, hemen bağlan. */
    fun yenidenBaglan() {
        runCatching { soket?.close() }
        uyandir()
    }

    private fun uyandir() {
        bekleme = 1000L
        synchronized(kilit) { kilit.notifyAll() }
    }

    fun ara(numara: String) {
        val n = numara.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (n.length >= 2) { sonAranan = n; giden.offer("ara $n") }
    }

    /** Samsung giden aramada numarayı bildirmez; görüşme ekranı bunu gösterir. */
    @Volatile var sonAranan = ""

    fun cevapla() { giden.offer("cevapla") }
    /** Görüşmede basılan tuş; Samsung'daki Hat Telefon karşıya DTMF olarak gönderir. */
    fun tus(c: Char) { if (c.isDigit() || c == '*' || c == '#') giden.offer("tuş $c") }
    /** Çalan arama bu telefondan reddedildi; cevapsız sayılmasın. */
    @Volatile var reddedildi = false

    fun kapat() {
        if (_arama.value.hal == AramaHali.CALIYOR) reddedildi = true
        giden.offer("kapat")
    }
    fun yenile() { giden.offer("rehber"); giden.offer("geçmiş") }

    /** Kişi fotoğrafını Samsung'dan ister; yanıt "foto <no> <base64>" olarak gelir (Foto.geldi). */
    fun fotoIste(kisiId: Long) { if (_baglanti.value == Baglanti.BAGLI) giden.offer("foto $kisiId") }

    /** Numaranın son 10 hanesinden kişiye; rehber her değiştiğinde bir kez kurulur (1500 kişide her aramada taramak takılıyordu). */
    @Volatile private var dizin: Pair<List<Kisi>, Map<String, Kisi>> = emptyList<Kisi>() to emptyMap()

    fun kisiBul(numara: String): Kisi? {
        val k = numaraAnahtari(numara)
        if (k.isEmpty()) return null
        val r = _rehber.value
        var d = dizin
        if (d.first !== r) {
            val m = HashMap<String, Kisi>(r.size * 2)
            for (x in r) {
                val a = numaraAnahtari(x.numara)
                val o = m[a]
                if (a.isNotEmpty() && (o == null || (!o.foto && x.foto))) m[a] = x
            }
            d = r to m
            dizin = d
        }
        return d.second[k]
    }

    fun kisiAdi(numara: String): String? = kisiBul(numara)?.ad

    @Volatile private var adDizini: Pair<List<Kisi>, Map<String, Kisi>> = emptyList<Kisi>() to emptyMap()

    /** Ada göre kişi (numarası bilinmeyen avatarlar için); fotoğraflı olan yeğlenir. */
    fun kisiAdla(ad: String): Kisi? {
        val r = _rehber.value
        var d = adDizini
        if (d.first !== r) {
            val m = HashMap<String, Kisi>(r.size * 2)
            for (x in r) { val o = m[x.ad]; if (o == null || (!o.foto && x.foto)) m[x.ad] = x }
            d = r to m
            adDizini = d
        }
        return d.second[ad]
    }

    private fun bekle(ms: Long) {
        synchronized(kilit) { runCatching { kilit.wait(ms) } }
    }

    private fun dongu() {
        while (true) {
            val anahtar = Tercih.anahtar
            if (anahtar.isBlank()) {
                _baglanti.value = Baglanti.AYAR_YOK
                bekle(60_000)
                continue
            }
            _baglanti.value = Baglanti.BAGLANIYOR
            val adres = runCatching { bul() }.getOrNull()
            if (adres == null) {
                _baglanti.value = Baglanti.KAPALI
                bekle(bekleme)
                bekleme = (bekleme * 2).coerceAtMost(60_000L)
                continue
            }
            var anahtarYanlis = false
            try {
                Socket().use { s ->
                    soket = s
                    s.tcpNoDelay = true
                    s.connect(InetSocketAddress(adres, PORT), 5000)
                    s.soTimeout = 15_000
                    val r = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
                    val w = PrintWriter(OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8), true)
                    w.println("merhaba $anahtar")
                    val ilk = r.readLine()
                    if (ilk != "tamam") {
                        anahtarYanlis = ilk == "hata anahtar"
                        return@use
                    }
                    sunucu = s.inetAddress
                    _baglanti.value = Baglanti.BAGLI
                    Foto.istekleriUnut()
                    bekleme = 1000L
                    s.soTimeout = (YOKLAMA_MS + 30_000).toInt()
                    giden.clear()
                    Tercih.adres = adres
                    giden.offer("ağ")
                    yenile()
                    val yazici = thread(name = "kopru-yaz", isDaemon = true) {
                        try {
                            while (!s.isClosed) {
                                val m = giden.poll(YOKLAMA_MS, TimeUnit.MILLISECONDS) ?: "durum"
                                w.println(m)
                                if (w.checkError()) break
                            }
                        } catch (_: InterruptedException) {
                        }
                        runCatching { s.close() }
                    }
                    try {
                        while (true) {
                            val satir = r.readLine() ?: break
                            isle(satir)
                        }
                    } finally {
                        yazici.interrupt()
                    }
                }
            } catch (e: SocketTimeoutException) {
                Log.i(TAG, "zaman aşımı")
            } catch (e: Exception) {
                Log.i(TAG, "bağlantı: ${e.message}")
            }
            soket = null
            sunucu = null
            _kopruAcik.value = false
            if (_arama.value.hal != AramaHali.BOSTA) _arama.value = Arama(AramaHali.BOSTA)
            if (anahtarYanlis) {
                _baglanti.value = Baglanti.ANAHTAR_YANLIS
                bekle(10 * 60_000L)
                continue
            }
            _baglanti.value = Baglanti.KAPALI
            bekle(bekleme)
            bekleme = (bekleme * 2).coerceAtMost(60_000L)
        }
    }

    // ---------- bulma ve eşleşme ----------

    private const val BULMA_PORT = 47802

    /**
     * Samsung'u bulur: önce son bilinen adres ve ağ geçidi (Samsung'un erişim noktasındayken ağ geçidi
     * Samsung'dur), yanıt yoksa bu ağdaki /24 adreslerin hepsine tek "hat-kim?" paketi. Samsung ekran
     * kapalıyken yayın paketlerini almadığı için yayın kullanılmaz. Yalnız bağlantı yokken çalışır.
     */
    fun bul(): String? {
        val ctx = uygulama ?: return null
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val ag = cm.allNetworks.firstOrNull {
            cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } ?: return null
        val lp = cm.getLinkProperties(ag) ?: return null
        val adaylar = LinkedHashSet<InetAddress>()
        runCatching { if (Tercih.adres.isNotBlank()) adaylar += InetAddress.getByName(Tercih.adres) }
        lp.routes.mapNotNull { it.gateway }.filterIsInstance<java.net.Inet4Address>()
            .filter { !it.isAnyLocalAddress }.forEach { adaylar += it }
        val benim = lp.linkAddresses.map { it.address }.filterIsInstance<java.net.Inet4Address>().firstOrNull()
        java.net.DatagramSocket().use { d ->
            runCatching { ag.bindSocket(d) }
            d.soTimeout = 400
            val soru = "hat-kim?".toByteArray()
            fun sor(hedefler: Collection<InetAddress>, sure: Long): String? {
                hedefler.forEach { runCatching { d.send(java.net.DatagramPacket(soru, soru.size, it, BULMA_PORT)) } }
                val son = System.currentTimeMillis() + sure
                val b = ByteArray(64)
                while (System.currentTimeMillis() < son) {
                    val p = java.net.DatagramPacket(b, b.size)
                    try { d.receive(p) } catch (_: SocketTimeoutException) { continue }
                    if (String(b, 0, p.length).startsWith("hat-kopru")) return p.address.hostAddress
                }
                return null
            }
            sor(adaylar, 800)?.let { return it }
            if (benim != null) {
                val o = benim.address
                val tum = (1..254).filter { it != (o[3].toInt() and 0xff) }.map {
                    InetAddress.getByAddress(byteArrayOf(o[0], o[1], o[2], it.toByte()))
                }
                sor(tum, 1500)?.let { return it }
            }
        }
        return null
    }

    sealed class EslesmeSonucu {
        object KodBekleniyor : EslesmeSonucu()
        object Tamam : EslesmeSonucu()
        data class Hata(val neden: String) : EslesmeSonucu()
    }

    @Volatile private var eslesmeSoketi: Socket? = null
    @Volatile private var eslesmeYazici: PrintWriter? = null
    @Volatile private var eslesmeOkuyucu: BufferedReader? = null

    /** Eşleşmeyi başlatır: Samsung bulunur, ekranında 6 haneli kod çıkar. Ağ işi; ana iş parçacığında çağırma. */
    fun eslesmeBaslat(): EslesmeSonucu {
        eslesmeBitir()
        val adres = bul() ?: return EslesmeSonucu.Hata("bulunamadı")
        return try {
            val s = Socket()
            s.connect(InetSocketAddress(adres, PORT), 5000)
            s.soTimeout = 130_000
            val r = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
            val w = PrintWriter(OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8), true)
            w.println("eşleş")
            if (r.readLine() != "kod bekleniyor") { s.close(); return EslesmeSonucu.Hata("yanıt") }
            eslesmeSoketi = s; eslesmeYazici = w; eslesmeOkuyucu = r
            Tercih.adres = adres
            EslesmeSonucu.KodBekleniyor
        } catch (e: Exception) {
            EslesmeSonucu.Hata(e.message ?: "bağlantı")
        }
    }

    /** Kullanıcının yazdığı kodu gönderir. Doğruysa anahtar ve erişim noktası kaydedilir, bağlantı başlar. */
    fun kodGonder(kod: String): EslesmeSonucu {
        val w = eslesmeYazici ?: return EslesmeSonucu.Hata("başlamadı")
        val r = eslesmeOkuyucu ?: return EslesmeSonucu.Hata("başlamadı")
        return try {
            w.println("kod ${kod.filter { it.isDigit() }}")
            val y = r.readLine() ?: return EslesmeSonucu.Hata("kapandı").also { eslesmeBitir() }
            val p = y.split(' ')
            if (p.size >= 5 && p[0] == "anahtar") {
                Tercih.anahtar = p[1]
                Ag.kaydet(coz(p[2]), coz(p[3]), p[4])
                eslesmeBitir()
                yenidenBaglan()
                EslesmeSonucu.Tamam
            } else EslesmeSonucu.Hata("kod")
        } catch (e: Exception) {
            eslesmeBitir()
            EslesmeSonucu.Hata(e.message ?: "bağlantı")
        }
    }

    private fun coz(v: String): String = java.net.URLDecoder.decode(v, "UTF-8")

    fun eslesmeBitir() {
        runCatching { eslesmeSoketi?.close() }
        eslesmeSoketi = null; eslesmeYazici = null; eslesmeOkuyucu = null
    }

    private val gelenRehber = ArrayList<Kisi>()
    private val gelenGecmis = ArrayList<Kayit>()

    private fun isle(satir: String) {
        when {
            satir.startsWith("arama ") -> {
                val p = satir.removePrefix("arama ").split(' ', limit = 2)
                val hal = when (p[0]) {
                    "çalıyor" -> AramaHali.CALIYOR
                    "aranıyor" -> AramaHali.ARANIYOR
                    "görüşmede" -> AramaHali.GORUSMEDE
                    else -> AramaHali.BOSTA
                }
                val onceki = _arama.value
                // Samsung numarayı yalnız çalarken söyler; görüşmeye geçince eski numara kalır.
                val numara = p.getOrNull(1)?.trim().orEmpty().ifEmpty { if (hal == AramaHali.BOSTA) "" else onceki.numara }
                _arama.value = Arama(hal, numara)
                if (hal == AramaHali.BOSTA && onceki.hal != AramaHali.BOSTA) {
                    thread(isDaemon = true) { Thread.sleep(1500); giden.offer("geçmiş") }
                }
            }
            satir == "köprü açık" -> _kopruAcik.value = true
            satir == "köprü kapalı" -> _kopruAcik.value = false
            satir.startsWith("kişi\t") -> {
                val p = satir.split('\t')
                if (p.size >= 3 && p[2].isNotBlank()) gelenRehber.add(Kisi(p[1].ifBlank { p[2] }, p[2],
                    p.getOrNull(3)?.toLongOrNull() ?: 0, p.getOrNull(4) == "1"))
            }
            satir.startsWith("foto ") -> {
                val p = satir.split(' ', limit = 3)
                val id = p.getOrNull(1)?.toLongOrNull()
                if (id != null && p.size == 3) Foto.geldi(id, if (p[2] == "-") null else runCatching {
                    android.util.Base64.decode(p[2], android.util.Base64.DEFAULT)
                }.getOrNull())
            }
            satir.startsWith("bitti rehber") -> {
                val l = gelenRehber.distinctBy { it.ad + "|" + numaraAnahtari(it.numara) }
                gelenRehber.clear()
                _rehber.value = l
                Tercih.rehberYaz(l)
                // Geçmişteki adlar rehberden tamamlansın.
                _gecmis.value = _gecmis.value.map { if (it.ad.isBlank()) it.copy(ad = kisiAdi(it.numara).orEmpty()) else it }
            }
            satir.startsWith("kayıt\t") -> {
                val p = satir.split('\t')
                if (p.size >= 6) {
                    val tur = when (p[3]) {
                        "1" -> KayitTuru.GELEN
                        "2" -> KayitTuru.GIDEN
                        "3" -> KayitTuru.CEVAPSIZ
                        else -> KayitTuru.REDDEDILEN
                    }
                    gelenGecmis.add(Kayit(p[1], p[2].ifBlank { kisiAdi(p[1]).orEmpty() }, tur,
                        p[4].toLongOrNull() ?: 0L, p[5].toIntOrNull() ?: 0))
                }
            }
            satir.startsWith("bitti geçmiş") -> {
                val l = gelenGecmis.toList()
                gelenGecmis.clear()
                _gecmis.value = l
                Tercih.gecmisYaz(l)
            }
            satir.startsWith("ağ ") -> {
                val p = satir.split(' ')
                if (p.size >= 4) Ag.kaydet(coz(p[1]), coz(p[2]), p[3])
            }
            satir.startsWith("hata") -> Log.w(TAG, satir)
        }
    }
}
