package com.erkan.hat

import android.telecom.Call
import android.telecom.CallScreeningService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Gelen arama kuralları: gizli numara, rehberde olmayan, ön ek ve "spam" işaretlenen numaralar. Hepsi telefonda
 * tutulur; ilk açılışta hiçbir kural yoktur (her şey çalar). Rehberdeki kişiler kurallara hiç takılmaz.
 */
object AramaKurallari {
    enum class Eylem { CALSIN, SESSIZ, REDDET }
    enum class Neden { GIZLI, REHBERDE_YOK, ON_EK, SPAM }
    data class OnEk(val onek: String, val eylem: Eylem)
    data class Karar(val eylem: Eylem, val neden: Neden)
    /** Kural yüzünden sessiz geçen ya da reddedilen arama (geçmişte etiket için). */
    data class Gecen(val anahtar: String, val zaman: Long, val eylem: Eylem, val neden: Neden)

    private const val TEKRAR_SURESI = 2 * 60 * 1000L

    private val _surum = MutableStateFlow(0)
    val surum: StateFlow<Int> = _surum
    private fun degisti() { _surum.value++ }

    var gizli: Eylem
        get() = Eylem.entries[Tercih.sayi("kural_gizli", 0).coerceIn(0, 2)]
        set(v) { Tercih.sayiYaz("kural_gizli", v.ordinal); degisti() }
    var rehberdeYok: Eylem
        get() = Eylem.entries[Tercih.sayi("kural_rehbersiz", 0).coerceIn(0, 2)]
        set(v) { Tercih.sayiYaz("kural_rehbersiz", v.ordinal); degisti() }
    var tekrarGecsin: Boolean
        get() = Tercih.sayi("kural_tekrar", 1) == 1
        set(v) { Tercih.sayiYaz("kural_tekrar", if (v) 1 else 0); degisti() }

