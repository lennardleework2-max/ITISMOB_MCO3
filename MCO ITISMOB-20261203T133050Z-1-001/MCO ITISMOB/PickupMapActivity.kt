package com.trashtotreasure.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.material.button.MaterialButton
import com.trashtotreasure.app.data.Geocoding
import com.trashtotreasure.app.data.ServiceArea
import java.util.concurrent.Executors

/**
 * Pick the pickup point on a Google Map: "Use my location" (Fused Location), drag the pin
 * or tap the map. The pin is reverse-geocoded to an address and checked against the
 * service area. Start it with PickupMapActivity.PickLocation (see SchedulePickupActivity).
 */
class PickupMapActivity : AppCompatActivity(), OnMapReadyCallback {

    /** What this screen returns. */
    data class PickedLocation(val address: String, val lat: Double, val lng: Double, val area: String)

    private var map: GoogleMap? = null
    private var marker: Marker? = null
    private lateinit var fused: FusedLocationProviderClient
    private val geocodeExecutor = Executors.newSingleThreadExecutor()
    private var geocodeToken = 0

    private var pinned: LatLng = DEFAULT_POINT
    private var pinnedAddress: String? = null
    private var pinnedArea: ServiceArea.Area? = null

    private lateinit var addressText: TextView
    private lateinit var areaText: TextView
    private lateinit var useButton: MaterialButton
    private lateinit var locateButton: View

    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.any { it }) {
                enableMyLocationLayer()
                goToMyLocation()
            } else {
                toast("Location permission denied. Drag the pin to your address instead.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pickup_map)
        setupTopBar("Pickup location")

        fused = LocationServices.getFusedLocationProviderClient(this)
        addressText = findViewById(R.id.tvAddress)
        areaText = findViewById(R.id.tvArea)
        useButton = findViewById(R.id.btnUseAddress)
        locateButton = findViewById(R.id.btnMyLocation)

        val lat = savedInstanceState?.getDouble(STATE_LAT) ?: intent.getDoubleExtra(EXTRA_LAT, Double.NaN)
        val lng = savedInstanceState?.getDouble(STATE_LNG) ?: intent.getDoubleExtra(EXTRA_LNG, Double.NaN)
        if (!lat.isNaN() && !lng.isNaN()) pinned = LatLng(lat, lng)

        locateButton.setOnClickListener { onUseMyLocation() }
        useButton.setOnClickListener { returnResult() }
        useButton.isEnabled = false

        (supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment).getMapAsync(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putDouble(STATE_LAT, pinned.latitude)
        outState.putDouble(STATE_LNG, pinned.longitude)
    }

    override fun onDestroy() {
        super.onDestroy()
        geocodeExecutor.shutdownNow()
    }

    override fun onMapReady(googleMap: GoogleMap) {
        map = googleMap
        googleMap.uiSettings.isZoomControlsEnabled = true
        googleMap.uiSettings.isMyLocationButtonEnabled = false // we have our own button
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(pinned, 16f))
        marker = googleMap.addMarker(
            MarkerOptions().position(pinned).draggable(true).title("Pickup here")
        )
        googleMap.setOnMarkerDragListener(object : GoogleMap.OnMarkerDragListener {
            override fun onMarkerDragStart(m: Marker) {
                addressText.text = "Move the pin to your door…"
                useButton.isEnabled = false
            }
            override fun onMarkerDrag(m: Marker) {}
            override fun onMarkerDragEnd(m: Marker) = onPinMoved(m.position, moveCamera = false)
        })
        googleMap.setOnMapClickListener { point -> onPinMoved(point, moveCamera = true) }

        if (hasLocationPermission()) enableMyLocationLayer()
        onPinMoved(pinned, moveCamera = false)
    }

    private fun onPinMoved(point: LatLng, moveCamera: Boolean) {
        pinned = point
        marker?.position = point
        if (moveCamera) map?.animateCamera(CameraUpdateFactory.newLatLng(point))
        addressText.text = "Finding the address…"
        areaText.visibility = View.GONE
        useButton.isEnabled = false

        val token = ++geocodeToken
        val app = applicationContext
        geocodeExecutor.execute {
            val address = Geocoding.reverse(app, point.latitude, point.longitude)
            runOnUiThread {
                // Ignore old answers if the pin moved again in the meantime
                if (token == geocodeToken && !isFinishing) showAddress(point, address)
            }
        }
    }

    private fun showAddress(point: LatLng, address: Address?) {
        val text = address?.let { Geocoding.line(it) }
            ?: String.format("%.5f, %.5f (address not found)", point.latitude, point.longitude)
        val area = Geocoding.areaOf(address, point.latitude, point.longitude)
        pinnedAddress = text
        pinnedArea = area

        addressText.text = text
        areaText.visibility = View.VISIBLE
        if (area != null) {
            areaText.text = "✓ Inside our service area (${area.label})"
            areaText.setTextColor(color(R.color.primary))
            useButton.isEnabled = true
        } else {
            areaText.text = "Sorry, we only pick up in ${ServiceArea.DESCRIPTION}."
            areaText.setTextColor(color(R.color.error))
            useButton.isEnabled = false
        }
    }

    // ---------- my location ----------

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun onUseMyLocation() {
        if (hasLocationPermission()) goToMyLocation()
        else locationPermission.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    @SuppressLint("MissingPermission") // only called after hasLocationPermission()
    private fun enableMyLocationLayer() {
        if (hasLocationPermission()) map?.isMyLocationEnabled = true
    }

    @SuppressLint("MissingPermission")
    private fun goToMyLocation() {
        if (!hasLocationPermission()) return
        locateButton.isEnabled = false
        addressText.text = "Finding your location…"
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, CancellationTokenSource().token)
            .addOnSuccessListener { location ->
                locateButton.isEnabled = true
                if (location == null) {
                    toast("Couldn't get your location. Turn on Location (GPS) and try again.")
                    onPinMoved(pinned, moveCamera = false)
                    return@addOnSuccessListener
                }
                val point = LatLng(location.latitude, location.longitude)
                map?.animateCamera(CameraUpdateFactory.newLatLngZoom(point, 17f))
                onPinMoved(point, moveCamera = false)
            }
            .addOnFailureListener {
                locateButton.isEnabled = true
                toast("Couldn't get your location")
                onPinMoved(pinned, moveCamera = false)
            }
    }

    private fun returnResult() {
        val address = pinnedAddress ?: return
        val area = pinnedArea ?: return
        setResult(
            Activity.RESULT_OK, Intent()
                .putExtra(EXTRA_ADDRESS, address)
                .putExtra(EXTRA_LAT, pinned.latitude)
                .putExtra(EXTRA_LNG, pinned.longitude)
                .putExtra(EXTRA_AREA, area.label)
        )
        finish()
    }

    /** launch(lastPoint or null) -> PickedLocation, or null if the user went back. */
    class PickLocation : ActivityResultContract<LatLng?, PickedLocation?>() {
        override fun createIntent(context: Context, input: LatLng?): Intent =
            Intent(context, PickupMapActivity::class.java).apply {
                if (input != null) {
                    putExtra(EXTRA_LAT, input.latitude)
                    putExtra(EXTRA_LNG, input.longitude)
                }
            }

        override fun parseResult(resultCode: Int, intent: Intent?): PickedLocation? {
            if (resultCode != Activity.RESULT_OK || intent == null) return null
            return PickedLocation(
                address = intent.getStringExtra(EXTRA_ADDRESS) ?: return null,
                lat = intent.getDoubleExtra(EXTRA_LAT, 0.0),
                lng = intent.getDoubleExtra(EXTRA_LNG, 0.0),
                area = intent.getStringExtra(EXTRA_AREA) ?: ""
            )
        }
    }

    companion object {
        private const val EXTRA_LAT = "lat"
        private const val EXTRA_LNG = "lng"
        private const val EXTRA_ADDRESS = "address"
        private const val EXTRA_AREA = "area"
        private const val STATE_LAT = "state_lat"
        private const val STATE_LNG = "state_lng"

        /** DLSU Taft, Manila: where the map opens when we know nothing else. */
        val DEFAULT_POINT = LatLng(14.5649, 120.9932)
    }
}
