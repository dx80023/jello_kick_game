package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM game_runs ORDER BY createdAtMillis DESC LIMIT 50")
    fun observeRecentRuns(): Flow<List<GameRunEntity>>

    @Query("SELECT * FROM player_stats WHERE id = 1")
    fun observePlayerStats(): Flow<PlayerStatsEntity?>

    @Query("SELECT * FROM player_stats WHERE id = 1")
    suspend fun getPlayerStatsOnce(): PlayerStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRun(run: GameRunEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStats(stats: PlayerStatsEntity)

    @Query("DELETE FROM game_runs")
    suspend fun clearRuns()
}
