package com.taxipro.ui.screens

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.taxipro.BuildConfig
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property.LINE_CAP_ROUND
import org.maplibre.android.style.layers.Property.LINE_JOIN_ROUND
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

data class MapLibreMarkerPoint(
    val lat: Double,
    val lng: Double,
    val color: Color,
    val radius: Float = 7f,
)

data class MapLibrePolygonShape(
    val points: List<Pair<Double, Double>>,
    val fillColor: Color,
    val strokeColor: Color = fillColor,
    val fillOpacity: Float = 0.25f,
    val strokeOpacity: Float = 1f,
    val strokeWidth: Float = 3f,
)

@Composable
fun MapLibreRouteMap(
    modifier: Modifier = Modifier,
    routes: List<List<Pair<Double, Double>>> = emptyList(),
    polygons: List<MapLibrePolygonShape> = emptyList(),
    routeColors: List<Color> = listOf(Color(0xFF4A9EFF)),
    markers: List<MapLibreMarkerPoint> = emptyList(),
    fallbackCenter: Pair<Double, Double> = 42.698 to 23.322,
    fallbackZoom: Double = 12.0,
    onMapClick: ((lat: Double, lng: Double) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnMapClick by rememberUpdatedState(onMapClick)

    val styleUrl = remember(BuildConfig.GEOAPIFY_API_KEY) {
        "https://maps.geoapify.com/v1/styles/osm-bright/style.json?apiKey=${BuildConfig.GEOAPIFY_API_KEY}"
    }
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(Bundle()) }
    }

    var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var hasCenteredCamera by remember { mutableStateOf(false) }
    var lastCameraKey by remember { mutableStateOf<Any?>(null) }
    val addedLayerIds = remember { mutableStateListOf<String>() }
    val addedSourceIds = remember { mutableStateListOf<String>() }

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView, styleUrl) {
        mapView.getMapAsync { map ->
            if (mapInstance == null) {
                map.addOnMapClickListener { point ->
                    val handler = currentOnMapClick
                    if (handler != null) {
                        handler.invoke(point.latitude, point.longitude)
                        true
                    } else {
                        false
                    }
                }
                mapInstance = map
            }
            map.setStyle(styleUrl) { style ->
                addedLayerIds.clear()
                addedSourceIds.clear()
                loadedStyle = style
            }
        }
    }

    LaunchedEffect(
        mapInstance,
        loadedStyle,
        routes,
        polygons,
        routeColors,
        markers,
        fallbackCenter,
        fallbackZoom,
    ) {
        val map = mapInstance ?: return@LaunchedEffect
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        // Remove previously added overlay layers first, then their sources
        addedLayerIds.forEach { layerId -> style.removeLayer(layerId) }
        addedLayerIds.clear()
        addedSourceIds.forEach { sourceId -> style.removeSource(sourceId) }
        addedSourceIds.clear()

        val visiblePoints = routes.flatten() + polygons.flatMap { it.points } + markers.map { it.lat to it.lng }
        val cameraKey = listOf(routes, polygons, markers, fallbackCenter, fallbackZoom)
        val shouldCenterCamera = if (currentOnMapClick != null) {
            !hasCenteredCamera
        } else {
            !hasCenteredCamera || lastCameraKey != cameraKey
        }
        if (shouldCenterCamera) {
            val center = visiblePoints.takeIf { it.isNotEmpty() }?.let { pts ->
                pts.map { it.first }.average() to pts.map { it.second }.average()
            } ?: fallbackCenter
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(center.first, center.second))
                .zoom(if (visiblePoints.size > 1) 13.0 else fallbackZoom)
                .build()
            hasCenteredCamera = true
            lastCameraKey = cameraKey
        }

        val colors = routeColors.ifEmpty { listOf(Color(0xFF4A9EFF)) }
        routes.forEachIndexed { index, route ->
            val sourceId = "taxipro-route-source-$index"
            val layerId = "taxipro-route-layer-$index"
            val line = route.map { (lat, lng) -> Point.fromLngLat(lng, lat) }
            if (line.size >= 2) {
                style.addSource(GeoJsonSource(sourceId, Feature.fromGeometry(LineString.fromLngLats(line))))
                addedSourceIds.add(sourceId)
                style.addLayer(
                    LineLayer(layerId, sourceId).withProperties(
                        lineColor(colors[index % colors.size].toArgb()),
                        lineWidth(if (index == 0) 7f else 5f),
                        lineCap(LINE_CAP_ROUND),
                        lineJoin(LINE_JOIN_ROUND),
                    )
                )
                addedLayerIds.add(layerId)
            }
        }

        polygons.forEachIndexed { index, polygon ->
            val polygonSourceId = "taxipro-polygon-source-$index"
            val fillLayerId = "taxipro-polygon-fill-layer-$index"
            val strokeSourceId = "taxipro-polygon-stroke-source-$index"
            val strokeLayerId = "taxipro-polygon-stroke-layer-$index"
            val ring = polygon.points.map { (lat, lng) -> Point.fromLngLat(lng, lat) }
            if (ring.size >= 3) {
                val closedRing = if (ring.first() == ring.last()) ring else ring + ring.first()
                style.addSource(
                    GeoJsonSource(
                        polygonSourceId,
                        Feature.fromGeometry(Polygon.fromLngLats(listOf(closedRing)))
                    )
                )
                addedSourceIds.add(polygonSourceId)
                style.addLayer(
                    FillLayer(fillLayerId, polygonSourceId).withProperties(
                        fillColor(polygon.fillColor.toArgb()),
                        fillOpacity(polygon.fillOpacity),
                    )
                )
                addedLayerIds.add(fillLayerId)

                style.addSource(
                    GeoJsonSource(
                        strokeSourceId,
                        Feature.fromGeometry(LineString.fromLngLats(closedRing))
                    )
                )
                addedSourceIds.add(strokeSourceId)
                style.addLayer(
                    LineLayer(strokeLayerId, strokeSourceId).withProperties(
                        lineColor(polygon.strokeColor.toArgb()),
                        lineOpacity(polygon.strokeOpacity),
                        lineWidth(polygon.strokeWidth),
                        lineCap(LINE_CAP_ROUND),
                        lineJoin(LINE_JOIN_ROUND),
                    )
                )
                addedLayerIds.add(strokeLayerId)
            }
        }

        markers.forEachIndexed { index, marker ->
            val sourceId = "taxipro-marker-source-$index"
            val layerId = "taxipro-marker-layer-$index"
            style.addSource(
                GeoJsonSource(
                    sourceId,
                    FeatureCollection.fromFeature(
                        Feature.fromGeometry(Point.fromLngLat(marker.lng, marker.lat))
                    )
                )
            )
            addedSourceIds.add(sourceId)
            style.addLayer(
                CircleLayer(layerId, sourceId).withProperties(
                    circleColor(marker.color.toArgb()),
                    circleRadius(marker.radius),
                    circleStrokeColor(Color.White.toArgb()),
                    circleStrokeWidth(2f),
                )
            )
            addedLayerIds.add(layerId)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { mapView },
    )
}
