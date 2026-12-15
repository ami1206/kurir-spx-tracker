package com.kurir.spxtracker.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

/**
 * Target sementara untuk menangkap foto dari aplikasi kamera bawaan via FileProvider.
 */
data class CameraCaptureTarget(
    val contentUri: Uri,
    val tempFile: File
)

/**
 * Kontrak penyimpanan dan kompresi foto bukti drop-off di ruang privat aplikasi.
 */
interface PhotoStorage {
    fun createCameraCaptureTarget(): Result<CameraCaptureTarget>
    suspend fun saveCompressedPhotoFromUri(sourceUri: Uri): Result<String>
    suspend fun saveCompressedPhotoFromFile(sourceFile: File): Result<String>
    suspend fun deletePhoto(path: String?)
}

/**
 * Mengelola kompresi foto bukti drop-off (maks. 1280px, JPEG 75%) dan penyimpanannya di [Context.getFilesDir].
 */
class ImageStorageHelper(
    private val context: Context
) : PhotoStorage {

    private val photosDir: File
        get() = File(context.filesDir, PHOTOS_FOLDER).apply {
            if (!exists()) mkdirs()
        }

    private val tempCameraDir: File
        get() = File(context.cacheDir, CAMERA_TEMP_FOLDER).apply {
            if (!exists()) mkdirs()
        }

    override fun createCameraCaptureTarget(): Result<CameraCaptureTarget> {
        return try {
            val tempFile = File(tempCameraDir, "capture_${UUID.randomUUID()}.jpg")
            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, tempFile)
            Result.success(CameraCaptureTarget(contentUri = uri, tempFile = tempFile))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveCompressedPhotoFromUri(sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val orientation = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                    readExifOrientation(stream)
                } ?: ExifInterface.ORIENTATION_NORMAL

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                } ?: return@withContext Result.failure(IllegalStateException("Gagal membuka file foto."))

                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("File yang dipilih bukan gambar valid."))
                }

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX)
                }
                val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: return@withContext Result.failure(IllegalStateException("Gagal membaca gambar dari galeri."))

                val targetPath = writeCompressedBitmap(decoded, orientation)
                Result.success(targetPath)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun saveCompressedPhotoFromFile(sourceFile: File): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                if (!sourceFile.exists() || sourceFile.length() == 0L) {
                    return@withContext Result.failure(IllegalStateException("File foto kamera tidak ditemukan atau kosong."))
                }

                val orientation = readExifOrientation(sourceFile.absolutePath)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)

                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("Hasil foto kamera tidak valid."))
                }

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX)
                }
                val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOptions)
                    ?: return@withContext Result.failure(IllegalStateException("Gagal memproses hasil foto kamera."))

                val targetPath = writeCompressedBitmap(decoded, orientation)
                Result.success(targetPath)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                runCatching {
                    if (sourceFile.exists()) {
                        sourceFile.delete()
                    }
                }
            }
        }

    override suspend fun deletePhoto(path: String?) {
        if (path.isNullOrBlank()) return
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                val canonicalPhotosDir = photosDir.canonicalPath
                val canonicalTarget = file.canonicalPath
                if (canonicalTarget.startsWith(canonicalPhotosDir) && file.exists()) {
                    file.delete()
                }
            }
        }
    }

    private fun writeCompressedBitmap(decoded: Bitmap, orientation: Int): String {
        val oriented = applyExifOrientation(decoded, orientation)
        if (oriented !== decoded) {
            decoded.recycle()
        }

        val scaled = scaleDownIfNeeded(oriented, MAX_DIMENSION_PX)
        if (scaled !== oriented) {
            oriented.recycle()
        }

        val outputFile = File(photosDir, "proof_${UUID.randomUUID()}.jpg")
        try {
            FileOutputStream(outputFile).use { outputStream ->
                val compressed = scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)
                if (!compressed) {
                    throw IllegalStateException("Gagal mengompresi foto ke JPEG.")
                }
            }
            return outputFile.absolutePath
        } catch (e: Exception) {
            if (outputFile.exists()) {
                outputFile.delete()
            }
            throw e
        } finally {
            scaled.recycle()
        }
    }

    private fun readExifOrientation(stream: InputStream): Int {
        return runCatching {
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    private fun readExifOrientation(path: String): Int {
        return runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longestSide = maxOf(bitmap.width, bitmap.height)
        if (longestSide <= maxDimension) return bitmap

        val ratio = maxDimension.toFloat() / longestSide.toFloat()
        val targetWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        while ((width / inSampleSize) > maxDimension * 2 || (height / inSampleSize) > maxDimension * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    companion object {
        private const val PHOTOS_FOLDER = "dropoff_photos"
        private const val CAMERA_TEMP_FOLDER = "camera_temp"
        private const val MAX_DIMENSION_PX = 1280
        private const val JPEG_QUALITY = 75
    }
}
