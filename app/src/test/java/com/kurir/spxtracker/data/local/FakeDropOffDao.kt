package com.kurir.spxtracker.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Fake in-memory [DropOffDao] untuk pengujian unit repository secara cepat dan deterministik.
 */
class FakeDropOffDao : DropOffDao {
    private val records = MutableStateFlow<List<DropOffEntity>>(emptyList())
    private var nextId = 1L

    var exceptionToThrowOnInsert: Throwable? = null
    var exceptionToThrowOnDelete: Throwable? = null

    override fun observeLatestDropOffs(): Flow<List<DropOffEntity>> {
        return records.map { list ->
            list.sortedWith(compareByDescending<DropOffEntity> { it.droppedOffAt }.thenByDescending { it.id })
        }
    }

    override fun observeDropOffs(query: String): Flow<List<DropOffEntity>> {
        return records.map { list ->
            list.filter { entity ->
                query.isEmpty() ||
                    entity.noResi.contains(query, ignoreCase = true) ||
                    entity.kodePaket.contains(query, ignoreCase = true) ||
                    entity.namaPenerima.contains(query, ignoreCase = true) ||
                    entity.alamatRumah.contains(query, ignoreCase = true)
            }.sortedWith(compareByDescending<DropOffEntity> { it.droppedOffAt }.thenByDescending { it.id })
        }
    }

    override suspend fun getDropOffById(id: Long): DropOffEntity? {
        return records.value.firstOrNull { it.id == id }
    }

    override suspend fun findByNoResi(noResi: String): DropOffEntity? {
        return records.value
            .filter { it.noResi.equals(noResi, ignoreCase = true) }
            .maxWithOrNull(compareBy<DropOffEntity> { it.droppedOffAt }.thenBy { it.id })
    }

    override suspend fun insertDropOff(dropOff: DropOffEntity): Long {
        exceptionToThrowOnInsert?.let { throw it }
        val assignedId = if (dropOff.id == 0L) nextId++ else dropOff.id
        val saved = dropOff.copy(id = assignedId)
        records.value = records.value + saved
        return assignedId
    }

    override suspend fun updateDropOff(dropOff: DropOffEntity): Int {
        val exists = records.value.any { it.id == dropOff.id }
        if (!exists) return 0
        records.value = records.value.map { if (it.id == dropOff.id) dropOff else it }
        return 1
    }

    override suspend fun deleteDropOff(dropOff: DropOffEntity): Int {
        exceptionToThrowOnDelete?.let { throw it }
        val before = records.value.size
        records.value = records.value.filterNot { it.id == dropOff.id }
        return before - records.value.size
    }

    override suspend fun deleteDropOffById(id: Long): Int {
        exceptionToThrowOnDelete?.let { throw it }
        val before = records.value.size
        records.value = records.value.filterNot { it.id == id }
        return before - records.value.size
    }
}
