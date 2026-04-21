package com.mkh.applanguagedetector.detector

import com.mkh.applanguagedetector.model.FrameworkDetails
import com.mkh.applanguagedetector.model.FrameworkType
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

object FrameworkDetector {

    fun detectFramework(sourceDir: String): FrameworkDetails {
        val file = File(sourceDir)
        if (!file.exists()) return FrameworkDetails.NOT_SCANNED

        val markers = mutableListOf<String>()
        val libraries = mutableSetOf<String>()
        var detectedType = FrameworkType.UNKNOWN
        var language = "Unknown"
        var confidence = 0
        var frameworkVersion: String? = null
        var languageVersion: String? = null
        var isObfuscated = false
        var dexCount = 0
        var abi = "Unknown"
        var isBundle = false
        val sizeMetrics = mutableMapOf<String, Long>()

        try {
            ZipFile(file).use { zip ->
                val entries = zip.entries().asSequence().toList()
                val entryNames = entries.map { it.name }
                val soFiles = entryNames.filter { it.endsWith(".so") }.map { it.substringAfterLast("/") }.toSet()

                // 1. Size Metrics Calculation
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
                sizeMetrics["Code"] = codeSize
                sizeMetrics["Assets"] = assetSize
                sizeMetrics["Resources"] = resSize
                sizeMetrics["Native Libs"] = nativeSize

                // 2. ABI & Architecture Detection
                val abiList = entryNames.filter { it.startsWith("lib/") }
                    .map { it.split("/")[1] }
                    .distinct()
                abi = if (abiList.isNotEmpty()) abiList.joinToString(", ") else "Universal/No Native"

                // 2. Package Type & DEX Analysis
                isBundle = entryNames.any { it.contains("split_config") }
                dexCount = entryNames.count { it.endsWith(".dex") }
                
                // 3. Obfuscation Detection (Heuristic)
                isObfuscated = entryNames.any { it.matches(Regex(".*/[a-z]\\.class")) } || 
                               entryNames.any { it.contains("proguard") } ||
                               (dexCount > 1 && !entryNames.any { it.contains("androidx/compose") })

                // 4. Flutter Detection & Package Extraction
                if (soFiles.contains("libflutter.so") || soFiles.contains("libapp.so")) {
                    detectedType = FrameworkType.FLUTTER
                    language = "Dart"
                    confidence = 100
                    markers.add("Found libflutter.so")
                    
                    // Detect Flutter/Dart Versions
                    frameworkVersion = detectFlutterVersion(zip, entryNames)
                    languageVersion = detectDartVersion(zip, entryNames)

                    // Senior Way: Dynamic package extraction from assets and plugins
                    extractFlutterPackages(entryNames, soFiles, libraries)
                }
                // 2. React Native Detection (Hermes, JSC, Expo)
                else if (soFiles.contains("libreactnativejni.so") || entryNames.any { it.contains("assets/index.android.bundle") }) {
                    detectedType = FrameworkType.REACT_NATIVE
                    language = "JavaScript / TypeScript"
                    confidence = 100
                    
                    if (soFiles.contains("libhermes.so")) markers.add("Engine: Hermes")
                    else if (soFiles.contains("libjsc.so")) markers.add("Engine: JavaScriptCore")
                    
                    if (entryNames.any { it.contains("expo") }) {
                        markers.add("Framework: Expo")
                        libraries.add("Expo")
                    }
                    
                    extractReactNativePackages(entryNames, soFiles, libraries)
                }
                // 3. Unity Detection
                else if (soFiles.contains("libunity.so") || entryNames.any { it.contains("assets/bin/Data") }) {
                    detectedType = FrameworkType.UNITY
                    language = "C#"
                    confidence = 100
                    markers.add("Found Unity engine")
                    libraries.addAll(soFiles.filter { it.contains("unity") })
                }
                // 4. Jetpack Compose Detection
                else if (entryNames.any { it.contains("META-INF/androidx.compose") }) {
                    detectedType = FrameworkType.COMPOSE
                    language = "Kotlin"
                    confidence = 100
                    libraries.add("Jetpack Compose")
                    libraries.add("Material 3")
                }
                // 5. Xamarin / MAUI Detection
                else if (soFiles.contains("libmonodroid.so") || entryNames.any { it.contains("assemblies/") }) {
                    detectedType = FrameworkType.XAMARIN
                    language = "C#"
                    confidence = 95
                    if (entryNames.any { it.contains("Microsoft.Maui") }) {
                        markers.add("Framework: .NET MAUI")
                        libraries.add("MAUI")
                    } else {
                        markers.add("Framework: Xamarin.Forms")
                    }
                }
                // 6. Cordova / PhoneGap / Ionic
                else if (entryNames.any { it.contains("assets/www/cordova.js") || it.contains("assets/www/index.html") }) {
                    val content = entryNames.filter { it.startsWith("assets/www/") }
                    detectedType = if (content.any { it.contains("ionic") }) FrameworkType.CAPACITOR else FrameworkType.IONIC_CORDOVA
                    language = "Web Tech (JS/TS)"
                    confidence = 90
                    markers.add("Hybrid Web Container")
                }
                // 7. KMP (Kotlin Multiplatform)
                else if (soFiles.contains("libnative.so") && entryNames.any { it.contains("kotlin") }) {
                    detectedType = FrameworkType.KMP
                    language = "Kotlin"
                    confidence = 85
                    libraries.add("Kotlin Multiplatform")
                }
                // Default to Native
                else {
                    detectedType = FrameworkType.NATIVE
                    val isKotlin = entryNames.any { it.contains("kotlin/") }
                    language = if (isKotlin) "Kotlin" else "Java"
                    confidence = 90
                    
                    if (isKotlin) {
                        languageVersion = detectKotlinVersion(zip, entryNames)
                    }
                }

                // Global Senior Library Scanner (Iterate once for all markers)
                scanGlobalLibraries(entryNames, soFiles, libraries)
            }
        } catch (e: Exception) {
            return FrameworkDetails(FrameworkType.UNKNOWN, 0, listOf("Error: ${e.message}"), "Error")
        }

        return FrameworkDetails(
            type = detectedType,
            confidence = confidence,
            markers = markers,
            language = language,
            libraries = libraries.toList().sorted(),
            frameworkVersion = frameworkVersion,
            languageVersion = languageVersion,
            isObfuscated = isObfuscated,
            dexCount = dexCount,
            abi = abi,
            isBundle = isBundle,
            sizeMetrics = sizeMetrics
        )
    }

