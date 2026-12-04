package com.erkan.hat

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Hat'ta görünen rehber hesapları (55). Kapatılan hesabın ("tur|ad") kişileri Hat için yoktur: rehber, favoriler, arama,
 * gelen aramada ad/fotoğraf, arama geçmişindeki ad, kayıt yeri ve düzenleme. Telefonun rehberine dokunulmaz.
 * Mesajlaşma uygulamalarının kayıtları (WhatsApp…) kendi başına kişi göstermez: kişi açık bir hesapta da varsa görünür.
 */
object RehberHesaplari {
    private const val AYAR = "rehber_gizli"
    private val _gizli = MutableStateFlow<Set<String>?>(null)

    /** Kapalı hesapların anahtarları (boş: hepsi açık). */
    val gizli: Set<String>
        get() = _gizli.value ?: Tercih.metin(AYAR).split('\n').filter { it.isNotBlank() }.toSet().also { _gizli.value = it }

    /** Değişince yeniden çizilsin diye. */
    val akis: StateFlow<Set<String>?> get() { gizli; return _gizli }

    fun anahtar(tur: String?, ad: String?) = "${tur.orEmpty()}|${ad.orEmpty()}"

    fun gorunurMu(anahtar: String) = anahtar !in gizli

    fun degistir(anahtar: String, gorunsun: Boolean) {
        val y = gizli.toMutableSet()
        if (gorunsun) y -= anahtar else y += anahtar
        Tercih.metinYaz(AYAR, y.joinToString("\n"))
        _gizli.value = y
        Telefon.yenile()
    }

    /**
     * Rehber satırlarından görünür olanlar. Kapalı hesaptaki satır atılır; mesajlaşma hesabındaki satır, kişinin açık
     * (mesajlaşma dışı) bir hesapta da satırı varsa kalır.
     */
    internal fun <T> suz(l: List<T>, gizli: Set<String>, kisiId: (T) -> Long, tur: (T) -> String?, ad: (T) -> String?): List<T> {
        if (gizli.isEmpty()) return l
        val acik = HashSet<Long>()
        for (x in l) {
            val t = tur(x).orEmpty()
            if (!KisiKaydi.mesajlasma(t) && anahtar(t, ad(x)) !in gizli) acik += kisiId(x)
        }
        return l.filter { x ->
            val t = tur(x).orEmpty()
            if (KisiKaydi.mesajlasma(t)) kisiId(x) in acik else anahtar(t, ad(x)) !in gizli
        }
    }

    /**
     * Numara, açık bir hesaptaki kişide var mı (gelen arama bildirimi gibi rehber listesi beklenmeden bakılan yerler için).
     * Süzgeç kapalıysa her zaman true. Arka planda çağrılmalı.
     */
    fun numaraGorunur(c: Context, numara: String): Boolean {
        val g = gizli
        if (g.isEmpty()) return true
        val hedef = numaraAnahtari(numara)
        val kisiler = runCatching {
            c.contentResolver.query(Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(numara)),
                arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)?.use { k ->
                buildList { while (k.moveToNext()) add(k.getLong(0)) }
            }
        }.getOrNull().orEmpty()
        if (kisiler.isEmpty()) return false
        data class S(val kisi: Long, val no: String, val tur: String?, val ad: String?)
        val satirlar = runCatching {
            c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.CONTACT_ID, ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.RawContacts.ACCOUNT_TYPE, ContactsContract.RawContacts.ACCOUNT_NAME),
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID + " IN (" + kisiler.joinToString(",") + ")", null, null)?.use { k ->
                buildList { while (k.moveToNext()) add(S(k.getLong(0), k.getString(1).orEmpty(), k.getString(2), k.getString(3))) }
            }
        }.getOrNull().orEmpty()
        return suz(satirlar, g, { it.kisi }, { it.tur }, { it.ad }).any { numaraAnahtari(it.no) == hedef }
    }
}
