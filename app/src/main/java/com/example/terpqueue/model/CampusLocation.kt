package com.example.terpqueue.model

/**
 * One place on campus that students can check and report crowd levels for.
 *
 * mapsName is the building's full official name, which Google Maps
 * recognizes as the destination for directions (checked for all six).
 */
data class CampusLocation(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val mapsName: String
)
