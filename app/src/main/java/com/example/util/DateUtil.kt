package com.example.util

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Checks whether content (news article, event, or announcement) is considered "NEW".
 * If published within the last 48 hours (2 days), returns true.
 */
fun isContentNew(publishedAt: LocalDateTime): Boolean {
    val now = LocalDateTime.now()
    val hoursBetween = ChronoUnit.HOURS.between(publishedAt, now)
    // Eğer 48 saatten (2 günden) az bir süre geçmişse true döner ve "YENİ" etiketi görünür
    return hoursBetween in 0..48
}

/**
 * Convenience overload for epoch timestamp in milliseconds.
 */
fun isContentNew(publishedEpochMillis: Long): Boolean {
    val publishedAt = LocalDateTime.ofInstant(
        Instant.ofEpochMilli(publishedEpochMillis),
        ZoneId.systemDefault()
    )
    return isContentNew(publishedAt)
}
