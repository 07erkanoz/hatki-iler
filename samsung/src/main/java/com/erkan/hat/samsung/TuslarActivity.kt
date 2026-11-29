package com.erkan.hat.samsung

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.telecom.TelecomManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Tuş takımı: Samsung'dan doğrudan arama (Nubia'nın şarjı bittiğinde de). DIAL isteklerini karşılar. */
class TuslarActivity : ComponentActivity() {
    private var numara by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Renk.Zemin.toArgb()), SystemBarStyle.dark(Renk.Zemin.toArgb()))
        super.onCreate(savedInstanceState)
        al(intent)
        Yerel.baslat()
        setContent { Ekran() }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); al(intent) }

    override fun onDestroy() { if (Cagri.servis == null) Yerel.durdur(); super.onDestroy() }

    private fun al(i: Intent?) {
        i?.data?.takeIf { it.scheme == "tel" }?.schemeSpecificPart?.let { n -> numara = n.filter { it.isDigit() || it in "+*#" } }
    }

    private fun ara() {
        if (numara.length < 2) return
        runCatching { getSystemService(TelecomManager::class.java).placeCall(Uri.fromParts("tel", numara, null), null) }
    }

    private val rehberNiyeti = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)

    @Composable
    private fun Ekran() {
        val nubia by Yerel.nubia.collectAsStateWithLifecycle()
        val rehberVar = packageManager.resolveActivity(rehberNiyeti, 0) != null
        Column(
            Modifier.fillMaxSize().background(Renk.Zemin).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.app_name), style = yazi(22.sp, 800), modifier = Modifier.weight(1f))
                if (rehberVar) Text(stringResource(R.string.rehber), style = yazi(15.sp, 700, Renk.Nane),
                    modifier = Modifier.clickable { startActivity(rehberNiyeti) }.padding(8.dp))
            }
            if (nubia) Text(stringResource(R.string.nubia_bagli), style = yazi(13.sp, 600, Renk.Soluk), modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.weight(1f))
            Text(numara.ifEmpty { stringResource(R.string.numara_gir) }, style = yazi(if (numara.isEmpty()) 20.sp else 34.sp, 500,
                if (numara.isEmpty()) Renk.Soluk else Renk.Metin), maxLines = 1)
            Spacer(Modifier.height(28.dp))
            TusTakimi({ d -> if (numara.length < 20) numara += d }, uzunBas = { d -> if (numara.length < 20) numara += if (d == '0') '+' else d })
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 28.dp), horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp))
                Daire("✆", null, Renk.Nane, Renk.NaneKoyu, 76.dp, 28.sp) { ara() }
                if (numara.isNotEmpty()) Daire("⌫", null, Renk.Zemin, Renk.Soluk, 64.dp, 24.sp) { numara = numara.dropLast(1) }
                else Box(Modifier.size(64.dp))
            }
        }
    }
}
