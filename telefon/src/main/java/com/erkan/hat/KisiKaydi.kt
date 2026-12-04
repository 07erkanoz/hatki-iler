package com.erkan.hat

import android.accounts.AccountManager
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.Context
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds

/**
 * Hat'ın kendi kişi kaydı: rehberi olan hesaplar (Telefon, Samsung, Google, SIM…), varsayılan kayıt yeri, yeni kişi ve
 * var olan kişiye numara ekleme. Yazma izni (WRITE_CONTACTS) kişiye özel zil için zaten var.
 */
object KisiKaydi {
    /** Kayıt yeri. [tur] ve [ad] boşsa hesapsız (cihazda) kayıt. */
    data class Hesap(val tur: String, val ad: String, val etiket: String, val sayi: Int, val simMi: Boolean) {
        val anahtar get() = "$tur|$ad"
        val turu: HesapTuru get() = hesapTuru(tur)
    }

    enum class HesapTuru { TELEFON, SAMSUNG, GOOGLE, SIM, DIGER }

    data class Numara(val numara: String, val tur: Int = CommonDataKinds.Phone.TYPE_MOBILE)

    data class Form(
        val ad: String = "", val soyad: String = "", val numaralar: List<Numara> = emptyList(),
        val sirket: String = "", val unvan: String = "", val eposta: String = "", val foto: ByteArray? = null,
    ) {
        val bos get() = ad.isBlank() && soyad.isBlank() && sirket.isBlank()
        override fun equals(other: Any?) = other is Form && ad == other.ad && soyad == other.soyad && numaralar == other.numaralar &&
            sirket == other.sirket && unvan == other.unvan && eposta == other.eposta && foto.contentEquals(other.foto)
        override fun hashCode() = listOf(ad, soyad, numaralar, sirket, unvan, eposta).hashCode()
    }

    /** Ayar: "tur|ad" varsayılan kayıt yeri, "sor" her seferinde sor, boş henüz seçilmedi (ilk uygun hesap). */
    var varsayilan: String
        get() = Tercih.metin("kayit_yeri")
        set(v) = Tercih.metinYaz("kayit_yeri", v)
    const val SOR = "sor"

    /** Ayar: kaydettikten sonra 0 kişi sayfası, 1 listeye dön. */
    var sonra: Int
        get() = Tercih.sayi("kayit_sonra", 0)
        set(v) = Tercih.sayiYaz("kayit_sonra", v)

    /** Ayar: kartvizit okuma düğmesi. */
    var kartvizit: Boolean
        get() = Tercih.sayi("kayit_kartvizit", 1) == 1
        set(v) = Tercih.sayiYaz("kayit_kartvizit", if (v) 1 else 0)

