package com.feathertech.sparkvision.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.feathertech.sparkvision.common.model.CalibrationSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "spark_calibration")

class CalibrationRepository(private val context: Context) {

    private object Keys {
        val IPD = floatPreferencesKey("ipd_offset")
        val HORIZONTAL = floatPreferencesKey("horizontal_align")
        val VERTICAL = floatPreferencesKey("vertical_align")
        val DISTANCE = floatPreferencesKey("virtual_distance")
        val SCALE = floatPreferencesKey("image_scale")
    }

    val settingsFlow: Flow<CalibrationSettings> = context.dataStore.data.map { prefs ->
        CalibrationSettings(
            ipdOffset = prefs[Keys.IPD] ?: CalibrationSettings.DEFAULT.ipdOffset,
            horizontalAlign = prefs[Keys.HORIZONTAL] ?: CalibrationSettings.DEFAULT.horizontalAlign,
            verticalAlign = prefs[Keys.VERTICAL] ?: CalibrationSettings.DEFAULT.verticalAlign,
            virtualDistance = prefs[Keys.DISTANCE] ?: CalibrationSettings.DEFAULT.virtualDistance,
            imageScale = prefs[Keys.SCALE] ?: CalibrationSettings.DEFAULT.imageScale
        )
    }

    suspend fun save(settings: CalibrationSettings) {
        val clamped = CalibrationSettings.clamp(settings)
        context.dataStore.edit { prefs ->
            prefs[Keys.IPD] = clamped.ipdOffset
            prefs[Keys.HORIZONTAL] = clamped.horizontalAlign
            prefs[Keys.VERTICAL] = clamped.verticalAlign
            prefs[Keys.DISTANCE] = clamped.virtualDistance
            prefs[Keys.SCALE] = clamped.imageScale
        }
    }

    suspend fun reset() {
        save(CalibrationSettings.DEFAULT)
    }
}
