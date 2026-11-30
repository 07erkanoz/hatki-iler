package com.erkan.hat.olcum

import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TelefonOlcumu {
    @get:Rule val olcum = MacrobenchmarkRule()

    @Test
    fun sogukAcilis() = olcum.measureRepeated(
        packageName = PAKET,
        metrics = listOf(StartupTimingMetric()),
        iterations = 10,
        startupMode = StartupMode.COLD,
        setupBlock = { pressHome() },
        measureBlock = { startActivityAndWait() },
    )

    @Test
    fun gecmisKaydirma() = olcum.measureRepeated(
        packageName = PAKET,
        metrics = listOf(FrameTimingMetric()),
        iterations = 10,
        setupBlock = {
            killProcess()
            startActivityAndWait()
            checkNotNull(device.wait(Until.findObject(By.res("hat_arama_gecmisi")), 5_000)) {
                "Aramalar listesini açmak için Hat'ı varsayılan telefon uygulaması yap ve izinlerini ver."
            }
        },
        measureBlock = {
            val liste = checkNotNull(device.findObject(By.res("hat_arama_gecmisi")))
            liste.setGestureMargin(device.displayWidth / 6)
            repeat(3) { liste.scroll(Direction.DOWN, 0.8f) }
            repeat(3) { liste.scroll(Direction.UP, 0.8f) }
        },
    )

    private companion object {
        const val PAKET = "com.erkan.hat.telefon"
    }
}
