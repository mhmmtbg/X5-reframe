package com.mhmmtbg.x5reframe

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mhmmtbg.x5reframe.ai.AiProvider
import com.mhmmtbg.x5reframe.ai.AiSettings
import com.mhmmtbg.x5reframe.album.AlbumItem
import com.mhmmtbg.x5reframe.pick.Docs
import com.mhmmtbg.x5reframe.pick.PickFiles
import com.mhmmtbg.x5reframe.pick.PickKind
import com.mhmmtbg.x5reframe.pick.PickRequest
import com.mhmmtbg.x5reframe.project.Project
import com.mhmmtbg.x5reframe.project.ProjectStore
import com.mhmmtbg.x5reframe.ui.AlbumEmpty
import com.mhmmtbg.x5reframe.ui.AlbumGrid
import com.mhmmtbg.x5reframe.ui.AlbumSource
import com.mhmmtbg.x5reframe.ui.Device
import com.mhmmtbg.x5reframe.ui.Glyphs
import com.mhmmtbg.x5reframe.ui.SelectionBar
import com.mhmmtbg.x5reframe.ui.kit.AppScaffold
import com.mhmmtbg.x5reframe.ui.kit.Button
import com.mhmmtbg.x5reframe.ui.kit.DropdownMenuItem
import com.mhmmtbg.x5reframe.ui.kit.IconButton
import com.mhmmtbg.x5reframe.ui.kit.IconLabelButton
import com.mhmmtbg.x5reframe.ui.kit.LocalDevice
import com.mhmmtbg.x5reframe.ui.kit.NavItem
import com.mhmmtbg.x5reframe.ui.kit.OutlinedButton
import com.mhmmtbg.x5reframe.ui.kit.Radius
import com.mhmmtbg.x5reframe.ui.kit.SegmentedTabs
import com.mhmmtbg.x5reframe.ui.kit.SwitchMark
import com.mhmmtbg.x5reframe.ui.kit.TextButton
import com.mhmmtbg.x5reframe.ui.kit.initialFocus
import com.mhmmtbg.x5reframe.ui.theme.Palette
import com.mhmmtbg.x5reframe.ui.theme.ThemeMode
import com.mhmmtbg.x5reframe.ui.theme.X5Theme
import com.mhmmtbg.x5reframe.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Ana ekran: projeler ve medya. */
class MainActivity : AppCompatActivity() {

    private lateinit var store: ProjectStore
    private var projects by mutableStateOf<List<Project>>(emptyList())
    private var folder by mutableStateOf<Uri?>(null)
    private var media by mutableStateOf<List<AlbumItem>>(emptyList())
    private var exports by mutableStateOf<List<AlbumItem>>(emptyList())
    private var scanning by mutableStateOf(false)
    private var source by mutableStateOf(AlbumSource.CAMERA)
    private var selected by mutableStateOf<Set<String>>(emptySet())
    /** Çoklu seçim açık ("Seç" düğmesi ya da uzun basma). */
    private var selecting by mutableStateOf(false)

    /** Yeni proje (dosyalardan): .insv ile birlikte LRV de seçilirse önizleme hızlı olur; her video ve fotoğraf açılır. */
    private val picker = registerForActivityResult(PickFiles()) { uris -> importMedia(uris) }

