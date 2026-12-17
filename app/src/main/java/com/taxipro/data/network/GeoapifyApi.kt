package com.taxipro.data.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

data class GeoapifyRouteResponse(
    val features: List<GeoapifyRouteFeature> = emptyList(),
)

data class GeoapifyRouteFeature(
    val properties: GeoapifyRouteProperties = GeoapifyRouteProperties(),
    val geometry: GeoapifyRouteGeometry = GeoapifyRouteGeometry(),
)

data class GeoapifyRouteProperties(
    val distance: Double = 0.0,
    val time: Double = 0.0,
    val legs: List<GeoapifyRouteLeg> = emptyList(),
)

data class GeoapifyRouteLeg(
    val distance: Double = 0.0,
    val time: Double = 0.0,
)

data class GeoapifyRouteGeometry(
    val type: String = "",
    val coordinates: List<List<List<Double>>> = emptyList(),
)

data class GeoapifyGeocodeResponse(
    val results: List<GeoapifyPlace> = emptyList(),
)

data class GeoapifyPlace(
    val formatted: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val place_id: String = "",
)

interface GeoapifyApi {
    @GET("v1/routing")
    suspend fun route(
        @Query("waypoints") waypoints: String,
        @Query("mode") mode: String = "drive",
        @Query("type") type: String = "balanced",
        @Query("traffic") traffic: String = "approximated",
        @Query("apiKey") apiKey: String,
        @Query("lang") language: String = "bg",
    ): GeoapifyRouteResponse

    @GET("v1/geocode/search")
    suspend fun geocode(
        @Query("text") text: String,
        @Query("format") format: String = "json",
        @Query("apiKey") apiKey: String,
        @Query("lang") language: String = "bg",
        @Query("filter") filter: String? = null,
        @Query("bias") bias: String? = null,
        @Query("limit") limit: Int = 1,
    ): GeoapifyGeocodeResponse

    @GET("v1/geocode/reverse")
    suspend fun reverseGeocode(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("format") format: String = "json",
        @Query("apiKey") apiKey: String,
        @Query("lang") language: String = "bg",
    ): GeoapifyGeocodeResponse

    @GET("v1/geocode/autocomplete")
    suspend fun autocomplete(
        @Query("text") text: String,
        @Query("format") format: String = "json",
        @Query("apiKey") apiKey: String,
        @Query("lang") language: String = "bg",
        @Query("filter") filter: String? = null,
        @Query("bias") bias: String? = null,
        @Query("limit") limit: Int = 5,
    ): GeoapifyGeocodeResponse

    companion object {
        private const val BASE_URL = "https://api.geoapify.com/"

        fun create(): GeoapifyApi = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GeoapifyApi::class.java)
    }
}
