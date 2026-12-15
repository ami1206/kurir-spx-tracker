package com.kurir.spxtracker.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object untuk operasi CRUD dan pencarian riwayat drop-off pada Room.
 */
@Dao
interface DropOffDao {

    @Query("SELECT * FROM dropoffs ORDER BY dropped_off_at DESC, id DESC")
    fun observeLatestDropOffs(): Flow<List<DropOffEntity>>

    @Query(
        """
        SELECT * FROM dropoffs
        WHERE (:query = ''
               OR no_resi LIKE '%' || :query || '%'
               OR kode_paket LIKE '%' || :query || '%'
               OR nama_penerima LIKE '%' || :query || '%'
               OR alamat_rumah LIKE '%' || :query || '%')
        ORDER BY dropped_off_at DESC, id DESC
        """
    )
    fun observeDropOffs(query: String): Flow<List<DropOffEntity>>

    @Query("SELECT * FROM dropoffs WHERE id = :id LIMIT 1")
    suspend fun getDropOffById(id: Long): DropOffEntity?

    @Query(
        """
        SELECT * FROM dropoffs
        WHERE no_resi = :noResi COLLATE NOCASE
        ORDER BY dropped_off_at DESC, id DESC
        LIMIT 1
        """
    )
    suspend fun findByNoResi(noResi: String): DropOffEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDropOff(dropOff: DropOffEntity): Long

    @Update
    suspend fun updateDropOff(dropOff: DropOffEntity): Int

    @Delete
    suspend fun deleteDropOff(dropOff: DropOffEntity): Int

    @Query("DELETE FROM dropoffs WHERE id = :id")
    suspend fun deleteDropOffById(id: Long): Int
}
