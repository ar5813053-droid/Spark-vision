package com.feathertech.sparkvision.core.sensors

import android.content.Context
import android.hardware.SensorManager

class SensorController(context: Context) {
    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    val orientationTracker = OrientationTracker(sensorManager)

    val isGyroscopeAvailable: Boolean
        get() = orientationTracker.isAvailable

    fun start() = orientationTracker.start()
    fun stop() = orientationTracker.stop()
    fun recenter() = orientationTracker.recenter()
}
