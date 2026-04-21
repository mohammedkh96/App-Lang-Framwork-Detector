package com.mkh.applanguagedetector.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkh.applanguagedetector.model.AppInfo
import com.mkh.applanguagedetector.model.FrameworkType
import com.mkh.applanguagedetector.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailScreen(
    app: AppInfo,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    fun exportReport() {
        val report = buildString {
            appendLine("AppLens Technical Audit Report")
            appendLine("==============================")
            appendLine("App Name: ${app.appName}")
            appendLine("Package: ${app.packageName}")
            appendLine("Version: ${app.version}")
            appendLine("Framework: ${app.framework.type}")
            appendLine("Language: ${app.framework.language}")
            appendLine("Min SDK: ${app.minSdk}")
            appendLine("Target SDK: ${app.targetSdk}")
            appendLine("Architecture: ${app.framework.abi}")
            appendLine("DEX Count: ${app.framework.dexCount}")
            appendLine("Obfuscated: ${app.framework.isObfuscated}")
            appendLine("App Bundle: ${app.framework.isBundle}")
            appendLine("\nSize Breakdown:")
            app.framework.sizeMetrics.forEach { (k, v) ->
                appendLine("- $k: ${formatSize(v)}")
            }
            appendLine("\nDetected Libraries:")
            app.framework.libraries.forEach { appendLine("- $it") }
            appendLine("\nTechnical Markers:")
            app.framework.markers.forEach { appendLine("- $it") }
            appendLine("\nPermissions:")
            app.permissions.forEach { appendLine("- $it") }
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "AppLens Audit: ${app.appName}")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        context.startActivity(Intent.createChooser(intent, "Export Report"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("App Analysis", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { exportReport() }) {
                        Icon(Icons.Default.Share, contentDescription = "Export Report")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            
            // Modern App Header
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (app.icon != null) {
                    Image(
                        bitmap = app.icon.asImageBitmap(),
                        contentDescription = app.appName,
                        modifier = Modifier.size(70.dp)
                    )
                } else {
                    Text(
                        text = app.appName.take(1),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = app.appName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Technical Specs Grid
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoCard(
                    modifier = Modifier.weight(1f),
                    title = "Type",
                    value = app.framework.type.name,
                    icon = Icons.Default.Category,
                    color = getFrameworkColor(app.framework.type)
                )
                InfoCard(
                    modifier = Modifier.weight(1f),
                    title = "Language",
                    value = app.framework.language,
                    icon = Icons.Default.Language,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoCard(
                    modifier = Modifier.weight(1f),
                    title = "ABI",
                    value = app.framework.abi.split(",").firstOrNull() ?: "Unknown",
                    icon = Icons.Default.Memory,
                    color = MaterialTheme.colorScheme.tertiary
                )
                InfoCard(
                    modifier = Modifier.weight(1f),
                    title = "Version",
                    value = app.version,
                    icon = Icons.Default.Info,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Size Analysis
            if (app.framework.sizeMetrics.isNotEmpty()) {
                SectionHeader("Size Analysis")
                SizeBreakdown(app.framework.sizeMetrics)
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Detected Libraries & Packages
            if (app.framework.libraries.isNotEmpty()) {
                SectionHeader("Detected Libraries & Packages")
                app.framework.libraries.forEach { lib ->
                    val isFlutterPkg = lib.startsWith("flutter:")
                    val displayName = if (isFlutterPkg) lib.substringAfter("flutter:") else lib
                    val pubUrl = if (isFlutterPkg) "https://pub.dev/packages/$displayName" else null
                    
                    DetectionItem(
                        icon = if (isFlutterPkg) Icons.Default.Extension else Icons.Default.LibraryBooks,
                        text = displayName,
                        containerColor = if (isFlutterPkg) Color(0xFF02569B).copy(alpha = 0.1f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.2f),
                        iconColor = if (isFlutterPkg) Color(0xFF02569B) else MaterialTheme.colorScheme.secondary,
                        url = pubUrl
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Technical Markers
            if (app.framework.markers.isNotEmpty()) {
                SectionHeader("Technical Markers")
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    app.framework.markers.forEach { marker ->
                        SuggestionChip(
                            onClick = {},
                            label = { Text(marker, fontSize = 12.sp) },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // App Details List
            SectionHeader("App Metadata")
            MetadataItem("Installed On", SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(app.installTime)))
            MetadataItem("Min SDK", "Android ${app.minSdk}")
            MetadataItem("Target SDK", "Android ${app.targetSdk}")
            MetadataItem("System App", if (app.isSystemApp) "Yes" else "No")
            MetadataItem("Obfuscated", if (app.framework.isObfuscated) "Yes" else "No")
            MetadataItem("DEX Count", app.framework.dexCount.toString())

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    )
}

@Composable
fun InfoCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f)),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = color.copy(alpha = 0.7f))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DetectionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    containerColor: Color,
    iconColor: Color,
    url: String? = null
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .clickable(enabled = url != null) {
                url?.let {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(it))
                    context.startActivity(intent)
                }
            }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            if (url != null) {
                Text(
                    text = "View on pub.dev",
                    color = iconColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (url != null) {
            Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = iconColor.copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun MetadataItem(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun SizeBreakdown(metrics: Map<String, Long>) {
    val total = metrics.values.sum().toFloat()
    if (total == 0f) return

    Column {
        // Simple Bar Chart
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val colors = listOf(Color(0xFF4285F4), Color(0xFF34A853), Color(0xFFFBBC05), Color(0xFFEA4335))
            metrics.values.forEachIndexed { index, value ->
                val weight = value / total
                if (weight > 0.01) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(weight)
                            .background(colors[index % colors.size])
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Legend
        metrics.forEach { (label, value) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(text = formatSize(value), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val exp = (Math.log(bytes.toDouble()) / Math.log(1024.0)).toInt()
    val pre = "KMGTPE"[exp - 1]
    return String.format("%.1f %sB", bytes / Math.pow(1024.0, exp.toDouble()), pre)
}
