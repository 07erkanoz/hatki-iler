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

    /** [id]: rehberdeki veri satırı (düzenlemede); 0 yeni numara. */
    data class Numara(val numara: String, val tur: Int = CommonDataKinds.Phone.TYPE_MOBILE, val id: Long = 0)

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
        "com.skype", "com.facebook", "com.linkedin", "com.microsoft", "com.samsung.android.coreapps", "com.android.exchange",
        // Google Meet (Duo), BiP, LINE, imo, Signal, Samsung'un mesaj hizmeti: kişiye "uygulamada var" bilgisi ekleyen kayıtlar.
        "com.google.android.apps.tachyon", "com.turkcell.bip", "jp.naver.line", "com.imo", "org.signal", "com.samsung.android.mobileservice")

    /** Mesajlaşma uygulamasının eşitleme hesabı mı (kayıt yeri ve görünürlük ayarında sunulmaz). */
    internal fun mesajlasma(tur: String) = YAZILAMAZ.any { tur.startsWith(it) }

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

    /**
     * Rehberi olan hesaplar: kişisi olanlar (sayılarıyla) ve kişi eşitlemesi yazılabilen hesaplar. Hat'ta kapatılan hesaplar
     * ([RehberHesaplari]) yalnız [gizlilerDahil] ise listelenir. Arka planda çağrılmalı.
     */
    fun hesaplar(c: Context, gizlilerDahil: Boolean = false): List<Hesap> {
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
        // Samsung hesabı rehber eşitlemesi sunmasa da listede dursun ("bu hesapta kayıtlı kişi yok" görünsün).
        runCatching { AccountManager.get(c).getAccountsByType(SAMSUNG_HESABI).forEach { h -> sayilar.putIfAbsent(h.type to h.name, 0) } }
        val l = sayilar.entries.filter { (h, _) -> YAZILAMAZ.none { h.first.startsWith(it) } }.map { (h, n) ->
            val tur = hesapTuru(h.first)
            Hesap(h.first, h.second, etiket(c, h.first, h.second), n, tur == HesapTuru.SIM)
        }
        // Samsung'da cihaz hesabı hep var; kişisi olmasa da kayıt yeri olarak sunulur. Başka cihazda hesapsız kayıt.
        val telefonVar = l.any { it.turu == HesapTuru.TELEFON }
        val ek = if (telefonVar) emptyList() else listOf(Hesap("", "", c.getString(R.string.kayit_telefon), 0, false))
        return sirala((l + ek).filter { gizlilerDahil || RehberHesaplari.gorunurMu(it.anahtar) })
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
        }
        val sonuc = runCatching { c.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops) }
            .onFailure { HataKaydi.olay("kisi kaydi: ${it.javaClass.simpleName}") }.getOrNull() ?: return null
        val ham = sonuc.firstOrNull()?.uri?.lastPathSegment?.toLongOrNull() ?: return 0
        if (!h.simMi) f.foto?.let { fotoYaz(c, ham, it) }
        return kisiKimligi(c, ham)
    }

    /** Kişinin fotoğrafı yazılabilen ham kayıtları (WhatsApp gibi mesajlaşma hesapları ve SIM hariç). Arka planda. */
    private fun fotoHamlari(c: Context, kisiId: Long): List<Long> = runCatching {
        c.contentResolver.query(ContactsContract.RawContacts.CONTENT_URI,
            arrayOf(ContactsContract.RawContacts._ID, ContactsContract.RawContacts.ACCOUNT_TYPE),
            ContactsContract.RawContacts.CONTACT_ID + "=? AND " + ContactsContract.RawContacts.DELETED + "=0",
            arrayOf(kisiId.toString()), null)?.use { k ->
            val l = ArrayList<Long>()
            while (k.moveToNext()) {
                val t = k.getString(1).orEmpty()
                if (YAZILAMAZ.none { t.startsWith(it) } && hesapTuru(t) != HesapTuru.SIM) l += k.getLong(0)
            }
            l
        }
    }.getOrNull().orEmpty()

    /** Kişinin fotoğrafı değiştirilebilir mi (yazılabilir bir hesapta kaydı var mı). Arka planda çağrılmalı. */
    fun fotoDegistirilebilir(c: Context, kisiId: Long): Boolean = kisiId > 0 && fotoHamlari(c, kisiId).isNotEmpty()

    /** Kişinin fotoğrafını değiştirir (ilk yazılabilir ham kayda). Arka planda çağrılmalı. */
    fun fotoDegistir(c: Context, kisiId: Long, foto: ByteArray): Boolean {
        val ham = fotoHamlari(c, kisiId).firstOrNull() ?: return false
        val onceki = fotoSatiri(c, ham)
        if (!fotoYaz(c, ham, foto)) return false
        fotoyuOneAl(c, ham, onceki)
        return true
    }

    /** Ham kaydın fotoğraf satırı: satır kimliği ve tam boy dosyasının kimliği. */
    private fun fotoSatiri(c: Context, ham: Long): Pair<Long, Long>? = runCatching {
        c.contentResolver.query(ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data._ID, CommonDataKinds.Photo.PHOTO_FILE_ID),
            ContactsContract.Data.RAW_CONTACT_ID + "=? AND " + ContactsContract.Data.MIMETYPE + "=?",
            arrayOf(ham.toString(), CommonDataKinds.Photo.CONTENT_ITEM_TYPE), ContactsContract.Data._ID + " DESC")
            ?.use { if (it.moveToFirst()) it.getLong(0) to it.getLong(1) else null }
    }.getOrNull()

    /**
     * Kişi birden çok hesapta kayıtlıysa rehber kendi seçtiği (çoğu zaman büyük) fotoğrafı gösterir; yeni fotoğraf
     * kişinin asıl fotoğrafı yapılır. Tam boy yazım rehberde arka planda biter: satır değişene kadar kısa beklenir.
     */
    private fun fotoyuOneAl(c: Context, ham: Long, onceki: Pair<Long, Long>?) {
        var satir = fotoSatiri(c, ham)
        var bekleme = 0
        while ((satir == null || satir == onceki) && bekleme++ < 20) { Thread.sleep(100); satir = fotoSatiri(c, ham) }
        val id = satir?.first ?: return
        runCatching {
            c.contentResolver.update(android.content.ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, id),
                android.content.ContentValues().apply {
                    put(ContactsContract.Data.IS_PRIMARY, 1); put(ContactsContract.Data.IS_SUPER_PRIMARY, 1)
                }, null, null)
        }.onFailure { HataKaydi.olay("foto one alma: ${it.javaClass.simpleName}") }
        Foto.unut()
    }

    /** Kişinin yazılabilir hesaplardaki fotoğraflarını kaldırır. Arka planda çağrılmalı. */
    fun fotoKaldir(c: Context, kisiId: Long): Boolean {
        val hamlar = fotoHamlari(c, kisiId)
        if (hamlar.isEmpty()) return false
        return runCatching {
            c.contentResolver.delete(ContactsContract.Data.CONTENT_URI,
                ContactsContract.Data.RAW_CONTACT_ID + " IN (" + hamlar.joinToString(",") + ") AND " +
                    ContactsContract.Data.MIMETYPE + "=?", arrayOf(CommonDataKinds.Photo.CONTENT_ITEM_TYPE)) > 0
        }.onFailure { HataKaydi.olay("foto kaldirma: ${it.javaClass.simpleName}") }.getOrDefault(false).also { if (it) Foto.unut() }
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

    /**
     * Rehberin kabul ettiği en büyük fotoğraf kenarı (telefona göre 720–1080+). Arka planda çağrılmalı.
     */
    fun fotoSiniri(c: Context): Int = runCatching {
        c.contentResolver.query(ContactsContract.DisplayPhoto.CONTENT_MAX_DIMENSIONS_URI,
            arrayOf(ContactsContract.DisplayPhoto.DISPLAY_MAX_DIM), null, null, null)?.use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }.getOrNull()?.takeIf { it >= 256 } ?: 720

    /** Tam boy fotoğrafı ham kayda yazar (küçüğünü rehber üretir); olmazsa eski yolla veri satırı olarak ekler. */
    internal fun fotoYaz(c: Context, ham: Long, foto: ByteArray): Boolean {
        val hedef = android.net.Uri.withAppendedPath(android.content.ContentUris.withAppendedId(ContactsContract.RawContacts.CONTENT_URI, ham),
            ContactsContract.RawContacts.DisplayPhoto.CONTENT_DIRECTORY)
        val tamam = runCatching {
            c.contentResolver.openAssetFileDescriptor(hedef, "rw")?.use { fd -> fd.createOutputStream().use { it.write(foto) } } != null
        }.getOrDefault(false)
        if (tamam) { Foto.unut(); return true }
        HataKaydi.olay("kisi fotografi: tam boy yazılamadı")
        return runCatching {
            c.contentResolver.insert(ContactsContract.Data.CONTENT_URI, android.content.ContentValues().apply {
                put(ContactsContract.Data.RAW_CONTACT_ID, ham); put(ContactsContract.Data.MIMETYPE, CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
                put(CommonDataKinds.Photo.PHOTO, foto)
            }) != null
        }.getOrDefault(false).also { if (it) Foto.unut() }
    }

    /**
     * Kişinin bir hesaptaki kaydı (düzenleme). Form o hesaptaki bilgilerle dolar; satır kimlikleri güncellemede kullanılır.
     * [veriSayisi] varsayılan kaydı seçmek için (en dolu olan).
     */
    data class HamKayit(
        val id: Long, val hesap: Hesap, val form: Form, val adId: Long, val sirketId: Long, val epostaId: Long, val fotoId: Long,
        val numaraSayisi: Int, val sirketVar: Boolean, val epostaVar: Boolean, val fotoVar: Boolean,
    ) {
        val veriSayisi get() = numaraSayisi + (if (sirketVar) 1 else 0) + (if (epostaVar) 1 else 0) + (if (fotoVar) 2 else 0)
    }

    /** Kişinin yazılabilir hesap kayıtları (mesajlaşma uygulamalarınınkiler hariç). Arka planda çağrılmalı. */
    fun kisiOku(c: Context, kisiId: Long): List<HamKayit> {
        val hamlar = ArrayList<Triple<Long, String, String>>()
        runCatching {
            c.contentResolver.query(ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID, ContactsContract.RawContacts.ACCOUNT_TYPE, ContactsContract.RawContacts.ACCOUNT_NAME),
                ContactsContract.RawContacts.CONTACT_ID + "=? AND " + ContactsContract.RawContacts.DELETED + "=0",
                arrayOf(kisiId.toString()), null)?.use { k ->
                while (k.moveToNext()) {
                    val tur = k.getString(1).orEmpty()
                    val ad = k.getString(2).orEmpty()
                    if (!mesajlasma(tur) && RehberHesaplari.gorunurMu("$tur|$ad")) hamlar += Triple(k.getLong(0), tur, ad)
                }
            }
        }
        return hamlar.mapNotNull { (id, tur, ad) -> runCatching { hamOku(c, id, Hesap(tur, ad, etiket(c, tur, ad), 0, hesapTuru(tur) == HesapTuru.SIM)) }.getOrNull() }
    }

    private fun hamOku(c: Context, id: Long, h: Hesap): HamKayit {
        var ad = ""; var soyad = ""; var adId = 0L
        var sirket = ""; var unvan = ""; var sirketId = 0L
        var eposta = ""; var epostaId = 0L
        var fotoId = 0L; var kucukFoto: ByteArray? = null
        val numaralar = ArrayList<Numara>()
        c.contentResolver.query(ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data._ID, ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1, ContactsContract.Data.DATA2,
                ContactsContract.Data.DATA3, ContactsContract.Data.DATA4, ContactsContract.Data.DATA5, ContactsContract.Data.DATA15),
            ContactsContract.Data.RAW_CONTACT_ID + "=?", arrayOf(id.toString()), ContactsContract.Data._ID)?.use { k ->
            while (k.moveToNext()) {
                val did = k.getLong(0)
                when (k.getString(1)) {
                    CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> if (adId == 0L) {
                        adId = did
                        val gorunen = k.getString(2).orEmpty(); val ilk = k.getString(3).orEmpty()
                        val son = k.getString(4).orEmpty(); val orta = k.getString(6).orEmpty()
                        if (ilk.isBlank() && son.isBlank()) ad = gorunen
                        else { ad = listOf(ilk, orta).filter { it.isNotBlank() }.joinToString(" "); soyad = son }
                    }
                    CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> k.getString(2)?.takeIf { it.isNotBlank() }?.let {
                        numaralar += Numara(it, if (k.isNull(3)) CommonDataKinds.Phone.TYPE_OTHER else k.getInt(3), did)
                    }
                    CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> if (sirketId == 0L) {
                        sirketId = did; sirket = k.getString(2).orEmpty(); unvan = k.getString(5).orEmpty()
                    }
                    CommonDataKinds.Email.CONTENT_ITEM_TYPE -> if (epostaId == 0L) { epostaId = did; eposta = k.getString(2).orEmpty() }
                    CommonDataKinds.Photo.CONTENT_ITEM_TYPE -> if (fotoId == 0L) { fotoId = did; kucukFoto = k.getBlob(7) }
                }
            }
        }
        // Tam boy fotoğraf (varsa); yoksa küçüğü.
        val foto = if (fotoId == 0L) null else runCatching {
            val u = android.net.Uri.withAppendedPath(android.content.ContentUris.withAppendedId(ContactsContract.RawContacts.CONTENT_URI, id),
                ContactsContract.RawContacts.DisplayPhoto.CONTENT_DIRECTORY)
            c.contentResolver.openAssetFileDescriptor(u, "r")?.use { fd -> fd.createInputStream().use { it.readBytes() } }
        }.getOrNull() ?: kucukFoto
        val form = Form(ad, soyad, numaralar, sirket, unvan, eposta, foto)
        return HamKayit(id, h, form, adId, sirketId, epostaId, fotoId, numaralar.size, sirket.isNotBlank() || unvan.isNotBlank(),
            eposta.isNotBlank(), foto != null)
    }

    /**
     * Kişiyi siler: Hat'ta açık hesaplardaki (ve mesajlaşma uygulamalarının) kayıtları; Hat'ta kapatılmış hesaplardaki
     * kayıtlara dokunulmaz. Başarıda true. Arka planda çağrılmalı.
     */
    fun kisiSil(c: Context, kisiId: Long): Boolean {
        val silinecek = ArrayList<Long>()
        runCatching {
            c.contentResolver.query(ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID, ContactsContract.RawContacts.ACCOUNT_TYPE, ContactsContract.RawContacts.ACCOUNT_NAME),
                ContactsContract.RawContacts.CONTACT_ID + "=? AND " + ContactsContract.RawContacts.DELETED + "=0",
                arrayOf(kisiId.toString()), null)?.use { k ->
                while (k.moveToNext()) {
                    if (RehberHesaplari.gorunurMu(RehberHesaplari.anahtar(k.getString(1), k.getString(2)))) silinecek += k.getLong(0)
                }
            }
        }.onFailure { HataKaydi.olay("kisi silme: ${it.javaClass.simpleName}"); return false }
        if (silinecek.isEmpty()) return false
        val ops = silinecek.mapTo(ArrayList()) {
            ContentProviderOperation.newDelete(android.content.ContentUris.withAppendedId(ContactsContract.RawContacts.CONTENT_URI, it)).build()
        }
        return runCatching { c.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops); Foto.unut(); true }
            .onFailure { HataKaydi.olay("kisi silme: ${it.javaClass.simpleName}") }.getOrDefault(false)
    }

    /** Düzenlemede seçili gelecek kayıt: ayardaki hesaptaki, yoksa en dolu olanı. */
    internal fun varsayilanHam(l: List<HamKayit>, ayar: String = varsayilan): HamKayit? =
        l.firstOrNull { it.hesap.anahtar == ayar } ?: l.maxByOrNull { it.veriSayisi }

    /**
     * Ham kaydı forma göre günceller: yalnız değişen satırlar yazılır, formda olmayan bilgiler (adres, not…) dokunulmadan kalır.
     * Başarıda true. Arka planda çağrılmalı.
     */
    fun guncelle(c: Context, h: HamKayit, f: Form): Boolean {
        val ilk = h.form
        val ops = ArrayList<ContentProviderOperation>()
        fun satir(id: Long) = android.content.ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, id)
        fun ekle(mime: String) = ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValue(ContactsContract.Data.RAW_CONTACT_ID, h.id).withValue(ContactsContract.Data.MIMETYPE, mime)
        if (f.ad != ilk.ad || f.soyad != ilk.soyad) {
            val tam = listOf(f.ad, f.soyad).filter { it.isNotBlank() }.joinToString(" ").trim()
            when {
                // SIM yalnız görünen adı taşır; ötekilerde parçalar yazılır, görünen adı rehber yeniden kurar.
                h.hesap.simMi && h.adId > 0 -> ops += ContentProviderOperation.newUpdate(satir(h.adId))
                    .withValue(CommonDataKinds.StructuredName.DISPLAY_NAME, tam).build()
                h.adId > 0 -> ops += ContentProviderOperation.newUpdate(satir(h.adId))
                    .withValue(CommonDataKinds.StructuredName.GIVEN_NAME, f.ad.trim().ifEmpty { null })
                    .withValue(CommonDataKinds.StructuredName.MIDDLE_NAME, null)
                    .withValue(CommonDataKinds.StructuredName.FAMILY_NAME, f.soyad.trim().ifEmpty { null }).build()
                tam.isNotEmpty() -> ops += ekle(CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                    .withValue(CommonDataKinds.StructuredName.GIVEN_NAME, f.ad.trim().ifEmpty { null })
                    .withValue(CommonDataKinds.StructuredName.FAMILY_NAME, f.soyad.trim().ifEmpty { null }).build()
            }
        }
        // Numaralar: değişen güncellenir, yeni eklenir, formdan çıkan silinir.
        val kalan = f.numaralar.filter { it.numara.isNotBlank() }
        ilk.numaralar.filter { e -> kalan.none { it.id == e.id } }.forEach { ops += ContentProviderOperation.newDelete(satir(it.id)).build() }
        kalan.forEach { n ->
            val e = ilk.numaralar.firstOrNull { it.id == n.id && n.id > 0 }
            when {
                e == null -> ops += ekle(CommonDataKinds.Phone.CONTENT_ITEM_TYPE).withValue(CommonDataKinds.Phone.NUMBER, n.numara.trim())
                    .withValue(CommonDataKinds.Phone.TYPE, n.tur).build()
                e.numara != n.numara || e.tur != n.tur -> ops += ContentProviderOperation.newUpdate(satir(n.id))
                    .withValue(CommonDataKinds.Phone.NUMBER, n.numara.trim()).withValue(CommonDataKinds.Phone.TYPE, n.tur).apply {
                        if (e.tur != n.tur) withValue(CommonDataKinds.Phone.LABEL, null)
                    }.build()
            }
        }
        if (!h.hesap.simMi) {
            if (f.sirket != ilk.sirket || f.unvan != ilk.unvan) {
                val bos = f.sirket.isBlank() && f.unvan.isBlank()
                when {
                    h.sirketId > 0 && bos -> ops += ContentProviderOperation.newDelete(satir(h.sirketId)).build()
                    h.sirketId > 0 -> ops += ContentProviderOperation.newUpdate(satir(h.sirketId))
                        .withValue(CommonDataKinds.Organization.COMPANY, f.sirket.trim().ifEmpty { null })
                        .withValue(CommonDataKinds.Organization.TITLE, f.unvan.trim().ifEmpty { null }).build()
                    !bos -> ops += ekle(CommonDataKinds.Organization.CONTENT_ITEM_TYPE)
                        .withValue(CommonDataKinds.Organization.COMPANY, f.sirket.trim().ifEmpty { null })
                        .withValue(CommonDataKinds.Organization.TITLE, f.unvan.trim().ifEmpty { null }).build()
                }
            }
            if (f.eposta != ilk.eposta) when {
                h.epostaId > 0 && f.eposta.isBlank() -> ops += ContentProviderOperation.newDelete(satir(h.epostaId)).build()
                h.epostaId > 0 -> ops += ContentProviderOperation.newUpdate(satir(h.epostaId))
                    .withValue(CommonDataKinds.Email.ADDRESS, f.eposta.trim()).build()
                else -> ops += ekle(CommonDataKinds.Email.CONTENT_ITEM_TYPE).withValue(CommonDataKinds.Email.ADDRESS, f.eposta.trim())
                    .withValue(CommonDataKinds.Email.TYPE, CommonDataKinds.Email.TYPE_WORK).build()
            }
            if (f.foto == null && ilk.foto != null && h.fotoId > 0) ops += ContentProviderOperation.newDelete(satir(h.fotoId)).build()
        }
        if (ops.isNotEmpty()) {
            runCatching { c.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops) }
                .onFailure { HataKaydi.olay("kisi guncelleme: ${it.javaClass.simpleName}"); return false }
        }
        val yeniFoto = f.foto
        if (!h.hesap.simMi && yeniFoto != null && !yeniFoto.contentEquals(ilk.foto)) {
            if (!fotoYaz(c, h.id, yeniFoto)) return false
        } else if (f.foto == null && ilk.foto != null) Foto.unut()
        return true
    }

    /**
     * Fotoğraf kırpma: [kaynak] görüntüden [x],[y] köşeli, [kenar] boylu kareyi alır, en çok [sinir] piksele indirip JPEG yapar.
     */
    fun kareKirp(kaynak: android.graphics.Bitmap, x: Int, y: Int, kenar: Int, sinir: Int): ByteArray {
        val k = kenar.coerceIn(1, minOf(kaynak.width, kaynak.height))
        val kx = x.coerceIn(0, kaynak.width - k); val ky = y.coerceIn(0, kaynak.height - k)
        val kare = android.graphics.Bitmap.createBitmap(kaynak, kx, ky, k, k)
        val cikti = if (k > sinir) android.graphics.Bitmap.createScaledBitmap(kare, sinir, sinir, true) else kare
        return java.io.ByteArrayOutputStream().use { o -> cikti.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, o); o.toByteArray() }
            .also { if (cikti !== kare) kare.recycle() }
    }

    /** Kırpma için görüntüyü açar (uzun kenar en çok [sinir]; EXIF yönü uygulanır). Arka planda çağrılmalı. */
    fun goruntuAc(c: Context, uri: android.net.Uri, sinir: Int = 2560): android.graphics.Bitmap? = runCatching {
        val kaynak = android.graphics.ImageDecoder.createSource(c.contentResolver, uri)
        android.graphics.ImageDecoder.decodeBitmap(kaynak) { d, bilgi, _ ->
            val en = bilgi.size.width; val boy = bilgi.size.height
            val oran = sinir.toFloat() / maxOf(en, boy)
            if (oran < 1f) d.setTargetSize((en * oran).toInt().coerceAtLeast(1), (boy * oran).toInt().coerceAtLeast(1))
            d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }.onFailure { HataKaydi.olay("fotograf acilamadi: ${it.javaClass.simpleName}") }.getOrNull()
}
