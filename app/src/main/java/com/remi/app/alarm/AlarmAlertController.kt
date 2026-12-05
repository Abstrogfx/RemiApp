package com.remi.app.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Manages continuous alarm sound and strong vibration pattern for Full-Screen Alarm Mode.
 */
object AlarmAlertController {

    private const val AUTO_SILENCE_TIMEOUT_MS = 3L * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _activeAlarmReminderId = MutableStateFlow<Int?>(null)
    val activeAlarmReminderId: StateFlow<Int?> = _activeAlarmReminderId.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var activeVibrator: Vibrator? = null
    private var timeoutJob: Job? = null

    @Synchronized
    fun start(context: Context, reminderId: Int) {
        val appContext = context.applicationContext
        stopInternal()
        _activeAlarmReminderId.value = reminderId

        startAlarmAudio(appContext)
        startAlarmVibration(appContext)

        timeoutJob = scope.launch {
            delay(AUTO_SILENCE_TIMEOUT_MS)
            stop(appContext)
        }
    }

    @Synchronized
    fun stop(context: Context? = null) {
        stopInternal()
        _activeAlarmReminderId.value = null
    }

    @Synchronized
    fun stopIfMatching(context: Context, reminderId: Int) {
        if (_activeAlarmReminderId.value == reminderId) {
            stop(context)
        }
    }

    private fun stopInternal() {
        timeoutJob?.cancel()
        timeoutJob = null

        runCatching {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        }
        mediaPlayer = null

        runCatching {
            activeVibrator?.cancel()
        }
        activeVibrator = null
    }

    private fun startAlarmAudio(context: Context) {
        runCatching {
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: return

            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, alarmUri)
                isLooping = true
                prepare()
                start()
            }
            mediaPlayer = player
        }
    }

    private fun startAlarmVibration(context: Context) {
        runCatching {
            val vibrator = resolveVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            activeVibrator = vibrator

            val pattern = longArrayOf(0L, 650L, 350L, 650L, 800L)
            val effect = VibrationEffect.createWaveform(pattern, 0)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)
                vibrator.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, audioAttrs)
            }
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
    }
}
