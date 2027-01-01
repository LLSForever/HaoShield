package com.haoshield.ui.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.haoshield.domain.sky.SkyPlace
import com.haoshield.domain.sky.SkyClock
import java.time.ZoneId

/**
 * A coarse place for sunrise and sunset. Uses a last-known location only when that permission
 * is already granted. Never asks. Otherwise the timezone's representative place, Brisbane for
 * Australia/Brisbane.
 */
fun readSkyPlace(context: Context): SkyPlace {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    if (fine || coarse) {
        val manager = context.getSystemService(LocationManager::class.java)
        val location = manager?.getProviders(true)?.firstNotNullOfOrNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }
        if (location != null) return SkyPlace(location.latitude, location.longitude)
    }
    return SkyClock.placeForZone(ZoneId.systemDefault().id)
}
