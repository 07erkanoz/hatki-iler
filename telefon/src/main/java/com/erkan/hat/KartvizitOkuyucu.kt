package com.erkan.hat

import android.app.Activity
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Kartvizit okuma (Google Play hizmetleri, telefonda): kamera ekranı ML Kit belge tarayıcısından gelir (Hat'a kamera
 * izni gerekmez, galeriden seçmeye de izin verir), yazı tanıma Latin modeliyle yapılır. Görüntü saklanmaz.
 */
object KartvizitOkuyucu {
    /** Tarayıcının açılış isteği; Play hizmetleri yoksa ya da tarayıcı açılamazsa null. */
    suspend fun tarayiciIstegi(a: Activity): IntentSender? = suspendCancellableCoroutine { d ->
        val secenek = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true).setPageLimit(1)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_BASE).build()
        runCatching {
            GmsDocumentScanning.getClient(secenek).getStartScanIntent(a)
                .addOnSuccessListener { if (d.isActive) d.resume(it) }
                .addOnFailureListener { HataKaydi.olay("kartvizit: tarayıcı açılamadı"); if (d.isActive) d.resume(null) }
        }.onFailure { if (d.isActive) d.resume(null) }
    }

    /** Tarayıcı sonucundaki ilk sayfanın görüntüsü. */
    fun sonucGoruntusu(veri: android.content.Intent?): Uri? = runCatching {
        com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult.fromActivityResultIntent(veri)?.pages?.firstOrNull()?.imageUri
    }.getOrNull()

    /** Görüntüdeki satırlar (yükseklikleriyle); okunamazsa null. */
    suspend fun oku(c: Context, uri: Uri): List<Kartvizit.Satir>? = suspendCancellableCoroutine { d ->
        val goruntu = runCatching { InputImage.fromFilePath(c, uri) }.getOrNull()
        if (goruntu == null) { d.resume(null); return@suspendCancellableCoroutine }
        val tanima = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        tanima.process(goruntu)
            .addOnSuccessListener { t ->
                val l = t.textBlocks.flatMap { b -> b.lines.map { Kartvizit.Satir(it.text, it.boundingBox?.height() ?: 0) } }
                if (d.isActive) d.resume(l)
            }
            .addOnFailureListener { HataKaydi.olay("kartvizit: okunamadı"); if (d.isActive) d.resume(null) }
            .addOnCompleteListener { tanima.close() }
    }
}