    private fun detectFlutterVersion(zip: ZipFile, entries: List<String>): String? {
        // Try to find version in version.json
        entries.find { it.endsWith("version.json") }?.let { name ->
            zip.getEntry(name)?.let { entry ->
                zip.getInputStream(entry).bufferedReader().use { reader ->
                    val content = reader.readText()
                    // Simple regex to find "flutter_version": "x.x.x"
                    val regex = "\"flutter_version\"\\s*:\\s*\"([^\"]+)\"".toRegex()
                    return regex.find(content)?.groupValues?.get(1)
                }
            }
        }
        return null
    }

    private fun detectDartVersion(zip: ZipFile, entries: List<String>): String? {
        // Dart version is often embedded in libflutter.so, but hard to read without native tools
        // We can check for dart-sdk markers if available
        return null 
    }

    private fun detectKotlinVersion(zip: ZipFile, entries: List<String>): String? {
        entries.find { it.contains("kotlin-stdlib") && it.endsWith(".version") }?.let { name ->
            zip.getEntry(name)?.let { entry ->
                zip.getInputStream(entry).bufferedReader().use { it.readText().trim() }
            }
        }
        return null
    }

    private fun extractFlutterPackages(entries: List<String>, soFiles: Set<String>, libs: MutableSet<String>) {
        // Dynamic extraction from asset paths
        entries.forEach { entry ->
            if (entry.startsWith("assets/flutter_assets/packages/")) {
                val pkg = entry.substringAfter("packages/").substringBefore("/")
                if (pkg.isNotEmpty()) {
                    libs.add(pkg.replace("_", " ").split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } })
                }
            }
        }
        // Extract from plugin .so files
        soFiles.forEach { so ->
            if (so.startsWith("lib") && so != "libflutter.so" && so != "libapp.so") {
                val name = so.removePrefix("lib").removeSuffix(".so")
                libs.add(name.split("_").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } })
            }
        }
        
        // Markers for popular packages that don't have assets/so files
        if (entries.any { it.contains("provider") }) libs.add("Provider")
        if (entries.any { it.contains("riverpod") }) libs.add("Riverpod")
        if (entries.any { it.contains("getx") }) libs.add("GetX")
    }

    private fun extractReactNativePackages(entries: List<String>, soFiles: Set<String>, libs: MutableSet<String>) {
        val markers = mapOf(
            "reanimated" to "Reanimated",
            "gesturehandler" to "Gesture Handler",
            "screens" to "Screens",
            "navigation" to "React Navigation",
            "vectoricons" to "Vector Icons",
            "lottie" to "Lottie (RN)"
        )
        
        entries.forEach { entry ->
            markers.forEach { (key, value) ->
                if (entry.contains(key, ignoreCase = true)) libs.add(value)
            }
        }
    }

    private fun scanGlobalLibraries(entries: List<String>, soFiles: Set<String>, libs: MutableSet<String>) {
        val commonMarkers = mapOf(
            "firebase" to "Firebase",
            "okhttp3" to "OkHttp",
            "retrofit2" to "Retrofit",
            "androidx/room" to "Room",
            "dagger/hilt" to "Hilt",
            "com/google/dagger" to "Dagger",
            "org/koin" to "Koin",
            "com/bumptech/glide" to "Glide",
            "coil/" to "Coil",
            "airbnb/lottie" to "Lottie",
            "google/gson" to "Gson",
            "kotlinx/serialization" to "Kotlinx Serialization",
            "kotlinx/coroutines" to "Coroutines",
            "io/reactivex" to "RxJava",
            "admob" to "AdMob",
            "com/google/android/gms/maps" to "Google Maps",
            "com/google/android/gms/location" to "Google Location",
            "androidx/navigation" to "Jetpack Navigation",
            "androidx/paging" to "Paging",
            "androidx/work" to "WorkManager",
            "io/ktor" to "Ktor",
            "facebook" to "Facebook SDK",
            "adjust" to "Adjust",
            "appsflyer" to "AppsFlyer",
            "unity3d/ads" to "Unity Ads",
            "com/squareup/picasso" to "Picasso",
            "io/realm" to "Realm",
            "com/bugsnag" to "Bugsnag",
            "com/instabug" to "Instabug"
        )

        // Single pass search for efficiency
        entries.forEach { entry ->
            commonMarkers.forEach { (marker, name) ->
                if (entry.contains(marker, ignoreCase = true)) libs.add(name)
            }
        }
        
        if (soFiles.any { it.contains("sqlite") }) libs.add("SQLite")
    }
}
