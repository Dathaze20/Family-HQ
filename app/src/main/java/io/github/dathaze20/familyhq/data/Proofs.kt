package io.github.dathaze20.familyhq.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** What the parent sees next to a proof photo. */
object Proofs {

    enum class Verdict { FRESH, NO_CAMERA_TIME, TIME_MISMATCH }

    private val EXIF = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")

    /**
     * The app stamps the moment it received the photo. The camera writes its own time into the file.
     * If both exist and are more than [toleranceMinutes] apart, something is off (an old file, a
     * changed clock), so the parent gets a warning. The parent always makes the call.
     */
    fun check(takenAt: Long, exifTime: String?, zone: ZoneId = ZoneId.systemDefault(), toleranceMinutes: Long = 15): Verdict {
        if (exifTime.isNullOrBlank()) return Verdict.NO_CAMERA_TIME
        val camera = runCatching { LocalDateTime.parse(exifTime.trim(), EXIF) }.getOrNull() ?: return Verdict.NO_CAMERA_TIME
        val app = LocalDateTime.ofInstant(Instant.ofEpochMilli(takenAt), zone)
        val minutes = abs(java.time.Duration.between(camera, app).toMinutes())
        return if (minutes <= toleranceMinutes) Verdict.FRESH else Verdict.TIME_MISMATCH
    }

    fun label(v: Verdict): String = when (v) {
        Verdict.FRESH -> "✓ Taken just now in the app"
        Verdict.NO_CAMERA_TIME -> "Taken in the app · camera left no time stamp"
        Verdict.TIME_MISMATCH -> "⚠ Camera time doesn't match. Take a closer look"
    }
}
