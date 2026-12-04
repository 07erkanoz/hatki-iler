package com.erkan.hat

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract

/** Kişinin WhatsApp satırları (rehberde WhatsApp'ın eklediği veri). Bulunamayan eylem null'dır. */
data class WhatsApp(val mesaj: Intent?, val sesli: Intent?, val goruntulu: Intent?) {
    val varMi get() = mesaj != null || sesli != null || goruntulu != null
}

/** Rehber düzenleme ve WhatsApp yönlendirmeleri. Kişiyi Google Kişiler düzenler (hesap seçimi orada yapılır). */
object Kisiler {
    private val paketler = listOf("com.whatsapp", "com.whatsapp.w4b")
    private const val GOOGLE_KISILER = "com.google.android.contacts"

    private fun yuklu(c: Context, p: String) = runCatching { c.packageManager.getPackageInfo(p, 0); true }.getOrDefault(false)

    /** Arka planda çağrılmalı: rehber sorgusu yapar. */
    fun whatsapp(c: Context, numara: String, kisiId: Long): WhatsApp {
        val paket = paketler.firstOrNull { yuklu(c, it) } ?: return WhatsApp(null, null, null)
        val bulunan = HashMap<String, Intent>()
        if (kisiId > 0) runCatching {
            c.contentResolver.query(ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID, ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1),
                ContactsContract.Data.CONTACT_ID + "=? AND " + ContactsContract.Data.MIMETYPE + " LIKE 'vnd.android.cursor.item/vnd.com.whatsapp%'",
                arrayOf(kisiId.toString()), null)?.use { k ->
                while (k.moveToNext()) {
                    val tur = k.getString(1).orEmpty()
                    // Birden çok numaralı kişide yalnız bu numaranın satırı alınır.
                    val veri = k.getString(2).orEmpty().substringBefore('@')
                    if (veri.isNotBlank() && !ayniNumara(veri, numara)) continue
                    val ad = when {
                        tur.endsWith(".profile") -> "mesaj"
                        tur.endsWith(".voip.call") -> "sesli"
                        tur.endsWith(".video.call") -> "goruntulu"
                        else -> continue
                    }
                    val pk = if (tur.contains(".w4b")) "com.whatsapp.w4b" else "com.whatsapp"
                    bulunan[ad] = Intent(Intent.ACTION_VIEW).setDataAndType(
                        ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, k.getLong(0)), tur).setPackage(pk)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }
        // Rehberde WhatsApp satırı yoksa mesaj yine numarayla açılabilir (wa.me).
        val mesaj = bulunan["mesaj"] ?: uluslararasi(numara)?.let {
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$it")).setPackage(paket).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return WhatsApp(mesaj, bulunan["sesli"], bulunan["goruntulu"])
    }

    /** 0532… → 90532…; +90… → 90…; başka biçimde null. */
    private fun uluslararasi(numara: String): String? {
        val r = numara.filter { it.isDigit() }
        return when {
            numara.trim().startsWith("+") && r.length >= 10 -> r
            r.startsWith("00") && r.length > 11 -> r.drop(2)
            r.length == 11 && r.startsWith("0") -> "9$r"
            r.length == 10 && r.startsWith("5") -> "90$r"
            r.length == 12 && r.startsWith("90") -> r
            else -> null
        }
    }

    private fun googleIle(c: Context, i: Intent): Intent =
        if (yuklu(c, GOOGLE_KISILER) && i.setPackage(GOOGLE_KISILER).resolveActivity(c.packageManager) != null) i else i.setPackage(null)

    /** Rehberdeki kişiyi düzenleme ekranı. */
    fun duzenle(c: Context, kisiId: Long) {
        val i = Intent(Intent.ACTION_EDIT, ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, kisiId))
            .putExtra("finishActivityOnSaveCompleted", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { c.startActivity(googleIle(c, i)) }
    }

    /** Yeni kişi: Hat'ın kendi kaydet ekranı (kayıt yeri seçimli). Başka pencereden (görüşme ekranı) çağrılırsa Hat öne gelir. */
    fun yeni(c: Context, numara: String = "") {
        MainActivity.kaydedilecek.value = numara
        var a: Context? = c
        while (a is android.content.ContextWrapper && a !is android.app.Activity) a = a.baseContext
        if (a !is MainActivity) runCatching {
            c.startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        }
    }

    /** Sistemin kişi ekleme ekranı (numara dolu gelir); Google Kişiler hangi hesaba kaydedileceğini sorar. */
    fun sistemdeYeni(c: Context, numara: String = "") {
        val i = Intent(ContactsContract.Intents.Insert.ACTION).setType(ContactsContract.RawContacts.CONTENT_TYPE)
            .apply { if (numara.isNotBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, numara) }
            .putExtra("finishActivityOnSaveCompleted", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { c.startActivity(googleIle(c, i)) }
    }

    fun ac(c: Context, i: Intent?) { if (i != null) runCatching { c.startActivity(i) } }

    /** WhatsApp (ya da WhatsApp Business) yüklü mü. */
    fun whatsappVar(c: Context): Boolean = paketler.any { yuklu(c, it) }

    /**
     * Numaraya WhatsApp sohbeti açar (rehberde kayıtlı olmasa da). Numara uluslararası biçime çevrilir
     * (0544… → 90544…, ülke SIM'den).
     */
    fun whatsappMesaj(c: Context, numara: String): Boolean {
        val paket = paketler.firstOrNull { yuklu(c, it) } ?: return false
        val ulke = runCatching { c.getSystemService(android.telephony.TelephonyManager::class.java).simCountryIso.uppercase() }
            .getOrNull().orEmpty().ifBlank { "TR" }
        val e164 = android.telephony.PhoneNumberUtils.formatNumberToE164(numara, ulke) ?: numara
        val rakam = e164.filter { it.isDigit() }.ifBlank { return false }
        return runCatching {
            c.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/$rakam")).setPackage(paket)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }

    /** Numarayı (ve varsa adı) paylaşım sayfasıyla gönderir. */
    fun numaraPaylas(c: Context, ad: String?, numara: String) {
        val metin = listOfNotNull(ad?.takeIf { it.isNotBlank() && it != numara }, numara).joinToString("\n")
        runCatching {
            c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, metin), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
