package com.erkan.hat.samsung

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Hat (Nubia) uygulamasıyla aynı renkler. */
object Renk {
    val Zemin = Color(0xFF000000)
    val Yuzey = Color(0xFF121215)
    val Basili = Color(0xFF26262B)
    val Metin = Color(0xFFF4F4F5)
    val Soluk = Color(0xFFA1A1AA)
    val Nane = Color(0xFF7CF5C9)
    val NaneKoyu = Color(0xFF04130D)
    val Kirmizi = Color(0xFFFF5A5A)
}

fun yazi(boyut: TextUnit, kalinlik: Int = 600, renk: Color = Renk.Metin) =
    TextStyle(fontSize = boyut, fontWeight = FontWeight(kalinlik), color = renk)

/** Yuvarlak düğme ve altındaki yazı. */
@Composable
fun Daire(
    metin: String, etiket: String?, zemin: Color, yaziRengi: Color, boyut: Dp = 72.dp,
    yaziBoyutu: TextUnit = 15.sp, tikla: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(boyut).clip(CircleShape).background(zemin).clickable(role = Role.Button, onClickLabel = etiket ?: metin, onClick = tikla),
            contentAlignment = Alignment.Center
        ) { Text(metin, style = yazi(yaziBoyutu, 700, yaziRengi)) }
        if (etiket != null) Text(etiket, style = yazi(13.sp, 600, Renk.Soluk))
    }
}

val TUSLAR = listOf("123", "456", "789", "*0#")
private val ALT = mapOf('2' to "ABC", '3' to "DEF", '4' to "GHI", '5' to "JKL", '6' to "MNO", '7' to "PQRS", '8' to "TUV", '9' to "WXYZ", '0' to "+")

@Composable
fun TusTakimi(bas: (Char) -> Unit, uzunBas: ((Char) -> Unit)? = null) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TUSLAR.forEach { satir ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                satir.forEach { d ->
                    Box(
                        Modifier.size(78.dp).clip(CircleShape).background(Renk.Yuzey)
                            .combinedClickable(role = Role.Button, onClickLabel = d.toString(),
                                onLongClick = uzunBas?.let { f -> { f(d) } }) { bas(d) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d.toString(), style = yazi(30.sp, 500))
                            ALT[d]?.let { Text(it, style = yazi(10.sp, 700, Renk.Soluk), modifier = Modifier.padding(top = 0.dp)) }
                        }
                    }
                }
            }
        }
    }
}
