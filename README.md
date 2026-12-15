# mapcn-kotlin

Map components for Jetpack Compose on Android, modeled on [mapcn](https://mapcn.dev). The library wraps [MapLibre Native](https://maplibre.org) and uses the free CARTO basemaps, so there is no API key. The map follows the system light and dark mode on its own.

## Modules

- `mapcn`: the library, published as `io.github.beirun.mapcn`.
- `demo`: a sample app showing every component.

## Install

Copy the `mapcn` module into your project, or include it as a Gradle subproject:

```kotlin
implementation(project(":mapcn"))
```

## Example

```kotlin
Map(
    modifier = Modifier.fillMaxSize(),
    center = LngLat(-74.006, 40.7128),
    zoom = 11.0,
) {
    MapControls(showZoom = true, showCompass = true)
    MapMarker(-74.006, 40.7128) {
        MarkerContent()
        MarkerTooltip { Text("New York") }
        MarkerPopup {
            Text("New York City")
            Text("Population: 8.3M")
        }
    }
}
```

## Components

| Component | What it does |
| --- | --- |
| `Map` | The map. Parameters: `center`, `zoom`, `pitch`, `bearing`, `theme`, `handle`, `lightStyle`, `darkStyle`, `colors`, `onLoad`, `onClick`, `onMoveEnd`. |
| `MapControls` | Zoom, compass and locate buttons in any corner. |
| `MapMarker` | A point on the map, optionally `draggable` with `onDragEnd`. |
| `MarkerContent` | The marker's look. A blue dot when left empty. |
| `MarkerPopup` / `MarkerTooltip` / `MarkerLabel` | A tap card, a hold label, and always-on text. |
| `MapPopup` | A popup at a coordinate, open while composed. |
| `MapRoute` | A line through `List<LngLat>`, with color, width, opacity and dashes. |
| `MapClusterLayer` | Clusters a GeoJSON point collection, zooms in on tap. |
| `MapHandle` / `rememberMapHandle` / `LocalMapHandle` | Move the camera from code: `flyTo`, `easeTo`, `jumpTo`, `fitBounds`, `zoomIn`, `zoomOut`, `resetNorth`. |

Marker content is ordinary Compose UI, so it can hold state, buttons and your own components.

To drive the camera from outside the map, make a handle and pass it in:

```kotlin
val handle = rememberMapHandle()
Map(handle = handle, center = LngLat(139.69, 35.69), zoom = 10.0) { }
handle.flyTo(LngLat(-74.006, 40.7128), CameraOptions(zoom = 11.0))
```

Calls made before the map is ready run as soon as it is.

## Theming

Pass `theme = MapTheme.Light` or `MapTheme.Dark` to force a scheme. Leave it unset and the map follows the system dark mode. Colors for controls and popups come from `MapcnColors`, matching the `--mapcn-*` variables in mapcn. Override a field with `copy` and pass it as `colors`. Pass `lightStyle` and `darkStyle` to swap in your own MapLibre style URLs.

## How it works

`Map` hosts a MapLibre `MapView` in an `AndroidView`. Markers and popups are Compose nodes laid over the map: each frame they ask the map for the screen position of its coordinate, so Compose handles all their content. Routes and clusters are GeoJSON sources and layers in the map style, and they are re-added whenever the style reloads on a theme change.

The locate button calls `onLocate`. It does not request location permission itself, because that belongs to your app.

## Run the demo

```sh
./gradlew :demo:installDebug
```

Needs JDK 17, the Android SDK with platform 36, and a connected phone or emulator.

## Release build

```sh
./gradlew :demo:assembleRelease
```

R8 runs in release builds. `mapcn/consumer-rules.pro` keeps MapLibre's classes.

## Limits

- Tested by building debug and release APKs only. Not yet run on a device.
- MapLibre and the basemaps load over the network, so the first paint needs a connection.
- `center`, `zoom`, `pitch` and `bearing` on `Map` set the starting view only. Use a `MapHandle` afterwards.
- MapLibre Native has no globe projection, so there is no globe demo.
