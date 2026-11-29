package com.erkan.hat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.R

/** SMS Samsung tarafında henüz yok; sahte liste göstermek yerine durumu açıkça söyler. */
@Composable
fun MesajlarEkrani() {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 14.dp)) {
        Text(stringResource(R.string.mesajlar_baslik), style = yazi(34.sp, 800, Renk.Metin, (-1).sp), modifier = Modifier.yuksel())
        Column(Modifier.fillMaxSize().padding(bottom = AltBosluk), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
            Box(Modifier.size(84.dp).clip(Yuvarlak26).background(Renk.Yuzey).border(1.dp, Renk.Cizgi, Yuvarlak26).yuksel(60),
                contentAlignment = Alignment.Center) { Ikon(Simge.MESAJ, Renk.Soluk, 34.dp) }
            Text(stringResource(R.string.mesajlar_yakinda), style = yazi(20.sp, 800), modifier = Modifier.padding(top = 20.dp).yuksel(120))
            Text(stringResource(R.string.mesajlar_yakinda_aciklama), style = yazi(14.sp, 500, Renk.Soluk).copy(lineHeight = 21.sp),
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp, start = 10.dp, end = 10.dp).yuksel(160))
        }
    }
}
