package com.mkh.applanguagedetector.detector

import com.mkh.applanguagedetector.model.FrameworkDetails
import com.mkh.applanguagedetector.model.FrameworkType
import java.io.File
import java.util.zip.ZipFile
import java.util.Locale

object FrameworkDetector {

    fun detectFramework(sourceDir: String): FrameworkDetails {
        return detectFrameworks(listOf(sourceDir))
    }

    fun detectFrameworks(paths: List<String>): FrameworkDetails {
        val markers = mutableListOf<String>()
        val libraries = mutableSetOf<String>()
        var detectedType = FrameworkType.UNKNOWN
        var language = "Unknown"
        var confidence = 0
        var frameworkVersion: String? = null
        var isObfuscated = false
        var dexCount = 0
        var abi = "Unknown"
        var isBundle = false
        val sizeMetrics = mutableMapOf<String, Long>()

        try {
            paths.forEach { path ->
                val file = File(path)
                if (!file.exists()) return@forEach

                ZipFile(file).use { zip ->
                    val entries = zip.entries().asSequence().toList()
                    val entryNames = entries.map { it.name }
                    val soFiles = entryNames.filter { it.endsWith(".so") }.map { it.substringAfterLast("/") }.toSet()

                    if (entryNames.any { it.contains("split_config") }) isBundle = true

                    // 1. Size Metrics
                    var codeSize = 0L
                    var assetSize = 0L
                    var resSize = 0L
                    var nativeSize = 0L

                    entries.forEach { entry ->
                        val size = entry.size
                        when {
                            entry.name.endsWith(".dex") -> codeSize += size
                            entry.name.startsWith("assets/") -> assetSize += size
                            entry.name.startsWith("res/") || entry.name == "resources.arsc" -> resSize += size
                            entry.name.endsWith(".so") -> nativeSize += size
                        }
                    }
                    sizeMetrics["Code"] = sizeMetrics.getOrDefault("Code", 0L) + codeSize
                    sizeMetrics["Assets"] = sizeMetrics.getOrDefault("Assets", 0L) + assetSize
                    sizeMetrics["Resources"] = sizeMetrics.getOrDefault("Resources", 0L) + resSize
                    sizeMetrics["Native Libs"] = sizeMetrics.getOrDefault("Native Libs", 0L) + nativeSize

                    // 2. ABI detection
                    val abiList = entryNames.filter { it.startsWith("lib/") }
                        .map { it.split("/")[1] }
                        .distinct()
                    if (abiList.isNotEmpty()) {
                        val currentAbis = if (abi == "Unknown") emptySet() else abi.split(", ").toSet()
                        abi = (currentAbis + abiList).distinct().joinToString(", ")
                    }

                    dexCount += entryNames.count { it.endsWith(".dex") }
                    
                    // 3. Deep Framework Detection
                    
                    // --- FLUTTER ---
                    if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE || detectedType == FrameworkType.FLUTTER) {
                        if (soFiles.contains("libflutter.so") || soFiles.contains("libapp.so") || 
                            entryNames.any { it.contains("flutter_assets") }) {
                            detectedType = FrameworkType.FLUTTER
                            language = "Dart"
                            confidence = 100
                            if (!markers.contains("Flutter Engine")) markers.add("Flutter Engine")
                            frameworkVersion = frameworkVersion ?: detectFlutterVersion(zip, entryNames)
                            extractFlutterPackages(zip, entryNames, soFiles, libraries)
                        }
                    }

                    // --- REACT NATIVE ---
                    if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE) {
                        if (soFiles.contains("libreactnativejni.so") || soFiles.contains("libhermes.so") || 
                            entryNames.any { it.contains("index.android.bundle") }) {
                            detectedType = FrameworkType.REACT_NATIVE
                            language = "JavaScript"
                            confidence = 100
                            if (soFiles.contains("libhermes.so")) markers.add("Hermes Engine")
                            extractReactNativePackages(entryNames, soFiles, libraries)
                        }
                    }

                    // --- UNITY ---
                    if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE) {
                        if (soFiles.contains("libunity.so") || entryNames.any { it.contains("assets/bin/Data/") }) {
                            detectedType = FrameworkType.UNITY
                            language = "C#"
                            confidence = 100
                            markers.add("Unity Engine")
                        }
                    }

                    // --- MAUI / XAMARIN ---
                    if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE) {
                        if (soFiles.contains("libmonosgen-2.0.so") || entryNames.any { it.contains("Xamarin.Forms") }) {
                            if (entryNames.any { it.contains("Microsoft.Maui") }) {
                                detectedType = FrameworkType.MAUI
                                language = "C# (MAUI)"
                            } else {
                                detectedType = FrameworkType.XAMARIN
                                language = "C#"
                            }
                            confidence = 100
                        }
                    }

