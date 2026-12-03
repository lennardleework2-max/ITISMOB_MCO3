package com.trashtotreasure.app.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import java.util.Locale

/**
 * Address <-> map point using Android's Geocoder (needs internet, no API key).
 * The calls block, so run them off the main thread.
 */
object Geocoding {

    private fun geocoder(context: Context) = Geocoder(context, Locale.ENGLISH)

    @Suppress("DEPRECATION") // the async version is API 33+ only; we call this on a background thread
    fun reverse(context: Context, lat: Double, lng: Double): Address? = try {
        if (Geocoder.isPresent()) geocoder(context).getFromLocation(lat, lng, 1)?.firstOrNull() else null
    } catch (e: Exception) {
        null
    }

    /** Typed address -> best match in the Philippines, or null. */
    @Suppress("DEPRECATION")
    fun forward(context: Context, text: String): Address? = try {
        if (!Geocoder.isPresent()) null
        else geocoder(context).getFromLocationName(
            "$text, Philippines", 1,
            4.5, 116.0, 21.5, 127.0 // bounding box around the Philippines
        )?.firstOrNull()
    } catch (e: Exception) {
        null
    }

    /** One-line address for display. */
    fun line(address: Address): String =
        address.getAddressLine(0)
            ?: listOfNotNull(address.thoroughfare, address.subLocality, address.locality, address.adminArea)
                .joinToString(", ")

    /** Service area for a geocoded address (null = outside). */
    fun areaOf(address: Address?, lat: Double?, lng: Double?): ServiceArea.Area? =
        if (address == null) ServiceArea.areaFor(lat, lng, emptyList())
        else ServiceArea.areaFor(
            address.latitude.takeIf { address.hasLatitude() } ?: lat,
            address.longitude.takeIf { address.hasLongitude() } ?: lng,
            listOf(address.subLocality, address.subAdminArea, address.adminArea, address.getAddressLine(0)),
            locality = address.locality
        )
}
