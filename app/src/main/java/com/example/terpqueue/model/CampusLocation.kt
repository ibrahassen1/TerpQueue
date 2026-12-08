package com.example.terpqueue.model

/**
 * One place on campus that students can check and report crowd levels for.
 *
 * latitude/longitude are approximate and are only used to open directions
 * in a maps app.
 */
data class CampusLocation(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val latitude: Double,
    val longitude: Double
)
