package io.github.beirun.mapcn

import android.graphics.PointF
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style

/** Everything the child components need from the running map. */
internal class MapState {
    var map by mutableStateOf<MapLibreMap?>(null)

    /** The loaded style, or `null` while a new one loads. Layers are added when this changes. */
    var style by mutableStateOf<Style?>(null)

    /** Bumps on every camera frame, so overlays re-read their screen position. */
    var cameraTick by mutableIntStateOf(0)

    /** Bumps on every click that no layer handled. Open popups close on it. */
    var mapClicks by mutableIntStateOf(0)

    var viewState by mutableStateOf<ViewState?>(null)
    var density: Float = 1f

    /** Layers that want first refusal on a map click. Return `true` to consume it. */
    val clickInterceptors = ArrayList<(LatLng) -> Boolean>()

    private val pending = ArrayList<(MapLibreMap) -> Unit>()

    /** Runs [block] now, or as soon as the map is ready. */
    fun whenReady(block: (MapLibreMap) -> Unit) {
        val m = map
        if (m != null) block(m) else pending += block
    }

    fun attach(m: MapLibreMap) {
        map = m
        val todo = pending.toList()
        pending.clear()
        todo.forEach { it(m) }
        cameraTick++
    }

    fun detach() {
        map = null
        style = null
        pending.clear()
        clickInterceptors.clear()
    }

    /** The pixel position of [p] inside the map view, or `null` before the map is ready. */
    fun screenPoint(p: LngLat): PointF? {
        cameraTick // read so layout re-runs on every camera frame
        val m = map ?: return null
        return try {
            m.projection.toScreenLocation(LatLng(p.lat, p.lng))
        } catch (_: Exception) {
            null
        }
    }
}

/** Style calls throw when a newer style has replaced the one you hold. Ignore that. */
internal inline fun safe(block: () -> Unit) {
    try {
        block()
    } catch (_: Exception) {
    }
}
