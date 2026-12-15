package io.github.beirun.mapcn

import androidx.compose.runtime.Immutable

/** A geographic position, in degrees. */
@Immutable
data class LngLat(val lng: Double, val lat: Double)

/** Where the camera currently points. */
@Immutable
data class ViewState(
    val center: LngLat,
    val zoom: Double,
    val bearing: Double,
    val pitch: Double,
)

/** Color scheme for the basemap and the component chrome. */
enum class MapTheme { Light, Dark }

enum class ControlPosition { TopLeft, TopRight, BottomLeft, BottomRight }

/** Options shared by the camera animation methods. `null` keeps the current value. */
@Immutable
data class CameraOptions(
    val zoom: Double? = null,
    val bearing: Double? = null,
    val pitch: Double? = null,
    /** Animation length in milliseconds. */
    val durationMs: Int? = null,
)
