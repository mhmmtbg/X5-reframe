package com.mhmmtbg.x5reframe.ui.kit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.mhmmtbg.x5reframe.ui.EditorController
import com.mhmmtbg.x5reframe.ui.theme.Palette

val KeyEvent.isOk get() = key == Key.DirectionCenter || key == Key.Enter || key == Key.NumPadEnter

/** Yön tuşunun (x, y) karşılığı; yön tuşu değilse null. */
fun KeyEvent.arrow(): Pair<Int, Int>? = when (key) {
    Key.DirectionLeft -> -1 to 0; Key.DirectionRight -> 1 to 0; Key.DirectionUp -> 0 to 1; Key.DirectionDown -> 0 to -1
    else -> null
}

/** Basılı tutunca hızlanan çarpan. */
fun KeyEvent.accel(): Double = (1.0 + nativeKeyEvent.repeatCount / 6.0).coerceAtMost(5.0)

/** Kumandanın kanal tuşları, sayfa tuşları ve + / −: yakınlaştırma (+1 yaklaş, −1 uzaklaş). */
fun KeyEvent.zoomDir(): Int = when (key) {
    Key.ChannelUp, Key.PageUp, Key.Plus, Key.Equals, Key.NumPadAdd, Key.ZoomIn -> 1
    Key.ChannelDown, Key.PageDown, Key.Minus, Key.NumPadSubtract, Key.ZoomOut -> -1
    else -> 0
}

/** Bakış yönünü tuşla çevir: adım görüş açısıyla orantılı. */
fun lookBy(c: EditorController, x: Int, y: Int, k: Double) {
    c.beginViewGestureOnce()
    c.updateView { val s = it.fov * 0.015 * k; it.copy(yaw = it.yaw + x * s, pitch = it.pitch + y * s) }
}

fun zoomBy(c: EditorController, dir: Int, k: Double) {
    c.beginViewGestureOnce()
    c.updateView { it.copy(fov = it.fov * Math.pow(0.98, dir * k)) }
}

/**
 * Önizlemenin kumanda / klavye ile kullanımı. Odaktayken Tamam: yön tuşları kadrajı (ya da seçili katmanı) taşır;
 * bir daha Tamam: yakınlaştırır ve döndürür; bir daha Tamam ya da Geri: çıkar.
 */
@Composable
fun PreviewPad(c: EditorController, pause: () -> Unit, modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    var grab by remember { mutableIntStateOf(0) }
    LaunchedEffect(focused) { if (!focused) grab = 0 }
    BackHandler(enabled = grab > 0) { grab = 0 }
    val layer = c.layerTool && c.currentLayer != null
    Box(
        modifier.onKeyEvent { e ->
            val down = e.type == KeyEventType.KeyDown
            val zoom = e.zoomDir()
            val arrow = e.arrow()
            when {
                e.isOk -> { if (down && e.nativeKeyEvent.repeatCount == 0) { grab = (grab + 1) % 3; if (grab == 1 && c.playing) pause() }; true }
                zoom != 0 || (grab > 0 && arrow != null) -> {
                    if (!down) { if (layer) c.endLayerGesture() else c.endViewGestureOnce() }
                    else {
                        val k = e.accel()
                        val (x, y) = arrow ?: (0 to zoom)
                        val scaling = zoom != 0 || grab == 2
                        when {
                            layer && !scaling -> c.updateLayerLive { it.copy(x = (it.x + x * 0.008f * k.toFloat()).coerceIn(0f, 1f), y = (it.y - y * 0.008f * k.toFloat()).coerceIn(0f, 1f)) }
                            layer -> c.updateLayerLive {
                                it.copy(scale = (it.scale * Math.pow(1.03, y * k).toFloat()).coerceIn(0.03f, 1.5f), rotation = ((it.rotation + x * 1.5f * k.toFloat() + 540f) % 360f) - 180f)
                            }
                            !scaling -> lookBy(c, x, y, k)
                            y != 0 -> zoomBy(c, y, k)
                            else -> { c.beginViewGestureOnce(); c.updateView { it.copy(roll = it.roll + x * 0.7 * k) } }
                        }
                    }
                    true
                }
                else -> false
            }
        }.focusable(interactionSource = src),
        contentAlignment = Alignment.Center,
    ) {
        content()
        if (focused) {
            Box(Modifier.matchParentSize().border(if (grab > 0) 4.dp else 3.dp, if (grab > 0) Palette.Accent else Color.White))
            val what = if (layer) "katmanı" else "kadrajı"
            Text(
                when (grab) {
                    0 -> "Tamam: $what ayarla"
                    1 -> "Yön tuşları: taşı · Tamam: yakınlaştır ve döndür · Geri: bitir"
                    else -> "Yukarı / aşağı: yakınlaştır · Sol / sağ: döndür · Tamam: bitir"
                },
                color = Color.White, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp).background(Color(0xE61C1E22), Radius.control).padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/** Zaman çizelgesinin kumanda / klavye ile kullanımı: sol / sağ sarar (basılı tutunca hızlanır), Tamam oynatır. */
@Composable
fun TimelinePad(positionUs: () -> Long, durationUs: Long, seek: (Long) -> Unit, playPause: () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    Box(
        modifier.onKeyEvent { e ->
            val down = e.type == KeyEventType.KeyDown
            val rep = e.nativeKeyEvent.repeatCount
            val dir = e.arrow()?.first ?: 0
            when {
                dir != 0 -> {
                    if (down) {
                        val step = when { rep < 6 -> 100_000L; rep < 25 -> 400_000L; else -> 1_500_000L }
                        seek((positionUs() + dir * step).coerceIn(0, durationUs))
                    }
                    true
                }
                e.isOk -> { if (down && rep == 0) playPause(); true }
                else -> false
            }
        }.focusable(interactionSource = src),
    ) {
        content()
        if (focused) Box(Modifier.matchParentSize().padding(horizontal = 2.dp).border(3.dp, Palette.Text, Radius.small))
    }
}
