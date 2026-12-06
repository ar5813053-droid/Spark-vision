package com.feathertech.sparkvision.ui.dashboard

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.feathertech.sparkvision.ui.components.GlassPanel
import com.feathertech.sparkvision.ui.theme.SparkAccent
import com.feathertech.sparkvision.ui.theme.SparkBlack
import com.feathertech.sparkvision.ui.theme.SparkBlue
import com.feathertech.sparkvision.ui.theme.SparkError
import com.feathertech.sparkvision.ui.theme.SparkSilver
import com.feathertech.sparkvision.ui.theme.SparkSuccess

@Composable
fun DashboardScreen(
    onStartImmersiveCamerax: () -> Unit,
    onStartImmersiveArCore: () -> Unit,
    onCalibration: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var showPermissionRationale by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        showPermissionRationale = !granted
    }

    val sensorManager = remember {
        context.getSystemService(android.content.Context.SENSOR_SERVICE) as SensorManager
    }
    val gyroAvailable = remember {
        sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null ||
            sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(48.dp))

        Text(
            text = "Spark Vision",
            style = MaterialTheme.typography.displayLarge,
            color = SparkSilver,
            fontWeight = FontWeight.Light
        )
        Text(
            text = "By FeatherTech",
            style = MaterialTheme.typography.labelSmall,
            color = SparkBlue
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Phase 1 — Camera & Stereo Foundation",
            style = MaterialTheme.typography.bodyMedium,
            color = SparkSilver.copy(alpha = 0.6f)
        )

        Spacer(Modifier.height(40.dp))

        GlassPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusRow(
                    label = "Camera permission",
                    ok = hasCameraPermission,
                    detail = if (hasCameraPermission) "Granted" else "Required"
                )
                StatusRow(
                    label = "Gyroscope / rotation",
                    ok = gyroAvailable,
                    detail = if (gyroAvailable) "Available" else "Missing"
                )
                StatusRow(
                    label = "OpenGL ES 3.0",
                    ok = true,
                    detail = "Required (checked at runtime)"
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        if (!hasCameraPermission) {
            Button(
                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                colors = ButtonDefaults.buttonColors(containerColor = SparkBlue),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text("Grant Camera Permission")
            }
            if (showPermissionRationale) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Camera access is required for live passthrough. No recording or microphone is used.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SparkError
                )
            }
        } else {
            Button(
                onClick = onStartImmersiveCamerax,
                colors = ButtonDefaults.buttonColors(containerColor = SparkBlue),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text("Phase 1 · CameraX Immersive")
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onStartImmersiveArCore,
                colors = ButtonDefaults.buttonColors(containerColor = SparkAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text("Phase 2.0 · ARCore PoC")
            }
        }

        Spacer(Modifier.height(12.dp))

        TextButton(onClick = onCalibration, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Settings, contentDescription = null, tint = SparkAccent)
            Spacer(Modifier.size(8.dp))
            Text("Calibration", color = SparkAccent)
        }

        Spacer(Modifier.height(32.dp))

        GlassPanel(modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = SparkBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("About", style = MaterialTheme.typography.titleLarge, color = SparkSilver)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Phase 1 (CameraX): verified stereo passthrough. " +
                        "Phase 2.0 (ARCore): camera owned by ARCore; same side-by-side layout. " +
                        "No world anchors or 6DoF cube yet. Requires Google Play Services for AR.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SparkSilver.copy(alpha = 0.75f)
                )
            }
        }

        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean, detail: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SparkSilver.copy(alpha = 0.8f))
        Text(
            detail,
            style = MaterialTheme.typography.labelLarge,
            color = if (ok) SparkSuccess else SparkError
        )
    }
}
