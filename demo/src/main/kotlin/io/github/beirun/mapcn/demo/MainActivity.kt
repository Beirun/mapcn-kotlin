package io.github.beirun.mapcn.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.beirun.mapcn.CameraOptions
import io.github.beirun.mapcn.ClusterClick
import io.github.beirun.mapcn.ControlPosition
import io.github.beirun.mapcn.LngLat
import io.github.beirun.mapcn.Map
import io.github.beirun.mapcn.MapClusterLayer
import io.github.beirun.mapcn.MapControls
import io.github.beirun.mapcn.MapMarker
import io.github.beirun.mapcn.MapPopup
import io.github.beirun.mapcn.MapRoute
import io.github.beirun.mapcn.MapTheme
import io.github.beirun.mapcn.MarkerContent
import io.github.beirun.mapcn.MarkerLabel
import io.github.beirun.mapcn.MarkerPopup
import io.github.beirun.mapcn.MarkerTooltip
import io.github.beirun.mapcn.PointClick
import io.github.beirun.mapcn.ViewState
import io.github.beirun.mapcn.rememberMapHandle
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import kotlin.random.Random

// A custom basemap from https://github.com/Beirun/openstreetmap-style
private const val ROADMAP_LIGHT =
    "https://raw.githubusercontent.com/Beirun/openstreetmap-style/main/styles/roadmap-light.json"
private const val ROADMAP_DARK =
    "https://raw.githubusercontent.com/Beirun/openstreetmap-style/main/styles/roadmap-dark.json"

private data class City(val name: String, val note: String, val lng: Double, val lat: Double)

private val cities = listOf(
    City("New York", "The Big Apple", -74.006, 40.7128),
    City("London", "On the Thames", -0.1276, 51.5072),
    City("Tokyo", "Largest metro area on earth", 139.6917, 35.6895),
    City("Cape Town", "Beneath Table Mountain", 18.4241, -33.9249),
    City("Sydney", "Harbour city", 151.2093, -33.8688),
)

