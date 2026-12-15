package io.github.beirun.mapcn

import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/** A tap on a single, unclustered point. */
class PointClick(
    val position: LngLat,
    /** The tapped GeoJSON feature. Read its properties with `feature.getStringProperty("name")`. */
    val feature: Feature,
)

/** A tap on a cluster bubble. */
class ClusterClick(val position: LngLat, val count: Int)

/**
 * Groups nearby points into bubbles that split apart as you zoom in.
 *
 * [data] is a GeoJSON collection of `Point` features. Parse text with `FeatureCollection.fromJson`.
 */
@Composable
fun MapClusterLayer(
    data: FeatureCollection,
    id: String? = null,
    clusterMaxZoom: Int = 14,
    /** Cluster radius in pixels. */
    clusterRadius: Int = 50,
    /** Bubble colors for small, medium and large clusters. */
    clusterColors: List<Color> = listOf(Color(0xFF22C55E), Color(0xFFEAB308), Color(0xFFEF4444)),
    /** Point counts where the color and size step up. */
    clusterThresholds: List<Int> = listOf(100, 750),
    pointColor: Color = Color(0xFF3B82F6),
    /** Zoom into a cluster when it is tapped. */
    zoomOnClick: Boolean = true,
    onPointClick: ((PointClick) -> Unit)? = null,
    onClusterClick: ((ClusterClick) -> Unit)? = null,
) {
    require(clusterColors.size == 3) { "clusterColors needs three colors" }
    require(clusterThresholds.size == 2) { "clusterThresholds needs two counts" }

    val state = LocalMapHandle.current.state
    val clusterId = remember(id) { id ?: nextLayerId("cluster") }
    val sourceId = "$clusterId-source"
    val bubblesId = "$clusterId-bubbles"
    val countId = "$clusterId-count"
    val pointsId = "$clusterId-points"
    val style = state.style

    val dataState = rememberUpdatedState(data)
    val onPointState = rememberUpdatedState(onPointClick)
    val onClusterState = rememberUpdatedState(onClusterClick)
    val zoomState = rememberUpdatedState(zoomOnClick)

    DisposableEffect(style, clusterId, clusterMaxZoom, clusterRadius, clusterColors, clusterThresholds, pointColor) {
        val s = style
        if (s != null) {
            safe {
                s.addSource(
                    GeoJsonSource(
                        sourceId,
                        dataState.value,
                        GeoJsonOptions()
                            .withCluster(true)
                            .withClusterMaxZoom(clusterMaxZoom)
                            .withClusterRadius(clusterRadius),
                    ),
                )
                val count = Expression.get("point_count")
                val (c0, c1, c2) = clusterColors.map { Expression.color(it.toArgb()) }
                val (t0, t1) = clusterThresholds.map { Expression.literal(it) }
                s.addLayer(
                    CircleLayer(bubblesId, sourceId)
                        .withFilter(Expression.has("point_count"))
                        .withProperties(
                            circleColor(Expression.step(count, c0, t0, c1, t1, c2)),
                            circleRadius(
                                Expression.step(
                                    count,
                                    Expression.literal(18),
                                    t0, Expression.literal(24),
                                    t1, Expression.literal(30),
                                ),
                            ),
                            circleStrokeWidth(2f),
                            circleStrokeColor(AndroidColor.WHITE),
                            circleOpacity(0.9f),
                        ),
                )
                s.addLayer(
                    SymbolLayer(countId, sourceId)
                        .withFilter(Expression.has("point_count"))
                        .withProperties(
                            textField(Expression.get("point_count_abbreviated")),
                            textFont(arrayOf("Montserrat Medium", "Open Sans Regular")),
                            textSize(12f),
                            textAllowOverlap(true),
                            textColor(AndroidColor.WHITE),
                        ),
                )
                s.addLayer(
                    CircleLayer(pointsId, sourceId)
                        .withFilter(Expression.not(Expression.has("point_count")))
                        .withProperties(
                            circleColor(pointColor.toArgb()),
                            circleRadius(6f),
                            circleStrokeWidth(2f),
                            circleStrokeColor(AndroidColor.WHITE),
                        ),
                )
            }
        }
        onDispose {
            if (s != null) safe {
                s.removeLayer(pointsId)
                s.removeLayer(countId)
                s.removeLayer(bubblesId)
                s.removeSource(sourceId)
            }
        }
    }

    LaunchedEffect(style, data) {
        val s = style ?: return@LaunchedEffect
        safe { s.getSourceAs<GeoJsonSource>(sourceId)?.setGeoJson(data) }
    }

    DisposableEffect(state, clusterId) {
        val handler: (LatLng) -> Boolean = handler@{ latLng ->
            val map = state.map ?: return@handler false
            val s = state.style ?: return@handler false
            val hit = try {
                map.queryRenderedFeatures(map.projection.toScreenLocation(latLng), bubblesId, pointsId)
                    .firstOrNull()
            } catch (_: Exception) {
                null
            } ?: return@handler false

            val point = hit.geometry() as? Point
            val position = point?.let { LngLat(it.longitude(), it.latitude()) }
                ?: LngLat(latLng.longitude, latLng.latitude)

            if (hit.hasProperty("point_count")) {
                val count = hit.getNumberProperty("point_count").toInt()
                onClusterState.value?.invoke(ClusterClick(position, count))
                if (zoomState.value) {
                    safe {
                        val zoom = s.getSourceAs<GeoJsonSource>(sourceId)?.getClusterExpansionZoom(hit)
                        if (zoom != null) {
                            map.easeCamera(
                                CameraUpdateFactory.newLatLngZoom(
                                    LatLng(position.lat, position.lng),
                                    zoom.toDouble(),
                                ),
                                500,
                            )
                        }
                    }
                }
            } else {
                onPointState.value?.invoke(PointClick(position, hit))
            }
            true
        }
        state.clickInterceptors += handler
        onDispose { state.clickInterceptors -= handler }
    }
}
