package io.github.beirun.mapcn

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.util.concurrent.atomic.AtomicInteger

private val nextId = AtomicInteger()

internal fun nextLayerId(prefix: String) = "mapcn-$prefix-${nextId.incrementAndGet()}"

/** A line through [coordinates]. It survives theme changes, which reload the basemap style. */
@Composable
fun MapRoute(
    coordinates: List<LngLat>,
    /** Needed only when you want stable layer names. */
    id: String? = null,
    color: Color = Color(0xFF4285F4),
    /** Line width in pixels. */
    width: Float = 3f,
    opacity: Float = 0.8f,
    /** Dash and gap lengths, in line widths. `null` draws a solid line. */
    dashArray: List<Float>? = null,
) {
    val state = LocalMapHandle.current.state
    val routeId = remember(id) { id ?: nextLayerId("route") }
    val sourceId = "$routeId-source"
    val layerId = "$routeId-line"
    val style = state.style

    fun geometry(): Feature =
        if (coordinates.size < 2) {
            Feature.fromGeometry(null)
        } else {
            Feature.fromGeometry(
                LineString.fromLngLats(coordinates.map { Point.fromLngLat(it.lng, it.lat) }),
            )
        }

    // Add the layers whenever a style (re)loads, and take them off when the route leaves.
    DisposableEffect(style, routeId, dashArray) {
        val s = style
        if (s != null) {
            safe {
                s.addSource(GeoJsonSource(sourceId, geometry()))
                val layer = LineLayer(layerId, sourceId).withProperties(
                    lineCap(Property.LINE_CAP_ROUND),
                    lineJoin(Property.LINE_JOIN_ROUND),
                    lineColor(color.toArgb()),
                    lineWidth(width),
                    lineOpacity(opacity),
                )
                if (dashArray != null) layer.setProperties(lineDasharray(dashArray.toTypedArray()))
                s.addLayer(layer)
            }
        }
        onDispose {
            if (s != null) safe {
                s.removeLayer(layerId)
                s.removeSource(sourceId)
            }
        }
    }

    LaunchedEffect(style, coordinates, color, width, opacity) {
        val s = style ?: return@LaunchedEffect
        safe {
            s.getSourceAs<GeoJsonSource>(sourceId)?.setGeoJson(geometry())
            s.getLayerAs<LineLayer>(layerId)?.setProperties(
                lineColor(color.toArgb()),
                lineWidth(width),
                lineOpacity(opacity),
            )
        }
    }
}
