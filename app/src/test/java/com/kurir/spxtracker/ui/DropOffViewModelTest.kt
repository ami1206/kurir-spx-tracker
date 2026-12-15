package com.kurir.spxtracker.ui

import com.kurir.spxtracker.MainDispatcherRule
import com.kurir.spxtracker.data.local.FakeDropOffDao
import com.kurir.spxtracker.data.local.StatusKlaim
import com.kurir.spxtracker.data.repository.LocalDropOffRepository
import com.kurir.spxtracker.data.repository.SaveDropOffResult
import com.kurir.spxtracker.data.storage.FakePhotoStorage
import com.kurir.spxtracker.ui.model.DropOffDraft
import com.kurir.spxtracker.ui.screens.form.DropOffFormViewModel
import com.kurir.spxtracker.ui.screens.home.HomeViewModel
import com.kurir.spxtracker.ui.screens.home.StatusFilter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class DropOffViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `DropOffFormViewModel rejects empty required fields and ignores blank phone`() = runTest {
        val dao = FakeDropOffDao()
        val repository = LocalDropOffRepository(dao)
        val viewModel = DropOffFormViewModel(repository)

        viewModel.onNoTelpChange("   ")
        viewModel.submitDropOff()

        val state = viewModel.uiState.value
        assertNotNull(state.noResiError)
        assertNotNull(state.kodePaketError)
        assertNotNull(state.namaPenerimaError)
        assertNotNull(state.alamatRumahError)
        assertFalse(state.saveSuccess)
    }

    @Test
    fun `DropOffFormViewModel saves valid form with optional blank phone and handles duplicate resi`() = runTest {
        val dao = FakeDropOffDao()
        val repository = LocalDropOffRepository(dao)
        val viewModel = DropOffFormViewModel(repository)

        viewModel.onNoResiChange("SPX-777")
        viewModel.onKodePaketChange("A12")
        viewModel.onNamaPenerimaChange("Dewi")
        viewModel.onAlamatRumahChange("Jl. Kenanga 8")
        viewModel.onNoTelpChange("   ")
        viewModel.submitDropOff()

        assertTrue(viewModel.uiState.value.saveSuccess)
        assertNotNull(viewModel.uiState.value.lastSavedId)

        // Submit resi yang sama -> munculkan prompt duplikasi tanpa crash
        viewModel.onNoResiChange("SPX-777")
        viewModel.onKodePaketChange("A13")
        viewModel.onNamaPenerimaChange("Dewi")
        viewModel.onAlamatRumahChange("Jl. Kenanga 8")
        viewModel.submitDropOff()

        assertNotNull(viewModel.uiState.value.duplicateResiConflict)
        assertNull(viewModel.uiState.value.generalError)

        // Konfirmasi simpan tetap diizinkan saat user memilih lanjut
        viewModel.confirmDuplicateSave()
        assertTrue(viewModel.uiState.value.saveSuccess)
        assertNull(viewModel.uiState.value.duplicateResiConflict)
    }

    @Test
    fun `HomeViewModel observes records, filters search, and deletes safely`() = runTest {
        val dao = FakeDropOffDao()
        val repository = LocalDropOffRepository(dao)
        repository.saveDropOff(
            DropOffDraft(
                noResi = "SPX-101",
                kodePaket = "K-1",
                namaPenerima = "Agus",
                alamatRumah = "Jl. Anggrek"
            )
        )
        repository.saveDropOff(
            DropOffDraft(
                noResi = "SPX-102",
                kodePaket = "K-2",
                namaPenerima = "Bela",
                alamatRumah = "Jl. Dahlia"
            )
        )

        val viewModel = HomeViewModel(repository)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertEquals(2, viewModel.uiState.value.items.size)

        viewModel.onSearchQueryChange("Bela")
        assertEquals(1, viewModel.uiState.value.items.size)
        assertEquals("SPX-102", viewModel.uiState.value.items.first().noResi)

        val targetId = viewModel.uiState.value.items.first().id
        viewModel.deleteDropOff(targetId)
        assertEquals(0, viewModel.uiState.value.items.size)
        assertNotNull(viewModel.uiState.value.statusMessage)

        viewModel.onSearchQueryChange("")
        assertEquals(1, viewModel.uiState.value.items.size)

        val remainingId = viewModel.uiState.value.items.first().id
        viewModel.updateStatusKlaim(remainingId, StatusKlaim.DIKLAIM)
        assertEquals(1, viewModel.uiState.value.claimedCount)

        viewModel.onStatusFilterChange(StatusFilter.TERKIRIM)
        assertEquals(0, viewModel.uiState.value.items.size)

        viewModel.onStatusFilterChange(StatusFilter.DIKLAIM)
        assertEquals(1, viewModel.uiState.value.items.size)
        collectJob.cancel()
    }

    @Test
    fun `DropOffFormViewModel loads and updates existing record in edit mode`() = runTest {
        val dao = FakeDropOffDao()
        val repository = LocalDropOffRepository(dao)
        val created = repository.saveDropOff(
            DropOffDraft(
                noResi = "SPX-EDIT-1",
                kodePaket = "KE-1",
                namaPenerima = "Hendra",
                alamatRumah = "Jl. Lama"
            )
        ) as SaveDropOffResult.Success

        val viewModel = DropOffFormViewModel(repository, initialDropOffId = created.id)
        assertTrue(viewModel.uiState.value.isEditMode)
        assertEquals("SPX-EDIT-1", viewModel.uiState.value.noResi)

        viewModel.onAlamatRumahChange("Jl. Baru No. 45")
        viewModel.submitDropOff()

        assertTrue(viewModel.uiState.value.saveSuccess)
        val updated = repository.getDropOffById(created.id).getOrNull()!!
        assertEquals("Jl. Baru No. 45", updated.alamatRumah)
    }

    @Test
    fun `DropOffFormViewModel attaches, replaces, and saves photo safely even after failure`() = runTest {
        val dao = FakeDropOffDao()
        val photoStorage = FakePhotoStorage()
        val repository = LocalDropOffRepository(dao, photoStorage = photoStorage)
        val viewModel = DropOffFormViewModel(repository, photoStorage = photoStorage)

        // Simulasi error foto -> tidak memblokir penyimpanan catatan
        photoStorage.shouldFailImport = true
        viewModel.onCameraCaptureResult(success = true, tempFile = File("dummy.jpg"))
        assertNotNull(viewModel.uiState.value.photoError)
        assertNull(viewModel.uiState.value.fotoPath)

        // Simulasi foto berhasil diambil lalu diganti foto kedua -> foto pertama yang belum disimpan dibersihkan
        photoStorage.shouldFailImport = false
        photoStorage.nextSavedPath = "/app/files/dropoff_photos/first.jpg"
        viewModel.onCameraCaptureResult(success = true, tempFile = File("first.jpg"))
        assertEquals("/app/files/dropoff_photos/first.jpg", viewModel.uiState.value.fotoPath)
        assertNull(viewModel.uiState.value.photoError)

        photoStorage.nextSavedPath = "/app/files/dropoff_photos/second.jpg"
        viewModel.onCameraCaptureResult(success = true, tempFile = File("second.jpg"))
        assertEquals("/app/files/dropoff_photos/second.jpg", viewModel.uiState.value.fotoPath)
        assertEquals(listOf("/app/files/dropoff_photos/first.jpg"), photoStorage.deletedPaths)

        viewModel.onNoResiChange("SPX-IMG-1")
        viewModel.onKodePaketChange("KP-IMG")
        viewModel.onNamaPenerimaChange("Nadia")
        viewModel.onAlamatRumahChange("Jl. Angsana 12")
        viewModel.submitDropOff()

        assertTrue(viewModel.uiState.value.saveSuccess)
        val savedId = viewModel.uiState.value.lastSavedId!!
        val savedItem = repository.getDropOffById(savedId).getOrNull()!!
        assertEquals("/app/files/dropoff_photos/second.jpg", savedItem.fotoPath)
    }
}
