package com.feathertech.sparkvision.core.sensors

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Gyroscope-based orientation tracker producing a rotation matrix / quaternion
 * suitable for head-tracked rendering. Phase 1 is rotation-only (no 6DoF position).
 */
class OrientationTracker(
    private val sensorManager: SensorManager
) : SensorEventListener {

    private val gyroscope: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val rotationVector: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    /** Current orientation as a 4-element quaternion [x, y, z, w] */
    @Volatile
    var quaternion: FloatArray = floatArrayOf(0f, 0f, 0f, 1f)
        private set

    /** 4x4 column-major rotation matrix for OpenGL */
    @Volatile
    var rotationMatrix: FloatArray = FloatArray(16).also {
        // Identity
        it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f
    }
        private set

    private var lastTimestampNs: Long = 0L
    private var useRotationVector = rotationVector != null

    val isAvailable: Boolean
        get() = gyroscope != null || rotationVector != null

    fun start() {
        if (useRotationVector && rotationVector != null) {
            sensorManager.registerListener(
                this,
                rotationVector,
                SensorManager.SENSOR_DELAY_GAME
            )
        } else if (gyroscope != null) {
            sensorManager.registerListener(
                this,
                gyroscope,
                SensorManager.SENSOR_DELAY_GAME
            )
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        lastTimestampNs = 0L
    }

    /** Reset orientation to identity (recenter). */
    fun recenter() {
        quaternion = floatArrayOf(0f, 0f, 0f, 1f)
        rotationMatrix = FloatArray(16).also {
            it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f
        }
        lastTimestampNs = 0L
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                // Prefer rotation vector when available — more stable
                val q = FloatArray(4)
                SensorManager.getQuaternionFromVector(q, event.values)
                // Android returns [w, x, y, z]; we store [x, y, z, w]
                quaternion = floatArrayOf(q[1], q[2], q[3], q[0])
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            }
            Sensor.TYPE_GYROSCOPE -> {
                integrateGyroscope(event)
            }
        }
    }

    private fun integrateGyroscope(event: SensorEvent) {
        if (lastTimestampNs == 0L) {
            lastTimestampNs = event.timestamp
            return
        }
        val dt = (event.timestamp - lastTimestampNs) * 1e-9f
        lastTimestampNs = event.timestamp

        // Angular velocity in rad/s
        var ax = event.values[0]
        var ay = event.values[1]
        var az = event.values[2]
        val omegaMagnitude = sqrt(ax * ax + ay * ay + az * az)

        // Normalize axis
        if (omegaMagnitude > 1e-5f) {
            ax /= omegaMagnitude
            ay /= omegaMagnitude
            az /= omegaMagnitude
        }

        val thetaOverTwo = omegaMagnitude * dt / 2.0f
        val sinTheta = sin(thetaOverTwo)
        val cosTheta = cos(thetaOverTwo)

        val dq = floatArrayOf(
            sinTheta * ax,
            sinTheta * ay,
            sinTheta * az,
            cosTheta
        )

        // q = dq * q
        val qx = quaternion[0]
        val qy = quaternion[1]
        val qz = quaternion[2]
        val qw = quaternion[3]

        quaternion = floatArrayOf(
            dq[3] * qx + dq[0] * qw + dq[1] * qz - dq[2] * qy,
            dq[3] * qy - dq[0] * qz + dq[1] * qw + dq[2] * qx,
            dq[3] * qz + dq[0] * qy - dq[1] * qx + dq[2] * qw,
            dq[3] * qw - dq[0] * qx - dq[1] * qy - dq[2] * qz
        )
        normalizeQuaternion()
        quaternionToMatrix()
    }

    private fun normalizeQuaternion() {
        val x = quaternion[0]
        val y = quaternion[1]
        val z = quaternion[2]
        val w = quaternion[3]
        val n = sqrt(x * x + y * y + z * z + w * w)
        if (n > 1e-6f) {
            quaternion[0] = x / n
            quaternion[1] = y / n
            quaternion[2] = z / n
            quaternion[3] = w / n
        }
    }

    private fun quaternionToMatrix() {
        val x = quaternion[0]
        val y = quaternion[1]
        val z = quaternion[2]
        val w = quaternion[3]

        val xx = x * x
        val yy = y * y
        val zz = z * z
        val xy = x * y
        val xz = x * z
        val yz = y * z
        val wx = w * x
        val wy = w * y
        val wz = w * z

        val m = rotationMatrix
        m[0] = 1f - 2f * (yy + zz)
        m[1] = 2f * (xy + wz)
        m[2] = 2f * (xz - wy)
        m[3] = 0f

        m[4] = 2f * (xy - wz)
        m[5] = 1f - 2f * (xx + zz)
        m[6] = 2f * (yz + wx)
        m[7] = 0f

        m[8] = 2f * (xz + wy)
        m[9] = 2f * (yz - wx)
        m[10] = 1f - 2f * (xx + yy)
        m[11] = 0f

        m[12] = 0f
        m[13] = 0f
        m[14] = 0f
        m[15] = 1f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op for Phase 1
    }
}
