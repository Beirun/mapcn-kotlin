package io.github.beirun.mapcn

import android.graphics.PointF
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class LabelPosition { Top, Bottom }

private enum class Role { Content, Label, Tooltip, Popup }

private data class PartId(val role: Role, val gap: Dp = 0.dp, val above: Boolean = true)

/** State shared by one marker's parts. Build the marker with [MapMarker]. */
@Stable
class MarkerScope internal constructor() {
    var popupOpen by mutableStateOf(false)
        internal set
    var tooltipVisible by mutableStateOf(false)
        internal set

    internal var moved by mutableStateOf<LngLat?>(null)
    internal var drag by mutableStateOf(Offset.Zero)
    internal var contentModifier: Modifier = Modifier
}

/**
 * A point on the map. Fill [content] with [MarkerContent] and, if you want them,
 * [MarkerPopup], [MarkerTooltip] and [MarkerLabel].
 *
 * Tap the marker to toggle its popup. Press and hold to show its tooltip, since a phone has no hover.
 */
@Composable
fun MapMarker(
    longitude: Double,
    latitude: Double,
    modifier: Modifier = Modifier,
    /** Lets the user drag the marker. Listen with [onDragEnd] to save the new spot. */
    draggable: Boolean = false,
    onClick: (() -> Unit)? = null,
    onDragEnd: ((LngLat) -> Unit)? = null,
    content: @Composable MarkerScope.() -> Unit,
) {
    val state = LocalMapHandle.current.state
    val scope = remember { MarkerScope() }
    val position = scope.moved ?: LngLat(longitude, latitude)

    val positionState = rememberUpdatedState(position)
    val onClickState = rememberUpdatedState(onClick)
    val onDragEndState = rememberUpdatedState(onDragEnd)

    // A new coordinate from the caller wins over wherever the user dragged the marker.
    LaunchedEffect(longitude, latitude) { scope.moved = null }

    val initialClicks = remember { state.mapClicks }
    LaunchedEffect(state.mapClicks) {
        if (state.mapClicks != initialClicks) scope.popupOpen = false
    }
    LaunchedEffect(scope.tooltipVisible) {
        if (scope.tooltipVisible) {
            delay(2500)
            scope.tooltipVisible = false
        }
    }

    scope.contentModifier = Modifier
        .pointerInput(Unit) {
            detectTapGestures(
                onLongPress = { scope.tooltipVisible = true },
                onTap = {
                    scope.tooltipVisible = false
                    scope.popupOpen = !scope.popupOpen
                    onClickState.value?.invoke()
                },
            )
        }
        .then(
            if (!draggable) Modifier else Modifier.pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        scope.popupOpen = false
                        scope.tooltipVisible = false
                    },
                    onDragEnd = {
                        val base = state.screenPoint(positionState.value)
                        val map = state.map
                        if (base != null && map != null) {
                            val ll = map.projection.fromScreenLocation(
                                PointF(base.x + scope.drag.x, base.y + scope.drag.y),
                            )
                            val dropped = LngLat(ll.longitude, ll.latitude)
                            scope.moved = dropped
                            onDragEndState.value?.invoke(dropped)
                        }
                        scope.drag = Offset.Zero
                    },
                    onDragCancel = { scope.drag = Offset.Zero },
                    onDrag = { change, amount ->
                        change.consume()
                        scope.drag += amount
                    },
                )
            },
        )

    Layout(
        content = { scope.content() },
        modifier = modifier
            .zIndex(if (scope.popupOpen || scope.tooltipVisible) 1f else 0f)
            .layout { measurable, _ ->
                val p = measurable.measure(Constraints())
                layout(p.width, p.height) {
                    val pt = state.screenPoint(position) ?: return@layout
                    p.place(
                        (pt.x + scope.drag.x - p.width / 2f).roundToInt(),
                        (pt.y + scope.drag.y - p.height / 2f).roundToInt(),
                    )
                }
            },
    ) { measurables, _ -> measureMarker(measurables) }
}

