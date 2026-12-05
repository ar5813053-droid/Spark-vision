package com.feathertech.sparkvision

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.feathertech.sparkvision.navigation.SparkNavHost
import com.feathertech.sparkvision.ui.theme.SparkVisionTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            SparkVisionTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SparkNavHost()
                }
            }
        }
    }
}
