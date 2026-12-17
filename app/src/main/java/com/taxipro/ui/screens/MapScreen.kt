package com.taxipro.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.Priority
import com.taxipro.ui.viewmodel.TrackingViewModel

@Composable
fun MapScreen(vm: TrackingViewModel) {
    val tc = LocalThemeColors.current
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var myLat by remember { mutableStateOf(0.0) }
    var myLng by remember { mutableStateOf(0.0) }
    var locationReady by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
            .setMinUpdateDistanceMeters(5f)
            .build()
        val callback = object : com.google.android.gms.location.LocationCallback() {
            override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                result.lastLocation?.let {
                    myLat = it.latitude
                    myLng = it.longitude
                }
            }
        }
        try {
            fusedClient.requestLocationUpdates(request, callback, android.os.Looper.getMainLooper())
        } catch (_: SecurityException) {
        }
        onDispose { fusedClient.removeLocationUpdates(callback) }
    }

    val displayLat = if (state.currentLat != 0.0) state.currentLat else myLat
    val displayLng = if (state.currentLng != 0.0) state.currentLng else myLng

    LaunchedEffect(displayLat, displayLng) {
        if (displayLat != 0.0 && displayLng != 0.0) locationReady = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MapLibreRouteMap(
            modifier = Modifier.fillMaxSize(),
            routes = listOf(state.routePoints).filter { it.size >= 2 },
            routeColors = listOf(Color(0xFF2196F3)),
            markers = if (displayLat != 0.0 && displayLng != 0.0) {
                listOf(MapLibreMarkerPoint(displayLat, displayLng, Color.Red))
            } else {
                emptyList()
            },
            fallbackCenter = if (displayLat != 0.0 && displayLng != 0.0) {
                displayLat to displayLng
            } else {
                42.698 to 23.322
            },
            fallbackZoom = 17.0,
        )

        if (!locationReady) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tc.background),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircularProgressIndicator(color = tc.accent)
                    Text(
                        text = "Getting your location...",
                        color = tc.muted,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}
