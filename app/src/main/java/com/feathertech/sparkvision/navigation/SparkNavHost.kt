package com.feathertech.sparkvision.navigation

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.feathertech.sparkvision.ui.calibration.CalibrationScreen
import com.feathertech.sparkvision.ui.dashboard.DashboardScreen
import com.feathertech.sparkvision.ui.spatial.SpatialActivity

object Routes {
    const val DASHBOARD = "dashboard"
    const val CALIBRATION = "calibration"
}

@Composable
fun SparkNavHost() {
    val navController = rememberNavController()
    val context = LocalContext.current

    NavHost(navController = navController, startDestination = Routes.DASHBOARD) {
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                onStartImmersive = {
                    context.startActivity(Intent(context, SpatialActivity::class.java))
                },
                onCalibration = { navController.navigate(Routes.CALIBRATION) }
            )
        }
        composable(Routes.CALIBRATION) {
            CalibrationScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
