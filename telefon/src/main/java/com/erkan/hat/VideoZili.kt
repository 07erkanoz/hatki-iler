package com.erkan.hat

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Environment
import android.provider.ContactsContract
import android.provider.MediaStore
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.nio.ByteBuffer

/**
 * "Videonun sesi zil sesi olsun": videonun seçili bölümünün sesi ayrı bir ses dosyası olarak (Zil sesleri/Hat)
 * kaydedilir ve kişinin rehberdeki özel zil sesi yapılır. Zili yine Android çalar; sessiz, titreşim ve Rahatsız
 * Etmeyin olduğu gibi geçerli kalır. Kapatılınca kişinin eski zil sesi geri yüklenir ve dosya silinir.
 */
object VideoZili {
    enum class Durum { HAZIRLANIYOR, SES_YOK, IZIN_YOK, KISI_YOK, HATA }

    /** Numara anahtarı → son işlemin durumu (arayüzde anahtarın altında gösterilir; başarıda kaldırılır). */
    val durumlar = mutableStateMapOf<String, Durum>()

    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val kilit = Mutex()

    private fun sp(c: Context) = c.getSharedPreferences("video_zili", Context.MODE_PRIVATE)

    /** [Afisler.yaz]'dan: önceki ve yeni afişe göre zil sesini kurar, yeniler ya da kaldırır. */
    fun degisti(c: Context, numara: String, eski: Afis?, yeni: Afis?) {
        val oncekiAcik = eski?.tur == AfisTuru.VIDEO && eski.zilSesi
        val simdiAcik = yeni?.tur == AfisTuru.VIDEO && yeni.zilSesi
        if (!oncekiAcik && !simdiAcik) return
        val ayni = oncekiAcik && simdiAcik && eski!!.baslangicMs == yeni!!.baslangicMs && eski.videoAdi == yeni.videoAdi
        if (ayni) return
        val ctx = c.applicationContext
        val anahtar = numaraAnahtari(numara)
        if (simdiAcik) durumlar[anahtar] = Durum.HAZIRLANIYOR
        kapsam.launch {
            kilit.withLock {
                if (oncekiAcik) runCatching { kaldir(ctx, numara) }
                if (simdiAcik) {
                    val sonuc = runCatching { kur(ctx, numara, yeni!!.baslangicMs) }.getOrElse { Durum.HATA }
                    if (sonuc == null) durumlar.remove(anahtar)
                    else {
                        durumlar[anahtar] = sonuc
                        // Kurulamadıysa anahtar kapanır; kişi yine eski zil sesiyle aranır.
                        Afisler.oku(numara)?.takeIf { it.zilSesi }?.let { Afisler.yaz(numara, it.copy(zilSesi = false)) }
                    }
                }
            }
        }
    }

