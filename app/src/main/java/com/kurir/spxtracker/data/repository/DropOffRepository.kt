package com.kurir.spxtracker.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import com.kurir.spxtracker.data.local.DropOffDao
import com.kurir.spxtracker.data.local.StatusKlaim
import com.kurir.spxtracker.data.storage.PhotoStorage
import com.kurir.spxtracker.ui.model.DropOffDraft
import com.kurir.spxtracker.ui.model.DropOffItem
import com.kurir.spxtracker.ui.model.toEntity
import com.kurir.spxtracker.ui.model.toUiModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Hasil penyimpanan atau pembaruan catatan drop-off agar ViewModel dapat menangani duplikasi dan error database secara aman.
 */
sealed interface SaveDropOffResult {
    data class Success(val id: Long) : SaveDropOffResult
    data class DuplicateResi(val existingRecord: DropOffItem) : SaveDropOffResult
    data class ValidationError(val message: String) : SaveDropOffResult
    data object NotFound : SaveDropOffResult
    data class DatabaseError(val message: String, val cause: Throwable? = null) : SaveDropOffResult
}

/**
 * Hasil pembaruan status klaim catatan drop-off.
 */
sealed interface UpdateStatusResult {
    data object Success : UpdateStatusResult
    data object NotFound : UpdateStatusResult
    data class DatabaseError(val message: String, val cause: Throwable? = null) : UpdateStatusResult
}

/**
 * Hasil penghapusan catatan drop-off dari penyimpanan lokal.
 */
sealed interface DeleteDropOffResult {
    data object Success : DeleteDropOffResult
    data object NotFound : DeleteDropOffResult
    data class DatabaseError(val message: String, val cause: Throwable? = null) : DeleteDropOffResult
}

/**
 * Kontrak repository untuk mengakses data drop-off paket secara offline-first.
 */
interface DropOffRepository {
    fun observeLatestDropOffs(): Flow<List<DropOffItem>>
    fun observeDropOffs(query: String): Flow<List<DropOffItem>>
    suspend fun getDropOffById(id: Long): Result<DropOffItem?>
    suspend fun saveDropOff(
        draft: DropOffDraft,
        allowDuplicateResi: Boolean = false
    ): SaveDropOffResult

    suspend fun updateDropOff(
        id: Long,
        draft: DropOffDraft
    ): SaveDropOffResult

    suspend fun updateStatusKlaim(
        id: Long,
        statusKlaim: StatusKlaim
    ): UpdateStatusResult

    suspend fun deleteDropOff(id: Long): DeleteDropOffResult
}

/**
 * Implementasi [DropOffRepository] berbasis Room DAO lokal.
 */
