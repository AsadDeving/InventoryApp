package uz.ttpu.inventar.android.scan

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import uz.ttpu.inventar.platform.ScanFeedback

/**
 * FT-14.4: a beep and vibration after every scan, so a counter can keep their eyes on the shelf.
 * OK = one short beep; duplicate = two beeps; foreign code = long low tone.
 */
class AndroidScanFeedback(context: Context) : ScanFeedback {

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    // ToneGenerator can fail on some devices (no audio HAL); feedback is best-effort.
    private val tones: ToneGenerator? = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90) }.getOrNull()

    override fun success() {
        tones?.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
        vibrate(longArrayOf(0, 40))
    }

    override fun warning() {
        tones?.startTone(ToneGenerator.TONE_PROP_BEEP2, 250)
        vibrate(longArrayOf(0, 60, 80, 60))
    }

    override fun error() {
        tones?.startTone(ToneGenerator.TONE_SUP_ERROR, 400)
        vibrate(longArrayOf(0, 300))
    }

    private fun vibrate(pattern: LongArray) {
        vibrator?.takeIf { it.hasVibrator() }?.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }
}
