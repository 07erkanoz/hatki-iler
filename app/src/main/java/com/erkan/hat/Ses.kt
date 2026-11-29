package com.erkan.hat

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import kotlin.concurrent.thread
import kotlin.math.abs

/**
 * Görüşme sesi: 16 kHz tek kanal, 20 ms'lik UDP paketleri (2 bayt sıra + 640 bayt PCM), Samsung'un 47801'ine.
 * Yankıyı Android'in iletişim kipi ve AcousticEchoCanceler giderir. Yalnız görüşmede açıktır.
 */
object Ses {
    private const val TAG = "Ses"
    private const val PORT = 47801
    private const val HIZ = 16000
    private const val CERCEVE = 320

    private val _acik = MutableStateFlow(false)
    val acik: StateFlow<Boolean> = _acik
    private val _geliyor = MutableStateFlow(false)
    /** Son yarım saniyede Samsung'dan ses paketi geldi mi. */
    val geliyor: StateFlow<Boolean> = _geliyor
    private val _sessiz = MutableStateFlow(false)
    val sessiz: StateFlow<Boolean> = _sessiz
    private val _hoparlor = MutableStateFlow(false)
    val hoparlor: StateFlow<Boolean> = _hoparlor
    private val _seviye = MutableStateFlow(0f)
    /** Karşı tarafın ses düzeyi, 0..1; görüşme ekranındaki dalga için. */
    val seviye: StateFlow<Float> = _seviye

    @Volatile private var calis = false
    private var am: AudioManager? = null
    private var wifiKilidi: WifiManager.WifiLock? = null
    private var soket: DatagramSocket? = null
    private var kayit: AudioRecord? = null
    private var calar: AudioTrack? = null
    private val isler = ArrayList<Thread>()

    @SuppressLint("MissingPermission")
    @Synchronized
    fun baslat(ctx: Context, hedef: InetAddress) {
        if (calis) return
        val a = ctx.getSystemService(AudioManager::class.java)
        am = a
        a.mode = AudioManager.MODE_IN_COMMUNICATION
        hoparloruUygula()
        wifiKilidi = ctx.getSystemService(WifiManager::class.java)
            .createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "hat:gorusme").apply { acquire() }

        val enAz = AudioRecord.getMinBufferSize(HIZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val r = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, HIZ, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(enAz, CERCEVE * 2 * 4))
        } catch (e: Exception) { Log.w(TAG, "mikrofon: ${e.message}"); null }
        if (r != null && r.state == AudioRecord.STATE_INITIALIZED) {
            if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(r.audioSessionId)?.enabled = true
            // Gürültü bastırma ve kazanç ayarı Samsung'un görüşme işlemcisinde zaten yapılıyor; Nubia'da da yapılınca ses
            // boğuk ve uğultulu oluyordu. Nubia ham (VOICE_RECOGNITION) kaydeder, yalnız yankı giderici denenir.
            kayit = r
        }

        val cikEnAz = AudioTrack.getMinBufferSize(HIZ, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(HIZ)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(maxOf(cikEnAz, CERCEVE * 2 * 6))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
        calar = t

        val s = DatagramSocket().apply { soTimeout = 500 }
        soket = s
        val varis = InetSocketAddress(hedef, PORT)
        calis = true
        _acik.value = true

        isler += thread(name = "ses-gonder", priority = Thread.MAX_PRIORITY) {
            val k = kayit
            val pcm = ShortArray(CERCEVE)
            val paket = ByteArray(2 + CERCEVE * 2)
            var sira = 0
            k?.startRecording()
            var sonra = System.nanoTime()
            while (calis) {
                if (k != null) {
                    var n = 0
                    while (n < CERCEVE && calis) { val x = k.read(pcm, n, CERCEVE - n); if (x <= 0) break; n += x }
                    if (n < CERCEVE) continue
                } else {
                    // Mikrofon yoksa da paket gitmeli: Samsung karşı sesi ancak bizden paket görünce yollar.
                    sonra += 20_000_000L
                    val bekle = (sonra - System.nanoTime()) / 1_000_000L
                    if (bekle > 0) Thread.sleep(bekle)
                    pcm.fill(0)
                }
                val sus = _sessiz.value
                paket[0] = sira.toByte(); paket[1] = (sira shr 8).toByte(); sira++
                for (i in 0 until CERCEVE) {
                    val v = if (sus) 0 else pcm[i].toInt()
                    paket[2 + 2 * i] = v.toByte(); paket[3 + 2 * i] = (v shr 8).toByte()
                }
                runCatching { s.send(DatagramPacket(paket, paket.size, varis)) }
            }
            runCatching { k?.stop() }
        }

        isler += thread(name = "ses-al", priority = Thread.MAX_PRIORITY) {
            val tampon = ByteArray(2048)
            val p = DatagramPacket(tampon, tampon.size)
            var sonSira = -1
            var bekleyen = 0
            var oynuyor = false
            var sonGelis = 0L
            while (calis) {
                try {
                    s.receive(p)
                } catch (_: SocketTimeoutException) {
                    if (System.currentTimeMillis() - sonGelis > 500) { _geliyor.value = false; _seviye.value = 0f }
                    continue
                } catch (e: Exception) { if (calis) Log.w(TAG, "al: ${e.message}"); break }
                if (p.length != 2 + CERCEVE * 2 || p.address != hedef) continue
                val sira = (tampon[0].toInt() and 0xff) or ((tampon[1].toInt() and 0xff) shl 8)
                if (sonSira >= 0) {
                    val fark = (sira - sonSira) and 0xffff
                    if (fark == 0 || fark > 0x8000) continue // yinelenen ya da geç kalmış
                }
                sonSira = sira
                sonGelis = System.currentTimeMillis()
                _geliyor.value = true
                var tepe = 0
                for (i in 0 until CERCEVE step 8) {
                    val v = (tampon[2 + 2 * i].toInt() and 0xff) or (tampon[3 + 2 * i].toInt() shl 8)
                    tepe = maxOf(tepe, abs(v.toShort().toInt()))
                }
                _seviye.value = (tepe / 12000f).coerceIn(0f, 1f)
                // Dolu tamponda bekleme yok: gecikme büyümesin, fazlası düşer.
                t.write(tampon, 2, CERCEVE * 2, AudioTrack.WRITE_NON_BLOCKING)
                if (!oynuyor && ++bekleyen >= 3) { t.play(); oynuyor = true }
            }
            runCatching { t.stop() }
        }
    }

    @Synchronized
    fun durdur() {
        if (!calis) return
        calis = false
        runCatching { soket?.close() }
        isler.forEach { runCatching { it.join(1000) } }
        isler.clear()
        runCatching { kayit?.release() }
        runCatching { calar?.release() }
        kayit = null; calar = null; soket = null
        am?.let { a -> runCatching { a.clearCommunicationDevice() }; a.mode = AudioManager.MODE_NORMAL }
        runCatching { wifiKilidi?.release() }
        wifiKilidi = null
        _acik.value = false
        _geliyor.value = false
        _seviye.value = 0f
        _sessiz.value = false
        _hoparlor.value = false
    }

    fun sessizDegistir() { _sessiz.value = !_sessiz.value }

    fun hoparlorDegistir() {
        _hoparlor.value = !_hoparlor.value
        hoparloruUygula()
    }

    private fun hoparloruUygula() {
        val a = am ?: return
        val istenen = if (_hoparlor.value) AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
        val aygit = a.availableCommunicationDevices.firstOrNull { it.type == istenen }
        if (aygit != null) a.setCommunicationDevice(aygit) else a.clearCommunicationDevice()
    }
}
