package com.mhmmtbg.x5reframe

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.view.KeyEvent.*
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mhmmtbg.x5reframe.pick.FileBrowserActivity
import com.mhmmtbg.x5reframe.pick.PickKind
import com.mhmmtbg.x5reframe.ui.Device
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Televizyon: yalnızca kumanda tuşlarıyla (dokunmadan) ekranlar gezilir ve düzenleme yapılır. */
@RunWith(AndroidJUnit4::class)
class TvTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private val realTv = ctx.packageManager.hasSystemFeature("android.software.leanback")

    private fun sh(cmd: String) = inst.uiAutomation.executeShellCommand(cmd).use { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes().decodeToString() }

    private fun key(vararg codes: Int, wait: Long = 350) = codes.forEach { inst.sendKeyDownUpSync(it); Thread.sleep(wait) }

    @Before fun setUp() {
        sh("appops set ${ctx.packageName} MANAGE_EXTERNAL_STORAGE allow")
        if (!realTv) { sh("wm size 1920x1080"); sh("wm density 320"); Thread.sleep(1500) }
        inst.setInTouchMode(false) // TV'de dokunma yok: odak açılışta verilir
        inst.runOnMainSync { Device.forced = Device.TV; com.mhmmtbg.x5reframe.ui.theme.ThemeMode.set(ctx, com.mhmmtbg.x5reframe.ui.theme.ThemeMode.DARK) }
    }

    @After fun tearDown() {
        Device.forced = null
        inst.setInTouchMode(true)
        if (!realTv) { sh("wm size reset"); sh("wm density reset") }
        inst.runOnMainSync { com.mhmmtbg.x5reframe.ui.theme.ThemeMode.set(ctx, com.mhmmtbg.x5reframe.ui.theme.ThemeMode.SYSTEM) }
    }

    @Test fun launcherEntry() {
        assertNotNull("TV ana ekranı girişi yok", ctx.packageManager.getLeanbackLaunchIntentForPackage(ctx.packageName))
        assertNotNull("TV afişi yok", ctx.packageManager.getApplicationBanner(ctx.packageName))
    }

    private fun photo(): File {
        val b = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(b); val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        cv.drawColor(android.graphics.Color.rgb(40, 70, 110))
        p.color = android.graphics.Color.rgb(240, 180, 60); cv.drawCircle(700f, 180f, 90f, p)
        p.color = android.graphics.Color.rgb(30, 120, 70); cv.drawRect(0f, 380f, 960f, 540f, p)
        return File(ctx.cacheDir, "tv_photo.png").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    @Test fun editorWithRemote() {
        ActivityScenario.launch<EditorActivity>(Intent(ctx, EditorActivity::class.java).setData(Uri.fromFile(photo()))).use { sc ->
            fun <T> ui(f: (EditorActivity) -> T): T { var o: T? = null; sc.onActivity { o = f(it) }; @Suppress("UNCHECKED_CAST") return o as T }
            val end = System.currentTimeMillis() + 30_000
            while (!ui { it.isLoadedForTest } && System.currentTimeMillis() < end) Thread.sleep(300)
            Thread.sleep(2500)
            shot("tv_editor")
            // Açılışta odak Oynat'ta: Tamam oynatır, yeniden Tamam durdurur
            key(KEYCODE_DPAD_CENTER, wait = 1200)
            assertTrue("Tamam tuşu oynatmadı", ui { it.controllerForTest!!.playing })
            key(KEYCODE_DPAD_CENTER, wait = 800)
            assertTrue("Tamam tuşu durdurmadı", !ui { it.controllerForTest!!.playing })
            // Aşağı: zaman çizelgesi; sağ tuşu ileri sarar
            val t0 = ui { it.controllerForTest!!.positionUs }
            key(KEYCODE_DPAD_DOWN); shot("tv_timeline")
            key(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT)
            val t1 = ui { it.controllerForTest!!.positionUs }
            assertTrue("çizelgede sarma çalışmadı ($t0 → $t1)", t1 >= t0 + 200_000)
            // Yukarı, yukarı: önizleme; Tamam, Tamam, yukarı: yakınlaştırır
            key(KEYCODE_DPAD_UP, KEYCODE_DPAD_UP); shot("tv_preview")
            val f0 = ui { it.controllerForTest!!.currentView.fov }
            key(KEYCODE_DPAD_CENTER, KEYCODE_DPAD_CENTER, KEYCODE_DPAD_UP, KEYCODE_DPAD_UP, KEYCODE_DPAD_UP); shot("tv_zoom")
            val f1 = ui { it.controllerForTest!!.currentView.fov }
            assertTrue("kumandayla yakınlaştırma çalışmadı ($f0 → $f1)", f1 < f0)
            // Geri kadraj kipinden çıkar, düzenleyiciden değil
            key(KEYCODE_BACK)
            assertTrue("Geri tuşu düzenleyiciyi kapattı", sc.state.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))
            // Sağ: araç şeridi; Tamam panel açar; Geri paneli kapatır
            key(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER, wait = 700); shot("tv_panel")
            key(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_DOWN)
            Thread.sleep(2500); shot("tv_panel2")
            val ratio = sunRatio()
            assertTrue("panel açılınca önizleme ezildi (daire oranı $ratio)", ratio in 0.9..1.1)
            key(KEYCODE_BACK)
            assertTrue("Geri tuşu paneli kapatmak yerine çıktı", sc.state.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))
            // Medya tuşu odaktan bağımsız çalışır
            key(KEYCODE_MEDIA_PLAY_PAUSE, wait = 900)
            assertTrue("medya tuşu oynatmadı", ui { it.controllerForTest!!.playing })
            key(KEYCODE_MEDIA_PLAY_PAUSE)
        }
    }

    @Test fun screens() {
        for ((tab, name) in listOf(0 to "home", 1 to "album", 2 to "settings")) {
            ctx.getSharedPreferences("prefs", android.content.Context.MODE_PRIVATE).edit().putInt(MainActivity.KEY_TAB, tab).commit()
            ActivityScenario.launch(MainActivity::class.java).use {
                Thread.sleep(2500); shot("tv_$name")
                key(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_DOWN); shot("tv_${name}_2")
            }
        }
        ActivityScenario.launch(com.mhmmtbg.x5reframe.camera.CameraActivity::class.java).use { Thread.sleep(2500); shot("tv_camera") }
        val clip = File("/data/local/tmp/clip.insv"); val lrv = File("/data/local/tmp/clip.lrv")
        if (clip.exists() && !realTv) ActivityScenario.launch<EditorActivity>(Intent(ctx, EditorActivity::class.java).setData(Uri.fromFile(clip))
            .putExtra(EditorActivity.EXTRA_LRV, Uri.fromFile(lrv).toString()).putExtra(EditorActivity.EXTRA_VIEWER, true)).use { Thread.sleep(8000); shot("tv_viewer") }
    }

    /** Dosya gezgini: Dahili depolama › klasör › dosya, yalnızca kumandayla. */
    @Test fun fileBrowser() {
        sh("mkdir -p /sdcard/AAA_tv")
        val src = photo()
        val dst = File("/sdcard/AAA_tv/ornek.png")
        src.copyTo(dst, overwrite = true)
        ctx.getSharedPreferences("prefs", android.content.Context.MODE_PRIVATE).edit().remove("browser_last").commit()
        ActivityScenario.launchActivityForResult<FileBrowserActivity>(Intent(ctx, FileBrowserActivity::class.java)
            .putExtra(FileBrowserActivity.EXTRA_KIND, PickKind.IMAGE.name)).use { sc ->
            Thread.sleep(2000); shot("tv_browser_roots")
            key(KEYCODE_DPAD_CENTER, wait = 1500); shot("tv_browser_folder")
            key(KEYCODE_DPAD_CENTER, wait = 1500); shot("tv_browser_files")
            key(KEYCODE_DPAD_CENTER, wait = 1500)
            val r = sc.result
            assertEquals(android.app.Activity.RESULT_OK, r.resultCode)
            val uris = r.resultData.getStringArrayExtra(FileBrowserActivity.RESULT_URIS)!!
            assertEquals(1, uris.size)
            assertTrue(uris[0], uris[0].endsWith("AAA_tv/ornek.png"))
            ctx.contentResolver.openInputStream(Uri.parse(uris[0]))!!.use { assertTrue(it.read() >= 0) }
        }
        dst.delete()
    }

    /** Örnek fotoğraftaki turuncu dairenin ekrandaki en / boy oranı. */
    private fun sunRatio(): Double {
        val b = inst.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false)
        var x0 = b.width; var x1 = 0; var y0 = b.height; var y1 = 0
        // Yalnız önizleme bölgesi (çizelgedeki küçük kareler hariç)
        for (y in 0 until b.height * 6 / 10 step 2) for (x in 0 until b.width / 2 step 2) {
            val c = b.getPixel(x, y)
            val r = (c shr 16) and 0xff; val g = (c shr 8) and 0xff; val bl = c and 0xff
            if (r > 200 && g in 140..210 && bl < 110) { x0 = minOf(x0, x); x1 = maxOf(x1, x); y0 = minOf(y0, y); y1 = maxOf(y1, y) }
        }
        return (x1 - x0).toDouble() / (y1 - y0).coerceAtLeast(1)
    }

    private fun shot(name: String) {
        val bmp = inst.uiAutomation.takeScreenshot() ?: return
        val v = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, (if (realTv) "real_" else "") + "$name.png")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/x5test")
        }
        runCatching {
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)!!
            ctx.contentResolver.openOutputStream(uri)!!.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
