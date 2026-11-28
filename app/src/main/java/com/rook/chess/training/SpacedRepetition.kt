package com.rook.chess.training

import java.time.LocalDate

enum class RecallRating { AGAIN, HARD, GOOD, EASY }

data class ReviewCard(
    val id: String,
    val prompt: String,
    val answer: String,
    val intervalDays: Int = 0,
    val easeFactor: Double = 2.5,
    val repetitions: Int = 0,
    val dueDate: LocalDate = LocalDate.now()
) {
    fun review(rating: RecallRating, today: LocalDate = LocalDate.now()): ReviewCard {
        if (rating == RecallRating.AGAIN) {
            return copy(intervalDays = 1, repetitions = 0, dueDate = today.plusDays(1))
        }
        val nextRepetitions = repetitions + 1
        val nextInterval = when (nextRepetitions) {
            1 -> 1
            2 -> 3
            else -> (intervalDays * updatedEase(rating)).toInt().coerceAtLeast(intervalDays + 1)
        }
        return copy(
            repetitions = nextRepetitions,
            intervalDays = nextInterval,
            easeFactor = updatedEase(rating),
            dueDate = today.plusDays(nextInterval.toLong())
        )
    }

    private fun updatedEase(rating: RecallRating): Double {
        val adjustment = when (rating) {
            RecallRating.AGAIN -> -0.2
            RecallRating.HARD -> -0.15
            RecallRating.GOOD -> 0.0
            RecallRating.EASY -> 0.15
        }
        return (easeFactor + adjustment).coerceAtLeast(1.3)
    }
}

object ReviewQueue {
    fun due(cards: List<ReviewCard>, today: LocalDate = LocalDate.now()): List<ReviewCard> =
        cards.filter { !it.dueDate.isAfter(today) }.sortedWith(
            compareBy<ReviewCard> { it.dueDate }.thenBy { it.repetitions }
        )
}
