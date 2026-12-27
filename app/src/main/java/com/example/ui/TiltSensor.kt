package com.example.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * شتاب‌سنج گوشی برای پس‌زمینه‌ی موازی (parallax).
 * فقط وقتی اپ جلوی صفحه است فعال می‌شود تا باتری مصرف نشود.
 */
object TiltSensor : SensorEventListener {
    var offsetX by mutableStateOf(0f)
        private set
    var offsetY by mutableStateOf(0f)
        private set

    private var manager: SensorManager? = null

    fun start(context: Context) {
        if (manager != null) return
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        manager = sm
        sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() {
        manager?.unregisterListener(this)
        manager = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val ax = (event.values[0] / 9.8f).coerceIn(-1f, 1f)
        val ay = (event.values[1] / 9.8f).coerceIn(-1f, 1f)
        // هموارسازی تا حرکت نرم باشد
        offsetX = offsetX * 0.88f + ax * 0.12f
        offsetY = offsetY * 0.88f + ay * 0.12f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
