package com.kurir.spxtracker.ui.screens.form

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kurir.spxtracker.data.repository.DropOffRepository
import com.kurir.spxtracker.data.repository.SaveDropOffResult
import com.kurir.spxtracker.data.storage.CameraCaptureTarget
import com.kurir.spxtracker.data.storage.PhotoStorage
import com.kurir.spxtracker.ui.model.DropOffDraft
import com.kurir.spxtracker.ui.model.DropOffItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * State form pencatatan/edit drop-off untuk lapisan UI Compose.
 */
data class DropOffFormUiState(
    val editingId: Long? = null,
    val isLoadingExisting: Boolean = false,
    val noResi: String = "",
    val kodePaket: String = "",
    val namaPenerima: String = "",
    val alamatRumah: String = "",
    val noTelp: String = "",
    val catatanLokasi: String = "",
    val fotoPath: String? = null,
    val isProcessingPhoto: Boolean = false,
    val photoError: String? = null,
    val noResiError: String? = null,
    val kodePaketError: String? = null,
    val namaPenerimaError: String? = null,
    val alamatRumahError: String? = null,
    val isSaving: Boolean = false,
    val duplicateResiConflict: DropOffItem? = null,
    val generalError: String? = null,
    val lastSavedId: Long? = null,
    val saveSuccess: Boolean = false
) {
    val isEditMode: Boolean
        get() = editingId != null
}

/**
 * ViewModel untuk validasi input, pengelolaan foto bukti lokal, penanganan duplikasi no. resi, dan simpan/edit ke Room.
 */
