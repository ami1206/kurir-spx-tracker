package com.kurir.spxtracker

import android.app.Application
import com.kurir.spxtracker.data.AppContainer
import com.kurir.spxtracker.data.DefaultAppContainer

/**
 * Application class untuk menginisialisasi kontainer dependensi lokal aplikasi.
 */
class SpxTrackerApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