    /** Yeni proje (galeriden): sistem fotoğraf seçicisi, video + fotoğraf, çoklu seçim. */
    private val galleryPicker = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(50)) { uris -> importMedia(uris) }

    /** Seçilen dosyalardan proje: ilk dosya açılır, kalanlar seçim sırasıyla arkasına eklenir. */
    private fun importMedia(uris: List<Uri>?) {
        if (uris.isNullOrEmpty()) return
        uris.forEach { runCatching { contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        val named = uris.map { it to nameOf(it) }
        val clips = named.filterNot { it.second.endsWith(".lrv", true) }
        val first = clips.firstOrNull() ?: return
        val lrv = com.mhmmtbg.x5reframe.project.LrvFinder.pair(listOf(first.first) + named.filter { it.second.endsWith(".lrv", true) }.map { it.first }) { u -> nameOf(u) }?.second
        startActivity(
            Intent(this, EditorActivity::class.java).setData(first.first).putExtra(EditorActivity.EXTRA_LRV, lrv?.toString())
                .putExtra(EditorActivity.EXTRA_MORE, clips.drop(1).map { it.first.toString() }.toTypedArray())
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    private fun nameOf(u: Uri): String = runCatching {
        contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull() ?: (u.lastPathSegment ?: "")

    private val folderPicker = registerForActivityResult(PickFiles()) { uris ->
        val uri = uris.firstOrNull()
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
                .onFailure { runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
            getSharedPreferences("prefs", MODE_PRIVATE).edit().putString("folder", uri.toString()).apply()
            folder = uri
            loadMedia()
        }
    }

    private fun openNew(uri: Uri, lrv: Uri? = null) {
        startActivity(
            Intent(this, EditorActivity::class.java).setData(uri).putExtra(EditorActivity.EXTRA_LRV, lrv?.toString())
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    private fun openProject(p: Project) {
        startActivity(Intent(this, EditorActivity::class.java).putExtra(EditorActivity.EXTRA_PROJECT, p.id))
    }

    private fun refresh() { projects = store.list() }

    private fun loadMedia() {
        val f = folder
        scanning = true
        Thread {
            val list = f?.let { runCatching { com.mhmmtbg.x5reframe.album.Album.scanCamera(this, it) }.getOrDefault(emptyList()) }.orEmpty()
            val ex = com.mhmmtbg.x5reframe.album.Album.scanExports(this)
            runOnUiThread { media = list; exports = ex; scanning = false }
        }.start()
    }

    private fun openItem(item: AlbumItem) {
        when {
            !item.is360 -> EditorActivity.play(this, item.uri)
            item.isPhoto -> startActivity(
                Intent(this, com.mhmmtbg.x5reframe.photo.PhotoActivity::class.java).setData(item.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
            else -> startActivity(
                Intent(this, EditorActivity::class.java).setData(item.uri).putExtra(EditorActivity.EXTRA_LRV, item.lrv?.toString())
                    .putExtra(EditorActivity.EXTRA_VIEWER, true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        }
    }

    /** Seçilen çekimleri çekim sırasıyla tek projede birleştir. */
    private fun editSelected() = openSelected(auto = false)

    private fun openSelected(auto: Boolean) {
        val chosen = media.filter { it.uri.toString() in selected && !it.isPhoto }.sortedBy { it.takenAt }
        selected = emptySet(); selecting = false
        val first = chosen.firstOrNull() ?: return
        startActivity(
            Intent(this, EditorActivity::class.java).setData(first.uri).putExtra(EditorActivity.EXTRA_LRV, first.lrv?.toString())
                .putExtra(EditorActivity.EXTRA_MORE, chosen.drop(1).map { it.uri.toString() }.toTypedArray())
                .putExtra(EditorActivity.EXTRA_AUTO, auto)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ProjectStore(this)
        folder = getSharedPreferences("prefs", MODE_PRIVATE).getString("folder", null)?.let(Uri::parse)
        setContent { X5Theme { Home() } }
    }

    override fun onResume() {
        super.onResume()
        refresh()
        loadMedia()
    }

    private fun openCamera() = startActivity(Intent(this, com.mhmmtbg.x5reframe.camera.CameraActivity::class.java))

    /** Yeni proje: telefon ve tablette galeri, TV'de uygulamanın dosya gezgini. */
    private fun newProject() {
        if (Device.isTv(this) || !ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(this)) pickFiles()
        else runCatching { galleryPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
            .onFailure { pickFiles() }
    }

    private fun pickFiles() = picker.launch(PickRequest(PickKind.MEDIA, multiple = true))
    private fun pickFolder() = folderPicker.launch(PickRequest(PickKind.FOLDER))

    private val prefs by lazy { getSharedPreferences("prefs", MODE_PRIVATE) }

    @Composable
    private fun Home() {
        var tab by remember { mutableStateOf(intent.getIntExtra(EXTRA_TAB, prefs.getInt(KEY_TAB, 0)).coerceIn(0, 2)) }
        val go = { i: Int -> tab = i; prefs.edit().putInt(KEY_TAB, i).apply() }
        // Geri: önce ana sayfaya, sonra çıkış
        BackHandler(enabled = tab != 0) { go(0) }
        AppScaffold(
            listOf(NavItem("Ana sayfa", Glyphs.Home), NavItem("360° Albüm", Glyphs.Sphere), NavItem("Ayarlar", Glyphs.Settings)), tab, go,
        ) {
            when (tab) {
                0 -> HomeTab(onAlbum = { go(1) })
                1 -> Column(Modifier.fillMaxSize()) {
                    Header("360° Albüm") {
                        if (source == AlbumSource.CAMERA && media.any { !it.isPhoto } && !selecting)
                            TextButton({ selecting = true }) { Text("Seç") }
                        IconButton(::openCamera) { Icon(Glyphs.Wifi, "Kameraya bağlan", Modifier.size(24.dp), tint = Palette.Text) }
                        IconButton(::pickFolder) { Icon(Glyphs.Folder, "Klasör", Modifier.size(24.dp), tint = Palette.Text) }
                    }
                    ExportBanner(Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                    MediaTab()
                }
                else -> SettingsTab(onExports = { source = AlbumSource.EXPORTS; go(1) })
            }
        }
    }

    @Composable
    private fun Header(title: String, actions: @Composable () -> Unit = {}) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp).height(52.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            actions()
        }
    }

    // ---------- Ana sayfa ----------

    /**
     * Ana sayfa: kaldığın proje büyük kapakla en üstte, yanında (dar ekranda altında) yeni proje ve kaynaklar,
     * ardından proje ızgarası.
     */
    @Composable
    private fun HomeTab(onAlbum: () -> Unit) {
        var tipHidden by remember { mutableStateOf(prefs.getInt("tip_hidden_day", -1) == dayIndex()) }
        val last = projects.firstOrNull { it.id == prefs.getString("last_project", null) } ?: projects.firstOrNull()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 520.dp
            LazyVerticalGrid(
                GridCells.Adaptive(if (maxWidth >= 640.dp) 210.dp else 150.dp), Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
                item(span = full) {
                    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("X5 Reframe", style = MaterialTheme.typography.headlineSmall)
                    }
                }
                item(span = full) {
                    if (wide && last != null) Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        ContinueCard(last, Modifier.weight(1.15f))
                        Column(Modifier.weight(1f)) { StartActions(onAlbum, stacked = true) }
                    } else Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        last?.let { ContinueCard(it, Modifier.fillMaxWidth()) }
                        StartActions(onAlbum, stacked = false)
                    }
                }
                item(span = full) { ExportBanner(Modifier) }
                item(span = full) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Projeler", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        if (projects.isNotEmpty()) Text("${projects.size}", color = Palette.Muted, style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (projects.isEmpty()) item(span = full) {
                    Text("Henüz proje yok. Yeni proje ile video ve fotoğraf seç; 360° .insv klipleri için Dosyalar'ı kullan. " +
                        ".insv ile aynı adlı LRV dosyasını da seçersen önizleme çok daha akıcı olur.",
                        color = Palette.Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.widthIn(max = 560.dp))
                }
                items(projects, key = { it.id }) { p -> ProjectCard(p) }
                if (!tipHidden) item(span = full) {
                    TipCard(TIPS[dayIndex() % TIPS.size]) { prefs.edit().putInt("tip_hidden_day", dayIndex()).apply(); tipHidden = true }
                }
            }
        }
    }

    /** Son proje: büyük kapak, tek dokunuşla devam. */
    @Composable
    private fun ContinueCard(p: Project, modifier: Modifier) {
        Column(modifier.initialFocus().clip(Radius.card).background(Palette.Surface).clickable { openProject(p) }) {
            Cover(p, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Kaldığın yerden devam et", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${p.name} · ${summary(p)}", color = Palette.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.padding(start = 10.dp).size(36.dp).clip(CircleShape).background(Palette.Text), contentAlignment = Alignment.Center) {
                    Icon(Glyphs.Play, null, Modifier.size(22.dp), tint = Palette.Background)
                }
            }
        }
    }

    /** Yeni proje ve diğer kaynaklar. */
    @Composable
    private fun StartActions(onAlbum: () -> Unit, stacked: Boolean) {
        val tv = LocalDevice.current == Device.TV
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IconLabelButton(Glyphs.Add, "Yeni proje", Modifier.fillMaxWidth().heightIn(min = 54.dp).initialFocus(enabled = projects.isEmpty()), primary = true) { newProject() }
            val actions = listOfNotNull<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>>(
                if (tv) null else Triple(Glyphs.Folder, "Dosyalar", ::pickFiles),
                Triple(Glyphs.Wifi, "Kamera", ::openCamera),
                Triple(Glyphs.Sphere, "360° albüm", onAlbum),
            )
            if (stacked) actions.forEach { (icon, label, act) -> IconLabelButton(icon, label, Modifier.fillMaxWidth(), onClick = act) }
            else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                actions.forEach { (icon, label, act) ->
                    Column(
                        Modifier.weight(1f).clip(Radius.control).background(Palette.SurfaceHigh).clickable(onClick = act).padding(horizontal = 4.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(icon, null, Modifier.size(22.dp), tint = Palette.Text)
                        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }

    private fun summary(p: Project): String {
        val n360 = p.segments.count { it.clipName.endsWith(".insv", true) }
        val kind = when (n360) { p.segments.size -> "360°"; 0 -> "Video"; else -> "360° + video" }
        return "$kind · ${com.mhmmtbg.x5reframe.ui.timeAgo(p.updatedAt)}"
    }

    @Composable
    private fun Cover(p: Project, modifier: Modifier) {
        val thumb by produceState<Bitmap?>(null, p.id, p.updatedAt) {
            value = withContext(Dispatchers.IO) { store.thumbnail(p.id).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) } }
        }
        Box(modifier.background(Palette.SurfaceHigh), contentAlignment = Alignment.Center) {
            val t = thumb
            if (t != null) Image(t.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(Glyphs.Video, null, Modifier.size(30.dp), tint = Palette.Muted)
            Text(DateUtils.formatElapsedTime(p.totalDurationUs / 1_000_000), color = Color.White, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).background(Color(0xB3000000), Radius.small).padding(horizontal = 6.dp, vertical = 2.dp))
        }
    }

    @Composable
    private fun TipCard(tip: String, onClose: () -> Unit) {
        Row(Modifier.fillMaxWidth().clip(Radius.control).background(Palette.Surface).padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Glyphs.Lightbulb, null, Modifier.size(20.dp), tint = Palette.Muted)
            Text(tip, style = MaterialTheme.typography.bodySmall, color = Palette.Muted, modifier = Modifier.weight(1f).padding(start = 12.dp))
            IconButton(onClose) { Icon(Glyphs.Close, "İpucunu gizle", Modifier.size(18.dp), tint = Palette.Muted) }
        }
    }

    @Composable
    private fun ProjectCard(p: Project) {
        var menu by remember { mutableStateOf(false) }
        var renaming by remember { mutableStateOf(false) }
        var deleting by remember { mutableStateOf(false) }
        Column {
            Cover(p, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(Radius.card).clickable { openProject(p) })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 2.dp, top = 6.dp)) {
                    Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(summary(p), color = Palette.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box {
                    IconButton({ menu = true }, Modifier.size(40.dp)) { Icon(Glyphs.More, "Proje menüsü", Modifier.size(20.dp), tint = Palette.Muted) }
                    DropdownMenu(menu, { menu = false }, Modifier.background(Palette.SurfaceHigh)) {
                        DropdownMenuItem({ Text("Yeniden adlandır") }) { menu = false; renaming = true }
                        DropdownMenuItem({ Text("Çoğalt") }) { menu = false; store.duplicate(p.id); refresh() }
                        DropdownMenuItem({ Text("Sil", color = Palette.Error) }) { menu = false; deleting = true }
                    }
                }
            }
        }
        if (renaming) {
            var name by remember { mutableStateOf(p.name) }
            AlertDialog(
                onDismissRequest = { renaming = false },
                title = { Text("Yeniden adlandır") },
                text = { OutlinedTextField(name, { name = it }, singleLine = true) },
                confirmButton = { TextButton({ store.rename(p.id, name.trim().ifEmpty { p.name }); renaming = false; refresh() }) { Text("Kaydet") } },
                dismissButton = { TextButton({ renaming = false }) { Text("Vazgeç") } },
                containerColor = Palette.Surface, tonalElevation = 0.dp,
            )
        }
        if (deleting) {
            AlertDialog(
                onDismissRequest = { deleting = false },
                title = { Text("Proje silinsin mi?") },
                text = { Text("\"${p.name}\" projesi silinir. Orijinal klipler ve dışa aktardığın videolar silinmez.") },
                confirmButton = { TextButton({ store.delete(p.id); deleting = false; refresh() }) { Text("Sil", color = Palette.Error) } },
                dismissButton = { TextButton({ deleting = false }, Modifier.initialFocus()) { Text("Vazgeç") } },
                containerColor = Palette.Surface, tonalElevation = 0.dp,
            )
        }
    }

    /** Arka planda süren ya da yeni biten dışa aktarım: tek satır. */
    @Composable
    private fun ExportBanner(modifier: Modifier) {
        val st by com.mhmmtbg.x5reframe.export.ExportManager.state.collectAsState()
        when (val s = st) {
            is com.mhmmtbg.x5reframe.export.ExportManager.Status.Running -> Column(
                modifier.fillMaxWidth().clip(Radius.control).background(Palette.Surface).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Dışa aktarılıyor %${(s.fraction * 100).toInt()} · ${s.request.title}" + (if (s.queued > 0) " · sırada ${s.queued}" else ""),
                        Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    TextButton({ com.mhmmtbg.x5reframe.export.ExportManager.cancelCurrent() }) { Text("İptal", color = Palette.Error) }
                }
                LinearProgressIndicator(progress = { s.fraction }, modifier = Modifier.fillMaxWidth().padding(end = 10.dp).height(4.dp),
                    color = Palette.Accent, trackColor = Palette.SurfaceHigh)
            }
            is com.mhmmtbg.x5reframe.export.ExportManager.Status.Done -> Row(
                modifier.fillMaxWidth().clip(Radius.control).background(Palette.Surface).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Glyphs.Check, null, Modifier.size(20.dp), tint = Palette.Success)
                Text("Hazır: ${s.request.title}", Modifier.weight(1f).padding(start = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                TextButton({ EditorActivity.play(this@MainActivity, s.uri) }) { Text("İzle") }
            }
            else -> {}
        }
    }

    // ---------- Albüm ----------

    @Composable
    private fun MediaTab() {
        BackHandler(enabled = selecting) { selecting = false; selected = emptySet() }
        Box(Modifier.fillMaxSize()) {
            val camera = source == AlbumSource.CAMERA
            val list = if (camera) media else exports
            val switch: @Composable () -> Unit = {
                SegmentedTabs(AlbumSource.values().toList(), source, { it.label }, Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp)) {
                    source = it; selected = emptySet(); selecting = false
                }
            }
            if (list.isEmpty()) Column {
                switch()
                when {
                    camera && folder == null -> AlbumEmpty("Kamera klasörünü seç",
                        "SD kart okuyucudaki ya da USB bellekteki DCIM / Camera01 klasörünü bir kez seç; çekimlerin tarihe göre burada listelenir.", "Klasör seç", ::pickFolder)
                    scanning -> AlbumEmpty("Taranıyor…", "", null) {}
                    camera -> AlbumEmpty("Çekim bulunamadı", "Bu klasörde .insv dosyası yok. DCIM/Camera01 klasörünü seçtiğinden emin ol.", "Başka klasör", ::pickFolder)
                    else -> AlbumEmpty("Henüz dışa aktarım yok", "Düzenleyip kaydettiğin videolar burada görünür.", null) {}
                }
            } else AlbumGrid(
                items = list, selected = selected, selecting = selecting, onOpen = ::openItem,
                onToggle = { item ->
                    if (item.is360 && !item.isPhoto) {
                        val k = item.uri.toString()
                        selected = if (k in selected) selected - k else selected + k
                        selecting = true
                    }
                },
                header = switch,
            )
            if (selecting) Box(Modifier.align(Alignment.BottomCenter)) {
                SelectionBar(selected.size, { selecting = false; selected = emptySet() }, ::editSelected) { openSelected(auto = true) }
            }
        }
    }

    // ---------- Ayarlar ----------

    /** Ayarlar: konu kartları. Geniş ekranda iki sütun, telefonda tek sütun. */
    @Composable
    private fun SettingsTab(onExports: () -> Unit) {
        var about by remember { mutableStateOf(false) }
        val left: @Composable ColumnScope.() -> Unit = { AppearanceCard(); MediaCard(); AppCard(onExports) { about = true } }
        val right: @Composable ColumnScope.() -> Unit = { AiCard(); StorageCard() }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val two = maxWidth >= 760.dp
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
                Header("Ayarlar")
                if (two) Row(Modifier.widthIn(max = 1160.dp).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.weight(1f), content = left); Column(Modifier.weight(1f), content = right)
                } else Column(Modifier.padding(horizontal = 16.dp)) { left(); right() }
            }
        }
        if (about) AboutDialog { about = false }
    }

    @Composable
    private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
        Text(title, color = Palette.Muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp))
        Column(Modifier.fillMaxWidth().clip(Radius.card).background(Palette.Surface).padding(vertical = 4.dp), content = content)
    }

    @Composable
    private fun AppearanceCard() = SettingsCard("Görünüm") {
        var theme by remember { mutableStateOf(ThemeMode.load(this@MainActivity)) }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("Tema", style = MaterialTheme.typography.bodyLarge)
            SegmentedTabs(ThemeMode.values().toList(), theme, { it.label }, Modifier.fillMaxWidth().padding(vertical = 10.dp), fill = true) {
                if (it != theme) { theme = it; ThemeMode.set(this@MainActivity, it) }
            }
            Text("Koyu tema saf siyahtır (AMOLED ekranda pil dostu). Otomatik, ${LocalDevice.current.possessive} ayarını izler.",
                color = Palette.Muted, style = MaterialTheme.typography.bodySmall)
        }
    }

    @Composable
    private fun MediaCard() = SettingsCard("Medya ve önizleme") {
        var dyn by remember { mutableStateOf(prefs.getBoolean(KEY_DYNAMIC_STITCH, true)) }
        var lrv by remember { mutableStateOf(prefs.getBoolean(KEY_PREFER_LRV, true)) }
        var px by remember { mutableStateOf(prefs.getBoolean("proxies", true)) }
        SettingRow("Kamera klasörü", folder?.let { Docs.tree(this@MainActivity, it)?.name } ?: "Seçilmedi", onClick = ::pickFolder)
        SwitchRow("Hızlı önizleme (LRV)", "Varsa düşük çözünürlüklü kopyayla oynatır; dışa aktarım her zaman tam kalite.", lrv) {
            lrv = it; prefs.edit().putBoolean(KEY_PREFER_LRV, it).apply()
        }
        SwitchRow("Önizleme kopyaları", "4K, HDR ve yüksek kare hızlı videolar için hafif kopya hazırlar; dışa aktarım asıl dosyadan yapılır.", px) {
            px = it; prefs.edit().putBoolean("proxies", it).apply()
        }
        SwitchRow("Dinamik dikiş", "360° dikiş çizgisini yakındaki nesnelere göre hizalar ve iki lensin rengini eşitler.", dyn) {
            dyn = it; prefs.edit().putBoolean(KEY_DYNAMIC_STITCH, it).apply()
        }
    }

    @Composable
    private fun StorageCard() = SettingsCard("Depolama") {
        val freed = { n: Long -> toast("${"%.1f".format(n / 1048576.0)} MB boşaltıldı") }
        var psize by remember { mutableStateOf(-1L) }
        LaunchedEffect(Unit) { psize = withContext(Dispatchers.IO) { dirSize(java.io.File(filesDir, "proxy")) } }
        SettingRow("Önizleme kopyalarını sil", if (psize < 0) "Hesaplanıyor…" else "${"%.1f".format(psize / 1048576.0)} MB · gerekince yeniden hazırlanır") {
            Thread { val n = com.mhmmtbg.x5reframe.media.Proxies.clear(this@MainActivity); runOnUiThread { psize = 0; freed(n) } }.start()
        }
        var size by remember { mutableStateOf(-1L) }
        LaunchedEffect(Unit) { size = withContext(Dispatchers.IO) { cleanableBytes() } }
        SettingRow("Önbelleği temizle", if (size < 0) "Hesaplanıyor…" else "Geçici dosyalar ve kullanılmayan kayıtlar: ${"%.1f".format(size / 1048576.0)} MB") {
            Thread { val n = cleanCache(); runOnUiThread { size = 0; freed(n) } }.start()
        }
    }

    private fun toast(t: String) = android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_SHORT).show()

    /** Sürüm, uygulama içi güncelleme, hakkında. */
    @Composable
    private fun AppCard(onExports: () -> Unit, onAbout: () -> Unit) = SettingsCard("Uygulama") {
        val version = remember { runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?" }
        SettingRow("Dışa aktarılanlar", "Filmler / X5Reframe", onExports)
        SettingRow("Güncellemeleri denetle", updateNote ?: "Sürüm $version", ::checkUpdate)
        updateProgress?.let { p ->
            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).height(4.dp),
                color = Palette.Accent, trackColor = Palette.SurfaceHigh)
        }
        SettingRow("Hakkında", "Lisanslar ve teşekkürler", onAbout)
    }

    private var updateNote by mutableStateOf<String?>(null)
    private var updateProgress by mutableStateOf<Float?>(null)
    private var updateBusy = false

    /** Yeni sürüm varsa indirir ve yükleyiciyi açar. */
    private fun checkUpdate() {
        if (updateBusy) return
        updateBusy = true
        updateNote = "Denetleniyor…"
        Thread {
            val r = runCatching {
                val info = Updater.latest()
                if (info.code <= Updater.installedCode(this)) return@runCatching "Uygulama güncel (${info.name})"
                runOnUiThread { updateNote = "Sürüm ${info.name} indiriliyor…"; updateProgress = 0f }
                var shown = 0f
                val apk = Updater.download(this) { p -> if (p - shown > 0.01f) { shown = p; runOnUiThread { updateProgress = p } } }
                runOnUiThread { runCatching { Updater.install(this, apk) }.onFailure { updateNote = "Yükleyici açılamadı: ${it.message}" } }
                "Sürüm ${info.name} indirildi; açılan pencereden kur"
            }
            runOnUiThread { updateBusy = false; updateProgress = null; updateNote = r.getOrElse { "Denetlenemedi: ${it.message ?: "bağlantı yok"}" } }
        }.start()
    }

    /** Sağlayıcı seçimi, API anahtarı (şifreli saklanır), model ve bağlantı testi. */
    @Composable
    private fun AiCard() = SettingsCard("Yapay zekâ ile düzenleme") {
        val ctx = this@MainActivity
        val device = LocalDevice.current
        var provider by remember { mutableStateOf(AiSettings.provider(ctx)) }
        var keyInput by remember(provider) { mutableStateOf("") }
        var hasKey by remember(provider) { mutableStateOf(AiSettings.hasKey(ctx, provider)) }
        var model by remember(provider) { mutableStateOf(AiSettings.model(ctx, provider)) }
        var review by remember { mutableStateOf(AiSettings.review(ctx)) }
        var status by remember(provider) { mutableStateOf<Pair<String, Boolean>?>(null) }
        var testing by remember { mutableStateOf(false) }
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Palette.Accent, unfocusedBorderColor = Palette.Outline,
            focusedTextColor = Palette.Text, unfocusedTextColor = Palette.Text, cursorColor = Palette.Accent,
            focusedLabelColor = Palette.AccentText, unfocusedLabelColor = Palette.Muted,
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Düzenleyicideki \"Yapay zekâ\" aracı isteğini seçtiğin modele gönderir. Anahtar yalnızca bu ${if (device == Device.TV) "TV'de" else device.at}, şifreli saklanır.",
                color = Palette.Muted, style = MaterialTheme.typography.bodySmall)
            SegmentedTabs(AiProvider.values().toList(), provider, { it.label }, Modifier.fillMaxWidth(), fill = true) { provider = it; AiSettings.setProvider(ctx, it) }
            OutlinedTextField(
                keyInput, { keyInput = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                label = { Text(if (hasKey) "API anahtarı kayıtlı · değiştirmek için yaz" else "${provider.label} API anahtarı") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), colors = fieldColors,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button({ AiSettings.setKey(ctx, provider, keyInput); keyInput = ""; hasKey = true; status = "Anahtar kaydedildi" to true }, enabled = keyInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent,
                        disabledContainerColor = Palette.SurfaceHigh, disabledContentColor = Palette.Disabled)) { Text("Kaydet") }
                OutlinedButton({
                    testing = true; status = null
                    val p = provider; val m = model
                    Thread {
                        val r = runCatching { com.mhmmtbg.x5reframe.ai.AiClient.test(p, AiSettings.key(ctx, p) ?: error("anahtar okunamadı"), m) }
                        runOnUiThread { testing = false; status = r.fold({ "Çalışıyor: $it" to true }, { "Hata: ${it.message}" to false }) }
                    }.start()
                }, enabled = hasKey && !testing, colors = ButtonDefaults.outlinedButtonColors(contentColor = Palette.Text, disabledContentColor = Palette.Disabled)) {
                    Text(if (testing) "Deneniyor…" else "Test et")
                }
                Spacer(Modifier.weight(1f))
                if (hasKey) TextButton({ AiSettings.setKey(ctx, provider, null); hasKey = false; status = "Anahtar silindi" to true }) { Text("Sil", color = Palette.Error) }
                else if (device != Device.TV) TextButton({ runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(provider.keyUrl))) } }) { Text("Anahtar al") }
            }
            if (device == Device.TV && !hasKey) Text("Anahtarı telefondan al: ${provider.keyUrl}", color = Palette.Muted, style = MaterialTheme.typography.bodySmall)
            status?.let { (t, ok) -> Text(t, color = if (ok) Palette.Muted else Palette.Error, style = MaterialTheme.typography.bodySmall) }
            OutlinedTextField(model, { model = it; AiSettings.setModel(ctx, provider, it) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                label = { Text("Model") }, colors = fieldColors)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                provider.models.forEach { m ->
                    val on = m == model
                    Text(m, color = if (on) Palette.Background else Palette.Text, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.clip(Radius.small).background(if (on) Palette.Text else Palette.SurfaceHigh)
                            .clickable { model = m; AiSettings.setModel(ctx, provider, m) }.padding(horizontal = 12.dp, vertical = 9.dp))
                }
            }
        }
        SwitchRow("Sonucu görerek düzelt", "Model, uyguladığı kurgudan kareleri görüp bir kez düzeltir. Daha iyi sonuç; iki kat istek.", review) {
            review = it; AiSettings.setReview(ctx, it)
        }
    }

    @Composable
    private fun SettingRow(title: String, sub: String, onClick: () -> Unit) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(sub, color = Palette.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Glyphs.Chevron, null, Modifier.size(20.dp), tint = Palette.Muted)
        }
    }

    @Composable
    private fun SwitchRow(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth().toggleable(value, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 14.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(sub, color = Palette.Muted, style = MaterialTheme.typography.bodySmall)
            }
            SwitchMark(value)
        }
    }

    @Composable
    private fun AboutDialog(onClose: () -> Unit) {
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text("X5 Reframe $version") },
            text = {
                Text(
                    "Telefon, tablet ve Android TV için internetsiz video düzenleyici: Insta360 X5 360° klipleri ve her türlü video ile fotoğrafı kadrajlar, düzenler ve hızlıca dışa aktarır.\n\n" +
                        "Insta360 dosya yapısı ve lens modeli için telemetry-parser (AdrianEddy, MIT/Apache-2.0) belgelerinden yararlanıldı. " +
                        "Yüz ve nesne algılama: Google ML Kit (cihaz içi). Simgeler: Material Icons (Apache-2.0).",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = { TextButton(onClose, Modifier.initialFocus()) { Text("Tamam") } },
            containerColor = Palette.Surface, tonalElevation = 0.dp,
        )
    }

    /** Hiçbir projenin kullanmadığı dondurulmuş kare / seslendirme dosyaları ve önbellek. */
    private fun orphanFiles(): List<java.io.File> {
        val refs = store.list().joinToString("\n") { ProjectStore.toJson(it).toString() }
        return listOf("freeze", "voice").flatMap { d -> java.io.File(filesDir, d).listFiles().orEmpty().toList() }
            .filter { f -> !refs.contains(f.name) }
    }

    private fun dirSize(f: java.io.File): Long = if (f.isDirectory) f.listFiles().orEmpty().sumOf { dirSize(it) } else f.length()

    private fun cleanableBytes(): Long = dirSize(cacheDir) + orphanFiles().sumOf { it.length() }

    private fun cleanCache(): Long {
        val before = cleanableBytes()
        cacheDir.listFiles().orEmpty().forEach { it.deleteRecursively() }
        orphanFiles().forEach { it.delete() }
        return before - cleanableBytes()
    }

    private fun dayIndex() = (System.currentTimeMillis() / 86_400_000L).toInt()

    private val TIPS = listOf(
        "Düz videoda önizlemeyi sürükleyip yakınlaştır, sonra anahtar kare ekle: yavaş kaydırma ve yakınlaşma etkisi.",
        "Dikey bir videoyu yatay projede kullanırken Görünüm › Yerleşim › Bulanık arka plan siyah boşlukları doldurur.",
        "360° klibin yanında aynı adlı LRV dosyasını da seç: önizleme çok daha akıcı olur.",
        "Dışa aktarım arka planda sürer; uygulamadan çıkabilirsin, bitince bildirim gelir.",
        "Kablosuz bağlantıda yalnızca seçtiğin çekimler iner; diğerlerini indirmeden önizleyebilirsin.",
        "Fotoğraf klibinin süresini Kes aracındaki tutamaklarla 30 saniyeye kadar uzatabilirsin.",
    )

    companion object {
        const val EXTRA_TAB = "tab"
        /** Seçili sekme (0 ana sayfa, 1 albüm, 2 ayarlar). */
        const val KEY_TAB = "tab31"
        const val KEY_DYNAMIC_STITCH = "dynamic_stitch"
        const val KEY_PREFER_LRV = "prefer_lrv"
    }
}
