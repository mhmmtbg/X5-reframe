package com.mhmmtbg.x5reframe.update

import android.content.Context
import android.content.Intent
import android.os.Process
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Uygulama içi güncelleme: GitHub'daki "builds" dalından sürüm bilgisi okunur, cihazın mimarisine uygun APK
 * indirilir ve sistem yükleyicisi açılır (TV'de tarayıcı olmadığından gereklidir).
 */
object Updater {
    private const val BASE = "https://github.com/mhmmtbg/X5-reframe/raw/builds/"

    class Info(val code: Long, val name: String)

    /** 64 bit süreçte arm64 paketi, 32 bit sistemlerde (çoğu TV) armeabi-v7a paketi. */
    fun apkName() = if (Process.is64Bit()) "x5-reframe.apk" else "x5-reframe-tv.apk"

    /** "sürümKodu sürümAdı" biçimindeki tek satır. */
    fun parse(text: String): Info? {
        val p = text.trim().split(Regex("\\s+"))
        return p.getOrNull(0)?.toLongOrNull()?.let { Info(it, p.getOrNull(1) ?: "?") }
    }

    private fun open(path: String) = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000; readTimeout = 30_000; instanceFollowRedirects = true
        if (responseCode !in 200..299) { val c = responseCode; disconnect(); throw java.io.IOException("sunucu $c yanıtı verdi") }
    }

    fun latest(): Info {
        val c = open("version.txt")
        return try { parse(c.inputStream.bufferedReader().readText()) ?: throw java.io.IOException("sürüm bilgisi okunamadı") } finally { c.disconnect() }
    }

    fun installedCode(context: Context): Long = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode

    fun download(context: Context, progress: (Float) -> Unit): File {
        val out = File(File(context.cacheDir, "update").apply { mkdirs() }, "update.apk")
        val c = open(apkName())
        try {
            val total = c.contentLengthLong
            var got = 0L
            c.inputStream.use { i ->
                out.outputStream().use { o ->
                    val buf = ByteArray(1 shl 16)
                    while (true) { val n = i.read(buf); if (n < 0) break; o.write(buf, 0, n); got += n; if (total > 0) progress(got.toFloat() / total) }
                }
            }
            if (total > 0 && got != total) throw java.io.IOException("indirme yarım kaldı")
        } finally { c.disconnect() }
        return out
    }

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", apk)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
