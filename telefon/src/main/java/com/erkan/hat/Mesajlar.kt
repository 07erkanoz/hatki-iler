package com.erkan.hat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.telephony.SmsManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

/** Bir SMS. [giden] bizim gönderdiğimiz, [okundu] gelen mesajın okunduğu. */
data class Mesaj(val id: Long, val konu: Long, val numara: String, val metin: String, val zaman: Long, val giden: Boolean, val okundu: Boolean)

/** Bir kişiyle yazışma: en son mesajı ve okunmamış sayısı. */
data class Konusma(val konu: Long, val numara: String, val son: Mesaj, val okunmamis: Int)

/**
 * Telefonun SMS kutusu (okuma) ve SMS gönderme. Varsayılan mesaj uygulaması değiliz: gelen SMS'i ve bildirimini
 * mesaj uygulaması karşılar; biz okur, gösterir ve yanıtlarız. Gönderilen mesajı sistem kutuya kendisi yazar.
 */
object Mesajlar {
    private var ctx: Context? = null
    private val ana = Handler(Looper.getMainLooper())
    private val isci = Executors.newSingleThreadExecutor()

    private val _konusmalar = MutableStateFlow<List<Konusma>>(emptyList())
    val konusmalar: StateFlow<List<Konusma>> = _konusmalar
    private val _mesajlar = MutableStateFlow<List<Mesaj>>(emptyList())
    /** Bütün mesajlar, yeniden eskiye. */
    val mesajlar: StateFlow<List<Mesaj>> = _mesajlar

    fun baslat(c: Context) {
        val a = c.applicationContext
        ctx = a
        val gozcu = object : ContentObserver(ana) { override fun onChange(selfChange: Boolean) { yenile() } }
        runCatching { a.contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, gozcu) }
        yenile()
    }

    fun izinVar(): Boolean = ctx?.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    private val yenileIsi = Runnable { isci.execute { oku() } }
    fun yenile() { ana.removeCallbacks(yenileIsi); ana.postDelayed(yenileIsi, 300) }

    private fun oku() {
        val c = ctx ?: return
        if (!izinVar()) return
        val l = ArrayList<Mesaj>()
        runCatching {
            c.contentResolver.query(Telephony.Sms.CONTENT_URI,
                arrayOf(Telephony.Sms._ID, Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY,
                    Telephony.Sms.DATE, Telephony.Sms.TYPE, Telephony.Sms.READ),
                null, null, Telephony.Sms.DATE + " DESC LIMIT 4000")?.use { k ->
                while (k.moveToNext()) {
                    val tur = k.getInt(5)
                    if (tur == Telephony.Sms.MESSAGE_TYPE_DRAFT) continue
                    l += Mesaj(k.getLong(0), k.getLong(1), k.getString(2).orEmpty(), k.getString(3).orEmpty(), k.getLong(4),
                        tur != Telephony.Sms.MESSAGE_TYPE_INBOX, k.getInt(6) == 1)
                }
            }
        }
        val konusmalar = l.groupBy { it.konu }.map { (konu, m) ->
            Konusma(konu, m.first().numara, m.first(), m.count { !it.giden && !it.okundu })
        }.sortedByDescending { it.son.zaman }
        _mesajlar.value = l
        _konusmalar.value = konusmalar
    }

    /**
     * Konuşmadaki gelen mesajları okundu yapar. Varsayılan mesaj uygulaması olmadığımızdan sistem bunu ancak
     * WRITE_SMS uygulama izni (appops) açıksa kabul eder; değilse sessizce hiçbir şey olmaz.
     */
    fun okunduYap(numara: String) {
        val c = ctx ?: return
        Bildirim.smsKaldir(c, numara)
        isci.execute {
            // Bildirimden gelindiyse süreç yeni açılmış olabilir: önce kutu okunur.
            if (_konusmalar.value.isEmpty()) oku()
            val konular = _konusmalar.value.filter { ayniNumara(it.numara, numara) && it.okunmamis > 0 }.map { it.konu }
            if (konular.isEmpty()) return@execute
            // Ekran hemen güncellensin; sonra kutuya yazılır.
            _konusmalar.value = _konusmalar.value.map { if (it.konu in konular) it.copy(okunmamis = 0) else it }
            runCatching {
                val deger = android.content.ContentValues().apply { put(Telephony.Sms.READ, 1); put(Telephony.Sms.SEEN, 1) }
                for (k in konular) c.contentResolver.update(Telephony.Sms.CONTENT_URI, deger,
                    Telephony.Sms.THREAD_ID + "=? AND " + Telephony.Sms.READ + "=0", arrayOf(k.toString()))
            }
            oku()
        }
    }

    /** Numaraya SMS gönderir (uzunsa parçalara bölünür). Başarısızsa false. */
    fun gonder(numara: String, metin: String): Boolean {
        val c = ctx ?: return false
        if (c.checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) return false
        return runCatching {
            val sm = c.getSystemService(SmsManager::class.java)
            val parcalar = sm.divideMessage(metin)
            if (parcalar.size > 1) sm.sendMultipartTextMessage(numara, null, parcalar, null, null)
            else sm.sendTextMessage(numara, null, metin, null, null)
            yenile()
            true
        }.getOrDefault(false)
    }
}