/** A few hundred scattered points, so the cluster demo has something to group. */
private fun samplePoints(): FeatureCollection {
    val random = Random(42)
    val hubs = listOf(-122.4 to 37.8, -74.0 to 40.7, -87.6 to 41.9, -95.4 to 29.8, -118.2 to 34.0)
    val features = (0 until 600).map { i ->
        val (hx, hy) = hubs[i % hubs.size]
        val lng = hx + (random.nextDouble() - 0.5) * 3.0
        val lat = hy + (random.nextDouble() - 0.5) * 2.0
        Feature.fromGeometry(Point.fromLngLat(lng, lat)).apply {
            addStringProperty("name", "Spot #$i")
        }
    }
    return FeatureCollection.fromFeatures(features)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@Composable
private fun App() {
    var dark by remember { mutableStateOf(false) }
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    val bg = if (dark) Color(0xFF09090B) else Color(0xFFFAFAFA)
    val fg = if (dark) Color(0xFFFAFAFA) else Color(0xFF0A0A0A)
    val muted = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)

    MaterialTheme(colorScheme = scheme) {
        Column(
            Modifier
                .background(bg)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(Modifier.padding(top = 24.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    Text(
                        if (dark) "Light mode" else "Dark mode",
                        color = fg,
                        modifier = Modifier
                            .border(1.dp, muted, RoundedCornerShape(8.dp))
                            .clickable { dark = !dark }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Text("mapcn-kotlin", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = fg)
                Text("Map components for Compose, built on MapLibre. No API key.", color = muted)
            }

            Section("Basic map", "Zoom, compass and locate controls. Tap anywhere to read the coordinates.", dark) {
                BasicDemo(dark)
            }
            Section("Markers", "Tap a pin for a popup. Hold it for a tooltip. The blue pin is draggable.", dark) {
                MarkerDemo(dark)
            }
            Section("Camera handle", "A MapHandle moves the camera from outside the map.", dark) {
                CameraDemo(dark)
            }
            Section("Route", "A dashed line with start and end markers.", dark) {
                RouteDemo(dark)
            }
            Section("Clusters", "600 points grouped by density. Tap a bubble to zoom in, or a point to inspect it.", dark) {
                ClusterDemo(dark)
            }
            Section("Custom style", "Any MapLibre style works. This one is a road-map look from the openstreetmap-style repo, and it follows the theme button.", dark) {
                CustomStyleDemo(dark)
            }
            Box(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Section(title: String, text: String, dark: Boolean, content: @Composable () -> Unit) {
    val fg = if (dark) Color(0xFFFAFAFA) else Color(0xFF0A0A0A)
    val muted = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = fg)
        Text(text, color = muted, fontSize = 14.sp)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun frameModifier(dark: Boolean) = Modifier
    .fillMaxWidth()
    .height(400.dp)

@Composable
private fun BasicDemo(dark: Boolean) {
    var clicked by remember { mutableStateOf<LngLat?>(null) }
    var view by remember { mutableStateOf<ViewState?>(null) }
    Map(
        modifier = frameModifier(dark),
        theme = if (dark) MapTheme.Dark else MapTheme.Light,
        center = LngLat(-74.006, 40.7128),
        zoom = 10.5,
        onClick = { clicked = it },
        onMoveEnd = { view = it },
    ) {
        MapControls(
            position = ControlPosition.BottomRight,
            showZoom = true,
            showCompass = true,
            showLocate = true,
        )
        view?.let { v ->
            Text(
                "%.4f, %.4f · z%.1f".format(v.center.lng, v.center.lat, v.zoom),
                fontSize = 12.sp,
                color = Color(0xFF71717A),
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
            )
        }
        clicked?.let { p ->
            MapPopup(
                longitude = p.lng,
                latitude = p.lat,
                closeOnClick = true,
                closeButton = true,
                onClose = { clicked = null },
            ) {
                Text("You clicked here", fontWeight = FontWeight.SemiBold)
                Text("%.4f, %.4f".format(p.lng, p.lat), color = Color(0xFF71717A), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun MarkerDemo(dark: Boolean) {
    var dragged by remember { mutableStateOf<LngLat?>(null) }
    Map(
        modifier = frameModifier(dark),
        theme = if (dark) MapTheme.Dark else MapTheme.Light,
        center = LngLat(-74.006, 40.7128),
        zoom = 11.5,
    ) {
        MapControls(showCompass = true)
        cities.take(2).forEach { city ->
            MapMarker(city.lng, city.lat) {
                MarkerContent()
                MarkerTooltip { Text(city.name, fontSize = 12.sp) }
                MarkerPopup {
                    Text(city.name, fontWeight = FontWeight.SemiBold)
                    Text(city.note, fontSize = 13.sp)
                }
                MarkerLabel(city.name)
            }
        }
        val pin = dragged ?: LngLat(-74.02, 40.70)
        MapMarker(
            pin.lng,
            pin.lat,
            draggable = true,
            onDragEnd = { dragged = it },
        ) {
            MarkerContent {
                Box(
                    Modifier
                        .size(24.dp)
                        .background(Color(0xFF3B82F6), CircleShape)
                        .border(3.dp, Color.White, CircleShape),
                )
            }
            MarkerTooltip { Text("Drag me") }
        }
    }
}

@Composable
private fun CameraDemo(dark: Boolean) {
    val handle = rememberMapHandle()
    Map(
        modifier = frameModifier(dark),
        handle = handle,
        theme = if (dark) MapTheme.Dark else MapTheme.Light,
        center = LngLat(-74.006, 40.7128),
        zoom = 9.0,
    ) {
        MapControls(showCompass = true)
        MapMarker(-74.006, 40.7128) { MarkerContent() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RowOfButtons(
            listOf(
                "Fly to Tokyo" to { handle.flyTo(LngLat(139.6917, 35.6895), CameraOptions(zoom = 10.0)) },
                "Ease to London" to { handle.easeTo(LngLat(-0.1276, 51.5072), CameraOptions(zoom = 10.0)) },
                "Fit US" to {
                    handle.fitBounds(LngLat(-125.0, 24.0), LngLat(-66.0, 50.0), paddingDp = 24)
                },
            ),
        )
        RowOfButtons(
            listOf(
                "Zoom in" to { handle.zoomIn() },
                "Zoom out" to { handle.zoomOut() },
                "Reset north" to { handle.resetNorth() },
            ),
        )
    }
}

@Composable
private fun RouteDemo(dark: Boolean) {
    val points = listOf(
        LngLat(-74.006, 40.7128),
        LngLat(-74.0, 40.72),
        LngLat(-73.985, 40.735),
        LngLat(-73.97, 40.75),
        LngLat(-73.95, 40.76),
    )
    Map(
        modifier = frameModifier(dark),
        theme = if (dark) MapTheme.Dark else MapTheme.Light,
        center = LngLat(-73.978, 40.736),
        zoom = 11.5,
    ) {
        MapControls(showCompass = true)
        MapRoute(coordinates = points, dashArray = listOf(2f, 2f))
        MapMarker(points.first().lng, points.first().lat) {
            MarkerContent()
            MarkerTooltip { Text("Start") }
        }
        MapMarker(points.last().lng, points.last().lat) {
            MarkerContent {
                Box(
                    Modifier
                        .size(18.dp)
                        .background(Color(0xFF22C55E), CircleShape)
                        .border(2.dp, Color.White, CircleShape),
                )
            }
            MarkerTooltip { Text("End") }
        }
    }
}

@Composable
private fun ClusterDemo(dark: Boolean) {
    val data = remember { samplePoints() }
    var selected by remember { mutableStateOf<PointClick?>(null) }
    var cluster by remember { mutableStateOf<ClusterClick?>(null) }
    Map(
        modifier = frameModifier(dark),
        theme = if (dark) MapTheme.Dark else MapTheme.Light,
        center = LngLat(-98.0, 39.0),
        zoom = 3.5,
    ) {
        MapControls(showCompass = true)
        MapClusterLayer(
            data = data,
            onPointClick = {
                selected = it
                cluster = null
            },
            onClusterClick = {
                cluster = it
                selected = null
            },
        )
        selected?.let { p ->
            MapPopup(
                longitude = p.position.lng,
                latitude = p.position.lat,
                closeOnClick = true,
                closeButton = true,
                onClose = { selected = null },
            ) {
                Text(p.feature.getStringProperty("name").orEmpty(), fontWeight = FontWeight.SemiBold)
                Text("Tap a point to see it here.", fontSize = 12.sp, color = Color(0xFF71717A))
            }
        }
    }
    cluster?.let {
        Text("Cluster of ${it.count} points at %.2f, %.2f".format(it.position.lng, it.position.lat), fontSize = 12.sp)
    }
}

@Composable
private fun CustomStyleDemo(dark: Boolean) {
    Map(
        modifier = frameModifier(dark),
        theme = if (dark) MapTheme.Dark else MapTheme.Light,
        lightStyle = ROADMAP_LIGHT,
        darkStyle = ROADMAP_DARK,
        center = LngLat(-0.1246, 51.5007),
        zoom = 13.5,
    ) {
        MapControls(showCompass = true)
        MapMarker(-0.1246, 51.5007) {
            MarkerContent()
            MarkerTooltip { Text("Big Ben") }
        }
    }
}

@Composable
private fun RowOfButtons(buttons: List<Pair<String, () -> Unit>>) {
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        buttons.forEach { (label, action) ->
            Text(
                label,
                fontSize = 13.sp,
                color = Color(0xFF3B82F6),
                modifier = Modifier
                    .border(1.dp, Color(0xFF3B82F6), RoundedCornerShape(8.dp))
                    .clickable(onClick = action)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}
