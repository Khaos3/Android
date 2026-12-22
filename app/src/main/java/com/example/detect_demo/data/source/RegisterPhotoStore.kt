package com.example.detect_demo.data.source

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File
import java.io.FileOutputStream

class RegisterPhotoStore(
    context: Context,
) {
    private val dir = File(context.applicationContext.filesDir, "people").apply { mkdirs() }

    fun createFile(): File {
        return File(dir, "capture_${System.currentTimeMillis()}.jpg").apply { createNewFile() }
    }

    fun normalize(path: String): String? {
        return try {
            normalizeFile(path)
        } catch (_: Exception) {
            null
        }
    }

    private fun normalizeFile(path: String): String? {
        val file = File(path)
        if (!file.isFile || file.length() == 0L) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > MAX_EDGE || bounds.outHeight / sample > MAX_EDGE) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null
        val upright = rotate(decoded, rotationDegrees(path))
        return try {
            FileOutputStream(file).use { output ->
                if (!upright.compress(Bitmap.CompressFormat.JPEG, 90, output)) return null
            }
            path
        } finally {
            if (upright !== decoded) decoded.recycle()
            upright.recycle()
        }
    }

    fun delete(path: String) {
        File(path).delete()
    }

    private fun rotationDegrees(path: String): Int {
        val orientation = ExifInterface(path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
        return when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }

    private fun rotate(source: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return source
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private companion object {
        const val MAX_EDGE = 1280
    }
}
