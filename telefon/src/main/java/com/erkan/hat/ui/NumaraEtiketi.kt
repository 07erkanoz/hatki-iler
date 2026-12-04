package com.erkan.hat.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.erkan.hat.AramaKurallari
import com.erkan.hat.Kayit
import com.erkan.hat.KayitTuru
import com.erkan.hat.NumaraBilgisi
import com.erkan.hat.R
import com.erkan.hat.UlkeKodu

/** Rehberde olmayan numaranın türü: "Turkcell cep", "Sabit hat · Ankara", "0850 · Kurumsal", "🇩🇪 Almanya". */
@Composable
internal fun numaraBilgisiYazisi(numara: String): String? {
    val ctx = LocalContext.current
    val ulke = remember { NumaraBilgisi.simUlkesi(ctx) }
    val b = remember(numara, ulke) { NumaraBilgisi.bul(numara, ulke) } ?: return null
    return when (b.tur) {
        NumaraBilgisi.Tur.CEP -> b.ek?.let { stringResource(R.string.nb_cep, it) } ?: stringResource(R.string.nb_cep_yalin)
        NumaraBilgisi.Tur.SABIT -> stringResource(R.string.nb_sabit, b.ek.orEmpty())
        NumaraBilgisi.Tur.KURUMSAL -> stringResource(R.string.nb_kurumsal, b.ek.orEmpty())
        NumaraBilgisi.Tur.UCRETSIZ -> stringResource(R.string.nb_ucretsiz)
        NumaraBilgisi.Tur.YURT_DISI -> UlkeKodu.Ulke("", b.ek.orEmpty()).let { it.bayrak + " " + it.ad() }
    }
}

/** Geçmiş satırının kural / spam etiketi: "Sessiz geçti", "Hat reddetti", "Samsung Telefon engelledi", "Spam". */
@Composable
internal fun kayitEtiketi(k: Kayit): String? {
    val surum = AramaKurallari.surum.collectAsState().value
    val gecen = remember(k.numara, k.zaman, surum) { AramaKurallari.gecenBul(k.numara, k.zaman) }
    val spam = remember(k.numara, surum) { k.numara.isNotBlank() && AramaKurallari.spamMi(k.numara) }
    val hat = stringResource(R.string.app_name)
    return when {
        gecen?.neden == AramaKurallari.Neden.SESSIZ_SAAT -> stringResource(R.string.gecti_sessiz_saat)
        gecen?.eylem == AramaKurallari.Eylem.SESSIZ -> stringResource(R.string.gecti_sessiz)
        gecen?.eylem == AramaKurallari.Eylem.REDDET -> stringResource(R.string.gecti_red)
        k.tur == KayitTuru.ENGELLI && k.engelleyen != null && k.engelleyen != hat -> stringResource(R.string.engelledi_uygulama, k.engelleyen)
        spam -> stringResource(R.string.spam_etiket)
        else -> null
    }
}
