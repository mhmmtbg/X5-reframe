package com.mhmmtbg.x5reframe.ui

import android.content.Context
import android.view.SurfaceView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mhmmtbg.x5reframe.stab.StabMode
import com.mhmmtbg.x5reframe.ui.EditorController.Companion.fmt
import com.mhmmtbg.x5reframe.ui.kit.AdaptiveSheet
import com.mhmmtbg.x5reframe.ui.kit.LocalDevice
import com.mhmmtbg.x5reframe.ui.kit.LocalFocusColor
import com.mhmmtbg.x5reframe.ui.kit.Radius
import com.mhmmtbg.x5reframe.ui.kit.Slider
import com.mhmmtbg.x5reframe.ui.kit.TextButton
import com.mhmmtbg.x5reframe.ui.kit.accel
import com.mhmmtbg.x5reframe.ui.kit.arrow
import com.mhmmtbg.x5reframe.ui.kit.initialFocus
import com.mhmmtbg.x5reframe.ui.kit.isOk
import com.mhmmtbg.x5reframe.ui.kit.lookBy
import com.mhmmtbg.x5reframe.ui.kit.zoomBy
import com.mhmmtbg.x5reframe.ui.kit.zoomDir
import com.mhmmtbg.x5reframe.ui.theme.Palette
import kotlinx.coroutines.delay

/** Oynatıcı sayfasındaki görünüm modları. */
enum class ViewMode(val label: String) { FREE("Serbest 360°"), FORWARD("İleri"), SELFIE("Selfie"), SMART("Akıllı kadraj") }

class ViewerActions(
    val editor: EditorActions,
    val openEditor: (tool: String?) -> Unit,
    val snapshot: () -> Unit,
    /** Kayıt modunu başlat / bitir. */
    val record: () -> Unit,
    val highlights: () -> Unit,
    val autoEdit: () -> Unit,
    /** İleri (false) ya da selfie (true) yönüne çevir; çekimi yapan kişi görüntüden bulunur. */
    val orient: (selfie: Boolean) -> Unit,
    val isFavorite: () -> Boolean,
    val toggleFavorite: () -> Unit,
    /** Kameradaki dosyayı sil (izin yoksa null). */
    val delete: (() -> Unit)?,
    /** Kameradan kablosuz önizleme: düzenleme/kaydetme yok, yalnızca bakış ve aktarma. */
    val previewOnly: Boolean = false,
    val download: (() -> Unit)? = null,
    /** Dışa aktarılan videoyu izleme: yalnızca oynatma, paylaşma ve düzenlemeye geçiş. */
    val playOnly: Boolean = false,
    val share: (() -> Unit)? = null,
    val edit: (() -> Unit)? = null,
)

/** Kaydırma yerine dokunma: sol kenar düğmesi. */
private class SideItem(val label: String, val icon: ImageVector, val active: Boolean = false, val onClick: () -> Unit)

/**
 * Oynatıcı sayfası: tam ekran görüntü, solda araçlar (adları 3 sn sonra gizlenir), altta görünüm modları,
 * ilerleme çubuğu ve eylemler. Çift dokunmak arayüzü gizler. Kumandada "Etrafa bak" arayüzü gizler ve yön
 * tuşlarıyla baktırır; Tamam ya da Geri arayüzü geri getirir.
 */
