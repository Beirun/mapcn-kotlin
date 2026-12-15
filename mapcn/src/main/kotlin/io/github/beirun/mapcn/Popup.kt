package io.github.beirun.mapcn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/**
 * A popup anchored to a coordinate. It is open while it is in the composition, so stop
 * composing it from [onClose] to dismiss it.
 */
@Composable
fun MapPopup(
    longitude: Double,
    latitude: Double,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
    closeButton: Boolean = false,
    /** Close the popup when the user taps the map itself. */
    closeOnClick: Boolean = false,
    /** Distance between the coordinate and the tip of the popup. */
    offset: Dp = 10.dp,
    maxWidth: Dp = 300.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = LocalMapHandle.current.state
    val initialClicks = remember { state.mapClicks }
    LaunchedEffect(state.mapClicks) {
        if (closeOnClick && state.mapClicks != initialClicks) onClose?.invoke()
    }

    val point = LngLat(longitude, latitude)
    Box(
        modifier
            .zIndex(2f)
            .layout { measurable, _ ->
                val p = measurable.measure(Constraints())
                layout(p.width, p.height) {
                    val pt = state.screenPoint(point) ?: return@layout
                    p.place(
                        (pt.x - p.width / 2f).roundToInt(),
                        (pt.y - p.height - offset.toPx()).roundToInt(),
                    )
                }
            },
    ) {
        PopupBubble(
            maxWidth = maxWidth,
            closeButton = closeButton,
            onClose = onClose,
            content = content,
        )
    }
}

/** The card and tip shared by [MapPopup] and the marker popup. */
@Composable
internal fun PopupBubble(
    maxWidth: Dp,
    closeButton: Boolean,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalMapcnColors.current
    val shape = RoundedCornerShape(c.radius)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .widthIn(max = maxWidth)
                .shadow(6.dp, shape)
                .background(c.background, shape)
                .border(1.dp, c.border, shape),
        ) {
            CompositionLocalProvider(LocalContentColor provides c.foreground) {
                ProvideTextStyle(TextStyle(fontSize = 14.sp, color = c.foreground)) {
                    Column(
                        Modifier.padding(
                            start = 12.dp,
                            top = 10.dp,
                            bottom = 10.dp,
                            end = if (closeButton) 32.dp else 12.dp,
                        ),
                        content = content,
                    )
                }
            }
            if (closeButton) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(28.dp)
                        .semantics { contentDescription = "Close" }
                        .clickable(role = Role.Button) { onClose?.invoke() },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(10.dp)) {
                        val s = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(c.mutedForeground, Offset(0f, 0f), Offset(size.width, size.height), s.width, s.cap)
                        drawLine(c.mutedForeground, Offset(size.width, 0f), Offset(0f, size.height), s.width, s.cap)
                    }
                }
            }
        }
        Canvas(Modifier.size(width = 14.dp, height = 7.dp)) {
            val tip = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width / 2, size.height)
                lineTo(size.width, 0f)
                close()
            }
            drawPath(tip, c.background)
            val edge = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width / 2, size.height)
                lineTo(size.width, 0f)
            }
            drawPath(edge, c.border, style = Stroke(width = 1.dp.toPx()))
        }
    }
}
