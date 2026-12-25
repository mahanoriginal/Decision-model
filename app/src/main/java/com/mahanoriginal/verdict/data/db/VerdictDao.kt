package com.mahanoriginal.verdict.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VerdictDao {
    @Query("SELECT * FROM verdicts ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<VerdictEntity>>

    @Query(
        """
        SELECT * FROM verdicts
        WHERE title LIKE '%' || :query || '%'
           OR rawRamble LIKE '%' || :query || '%'
           OR mainVerdictHeadline LIKE '%' || :query || '%'
        ORDER BY createdAtMillis DESC
        """
    )
    fun search(query: String): Flow<List<VerdictEntity>>

    @Query("SELECT * FROM verdicts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VerdictEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: VerdictEntity): Long

    @Query("DELETE FROM verdicts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
