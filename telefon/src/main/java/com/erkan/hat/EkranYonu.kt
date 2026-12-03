package com.erkan.hat

import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.lifecycleScope
import com.erkan.hat.ui.Gorunum
import kotlinx.coroutines.launch

/** "Hep dik" ayarını pencereye uygular; ayar değişince açık pencere de hemen döner. */
internal fun ComponentActivity.ekranYonunuIzle() {
    lifecycleScope.launch {
        snapshotFlow { Gorunum.hepDik }.collect { dik ->
            val yon = if (dik) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            if (requestedOrientation != yon) requestedOrientation = yon
        }
    }
}
