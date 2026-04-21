package com.mkh.applanguagedetector.model

import android.graphics.Bitmap

data class AppInfo(
    val packageName: String,
    val appName: String,
    val icon: Bitmap?,
    val sourceDir: String,
    val framework: FrameworkDetails = FrameworkDetails.NOT_SCANNED,
    val version: String = "",
    val installTime: Long = 0,
    val isSystemApp: Boolean = false,
    val minSdk: Int = 0,
    val targetSdk: Int = 0,
    val permissions: List<String> = emptyList()
)

data class FrameworkDetails(
    val type: FrameworkType,
    val confidence: Int, // 0-100
    val markers: List<String> = emptyList(),
    val language: String = "Unknown",
    val libraries: List<String> = emptyList(),
    val frameworkVersion: String? = null,
    val languageVersion: String? = null,
    val isObfuscated: Boolean = false,
    val dexCount: Int = 0,
    val abi: String = "Unknown",
    val isBundle: Boolean = false,
    val sizeMetrics: Map<String, Long> = emptyMap()
) {
    companion object {
        val NOT_SCANNED = FrameworkDetails(FrameworkType.UNKNOWN, 0, language = "Not Scanned")
        val NATIVE = FrameworkDetails(FrameworkType.NATIVE, 90, language = "Java/Kotlin")
    }
}

enum class FrameworkType {
    NATIVE,
    COMPOSE,
    FLUTTER,
    REACT_NATIVE,
    UNITY,
    XAMARIN,
    IONIC_CORDOVA,
    CAPACITOR,
    KMP,
    GODOT,
    UNREAL,
    COCOS2D,
    NATIVESCRIPT,
    CORONA,
    TITANIUM,
    MAUI,
    QT,
    AIR,
    UNKNOWN
}
