package com.mkh.applanguagedetector.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkh.applanguagedetector.model.AppInfo
import com.mkh.applanguagedetector.model.FrameworkType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(apps: List<AppInfo>) {
    val scrollState = rememberScrollState()
    
    val scannedApps = apps.filter { it.framework.type != FrameworkType.UNKNOWN || it.framework.language != "Not Scanned" }
    val frameworkCounts = scannedApps.groupingBy { it.framework.type }.eachCount()
    val languageCounts = scannedApps.groupingBy { it.framework.language }.eachCount().filter { it.key != "Unknown" }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("AppLens Insights", fontWeight = FontWeight.Black) },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Summary Cards
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Modifier.weight(1f), "Total Apps", apps.size.toString(), MaterialTheme.colorScheme.primary)
                StatCard(Modifier.weight(1f), "Scanned", scannedApps.size.toString(), MaterialTheme.colorScheme.secondary)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Framework Distribution Chart
            ChartSection("Framework Distribution", frameworkCounts.map { it.key.name to it.value })

            Spacer(modifier = Modifier.height(24.dp))

            // Language Distribution
            ChartSection("Top Languages", languageCounts.toList().sortedByDescending { it.second }.take(5))
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Technical Overview
            TechnicalOverview(scannedApps)
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun ChartSection(title: String, data: List<Pair<String, Int>>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(20.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(160.dp), contentAlignment = Alignment.Center) {
                    DonutChart(data)
                }
                
                Spacer(modifier = Modifier.width(16.dp))
                
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    data.take(6).forEachIndexed { index, pair ->
                        LegendItem(pair.first, pair.second, getChartColor(index))
                    }
                }
            }
        }
    }
}

@Composable
fun DonutChart(data: List<Pair<String, Int>>) {
    val total = data.sumOf { it.second }.toFloat()
    if (total == 0f) return

    Canvas(modifier = Modifier.size(120.dp)) {
        var startAngle = -90f
        data.forEachIndexed { index, pair ->
            val sweepAngle = (pair.second / total) * 360f
            drawArc(
                color = getChartColor(index),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                style = Stroke(width = 25f, cap = StrokeCap.Round)
            )
            startAngle += sweepAngle
        }
    }
}

@Composable
fun LegendItem(label: String, count: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label, 
            style = MaterialTheme.typography.labelMedium, 
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = count.toString(), 
            style = MaterialTheme.typography.labelMedium, 
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StatCard(modifier: Modifier, label: String, value: String, color: Color) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = color)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = color)
        }
    }
}

@Composable
fun TechnicalOverview(apps: List<AppInfo>) {
    val obfuscatedCount = apps.count { it.framework.isObfuscated }
    val bundleCount = apps.count { it.framework.isBundle }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("Ecosystem Metrics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(16.dp))
            
            MetricRow("Obfuscated Apps", "$obfuscatedCount", "${if(apps.isNotEmpty()) (obfuscatedCount*100/apps.size) else 0}%")
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            MetricRow("App Bundles (AAB)", "$bundleCount", "${if(apps.isNotEmpty()) (bundleCount*100/apps.size) else 0}%")
        }
    }
}

@Composable
fun MetricRow(label: String, count: String, percent: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(count, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(percent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

fun getChartColor(index: Int): Color {
    val colors = listOf(
        Color(0xFF6366F1), // Indigo
        Color(0xFF10B981), // Emerald
        Color(0xFFF59E0B), // Amber
        Color(0xFFEF4444), // Rose
        Color(0xFF8B5CF6), // Violet
        Color(0xFFEC4899)  // Pink
    )
    return colors[index % colors.size]
}
