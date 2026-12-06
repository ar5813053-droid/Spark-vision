package com.feathertech.sparkvision.navigation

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
                onStartImmersiveCamerax = {
                    context.startActivity(SpatialActivity.intentCamerax(context))
                },
                onStartImmersiveArCore = {
                    context.startActivity(SpatialActivity.intentArCore(context))
                },
                onCalibration = { navController.navigate(Routes.CALIBRATION) }
            )
        }
        composable(Routes.CALIBRATION) {
            CalibrationScreen(onBack = { navController.popBackStack() })
        }
    }
}
