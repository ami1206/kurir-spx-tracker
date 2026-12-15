package com.kurir.spxtracker.data.repository

import com.kurir.spxtracker.data.local.FakeDropOffDao
import com.kurir.spxtracker.data.local.StatusKlaim
import com.kurir.spxtracker.data.storage.FakePhotoStorage
import com.kurir.spxtracker.ui.model.DropOffDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalDropOffRepositoryTest {

    @Test
    fun `saveDropOff trims fields and normalizes blank phone to null`() = runTest {
        val dao = FakeDropOffDao()
        val repository = LocalDropOffRepository(dao, clock = { 1_700_000_000_000L })

        val result = repository.saveDropOff(
            DropOffDraft(
                noResi = "  SPXID00123  ",
                kodePaket = " PKT-01 ",
                namaPenerima = " Budi Santoso ",
                alamatRumah = " Jl. Merdeka No. 10 ",
                noTelp = "   "
            )
        )

        assertTrue(result is SaveDropOffResult.Success)
        val items = repository.observeLatestDropOffs().first()
        assertEquals(1, items.size)
        val saved = items.first()
        assertEquals("SPXID00123", saved.noResi)
        assertEquals("PKT-01", saved.kodePaket)
        assertEquals("Budi Santoso", saved.namaPenerima)
        assertEquals("Jl. Merdeka No. 10", saved.alamatRumah)
        assertNull(saved.noTelp)
        assertEquals("-", saved.noTelpDisplay)
        assertEquals(1_700_000_000_000L, saved.droppedOffAt)
    }

    @Test
    fun `saveDropOff detects duplicate noResi and allows saving when confirmed`() = runTest {
        val dao = FakeDropOffDao()
        val repository = LocalDropOffRepository(dao, clock = { 1_700_000_000_000L })

        val draft = DropOffDraft(
            noResi = "SPXID999",
            kodePaket = "PKT-99",
            namaPenerima = "Siti",
            alamatRumah = "Jl. Melati No. 5",
            noTelp = null
        )

        assertTrue(repository.saveDropOff(draft) is SaveDropOffResult.Success)

        val duplicateResult = repository.saveDropOff(draft.copy(noResi = " spxid999 "))
        assertTrue(duplicateResult is SaveDropOffResult.DuplicateResi)

        val forcedResult = repository.saveDropOff(draft, allowDuplicateResi = true)
        assertTrue(forcedResult is SaveDropOffResult.Success)
        assertEquals(2, repository.observeLatestDropOffs().first().size)
    }

    @Test
    fun `saveDropOff and deleteDropOff handle database exceptions safely`() = runTest {
        val dao = FakeDropOffDao().apply {
            exceptionToThrowOnInsert = IllegalStateException("Disk full")
            exceptionToThrowOnDelete = IllegalStateException("IO error")
        }
        val repository = LocalDropOffRepository(dao)

        val saveResult = repository.saveDropOff(
            DropOffDraft(
                noResi = "SPXID123",
                kodePaket = "PKT-1",
                namaPenerima = "Andi",
                alamatRumah = "Jl. Mawar 2"
            )
        )
        assertTrue(saveResult is SaveDropOffResult.DatabaseError)

        val deleteResult = repository.deleteDropOff(1L)
        assertTrue(deleteResult is DeleteDropOffResult.DatabaseError)
    }

    @Test
    fun `observeDropOffs searches by noResi or namaPenerima ordered newest first`() = runTest {
        val dao = FakeDropOffDao()
        var currentTime = 1_000L
        val repository = LocalDropOffRepository(dao, clock = { currentTime })

        repository.saveDropOff(
            DropOffDraft(
                noResi = "SPX001",
                kodePaket = "K1",
                namaPenerima = "Rina",
                alamatRumah = "Alamat 1"
            )
        )
        currentTime = 2_000L
        repository.saveDropOff(
            DropOffDraft(
                noResi = "SPX002",
                kodePaket = "K2",
                namaPenerima = "Doni",
                alamatRumah = "Alamat 2"
            )
        )

        val all = repository.observeDropOffs("").first()
        assertEquals(listOf("SPX002", "SPX001"), all.map { it.noResi })

        val byResi = repository.observeDropOffs("SPX001").first()
        assertEquals(1, byResi.size)
        assertEquals("Rina", byResi.first().namaPenerima)

        val byName = repository.observeDropOffs("doni").first()
        assertEquals(1, byName.size)
        assertEquals("SPX002", byName.first().noResi)
    }

    @Test
    fun `updateDropOff and updateStatusKlaim persist changes while preserving droppedOffAt`() = runTest {
        val dao = FakeDropOffDao()
        var currentTime = 5_000L
        val repository = LocalDropOffRepository(dao, clock = { currentTime })

        val saveResult = repository.saveDropOff(
            DropOffDraft(
                noResi = "SPX500",
                kodePaket = "K-5",
                namaPenerima = "Lina",
                alamatRumah = "Jl. Lama",
                noTelp = "0812345"
            )
        ) as SaveDropOffResult.Success

        currentTime = 9_000L
        val updateResult = repository.updateDropOff(
            id = saveResult.id,
            draft = DropOffDraft(
                noResi = "SPX500",
                kodePaket = "K-5B",
                namaPenerima = "Lina Marlina",
                alamatRumah = "Jl. Baru No. 9",
                noTelp = "   "
            )
        )
        assertTrue(updateResult is SaveDropOffResult.Success)

        val statusResult = repository.updateStatusKlaim(saveResult.id, StatusKlaim.DIKLAIM)
        assertTrue(statusResult is UpdateStatusResult.Success)

        val updated = repository.getDropOffById(saveResult.id).getOrNull()!!
        assertEquals("K-5B", updated.kodePaket)
        assertEquals("Lina Marlina", updated.namaPenerima)
        assertNull(updated.noTelp)
        assertEquals(StatusKlaim.DIKLAIM, updated.statusKlaim)
        assertEquals(5_000L, updated.droppedOffAt)
        assertEquals(9_000L, updated.updatedAt)
    }

    @Test
    fun `updateDropOff and deleteDropOff clean up replaced or deleted photo files`() = runTest {
        val dao = FakeDropOffDao()
        val photoStorage = FakePhotoStorage()
        val repository = LocalDropOffRepository(dao, photoStorage = photoStorage)

        val created = repository.saveDropOff(
            DropOffDraft(
                noResi = "SPX-PHOTO-1",
                kodePaket = "KP-1",
                namaPenerima = "Tari",
                alamatRumah = "Jl. Melur 3",
                fotoPath = "/app/files/dropoff_photos/old.jpg"
            )
        ) as SaveDropOffResult.Success

        repository.updateDropOff(
            id = created.id,
            draft = DropOffDraft(
                noResi = "SPX-PHOTO-1",
                kodePaket = "KP-1",
                namaPenerima = "Tari",
                alamatRumah = "Jl. Melur 3",
                fotoPath = "/app/files/dropoff_photos/new.jpg"
            )
        )
        assertEquals(listOf("/app/files/dropoff_photos/old.jpg"), photoStorage.deletedPaths)

        val deleteResult = repository.deleteDropOff(created.id)
        assertTrue(deleteResult is DeleteDropOffResult.Success)
        assertEquals(
            listOf("/app/files/dropoff_photos/old.jpg", "/app/files/dropoff_photos/new.jpg"),
            photoStorage.deletedPaths
        )
    }
}
