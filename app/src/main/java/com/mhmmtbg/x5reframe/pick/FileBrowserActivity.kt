package com.mhmmtbg.x5reframe.pick

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mhmmtbg.x5reframe.album.Album
import com.mhmmtbg.x5reframe.album.AlbumItem
import com.mhmmtbg.x5reframe.ui.Device
import com.mhmmtbg.x5reframe.ui.Glyphs
import com.mhmmtbg.x5reframe.ui.kit.IconButton
import com.mhmmtbg.x5reframe.ui.kit.IconLabelButton
import com.mhmmtbg.x5reframe.ui.kit.LocalDevice
import com.mhmmtbg.x5reframe.ui.kit.Radius
import com.mhmmtbg.x5reframe.ui.kit.initialFocus
import com.mhmmtbg.x5reframe.ui.theme.Palette
import com.mhmmtbg.x5reframe.ui.theme.X5Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Uygulamanın kendi dosya gezgini: sistem dosya seçicisi olmayan cihazlar (Android TV) için.
 * Dahili depolamayı ve takılı USB / SD kartları listeler; kumandayla gezilir.
 */
class FileBrowserActivity : AppCompatActivity() {
    private class Root(val title: String, val dir: File, val usb: Boolean)

    private lateinit var kind: PickKind
    private var multi = false
    private var granted by mutableStateOf(false)
    private var dir by mutableStateOf<File?>(null)
    private var chosen by mutableStateOf<List<File>>(emptyList())