    var onekler: List<OnEk>
        get() = Tercih.metin("kural_onekler").split('\n').mapNotNull { s ->
            val p = s.split('=')
            val e = p.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..2 } ?: return@mapNotNull null
            OnEk(p[0], Eylem.entries[e])
        }
        set(v) { Tercih.metinYaz("kural_onekler", v.joinToString("\n") { "${it.onek}=${it.eylem.ordinal}" }); degisti() }

    /** Ön eki kullanıcı yazdığı gibi saklar: "+44", "0044" → "+44"; "850" → "0850". */
    fun onEkDuzelt(girdi: String): String? {
        val t = girdi.trim().replace(Regex("[\\s()\\-.]"), "")
        val r = t.filter { it.isDigit() }
        if (r.isEmpty()) return null
        return when {
            t.startsWith("+") -> "+$r"
            r.startsWith("00") -> "+" + r.drop(2)
            r.startsWith("0") -> r
            else -> "0$r"
        }.takeIf { it.length in 2..8 }
    }

    fun onEkEkle(onek: String, eylem: Eylem) { onekler = onekler.filterNot { it.onek == onek } + OnEk(onek, eylem) }
    fun onEkSil(onek: String) { onekler = onekler.filterNot { it.onek == onek } }

    /** Numaranın [onek] ile başlayıp başlamadığı; "+90" ile "0" yazımları birbirine çevrilir. */
    internal fun onEkUyar(onek: String, numara: String, simUlkesi: String = "TR"): Boolean {
        val t = numara.trim().replace(Regex("[\\s()\\-.]"), "")
        val r = t.filter { it.isDigit() }
        if (r.isEmpty()) return false
        val uluslararasi = when {
            t.startsWith("+") -> "+$r"
            r.startsWith("00") -> "+" + r.drop(2)
            r.startsWith("0") && simUlkesi.equals("TR", true) -> "+90" + r.drop(1)
            else -> null
        }
        val ulusal = when {
            uluslararasi?.startsWith("+90") == true -> "0" + uluslararasi.drop(3)
            r.startsWith("0") -> r
            else -> null
        }
        return if (onek.startsWith("+")) uluslararasi?.startsWith(onek) == true else ulusal?.startsWith(onek) == true
    }

    private var spamOnbellek: Set<String>? = null
    private fun spamListesi(): Set<String> = spamOnbellek ?: Tercih.metin("spam_numaralar").split('\n')
        .filter { it.isNotBlank() }.toSet().also { spamOnbellek = it }
    fun spamMi(numara: String): Boolean = numaraAnahtari(numara).let { it.length >= 7 && it in spamListesi() }
    fun spamDegistir(numara: String) {
        val k = numaraAnahtari(numara)
        if (k.length < 7) return
        val l = spamListesi().let { if (k in it) it - k else it + k }
        spamOnbellek = l
        Tercih.metinYaz("spam_numaralar", l.joinToString("\n"))
        degisti()
    }

    fun spamSayisi(): Int = spamListesi().size
    fun spamTemizle() { spamOnbellek = emptySet(); Tercih.metinYaz("spam_numaralar", ""); degisti() }

    /**
     * Gelen aramaya ne olacağı; null ise çalar. [sonKuralAnlari]: bu numaranın en son kurala takıldığı an
     * ("tekrar arayan geçsin" için).
     */
    internal fun karar(
        numara: String?, gizliNumara: Boolean, rehberde: Boolean, sonKuralAni: Long?, simdi: Long,
        gizliEylem: Eylem = gizli, rehbersizEylem: Eylem = rehberdeYok, tekrar: Boolean = tekrarGecsin,
        onEkler: List<OnEk> = onekler, spam: (String) -> Boolean = ::spamMi, simUlkesi: String = "TR",
    ): Karar? {
        if (rehberde) return null
        if (tekrar && sonKuralAni != null && simdi - sonKuralAni in 0..TEKRAR_SURESI) return null
        if (gizliNumara || numara.isNullOrBlank()) return if (gizliEylem == Eylem.CALSIN) null else Karar(gizliEylem, Neden.GIZLI)
        if (spam(numara)) return Karar(Eylem.SESSIZ, Neden.SPAM)
        // En uzun eşleşen ön ek geçerli (+44 ile +447 ayrı kural olabilir).
        onEkler.filter { onEkUyar(it.onek, numara, simUlkesi) }.maxByOrNull { it.onek.length }?.let { return Karar(it.eylem, Neden.ON_EK) }
        return if (rehbersizEylem == Eylem.CALSIN) null else Karar(rehbersizEylem, Neden.REHBERDE_YOK)
    }

    // --- Kurala takılan aramaların kaydı (son 300) ---
    private var gecenOnbellek: List<Gecen>? = null
    fun gecenler(): List<Gecen> = gecenOnbellek ?: Tercih.metin("kural_gecenler").split('\n').mapNotNull { s ->
        val p = s.split('|')
        if (p.size != 4) null else runCatching {
            Gecen(p[0], p[1].toLong(), Eylem.entries[p[2].toInt()], Neden.entries[p[3].toInt()])
        }.getOrNull()
    }.also { gecenOnbellek = it }

    internal fun gecenEkle(g: Gecen) {
        val l = (listOf(g) + gecenler()).take(300)
        gecenOnbellek = l
        Tercih.metinYaz("kural_gecenler", l.joinToString("\n") { "${it.anahtar}|${it.zaman}|${it.eylem.ordinal}|${it.neden.ordinal}" })
        degisti()
    }

    /** Geçmişteki kaydın kurala takılıp takılmadığı (numara ve ±90 sn içinde zaman). Gizli numarada anahtar boş. */
    fun gecenBul(numara: String, zaman: Long): Gecen? {
        val k = numaraAnahtari(numara)
        return gecenler().firstOrNull { it.anahtar == k && kotlin.math.abs(it.zaman - zaman) < 90_000 }
    }

    fun sonKuralAni(numara: String?): Long? {
        val k = numaraAnahtari(numara.orEmpty())
        return gecenler().firstOrNull { it.anahtar == k }?.zaman
    }
}

/**
 * Hat'ın kuralları: varsayılan telefon uygulaması olarak Telecom gelen aramayı çalmadan önce buraya sorar.
 * Kullanıcının seçtiği spam uygulaması (Samsung, Truecaller…) bundan bağımsız, ayrıca çalışır.
 */
class HatAramaSuzgeci : CallScreeningService() {
    override fun onScreenCall(d: Call.Details) {
        val izin = CallResponse.Builder().build()
        if (d.callDirection != Call.Details.DIRECTION_INCOMING) { respondToCall(d, izin); return }
        val cevap = runCatching {
            Tercih.baslat(applicationContext)
            Telefon.baslat(applicationContext)
            val gizliNumara = d.handlePresentation != android.telecom.TelecomManager.PRESENTATION_ALLOWED
            val numara = d.handle?.schemeSpecificPart
            val rehberde = !numara.isNullOrBlank() && Telefon.kisiBul(numara) != null
            val simdi = System.currentTimeMillis()
            val karar = AramaKurallari.karar(numara, gizliNumara, rehberde, AramaKurallari.sonKuralAni(numara), simdi,
                simUlkesi = NumaraBilgisi.simUlkesi(applicationContext)) ?: return@runCatching izin
            AramaKurallari.gecenEkle(AramaKurallari.Gecen(numaraAnahtari(numara.orEmpty()), simdi, karar.eylem, karar.neden))
            when (karar.eylem) {
                AramaKurallari.Eylem.REDDET -> CallResponse.Builder().setDisallowCall(true).setRejectCall(true).build()
                AramaKurallari.Eylem.SESSIZ -> CallResponse.Builder().setSilenceCall(true).build()
                AramaKurallari.Eylem.CALSIN -> izin
            }
        }.getOrDefault(izin)
        respondToCall(d, cevap)
    }
}
