package io.github.dathaze20.familyhq.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Taps you can feel. Grown from PocketPad's Haptics: a crisp click on every press, and a short
 * rising double pulse when a task is done, so finishing something feels like something.
 */
class Haptics(context: Context) {

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    fun tap() = predefined(VibrationEffect.EFFECT_CLICK, 22, 220)

    fun tick() = predefined(VibrationEffect.EFFECT_TICK, 10, 120)

    fun success() {
        val v = vibrator ?: return
        if (v.hasAmplitudeControl()) {
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 18, 70, 32), intArrayOf(0, 140, 0, 255), -1))
        } else {
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 18, 70, 32), -1))
        }
    }

    /** A rising triple for finishing a whole mission or cashing in a goal. */
    fun celebrate() {
        val v = vibrator ?: return
        val times = longArrayOf(0, 20, 60, 24, 60, 30, 90, 60)
        if (v.hasAmplitudeControl()) {
            v.vibrate(VibrationEffect.createWaveform(times, intArrayOf(0, 110, 0, 170, 0, 230, 0, 255), -1))
        } else {
            v.vibrate(VibrationEffect.createWaveform(times, -1))
        }
    }

    fun error() = predefined(VibrationEffect.EFFECT_DOUBLE_CLICK, 40, 255)

    /** Predefined effects need Android 10; Android 9 gets a short one-shot instead. */
    private fun predefined(effect: Int, fallbackMs: Long, fallbackAmp: Int) {
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            v.vibrate(VibrationEffect.createPredefined(effect))
        } else {
            v.vibrate(VibrationEffect.createOneShot(fallbackMs, fallbackAmp))
        }
    }
}

/** Reads cards out loud with the phone's own offline voice. */
class Speaker(context: Context) : TextToSpeech.OnInitListener {

    private var ready = false
    private val tts = TextToSpeech(context.applicationContext, this)

    /** True while a voice is talking, so Nova's chest light can glow along. */
    val speaking = kotlinx.coroutines.flow.MutableStateFlow(false)

    /** What's being read and which word is being said right now, so the words can light up. */
    data class Reading(val text: String, val start: Int, val end: Int)
    val reading = kotlinx.coroutines.flow.MutableStateFlow<Reading?>(null)
    @Volatile private var current = ""

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.US
            tts.setSpeechRate(0.95f)
            // The most natural voice the phone has, a touch brighter so Nova sounds friendly.
            runCatching {
                val best = tts.voices
                    ?.filter { it.locale.language == "en" && !it.features.contains(android.speech.tts.TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
                    ?.sortedWith(compareByDescending<android.speech.tts.Voice> { it.locale.country == "US" }.thenByDescending { it.quality }.thenBy { it.latency })
                    ?.firstOrNull()
                if (best != null) tts.voice = best
            }
            tts.setPitch(1.12f)
            tts.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) { speaking.value = true; reading.value = Reading(current, 0, 0) }
                override fun onDone(utteranceId: String?) { speaking.value = false; reading.value = null }
                // Each word as it's spoken: lights it up on screen, like lyrics following along.
                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    reading.value = Reading(current, start, end)
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { speaking.value = false; reading.value = null }
            })
            ready = true
        }
    }

    fun say(text: String) {
        if (ready) {
            current = text
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "familyhq")
        }
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
