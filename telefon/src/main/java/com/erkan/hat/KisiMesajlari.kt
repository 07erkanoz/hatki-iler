package com.erkan.hat

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Görüşme ekranının Mesajlar sekmesindeki tek satır. [ben]: kullanıcının gönderdiği (yalnız SMS'te olur). */
data class PanelMesaji(val whatsapp: Boolean, val metin: String, val zaman: Long, val ben: Boolean = false, val grup: String? = null)

/** WhatsApp bildiriminden çıkan tek mesaj: gönderenin WhatsApp'taki adı (çoğunlukla rehberdeki ad). */
data class WaMesaji(val gonderen: String, val metin: String, val zaman: Long, val grup: String? = null)

/**
 * WhatsApp mesajları: WhatsApp içeriği başka uygulamalara açmaz; Hat yalnız bildirime düşen mesajları
 * (bildirim erişimi verildiği andan itibaren) kendi dosyasında saklar. Son 30 gün, en çok 600 mesaj.
 */
object WhatsappMesajlari {
    val paketler = setOf("com.whatsapp", "com.whatsapp.w4b")
    private const val SURE = 30L * 24 * 60 * 60 * 1000
    private const val EN_COK = 600

    private val _surum = MutableStateFlow(0)
    val surum: StateFlow<Int> = _surum
    @Volatile private var liste: List<WaMesaji>? = null

    private fun dosya(c: Context) = File(c.filesDir, "wa_mesajlari.json")

    private fun yukle(c: Context): List<WaMesaji> {
        liste?.let { return it }
        val l = runCatching {
            val a = JSONArray(dosya(c).readText())
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                WaMesaji(o.getString("g"), o.getString("m"), o.getLong("z"), o.optString("r").ifBlank { null })
            }
        }.getOrDefault(emptyList())
        liste = l
        return l
    }

    @Synchronized
    fun ekle(c: Context, yeni: List<WaMesaji>, simdi: Long = System.currentTimeMillis()) {
        if (yeni.isEmpty()) return
        val eski = yukle(c)
        val birlesik = birlestir(eski, yeni, simdi)
        if (birlesik == eski) return
        liste = birlesik
        runCatching {
            val a = JSONArray()
            birlesik.forEach { m ->
                a.put(JSONObject().put("g", m.gonderen).put("m", m.metin).put("z", m.zaman).apply { m.grup?.let { put("r", it) } })
            }
            dosya(c).writeText(a.toString())
        }
        _surum.value++
    }

    /** Aynı mesaj (gönderen + zaman + metin) bildirim her güncellendiğinde yeniden gelir: bir kez tutulur. */
    internal fun birlestir(eski: List<WaMesaji>, yeni: List<WaMesaji>, simdi: Long): List<WaMesaji> {
        val sinir = simdi - SURE
        val gorulen = HashSet<Triple<String, Long, String>>()
        return (eski + yeni).filter { it.zaman >= sinir && gorulen.add(Triple(it.gonderen, it.zaman, it.metin)) }
            .sortedByDescending { it.zaman }.take(EN_COK)
    }

    /** Bu kişiden gelenler: WhatsApp adı rehberdeki adla ya da (kayıtsızsa) numarayla eşleşir. */
    fun kisininki(c: Context, numara: String, rehberAdi: String?): List<WaMesaji> =
        yukle(c).filter { eslesir(it.gonderen, numara, rehberAdi) }

    internal fun eslesir(gonderen: String, numara: String, rehberAdi: String?): Boolean {
        val g = gonderen.trim()
        if (g.isEmpty()) return false
        if (!rehberAdi.isNullOrBlank() && g.equals(rehberAdi.trim(), ignoreCase = true)) return true
        return numaraAnahtari(g).length >= 7 && ayniNumara(g, numara)
    }

    /** "Aile (3 mesaj)" → "Aile". */
    internal fun grupAdi(baslik: String?): String? =
        baslik?.replace(Regex("""\s*\(\d+[^)]*\)\s*$"""), "")?.trim()?.ifBlank { null }

    fun erisimVar(c: Context): Boolean =
        androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)

    /** Bildirim erişimi sayfası: Android 11+ doğrudan Hat'ın satırı açılır. */
    fun erisimIste(c: Context) {
        val bilesen = ComponentName(c, HatBildirimDinleyici::class.java).flattenToString()
        val dogrudan = android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, bilesen)
        val genel = android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        val ilk = if (android.os.Build.VERSION.SDK_INT >= 30) dogrudan else genel
        if (runCatching { c.startActivity(ilk) }.isFailure) runCatching { c.startActivity(genel) }
    }
}

/** WhatsApp bildirimlerini okur; başka hiçbir uygulamanın bildirimine bakmaz, bildirimleri değiştirmez. */
class HatBildirimDinleyici : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in WhatsappMesajlari.paketler) return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.category == Notification.CATEGORY_CALL) return
        val mesajlar = runCatching { ayikla(n, sbn.postTime) }.getOrDefault(emptyList())
        WhatsappMesajlari.ekle(applicationContext, mesajlar)
    }

    private fun ayikla(n: Notification, zaman: Long): List<WaMesaji> {
        val e = n.extras
        val grup = if (e.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION))
            WhatsappMesajlari.grupAdi(e.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()) else null
        @Suppress("DEPRECATION")
        val dizi = e.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (dizi != null) {
            return Notification.MessagingStyle.Message.getMessagesFromBundleArray(dizi).mapNotNull { m ->
                // Göndereni olmayan, kullanıcının kendi (bildirimden verdiği) yanıtıdır: alınmaz.
                val kim = m.senderPerson?.name?.toString() ?: return@mapNotNull null
                val metin = m.text?.toString()?.trim().orEmpty().ifBlank { return@mapNotNull null }
                WaMesaji(kim, metin, m.timestamp.takeIf { it > 0 } ?: zaman, grup)
            }
        }
        if (n.category != null && n.category != Notification.CATEGORY_MESSAGE) return emptyList()
        val kim = e.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val metin = e.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (kim.isEmpty() || metin.isEmpty()) return emptyList()
        return listOf(WaMesaji(kim, metin, zaman, grup))
    }
}

