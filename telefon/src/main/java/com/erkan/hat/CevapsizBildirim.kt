package com.erkan.hat

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CallLog.Calls
import android.telecom.TelecomManager
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.IntentCompat
import com.erkan.hat.ui.Renk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale
import java.util.UUID

internal object CevapsizBildirim {
    const val EYLEM_MESAJ = "com.erkan.hat.CEVAPSIZ_MESAJ"
    const val EYLEM_OKUNDU = "com.erkan.hat.CEVAPSIZ_OKUNDU"
    private const val KART_VERISI = "cevapsiz_kart"
    private const val KAYIT_VERISI = "cevapsiz_kayitlar"
    private const val SON_OKUNAN = "cevapsiz_son_okunan"
    private const val KAYIT_SINIRI = 100
    private const val SATIR_SINIRI = 5
    private const val SORGU = "${Calls.TYPE} = ${Calls.MISSED_TYPE} AND ${Calls.NEW} = 1 AND ${Calls.IS_READ} = 0"
    private val telefonNumarasi = Regex("[+0-9 ()\\-]+")

    private data class Kart(
        val kimlik: String, val adet: Int, val zaman: Long, val numara: String?, val sonKayitKimligi: Long?,
    )

    private var guncel: Kart? = null
    private var yukleme: Job? = null