    private val SAMSUNG_HESABI = "com.osp.app.signin"
    private val SAMSUNG_TELEFON = "vnd.sec.contact.phone"
    private val GOOGLE = "com.google"
    /** Mesajlaşma uygulamalarının kendi eşitleme hesapları: kayıt yeri olarak sunulmaz. */
    private val YAZILAMAZ = listOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram", "org.thoughtcrime.securesms", "com.viber",
        "com.skype", "com.facebook", "com.linkedin", "com.microsoft", "com.samsung.android.coreapps", "com.android.exchange")

    internal fun hesapTuru(tur: String): HesapTuru = when {
        tur.isEmpty() || tur == SAMSUNG_TELEFON || tur == "com.android.localphone" || tur.endsWith(".local") -> HesapTuru.TELEFON
        tur.startsWith("vnd.sec.contact.sim") || tur.contains(".sim") -> HesapTuru.SIM
        tur == SAMSUNG_HESABI -> HesapTuru.SAMSUNG
        tur == GOOGLE -> HesapTuru.GOOGLE
        else -> HesapTuru.DIGER
    }

    /** Listede sıra: Telefon, Samsung, Google, diğerleri, SIM. */
    internal fun sirala(l: List<Hesap>): List<Hesap> = l.sortedWith(compareBy<Hesap>({
        when (it.turu) { HesapTuru.TELEFON -> 0; HesapTuru.SAMSUNG -> 1; HesapTuru.GOOGLE -> 2; HesapTuru.DIGER -> 3; HesapTuru.SIM -> 4 }
    }, { it.ad }))

    /** Rehberi olan hesaplar: kişisi olanlar (sayılarıyla) ve kişi eşitlemesi yazılabilen hesaplar. Arka planda çağrılmalı. */
    fun hesaplar(c: Context): List<Hesap> {
        val sayilar = LinkedHashMap<Pair<String, String>, Int>()
        runCatching {
            c.contentResolver.query(ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts.ACCOUNT_TYPE, ContactsContract.RawContacts.ACCOUNT_NAME),
                ContactsContract.RawContacts.DELETED + "=0", null, null)?.use { k ->
                while (k.moveToNext()) {
                    val a = k.getString(0).orEmpty() to k.getString(1).orEmpty()
                    sayilar[a] = (sayilar[a] ?: 0) + 1
                }
            }
        }
        // Kişisi olmayan ama rehber eşitlemesi olan hesaplar (ör. yeni eklenmiş Google hesabı).
        runCatching {
            val am = AccountManager.get(c)
            ContentResolver.getSyncAdapterTypes().filter { it.authority == ContactsContract.AUTHORITY && it.supportsUploading() && it.isUserVisible }
                .forEach { t -> am.getAccountsByType(t.accountType).forEach { h -> sayilar.putIfAbsent(h.type to h.name, 0) } }
        }
        val l = sayilar.entries.filter { (h, _) -> YAZILAMAZ.none { h.first.startsWith(it) } }.map { (h, n) ->
            val tur = hesapTuru(h.first)
            Hesap(h.first, h.second, etiket(c, h.first, h.second), n, tur == HesapTuru.SIM)
        }
        // Samsung'da cihaz hesabı hep var; kişisi olmasa da kayıt yeri olarak sunulur. Başka cihazda hesapsız kayıt.
        val telefonVar = l.any { it.turu == HesapTuru.TELEFON }
        val ek = if (telefonVar) emptyList() else listOf(Hesap("", "", c.getString(R.string.kayit_telefon), 0, false))
        return sirala(l + ek)
    }

    private fun etiket(c: Context, tur: String, ad: String): String = when (hesapTuru(tur)) {
        HesapTuru.TELEFON -> c.getString(R.string.kayit_telefon)
        HesapTuru.SAMSUNG -> c.getString(R.string.kayit_samsung)
        HesapTuru.GOOGLE -> "Google"
        HesapTuru.SIM -> if (ad.any { it.isDigit() }) "SIM " + ad.filter { it.isDigit() }.take(1)
            else if (tur.endsWith("2")) "SIM 2" else "SIM"
        HesapTuru.DIGER -> runCatching {
            AccountManager.get(c).authenticatorTypes.firstOrNull { it.type == tur }?.let { d ->
                c.packageManager.getResourcesForApplication(d.packageName).getString(d.labelId)
            }
        }.getOrNull() ?: tur
    }

    /** Kaydet ekranında seçili gelecek hesap: ayardaki (listede varsa), yoksa Samsung, Google, Telefon sırasıyla ilk. "Sor"da null. */
    internal fun secili(l: List<Hesap>, ayar: String = varsayilan): Hesap? {
        if (ayar == SOR) return null
        l.firstOrNull { it.anahtar == ayar }?.let { return it }
        return l.firstOrNull { it.turu == HesapTuru.SAMSUNG } ?: l.firstOrNull { it.turu == HesapTuru.GOOGLE }
            ?: l.firstOrNull { it.turu == HesapTuru.TELEFON } ?: l.firstOrNull()
    }

    /** Yeni kişi. Başarıda rehberdeki kişi kimliği (bulunamazsa 0), hatada null. Arka planda çağrılmalı. */
    fun kaydet(c: Context, h: Hesap, f: Form): Long? {
        val ops = ArrayList<ContentProviderOperation>()
        ops += ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
            .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, h.tur.ifEmpty { null })
            .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, h.ad.ifEmpty { null }).build()
        fun veri(mime: String) = ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0).withValue(ContactsContract.Data.MIMETYPE, mime)
        if (h.simMi) {
            // SIM yalnız ad ve numara taşır.
            ops += veri(CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                .withValue(CommonDataKinds.StructuredName.DISPLAY_NAME, listOf(f.ad, f.soyad).filter { it.isNotBlank() }.joinToString(" ").trim()).build()
            f.numaralar.firstOrNull { it.numara.isNotBlank() }?.let {
                ops += veri(CommonDataKinds.Phone.CONTENT_ITEM_TYPE).withValue(CommonDataKinds.Phone.NUMBER, it.numara.trim())
                    .withValue(CommonDataKinds.Phone.TYPE, CommonDataKinds.Phone.TYPE_MOBILE).build()
            }
        } else {
            ops += veri(CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                .withValue(CommonDataKinds.StructuredName.GIVEN_NAME, f.ad.trim().ifEmpty { null })
                .withValue(CommonDataKinds.StructuredName.FAMILY_NAME, f.soyad.trim().ifEmpty { null }).build()
            f.numaralar.filter { it.numara.isNotBlank() }.forEach {
                ops += veri(CommonDataKinds.Phone.CONTENT_ITEM_TYPE).withValue(CommonDataKinds.Phone.NUMBER, it.numara.trim())
                    .withValue(CommonDataKinds.Phone.TYPE, it.tur).build()
            }
            if (f.sirket.isNotBlank() || f.unvan.isNotBlank()) ops += veri(CommonDataKinds.Organization.CONTENT_ITEM_TYPE)
                .withValue(CommonDataKinds.Organization.COMPANY, f.sirket.trim().ifEmpty { null })
                .withValue(CommonDataKinds.Organization.TITLE, f.unvan.trim().ifEmpty { null }).build()
            if (f.eposta.isNotBlank()) ops += veri(CommonDataKinds.Email.CONTENT_ITEM_TYPE)
                .withValue(CommonDataKinds.Email.ADDRESS, f.eposta.trim()).withValue(CommonDataKinds.Email.TYPE, CommonDataKinds.Email.TYPE_WORK).build()
            f.foto?.let { ops += veri(CommonDataKinds.Photo.CONTENT_ITEM_TYPE).withValue(CommonDataKinds.Photo.PHOTO, it).build() }
        }
        val sonuc = runCatching { c.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops) }
            .onFailure { HataKaydi.olay("kisi kaydi: ${it.javaClass.simpleName}") }.getOrNull() ?: return null
        val ham = sonuc.firstOrNull()?.uri?.lastPathSegment?.toLongOrNull() ?: return 0
        return kisiKimligi(c, ham)
    }

    /** Var olan kişiye numara ekler (kişinin ilk yazılabilir ham kaydına). Başarıda true. Arka planda çağrılmalı. */
    fun numaraEkle(c: Context, kisiId: Long, n: Numara): Boolean {
        var ham: Long? = null
        runCatching {
            c.contentResolver.query(ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID, ContactsContract.RawContacts.ACCOUNT_TYPE),
                ContactsContract.RawContacts.CONTACT_ID + "=? AND " + ContactsContract.RawContacts.DELETED + "=0",
                arrayOf(kisiId.toString()), null)?.use { k ->
                val l = ArrayList<Pair<Long, String>>()
                while (k.moveToNext()) l += k.getLong(0) to k.getString(1).orEmpty()
                ham = (l.firstOrNull { (_, t) -> YAZILAMAZ.none { t.startsWith(it) } && hesapTuru(t) != HesapTuru.SIM } ?: l.firstOrNull())?.first
            }
        }
        val r = ham ?: return false
        return runCatching {
            c.contentResolver.insert(ContactsContract.Data.CONTENT_URI, android.content.ContentValues().apply {
                put(ContactsContract.Data.RAW_CONTACT_ID, r)
                put(ContactsContract.Data.MIMETYPE, CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                put(CommonDataKinds.Phone.NUMBER, n.numara.trim()); put(CommonDataKinds.Phone.TYPE, n.tur)
            }) != null
        }.onFailure { HataKaydi.olay("numara ekleme: ${it.javaClass.simpleName}") }.getOrDefault(false)
    }

    private fun kisiKimligi(c: Context, ham: Long): Long = runCatching {
        c.contentResolver.query(ContactsContract.RawContacts.CONTENT_URI, arrayOf(ContactsContract.RawContacts.CONTACT_ID),
            ContactsContract.RawContacts._ID + "=?", arrayOf(ham.toString()), null)?.use { if (it.moveToFirst()) it.getLong(0) else 0L }
    }.getOrNull() ?: 0L

    /** Seçilen fotoğrafı rehbere uygun boyuta (en çok 720 piksel, JPEG) indirir. Arka planda çağrılmalı. */
    fun fotoHazirla(c: Context, uri: android.net.Uri): ByteArray? = runCatching {
        val kaynak = android.graphics.ImageDecoder.createSource(c.contentResolver, uri)
        val bmp = android.graphics.ImageDecoder.decodeBitmap(kaynak) { d, bilgi, _ ->
            val en = bilgi.size.width; val boy = bilgi.size.height
            val oran = 720f / maxOf(en, boy)
            if (oran < 1f) d.setTargetSize((en * oran).toInt().coerceAtLeast(1), (boy * oran).toInt().coerceAtLeast(1))
            d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        }
        java.io.ByteArrayOutputStream().use { o -> bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, o); o.toByteArray() }
    }.getOrNull()
}
