package com.kurir.spxtracker.data

import android.content.Context
import com.kurir.spxtracker.data.local.AppDatabase
import com.kurir.spxtracker.data.repository.DropOffRepository
import com.kurir.spxtracker.data.repository.LocalDropOffRepository
import com.kurir.spxtracker.data.storage.ImageStorageHelper
import com.kurir.spxtracker.data.storage.PhotoStorage

/**
 * Kontainer dependensi ringan aplikasi untuk menyediakan database Room, penyimpanan foto, dan repository.
 */
interface AppContainer {
    val dropOffRepository: DropOffRepository
    val photoStorage: PhotoStorage
}

/**
 * Implementasi default [AppContainer] menggunakan database lokal SQLite/Room dan penyimpanan privat aplikasi.
 */
class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    private val database: AppDatabase by lazy {
        AppDatabase.getInstance(appContext)
    }

    override val photoStorage: PhotoStorage by lazy {
        ImageStorageHelper(appContext)
    }

    override val dropOffRepository: DropOffRepository by lazy {
        LocalDropOffRepository(
            dropOffDao = database.dropOffDao(),
            photoStorage = photoStorage
        )
    }
}