    fun goster(c: Context, adet: Int, numara: String?, sonKayitKimligi: Long?, alici: BroadcastReceiver) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (adet <= 0) {
            guncel = null
            yukleme?.cancel()
            nm.cancel(Bildirim.NO_CEVAPSIZ)
            return
        }
        val kart = Kart(UUID.randomUUID().toString(), adet, System.currentTimeMillis(),
            if (adet == 1) numara?.let(::aranabilirNumara) else null, sonKayitKimligi)
        guncel = kart
        nm.notify(Bildirim.NO_CEVAPSIZ, olustur(c, kart))
        yenile(c, kart, alici.goAsync())
    }

    private fun yenile(c: Context, kart: Kart, sonuc: BroadcastReceiver.PendingResult? = null) {
        yukleme?.cancel()
        yukleme = CoroutineScope(Dispatchers.Main.immediate).launch {
            try {
                // İlk kart hazırdır. Kayıt yazılmadan yayın geldiyse kısa aralıklarla tekrar bak.
                val ilkKisi = kart.numara?.let { numara -> async { Bildirim.kisiYukle(c, numara) } }
                for (bekleme in listOf(0L, 180L, 420L, 900L)) {
                    if (bekleme > 0) delay(bekleme)
                    if (aktif(c, kart.kimlik) == null) return@launch
                    val kayitlar = kayitlariOku(c) ?: break
                    val dogrulanan = dogrulanmisCevapsizlar(kayitlar, kart.adet, kart.sonKayitKimligi,
                        tercihler(c).getLong(SON_OKUNAN, 0), kart.zaman) ?: continue
                    if (kart.adet == 1 && kart.sonKayitKimligi == null &&
                        kart.numara != null && dogrulanan.first().numara?.let(::numaraAnahtari) != numaraAnahtari(kart.numara)) continue
                    val gruplar = cevapsizArayanlar(dogrulanan)
                    // Kişi çözümlemesi sürerken kart gerçek çağrı zamanını ve doğrulanmış kayıtları kullanır.
                    if (aktif(c, kart.kimlik) == null) return@launch
                    c.getSystemService(NotificationManager::class.java).notify(Bildirim.NO_CEVAPSIZ,
                        olustur(c, kart, dogrulanan, gruplar, guncelleme = true))
                    val kisiler = coroutineScope {
                        gruplar.take(SATIR_SINIRI).map { grup ->
                            async {
                                val numara = grup.first().numara ?: return@async BildirimKisisi()
                                if (numara == kart.numara && ilkKisi != null) ilkKisi.await()
                                else Bildirim.kisiYukle(c, numara, fotoGerekli = gruplar.size == 1)
                            }
                        }.awaitAll()
                    }
                    if (aktif(c, kart.kimlik) != null && kisiler.any { it.ad != null || it.foto != null }) {
                        c.getSystemService(NotificationManager::class.java).notify(Bildirim.NO_CEVAPSIZ,
                            olustur(c, kart, dogrulanan, gruplar, kisiler, guncelleme = true))
                    }
                    return@launch
                }
                val kisi = ilkKisi?.await()
                if (kisi != null && aktif(c, kart.kimlik) != null) {
                    c.getSystemService(NotificationManager::class.java).notify(Bildirim.NO_CEVAPSIZ,
                        olustur(c, kart, kisiler = listOf(kisi), guncelleme = true))
                }
            } finally {
                sonuc?.finish()
            }
        }
    }

    private suspend fun kayitlariOku(c: Context): List<CevapsizKayit>? = withContext(Dispatchers.IO) {
        runCatching {
            val ulke = c.getSystemService(TelephonyManager::class.java).networkCountryIso.orEmpty()
                .ifBlank { Locale.getDefault().country }.uppercase(Locale.ROOT)
            val uri = Calls.CONTENT_URI.buildUpon().appendQueryParameter(Calls.LIMIT_PARAM_KEY, "${KAYIT_SINIRI + 1}").build()
            val alanlar = arrayOf(Calls._ID, Calls.NUMBER, Calls.NUMBER_PRESENTATION, Calls.DATE, Calls.LAST_MODIFIED)
            c.contentResolver.query(uri, alanlar, SORGU, null, "${Calls.DATE} DESC, ${Calls._ID} DESC")?.use { imlec ->
                if (imlec.count > KAYIT_SINIRI) return@use null
                val kayitlar = ArrayList<CevapsizKayit>(imlec.count)
                while (imlec.moveToNext()) {
                    val numara = if (imlec.getInt(2) == Calls.PRESENTATION_ALLOWED) {
                        imlec.getString(1)?.let(::aranabilirNumara)
                    } else null
                    val anahtar = numara?.let {
                        PhoneNumberUtils.formatNumberToE164(it, ulke) ?: PhoneNumberUtils.normalizeNumber(it)
                    }
                    kayitlar.add(CevapsizKayit(imlec.getLong(0), numara, imlec.getLong(3), anahtar, imlec.getLong(4)))
                }
                kayitlar
            }
        }.getOrNull()
    }

    private fun aranabilirNumara(numara: String): String? =
        numara.trim().takeIf { it.matches(telefonNumarasi) && it.any(Char::isDigit) }

    private fun olustur(
        c: Context, kart: Kart, kayitlar: List<CevapsizKayit> = emptyList(),
        gruplar: List<List<CevapsizKayit>> = emptyList(), kisiler: List<BildirimKisisi> = emptyList(),
        guncelleme: Boolean = false,
    ): Notification {
        val adet = kayitlar.size.takeIf { it > 0 } ?: kart.adet
        val tekArayan = gruplar.size == 1 || (gruplar.isEmpty() && adet == 1)
        val numara = if (gruplar.isEmpty()) kart.numara else gruplar.singleOrNull()?.first()?.numara
        val kisi = kisiler.firstOrNull() ?: BildirimKisisi()
        val zaman = kayitlar.firstOrNull()?.zaman ?: kart.zaman
        val baslik = if (adet == 1) c.getString(R.string.cevapsiz_baslik) else c.getString(R.string.cevapsiz_sayi, adet)
        val acilis = Bildirim.acilis(c, Bildirim.EYLEM_CEVAPSIZLAR, 20, veri = kartUri(kart.kimlik))
        val renk = Renk.Nane.toArgb()
        val b = Notification.Builder(c, Bildirim.KANAL_CEVAPSIZ)
            .setSmallIcon(R.drawable.ic_bildirim_cevapsiz)
            .setColor(renk)
            .setWhen(zaman)
            .setShowWhen(true)
            .setContentTitle(baslik)
            .setContentIntent(acilis)
            .setOnlyAlertOnce(guncelleme)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setCategory(Notification.CATEGORY_MISSED_CALL)
            .setPublicVersion(Notification.Builder(c, Bildirim.KANAL_CEVAPSIZ)
                .setSmallIcon(R.drawable.ic_bildirim_cevapsiz).setColor(renk).setWhen(zaman).setShowWhen(true)
                .setContentTitle(baslik).setContentIntent(acilis).build())
        if (tekArayan) {
            // Tek arayan: başlıkta kim aradı, altında "Cevapsız arama" (birden çok kez aradıysa sayısıyla).
            val kez = gruplar.singleOrNull()?.size ?: adet
            b.setContentTitle(kisi.ad ?: numara?.let { PhoneNumberUtils.formatNumber(it, Locale.getDefault().country) ?: it } ?: c.getString(R.string.bilinmeyen))
            b.setContentText(if (kez > 1) c.getString(R.string.cevapsiz_sayi, kez) else c.getString(R.string.cevapsiz_baslik))
            b.setLargeIcon(Bildirim.avatar(c, kisi))
        } else if (gruplar.isNotEmpty()) {
            val ozet = Notification.InboxStyle().setBigContentTitle(baslik)
            val adlar = ArrayList<String>()
            gruplar.take(SATIR_SINIRI).forEachIndexed { i, grup ->
                val ilk = grup.first()
                val ad = kisiler.getOrNull(i)?.ad ?: ilk.numara ?: c.getString(R.string.bilinmeyen)
                adlar += ad
                val saat = DateFormat.getTimeFormat(c).format(Date(ilk.zaman))
                val tekrar = if (grup.size > 1) " (${grup.size})" else ""
                ozet.addLine("$ad$tekrar  ·  $saat")
            }
            if (gruplar.size > SATIR_SINIRI) ozet.setSummaryText(c.getString(R.string.cevapsiz_diger, gruplar.size - SATIR_SINIRI))
            b.setStyle(ozet)
            // Kapalıyken de kimlerin aradığı görünsün.
            b.setContentText(adlar.joinToString(", "))
        }
        if (numara != null) {
            b.addAction(eylem(c, R.string.geri_ara, Bildirim.acilis(c, Bildirim.EYLEM_GERI_ARA, 22, numara, kartUri(kart.kimlik))))
            b.addAction(eylem(c, R.string.mesaj, Bildirim.acilis(c, EYLEM_MESAJ, 23, numara, kartUri(kart.kimlik))))
        }
        // Kart kaydırılıp kapatılınca çağrılar okundu sayılır; ayrı "Okundu" düğmesi kalabalık yapıyordu.
        b.setDeleteIntent(PendingIntent.getBroadcast(c, 0, Intent(c, BildirimAlici::class.java).setAction(EYLEM_OKUNDU)
            .setData(kartUri(kart.kimlik)), PendingIntent.FLAG_IMMUTABLE))
        return b.build().apply {
            extras.putString(KART_VERISI, kart.kimlik)
            extras.putLongArray(KAYIT_VERISI, kayitlar.map { it.kimlik }.toLongArray())
            extras.putString(Bildirim.EK_NUMARA, numara)
        }
    }

    private fun eylem(c: Context, baslik: Int, niyet: PendingIntent) =
        Notification.Action.Builder(null, c.getString(baslik), niyet).build()

    private fun kartUri(kimlik: String): Uri = Uri.fromParts("hat-cevapsiz", kimlik, null)
    private fun kimlik(i: Intent): String? = i.data?.takeIf { it.scheme == "hat-cevapsiz" }?.schemeSpecificPart

    fun numara(c: Context, i: Intent): String? = kimlik(i)?.let { aktif(c, it) }?.extras?.getString(Bildirim.EK_NUMARA)

    private fun tercihler(c: Context) = c.getSharedPreferences("cevapsiz_bildirim", Context.MODE_PRIVATE)

    private fun aktif(c: Context, kimlik: String): Notification? =
        c.getSystemService(NotificationManager::class.java).activeNotifications
            .firstOrNull { it.id == Bildirim.NO_CEVAPSIZ && it.notification.extras.getString(KART_VERISI) == kimlik }
            ?.notification

    /**
     * Kullanıcı arama geçmişini gördü: bütün yeni cevapsızları okundu yapar, Telecom'un sayacını sıfırlar ve kartı
     * kaldırır. Varsayılan telefon uygulaması olarak Telecom'a bildirim kaldırma isteği gönderebiliriz.
     */
    fun hepsiniTemizle(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        guncel = null
        yukleme?.cancel()
        nm.cancel(Bildirim.NO_CEVAPSIZ)
        CoroutineScope(Dispatchers.IO).launch {
            // Varsayılan telefon uygulaması bu çağrıya yetkilidir (MODIFY_PHONE_STATE gerekmez); değilse SecurityException yakalanır.
            @Suppress("MissingPermission")
            runCatching { c.getSystemService(TelecomManager::class.java).cancelMissedCallsNotification() }
            runCatching {
                val degerler = ContentValues().apply { put(Calls.NEW, 0); put(Calls.IS_READ, 1) }
                c.contentResolver.update(Calls.CONTENT_URI, degerler,
                    "${Calls.TYPE} = ${Calls.MISSED_TYPE} AND (${Calls.NEW} = 1 OR ${Calls.IS_READ} = 0)", null)
            }
            runCatching {
                val uri = Calls.CONTENT_URI.buildUpon().appendQueryParameter(Calls.LIMIT_PARAM_KEY, "1").build()
                c.contentResolver.query(uri, arrayOf(Calls._ID), null, null, "${Calls._ID} DESC")?.use { k ->
                    if (k.moveToFirst()) {
                        val tercihler = tercihler(c)
                        tercihler.edit().putLong(SON_OKUNAN, maxOf(tercihler.getLong(SON_OKUNAN, 0), k.getLong(0))).apply()
                    }
                }
            }
        }
    }

    fun okundu(c: Context, i: Intent, alici: BroadcastReceiver? = null) {
        val kimlik = kimlik(i) ?: return
        val kayitlar = aktif(c, kimlik)?.extras?.getLongArray(KAYIT_VERISI)?.takeIf { it.isNotEmpty() } ?: return
        val sonuc = alici?.goAsync()
        CoroutineScope(Dispatchers.Main.immediate).launch {
            try {
                val basarili = withContext(Dispatchers.IO) {
                    val degerler = ContentValues().apply { put(Calls.NEW, 0); put(Calls.IS_READ, 1) }
                    val yerler = kayitlar.joinToString(",") { "?" }
                    runCatching {
                        c.contentResolver.update(Calls.CONTENT_URI, degerler, "$SORGU AND ${Calls._ID} IN ($yerler)",
                            kayitlar.map(Long::toString).toTypedArray())
                    }.isSuccess
                }
                if (!basarili) return@launch
                val tercihler = tercihler(c)
                val sonOkunan = maxOf(tercihler.getLong(SON_OKUNAN, 0), kayitlar.max())
                tercihler.edit().putLong(SON_OKUNAN, sonOkunan).apply()
                if (aktif(c, kimlik) != null) c.getSystemService(NotificationManager::class.java).cancel(Bildirim.NO_CEVAPSIZ)
                guncel?.takeIf { it.kimlik != kimlik && aktif(c, it.kimlik) != null }?.let { yenile(c, it) }
            } finally {
                sonuc?.finish()
            }
        }
    }
}

/** Telecom, cevapsız arama bildirimini varsayılan telefon uygulamasına teslim eder. */
class CevapsizAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != TelecomManager.ACTION_SHOW_MISSED_CALLS_NOTIFICATION) return
        val kayitUri = IntentCompat.getParcelableExtra(i, TelecomManager.EXTRA_CALL_LOG_URI, Uri::class.java)
        val kayitKimligi = kayitUri?.takeIf { it.authority == Calls.CONTENT_URI.authority }?.lastPathSegment?.toLongOrNull()
        CevapsizBildirim.goster(c.applicationContext, i.getIntExtra(TelecomManager.EXTRA_NOTIFICATION_COUNT, 0),
            i.getStringExtra(TelecomManager.EXTRA_NOTIFICATION_PHONE_NUMBER), kayitKimligi, this)
    }
}
