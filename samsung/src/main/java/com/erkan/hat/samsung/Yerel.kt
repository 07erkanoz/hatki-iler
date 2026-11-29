package com.erkan.hat.samsung

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Samsung'daki köprü (Kopru, 127.0.0.1:47802) ile yerel bağlantı. Köprü "nubia 1/0" ile Nubia'nın bağlı olup
 * olmadığını, "tuş X" ile Nubia'da basılan tuşları bildirir. Köprü çalışmıyorsa Nubia bağlı değil sayılır.
 */
object Yerel {
    private val _nubia = MutableStateFlow(false)
    val nubia: StateFlow<Boolean> = _nubia
    /** Köprüden ilk yanıt geldi (ya da bağlanılamadı); öncesinde karar verilmez. */
    @Volatile var hazir = false
        private set
    @Volatile var tus: (Char) -> Unit = {}
    @Volatile private var calis = false
    @Volatile private var soket: Socket? = null
    private var is_: Thread? = null

    @Synchronized fun baslat() {
        calis = true
        if (is_?.isAlive == true) return
        hazir = false
        is_ = thread(name = "yerel", isDaemon = true) { dongu() }
    }

    fun durdur() { calis = false; runCatching { soket?.close() } }

    private fun dongu() {
        while (calis) {
            try {
                Socket().use { s ->
                    soket = s
                    s.connect(InetSocketAddress("127.0.0.1", 47802), 800)
                    val r = s.getInputStream().bufferedReader(Charsets.UTF_8)
                    while (true) {
                        val l = r.readLine() ?: break
                        when {
                            l.startsWith("nubia ") -> { _nubia.value = l.endsWith("1"); hazir = true }
                            l.startsWith("tuş ") && l.length == 5 -> tus(l[4])
                        }
                    }
                }
            } catch (_: Exception) { }
            _nubia.value = false
            hazir = true
            if (calis) SystemClock.sleep(1500)
        }
    }

    /** İlk durumu en fazla [ms] bekler. */
    fun bekle(ms: Long) {
        val son = SystemClock.uptimeMillis() + ms
        while (!hazir && SystemClock.uptimeMillis() < son) SystemClock.sleep(15)
        hazir = true
    }
}
