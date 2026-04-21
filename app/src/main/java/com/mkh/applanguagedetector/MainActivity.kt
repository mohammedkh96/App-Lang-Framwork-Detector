package com.mkh.applanguagedetector

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.*
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.mkh.applanguagedetector.detector.FrameworkDetector
import com.mkh.applanguagedetector.model.AppInfo
import com.mkh.applanguagedetector.ui.screens.AppDetailScreen
import com.mkh.applanguagedetector.ui.screens.AppListScreen
import com.mkh.applanguagedetector.ui.screens.DashboardScreen
import com.mkh.applanguagedetector.ui.theme.AppLensTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
                
                // State management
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

                // Function to load and scan apps
                fun loadAndScan() {
                    isLoading = true
                    scope.launch {
                        try {
                            val pm = packageManager
                            // 1. Get packages (fastest call)
                            val packages = withContext(Dispatchers.IO) {
                                pm.getInstalledPackages(0)
                            }
                            
                            // 2. Map to basic info (no icons, no scanning yet)
                            val basicApps = packages.mapNotNull { pkg ->
                                val app = pkg.applicationInfo ?: return@mapNotNull null
                                val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                                if (isSystem && !showSystemApps) return@mapNotNull null
                                
                                AppInfo(
                                    packageName = pkg.packageName,
                                    appName = app.loadLabel(pm).toString(),
                                    icon = null,
                                    sourceDir = app.sourceDir,
                                    version = pkg.versionName ?: "Unknown",
                                    installTime = pkg.firstInstallTime,
                                    isSystemApp = isSystem,
                                    minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) app.minSdkVersion else 0,
                                    targetSdk = app.targetSdkVersion
                                )
                            }.sortedBy { it.appName }

                            // 3. Immediately show the list
                            withContext(Dispatchers.Main) {
                                apps = basicApps
                                isLoading = false
                            }

                            // 4. Progressive Background Work (Icons + Frameworks)
                            // Use a semaphore to limit concurrent I/O operations
                            val semaphore = Semaphore(3) 
                            
                            basicApps.forEach { appInfo ->
                                launch {
                                    semaphore.withPermit {
                                        val icon = withContext(Dispatchers.IO) {
                                            try {
                                                val drawable = pm.getApplicationIcon(appInfo.packageName)
                                                if (drawable is BitmapDrawable) {
                                                    drawable.bitmap
                                                } else {
                                                    val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 100
                                                    val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 100
                                                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                                    val canvas = Canvas(bitmap)
                                                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                                                    drawable.draw(canvas)
                                                    bitmap
                                                }
                                            } catch (e: Exception) { null }
                                        }
                                        
                                        val paths = mutableListOf<String>()
                                        paths.add(appInfo.sourceDir)
                                        
                                        // Handle Split APKs
                                        try {
                                            val packageInfo = withContext(Dispatchers.IO) {
                                                pm.getPackageInfo(appInfo.packageName, 0)
                                            }
                                            packageInfo.applicationInfo?.splitSourceDirs?.let {
                                                paths.addAll(it)
                                            }
                                        } catch (e: Exception) {}

                                        val detection = FrameworkDetector.detectFrameworks(paths)
                                        
                                        withContext(Dispatchers.Main) {
                                            apps = apps.map { 
                                                if (it.packageName == appInfo.packageName) {
                                                    it.copy(
                                                        framework = detection,
                                                        icon = icon ?: it.icon
                                                    )
                                                } else it
                                            }
                                        }
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) {
                                isLoading = false
                            }
                        }
                    }
                }

                // Initial Load
                LaunchedEffect(showSystemApps) {
                    loadAndScan()
                }

                Scaffold(
                    bottomBar = {
                        val navBackStackEntry by navController.currentBackStackEntryAsState()
                        val currentDestination = navBackStackEntry?.destination
                        val showBottomBar = currentDestination?.route != "detail/{packageName}"

                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                NavigationBarItem(
                                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                                    label = { Text("Apps") },
                                    selected = currentDestination?.hierarchy?.any { it.route == "list" } == true,
                                    onClick = {
                                        navController.navigate("list") {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                )
                                NavigationBarItem(
                                    icon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                                    label = { Text("Dashboard") },
                                    selected = currentDestination?.hierarchy?.any { it.route == "dashboard" } == true,
                                    onClick = {
                                        navController.navigate("dashboard") {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "list",
                        modifier = androidx.compose.ui.Modifier.padding(innerPadding)
                    ) {
                        composable("list") {
                            AppListScreen(
                                apps = apps,
                                isLoading = isLoading,
                                onAppClick = { app ->
                                    navController.navigate("detail/${app.packageName}")
                                },
                                onRefresh = { loadAndScan() },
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
                        composable("dashboard") {
                            DashboardScreen(apps = apps)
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
