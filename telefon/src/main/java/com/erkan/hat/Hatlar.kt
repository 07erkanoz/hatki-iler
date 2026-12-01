package com.erkan.hat

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Arama yapabilen bir hat (fiziksel SIM ya da eSIM). [kimlik] Telecom hesap kimliği (arama kaydındaki
 * PHONE_ACCOUNT_ID ile aynı), [sira] 1'den başlayan yuva numarası, [renk] ARGB.
 */
data class SimHat(
    val kimlik: String, val tutamac: PhoneAccountHandle, val sira: Int, val ad: String,
    val numara: String, val esim: Boolean, val renk: Int,
    /** Şebeke / operatör adı (Turkcell, Vodafone…); bilinmiyorsa boş. */
    val operator: String = "",
)

/** Giden aramada hangi hattın kullanılacağı. SISTEM: Android'in kendi ayarı (her seferinde sor dahil). */
enum class GidenHat { SISTEM, SOR, SIM1, SIM2, SON }

/** Çift SIM / eSIM: hatların listesi, renkleri, giden arama tercihi ve kişiye özel hat. */
object Hatlar {
    /** Hat renkleri: 1. hat mavi, 2. hat turuncu; Ayarlar'dan değiştirilebilir. */
    val Renkler = listOf(0xFF7CC4FF.toInt(), 0xFFFFB86B.toInt(), 0xFF6EE7B7.toInt(), 0xFFF29CB8.toInt(), 0xFFC4B5FD.toInt(), 0xFFF5D76E.toInt())

    private lateinit var ctx: Context
    private val sp by lazy { ctx.getSharedPreferences("hatlar", Context.MODE_PRIVATE) }
    private val _liste = MutableStateFlow<List<SimHat>>(emptyList())
    /** Arama yapabilen hatlar, yuva sırasıyla. İki ya da daha fazla ise çift hat arayüzü görünür. */
    val liste: StateFlow<List<SimHat>> = _liste

    fun baslat(c: Context) { ctx = c.applicationContext; yenile() }

    val coklu: Boolean get() = _liste.value.size >= 2

    @SuppressLint("MissingPermission")
    fun yenile() {
        if (!::ctx.isInitialized) return
        val telecom = ctx.getSystemService(TelecomManager::class.java)
        val tm = ctx.getSystemService(TelephonyManager::class.java)
        val sm = ctx.getSystemService(SubscriptionManager::class.java)
        val hesaplar = runCatching { telecom.callCapablePhoneAccounts }.getOrDefault(emptyList())
        val abonelikler = runCatching { sm.activeSubscriptionInfoList.orEmpty() }.getOrDefault(emptyList())
        _liste.value = hesaplar.mapIndexedNotNull { i, h ->
            val hesap = runCatching { telecom.getPhoneAccount(h) }.getOrNull() ?: return@mapIndexedNotNull null
            val altId = if (Build.VERSION.SDK_INT >= 30) runCatching { tm.getSubscriptionId(h) }.getOrDefault(-1) else -1
            val abone = abonelikler.firstOrNull { it.subscriptionId == altId }
            val sira = (abone?.simSlotIndex?.takeIf { it >= 0 }?.plus(1)) ?: (i + 1)
            val numara = runCatching {
                if (Build.VERSION.SDK_INT >= 33 && abone != null) sm.getPhoneNumber(abone.subscriptionId)
                else @Suppress("DEPRECATION") abone?.number
            }.getOrNull().orEmpty().ifBlank { hesap.address?.schemeSpecificPart.orEmpty() }
            val ad = (abone?.displayName?.toString() ?: hesap.label?.toString()).orEmpty().ifBlank { "SIM $sira" }
            val operator = runCatching {
                (if (altId >= 0) tm.createForSubscriptionId(altId) else tm).networkOperatorName
            }.getOrNull().orEmpty().ifBlank { abone?.carrierName?.toString().orEmpty() }.trim()
            SimHat(h.id, h, sira, ad, numara, abone?.isEmbedded == true,
                sp.getInt("renk_${h.id}", Renkler[(sira - 1).coerceIn(0, 1)]), operator)
        }.sortedBy { it.sira }
    }

    /** "SIM 1", "SIM", "Slot 2" gibi bilgi taşımayan hat etiketleri. */
    fun genelAd(ad: String): Boolean = Regex("""^\s*(e?SIM|Slot|Yuva|Hat)\s*\d*\s*$""", RegexOption.IGNORE_CASE).matches(ad)

    fun bul(kimlik: String?): SimHat? = kimlik?.let { k -> _liste.value.firstOrNull { it.kimlik == k } }
    fun bul(h: PhoneAccountHandle?): SimHat? = h?.let { bul(it.id) }

    fun renkDegistir(kimlik: String, renk: Int) { sp.edit().putInt("renk_$kimlik", renk).apply(); yenile() }

    var giden: GidenHat
        get() = GidenHat.entries.getOrElse(sp.getInt("giden", 0)) { GidenHat.SISTEM }
        set(v) = sp.edit().putInt("giden", v.ordinal).apply()

    var kisiyeOzel: Boolean
        get() = sp.getBoolean("kisiye_ozel", true)
        set(v) = sp.edit().putBoolean("kisiye_ozel", v).apply()

    fun kisiHatti(numara: String): SimHat? =
        if (!kisiyeOzel) null else bul(sp.getString("kisi_" + numaraAnahtari(numara), null))

    fun kisiHattiYaz(numara: String, hat: SimHat?) {
        val k = "kisi_" + numaraAnahtari(numara).ifBlank { return }
        sp.edit().apply { if (hat == null) remove(k) else putString(k, hat.kimlik) }.apply()
    }

    fun sonKullanilanYaz(hat: SimHat) = sp.edit().putString("son", hat.kimlik).apply()
    val sonKullanilan: String? get() = if (::ctx.isInitialized) sp.getString("son", null) else null

    /**
     * Bu numara için Hat'ın kendisi hangi hattı seçmeli: kişiye özel tercih, sonra genel tercih. null ve [sor] false
     * ise Android'in kendi ayarı geçerlidir (o da "her seferinde sor" ise arama ekranında seçim sayfası açılır).
     */
    data class Karar(val hat: SimHat?, val sor: Boolean)

    fun karar(numara: String): Karar {
        val l = _liste.value
        if (l.size < 2) return Karar(null, false)
        kisiHatti(numara)?.let { return Karar(it, false) }
        return when (giden) {
            GidenHat.SISTEM -> Karar(null, false)
            GidenHat.SOR -> Karar(null, true)
            GidenHat.SIM1 -> Karar(l.firstOrNull { it.sira == 1 } ?: l[0], false)
            GidenHat.SIM2 -> Karar(l.firstOrNull { it.sira == 2 } ?: l[1], false)
            GidenHat.SON -> Karar(bul(sp.getString("son", null)), bul(sp.getString("son", null)) == null)
        }
    }

    /** Samsung'un eSIM ekleme / yönetme ekranı; yoksa SIM ayarları. */
    fun esimAyarlariniAc(c: Context) {
        val adaylar = buildList {
            if (Build.VERSION.SDK_INT >= 33) add(Intent(Settings.ACTION_MANAGE_ALL_SIM_PROFILES_SETTINGS))
            add(Intent(android.telephony.euicc.EuiccManager.ACTION_MANAGE_EMBEDDED_SUBSCRIPTIONS))
            add(Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS))
            add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        }
        for (i in adaylar) if (runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
}
