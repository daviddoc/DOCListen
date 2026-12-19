package com.example.player

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.data.model.SleepTimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.sqrt

data class SleepTimerState(
    val mode: SleepTimerMode = SleepTimerMode.OFF,
    val configuredMinutes: Int = 30,
    val remainingSeconds: Int = 0,
    val shakeToResetEnabled: Boolean = true,
    val lastShakeResetAt: Long = 0L
) {
    val isActive: Boolean get() = mode != SleepTimerMode.OFF
}

class SleepTimerController(
    context: Context,
    private val scope: CoroutineScope,
    private val onVolumeScale: (Float) -> Unit,
    private val onTimerExpired: () -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var countdownJob: Job? = null
    private var lastShakeTimeMs: Long = 0L
    private var isSensorRegistered = false

    fun setShakeEnabled(enabled: Boolean) {
        _state.update { it.copy(shakeToResetEnabled = enabled) }
        if (_state.value.isActive) {
            if (enabled) registerShakeSensor() else unregisterShakeSensor()
        }
    }

    fun startMinutes(minutes: Int) {
        val safeMin = minutes.coerceIn(1, 240)
        countdownJob?.cancel()
        onVolumeScale(1.0f)
        _state.update {
            it.copy(
                mode = SleepTimerMode.MINUTES,
                configuredMinutes = safeMin,
                remainingSeconds = safeMin * 60
            )
        }
        if (_state.value.shakeToResetEnabled) registerShakeSensor()
        startCountdownLoop()
    }

    fun startEndOfItem() {
        countdownJob?.cancel()
        onVolumeScale(1.0f)
        unregisterShakeSensor()
        _state.update {
            it.copy(
                mode = SleepTimerMode.END_OF_ITEM,
                remainingSeconds = 0
            )
        }
    }

    fun extendMinutes(extraMinutes: Int = 10) {
        val cur = _state.value
        if (cur.mode != SleepTimerMode.MINUTES) return
        onVolumeScale(1.0f)
        _state.update { it.copy(remainingSeconds = it.remainingSeconds + extraMinutes * 60) }
    }

    fun cancel() {
        countdownJob?.cancel()
        countdownJob = null
        unregisterShakeSensor()
        onVolumeScale(1.0f)
        _state.update { it.copy(mode = SleepTimerMode.OFF, remainingSeconds = 0) }
    }

    fun onItemEnded(): Boolean {
        if (_state.value.mode == SleepTimerMode.END_OF_ITEM) {
            cancel()
            onTimerExpired()
            return true
        }
        return false
    }

    private fun startCountdownLoop() {
        countdownJob = scope.launch {
            while (_state.value.mode == SleepTimerMode.MINUTES && _state.value.remainingSeconds > 0) {
                delay(1000L)
                val next = (_state.value.remainingSeconds - 1).coerceAtLeast(0)
                _state.update { it.copy(remainingSeconds = next) }
                // Smooth 10-second fade-out before pausing
                if (next in 1..10) {
                    onVolumeScale((next / 10f).coerceIn(0.1f, 1.0f))
                }
                if (next == 0) {
                    cancel()
                    onTimerExpired()
                    break
                }
            }
        }
    }

    private fun registerShakeSensor() {
        if (isSensorRegistered || accelerometer == null) return
        sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        isSensorRegistered = true
    }

    private fun unregisterShakeSensor() {
        if (!isSensorRegistered) return
        sensorManager?.unregisterListener(this)
        isSensorRegistered = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || _state.value.mode != SleepTimerMode.MINUTES) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val gForce = sqrt((x * x + y * y + z * z).toDouble()) / SensorManager.GRAVITY_EARTH
        val now = System.currentTimeMillis()
        if (gForce > 2.15 && now - lastShakeTimeMs > 2000L) {
            lastShakeTimeMs = now
            onVolumeScale(1.0f)
            _state.update {
                it.copy(
                    remainingSeconds = it.configuredMinutes * 60,
                    lastShakeResetAt = now
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
