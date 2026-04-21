package com.mkh.applanguagedetector

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.PackageInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mkh.applanguagedetector.detector.FrameworkDetector
import com.mkh.applanguagedetector.model.AppInfo
import com.mkh.applanguagedetector.ui.screens.AppDetailScreen
import com.mkh.applanguagedetector.ui.screens.AppListScreen
import com.mkh.applanguagedetector.ui.theme.AppLensTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var isDarkMode by remember { mutableStateOf(true) }

            AppLensTheme(darkTheme = isDarkMode) {
                val navController = rememberNavController()
                val scope = rememberCoroutineScope()
                var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
                var isLoading by remember { mutableStateOf(true) }
                var showSystemApps by remember { mutableStateOf(false) }

                val apkPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri: Uri? ->
                    uri?.let {
                        scope.launch {
                            isLoading = true
                            val appInfo = processExternalApk(it)
                            if (appInfo != null) {
                                apps = listOf(appInfo) + apps
                                navController.navigate("detail/${appInfo.packageName}")
                            }
                            isLoading = false
                        }
                    }
                }

                // Load apps when showSystemApps changes
                LaunchedEffect(showSystemApps) {
                    isLoading = true
                    apps = loadAndScanApps(showSystemApps)
                    isLoading = false
                }

                NavHost(navController = navController, startDestination = "list") {
                    composable("list") {
                        AppListScreen(
                            apps = apps,
                            isLoading = isLoading,
                            onAppClick = { app ->
                                navController.navigate("detail/${app.packageName}")
                            },
                            onRefresh = {
                                scope.launch {
                                    isLoading = true
                                    apps = loadAndScanApps(showSystemApps)
                                    isLoading = false
                                }
                            },
                            onPickApk = { apkPickerLauncher.launch("application/vnd.android.package-archive") },
                            onExtractApk = { app ->
                                scope.launch {
                                    extractApk(app)
                                }
                            },
                            isShowingSystemApps = showSystemApps,
                            onToggleSystemApps = { checked -> showSystemApps = checked },
                            isDarkMode = isDarkMode,
                            onToggleTheme = { isDarkMode = !isDarkMode }
                        )
                    }
                    composable("detail/{packageName}") { backStackEntry ->
                        val pkgName = backStackEntry.arguments?.getString("packageName")
                        val app = apps.find { it.packageName == pkgName }
                        if (app != null) {
                            AppDetailScreen(app = app, onBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }

    private fun extractApk(app: AppInfo) {
        try {
            val sourceFile = File(app.sourceDir)
            val destinationFile = File(getExternalFilesDir(null), "${app.appName.replace("[^a-zA-Z0-9]".toRegex(), "_")}_${app.version}.apk")
            
            sourceFile.copyTo(destinationFile, overwrite = true)
            
            val uri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                destinationFile
            )
            
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Share/Save APK"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private suspend fun loadAndScanApps(includeSystem: Boolean): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = packageManager
        // Optimized: Only get basic info first to avoid huge memory/time overhead
        val installedApps = pm.getInstalledPackages(0) 
        
        installedApps.mapNotNull { pkg ->
            val app = pkg.applicationInfo ?: return@mapNotNull null
            val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (isSystem && !includeSystem) return@mapNotNull null
            
            AppInfo(
                packageName = pkg.packageName,
                appName = app.loadLabel(pm).toString(),
                icon = app.loadIcon(pm), // Load icon here
                sourceDir = app.sourceDir,
                version = pkg.versionName ?: "Unknown",
                installTime = pkg.firstInstallTime,
                isSystemApp = isSystem,
                minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) app.minSdkVersion else 0,
                targetSdk = app.targetSdkVersion,
                permissions = emptyList() // Delay permissions to detail screen for speed
            ).let { info ->
                val detection = FrameworkDetector.detectFramework(app.sourceDir)
                info.copy(framework = detection)
            }
        }.sortedBy { it.appName }
    }

    private suspend fun processExternalApk(uri: Uri): AppInfo? = withContext(Dispatchers.IO) {
        try {
            val contentResolver = contentResolver
            val fileName = getFileName(uri) ?: "temp_scan.apk"
            val tempFile = File(cacheDir, fileName)
            
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }

            val pm = packageManager
            val packageInfo = pm.getPackageArchiveInfo(tempFile.absolutePath, PackageManager.GET_PERMISSIONS)
            
            if (packageInfo != null) {
                val appInfo = packageInfo.applicationInfo
                val appLabel = appInfo?.let { 
                    it.sourceDir = tempFile.absolutePath
                    it.publicSourceDir = tempFile.absolutePath
                    it.loadLabel(pm).toString()
                } ?: fileName
                
                val detection = FrameworkDetector.detectFramework(tempFile.absolutePath)
                
                return@withContext AppInfo(
                    packageName = packageInfo.packageName,
                    appName = "[APK] $appLabel",
                    icon = null,
                    sourceDir = tempFile.absolutePath,
                    framework = detection,
                    version = packageInfo.versionName ?: "Unknown",
                    minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo?.minSdkVersion ?: 0 else 0,
                    targetSdk = appInfo?.targetSdkVersion ?: 0,
                    permissions = packageInfo.requestedPermissions?.toList() ?: emptyList()
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        null
    }

    private fun getFileName(uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            val cursor = contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) result = it.getString(index)
                }
            }
        }
        return result ?: uri.path?.substringAfterLast('/')
    }
}