@Composable
fun ViewerScreen(
    c: EditorController,
    a: ViewerActions,
    surfaceFactory: (Context) -> SurfaceView,
    cleanToggles: Int,
    seq: SequenceUi,
) {
    val tv = LocalDevice.current == Device.TV
    val is360 = c.clip.is360
    var clean by remember { mutableStateOf(false) }
    LaunchedEffect(cleanToggles) { if (cleanToggles > 0) clean = !clean }
    var labelsVisible by remember { mutableStateOf(true) }
    var poke by remember { mutableIntStateOf(0) }
    LaunchedEffect(poke) { labelsVisible = true; delay(3000); labelsVisible = false }
    // Bitmiş video izlenirken denetimler kendiliğinden gizlenir
    LaunchedEffect(poke, c.playing, clean) { if (a.playOnly && c.playing && !clean) { delay(4000); clean = true } }
    var mode by remember { mutableStateOf(ViewMode.FREE) }
    var showExport by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val fav = a.isFavorite()
    BackHandler(enabled = clean) { clean = false }

    com.mhmmtbg.x5reframe.ui.theme.BlackSystemBars()
    CompositionLocalProvider(LocalFocusColor provides Color.White) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val wide = maxWidth >= 600.dp && maxWidth > maxHeight
        val edge = if (tv) 36.dp else 12.dp
        AndroidView(factory = surfaceFactory, modifier = Modifier.fillMaxSize())
        // Arayüz gizliyken kumanda / klavye: yön tuşları bakar (düz videoda sarar), kanal ya da +/− yakınlaştırır
        if (clean) Box(
            Modifier.fillMaxSize().onKeyEvent { e ->
                val down = e.type == KeyEventType.KeyDown
                val arrow = e.arrow(); val zoom = e.zoomDir()
                when {
                    e.isOk -> { if (!down) clean = false; true }
                    arrow != null && (a.playOnly || !is360) -> {
                        if (arrow.first == 0) { if (!down) clean = false }
                        else if (down) a.editor.seek((c.positionUs + (arrow.first * 5_000_000 * e.accel()).toLong()).coerceIn(0, c.clip.durationUs))
                        true
                    }
                    arrow != null || zoom != 0 -> {
                        if (!down) c.endViewGestureOnce() else if (arrow != null) lookBy(c, arrow.first, arrow.second, e.accel()) else zoomBy(c, zoom, e.accel())
                        true
                    }
                    else -> false
                }
            }.initialFocus().focusable(),
        )

        AnimatedVisibility(!clean, Modifier.fillMaxSize(), enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().onKeyEvent { poke++; false }) {
                // Üst çubuk
                Row(
                    Modifier.fillMaxWidth().background(Color(0x66000000)).statusBarsPadding().height(56.dp).padding(horizontal = if (tv) 28.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundIcon(Glyphs.Back, "Geri") { a.editor.back() }
                    Text(c.fileName, Modifier.weight(1f).padding(horizontal = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall, color = Color.White)
                    RoundIcon(if (c.previewMuted) Glyphs.VolumeOff else Glyphs.VolumeOn, "Ses") {
                        c.previewMuted = !c.previewMuted; a.editor.setMuted(c.previewMuted)
                    }
                }

                // Sol araçlar
                val items = if (a.previewOnly || a.playOnly) emptyList() else listOf(
                    SideItem("Kes", Glyphs.Cut) { a.openEditor("trim") },
                    SideItem("Anahtar kare", Glyphs.Keyframe, c.activeKeyframeNear(c.positionUs) != null) { c.addOrUpdateKeyframe() },
                    SideItem("Anlık görüntü", Glyphs.Camera) { a.snapshot() },
                    SideItem("Öne çıkanlar", Glyphs.Sparkle) { a.highlights() },
                    SideItem(if (fav) "Favoride" else "Favori", if (fav) Glyphs.Star else Glyphs.StarOutline, fav) { a.toggleFavorite() },
                ) + listOfNotNull(a.delete?.let { SideItem("Sil", Glyphs.Delete) { confirmDelete = true } })
                Column(
                    Modifier.align(Alignment.CenterStart).padding(start = edge, top = 60.dp, bottom = if (wide) 130.dp else 60.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items.forEach { item ->
                        Row(
                            Modifier.clip(Radius.control).background(Color(0x99000000)).clickable { poke++; item.onClick() }
                                .padding(horizontal = 11.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(item.icon, item.label, Modifier.size(22.dp), tint = if (item.active) Color(0xFF8DAEFF) else Color.White)
                            AnimatedVisibility(labelsVisible) {
                                Text(item.label, color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp, end = 4.dp))
                            }
                        }
                    }
                }

                // Alt bölüm: geniş ekranda modlar solda, eylemler sağda tek satır
                val modes: @Composable (Modifier) -> Unit = { mod ->
                    Row(mod.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp, if (wide) Alignment.Start else Alignment.CenterHorizontally)) {
                        if (is360 && !a.playOnly) ViewMode.values().forEach { m ->
                            Pill(m.label, m == mode) { mode = m; applyMode(c, a, m) }
                        }
                        if (tv) Pill(if (is360) "Etrafa bak" else "Tam ekran", false) { clean = true }
                    }
                }
                val buttons: @Composable (Modifier) -> Unit = { mod ->
                    Row(mod, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val each = if (wide) Modifier else Modifier.weight(1f)
                        when {
                            a.playOnly -> {
                                a.share?.let { ActionPill("Paylaş", Glyphs.Share, each, onClick = it) }
                                a.edit?.let { ActionPill("Düzenle", Glyphs.Tune, each, primary = true, onClick = it) }
                            }
                            a.previewOnly -> {
                                val d = LocalDevice.current
                                Text("Kameradan önizleme · ${d.to} indirilmedi", color = Color(0xCCFFFFFF), style = MaterialTheme.typography.labelMedium,
                                    modifier = if (wide) Modifier else Modifier.weight(1.2f))
                                a.download?.let { ActionPill("${d.toCap} aktar", Glyphs.Save, each, primary = true, onClick = it) }
                            }
                            else -> {
                                ActionPill("Oto Düzenle", Glyphs.Sparkle, each) { a.autoEdit() }
                                ActionPill("Düzenleyici", Glyphs.Tune, each) { a.openEditor(null) }
                                ActionPill("Kaydet", Glyphs.Save, each, primary = true) { showExport = true }
                            }
                        }
                    }
                }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0x99000000)).navigationBarsPadding()
                        .padding(horizontal = edge).padding(top = 6.dp, bottom = if (tv) 20.dp else 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (wide) {
                        Seek(c, a)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            modes(Modifier.weight(1f)); Spacer(Modifier.width(12.dp)); buttons(Modifier)
                        }
                    } else {
                        if (is360 && !a.playOnly) modes(Modifier.fillMaxWidth())
                        Seek(c, a)
                        buttons(Modifier.fillMaxWidth())
                    }
                }
            }
        }
        FeedbackPill(c, Modifier.align(Alignment.TopCenter).padding(top = 84.dp))
        c.autoTask?.let { (label, p) ->
            Column(
                Modifier.align(Alignment.Center).background(Color(0xE61C1E22), Radius.card).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(label, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.LinearProgressIndicator(progress = { p }, Modifier.width(180.dp), color = Palette.Accent, trackColor = Color(0x33FFFFFF))
                TextButton(a.editor.cancelAuto, Modifier.initialFocus()) { Text("İptal", color = Color.White) }
            }
        }
    }
    }

    if (showExport) AdaptiveSheet({ showExport = false }) { ExportSheet(c, a.editor, seq) }
    if (confirmDelete && a.delete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Çekim silinsin mi?") },
            text = { Text("\"${c.fileName}\" ve önizleme dosyası kamera klasöründen kalıcı olarak silinir.") },
            confirmButton = { TextButton({ confirmDelete = false; a.delete?.invoke() }) { Text("Sil", color = Palette.Error) } },
            dismissButton = { TextButton({ confirmDelete = false }, Modifier.initialFocus()) { Text("Vazgeç") } },
            containerColor = Palette.Surface, tonalElevation = 0.dp,
        )
    }
}

