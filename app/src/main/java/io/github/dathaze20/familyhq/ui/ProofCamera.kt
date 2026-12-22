package io.github.dathaze20.familyhq.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import io.github.dathaze20.familyhq.data.PhotoProof
import java.io.ByteArrayOutputStream
import java.io.File
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Proof photos come only from the camera, never the gallery, so an old picture can't be reused.
 * The app stamps its own time and also keeps the camera's EXIF time as a second check.
 */
object ProofCamera {

    private fun file(context: Context): File =
        File(context.cacheDir, "proof").apply { mkdirs() }.resolve("proof.jpg")

    /** A fresh, empty target for the camera to write into. */
    fun newTarget(context: Context): Uri {
        val f = file(context)
        f.delete()
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
    }

    /** Reads the photo the camera just wrote, shrinks it, and deletes the full-size file. */
    fun collect(context: Context): PhotoProof? {
        val f = file(context)
        if (!f.exists() || f.length() == 0L) return null
        return try {
            val exif = ExifInterface(f.absolutePath)
            val exifTime = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
            val rotation = when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
            val raw = BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return null
            val scale = MAX_SIDE.toFloat() / maxOf(raw.width, raw.height)
            val m = android.graphics.Matrix().apply {
                if (scale < 1f) postScale(scale, scale)
                postRotate(rotation)
            }
            val small = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
            val out = ByteArrayOutputStream()
            small.compress(Bitmap.CompressFormat.JPEG, 72, out)
            PhotoProof(Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP), System.currentTimeMillis(), exifTime)
        } catch (_: Exception) {
            null
        } finally {
            f.delete()
        }
    }

    fun decode(b64: String): androidx.compose.ui.graphics.ImageBitmap? = try {
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let {
            it.asImageBitmap()
        }
    } catch (_: Exception) {
        null
    }

    private const val MAX_SIDE = 720
}
