package com.example.player

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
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
    val remainingItems: Int = 1,
    val shakeToResetEnabled: Boolean = true,
    val tactileWarningEnabled: Boolean = true,
    val lastShakeResetAt: Long = 0L
) {
    val isActive: Boolean get() = mode != SleepTimerMode.OFF
}

class SleepTimerController(
    private val context: Context,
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
        if (_state.value.isActive && _state.value.mode == SleepTimerMode.MINUTES) {
            if (enabled) registerShakeSensor() else unregisterShakeSensor()
        }
    }

    fun setTactileWarningEnabled(enabled: Boolean) {
        _state.update { it.copy(tactileWarningEnabled = enabled) }
    }

    fun startMinutes(minutes: Int) {
        val safeMin = minutes.coerceIn(1, 240)
        countdownJob?.cancel()
        onVolumeScale(1.0f)
        _state.update {
            it.copy(
                mode = SleepTimerMode.MINUTES,
                configuredMinutes = safeMin,
                remainingSeconds = safeMin * 60,
                remainingItems = 1
            )
        }
        if (_state.value.shakeToResetEnabled) registerShakeSensor()
        startCountdownLoop()
    }

    fun startEndOfItem(chaptersOrEpisodesCount: Int = 1) {
        val safeCount = chaptersOrEpisodesCount.coerceIn(1, 5)
        countdownJob?.cancel()
        onVolumeScale(1.0f)
        unregisterShakeSensor()
        _state.update {
            it.copy(
                mode = SleepTimerMode.END_OF_ITEM,
                remainingSeconds = 0,
                remainingItems = safeCount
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
        _state.update { it.copy(mode = SleepTimerMode.OFF, remainingSeconds = 0, remainingItems = 1) }
    }

    fun onItemEnded(): Boolean {
        val cur = _state.value
        if (cur.mode == SleepTimerMode.END_OF_ITEM) {
            if (cur.remainingItems <= 1) {
                cancel()
                onTimerExpired()
                return true
            } else {
                _state.update { it.copy(remainingItems = (it.remainingItems - 1).coerceAtLeast(1)) }
                return false
            }
        }
        return false
    }

    private fun startCountdownLoop() {
        countdownJob = scope.launch {
            while (_state.value.mode == SleepTimerMode.MINUTES && _state.value.remainingSeconds > 0) {
                delay(1000L)
                val next = (_state.value.remainingSeconds - 1).coerceAtLeast(0)
                _state.update { it.copy(remainingSeconds = next) }
                // Subtle tactile pulse at 10s remaining so user can shake to extend before fade-out finishes
                if (next == 10 && _state.value.tactileWarningEnabled) {
                    triggerSubtleTactilePulse()
                }
                // Smooth 10-second fade-out before pausing
                if (next in 1..10) {
                    onVolumeScale((next / 10f).coerceIn(0.08f, 1.0f))
                }
                if (next == 0) {
                    cancel()
                    onTimerExpired()
                    break
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun triggerSubtleTactilePulse() {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(65L, 90))
                } else {
                    vibrator.vibrate(65L)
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
            if (_state.value.tactileWarningEnabled) triggerSubtleTactilePulse()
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