/** Bu numarayla son 30 günün SMS'leri (gelen ve giden). İzin yoksa boş. */
object SmsGecmisi {
    fun izinVar(c: Context): Boolean =
        c.checkSelfPermission(android.Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    fun oku(c: Context, numara: String, simdi: Long = System.currentTimeMillis()): List<PanelMesaji> {
        if (!izinVar(c) || numaraAnahtari(numara).length < 4) return emptyList()
        val sinir = simdi - 30L * 24 * 60 * 60 * 1000
        val sonuc = ArrayList<PanelMesaji>()
        runCatching {
            c.contentResolver.query(Telephony.Sms.CONTENT_URI,
                arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE),
                "${Telephony.Sms.DATE} >= ?", arrayOf(sinir.toString()), "${Telephony.Sms.DATE} DESC")?.use { k ->
                while (k.moveToNext() && sonuc.size < 40) {
                    val adres = k.getString(0) ?: continue
                    if (!ayniNumara(adres, numara)) continue
                    val metin = k.getString(1)?.trim().orEmpty().ifBlank { continue }
                    val tur = k.getInt(3)
                    sonuc += PanelMesaji(false, metin, k.getLong(2), ben = tur != Telephony.Sms.MESSAGE_TYPE_INBOX)
                }
            }
        }
        return sonuc
    }
}

/** Rehberdeki kişinin ayrıntıları; Kişi sekmesi için. */
data class KisiAyrintisi(val kisiId: Long, val satirlar: List<Pair<String, String>>)

object KisiAyrintilari {
    /** Rehberde yoksa ya da izin yoksa null. [etiket]: satır adlarını (Cep, İş, E-posta…) verir. */
    fun oku(c: Context, numara: String, etiket: (tur: String, alt: Int, ozel: String?) -> String): KisiAyrintisi? {
        if (numara.isBlank() || c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED) return null
        val cr = c.contentResolver
        val arama = android.net.Uri.withAppendedPath(android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            android.net.Uri.encode(numara))
        val id = runCatching {
            cr.query(arama, arrayOf(android.provider.ContactsContract.PhoneLookup._ID), null, null, null)?.use {
                if (it.moveToFirst()) it.getLong(0) else null
            }
        }.getOrNull() ?: return null
        val telefonlar = ArrayList<Pair<String, String>>()
        val diger = ArrayList<Pair<Int, Pair<String, String>>>()
        val gorulen = HashSet<String>()
        runCatching {
            cr.query(android.provider.ContactsContract.Data.CONTENT_URI,
                arrayOf(android.provider.ContactsContract.Data.MIMETYPE, android.provider.ContactsContract.Data.DATA1,
                    android.provider.ContactsContract.Data.DATA2, android.provider.ContactsContract.Data.DATA3,
                    android.provider.ContactsContract.Data.DATA4),
                "${android.provider.ContactsContract.Data.CONTACT_ID} = ?", arrayOf(id.toString()), null)?.use { k ->
                while (k.moveToNext()) {
                    val tip = k.getString(0) ?: continue
                    val deger = k.getString(1)?.trim().orEmpty()
                    val alt = if (k.isNull(2)) 0 else k.getInt(2)
                    val ozel = k.getString(3)
                    when (tip) {
                        "vnd.android.cursor.item/phone_v2" -> if (deger.isNotEmpty() && gorulen.add(numaraAnahtari(deger).ifEmpty { deger }))
                            telefonlar += etiket("telefon", alt, ozel) to deger
                        "vnd.android.cursor.item/email_v2" -> if (deger.isNotEmpty() && gorulen.add(deger.lowercase()))
                            diger += 1 to (etiket("eposta", alt, ozel) to deger)
                        "vnd.android.cursor.item/organization" -> {
                            val unvan = k.getString(4)?.trim().orEmpty()
                            val metin = listOf(deger, unvan).filter { it.isNotEmpty() }.joinToString(" · ")
                            if (metin.isNotEmpty() && gorulen.add("o:$metin")) diger += 2 to (etiket("sirket", 0, null) to metin)
                        }
                        "vnd.android.cursor.item/postal-address_v2" -> if (deger.isNotEmpty() && gorulen.add("a:$deger"))
                            diger += 3 to (etiket("adres", alt, ozel) to deger.replace('\n', ' ').replace(Regex("\\s+"), " "))
                        "vnd.android.cursor.item/contact_event" -> if (alt == 3 && deger.isNotEmpty())
                            diger += 4 to (etiket("dogum", 0, null) to deger)
                        "vnd.android.cursor.item/note" -> if (deger.isNotEmpty())
                            diger += 5 to (etiket("not", 0, null) to deger)
                    }
                }
            }
        }
        return KisiAyrintisi(id, telefonlar + diger.sortedBy { it.first }.map { it.second })
    }
}
