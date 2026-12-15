package com.kurir.spxtracker.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Status penanganan klaim/sengketa paket setelah drop-off.
 */
enum class StatusKlaim {
    TERKIRIM,
    DIKLAIM,
    BANDING_SELESAI
}

/**
 * Entitas Room untuk menyimpan catatan bukti drop-off paket kurir SPX Instan secara lokal.
 */
@Entity(
    tableName = "dropoffs",
    indices = [
        Index(value = ["no_resi"]),
        Index(value = ["nama_penerima"]),
        Index(value = ["dropped_off_at"])
    ]
)
data class DropOffEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "no_resi")
    val noResi: String,
    @ColumnInfo(name = "kode_paket")
    val kodePaket: String,
    @ColumnInfo(name = "nama_penerima")
    val namaPenerima: String,
    @ColumnInfo(name = "alamat_rumah")
    val alamatRumah: String,
    @ColumnInfo(name = "no_telp")
    val noTelp: String? = null,
    @ColumnInfo(name = "catatan_lokasi")
    val catatanLokasi: String? = null,
    @ColumnInfo(name = "foto_path")
    val fotoPath: String? = null,
    @ColumnInfo(name = "status_klaim")
    val statusKlaim: StatusKlaim = StatusKlaim.TERKIRIM,
    @ColumnInfo(name = "dropped_off_at")
    val droppedOffAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)
