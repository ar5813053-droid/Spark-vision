package com.feathertech.sparkvision

import android.app.Application
import com.feathertech.sparkvision.core.settings.CalibrationRepository

class SparkVisionApp : Application() {
    lateinit var calibrationRepository: CalibrationRepository
        private set

    override fun onCreate() {
        super.onCreate()
        calibrationRepository = CalibrationRepository(this)
    }
}
