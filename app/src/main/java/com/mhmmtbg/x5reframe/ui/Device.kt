package com.mhmmtbg.x5reframe.ui

import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

/** Uygulamanın çalıştığı cihaz: telefon, tablet ya da televizyon. Metinler ve düzen buna göre değişir. */
enum class Device(val noun: String, val to: String, val at: String, val possessive: String) {
    PHONE("telefon", "telefona", "telefonda", "telefonun"),
    TABLET("tablet", "tablete", "tablette", "tabletin"),
    TV("TV", "TV'ye", "TV'de", "TV'nin");

    /** Cümle başı için büyük harfli biçimler. */
    val toCap get() = to.replaceFirstChar { it.uppercase() }
    val atCap get() = at.replaceFirstChar { it.uppercase() }

    companion object {
        /** Testler TV düzenini telefon emülatöründe de açabilsin diye zorlanabilir. */
        @Volatile var forced: Device? = null

        fun of(context: Context): Device {
            forced?.let { return it }
            val ui = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            val pm = context.packageManager
            return when {
                ui?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION || pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) -> TV
                context.resources.configuration.smallestScreenWidthDp >= 600 -> TABLET
                else -> PHONE
            }
        }

        fun isTv(context: Context) = of(context) == TV

        fun hasMic(context: Context) = context.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
        fun hasGyro(context: Context) = context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_GYROSCOPE)

        /** Belleği az cihaz (çoğu TV): önizleme tamponu ve önbellekler küçülür. */
        fun lowMemory(context: Context): Boolean {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            return am.isLowRamDevice || mi.totalMem < 3_300_000_000L
        }
    }
}
