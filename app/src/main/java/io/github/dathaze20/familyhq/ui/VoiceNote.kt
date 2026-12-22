package io.github.dathaze20.familyhq.ui

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import java.io.File

/**
 * A parent's own voice for a step: "Bed's done when the pillow is at the top, buddy."
 * Short AAC clips (15 seconds at most, about 30 KB) saved in the family's private Firestore, so
 * they play on every family phone and nowhere else. Nothing is uploaded anywhere public.
 */
class VoiceNote(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private val dir get() = File(context.cacheDir, "voice").apply { mkdirs() }
    private val recFile get() = File(dir, "rec.m4a")

    val recording get() = recorder != null

    fun start(): Boolean = try {
        stopPlaying()
        recFile.delete()
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioChannels(1)
        r.setAudioSamplingRate(22_050)
        r.setAudioEncodingBitRate(24_000)
        r.setMaxDuration(MAX_MS)
        r.setOutputFile(recFile.absolutePath)
        r.prepare()
        r.start()
        recorder = r
        true
    } catch (_: Exception) {
        recorder?.release()
        recorder = null
        false
    }

    /** Stops and returns the clip as base64, or null if it was too short or failed. */
    fun stop(): String? {
        val r = recorder ?: return null
        recorder = null
        return try {
            r.stop()
            r.release()
            val bytes = recFile.readBytes()
            recFile.delete()
            if (bytes.size < 2_000) null else Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            r.release()
            null
        }
    }

    fun play(b64: String, onDone: () -> Unit = {}) {
        stopPlaying()
        try {
            val f = File(dir, "play.m4a")
            f.writeBytes(Base64.decode(b64, Base64.DEFAULT))
            player = MediaPlayer().apply {
                setDataSource(f.absolutePath)
                setOnCompletionListener { stopPlaying(); onDone() }
                prepare()
                start()
            }
        } catch (_: Exception) {
            stopPlaying()
            onDone()
        }
    }

    fun stopPlaying() {
        player?.runCatching { stop() }
        player?.release()
        player = null
    }

    fun release() {
        recorder?.runCatching { stop() }
        recorder?.release()
        recorder = null
        stopPlaying()
    }

    companion object {
        const val MAX_MS = 15_000
    }
}

/** The one voice-note player/recorder for the whole app, provided by AppRoot. */
val LocalVoice = androidx.compose.runtime.staticCompositionLocalOf<VoiceNote?> { null }