class LocalDropOffRepository(
    private val dropOffDao: DropOffDao,
    private val photoStorage: PhotoStorage? = null,
    private val clock: () -> Long = System::currentTimeMillis
) : DropOffRepository {

    override fun observeLatestDropOffs(): Flow<List<DropOffItem>> {
        return dropOffDao.observeLatestDropOffs().map { entities ->
            entities.map { it.toUiModel() }
        }
    }

    override fun observeDropOffs(query: String): Flow<List<DropOffItem>> {
        val normalizedQuery = query.trim()
        return dropOffDao.observeDropOffs(normalizedQuery).map { entities ->
            entities.map { it.toUiModel() }
        }
    }

    override suspend fun getDropOffById(id: Long): Result<DropOffItem?> {
        return try {
            Result.success(dropOffDao.getDropOffById(id)?.toUiModel())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveDropOff(
        draft: DropOffDraft,
        allowDuplicateResi: Boolean
    ): SaveDropOffResult {
        val validationError = validateRequiredFields(draft)
        if (validationError != null) return validationError

        val normalizedResi = draft.noResi.trim()

        return runDbSaveCatching {
            if (!allowDuplicateResi) {
                val existing = dropOffDao.findByNoResi(normalizedResi)
                if (existing != null) {
                    return@runDbSaveCatching SaveDropOffResult.DuplicateResi(existing.toUiModel())
                }
            }

            val entity = draft.toEntity(timestampMillis = clock())
            val insertedId = dropOffDao.insertDropOff(entity)
            SaveDropOffResult.Success(insertedId)
        }
    }

    override suspend fun updateDropOff(
        id: Long,
        draft: DropOffDraft
    ): SaveDropOffResult {
        val validationError = validateRequiredFields(draft)
        if (validationError != null) return validationError

        return runDbSaveCatching {
            val existing = dropOffDao.getDropOffById(id)
                ?: return@runDbSaveCatching SaveDropOffResult.NotFound

            val now = clock()
            val normalizedPhotoPath = draft.fotoPath?.trim()?.takeIf { it.isNotEmpty() }
            val updatedEntity = existing.copy(
                noResi = draft.noResi.trim(),
                kodePaket = draft.kodePaket.trim(),
                namaPenerima = draft.namaPenerima.trim(),
                alamatRumah = draft.alamatRumah.trim(),
                noTelp = draft.noTelp?.trim()?.takeIf { it.isNotEmpty() },
                catatanLokasi = draft.catatanLokasi?.trim()?.takeIf { it.isNotEmpty() },
                fotoPath = normalizedPhotoPath,
                updatedAt = now
            )

            val affected = dropOffDao.updateDropOff(updatedEntity)
            if (affected > 0) {
                if (existing.fotoPath != null && existing.fotoPath != normalizedPhotoPath) {
                    photoStorage?.deletePhoto(existing.fotoPath)
                }
                SaveDropOffResult.Success(id)
            } else {
                SaveDropOffResult.NotFound
            }
        }
    }

    override suspend fun updateStatusKlaim(
        id: Long,
        statusKlaim: StatusKlaim
    ): UpdateStatusResult {
        return try {
            val existing = dropOffDao.getDropOffById(id) ?: return UpdateStatusResult.NotFound
            val updated = existing.copy(
                statusKlaim = statusKlaim,
                updatedAt = clock()
            )
            val affected = dropOffDao.updateDropOff(updated)
            if (affected > 0) {
                UpdateStatusResult.Success
            } else {
                UpdateStatusResult.NotFound
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SQLiteException) {
            UpdateStatusResult.DatabaseError(
                message = "Terjadi gangguan pada database lokal saat memperbarui status klaim.",
                cause = e
            )
        } catch (e: Exception) {
            UpdateStatusResult.DatabaseError(
                message = "Gagal memperbarui status klaim paket.",
                cause = e
            )
        }
    }

    override suspend fun deleteDropOff(id: Long): DeleteDropOffResult {
        return try {
            val existing = dropOffDao.getDropOffById(id)
            val deletedRows = dropOffDao.deleteDropOffById(id)
            if (deletedRows > 0) {
                photoStorage?.deletePhoto(existing?.fotoPath)
                DeleteDropOffResult.Success
            } else {
                DeleteDropOffResult.NotFound
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SQLiteException) {
            DeleteDropOffResult.DatabaseError(
                message = "Terjadi gangguan pada database lokal saat menghapus catatan.",
                cause = e
            )
        } catch (e: Exception) {
            DeleteDropOffResult.DatabaseError(
                message = "Gagal menghapus catatan drop-off.",
                cause = e
            )
        }
    }

    private fun validateRequiredFields(draft: DropOffDraft): SaveDropOffResult.ValidationError? {
        val isInvalid = draft.noResi.isBlank() ||
            draft.kodePaket.isBlank() ||
            draft.namaPenerima.isBlank() ||
            draft.alamatRumah.isBlank()
        return if (isInvalid) {
            SaveDropOffResult.ValidationError(
                "No. resi, kode paket, nama penerima, dan alamat rumah wajib diisi."
            )
        } else {
            null
        }
    }

    private suspend inline fun runDbSaveCatching(
        block: () -> SaveDropOffResult
    ): SaveDropOffResult {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: SQLiteConstraintException) {
            SaveDropOffResult.DatabaseError(
                message = "Data tidak dapat disimpan karena melanggar batasan database (kemungkinan nomor resi duplikat).",
                cause = e
            )
        } catch (e: SQLiteException) {
            SaveDropOffResult.DatabaseError(
                message = "Terjadi gangguan pada database lokal saat menyimpan data.",
                cause = e
            )
        } catch (e: Exception) {
            SaveDropOffResult.DatabaseError(
                message = "Gagal menyimpan catatan drop-off secara lokal.",
                cause = e
            )
        }
    }
}