    private val media = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted = hasAccess() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        kind = PickKind.valueOf(intent.getStringExtra(EXTRA_KIND) ?: PickKind.MEDIA.name)
        multi = intent.getBooleanExtra(EXTRA_MULTI, false)
        granted = hasAccess()
        // Son gezilen klasör hâlâ duruyorsa oradan başla
        getSharedPreferences("prefs", MODE_PRIVATE).getString(KEY_LAST, null)?.let(::File)?.takeIf { granted && it.isDirectory && it.canRead() }?.let { dir = it }
        setContent { X5Theme { Screen() } }
    }

    override fun onResume() { super.onResume(); granted = hasAccess() }

    private fun fullAccess() = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun mediaPermissions() = if (Build.VERSION.SDK_INT >= 33)
        arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_AUDIO)
        else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    private fun hasAccess() = fullAccess() || mediaPermissions().all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    /** "Tüm dosyalara erişim" ayarını aç; bu ayar yoksa medya izinlerini iste. */
    private fun requestFull() {
        if (Build.VERSION.SDK_INT < 30) { media.launch(mediaPermissions()); return }
        val ok = listOf(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")),
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
        ).any { i -> runCatching { startActivity(i) }.isSuccess }
        if (!ok) media.launch(mediaPermissions())
    }

    private fun roots(): List<Root> {
        val out = ArrayList<Root>()
        if (Build.VERSION.SDK_INT >= 30) {
            val sm = getSystemService(Context.STORAGE_SERVICE) as StorageManager
            sm.storageVolumes.forEach { v ->
                val d = v.directory ?: return@forEach
                if (v.state == Environment.MEDIA_MOUNTED || v.state == Environment.MEDIA_MOUNTED_READ_ONLY)
                    out += Root(if (v.isPrimary) "Dahili depolama" else v.getDescription(this), d, !v.isPrimary)
            }
        } else {
            out += Root("Dahili depolama", Environment.getExternalStorageDirectory(), false)
            File("/storage").listFiles().orEmpty().filter { it.isDirectory && it.canRead() && it.name !in setOf("emulated", "self") }
                .forEach { out += Root("USB / SD kart (${it.name})", it, true) }
        }
        return out.sortedByDescending { it.usb }
    }

    private fun finishWith(files: List<File>) {
        dir?.let { getSharedPreferences("prefs", MODE_PRIVATE).edit().putString(KEY_LAST, it.path).apply() }
        setResult(RESULT_OK, Intent().putExtra(RESULT_URIS, files.map { Uri.fromFile(it).toString() }.toTypedArray()))
        finish()
    }

    private fun up() { val d = dir ?: return; dir = if (roots().any { it.dir == d }) null else d.parentFile }

    @Composable
    private fun Screen() {
        val tv = LocalDevice.current == Device.TV
        BackHandler(enabled = dir != null) { up() }
        Column(
            Modifier.fillMaxSize().background(Palette.Background).systemBarsPadding()
                .padding(horizontal = if (tv) 48.dp else 16.dp, vertical = if (tv) 24.dp else 8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ if (dir != null) up() else finish() }) { Icon(Glyphs.Back, "Geri", tint = Palette.Text) }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(kind.title, style = MaterialTheme.typography.titleLarge)
                    dir?.let { Text(shortPath(it), color = Palette.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                if (kind == PickKind.FOLDER) dir?.let { d -> IconLabelButton(Glyphs.Check, "Bu klasörü kullan", primary = true) { finishWith(listOf(d)) } }
                else if (multi && chosen.isNotEmpty()) IconLabelButton(Glyphs.Check, "Ekle (${chosen.size})", primary = true) { finishWith(chosen) }
            }
            Spacer(Modifier.height(14.dp))
            val d = dir
            when {
                !granted -> AccessNeeded()
                d == null -> Roots()
                else -> key(d.path) { Folder(d) }
            }
        }
    }

    private fun shortPath(f: File): String {
        val r = roots().firstOrNull { f.path == it.dir.path || f.path.startsWith(it.dir.path + "/") } ?: return f.path
        return r.title + f.path.removePrefix(r.dir.path).replace("/", " › ")
    }

    @Composable
    private fun AccessNeeded() {
        val where = LocalDevice.current
        Column(Modifier.widthIn(max = 560.dp).padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Dosyalara erişim gerekiyor", style = MaterialTheme.typography.titleLarge)
            Text("${where.atCap} ve takılı USB bellekteki videoları göstermek için izin ver. 360° .insv kliplerini görmek \"Tüm dosyalara erişim\" ister; " +
                "yalnızca normal video ve fotoğraflar için medya izni yeterli.", color = Palette.Muted, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconLabelButton(Glyphs.Folder, "Tüm dosyalara izin ver", Modifier.initialFocus(), primary = true) { requestFull() }
                if (Build.VERSION.SDK_INT >= 30) IconLabelButton(Glyphs.Video, "Yalnızca medya") { media.launch(mediaPermissions()) }
            }
        }
    }

    @Composable
    private fun Roots() {
        val list = remember { roots() }
        LazyVerticalGrid(GridCells.Adaptive(240.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(list) { i, r ->
                Row(
                    Modifier.initialFocus(enabled = i == 0).fillMaxWidth().clip(Radius.card).background(Palette.Surface).clickable { dir = r.dir }.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (r.usb) Glyphs.Usb else Glyphs.Folder, null, Modifier.size(28.dp), tint = Palette.AccentText)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(r.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${Formatter.formatShortFileSize(this@FileBrowserActivity, r.dir.freeSpace)} boş", color = Palette.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (list.none { it.usb }) item(span = { GridItemSpan(maxLineSpan) }) {
                Text("USB bellek ya da SD kart okuyucu takınca burada görünür.", color = Palette.Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }

    @Composable
    private fun Folder(d: File) {
        val files by produceState<List<File>?>(null, d.path) {
            value = withContext(Dispatchers.IO) {
                d.listFiles().orEmpty().filter { f -> !f.name.startsWith(".") && !(f.isDirectory && f.name in HIDDEN) && (f.isDirectory || f.extension.lowercase() in kind.exts) }
                    .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { if (it.isDirectory) it.name.lowercase() else "" }.thenByDescending { it.lastModified() })
            }
        }
        val list = files ?: return
        if (list.isEmpty()) {
            Text(if (fullAccess()) "Bu klasörde uygun dosya yok." else "Uygun dosya yok. .insv klipleri için \"Tüm dosyalara erişim\" izni gerekir.",
                color = Palette.Muted, modifier = Modifier.padding(top = 24.dp))
            return
        }
        LazyVerticalGrid(
            GridCells.Adaptive(170.dp), contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(list, key = { _, f -> f.path }) { i, f ->
                FileCard(f, f in chosen, Modifier.initialFocus(enabled = i == 0)) {
                    when {
                        f.isDirectory -> dir = f
                        kind == PickKind.FOLDER -> {}
                        multi -> chosen = if (f in chosen) chosen - f else chosen + f
                        else -> finishWith(listOf(f))
                    }
                }
            }
        }
    }

    @Composable
    private fun FileCard(f: File, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
        val ext = f.extension.lowercase()
        val visual = !f.isDirectory && ext in PickKind.MEDIA.exts && ext != "lrv"
        val item = remember(f.path) {
            val is360 = ext == "insv" || ext == "insp"
            val lrv = if (ext == "insv") File(f.parentFile, com.mhmmtbg.x5reframe.project.LrvFinder.lrvName(f.name)).takeIf { it.exists() } else null
            AlbumItem(Uri.fromFile(f), f.name, lrv?.let(Uri::fromFile), f.lastModified(), f.length(), is360, ext in setOf("insp", "jpg", "jpeg", "png", "webp", "heic"))
        }
        val thumb by produceState(if (visual) Album.cachedThumb(item) else null, f.path) {
            if (visual && value == null) value = withContext(Dispatchers.IO) { runCatching { Album.thumbnail(this@FileBrowserActivity, item) }.getOrNull() }
        }
        Column(
            modifier.fillMaxWidth().clip(Radius.card).background(Palette.Surface)
                .border(if (on) 2.dp else 0.dp, if (on) Palette.Accent else Palette.Surface, Radius.card).clickable(onClick = onClick),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Palette.SurfaceHigh), contentAlignment = Alignment.Center) {
                val t = thumb
                if (t != null) Image(t.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(when { f.isDirectory -> Glyphs.Folder; ext in PickKind.AUDIO.exts -> Glyphs.VolumeOn; ext == "insv" -> Glyphs.Sphere; visual -> Glyphs.Video; else -> Glyphs.Projects },
                    null, Modifier.size(32.dp), tint = if (f.isDirectory) Palette.AccentText else Palette.Muted)
                if (on) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).clip(CircleShape).background(Palette.Accent), contentAlignment = Alignment.Center) {
                    Icon(Glyphs.Check, "Seçili", Modifier.size(16.dp), tint = Palette.OnAccent)
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                Text(f.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (f.isDirectory) "Klasör" else Formatter.formatShortFileSize(this@FileBrowserActivity, f.length()) + " · " + com.mhmmtbg.x5reframe.ui.timeAgo(f.lastModified()),
                    color = Palette.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    companion object {
        const val EXTRA_KIND = "kind"
        const val EXTRA_MULTI = "multi"
        const val RESULT_URIS = "uris"
        /** Medya bulunmayan sistem klasörleri. */
        private val HIDDEN = setOf("Android", "Alarms", "Notifications", "Ringtones", "Podcasts", "Audiobooks", "LOST.DIR", "System Volume Information")
        private const val KEY_LAST = "browser_last"
    }
}
