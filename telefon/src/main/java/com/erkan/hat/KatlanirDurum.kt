package com.erkan.hat

import android.app.Activity
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Pencere ve katlanabilir cihaz duruşu. */
internal enum class EkranDurusu { NORMAL, MASAUSTU, KITAP, GENIS }

internal data class KatlanirBilgi(
    val durus: EkranDurusu = EkranDurusu.NORMAL,
    val pipModu: Boolean = false,
)

internal fun katlanirDurusHesapla(
    genislikDp: Int,
    yariAcik: Boolean,
    yatayMentese: Boolean,
    dikeyMentese: Boolean,
): EkranDurusu = when {
    yariAcik && yatayMentese -> EkranDurusu.MASAUSTU
    yariAcik && dikeyMentese -> EkranDurusu.KITAP
    genislikDp >= 600 -> EkranDurusu.GENIS
    else -> EkranDurusu.NORMAL
}

internal fun Activity.katlanirDurumuIzle(
    kapsam: CoroutineScope,
    degisti: (EkranDurusu) -> Unit,
): Job = kapsam.launch {
    WindowInfoTracker.getOrCreate(this@katlanirDurumuIzle)
        .windowLayoutInfo(this@katlanirDurumuIzle)
        .collectLatest { bilgi ->
            val kat = bilgi.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
            val yariAcik = kat?.state == FoldingFeature.State.HALF_OPENED
            val yatay = kat?.orientation == FoldingFeature.Orientation.HORIZONTAL
            val dikey = kat?.orientation == FoldingFeature.Orientation.VERTICAL
            // Yapılandırma geç güncellenebilir; pencerenin o anki gerçek genişliği ölçülür.
            val enDp = runCatching {
                val olcu = androidx.window.layout.WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(this@katlanirDurumuIzle)
                (olcu.bounds.width() / resources.displayMetrics.density).toInt()
            }.getOrElse { resources.configuration.screenWidthDp }
            degisti(katlanirDurusHesapla(enDp, yariAcik, yatay, dikey))
        }
}
