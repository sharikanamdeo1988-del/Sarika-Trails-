package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

private const val TAG = "ImageUtils"
private const val MAX_DIMENSION_PX = 1024

object ImageUtils {

    suspend fun decodeScaledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_DIMENSION_PX
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: return@withContext null

            val rotation = readExifRotation(context, uri)
            val rotated = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                    if (it != raw) raw.recycle()
                }
            } else {
                raw
            }
            scaleDownIfNeeded(rotated, maxDimension)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap from uri: $uri", e)
            null
        }
    }

    suspend fun decodeScaledBitmapFromResource(
        context: Context,
        resId: Int,
        maxDimension: Int = MAX_DIMENSION_PX
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = BitmapFactory.decodeResource(context.resources, resId, options)
                ?: return@withContext null
            scaleDownIfNeeded(bitmap, maxDimension)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap resource $resId", e)
            null
        }
    }

    suspend fun decodeScaledBitmapFromPath(
        path: String,
        maxDimension: Int = MAX_DIMENSION_PX
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val file = File(path)
            if (!file.exists()) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = BitmapFactory.decodeFile(path, options) ?: return@withContext null
            val rotation = readExifRotationFromFile(path)
            val rotated = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                    if (it != raw) raw.recycle()
                }
            } else {
                raw
            }
            scaleDownIfNeeded(rotated, maxDimension)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap path $path", e)
            null
        }
    }

    suspend fun saveBitmapToInternalDir(
        context: Context,
        bitmap: Bitmap,
        subdirectory: String,
        prefix: String = "drape"
    ): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, subdirectory).apply { mkdirs() }
            val file = File(dir, "${prefix}_${UUID.randomUUID()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            file.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save bitmap", e)
            null
        }
    }

    suspend fun copyUriToInternalDir(
        context: Context,
        uri: Uri,
        subdirectory: String,
        prefix: String = "garment"
    ): String? = withContext(Dispatchers.IO) {
        val bitmap = decodeScaledBitmapFromUri(context, uri, MAX_DIMENSION_PX) ?: return@withContext null
        saveBitmapToInternalDir(context, bitmap, subdirectory, prefix)
    }

    suspend fun mirrorBitmapHorizontally(bitmap: Bitmap): Bitmap = withContext(Dispatchers.Default) {
        val matrix = Matrix().apply { preScale(-1f, 1f) }
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            if (file.exists()) file.delete()
        } catch (e: Exception) {
            Log.w(TAG, "Could not delete file $path", e)
        }
    }

    fun shareImage(context: Context, filePath: String, caption: String) {
        try {
            val source = File(filePath)
            if (!source.exists()) return
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                source
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Virtual Try-On"))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share image $filePath", e)
        }
    }

    suspend fun shareBitmap(context: Context, bitmap: Bitmap, caption: String) {
        val path = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared_images").apply { mkdirs() }
            val file = File(dir, "share_tryon_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            file.absolutePath
        }
        shareImage(context, path, caption)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        if (largest > maxDim) {
            val halfLargest = largest / 2
            while (halfLargest / inSampleSize >= maxDim) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largest.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true).also {
            if (it != bitmap) bitmap.recycle()
        }
    }

    private fun readExifRotation(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                exifOrientationToDegrees(
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                )
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }

    private fun readExifRotationFromFile(path: String): Float {
        return try {
            exifOrientationToDegrees(
                ExifInterface(path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            )
        } catch (_: Exception) {
            0f
        }
    }

    private fun exifOrientationToDegrees(orientation: Int): Float = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
}
