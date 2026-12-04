package com.erkan.hat

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Zil ayarları: ters çevirince sus ve "sessizdeyken de çalsın" kişileri. */
object ZilAyarlari {
    private val _surum = MutableStateFlow(0)
    val surum: StateFlow<Int> = _surum

    var tersSus: Boolean
        get() = Tercih.sayi("ters_sus", 1) == 1
        set(v) { Tercih.sayiYaz("ters_sus", if (v) 1 else 0); _surum.value++ }

    private fun liste(): Set<String> = Tercih.metin("sessizde_calsin").split('\n').filter { it.isNotBlank() }.toSet()

    fun sessizdeCalsin(numara: String): Boolean = numaraAnahtari(numara).let { it.length >= 7 && it in liste() }

    fun sessizdeCalsinYaz(numara: String, acik: Boolean) {
        val k = numaraAnahtari(numara)
        if (k.length < 7) return
        val l = if (acik) liste() + k else liste() - k
        Tercih.metinYaz("sessizde_calsin", l.joinToString("\n"))
        _surum.value++
    }
}

/**
 * Çalan aramada Hat'ın zile dair işleri: telefon yüzüstü konunca zili susturur; "sessizdeyken de çalsın" kişisi
 * telefon sessiz ya da titreşimdeyken ararsa Hat kişinin zil sesini kendisi çalar (alarm sesi düzeyinde).
 * [guncelle] her durum değişiminde çalan aramayla çağrılır; arama değişince ya da bitince her şey durur.
 */
class ZilYardimcisi(private val c: Context) {
    private var kimlik: String? = null
    private val sensorler by lazy { c.getSystemService(SensorManager::class.java) }
    private var dinleyici: SensorEventListener? = null
    private var oynatici: MediaPlayer? = null
    private var titresiyor = false

    fun guncelle(calan: Arama?) {
        val k = calan?.kimlik
        if (k == kimlik) return
        durdur()
        kimlik = k
        if (calan == null) return
        etkin = this
        if (ZilAyarlari.tersSus) tersIzle()
        if (calan.numara.isNotBlank() && ZilAyarlari.sessizdeCalsin(calan.numara) && sistemCalmaz()) ozelCal(calan.numara)
    }

    /** Zil sustur düğmesi ya da ters çevirme: sistemin zili ve Hat'ın kendi çaldığı ses birlikte durur. */
    fun sustur() {
        sesiDurdur()
        sensoruBirak()
    }

    private fun durdur() {
        sustur()
        if (etkin === this) etkin = null
    }

    // --- Ters çevirince sus ---
    private fun tersIzle() {
        val ivme = sensorler?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val d = object : SensorEventListener {
            private var ilk = true
            private var bastanYuzustu = false
            private var yuzustuAn = 0L
            override fun onSensorChanged(e: SensorEvent) {
                val yuzustu = yuzustuMu(e.values[0], e.values[1], e.values[2])
                if (ilk) { ilk = false; bastanYuzustu = yuzustu }
                if (!yuzustu) { bastanYuzustu = false; yuzustuAn = 0; return }
                // Arama geldiğinde telefon zaten yüzüstüyse susturulmaz; ancak kaldırılıp yeniden konunca.
                if (bastanYuzustu) return
                val simdi = SystemClock.elapsedRealtime()
                if (yuzustuAn == 0L) yuzustuAn = simdi
                else if (simdi - yuzustuAn >= 350) {
                    Telefon.zilSustur()
                    sustur()
                }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }
        if (sensorler?.registerListener(d, ivme, SensorManager.SENSOR_DELAY_UI) == true) dinleyici = d
    }

    private fun sensoruBirak() {
        dinleyici?.let { sensorler?.unregisterListener(it) }
        dinleyici = null
    }

    // --- Sessizdeyken de çalsın ---
    /** Telefon zilsiz (sessiz ya da titreşim) mi; Rahatsız etmeyin bu kişiye zaten izin veriyorsa sistem çalar. */
    private fun sistemCalmaz(): Boolean {
        val ses = c.getSystemService(AudioManager::class.java) ?: return false
        if (ses.ringerMode != AudioManager.RINGER_MODE_NORMAL) return true
        // Zil açık ama Rahatsız etmeyin açık: Android bu aramayı çaldırmayacaksa Hat çalar.
        val bildirim = c.getSystemService(android.app.NotificationManager::class.java) ?: return false
        if (bildirim.currentInterruptionFilter == android.app.NotificationManager.INTERRUPTION_FILTER_ALL) return false
        if (android.os.Build.VERSION.SDK_INT < 33) return true
        val numara = Telefon.arama.value.numara
        return runCatching { !bildirim.matchesCallFilter(android.net.Uri.fromParts("tel", numara, null)) }.getOrDefault(true)
    }

    private fun ozelCal(numara: String) {
        val uri = Telefon.kisiBul(numara)?.kisiId?.takeIf { it > 0 }?.let { KisiZili.oku(c, it) }
            ?: RingtoneManager.getActualDefaultRingtoneUri(c, RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val nitelik = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        oynatici = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(nitelik)
                setDataSource(c, uri)
                isLooping = true
                prepare()
                start()
            }
        }.onFailure { android.util.Log.w("Hat", "özel zil çalınamadı", it) }.getOrNull()
        runCatching {
            c.getSystemService(Vibrator::class.java)?.let { v ->
                @Suppress("DEPRECATION")
                v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 900, 700), 0), nitelik)
                titresiyor = true
            }
        }
    }

    private fun sesiDurdur() {
        oynatici?.let { runCatching { it.stop() }; it.release() }
        oynatici = null
        if (titresiyor) runCatching { c.getSystemService(Vibrator::class.java)?.cancel() }
        titresiyor = false
    }

    companion object {
        /** Şu an çalan aramayı izleyen yardımcı (Telefon.zilSustur bunu da durdurur). */
        @Volatile var etkin: ZilYardimcisi? = null

        /** Ekran aşağı bakıyor ve telefon düz: yerçekimi -z yönünde. */
        internal fun yuzustuMu(x: Float, y: Float, z: Float): Boolean = z < -8.5f && kotlin.math.abs(x) < 3f && kotlin.math.abs(y) < 3f
    }
}

/** Rehberde kişiye özel zil sesi (Android'in kendi alanı; Samsung Telefon da aynısını kullanır). */
object KisiZili {
    fun oku(c: Context, kisiId: Long): android.net.Uri? = runCatching {
        c.contentResolver.query(
            android.content.ContentUris.withAppendedId(android.provider.ContactsContract.Contacts.CONTENT_URI, kisiId),
            arrayOf(android.provider.ContactsContract.Contacts.CUSTOM_RINGTONE), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0)?.takeIf { s -> s.isNotBlank() }?.let(android.net.Uri::parse) else null
        }
    }.getOrNull()

    fun yaz(c: Context, kisiId: Long, uri: android.net.Uri?): Boolean = runCatching {
        val d = android.content.ContentValues().apply {
            put(android.provider.ContactsContract.Contacts.CUSTOM_RINGTONE, uri?.toString())
        }
        c.contentResolver.update(
            android.content.ContentUris.withAppendedId(android.provider.ContactsContract.Contacts.CONTENT_URI, kisiId), d, null, null) > 0
    }.getOrDefault(false)

    fun ad(c: Context, uri: android.net.Uri?): String? = uri?.let { runCatching { RingtoneManager.getRingtone(c, it)?.getTitle(c) }.getOrNull() }
}
