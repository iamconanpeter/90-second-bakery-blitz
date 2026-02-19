package com.iamconanpeter.bakeryblitz

import android.content.SharedPreferences
import java.time.LocalDate

class BakeryBlitzProgressManager(private val prefs: SharedPreferences) {
    data class ProgressSnapshot(
        val bestScore: Int,
        val bestStars: Int,
        val streakDays: Int,
        val newBestScore: Boolean,
        val improvedStars: Boolean
    )

    fun recordMenuResult(
        menuId: String,
        score: Int,
        stars: Int,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): ProgressSnapshot {
        val bestScoreBefore = prefs.getInt(KEY_BEST_SCORE, 0)
        val bestScoreNow = maxOf(bestScoreBefore, score)

        val starsKey = "best_stars_$menuId"
        val bestStarsBefore = prefs.getInt(starsKey, 0)
        val bestStarsNow = maxOf(bestStarsBefore, stars)

        val previousStreak = prefs.getInt(KEY_STREAK_DAYS, 0)
        val previousDay = prefs.getLong(KEY_LAST_CLEAR_DAY, Long.MIN_VALUE)
        val streakNow = when {
            previousDay == todayEpochDay -> previousStreak
            previousDay == todayEpochDay - 1L -> previousStreak + 1
            else -> 1
        }

        prefs.edit()
            .putInt(KEY_BEST_SCORE, bestScoreNow)
            .putInt(starsKey, bestStarsNow)
            .putInt(KEY_STREAK_DAYS, streakNow)
            .putLong(KEY_LAST_CLEAR_DAY, todayEpochDay)
            .apply()

        return ProgressSnapshot(
            bestScore = bestScoreNow,
            bestStars = bestStarsNow,
            streakDays = streakNow,
            newBestScore = bestScoreNow > bestScoreBefore,
            improvedStars = bestStarsNow > bestStarsBefore
        )
    }

    fun bestScore(): Int = prefs.getInt(KEY_BEST_SCORE, 0)

    fun bestStars(menuId: String): Int = prefs.getInt("best_stars_$menuId", 0)

    fun streakDays(): Int = prefs.getInt(KEY_STREAK_DAYS, 0)

    companion object {
        private const val KEY_BEST_SCORE = "best_score"
        private const val KEY_STREAK_DAYS = "streak_days"
        private const val KEY_LAST_CLEAR_DAY = "last_clear_day"
    }
}
