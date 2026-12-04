package com.erkan.hat

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Görüşme sonrası özet, görüşme ekranı açık değilken biten aramalar için: Hat'ın ana ekranında, başka bir uygulamada ya
 * da yüzer hap açıkken görüşme bitince özet kartı ekranın altında yüzer pencerede çıkar. Arama hizmetinden bağımsızdır
 * (son arama bitince Android hizmeti kapatır; pencere uygulama bağlamına bağlı kalır). "Üstte göster" izni gerekir.
 */
object OzetPenceresi {
    private var gorunum: ComposeView? = null
    private var sahip: Sahip? = null

    /** Telefon.sonBiten dolu ve görüşme ekranı görünmüyorsa kartı açar; sonBiten boşalınca kapatır. */
    fun guncelle(c: Context) {
        val ctx = c.applicationContext
        val sonu = Telefon.sonBiten.value
        if (sonu == null || Telefon.ekranGorunur.value || !Settings.canDrawOverlays(ctx)) { kapat(ctx); return }
        if (gorunum != null) return
        val wm = ctx.getSystemService(WindowManager::class.java)
        val yeniSahip = Sahip().apply { baslat() }
        val tip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        // Odak alabilir: "Not ekle" ile klavye açılabilsin. Dokunma kart dışına geçer (alttaki uygulama kullanılabilir).
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT, tip,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        val v = ComposeView(ctx).apply {
            setViewTreeLifecycleOwner(yeniSahip)
            setViewTreeSavedStateRegistryOwner(yeniSahip)
            setContent {
                // Geniş ekranda (Fold açık) kart sola yapışmasın: altta ortalı.
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) {
                    com.erkan.hat.ui.OzetKarti(sonu, kapat = Telefon::sonBiteniTemizle, modifier = Modifier.padding(bottom = 6.dp))
                }
            }
        }
        if (runCatching { wm.addView(v, params) }.isSuccess) { gorunum = v; sahip = yeniSahip } else yeniSahip.bitir()
    }

    private fun kapat(ctx: Context) {
        val v = gorunum ?: return
        runCatching { ctx.getSystemService(WindowManager::class.java).removeViewImmediate(v) }
        sahip?.bitir()
        gorunum = null; sahip = null
    }

    private class Sahip : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        fun baslat() {
            saved.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        fun bitir() = registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}
