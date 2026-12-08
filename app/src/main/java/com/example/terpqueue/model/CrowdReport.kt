package com.example.terpqueue.model

/**
 * One crowd report submitted by a user.
 *
 * crowdLevel: 0 (empty) to 100 (packed).
 * comment: an empty string when the user did not write a comment.
 * timestamp: when the report was saved, in milliseconds, set by the Firebase server.
 */
data class CrowdReport(
    val locationId: String,
    val crowdLevel: Int,
    val comment: String,
    val timestamp: Long
)
