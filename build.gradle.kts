// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    // Not applied: only raises the Kotlin compiler used by AGP's built-in Kotlin
    // from 2.2.10 to 2.4.x, which Firebase BoM 35.2.0 libraries require.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.google.services) apply false
}