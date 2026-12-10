package com.example.terpqueue.model

data class CrowdReport(
    val locationId: String,
    val crowdLevel: Int,
    val comment: String,
    val timestamp: Long
)
