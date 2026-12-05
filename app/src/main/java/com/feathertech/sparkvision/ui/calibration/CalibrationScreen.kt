package com.feathertech.sparkvision.ui.calibration

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.feathertech.sparkvision.SparkVisionApp
import com.feathertech.sparkvision.common.model.CalibrationSettings
import com.feathertech.sparkvision.ui.components.GlassPanel
import com.feathertech.sparkvision.ui.theme.SparkBlue
import com.feathertech.sparkvision.ui.theme.SparkSilver
import kotlinx.coroutines.launch

@Composable
fun CalibrationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as SparkVisionApp
    val repo = app.calibrationRepository
    val saved by repo.settingsFlow.collectAsState(initial = CalibrationSettings.DEFAULT)
    val scope = rememberCoroutineScope()

    var ipd by remember(saved) { mutableFloatStateOf(saved.ipdOffset) }
    var horizontal by remember(saved) { mutableFloatStateOf(saved.horizontalAlign) }
    var vertical by remember(saved) { mutableFloatStateOf(saved.verticalAlign) }
    var distance by remember(saved) { mutableFloatStateOf(saved.virtualDistance) }
    var scale by remember(saved) { mutableFloatStateOf(saved.imageScale) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = SparkSilver)
            }
            Text(
                "Calibration",
                style = MaterialTheme.typography.headlineMedium,
                color = SparkSilver
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "Software offsets for VR Box alignment. These do not change physical lens spacing.",
            style = MaterialTheme.typography.bodyMedium,
            color = SparkSilver.copy(alpha = 0.6f)
        )

        Spacer(Modifier.height(24.dp))

        GlassPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                CalibrationSlider(
                    label = "IPD Offset",
                    value = ipd,
                    range = -0.15f..0.15f,
                    display = String.format("%.3f", ipd),
                    onChange = { ipd = it }
                )
                CalibrationSlider(
                    label = "Horizontal Alignment",
                    value = horizontal,
                    range = -0.2f..0.2f,
                    display = String.format("%.3f", horizontal),
                    onChange = { horizontal = it }
                )
                CalibrationSlider(
                    label = "Vertical Alignment",
                    value = vertical,
                    range = -0.2f..0.2f,
                    display = String.format("%.3f", vertical),
                    onChange = { vertical = it }
                )
                CalibrationSlider(
                    label = "Virtual Object Distance (m)",
                    value = distance,
                    range = 0.5f..10f,
                    display = String.format("%.1f m", distance),
                    onChange = { distance = it }
                )
                CalibrationSlider(
                    label = "Image Scale",
                    value = scale,
                    range = 0.7f..1.5f,
                    display = String.format("%.2f×", scale),
                    onChange = { scale = it }
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = {
                scope.launch {
                    repo.save(
                        CalibrationSettings(
                            ipdOffset = ipd,
                            horizontalAlign = horizontal,
                            verticalAlign = vertical,
                            virtualDistance = distance,
                            imageScale = scale
                        )
                    )
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = SparkBlue),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Calibration")
        }

        TextButton(
            onClick = {
                scope.launch {
                    repo.reset()
                    val d = CalibrationSettings.DEFAULT
                    ipd = d.ipdOffset
                    horizontal = d.horizontalAlign
                    vertical = d.verticalAlign
                    distance = d.virtualDistance
                    scale = d.imageScale
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Reset to Defaults", color = SparkSilver.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun CalibrationSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = SparkSilver)
            Text(display, style = MaterialTheme.typography.labelLarge, color = SparkBlue)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = SparkBlue,
                activeTrackColor = SparkBlue,
                inactiveTrackColor = SparkSilver.copy(alpha = 0.2f)
            )
        )
    }
}