class DropOffFormViewModel(
    private val repository: DropOffRepository,
    private val photoStorage: PhotoStorage? = null,
    private val initialDropOffId: Long? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DropOffFormUiState(
            editingId = initialDropOffId,
            isLoadingExisting = initialDropOffId != null
        )
    )
    val uiState: StateFlow<DropOffFormUiState> = _uiState.asStateFlow()

    private val transientPhotoPaths = mutableSetOf<String>()

    init {
        if (initialDropOffId != null) {
            loadExistingDropOff(initialDropOffId)
        }
    }

    private fun loadExistingDropOff(id: Long) {
        viewModelScope.launch {
            val result = repository.getDropOffById(id)
            result.onSuccess { existing ->
                if (existing != null) {
                    _uiState.update {
                        it.copy(
                            editingId = existing.id,
                            isLoadingExisting = false,
                            noResi = existing.noResi,
                            kodePaket = existing.kodePaket,
                            namaPenerima = existing.namaPenerima,
                            alamatRumah = existing.alamatRumah,
                            noTelp = existing.noTelp.orEmpty(),
                            catatanLokasi = existing.catatanLokasi.orEmpty(),
                            fotoPath = existing.fotoPath
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoadingExisting = false,
                            generalError = "Catatan drop-off tidak ditemukan."
                        )
                    }
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isLoadingExisting = false,
                        generalError = "Gagal memuat data catatan drop-off."
                    )
                }
            }
        }
    }

    fun onNoResiChange(value: String) {
        _uiState.update {
            it.copy(
                noResi = value,
                noResiError = null,
                duplicateResiConflict = null,
                generalError = null
            )
        }
    }

    fun onKodePaketChange(value: String) {
        _uiState.update {
            it.copy(
                kodePaket = value,
                kodePaketError = null,
                generalError = null
            )
        }
    }

    fun onNamaPenerimaChange(value: String) {
        _uiState.update {
            it.copy(
                namaPenerima = value,
                namaPenerimaError = null,
                generalError = null
            )
        }
    }

    fun onAlamatRumahChange(value: String) {
        _uiState.update {
            it.copy(
                alamatRumah = value,
                alamatRumahError = null,
                generalError = null
            )
        }
    }

    /**
     * `no_telp` bersifat opsional: input kosong atau berisi spasi tidak memicu error validasi.
     */
    fun onNoTelpChange(value: String) {
        _uiState.update {
            it.copy(
                noTelp = value,
                generalError = null
            )
        }
    }

    fun onCatatanLokasiChange(value: String) {
        _uiState.update {
            it.copy(
                catatanLokasi = value,
                generalError = null
            )
        }
    }

    fun createCameraCaptureTarget(): Result<CameraCaptureTarget> {
        val storage = photoStorage
            ?: return Result.failure(IllegalStateException("Penyimpanan foto belum tersedia."))
        return storage.createCameraCaptureTarget()
    }

    fun onCameraCaptureResult(success: Boolean, tempFile: File?) {
        if (!success) {
            tempFile?.let { file ->
                viewModelScope.launch {
                    runCatching { if (file.exists()) file.delete() }
                }
            }
            return
        }

        val storage = photoStorage
        if (storage == null || tempFile == null) {
            _uiState.update {
                it.copy(photoError = "Gagal menyimpan hasil foto kamera.")
            }
            return
        }

        processNewPhoto { storage.saveCompressedPhotoFromFile(tempFile) }
    }

    fun onGalleryPhotoSelected(uri: Uri?) {
        if (uri == null) return

        val storage = photoStorage
        if (storage == null) {
            _uiState.update {
                it.copy(photoError = "Penyimpanan foto belum tersedia.")
            }
            return
        }

        processNewPhoto { storage.saveCompressedPhotoFromUri(uri) }
    }

    fun onPhotoActionFailed(message: String) {
        _uiState.update { it.copy(photoError = message) }
    }

    fun removePhoto() {
        val currentPath = _uiState.value.fotoPath
        _uiState.update {
            it.copy(
                fotoPath = null,
                photoError = null
            )
        }
        if (currentPath != null && transientPhotoPaths.remove(currentPath)) {
            viewModelScope.launch {
                photoStorage?.deletePhoto(currentPath)
            }
        }
    }

    fun clearPhotoError() {
        _uiState.update { it.copy(photoError = null) }
    }

    private fun processNewPhoto(importer: suspend () -> Result<String>) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessingPhoto = true,
                    photoError = null
                )
            }

            importer().onSuccess { savedPath ->
                val previousPath = _uiState.value.fotoPath
                transientPhotoPaths.add(savedPath)
                _uiState.update {
                    it.copy(
                        fotoPath = savedPath,
                        isProcessingPhoto = false,
                        photoError = null
                    )
                }
                if (previousPath != null &&
                    previousPath != savedPath &&
                    transientPhotoPaths.remove(previousPath)
                ) {
                    photoStorage?.deletePhoto(previousPath)
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isProcessingPhoto = false,
                        photoError = "Gagal memproses foto. Catatan tetap dapat disimpan tanpa foto."
                    )
                }
            }
        }
    }

    fun submitDropOff(allowDuplicateResi: Boolean = false) {
        val current = _uiState.value
        if (current.isSaving || current.isLoadingExisting || current.isProcessingPhoto) return

        val noResiError = if (current.noResi.isBlank()) "No. resi wajib diisi." else null
        val kodePaketError = if (current.kodePaket.isBlank()) "Kode paket wajib diisi." else null
        val namaPenerimaError = if (current.namaPenerima.isBlank()) "Nama penerima wajib diisi." else null
        val alamatRumahError = if (current.alamatRumah.isBlank()) "Alamat rumah wajib diisi." else null

        if (noResiError != null ||
            kodePaketError != null ||
            namaPenerimaError != null ||
            alamatRumahError != null
        ) {
            _uiState.update {
                it.copy(
                    noResiError = noResiError,
                    kodePaketError = kodePaketError,
                    namaPenerimaError = namaPenerimaError,
                    alamatRumahError = alamatRumahError,
                    generalError = "Lengkapi semua field wajib terlebih dahulu."
                )
            }
            return
        }

        val draft = DropOffDraft(
            noResi = current.noResi,
            kodePaket = current.kodePaket,
            namaPenerima = current.namaPenerima,
            alamatRumah = current.alamatRumah,
            noTelp = current.noTelp,
            catatanLokasi = current.catatanLokasi,
            fotoPath = current.fotoPath
        )

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    generalError = null,
                    duplicateResiConflict = null
                )
            }

            val result = if (current.editingId != null) {
                repository.updateDropOff(current.editingId, draft)
            } else {
                repository.saveDropOff(draft, allowDuplicateResi = allowDuplicateResi)
            }

            when (result) {
                is SaveDropOffResult.Success -> {
                    current.fotoPath?.let { persistedPath ->
                        transientPhotoPaths.remove(persistedPath)
                    }
                    _uiState.value = DropOffFormUiState(
                        lastSavedId = result.id,
                        saveSuccess = true
                    )
                }

                is SaveDropOffResult.DuplicateResi -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            duplicateResiConflict = result.existingRecord
                        )
                    }
                }

                is SaveDropOffResult.ValidationError -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            generalError = result.message
                        )
                    }
                }

                is SaveDropOffResult.NotFound -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            generalError = "Catatan yang akan diperbarui tidak ditemukan."
                        )
                    }
                }

                is SaveDropOffResult.DatabaseError -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            generalError = result.message
                        )
                    }
                }
            }
        }
    }

    fun confirmDuplicateSave() {
        submitDropOff(allowDuplicateResi = true)
    }

    fun dismissDuplicatePrompt() {
        _uiState.update { it.copy(duplicateResiConflict = null) }
    }

    fun consumeSaveSuccess() {
        _uiState.update { it.copy(saveSuccess = false) }
    }

    fun clearGeneralError() {
        _uiState.update { it.copy(generalError = null) }
    }

    override fun onCleared() {
        super.onCleared()
        val storage = photoStorage ?: return
        val pathsToCleanup = transientPhotoPaths.toList()
        transientPhotoPaths.clear()
        if (pathsToCleanup.isNotEmpty()) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                pathsToCleanup.forEach { path ->
                    storage.deletePhoto(path)
                }
            }
        }
    }

    companion object {
        fun factory(
            repository: DropOffRepository,
            photoStorage: PhotoStorage? = null,
            dropOffId: Long? = null
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(DropOffFormViewModel::class.java)) {
                        return DropOffFormViewModel(repository, photoStorage, dropOffId) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        }
    }
}
