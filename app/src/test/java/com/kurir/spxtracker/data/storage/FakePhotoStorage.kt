package com.kurir.spxtracker.data.storage

import android.net.Uri
import java.io.File

/**
 * Fake [PhotoStorage] untuk memverifikasi alur simpan, ganti, dan hapus foto pada unit test.
 */
class FakePhotoStorage : PhotoStorage {
    val deletedPaths = mutableListOf<String>()
    var nextSavedPath: String = "/app/files/dropoff_photos/proof_1.jpg"
    var shouldFailImport: Boolean = false

    override fun createCameraCaptureTarget(): Result<CameraCaptureTarget> {
        return Result.failure(UnsupportedOperationException("Not needed in unit test"))
    }

    override suspend fun saveCompressedPhotoFromUri(sourceUri: Uri): Result<String> {
        return if (shouldFailImport) {
            Result.failure(IllegalStateException("Corrupt image"))
        } else {
            Result.success(nextSavedPath)
        }
    }

    override suspend fun saveCompressedPhotoFromFile(sourceFile: File): Result<String> {
        return if (shouldFailImport) {
            Result.failure(IllegalStateException("Camera file invalid"))
        } else {
            Result.success(nextSavedPath)
        }
    }

    override suspend fun deletePhoto(path: String?) {
        if (!path.isNullOrBlank()) {
            deletedPaths += path
        }
    }
}
