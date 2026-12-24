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

    /** Rehberde WhatsApp'ın eklediği bir veri satırı. [ham]: WhatsApp'ın kendi ham kişisi. */
    internal data class WaSatiri(val id: Long, val tur: String, val veri: String, val ozet: String, val ham: Long)

    /**
     * Bu numaranın WhatsApp satırları (mesaj, sesli, görüntülü). WhatsApp satırın verisine çoğu zaman numarayı
     * ("90532…@s.whatsapp.net") yazar; yeni sürümlerde bazı kişilerde numara yerine gizli kimlik ("…@lid") olur. O
     * zaman numara, WhatsApp ham kişisinin telefon satırından ya da satırın özet yazısından anlaşılır. Hiçbiri yoksa
     * yalnız tek WhatsApp kaydı olan kişide satır kabul edilir; birden çok numaralı kişide yanlış numara aranmasın.
     */
    internal fun waSec(satirlar: List<WaSatiri>, hamTelefonlar: Map<Long, List<String>>, numara: String): Map<String, WaSatiri> {
        val tekKayit = satirlar.map { it.ham }.distinct().size == 1
        val sonuc = LinkedHashMap<String, WaSatiri>()
        for (s in satirlar) {
            val ad = when {
                s.tur.endsWith(".profile") -> "mesaj"
                s.tur.endsWith(".voip.call") -> "sesli"
                s.tur.endsWith(".video.call") -> "goruntulu"
                else -> continue
            }
            if (ad in sonuc) continue
            val kimlik = s.veri.substringBefore('@')
            val alan = s.veri.substringAfter('@', "")
            val numaraVerisi = kimlik.length >= 7 && kimlik.all { it.isDigit() || it == '+' } && alan != "lid"
            val uygun = when {
                numaraVerisi -> ayniNumara(kimlik, numara)
                !hamTelefonlar[s.ham].isNullOrEmpty() -> hamTelefonlar[s.ham]!!.any { ayniNumara(it, numara) }
                s.ozet.count { it.isDigit() } >= 7 -> ayniNumara(s.ozet.filter { it.isDigit() || it == '+' }, numara)
                else -> tekKayit
            }
            if (uygun) sonuc[ad] = s
        }
        return sonuc
    }

    private val waYazilan = java.util.Collections.synchronizedSet(HashSet<String>())

    /**
     * Arka planda çağrılmalı: rehber sorgusu yapar. WhatsApp'ın kaydı rehberde her zaman kişiyle birleşmez (ayrı kişi
     * olarak durabilir); bu yüzden kişinin kendisine ek olarak numarayla bulunan kişilere de bakılır.
     */
    fun whatsapp(c: Context, numara: String, kisiId: Long): WhatsApp {
        val paket = paketler.firstOrNull { yuklu(c, it) } ?: return WhatsApp(null, null, null)
        val kisiler = LinkedHashSet<Long>()
        if (kisiId > 0) kisiler += kisiId
        if (numara.any { it.isDigit() }) runCatching {
            c.contentResolver.query(Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(numara)),
                arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)?.use { k -> while (k.moveToNext()) kisiler += k.getLong(0) }
        }
        val satirlar = ArrayList<WaSatiri>()
        if (kisiler.isNotEmpty()) runCatching {
            c.contentResolver.query(ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID, ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1,
                    ContactsContract.Data.DATA3, ContactsContract.Data.RAW_CONTACT_ID),
                ContactsContract.Data.CONTACT_ID + " IN (" + kisiler.joinToString(",") + ") AND " +
                    ContactsContract.Data.MIMETYPE + " LIKE 'vnd.android.cursor.item/vnd.com.whatsapp%'",
                null, null)?.use { k ->
                while (k.moveToNext()) satirlar += WaSatiri(k.getLong(0), k.getString(1).orEmpty(), k.getString(2).orEmpty(),
                    k.getString(3).orEmpty(), k.getLong(4))
            }
        }
        // WhatsApp ham kişilerinin telefon satırları: veri numara değilse (gizli kimlik) numara buradan anlaşılır.
        val hamTelefonlar = HashMap<Long, MutableList<String>>()
        val hamlar = satirlar.map { it.ham }.distinct()
        if (hamlar.isNotEmpty()) runCatching {
            c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.RAW_CONTACT_ID, ContactsContract.CommonDataKinds.Phone.NUMBER),
                ContactsContract.CommonDataKinds.Phone.RAW_CONTACT_ID + " IN (" + hamlar.joinToString(",") + ")", null, null)?.use { k ->
                while (k.moveToNext()) hamTelefonlar.getOrPut(k.getLong(0)) { ArrayList() } += k.getString(1).orEmpty()
            }
        }
        val bulunan = waSec(satirlar, hamTelefonlar, numara).mapValues { (_, s) ->
            val pk = if (s.tur.contains(".w4b")) "com.whatsapp.w4b" else "com.whatsapp"
            Intent(Intent.ACTION_VIEW).setDataAndType(ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, s.id), s.tur)
                .setPackage(pk).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        // Yalnız sesli/görüntülü bulunamadığında ve numara başına bir kez: kayıt başka teşhis satırlarını itmesin.
        if (("sesli" !in bulunan || "goruntulu" !in bulunan) && kisiler.isNotEmpty() && waYazilan.add(numara)) HataKaydi.olay("whatsapp: ${kisiler.size} kişi · ${satirlar.size} satır · ${bulunan.keys.joinToString(",").ifEmpty { "eşleşmedi" }}" +
            satirlar.firstOrNull()?.let { " · örnek " + it.veri.substringAfter('@', "numarasız") }.orEmpty())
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
        val i = whatsappNiyeti(c, numara) ?: return false
        return runCatching { c.startActivity(i) }.isSuccess
    }

    /** Numaranın WhatsApp sohbetini açan niyet; WhatsApp yüklü değilse null. [yalnizGecerli]: 112, 1234 gibi uluslararası biçime çevrilemeyen numarada da null. */
    fun whatsappNiyeti(c: Context, numara: String, yalnizGecerli: Boolean = false): Intent? {
        val paket = paketler.firstOrNull { yuklu(c, it) } ?: return null
        val ulke = runCatching { c.getSystemService(android.telephony.TelephonyManager::class.java).simCountryIso.uppercase() }
            .getOrNull().orEmpty().ifBlank { "TR" }
        val e164 = android.telephony.PhoneNumberUtils.formatNumberToE164(numara, ulke) ?: if (yalnizGecerli) return null else numara
        val rakam = e164.filter { it.isDigit() }.ifBlank { return null }
        return Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/$rakam")).setPackage(paket)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
