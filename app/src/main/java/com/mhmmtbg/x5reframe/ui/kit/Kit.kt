package com.mhmmtbg.x5reframe.ui.kit

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationInstance
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mhmmtbg.x5reframe.ui.Device
import com.mhmmtbg.x5reframe.ui.theme.Palette
import kotlinx.coroutines.delay

/** Cihaz türü (telefon / tablet / TV); [com.mhmmtbg.x5reframe.ui.theme.X5Theme] sağlar. */
val LocalDevice = staticCompositionLocalOf { Device.PHONE }

/** Odak halkasının rengi: temaya göre; video üstündeki sayfalarda beyaz. */
val LocalFocusColor = compositionLocalOf { Color.Unspecified }

/** Köşe yarıçapları: her yerde aynı üç değer. */
object Radius {
    val card = RoundedCornerShape(16.dp)
    val control = RoundedCornerShape(12.dp)
    val small = RoundedCornerShape(8.dp)
}

/**
 * Tüm dokunulabilir öğelerin ortak geri bildirimi. Basılınca hafif ton değişimi; kumanda ya da klavye odağında
 * 3 dp düz halka. Gölge, parlama ya da dalga efekti yoktur.
 */
class FlatIndication(private val color: Color) : Indication {
    private class Instance(val pressed: State<Boolean>, val focused: State<Boolean>, val color: Color) : IndicationInstance {
        override fun ContentDrawScope.drawIndication() {
            drawContent()
            if (pressed.value) drawRect(color.copy(alpha = 0.12f))
            if (focused.value) {
                drawRect(color.copy(alpha = 0.10f))
                val sw = 3.dp.toPx()
                // Kare ve küçük = yuvarlak simge düğmesi; diğerleri düğme (12 dp) ya da kart (16 dp) köşesine uyar
                val small = size.height <= 58.dp.toPx()
                val r = when {
                    small && kotlin.math.abs(size.width - size.height) < 2f -> (size.height - sw) / 2
                    small -> 11.dp.toPx()
                    else -> 14.5.dp.toPx()
                }
                drawRoundRect(color, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(r), style = Stroke(sw))
            }
        }
    }

    @Composable
    override fun rememberUpdatedInstance(interactionSource: InteractionSource): IndicationInstance {
        val p = interactionSource.collectIsPressedAsState()
        val f = interactionSource.collectIsFocusedAsState()
        val override = LocalFocusColor.current
        val c = if (override == Color.Unspecified) color else override
        return remember(interactionSource, c) { Instance(p, f, c) }
    }

    override fun equals(other: Any?) = other is FlatIndication && other.color == color
    override fun hashCode() = color.hashCode()
}

/** TV'de ekran açılınca odağı bu öğeye verir (telefon ve tablette etkisiz). [key] değişince yeniden ister. */
fun Modifier.initialFocus(key: Any? = Unit, enabled: Boolean = true): Modifier = composed {
    if (LocalDevice.current != Device.TV || !enabled) return@composed Modifier
    val fr = remember { FocusRequester() }
    LaunchedEffect(key) {
        // Öğe ilk karede yerleşmemiş olabilir; birkaç kez dene
        repeat(6) { delay(60); if (runCatching { fr.requestFocus() }.isSuccess) return@LaunchedEffect }
    }
    Modifier.focusRequester(fr)
}

// ---------- Düğmeler (Material imzalarıyla uyumlu; odak halkası ve düz geri bildirim ile) ----------

@Composable
fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    Box(
        modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun FilledIconButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(), content: @Composable () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    Box(
        modifier.border(if (focused) 3.dp else 0.dp, if (focused) Palette.Accent else Color.Transparent, CircleShape)
            .padding(if (focused) 5.dp else 0.dp).clip(CircleShape).background(colors.containerColor)
            .clickable(src, null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { CompositionLocalProvider(LocalContentColor provides colors.contentColor, content = content) }
}

@Composable
private fun BaseButton(
    onClick: () -> Unit, modifier: Modifier, enabled: Boolean, shape: Shape, container: Color, content: Color,
    border: BorderStroke?, padding: PaddingValues, minHeight: Dp, body: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier.defaultMinSize(minHeight = minHeight).clip(shape).background(container)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(padding),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides content, LocalTextStyle provides MaterialTheme.typography.labelLarge) { body() }
    }
}

