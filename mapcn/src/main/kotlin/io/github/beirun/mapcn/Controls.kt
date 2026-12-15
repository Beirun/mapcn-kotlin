package io.github.beirun.mapcn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Zoom, compass and locate buttons, anchored to a corner of the map.
 *
 * The locate button calls [onLocate] and does nothing else, because asking for the location
 * permission belongs to the app. Fly to the fix with [MapHandle.flyTo].
 */
@Composable
fun BoxScope.MapControls(
    modifier: Modifier = Modifier,
    position: ControlPosition = ControlPosition.BottomRight,
    showZoom: Boolean = true,
    /** A compass button that rotates with the map and resets bearing and pitch when tapped. */
    showCompass: Boolean = false,
    showLocate: Boolean = false,
    onLocate: () -> Unit = {},
) {
    val handle = LocalMapHandle.current
    val colors = LocalMapcnColors.current
    val alignment = when (position) {
        ControlPosition.TopLeft -> Alignment.TopStart
        ControlPosition.TopRight -> Alignment.TopEnd
        ControlPosition.BottomLeft -> Alignment.BottomStart
        ControlPosition.BottomRight -> Alignment.BottomEnd
    }

    Column(
        modifier
            .align(alignment)
            .padding(10.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        if (showZoom) {
            ControlGroup {
                ControlButton("Zoom in", handle::zoomIn) { plus(it) }
                Divider()
                ControlButton("Zoom out", handle::zoomOut) { minus(it) }
            }
        }
        if (showCompass) {
            ControlGroup {
                ControlButton(
                    "Reset bearing to north",
                    handle::resetNorth,
                    iconModifier = Modifier.graphicsLayer {
                        handle.state.cameraTick // redraw on every camera frame
                        val bearing = handle.state.map?.cameraPosition?.bearing ?: 0.0
                        rotationZ = (-bearing).toFloat()
                    },
                ) { compass(colors.primary, colors.mutedForeground) }
            }
        }
        if (showLocate) {
            ControlGroup {
                ControlButton("Find my location", onLocate) { locate(it) }
            }
        }
    }
}

@Composable
private fun ControlGroup(content: @Composable () -> Unit) {
    val c = LocalMapcnColors.current
    val shape = RoundedCornerShape(c.radius)
    Column(
        Modifier
            .width(IntrinsicSize.Min)
            .shadow(3.dp, shape)
            .clip(shape)
            .background(c.background)
            .border(1.dp, c.border, shape),
    ) { content() }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(LocalMapcnColors.current.border))
}

@Composable
private fun ControlButton(
    label: String,
    onClick: () -> Unit,
    iconModifier: Modifier = Modifier,
    icon: DrawScope.(Color) -> Unit,
) {
    val fg = LocalMapcnColors.current.foreground
    Box(
        Modifier
            .size(40.dp)
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(iconModifier.size(20.dp)) { icon(fg) }
    }
}

private fun DrawScope.stroke() = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round)

private fun DrawScope.plus(color: Color) {
    val s = size.minDimension
    drawLine(color, Offset(s * 0.2f, s / 2), Offset(s * 0.8f, s / 2), stroke().width, StrokeCap.Round)
    drawLine(color, Offset(s / 2, s * 0.2f), Offset(s / 2, s * 0.8f), stroke().width, StrokeCap.Round)
}

private fun DrawScope.minus(color: Color) {
    val s = size.minDimension
    drawLine(color, Offset(s * 0.2f, s / 2), Offset(s * 0.8f, s / 2), stroke().width, StrokeCap.Round)
}

private fun DrawScope.compass(north: Color, south: Color) {
    val w = size.width
    val h = size.height
    val top = Path().apply {
        moveTo(w / 2, h * 0.05f)
        lineTo(w * 0.72f, h / 2)
        lineTo(w * 0.28f, h / 2)
        close()
    }
    val bottom = Path().apply {
        moveTo(w / 2, h * 0.95f)
        lineTo(w * 0.72f, h / 2)
        lineTo(w * 0.28f, h / 2)
        close()
    }
    drawPath(bottom, south)
    drawPath(top, north)
}

private fun DrawScope.locate(color: Color) {
    val s = size.minDimension
    val c = Offset(s / 2, s / 2)
    val sw = stroke().width
    drawCircle(color, radius = s * 0.27f, center = c, style = stroke())
    drawCircle(color, radius = s * 0.09f, center = c)
    drawLine(color, Offset(c.x, 0f), Offset(c.x, s * 0.16f), sw, StrokeCap.Round)
    drawLine(color, Offset(c.x, s), Offset(c.x, s * 0.84f), sw, StrokeCap.Round)
    drawLine(color, Offset(0f, c.y), Offset(s * 0.16f, c.y), sw, StrokeCap.Round)
    drawLine(color, Offset(s, c.y), Offset(s * 0.84f, c.y), sw, StrokeCap.Round)
}
