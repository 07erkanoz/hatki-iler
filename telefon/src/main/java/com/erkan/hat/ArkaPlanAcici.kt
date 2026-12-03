package com.erkan.hat

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowManager

/**
 * Arka plandan gelen arama ekranını açmak için görünür üst pencere. Android 15 ve sonrası "üstte göster" iznini
 * ancak uygulamanın ekranda görünen bir üst penceresi varken arka plandan ekran açma izni sayıyor; yoksa
 * startActivity hata vermeden yok sayılıyor (ana ekrandayken ara ara yüzen kart çıkmasının nedeni).
 * 1 piksellik, saydam, dokunulmaz pencere eklenir; çizildikten sonra ekran açılır; pencere kısa süre sonra kalkar.
 */
internal object ArkaPlanAcici {
    private val ana = Handler(Looper.getMainLooper())
    private var pencere: View? = null
    private val kaldir = Runnable { kaldir() }

    /** İzin yoksa ya da pencere eklenemezse false (çağıran doğrudan dener). */
    fun ac(c: Context, niyet: Intent): Boolean {
        if (!Settings.canDrawOverlays(c)) return false
        val wm = c.getSystemService(WindowManager::class.java) ?: return false
        kaldir()
        val v = View(c)
        val p = WindowManager.LayoutParams(1, 1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
        if (runCatching { wm.addView(v, p) }.isFailure) return false
        pencere = v
        // Pencere sistemde görünür olsun diye bir kare beklenir; ekran ondan sonra açılır.
        v.postOnAnimation {
            runCatching { c.startActivity(niyet) }.onFailure { HataKaydi.olay("gelen ekranı açılamadı: ${it.javaClass.simpleName}") }
        }
        ana.removeCallbacks(kaldir)
        ana.postDelayed(kaldir, 2_500L)
        return true
    }

    private fun kaldir() {
        ana.removeCallbacks(kaldir)
        val v = pencere ?: return
        pencere = null
        runCatching { v.context.getSystemService(WindowManager::class.java).removeViewImmediate(v) }
    }
}
