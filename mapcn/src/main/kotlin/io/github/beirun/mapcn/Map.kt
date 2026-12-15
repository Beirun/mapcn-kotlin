package io.github.beirun.mapcn

import android.annotation.SuppressLint
import android.view.MotionEvent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

const val DEFAULT_LIGHT_STYLE = "https://basemaps.cartocdn.com/gl/positron-gl-style/style.json"
const val DEFAULT_DARK_STYLE = "https://basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json"

/**
 * A MapLibre map with theme-aware CARTO basemaps. Place markers, popups, routes and controls
 * in [content].
 *
 * [center], [zoom], [pitch] and [bearing] set the starting view only. Use a [MapHandle]
 * afterwards. Leave [theme] unset to follow the system dark mode.
 */
@Composable
fun Map(
    modifier: Modifier = Modifier,
    handle: MapHandle = rememberMapHandle(),
    theme: MapTheme? = null,
    center: LngLat = LngLat(0.0, 20.0),
    zoom: Double = 1.0,
    pitch: Double = 0.0,
    bearing: Double = 0.0,
    lightStyle: String = DEFAULT_LIGHT_STYLE,
    darkStyle: String = DEFAULT_DARK_STYLE,
    colors: MapcnColors? = null,
    /** Fires once the first style has loaded. */
    onLoad: (() -> Unit)? = null,
    /** Fires on a tap on the map itself. Markers, popups and layers handle their own taps. */
    onClick: ((LngLat) -> Unit)? = null,
    /** Fires after any pan, zoom, rotate or tilt ends. */
    onMoveEnd: ((ViewState) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val state = handle.state
    val context = LocalContext.current
    state.density = LocalDensity.current.density

    val resolved = theme ?: if (isSystemInDarkTheme()) MapTheme.Dark else MapTheme.Light
    val palette = colors ?: if (resolved == MapTheme.Dark) MapcnColors.Dark else MapcnColors.Light
    val styleUrl = if (resolved == MapTheme.Dark) darkStyle else lightStyle

    val onLoadState = rememberUpdatedState(onLoad)
    val onClickState = rememberUpdatedState(onClick)
    val onMoveEndState = rememberUpdatedState(onMoveEnd)
    var loaded by remember { mutableStateOf(false) }

    val mapView = remember(context) {
        MapLibre.getInstance(context)
        // Texture mode lets Compose draw markers and popups over the map without z-order glitches.
        MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true))
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val driver = MapViewDriver(mapView)
        val observer = LifecycleEventObserver { _, event -> driver.on(event) }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            driver.destroy()
            state.detach()
        }
    }

    DisposableEffect(mapView) {
        mapView.getMapAsync { map ->
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isCompassEnabled = false
            // The default left margin leaves room for the logo, which is off. Tuck the credits
            // button into the corner instead.
            val edge = (8 * state.density).toInt()
            map.uiSettings.setAttributionMargins(edge, 0, 0, edge)
            map.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(LatLng(center.lat, center.lng))
                        .zoom(zoom)
                        .tilt(pitch)
                        .bearing(bearing)
                        .build(),
                ),
            )
            map.addOnCameraMoveListener { state.cameraTick++ }
            map.addOnCameraIdleListener {
                val cp = map.cameraPosition
                val target = cp.target ?: return@addOnCameraIdleListener
                val view = ViewState(LngLat(target.longitude, target.latitude), cp.zoom, cp.bearing, cp.tilt)
                state.viewState = view
                onMoveEndState.value?.invoke(view)
            }
            map.addOnMapClickListener { latLng ->
                if (state.clickInterceptors.toList().any { it(latLng) }) {
                    true
                } else {
                    state.mapClicks++
                    onClickState.value?.invoke(LngLat(latLng.longitude, latLng.latitude))
                    false
                }
            }
            state.attach(map)
        }
        onDispose { }
    }

    val map = state.map
    LaunchedEffect(map, palette) {
        map?.uiSettings?.setAttributionTintColor(palette.mutedForeground.toArgb())
    }
    LaunchedEffect(map, styleUrl) {
        val m = map ?: return@LaunchedEffect
        state.style = null
        m.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
            state.style = style
            if (!loaded) {
                loaded = true
                onLoadState.value?.invoke()
            }
        }
    }

    CompositionLocalProvider(
        LocalMapHandle provides handle,
        LocalMapcnColors provides palette,
    ) {
        // Markers and popups are laid out over the map, so clip them to its bounds.
        Box(modifier.clipToBounds().background(palette.muted)) {
            AndroidView(
                factory = { mapView.also(::keepTouchesFromParents) },
                modifier = Modifier.fillMaxSize(),
            )
            content()
            if (!loaded) MapLoader(palette)
        }
    }
}

/** A map inside a scrolling parent would lose every drag to the parent without this. */
@SuppressLint("ClickableViewAccessibility")
private fun keepTouchesFromParents(view: MapView) {
    view.setOnTouchListener { v, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.parent?.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.parent?.requestDisallowInterceptTouchEvent(false)
        }
        false
    }
}

/** Forwards lifecycle events to a [MapView] once each, in order, however they arrive. */
private class MapViewDriver(private val view: MapView) {
    private var created = false
    private var started = false
    private var resumed = false
    private var destroyed = false

    fun on(event: Lifecycle.Event) {
        if (destroyed) return
        when (event) {
            Lifecycle.Event.ON_CREATE -> create()
            Lifecycle.Event.ON_START -> {
                create()
                if (!started) { view.onStart(); started = true }
            }
            Lifecycle.Event.ON_RESUME -> if (!resumed) { view.onResume(); resumed = true }
            Lifecycle.Event.ON_PAUSE -> if (resumed) { view.onPause(); resumed = false }
            Lifecycle.Event.ON_STOP -> if (started) { view.onStop(); started = false }
            Lifecycle.Event.ON_DESTROY -> destroy()
            else -> {}
        }
    }

    private fun create() {
        if (!created) { view.onCreate(null); created = true }
    }

    fun destroy() {
        if (destroyed) return
        if (resumed) { view.onPause(); resumed = false }
        if (started) { view.onStop(); started = false }
        if (created) view.onDestroy()
        destroyed = true
    }
}

@Composable
private fun MapLoader(colors: MapcnColors) {
    val transition = rememberInfiniteTransition(label = "mapcn-loader")
    Box(Modifier.fillMaxSize().background(colors.muted), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { i ->
                val a by transition.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        tween(500),
                        RepeatMode.Reverse,
                        initialStartOffset = StartOffset(i * 160),
                    ),
                    label = "dot$i",
                )
                Box(
                    Modifier
                        .size(8.dp)
                        .alpha(a)
                        .background(colors.mutedForeground, CircleShape),
                )
            }
        }
    }
}