private fun applyMode(c: EditorController, a: ViewerActions, m: ViewMode) {
    // Insta360 gibi: her modda ufuk düz ve görüntü kameranın gidişini yumuşakça izler (FlowState).
    val hasImu = c.stabilizer != null
    if (hasImu && c.state.stabMode != StabMode.HORIZON) c.commit(c.state.copy(stabMode = StabMode.HORIZON))
    when (m) {
        ViewMode.FREE -> c.say("Serbest 360°")
        ViewMode.FORWARD -> a.orient(false)
        ViewMode.SELFIE -> a.orient(true)
        ViewMode.SMART -> a.editor.autoFrame()
    }
}

@Composable
private fun Seek(c: EditorController, va: ViewerActions) {
    val a = va.editor
    val canRecord = c.clip.is360 && !va.playOnly && !va.previewOnly
    val gyro = Device.hasGyro(androidx.compose.ui.platform.LocalContext.current)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val dur = c.clip.durationUs.coerceAtLeast(1)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).initialFocus().clip(CircleShape).clickable(onClick = a.playPause), contentAlignment = Alignment.Center) {
            Icon(if (c.playing) Glyphs.Pause else Glyphs.Play, if (c.playing) "Duraklat" else "Oynat", Modifier.size(28.dp), tint = Color.White)
        }
        Text(fmt(if (dragging) (dragValue * dur).toLong() else c.positionUs), color = Color.White, fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall)
        Slider(
            value = if (dragging) dragValue else (c.positionUs.toFloat() / dur).coerceIn(0f, 1f),
            onValueChange = { dragging = true; dragValue = it; a.seek((it * dur).toLong()) },
            onValueChangeFinished = { dragging = false },
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Palette.Accent, inactiveTrackColor = Color(0x55FFFFFF)),
        )
        Text(fmt(c.clip.durationUs), color = Color(0xCCFFFFFF), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        // Kayıt: oynarken yapılan bakış hareketi anahtar karelere dönüşür
        if (canRecord) Box(Modifier.padding(start = 8.dp).size(44.dp).clip(CircleShape).clickable(onClick = va.record), contentAlignment = Alignment.Center) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Box(Modifier.size(if (c.recording) 12.dp else 20.dp).clip(if (c.recording) RoundedCornerShape(2.dp) else CircleShape).background(Palette.Error))
            }
        }
    }
    if (!canRecord) return
    if (!c.recording) {
        if (gyro) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            listOf(false to "Parmak", true to "Jiroskop").forEach { (g, label) ->
                val on = c.recordGyro == g
                Text(label, color = if (on) Color.White else Color(0x99FFFFFF), style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clip(Radius.small).clickable { c.recordGyro = g }.padding(horizontal = 10.dp, vertical = 7.dp))
            }
        }
    } else {
        Text("Kayıt sürüyor: bakmak istediğin yöne çevir, bitirmek için kare düğmeye bas",
            color = Palette.Error, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp))
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(24.dp), tint = Color.White)
    }
}

@Composable
private fun Pill(label: String, on: Boolean, onClick: () -> Unit) {
    Box(Modifier.height(40.dp).clip(Radius.control).background(if (on) Color.White else Color(0x33FFFFFF)).clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center) {
        Text(label, color = if (on) Color.Black else Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ActionPill(label: String, icon: ImageVector, modifier: Modifier, primary: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier.height(46.dp).clip(Radius.control).background(if (primary) Palette.Accent else Color(0x33FFFFFF)).clickable(onClick = onClick).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = Color.White)
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
    }
}