/**
 * Lays the marker's parts out around the content's centre. The node is sized symmetrically
 * about that centre, so the caller can put the centre on the map coordinate by centring the node.
 */
private fun androidx.compose.ui.layout.MeasureScope.measureMarker(
    measurables: List<Measurable>,
): androidx.compose.ui.layout.MeasureResult {
    class Part(val placeable: Placeable, val left: Int, val top: Int)

    val loose = Constraints()
    val parts = ArrayList<Part>()
    val contentPlaceable = measurables
        .firstOrNull { (it.layoutId as? PartId)?.role == Role.Content }
        ?.measure(loose)
    val cw = contentPlaceable?.width ?: 0
    val ch = contentPlaceable?.height ?: 0
    if (contentPlaceable != null) parts += Part(contentPlaceable, -cw / 2, -ch / 2)

    for (m in measurables) {
        val id = m.layoutId as? PartId ?: continue
        if (id.role == Role.Content) continue
        val p = m.measure(loose)
        val gap = id.gap.roundToPx()
        val top = when {
            id.role == Role.Label && !id.above -> ch / 2 + gap
            else -> -ch / 2 - gap - p.height
        }
        parts += Part(p, -p.width / 2, top)
    }

    var halfW = 1
    var halfH = 1
    for (part in parts) {
        halfW = max(halfW, max(abs(part.left), abs(part.left + part.placeable.width)))
        halfH = max(halfH, max(abs(part.top), abs(part.top + part.placeable.height)))
    }
    return layout(halfW * 2, halfH * 2) {
        parts.forEach { it.placeable.place(halfW + it.left, halfH + it.top) }
    }
}

/** The visible part of a marker. Leave [content] out for a blue dot. */
@Composable
fun MarkerScope.MarkerContent(
    modifier: Modifier = Modifier,
    content: (@Composable () -> Unit)? = null,
) {
    val colors = LocalMapcnColors.current
    Box(
        Modifier
            .layoutId(PartId(Role.Content))
            .defaultMinSize(40.dp, 40.dp)
            .then(contentModifier)
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (content != null) {
            content()
        } else {
            Box(
                Modifier
                    .size(16.dp)
                    .shadow(3.dp, CircleShape)
                    .background(colors.primary, CircleShape)
                    .border(2.dp, Color.White, CircleShape),
            )
        }
    }
}

/** A card that opens when the marker is tapped and closes when the map is. */
@Composable
fun MarkerScope.MarkerPopup(
    modifier: Modifier = Modifier,
    /** Distance between the marker's tap target and the tip of the popup. */
    offset: Dp = 0.dp,
    closeButton: Boolean = false,
    maxWidth: Dp = 300.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!popupOpen) return
    PopupBubble(
        maxWidth = maxWidth,
        closeButton = closeButton,
        onClose = { popupOpen = false },
        modifier = modifier.layoutId(PartId(Role.Popup, offset)),
        content = content,
    )
}

/** A small label shown while the marker is pressed and held. */
@Composable
fun MarkerScope.MarkerTooltip(
    modifier: Modifier = Modifier,
    offset: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    if (!tooltipVisible || popupOpen) return
    val c = LocalMapcnColors.current
    Box(
        modifier
            .layoutId(PartId(Role.Tooltip, offset))
            .shadow(4.dp, RoundedCornerShape(6.dp))
            .background(c.foreground, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides c.background) {
            ProvideTextStyle(TextStyle(fontSize = 12.sp, color = c.background)) { content() }
        }
    }
}

/** Text that is always visible next to the marker. */
@Composable
fun MarkerScope.MarkerLabel(
    text: String,
    modifier: Modifier = Modifier,
    position: LabelPosition = LabelPosition.Bottom,
) {
    val c = LocalMapcnColors.current
    Box(
        modifier
            .layoutId(PartId(Role.Label, gap = (-8).dp, above = position == LabelPosition.Top))
            .background(c.background.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text, color = c.foreground, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
