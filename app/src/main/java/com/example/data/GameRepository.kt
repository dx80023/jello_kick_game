package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.max

data class CompletedRunSummary(
    val mode: GameMode,
    val score: Int,
    val objectsKicked: Int,
    val cleanSwishes: Int,
    val midAirVolleys: Int,
    val maxCombo: Int,
    val heaviestItemName: String,
    val maxSpeedMps: Float,
    val kickedKettlebell: Boolean,
    val kickedMagnet: Boolean,
)

data class RecordedRunResult(
    val isNewBest: Boolean,
    val newlyUnlockedBadges: List<BadgeDefinition>,
)

class GameRepository(private val dao: GameDao) {
    val recentRuns: Flow<List<GameRunEntity>> = dao.observeRecentRuns()

    val playerStats: Flow<PlayerStatsEntity> = dao.observePlayerStats()
        .map { it ?: PlayerStatsEntity() }

    suspend fun recordCompletedRun(summary: CompletedRunSummary): RecordedRunResult {
        val current = dao.getPlayerStatsOnce() ?: PlayerStatsEntity()

        val previousBest = when (summary.mode) {
            GameMode.ARCADE_RUSH -> current.bestArcadeScore
            GameMode.ENDLESS -> current.bestEndlessScore
        }
        val isNewBest = summary.score > 0 && summary.score > previousBest

        val newTotalKicked = current.totalObjectsKicked + summary.objectsKicked
        val newTotalSwishes = current.totalCleanSwishes + summary.cleanSwishes
        val newTotalVolleys = current.totalMidAirVolleys + summary.midAirVolleys
        val newLongestCombo = max(current.longestCombo, summary.maxCombo)
        val newMaxSpeed = max(current.maxLaunchSpeedMps, summary.maxSpeedMps)

        val existingBadges = current.unlockedBadgeIds.toMutableSet()
        val newlyUnlocked = mutableListOf<BadgeDefinition>()

        fun unlock(badge: BadgeDefinition) {
            if (existingBadges.add(badge.id)) {
                newlyUnlocked.add(badge)
            }
        }

        if (newTotalKicked >= 1) unlock(BadgeDefinition.FIRST_YEET)
        if (newTotalSwishes >= 10) unlock(BadgeDefinition.SWISH_MASTER)
        if (newTotalVolleys >= 5) unlock(BadgeDefinition.VOLLEY_ACE)
        if (newLongestCombo >= 5) unlock(BadgeDefinition.COMBO_FIVE)
        if (summary.kickedKettlebell) unlock(BadgeDefinition.HEAVY_LIFTER)
        if (summary.kickedMagnet) unlock(BadgeDefinition.MAGNET_MANIA)
        if (newTotalKicked >= 50) unlock(BadgeDefinition.CENTURY_KICKER)

        val updatedStats = current.copy(
            bestArcadeScore = if (summary.mode == GameMode.ARCADE_RUSH) max(current.bestArcadeScore, summary.score) else current.bestArcadeScore,
            bestEndlessScore = if (summary.mode == GameMode.ENDLESS) max(current.bestEndlessScore, summary.score) else current.bestEndlessScore,
            totalObjectsKicked = newTotalKicked,
            totalCleanSwishes = newTotalSwishes,
            totalMidAirVolleys = newTotalVolleys,
            longestCombo = newLongestCombo,
            maxLaunchSpeedMps = newMaxSpeed,
            unlockedBadgesCsv = existingBadges.joinToString(","),
        )

        dao.insertRun(
            GameRunEntity(
                mode = summary.mode.name,
                score = summary.score,
                objectsKicked = summary.objectsKicked,
                cleanSwishes = summary.cleanSwishes,
                midAirVolleys = summary.midAirVolleys,
                maxCombo = summary.maxCombo,
                heaviestItemName = summary.heaviestItemName,
                maxSpeedMps = summary.maxSpeedMps,
            )
        )
        dao.upsertStats(updatedStats)

        return RecordedRunResult(
            isNewBest = isNewBest,
            newlyUnlockedBadges = newlyUnlocked,
        )
    }

    suspend fun clearRunHistory() {
        dao.clearRuns()
    }
}
