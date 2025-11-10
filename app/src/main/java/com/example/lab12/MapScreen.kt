package com.example.lab12

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun MapScreen() {
    val context = LocalContext.current
    val activity = context as ComponentActivity

    // Coordenada por defecto: Arequipa
    val defaultLocation = LatLng(-16.432106, -71.519682)

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLocation, 12f)
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var userLocation by remember { mutableStateOf<Location?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
        if (granted) {
            getLastKnownLocationAndCenter(context, cameraPositionState) { location ->
                userLocation = location
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            getLastKnownLocationAndCenter(context, cameraPositionState) { location ->
                userLocation = location
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(isMyLocationEnabled = hasLocationPermission)
        ) {
            if (userLocation == null) {
                Marker(
                    state = rememberMarkerState(position = defaultLocation),
                    title = "Cargando ubicación...",
                    snippet = "Arequipa, Perú"
                )
            }

            userLocation?.let { loc ->
                val userLatLng = LatLng(loc.latitude, loc.longitude)
                Marker(
                    state = rememberMarkerState(position = userLatLng),
                    title = "Tu ubicación actual"
                )
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun getLastKnownLocationAndCenter(
    context: android.content.Context,
    cameraPositionState: CameraPositionState,
    callback: (Location?) -> Unit
) {
    val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    val locationRequest = com.google.android.gms.location.LocationRequest.Builder(
        com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
        2000L
    ).setMaxUpdates(1).build()

    try {
        fusedClient.requestLocationUpdates(
            locationRequest,
            object : com.google.android.gms.location.LocationCallback() {
                override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                    val location = result.lastLocation
                    if (location != null) {
                        val latLng = LatLng(location.latitude, location.longitude)
                        CoroutineScope(Dispatchers.Main).launch {
                            cameraPositionState.animate(
                                CameraUpdateFactory.newLatLngZoom(latLng, 16f)
                            )
                        }
                        callback(location)
                        fusedClient.removeLocationUpdates(this)
                    }
                }
            },
            context.mainLooper
        )
    } catch (ex: SecurityException) {
        callback(null)
    }
}
