package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class GameMode(val displayName: String) {
    ARCADE_RUSH("Arcade Rush"),
    ENDLESS("3-Strike Endless"),
}

enum class BadgeDefinition(
    val id: String,
    val title: String,
    val description: String,
) {
    FIRST_YEET("FIRST_YEET", "First Window Yeet", "Kick your very first household object out the window."),
    SWISH_MASTER("SWISH_MASTER", "Clean Swish Pro", "Score 10 Clean Swishes without touching the window frame."),
    VOLLEY_ACE("VOLLEY_ACE", "Mid-Air Volley Ace", "Save a bounced shot with 5 total Mid-Air Volleys."),
    COMBO_FIVE("COMBO_FIVE", "5x Gelatin Fury", "Reach a 5x combo streak in a single run."),
    HEAVY_LIFTER("HEAVY_LIFTER", "Heavy Metal Kicker", "Successfully kick the 5.0 kg Cast Kettlebell out the window."),
    MAGNET_MANIA("MAGNET_MANIA", "Magnetic Personality", "Send the Horseshoe Magnet flying out the window."),
    CENTURY_KICKER("CENTURY_KICKER", "Apartment Menace", "Kick 50 household objects out the window across all runs."),
}

@Entity(tableName = "game_runs")
data class GameRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mode: String,
    val score: Int,
    val objectsKicked: Int,
    val cleanSwishes: Int,
    val midAirVolleys: Int,
    val maxCombo: Int,
    val heaviestItemName: String,
    val maxSpeedMps: Float,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "player_stats")
data class PlayerStatsEntity(
    @PrimaryKey val id: Int = 1,
    val bestArcadeScore: Int = 0,
    val bestEndlessScore: Int = 0,
    val totalObjectsKicked: Int = 0,
    val totalCleanSwishes: Int = 0,
    val totalMidAirVolleys: Int = 0,
    val longestCombo: Int = 0,
    val maxLaunchSpeedMps: Float = 0f,
    val unlockedBadgesCsv: String = "",
) {
    val unlockedBadgeIds: Set<String>
        get() = unlockedBadgesCsv.split(",").filter { it.isNotBlank() }.toSet()
}
