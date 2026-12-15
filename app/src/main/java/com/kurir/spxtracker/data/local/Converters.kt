package com.kurir.spxtracker.data.local

import androidx.room.TypeConverter

/**
 * Konverter tipe Room untuk menyimpan nilai enum [StatusKlaim] sebagai teks di SQLite.
 */
class Converters {

    @TypeConverter
    fun fromStatusKlaim(status: StatusKlaim): String = status.name

    @TypeConverter
    fun toStatusKlaim(value: String): StatusKlaim {
        return runCatching { StatusKlaim.valueOf(value) }
            .getOrDefault(StatusKlaim.TERKIRIM)
    }
}