                    // --- GODOT ---
                    if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE) {
                        if (soFiles.contains("libgodot_android.so") || entryNames.any { it.endsWith(".pck") }) {
                            detectedType = FrameworkType.GODOT
                            language = "GDScript/C#"
                            confidence = 100
                        }
                    }

                    // --- UNREAL ENGINE ---
                    if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE) {
                        if (soFiles.any { it.contains("libUE4.so") || it.contains("libUnreal.so") }) {
                            detectedType = FrameworkType.UNREAL
                            language = "C++"
                            confidence = 100
                        }
                    }

                    // --- COCOS2D ---
                    if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE) {
                        if (soFiles.contains("libcocos2dlua.so") || soFiles.contains("libcocos2djs.so") || soFiles.contains("libcocos2dcpp.so")) {
                            detectedType = FrameworkType.COCOS2D
                            language = if (soFiles.contains("libcocos2dlua.so")) "Lua" else if (soFiles.contains("libcocos2djs.so")) "JavaScript" else "C++"
                            confidence = 100
                        }
                    }

                    // --- NATIVESCRIPT ---
                    if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE) {
                        if (soFiles.contains("libNativeScript.so") || entryNames.any { it.contains("assets/app/tns_modules") }) {
                            detectedType = FrameworkType.NATIVESCRIPT
                            language = "JavaScript/TypeScript"
                            confidence = 100
                        }
                    }

                    // --- KMP (KOTLIN MULTIPLATFORM) ---
                    if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE) {
                        if (entryNames.any { it.contains("libshared.so") || it.contains("composeApp") }) {
                            detectedType = FrameworkType.KMP
                            language = "Kotlin"
                            confidence = 90
                            markers.add("Kotlin Multiplatform")
                        }
                    }

                    // --- QT ---
                    if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE) {
                        if (soFiles.contains("libplugins_platforms_android_libqtforandroid.so") || soFiles.contains("libQt5Core.so") || soFiles.contains("libQt6Core.so")) {
                            detectedType = FrameworkType.QT
                            language = "C++"
                            confidence = 100
                        }
                    }

                    // --- ADOBE AIR ---
                    if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE) {
                        if (entryNames.any { it.contains("assets/META-INF/AIR/") } || soFiles.contains("lib_adobe_air.so")) {
                            detectedType = FrameworkType.AIR
                            language = "ActionScript"
                            confidence = 100
                        }
                    }

                    // --- JETPACK COMPOSE ---
                    if (entryNames.any { it.contains("androidx.compose") || it.contains("META-INF/androidx.compose") }) {
                        if (detectedType == FrameworkType.UNKNOWN || detectedType == FrameworkType.NATIVE) {
                            detectedType = FrameworkType.COMPOSE
                            language = "Kotlin"
                            confidence = 100
                            libraries.add("Jetpack Compose")
                        }
                    }

                    // --- NATIVE DETECTION (KOTLIN VS JAVA) ---
                    if (detectedType == FrameworkType.UNKNOWN) {
                        val hasKotlin = entryNames.any { it.contains("kotlin/") || it.contains("kotlinx/") || it.contains("META-INF/kotlin") }
                        if (dexCount > 0 || soFiles.isNotEmpty()) {
                            detectedType = FrameworkType.NATIVE
                            language = if (hasKotlin) "Kotlin" else "Java"
                            confidence = 95
                        }
                    }

                    // Obfuscation check
                    if (!isObfuscated) {
                        isObfuscated = entryNames.any { it.contains("proguard") || it.contains("mapping.txt") }
                    }

                    scanGlobalLibraries(entryNames, soFiles, libraries)
                }
            }
        } catch (e: Exception) {
            markers.add("Scan Error: ${e.message}")
        }

        return FrameworkDetails(
            type = if (detectedType == FrameworkType.UNKNOWN && dexCount > 0) FrameworkType.NATIVE else detectedType,
            confidence = if (confidence == 0 && dexCount > 0) 90 else confidence,
            markers = markers.distinct(),
            language = if (language == "Unknown" && dexCount > 0) "Java/Kotlin" else language,
            libraries = libraries.toList().sorted(),
            frameworkVersion = frameworkVersion,
            isObfuscated = isObfuscated,
            dexCount = dexCount,
            abi = abi,
            isBundle = isBundle,
            sizeMetrics = sizeMetrics
        )
    }

    private fun detectFlutterVersion(zip: ZipFile, entries: List<String>): String? {
        entries.find { it.endsWith("version.json") }?.let { name ->
            zip.getEntry(name)?.let { entry ->
                try {
                    zip.getInputStream(entry).bufferedReader().use { reader ->
                        val content = reader.readText()
                        val regex = "\"flutter_version\"\\s*:\\s*\"([^\"]+)\"".toRegex()
                        return regex.find(content)?.groupValues?.get(1)
                    }
                } catch (e: Exception) { null }
            }
        }
        return null
    }

    private fun extractFlutterPackages(zip: ZipFile, entries: List<String>, soFiles: Set<String>, libs: MutableSet<String>) {
        // 1. Direct package folder markers
        entries.forEach { entry ->
            if (entry.startsWith("assets/flutter_assets/packages/")) {
                val pkg = entry.substringAfter("packages/").substringBefore("/")
                if (pkg.isNotEmpty() && pkg != "flutter") {
                    libs.add("flutter:$pkg")
                }
            }
        }
        
        // 2. Scan AssetManifest.json for more hidden packages
        entries.find { it.endsWith("AssetManifest.json") }?.let { name ->
            zip.getEntry(name)?.let { entry ->
                try {
                    zip.getInputStream(entry).bufferedReader().use { reader ->
                        val content = reader.readText()
                        val regex = "packages/([^/]+)/".toRegex()
                        regex.findAll(content).forEach { match ->
                            val pkg = match.groupValues[1]
                            if (pkg != "flutter") libs.add("flutter:$pkg")
                        }
                    }
                } catch (e: Exception) {}
            }
        }

        // 3. Extract from plugin so files
        soFiles.forEach { so ->
            if (so.startsWith("lib") && (so.endsWith("_plugin.so") || so.contains("flutter_plugin"))) {
                val name = so.removePrefix("lib").removeSuffix("_plugin.so").replace("_plugin", "")
                libs.add("flutter:$name")
            }
        }
    }

    private fun extractReactNativePackages(entries: List<String>, soFiles: Set<String>, libs: MutableSet<String>) {
        if (soFiles.contains("libhermes.so")) libs.add("Hermes Engine")
        if (entries.any { it.contains("expo") }) libs.add("Expo Framework")
    }

    private fun scanGlobalLibraries(entries: List<String>, soFiles: Set<String>, libs: MutableSet<String>) {
        val rules = mapOf(
            "firebase" to "Firebase",
            "okhttp3" to "OkHttp",
            "retrofit2" to "Retrofit",
            "androidx/room" to "Room DB",
            "dagger/hilt" to "Hilt DI",
            "glide" to "Glide",
            "coil" to "Coil",
            "lottie" to "Lottie",
            "admob" to "Google AdMob",
            "facebook" to "Facebook SDK",
            "adjust" to "Adjust",
            "appsflyer" to "AppsFlyer",
            "instabug" to "Instabug",
            "bugsnag" to "Bugsnag"
        )
        entries.forEach { entry ->
            rules.forEach { (marker, name) ->
                if (entry.contains(marker, ignoreCase = true)) libs.add(name)
            }
        }
    }
}
