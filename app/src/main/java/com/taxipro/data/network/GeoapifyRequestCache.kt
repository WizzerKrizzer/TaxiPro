package com.taxipro.data.network

import android.content.Context
import com.google.gson.Gson
import java.security.MessageDigest
import java.util.Locale

object GeoapifyRequestCache {
    private const val PREFS = "geoapify_request_cache"
    private const val AUTOCOMPLETE_TTL_MS = 7L * 24 * 60 * 60 * 1000
    private const val GEOCODE_TTL_MS = 30L * 24 * 60 * 60 * 1000
    private const val ROUTE_TTL_MS = 15L * 60 * 1000

    private val gson = Gson()

    suspend fun cachedAutocomplete(
        context: Context,
        api: GeoapifyApi,
        input: String,
        apiKey: String,
        language: String,
        bias: String?,
        limit: Int = 5,
    ): GeoapifyGeocodeResponse {
        val key = cacheKey("autocomplete", input.normalized(), language, bias.orEmpty(), limit.toString())
        return get(context, key, AUTOCOMPLETE_TTL_MS, GeoapifyGeocodeResponse::class.java)
            ?: api.autocomplete(
                text = input.trim(),
                apiKey = apiKey,
                language = language,
                filter = "countrycode:bg",
                bias = bias,
                limit = limit,
            ).also { put(context, key, it) }
    }

    suspend fun cachedGeocode(
        context: Context,
        api: GeoapifyApi,
        text: String,
        apiKey: String,
        language: String,
        bias: String? = null,
    ): GeoapifyGeocodeResponse {
        val key = cacheKey("geocode", text.normalized(), language, bias.orEmpty())
        return get(context, key, GEOCODE_TTL_MS, GeoapifyGeocodeResponse::class.java)
            ?: api.geocode(
                text = text.trim(),
                apiKey = apiKey,
                language = language,
                filter = "countrycode:bg",
                bias = bias,
                limit = 1,
            ).also { put(context, key, it) }
    }

    suspend fun cachedReverseGeocode(
        context: Context,
        api: GeoapifyApi,
        lat: Double,
        lng: Double,
        apiKey: String,
        language: String,
    ): GeoapifyGeocodeResponse {
        val point = "%.5f,%.5f".format(Locale.US, lat, lng)
        val key = cacheKey("reverse_geocode", point, language)
        return get(context, key, GEOCODE_TTL_MS, GeoapifyGeocodeResponse::class.java)
            ?: api.reverseGeocode(
                lat = lat,
                lon = lng,
                apiKey = apiKey,
                language = language,
            ).also { put(context, key, it) }
    }

    suspend fun cachedRoute(
        context: Context,
        api: GeoapifyApi,
        waypoints: String,
        apiKey: String,
        language: String,
        type: String = "balanced",
    ): GeoapifyRouteResponse {
        val key = cacheKey("route", waypoints, language, type)
        return get(context, key, ROUTE_TTL_MS, GeoapifyRouteResponse::class.java)
            ?: api.route(
                waypoints = waypoints,
                apiKey = apiKey,
                language = language,
                type = type,
            ).also { put(context, key, it) }
    }

    private fun <T> get(context: Context, key: String, ttlMs: Long, clazz: Class<T>): T? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val savedAt = prefs.getLong("$key:time", 0L)
        if (savedAt == 0L || System.currentTimeMillis() - savedAt > ttlMs) return null
        val json = prefs.getString("$key:data", null) ?: return null
        return runCatching { gson.fromJson(json, clazz) }.getOrNull()
    }

    private fun put(context: Context, key: String, value: Any) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong("$key:time", System.currentTimeMillis())
            .putString("$key:data", gson.toJson(value))
            .apply()
    }

    private fun cacheKey(vararg parts: String): String =
        sha256(parts.joinToString("|"))

    private fun String.normalized(): String =
        trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