    /** Başarıda null, değilse nedeni. */
    private fun kur(c: Context, numara: String, baslangicMs: Long): Durum? {
        if (c.checkSelfPermission(Manifest.permission.WRITE_CONTACTS) != PackageManager.PERMISSION_GRANTED) return Durum.IZIN_YOK
        val kisiler = kisiKimlikleri(c, numara)
        if (kisiler.isEmpty()) return Durum.KISI_YOK
        val video = Afisler.videoDosyasi(numara).takeIf { it.exists() } ?: return Durum.HATA
        val anahtar = numaraAnahtari(numara)
        val cr = c.contentResolver
        val degerler = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, "Hat $anahtar.m4a")
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
            put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_RINGTONES + "/Hat")
            put(MediaStore.Audio.Media.IS_RINGTONE, 1)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = cr.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, degerler) ?: return Durum.HATA
        val sonuc = runCatching {
            cr.openFileDescriptor(uri, "w")!!.use { fd -> sesiAyir(video.path, fd.fileDescriptor, baslangicMs) }
        }.getOrElse { Durum.HATA }
        if (sonuc != null) { runCatching { cr.delete(uri, null, null) }; return sonuc }
        cr.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)

        val kayit = sp(c).edit()
        kayit.putString("uri_$anahtar", uri.toString())
        for (id in kisiler) {
            val kisiUri = android.content.ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)
            val eskiZil = cr.query(kisiUri, arrayOf(ContactsContract.Contacts.CUSTOM_RINGTONE), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
            // Eski zil sesi bir kez saklanır (yenilemede kendi dosyamızın üstüne yazılmasın).
            if (!sp(c).contains("eski_$id")) kayit.putString("eski_$id", eskiZil ?: "")
            cr.update(kisiUri, ContentValues().apply { put(ContactsContract.Contacts.CUSTOM_RINGTONE, uri.toString()) }, null, null)
        }
        kayit.putString("kisiler_$anahtar", kisiler.joinToString(","))
        kayit.apply()
        return null
    }

    private fun kaldir(c: Context, numara: String) {
        val anahtar = numaraAnahtari(numara)
        val sp = sp(c)
        val uri = sp.getString("uri_$anahtar", null) ?: return
        val cr = c.contentResolver
        val kayit = sp.edit()
        val kisiler = sp.getString("kisiler_$anahtar", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
        if (c.checkSelfPermission(Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            for (id in kisiler) {
                val kisiUri = android.content.ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)
                val simdiki = cr.query(kisiUri, arrayOf(ContactsContract.Contacts.CUSTOM_RINGTONE), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
                // Kişinin zil sesi bu arada elle değiştirildiyse dokunulmaz.
                if (simdiki == uri) {
                    val eski = sp.getString("eski_$id", "").orEmpty().ifBlank { null }
                    cr.update(kisiUri, ContentValues().apply { put(ContactsContract.Contacts.CUSTOM_RINGTONE, eski) }, null, null)
                }
                kayit.remove("eski_$id")
            }
        }
        runCatching { cr.delete(Uri.parse(uri), null, null) }
        kayit.remove("uri_$anahtar").remove("kisiler_$anahtar").apply()
    }

    private fun kisiKimlikleri(c: Context, numara: String): List<Long> {
        val arama = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(numara))
        return c.contentResolver.query(arama, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)?.use { k ->
            buildList { while (k.moveToNext()) add(k.getLong(0)) }.distinct()
        }.orEmpty()
    }

    /** Videonun ses izini yeniden kodlamadan [baslangicMs]'den itibaren [Afisler.VIDEO_SURE_MS] boyunca kopyalar. */
    private fun sesiAyir(kaynak: String, hedef: java.io.FileDescriptor, baslangicMs: Long): Durum? {
        val cikarici = MediaExtractor()
        try {
            cikarici.setDataSource(kaynak)
            val iz = (0 until cikarici.trackCount).firstOrNull {
                cikarici.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return Durum.SES_YOK
            cikarici.selectTrack(iz)
            val bicim = cikarici.getTrackFormat(iz)
            val karistirici = runCatching { MediaMuxer(hedef, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4) }.getOrElse { return Durum.HATA }
            try {
                val hedefIz = runCatching { karistirici.addTrack(bicim) }.getOrElse { return Durum.SES_YOK }
                karistirici.start()
                val basUs = baslangicMs * 1000
                val sonUs = basUs + Afisler.VIDEO_SURE_MS * 1000
                cikarici.seekTo(basUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                val tampon = ByteBuffer.allocate(bicim.takeIf { it.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE) }
                    ?.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)?.coerceAtLeast(64 * 1024) ?: (256 * 1024))
                val bilgi = MediaCodec.BufferInfo()
                var yazilan = 0
                while (true) {
                    val boy = cikarici.readSampleData(tampon, 0)
                    if (boy < 0) break
                    val zaman = cikarici.sampleTime
                    if (zaman > sonUs) break
                    if (zaman >= basUs - 50_000) {
                        bilgi.set(0, boy, (zaman - basUs).coerceAtLeast(0), if (cikarici.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                        karistirici.writeSampleData(hedefIz, tampon, bilgi)
                        yazilan++
                    }
                    cikarici.advance()
                }
                karistirici.stop()
                return if (yazilan == 0) Durum.SES_YOK else null
            } finally {
                runCatching { karistirici.release() }
            }
        } finally {
            cikarici.release()
        }
    }
}
