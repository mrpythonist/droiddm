package com.mrpythonist.droiddm.core.system

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * Battery-optimization guidance (Phase 7).
 *
 * Android and several manufacturers stop background work to save
 * battery, and a download service is exactly the kind of work they
 * stop. DroidDM does not request the battery-optimization exemption
 * itself — asking for it is restricted by Play policy and this app
 * has no background work that justifies it. Instead the Settings
 * screen shows the current state and opens the system battery
 * settings, where the user decides.
 *
 * The manufacturer notes are guidance, not guarantees: each vendor
 * changes these screens between releases, and the only behaviour
 * verified here is that the system settings intent opens. The
 * per-manufacturer battery matrix (real devices) is a Phase 7
 * item that stays unverified on this VM.
 */
object BatteryOptimization {

    /** True when the system already lets this app ignore battery optimizations. */
    fun isIgnoringOptimizations(context: Context): Boolean {
        val powerManager =
            context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** Opens the system battery-optimization settings list. */
    fun batterySettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    /**
     * A short note for manufacturers known to restrict background
     * work aggressively, or null when the manufacturer is not one of
     * them. Takes the manufacturer string explicitly so unit tests
     * drive it directly.
     */
    fun manufacturerGuidance(manufacturer: String): String? = when (
        manufacturer.trim().lowercase()
    ) {
        "samsung" ->
            "Samsung can pause background apps to save battery. In " +
                "Settings > Battery, allow DroidDM to run in the background."
        "xiaomi", "redmi", "poco" ->
            "Xiaomi's MIUI can stop background apps. In Settings > Apps, " +
                "allow DroidDM to start itself and remove its battery restrictions."
        "huawei", "honor" ->
            "Huawei can close background apps aggressively. In Settings > " +
                "Apps, set DroidDM to manage manually and allow it to run " +
                "in the background."
        "oppo", "realme", "oneplus" ->
            "Oppo, Realme and OnePlus can freeze background apps. In " +
                "Settings > Battery, allow DroidDM to run in the background."
        "vivo" ->
            "Vivo can stop background apps. In Settings > Battery, allow " +
                "DroidDM high background power use."
        "asus" ->
            "Asus can stop background apps. In Settings > Battery, set " +
                "DroidDM to not be optimised."
        else -> null
    }

    /** Guidance for this device's manufacturer. */
    fun currentManufacturerGuidance(): String? =
        manufacturerGuidance(Build.MANUFACTURER)
}
