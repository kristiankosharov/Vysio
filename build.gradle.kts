// Top-level build file where you can add configuration options common to all sub-projects/modules.

// AGP's built-in Kotlin is older than LiteRT-LM needs (Kotlin 2.3 or newer); this pins the newer one.
buildscript {
    dependencies { classpath(libs.kotlin.gradle.plugin) }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.kover) apply false
}