@Composable
fun Button(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = Radius.control,
    colors: ButtonColors = ButtonDefaults.buttonColors(), elevation: Any? = null, border: BorderStroke? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 10.dp), content: @Composable RowScope.() -> Unit,
) = BaseButton(onClick, modifier, enabled, shape, if (enabled) colors.containerColor else colors.disabledContainerColor,
    if (enabled) colors.contentColor else colors.disabledContentColor, border, contentPadding, 42.dp, content)

@Composable
fun OutlinedButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = Radius.control,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(), border: BorderStroke? = BorderStroke(1.dp, Palette.Outline),
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp), content: @Composable RowScope.() -> Unit,
) = BaseButton(onClick, modifier, enabled, shape, Color.Transparent, if (enabled) colors.contentColor else colors.disabledContentColor,
    border, contentPadding, 42.dp, content)

@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    BaseButton(onClick, modifier, enabled, Radius.control, Color.Transparent, if (enabled) Palette.AccentText else Palette.Disabled, null,
        PaddingValues(horizontal = 14.dp, vertical = 10.dp), 42.dp, content)

/** Simgeli ana / ikincil düğme: sayfa düzeyindeki eylemler. */
@Composable
fun IconLabelButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val content = when { !enabled -> Palette.Disabled; primary -> Palette.OnAccent; else -> Palette.Text }
    BaseButton(onClick, modifier, enabled, Radius.control, if (primary && enabled) Palette.Accent else Palette.SurfaceHigh, content, null,
        PaddingValues(horizontal = 14.dp, vertical = 11.dp), 46.dp) {
        Icon(icon, null, Modifier.size(20.dp), tint = content)
        Text(label, Modifier.padding(start = 9.dp), color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Parçalı seçici: seçili parça dolgulu, diğerleri düz. */
@Composable
fun <T> SegmentedTabs(options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, fill: Boolean = false, onSelect: (T) -> Unit) {
    Row(modifier.clip(Radius.control).background(Palette.SurfaceHigh).padding(3.dp)) {
        options.forEach { o ->
            val on = o == selected
            Box(
                (if (fill) Modifier.weight(1f) else Modifier).heightIn(min = 36.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (on) Palette.Text else Color.Transparent)
                    .semantics { this.selected = on; role = Role.Tab }.clickable { onSelect(o) }.padding(horizontal = if (fill) 2.dp else 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label(o), color = if (on) Palette.Background else Palette.Muted, style = if (fill && options.size > 4) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                maxLines = if (fill) 2 else 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
    }
}

/** Açma / kapama göstergesi. Satırın tamamı dokunulabilir olduğundan kendisi odak almaz. */
@Composable
fun SwitchMark(checked: Boolean, modifier: Modifier = Modifier) {
    val x by animateDpAsState(if (checked) 21.dp else 3.dp, tween(120), label = "switch")
    Box(modifier.size(44.dp, 26.dp).clip(CircleShape).background(if (checked) Palette.Accent else Palette.SurfaceHigh)
        .border(1.dp, if (checked) Palette.Accent else Palette.Muted, CircleShape)) {
        Box(Modifier.offset(x, 3.dp).size(20.dp).clip(CircleShape).background(if (checked) Palette.OnAccent else Palette.Muted))
    }
}

/**
 * Düz kaydırıcı. Parmakla sürüklenir ya da dokunulan yere gider; kumanda / klavyede sol-sağ tuşlarıyla
 * %2'lik adımlarla (basılı tutunca hızlanarak) değişir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Slider(
    value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f, onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(thumbColor = Palette.Accent, activeTrackColor = Palette.Accent, inactiveTrackColor = Palette.SurfaceHigh),
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-6f)
    val cur by rememberUpdatedState(value)
    val change by rememberUpdatedState(onValueChange)
    val done by rememberUpdatedState(onValueChangeFinished)
    var width by remember { mutableIntStateOf(1) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val ringColor = LocalFocusColor.current.let { if (it == Color.Unspecified) Palette.Text else it }
    val pad = 10.dp
    val dens = LocalDensity.current
    fun at(px: Float, padPx: Float) = valueRange.start + ((px - padPx) / (width - 2 * padPx).coerceAtLeast(1f)).coerceIn(0f, 1f) * span
    Canvas(
        modifier.height(44.dp).defaultMinSize(minWidth = 80.dp).onSizeChanged { width = it.width }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(valueRange), valueRange)
                setProgress { v -> change(v.coerceIn(valueRange)); done?.invoke(); true }
            }
            .onKeyEvent { e ->
                if (!enabled) return@onKeyEvent false
                val dir = when (e.key) { Key.DirectionLeft -> -1; Key.DirectionRight -> 1; else -> return@onKeyEvent false }
                if (e.type == KeyEventType.KeyDown) {
                    val rep = e.nativeKeyEvent.repeatCount
                    change((cur + dir * span * (if (rep > 12) 0.05f else 0.02f)).coerceIn(valueRange))
                } else if (e.type == KeyEventType.KeyUp) done?.invoke()
                true
            }
            .focusable(enabled, src)
            .pointerInput(enabled, valueRange) {
                if (enabled) detectTapGestures { change(at(it.x, pad.toPx())); done?.invoke() }
            }
            .draggable(
                rememberDraggableState { d -> dragPx += d; change(at(dragPx, with(dens) { pad.toPx() })) },
                Orientation.Horizontal, enabled = enabled, interactionSource = src,
                onDragStarted = { dragPx = it.x }, onDragStopped = { done?.invoke() },
            ),
    ) {
        val p = pad.toPx(); val cy = size.height / 2; val th = 4.dp.toPx()
        val x = p + (size.width - 2 * p) * ((value - valueRange.start) / span).coerceIn(0f, 1f)
        drawRoundRect(colors.inactiveTrackColor, Offset(p, cy - th / 2), Size(size.width - 2 * p, th), CornerRadius(th / 2))
        drawRoundRect(colors.activeTrackColor, Offset(p, cy - th / 2), Size(x - p, th), CornerRadius(th / 2))
        drawCircle(colors.thumbColor, 8.dp.toPx(), Offset(x, cy))
        if (focused) {
            val sw = 3.dp.toPx()
            drawRoundRect(ringColor, Offset(sw / 2, cy - 17.dp.toPx()), Size(size.width - sw, 34.dp.toPx()), CornerRadius(17.dp.toPx()), style = Stroke(sw))
        }
    }
}

/** Menü satırı. */
@Composable
fun DropdownMenuItem(text: @Composable () -> Unit, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().widthIn(min = 200.dp).heightIn(min = 46.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.CenterStart,
    ) { CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyMedium, LocalContentColor provides Palette.Text) { text() } }
}

/** Ayrıntı penceresi: telefonda alttan açılan sayfa; tablet ve TV'de ortada pencere. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    if (LocalConfiguration.current.screenWidthDp < 600) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Palette.Surface, tonalElevation = 0.dp, content = content,
        )
    } else Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(24.dp).widthIn(max = 560.dp).clip(RoundedCornerShape(20.dp)).background(Palette.Surface)
                .border(1.dp, Palette.Outline, RoundedCornerShape(20.dp)).initialFocus().focusGroup().padding(top = 20.dp),
        ) { content() }
    }
}

/** Telefonun gezinme çubuğu ya da tablet / TV'nin sol şeridindeki sekme. */
class NavItem(val label: String, val icon: ImageVector)

/**
 * Uygulama iskeleti. Dar ekranda sekmeler altta, geniş ekranda (tablet, yatay telefon, TV) solda.
 * TV'de kenarlarda güvenli boşluk bırakılır.
 */
@Composable
fun AppScaffold(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, content: @Composable () -> Unit) {
    val tv = LocalDevice.current == Device.TV
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    if (wide) Row(Modifier.fillMaxSize().background(Palette.Background).then(if (tv) Modifier.padding(horizontal = 28.dp, vertical = 18.dp) else Modifier)) {
        Column(
            Modifier.fillMaxHeight().systemBarsPadding().padding(horizontal = 8.dp, vertical = 12.dp).focusGroup(),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            items.forEachIndexed { i, it -> NavCell(it, i == selected, Modifier.initialFocus(enabled = i == selected && i == items.lastIndex).size(84.dp, 64.dp)) { onSelect(i) } }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) { content() }
    } else Column(Modifier.fillMaxSize().background(Palette.Background)) {
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Outline))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(60.dp)) {
            items.forEachIndexed { i, it -> NavCell(it, i == selected, Modifier.weight(1f).fillMaxHeight(), quiet = true) { onSelect(i) } }
        }
    }
}

@Composable
private fun NavCell(item: NavItem, on: Boolean, modifier: Modifier, quiet: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier.clip(Radius.card).background(if (on && !quiet) Palette.SurfaceHigh else Color.Transparent)
            .semantics { this.selected = on; role = Role.Tab }.clickable(onClick = onClick),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(item.icon, null, Modifier.size(24.dp), tint = if (on) Palette.AccentText else Palette.Muted)
        Text(item.label, color = if (on) Palette.Text else Palette.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
    }
}
