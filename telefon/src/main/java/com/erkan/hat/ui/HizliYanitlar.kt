package com.erkan.hat.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.R

/**
 * Mesajla reddetme için hazır yanıtlar. Kullanıcı düzenlemediyse dilin varsayılan dört mesajı kullanılır; düzenlenince
 * liste kaydedilir (en çok [EN_COK]). Tam ekran gelen arama ve yüzer kart aynı listeyi okur.
 */
object HizliYanitlar {
    const val EN_COK = 6
    private const val AYIRAC = "\u001F"
    private var sp: android.content.SharedPreferences? = null
    private var ozel by mutableStateOf<List<String>?>(null)

    fun baslat(c: Context) {
        sp = c.applicationContext.getSharedPreferences("hizli_yanitlar", Context.MODE_PRIVATE)
        ozel = sp?.getString("liste", null)?.split(AYIRAC)?.filter { it.isNotBlank() }
    }

    fun varsayilanlar(c: Context): List<String> = listOf(R.string.hizli_yanit_1, R.string.hizli_yanit_2,
        R.string.hizli_yanit_3, R.string.hizli_yanit_4).map { c.getString(it) }

    fun liste(c: Context): List<String> = ozel ?: varsayilanlar(c)

    fun yaz(liste: List<String>) {
        val temiz = liste.map { it.trim().replace(AYIRAC, " ") }.filter { it.isNotEmpty() }.take(EN_COK)
        ozel = temiz
        sp?.edit()?.putString("liste", temiz.joinToString(AYIRAC))?.apply()
    }

    fun sifirla() {
        ozel = null
        sp?.edit()?.remove("liste")?.apply()
    }
}

/** O an süren takvim etkinliği (takvim izni yoksa ya da toplantı yoksa null); gelen arama açıkken bir kez okunur. */
@Composable
fun suAnkiEtkinlik(): com.erkan.hat.Takvim.Etkinlik? {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember { com.erkan.hat.Takvim.suAnki(ctx) }
}

/** Gelen aramada yanıtlar: toplantı sürüyorsa en üstte bitiş saatli yanıt, sonra kullanıcının listesi. */
@Composable
fun gelenHizliYanitlari(): List<String> {
    val e = suAnkiEtkinlik()
    val l = hizliYanitlar()
    return if (e == null) l else listOf(androidx.compose.ui.res.stringResource(com.erkan.hat.R.string.takvim_yanit,
        com.erkan.hat.Takvim.saat(e.bitis))) + l
}

/** Composable içinden: o anki liste (dil değişince varsayılanlar da değişir). */
@Composable
fun hizliYanitlar(): List<String> = HizliYanitlar.liste(androidx.compose.ui.platform.LocalContext.current)

/** Ayarlar > Gelen arama > Mesajla reddet: ekle, düzenle, sil, yukarı taşı, varsayılanlara dön. */
@Composable
internal fun HizliYanitDuzenleyici() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val liste = hizliYanitlar()
    var duzenlenen by remember { mutableIntStateOf(-1) }
    var metin by remember { mutableStateOf("") }
    val kaydet = {
        val yeni = liste.toMutableList()
        if (duzenlenen >= yeni.size) yeni.add(metin) else if (duzenlenen >= 0) yeni[duzenlenen] = metin
        HizliYanitlar.yaz(yeni)
        duzenlenen = -1
    }
    val satirlar = if (duzenlenen >= liste.size) liste + "" else liste
    satirlar.forEachIndexed { i, m ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (i == duzenlenen) Renk.Nane.copy(alpha = 0.06f) else Renk.Yuzey2)
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (i == duzenlenen) {
                BasicTextField(metin, { metin = it.take(160) }, textStyle = yazi(14.sp, 500, Renk.Metin),
                    cursorBrush = SolidColor(Renk.Nane), modifier = Modifier.weight(1f).padding(vertical = 8.dp))
                KucukDugme(Simge.TAMAM, Renk.Nane, stringResource(R.string.kaydet)) { kaydet() }
                KucukDugme(Simge.KAPAT, Renk.Soluk, stringResource(R.string.vazgec)) { duzenlenen = -1 }
            } else {
                Text(m, style = yazi(14.sp, 500, Renk.Metin), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp))
                if (i > 0) KucukDugme(Simge.YUKARI, Renk.Soluk, stringResource(R.string.yukari_tasi)) {
                    HizliYanitlar.yaz(liste.toMutableList().apply { add(i - 1, removeAt(i)) })
                }
                KucukDugme(Simge.KALEM, Renk.Metin2, stringResource(R.string.duzenle)) { duzenlenen = i; metin = m }
                if (liste.size > 1) KucukDugme(Simge.COP, Renk.Kirmizi, stringResource(R.string.sil)) {
                    HizliYanitlar.yaz(liste.toMutableList().apply { removeAt(i) })
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        if (liste.size < HizliYanitlar.EN_COK && duzenlenen < 0) Text("＋ " + stringResource(R.string.mesaj_ekle),
            style = yazi(13.5.sp, 750, Renk.Nane), modifier = Modifier.clip(RoundedCornerShape(12.dp))
                .basinca(0.96f, { duzenlenen = liste.size; metin = "" }).padding(8.dp))
        else Box(Modifier)
        Text(stringResource(R.string.varsayilanlara_don), style = yazi(12.5.sp, 650, Renk.Soluk),
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).basinca(0.96f, { duzenlenen = -1; HizliYanitlar.sifirla() }).padding(8.dp))
    }
}

@Composable
private fun KucukDugme(simge: String, renk: androidx.compose.ui.graphics.Color, ad: String, tikla: () -> Unit) {
    Box(Modifier.size(34.dp).clip(CircleShape).basinca(0.9f, tikla, ad), contentAlignment = Alignment.Center) {
        Ikon(simge, renk, 16.dp)
    }
}
