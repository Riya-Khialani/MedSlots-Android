package com.medslots.app.ui.patient

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.medslots.app.R
import com.medslots.app.models.Doctor
import com.medslots.app.services.FirestoreService
import kotlinx.coroutines.*
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.ScaleBarOverlay
import org.osmdroid.views.overlay.compass.CompassOverlay

class NearbyDoctorsMapActivity : AppCompatActivity() {
    private lateinit var mapView: MapView
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val firestoreService = FirestoreService()
    private var userLat = 19.0760  // default: Mumbai
    private var userLng = 72.8777

    companion object {
        private const val LOCATION_PERMISSION_CODE = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // OSMDroid config
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = packageName

        setContentView(R.layout.activity_nearby_doctors_map)
        overridePendingTransition(android.R.anim.slide_in_left, android.R.anim.slide_out_right)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        mapView = findViewById(R.id.mapView)
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setMultiTouchControls(true) // Pinch-to-zoom gesture
        mapView.controller.setZoom(12.0)

        // Add scale bar
        val scaleBar = ScaleBarOverlay(mapView)
        scaleBar.setAlignBottom(true)
        mapView.overlays.add(scaleBar)

        // Add compass overlay
        try {
            val compass = CompassOverlay(this, mapView)
            compass.enableCompass()
            mapView.overlays.add(compass)
        } catch (_: Exception) {}

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<ImageView>(R.id.btnMyLocation).setOnClickListener { centerOnUser() }

        // Request location permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), LOCATION_PERMISSION_CODE)
        } else {
            getUserLocation()
        }

        loadDoctorsOnMap()
    }

    private fun getUserLocation() {
        try {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    if (location != null) {
                        userLat = location.latitude
                        userLng = location.longitude
                        centerOnUser()
                        findViewById<TextView>(R.id.tvMapInfo).text =
                            "📍 Your location found • Showing nearby doctors"
                    } else {
                        centerOnUser()
                        findViewById<TextView>(R.id.tvMapInfo).text =
                            "📍 Using default location • Enable GPS for accuracy"
                    }
                }
            }
        } catch (_: Exception) {
            centerOnUser()
        }
    }

    private fun centerOnUser() {
        val userPoint = GeoPoint(userLat, userLng)
        mapView.controller.animateTo(userPoint)
        mapView.controller.setZoom(13.0)

        // Add user marker
        val existingUserMarker = mapView.overlays.filterIsInstance<Marker>().find { it.id == "user_marker" }
        if (existingUserMarker != null) mapView.overlays.remove(existingUserMarker)

        val userMarker = Marker(mapView)
        userMarker.id = "user_marker"
        userMarker.position = userPoint
        userMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        userMarker.title = "📍 You are here"
        userMarker.snippet = "Your current location"
        mapView.overlays.add(userMarker)
        mapView.invalidate()
    }

    private fun loadDoctorsOnMap() {
        CoroutineScope(Dispatchers.IO).launch {
            var doctors = try {
                withTimeoutOrNull(8000) { firestoreService.getAllDoctors() } ?: emptyList()
            } catch (_: Exception) { emptyList() }

            // Use fallback if empty
            if (doctors.isEmpty()) {
                doctors = getFallbackDoctors()
            }

            withContext(Dispatchers.Main) {
                for (doctor in doctors) {
                    if (doctor.latitude == 0.0 && doctor.longitude == 0.0) continue

                    val marker = Marker(mapView)
                    marker.position = GeoPoint(doctor.latitude, doctor.longitude)
                    marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    marker.title = doctor.fullName
                    marker.snippet = "${doctor.specialization} • ${doctor.clinicName}\n📞 ${doctor.contactNo}"
                    marker.subDescription = "Tap to view & book"

                    marker.setOnMarkerClickListener { m, _ ->
                        m.showInfoWindow()
                        true
                    }

                    mapView.overlays.add(marker)
                }
                mapView.invalidate()

                val count = doctors.count { it.latitude != 0.0 || it.longitude != 0.0 }
                findViewById<TextView>(R.id.tvMapInfo).text =
                    "📍 Showing $count doctors on map • Pinch to zoom"
            }
        }
    }

    private fun getFallbackDoctors(): List<Doctor> {
        val today = Doctor.todayStr()
        return listOf(
            Doctor(fullName = "Dr. Anika Sharma", specialization = "General Physician",
                clinicName = "City Care Hospital", contactNo = "+91 9876543210",
                location = "Mumbai", latitude = 19.0760, longitude = 72.8777,
                availability = mutableMapOf(today to "9:00 AM - 1:00 PM")),
            Doctor(fullName = "Dr. Rajesh Patel", specialization = "Cardiologist",
                clinicName = "LifeLine Medical Center", contactNo = "+91 9876543211",
                location = "Delhi", latitude = 28.6139, longitude = 77.2090,
                availability = mutableMapOf(today to "10:00 AM - 3:00 PM")),
            Doctor(fullName = "Dr. Priya Reddy", specialization = "Dermatologist",
                clinicName = "Apollo Clinic", contactNo = "+91 9876543212",
                location = "Bangalore", latitude = 12.9716, longitude = 77.5946,
                availability = mutableMapOf(today to "2:00 PM - 6:00 PM")),
            Doctor(fullName = "Dr. Suresh Kumar", specialization = "Orthopedic Surgeon",
                clinicName = "Medanta Hospital", contactNo = "+91 9876543213",
                location = "Hyderabad", latitude = 17.3850, longitude = 78.4867,
                availability = mutableMapOf(today to "8:00 AM - 12:00 PM")),
            Doctor(fullName = "Dr. Meera Iyer", specialization = "Pediatrician",
                clinicName = "Fortis Health Center", contactNo = "+91 9876543214",
                location = "Chennai", latitude = 13.0827, longitude = 80.2707,
                availability = mutableMapOf(today to "11:00 AM - 5:00 PM"))
        )
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_CODE && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            getUserLocation()
        }
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(android.R.anim.slide_in_left, android.R.anim.slide_out_right)
    }
}
