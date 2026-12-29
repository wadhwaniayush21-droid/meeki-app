package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.nfc.NfcAdapter
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.core.PermissionSnapshot
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class ResolvedLocation(
    val lat: Double,
    val lon: Double,
    val accuracyMeters: Float?,
    val timeMillis: Long
)

object PermissionHelper {

    fun requiredBluetoothPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    fun hasBluetoothPermissions(context: Context): Boolean {
        return requiredBluetoothPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasBluetoothScanPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun hasPhoneStatePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasCallLogPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasPreciseLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasLocationPermission(context: Context): Boolean {
        return hasPreciseLocationPermission(context) || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isBluetoothHardwareAvailable(context: Context): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter != null
    }

    fun isBluetoothEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter?.isEnabled == true
    }

    fun hasDndPolicyAccess(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun isNfcSupported(context: Context): Boolean {
        return try {
            NfcAdapter.getDefaultAdapter(context) != null
        } catch (_: Exception) {
            false
        }
    }

    fun isNfcEnabled(context: Context): Boolean {
        return try {
            NfcAdapter.getDefaultAdapter(context)?.isEnabled == true
        } catch (_: Exception) {
            false
        }
    }

    fun snapshot(context: Context): PermissionSnapshot = PermissionSnapshot(
        bluetoothGranted = hasBluetoothPermissions(context),
        notificationsGranted = hasNotificationPermission(context),
        batteryUnrestricted = isBatteryOptimizationIgnored(context),
        notificationListenerGranted = isNotificationListenerEnabled(context),
        phoneStateGranted = hasPhoneStatePermission(context),
        callLogGranted = hasCallLogPermission(context),
        contactsGranted = hasContactsPermission(context),
        locationGranted = hasLocationPermission(context),
        preciseLocationGranted = hasPreciseLocationPermission(context),
        dndPolicyGranted = hasDndPolicyAccess(context)
    )

    fun openBatteryOptimizationSettings(context: Context) {
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(directIntent)
        } catch (_: Exception) {
            try {
                context.startActivity(fallbackIntent)
            } catch (_: Exception) {
                openAppSettings(context)
            }
        }
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            openAppSettings(context)
        }
    }

    fun openBluetoothSettings(context: Context) {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            openAppSettings(context)
        }
    }

    fun openDndPolicySettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            openAppSettings(context)
        }
    }

    fun openNfcSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NFC_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            openAppSettings(context)
        }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // No handler available
        }
    }

    /**
     * Fetches a fresh single location fix (High Accuracy when Precise Location is granted,
     * Balanced otherwise) with a bounded timeout, falling back to the best-scored cached fix.
     */
    @SuppressLint("MissingPermission")
    suspend fun getAccurateLocation(context: Context, timeoutMs: Long = 5_000L): ResolvedLocation? {
        if (!hasLocationPermission(context)) return null
        val fused = try {
            LocationServices.getFusedLocationProviderClient(context)
        } catch (_: Exception) {
            null
        }
        val fresh = if (fused != null) {
            val priority = if (hasPreciseLocationPermission(context)) {
                Priority.PRIORITY_HIGH_ACCURACY
            } else {
                Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }
            withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val cts = CancellationTokenSource()
                    cont.invokeOnCancellation { cts.cancel() }
                    try {
                        fused.getCurrentLocation(priority, cts.token)
                            .addOnSuccessListener { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                            .addOnFailureListener {
                                if (cont.isActive) cont.resume(null)
                            }
                    } catch (_: SecurityException) {
                        if (cont.isActive) cont.resume(null)
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else null

        if (fresh != null) {
            return ResolvedLocation(
                lat = fresh.latitude,
                lon = fresh.longitude,
                accuracyMeters = if (fresh.hasAccuracy()) fresh.accuracy else null,
                timeMillis = fresh.time.takeIf { it > 0L } ?: System.currentTimeMillis()
            )
        }

        val fusedLast = if (fused != null) {
            withTimeoutOrNull(1_200L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    try {
                        fused.lastLocation
                            .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                            .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else null

        return getBestLastKnownLocationWithMeta(context, fusedLast)
    }

    /**
     * Scores all available cached fixes (Fused + GPS + Network + Passive):
     * prefers fresh fixes (< 2 min old) and breaks ties by lowest accuracy error in meters.
     */
    @SuppressLint("MissingPermission")
    fun getBestLastKnownLocationWithMeta(
        context: Context,
        extraCandidate: Location? = null
    ): ResolvedLocation? {
        if (!hasLocationPermission(context)) return null
        val candidates = mutableListOf<Location>()
        if (extraCandidate != null) candidates.add(extraCandidate)

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm != null) {
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            for (provider in providers) {
                try {
                    val loc = lm.getLastKnownLocation(provider)
                    if (loc != null) candidates.add(loc)
                } catch (_: SecurityException) {
                    return null
                } catch (_: Exception) {
                    // Continue checking other providers
                }
            }
        }
        if (candidates.isEmpty()) return null

        val now = System.currentTimeMillis()
        val twoMinutesMs = 2L * 60L * 1000L
        val best = candidates.minByOrNull { loc ->
            val ageMs = (now - loc.time).coerceAtLeast(0L)
            val isStale = loc.time <= 0L || ageMs > twoMinutesMs
            val accuracy = if (loc.hasAccuracy()) loc.accuracy else 5_000f
            // Heavily penalize stale fixes so a recent 15m fix always beats an old cell fix
            val stalenessPenalty = if (isStale) 100_000f + (ageMs / 60_000f) * 500f else 0f
            stalenessPenalty + accuracy
        } ?: return null

        return ResolvedLocation(
            lat = best.latitude,
            lon = best.longitude,
            accuracyMeters = if (best.hasAccuracy()) best.accuracy else null,
            timeMillis = best.time.takeIf { it > 0L } ?: now
        )
    }

    fun getBestLastKnownLocation(context: Context): Pair<Double, Double>? {
        val loc = getBestLastKnownLocationWithMeta(context) ?: return null
        return loc.lat to loc.lon
    }
}
