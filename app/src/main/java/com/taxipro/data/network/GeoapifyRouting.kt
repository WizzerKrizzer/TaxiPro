package com.taxipro.data.network

import android.content.Context
import java.util.Locale

data class GeoapifyRoutePoint(
    val lat: Double,
    val lng: Double,
    val label: String,
)

suspend fun resolveGeoapifyRoutePoint(
    context: Context,
    api: GeoapifyApi,
    input: String,
    apiKey: String,
    language: String,
    bias: String? = null,
): GeoapifyRoutePoint? {
    val trimmed = input.trim()
    if (trimmed.isBlank()) return null

    parseLatLng(trimmed)?.let { (lat, lng) ->
        val formatted = runCatching {
            GeoapifyRequestCache.cachedReverseGeocode(
                context = context,
                api = api,
                lat = lat,
                lng = lng,
                apiKey = apiKey,
                language = language,
            ).results.firstOrNull()?.formatted
        }.getOrNull().orEmpty()

        return GeoapifyRoutePoint(lat, lng, formatted.ifBlank { trimmed })
    }

    val place = GeoapifyRequestCache.cachedGeocode(
        context = context,
        api = api,
        text = trimmed,
        apiKey = apiKey,
        language = language,
        bias = bias,
    ).results.firstOrNull() ?: return null

    return GeoapifyRoutePoint(
        lat = place.lat,
        lng = place.lon,
        label = place.formatted.ifBlank { trimmed },
    )
}

fun geoapifyWaypoints(points: List<GeoapifyRoutePoint>): String =
    points.joinToString("|") { point ->
        "%.7f,%.7f".format(Locale.US, point.lat, point.lng)
    }

fun GeoapifyRouteFeature.routeLatLngPairs(): List<Pair<Double, Double>> =
    geometry.coordinates
        .flatMap { line ->
            line.mapNotNull { coordinate ->
                if (coordinate.size >= 2) coordinate[1] to coordinate[0] else null
            }
        }

fun routePointsJson(points: List<Pair<Double, Double>>): String =
    points.joinToString(",", "[", "]") { (lat, lng) -> "[$lat,$lng]" }

fun parseLatLng(value: String): Pair<Double, Double>? {
    val parts = value.split(",").map { it.trim() }
    if (parts.size != 2) return null
    val lat = parts[0].toDoubleOrNull() ?: return null
    val lng = parts[1].toDoubleOrNull() ?: return null
    if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
    return lat to lng
}
