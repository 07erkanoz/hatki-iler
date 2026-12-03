package com.erkan.hat.ui

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.R

/** Aramalar ekranının bir filtre birleşimi: yalnız cevapsız, hat (null hepsi), son kaç gün (0 hepsi). */
data class AramaGorunumu(val ad: String, val cevapsiz: Boolean, val hat: String?, val gun: Int)

/** Kaydedilmiş görünümler (en çok [EN_COK]); telefonda kalır. */
object AramaGorunumleri {
    const val EN_COK = 6
    private var sp: android.content.SharedPreferences? = null
    var liste by mutableStateOf<List<AramaGorunumu>>(emptyList())
        private set

    fun baslat(c: Context) {
        sp = c.applicationContext.getSharedPreferences("arama_gorunumleri", Context.MODE_PRIVATE)
        liste = sp?.getString("liste", null).orEmpty().lines().mapNotNull { s ->
            val p = s.split('\t')
            if (p.size < 4 || p[0].isBlank()) null else AramaGorunumu(p[0], p[1] == "1", p[2].ifBlank { null }, p[3].toIntOrNull() ?: 0)
        }
    }

    private fun yaz(l: List<AramaGorunumu>) {
        liste = l.take(EN_COK)
        sp?.edit()?.putString("liste", liste.joinToString("\n") {
            listOf(it.ad.replace('\t', ' ').replace('\n', ' '), if (it.cevapsiz) "1" else "0", it.hat.orEmpty(), it.gun.toString()).joinToString("\t")
        })?.apply()
    }

    fun ekle(g: AramaGorunumu) = yaz(liste.filterNot { it.ad == g.ad } + g)
    fun sil(g: AramaGorunumu) = yaz(liste - g)
}

/** Görünüm çipleri: Tümü, kayıtlılar (uzun bas: sil), + Görünüm (o anki filtreyi adıyla kaydeder). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GorunumCipleri(
    cevapsiz: Boolean, hat: String?, gun: Int, hatAdi: (String) -> String?,
    uygula: (AramaGorunumu) -> Unit, modifier: Modifier = Modifier,
) {
    var kaydet by remember { mutableStateOf(false) }
    var silinecek by remember { mutableStateOf<AramaGorunumu?>(null) }
    val secili = AramaGorunumleri.liste.firstOrNull { it.cevapsiz == cevapsiz && it.hat == hat && it.gun == gun }
    val tumu = !cevapsiz && hat == null && gun == 0
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Cip(stringResource(R.string.tumu), tumu) { uygula(AramaGorunumu("", false, null, 0)) }
        AramaGorunumleri.liste.forEach { g ->
            Cip(g.ad, g == secili, uzunBas = { silinecek = g }) { uygula(g) }
        }
        if (!tumu && secili == null && AramaGorunumleri.liste.size < AramaGorunumleri.EN_COK)
            Cip("＋ " + stringResource(R.string.gorunum_kaydet_kisa), false, vurgulu = true) { kaydet = true }
    }
    if (kaydet) {
        val parcalar = buildList {
            hat?.let { hatAdi(it) }?.let(::add)
            if (cevapsiz) add(stringResource(R.string.cevapsiz).lowercase())
            if (gun > 0) add(if (gun == 1) stringResource(R.string.bugun).lowercase() else stringResource(R.string.son_gun, gun))
        }
        var ad by remember { mutableStateOf(parcalar.joinToString(" · ")) }
        AlertDialog(
            onDismissRequest = { kaydet = false },
            containerColor = Renk.KartOpak,
            title = { Text(stringResource(R.string.gorunum_kaydet), style = yazi(17.sp, 800, Renk.Metin)) },
            text = {
                BasicTextField(ad, { ad = it.take(40) }, singleLine = true, textStyle = yazi(15.sp, 600, Renk.Metin),
                    cursorBrush = SolidColor(Renk.Nane),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Renk.Yuzey2).padding(12.dp))
            },
            confirmButton = {
                TextButton(onClick = {
                    if (ad.isNotBlank()) AramaGorunumleri.ekle(AramaGorunumu(ad.trim(), cevapsiz, hat, gun))
                    kaydet = false
                }) { Text(stringResource(R.string.kaydet), color = Renk.Nane) }
            },
            dismissButton = { TextButton(onClick = { kaydet = false }) { Text(stringResource(R.string.vazgec), color = Renk.Soluk) } },
        )
    }
    silinecek?.let { g ->
        AlertDialog(
            onDismissRequest = { silinecek = null },
            containerColor = Renk.KartOpak,
            title = { Text(g.ad, style = yazi(17.sp, 800, Renk.Metin)) },
            text = { Text(stringResource(R.string.gorunum_sil_soru), style = yazi(14.sp, 500, Renk.Metin2)) },
            confirmButton = { TextButton(onClick = { AramaGorunumleri.sil(g); silinecek = null }) { Text(stringResource(R.string.sil), color = Renk.Kirmizi) } },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text(stringResource(R.string.vazgec), color = Renk.Soluk) } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cip(ad: String, secili: Boolean, vurgulu: Boolean = false, uzunBas: (() -> Unit)? = null, tikla: () -> Unit) {
    val sekil = RoundedCornerShape(14.dp)
    Text(ad, style = yazi(12.5.sp, 700, if (secili || vurgulu) Renk.Nane else Renk.Metin2), maxLines = 1,
        modifier = Modifier.clip(sekil).background(if (secili) Renk.Nane.copy(alpha = 0.14f) else Renk.Yuzey)
            .border(1.dp, if (secili) Renk.Nane.copy(alpha = 0.5f) else Renk.Cizgi2, sekil)
            .combinedClickable(onLongClick = uzunBas, onClick = tikla).padding(horizontal = 11.dp, vertical = 7.dp))
}
