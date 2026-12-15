package io.github.beirun.mapcn

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds

/**
 * Imperative access to a map's camera.
 *
 * Inside a [Map] read it from [LocalMapHandle]. To drive the map from outside, make one with
 * [rememberMapHandle] and pass it to `Map(handle = ...)`. Calls made before the map is ready
 * run as soon as it is.
 */
class MapHandle internal constructor() {
    internal val state = MapState()

    /** The last camera position reported when the map went idle, or `null` before that. */
    val viewState: ViewState? get() = state.viewState

    private enum class Kind { Fly, Ease, Jump }

    private fun camera(kind: Kind, center: LngLat, options: CameraOptions) = state.whenReady { map ->
        val cur = map.cameraPosition
        val target = CameraPosition.Builder()
            .target(LatLng(center.lat, center.lng))
            .zoom(options.zoom ?: cur.zoom)
            .bearing(options.bearing ?: cur.bearing)
            .tilt(options.pitch ?: cur.tilt)
            .build()
        val update = CameraUpdateFactory.newCameraPosition(target)
        when (kind) {
            Kind.Fly -> map.animateCamera(update, options.durationMs ?: 2000)
            Kind.Ease -> map.easeCamera(update, options.durationMs ?: 500)
            Kind.Jump -> map.moveCamera(update)
        }
    }

    /** Animates along an arc to the target. */
    fun flyTo(center: LngLat, options: CameraOptions = CameraOptions()) =
        camera(Kind.Fly, center, options)

    /** Animates in a straight line to the target. */
    fun easeTo(center: LngLat, options: CameraOptions = CameraOptions()) =
        camera(Kind.Ease, center, options)

    /** Moves to the target with no animation. */
    fun jumpTo(center: LngLat, options: CameraOptions = CameraOptions()) =
        camera(Kind.Jump, center, options)

    /** Fits the view to a south-west and north-east corner. [paddingDp] keeps it off the edges. */
    fun fitBounds(southWest: LngLat, northEast: LngLat, paddingDp: Int = 0) = state.whenReady { map ->
        val bounds = LatLngBounds.Builder()
            .include(LatLng(southWest.lat, southWest.lng))
            .include(LatLng(northEast.lat, northEast.lng))
            .build()
        val px = (paddingDp * state.density).toInt()
        map.easeCamera(CameraUpdateFactory.newLatLngBounds(bounds, px), 1000)
    }

    fun zoomIn() = state.whenReady { it.easeCamera(CameraUpdateFactory.zoomBy(1.0), 250) }

    fun zoomOut() = state.whenReady { it.easeCamera(CameraUpdateFactory.zoomBy(-1.0), 250) }

    /** Resets bearing and pitch. */
    fun resetNorth() = state.whenReady { map ->
        val cur = map.cameraPosition
        val target = CameraPosition.Builder(cur).bearing(0.0).tilt(0.0).build()
        map.easeCamera(CameraUpdateFactory.newCameraPosition(target), 300)
    }
}

@Composable
fun rememberMapHandle(): MapHandle = remember { MapHandle() }

/** The handle for the nearest enclosing [Map]. */
val LocalMapHandle = staticCompositionLocalOf<MapHandle> {
    error("This component must be placed inside a Map { } block.")
}
