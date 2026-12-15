package com.kurir.spxtracker.ui.model

import com.kurir.spxtracker.data.local.DropOffEntity
import com.kurir.spxtracker.data.local.StatusKlaim

/**
 * Model UI yang merepresentasikan satu catatan drop-off paket untuk lapisan Compose.
 */
data class DropOffItem(
    val id: Long,
    val noResi: String,
    val kodePaket: String,
    val namaPenerima: String,
    val alamatRumah: String,
    val noTelp: String?,
    val catatanLokasi: String?,
    val fotoPath: String? = null,
    val statusKlaim: StatusKlaim,
    val droppedOffAt: Long,
    val updatedAt: Long
) {
    /**
     * Mengembalikan nomor telepon terformat untuk tampilan atau "-" jika kosong.
     */
    val noTelpDisplay: String
        get() = noTelp?.takeIf { it.isNotBlank() } ?: "-"
}

/**
 * Input terstruktur untuk membuat atau memperbarui catatan drop-off sebelum disimpan ke Room.
 */
data class DropOffDraft(
    val noResi: String,
    val kodePaket: String,
    val namaPenerima: String,
    val alamatRumah: String,
    val noTelp: String? = null,
    val catatanLokasi: String? = null,
    val fotoPath: String? = null,
    val droppedOffAt: Long? = null
)

fun DropOffEntity.toUiModel(): DropOffItem = DropOffItem(
    id = id,
    noResi = noResi,
    kodePaket = kodePaket,
    namaPenerima = namaPenerima,
    alamatRumah = alamatRumah,
    noTelp = noTelp,
    catatanLokasi = catatanLokasi,
    fotoPath = fotoPath,
    statusKlaim = statusKlaim,
    droppedOffAt = droppedOffAt,
    updatedAt = updatedAt
)

fun DropOffDraft.toEntity(timestampMillis: Long): DropOffEntity {
    val normalizedPhone = noTelp?.trim()?.takeIf { it.isNotEmpty() }
    val normalizedNote = catatanLokasi?.trim()?.takeIf { it.isNotEmpty() }
    val normalizedPhotoPath = fotoPath?.trim()?.takeIf { it.isNotEmpty() }
    val effectiveTimestamp = droppedOffAt ?: timestampMillis
    return DropOffEntity(
        noResi = noResi.trim(),
        kodePaket = kodePaket.trim(),
        namaPenerima = namaPenerima.trim(),
        alamatRumah = alamatRumah.trim(),
        noTelp = normalizedPhone,
        catatanLokasi = normalizedNote,
        fotoPath = normalizedPhotoPath,
        statusKlaim = StatusKlaim.TERKIRIM,
        droppedOffAt = effectiveTimestamp,
        updatedAt = timestampMillis
    )
}
