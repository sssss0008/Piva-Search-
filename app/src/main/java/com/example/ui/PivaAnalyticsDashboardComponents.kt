package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.remote.CloudSearchDocument
import com.example.data.remote.CrawlerQueueMetric
import com.example.data.remote.PivaSearchBotEngine
import com.example.data.remote.TrafficVolumePoint
import com.example.data.remote.TrustScoreBucket
import kotlin.math.max

/**
 * Interactive Data Visualization Dashboard (Recharts & Compose Canvas Telemetry):
 * Displays:
 * 1. Search Traffic Volume & Multi-Connector Query Velocity (Area + Line Chart)
 * 2. Trust Score Distribution Histogram (0-100 Authority Tiers Bar Chart)
 * 3. PivaSearchBot/1.0 Crawler Queue & Deduplication Pipeline Metrics (Donut Ring + Progress Bars)
 */
@Composable
fun PivaAnalyticsVisualizationDashboardCard(
    documents: List<CloudSearchDocument>,
    onTriggerLiveCrawlBurst: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var simulatedBurstCount by remember { mutableIntStateOf(0) }
    var selectedChartTab by remember { mutableIntStateOf(0) } // 0 = All 3 Charts, 1 = Traffic AreaChart, 2 = Trust BarChart, 3 = Crawler Queue PieChart
    var showRechartsCodeSnippet by remember { mutableStateOf(false) }

    val analytics = remember(documents, simulatedBurstCount) {
        PivaSearchBotEngine.buildAnalyticsDashboardMetrics(
            documents = documents,
            simulatedTrafficBurstCount = simulatedBurstCount
        )
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
        ),
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.5.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFF2563EB).copy(alpha = 0.7f),
                        Color(0xFF059669).copy(alpha = 0.7f),
                        Color(0xFF7C3AED).copy(alpha = 0.7f)
                    )
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .testTag("piva_recharts_analytics_dashboard_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF2563EB).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = null,
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Piva Search Telemetry & Recharts Data Visualization Dashboard",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Real-time Search Traffic Volume • Trust Score Distribution • PivaSearchBot/1.0 Queue Metrics",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FilledTonalButton(
                    onClick = {
                        simulatedBurstCount++
                        onTriggerLiveCrawlBurst("Nepal")
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("simulate_traffic_burst_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Live Traffic Burst (+1)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // KPI Summary Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticsKpiBadge(
                    title = "Peak Query Velocity",
                    value = "${analytics.trafficSeries.lastOrNull()?.totalQueries ?: 1450} q/hr",
                    accentColor = Color(0xFF2563EB)
                )
                AnalyticsKpiBadge(
                    title = "Mean Trust Score",
                    value = "${analytics.avgTrustScore}/100 Tier-1",
                    accentColor = Color(0xFF059669)
                )
                AnalyticsKpiBadge(
                    title = "Indexed Firestore Docs",
                    value = "${analytics.totalIndexedDocs} Docs",
                    accentColor = Color(0xFF7C3AED)
                )
                AnalyticsKpiBadge(
                    title = "RRF Fusion & Latency",
                    value = "${analytics.avgQueryLatencyMs}ms (${analytics.rrfConsensusEfficiencyPercent}%)",
                    accentColor = Color(0xFFD97706)
                )
            }

            // Chart View Selector Chips + Recharts TSX Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tabs = listOf(
                    0 to "All 3 Dashboard Charts",
                    1 to "1. Search Traffic Volume (AreaChart)",
                    2 to "2. Trust Score Distribution (BarChart)",
                    3 to "3. Crawler Queue Metrics (Pie/Donut)"
                )
                tabs.forEach { (idx, label) ->
                    FilterChip(
                        selected = selectedChartTab == idx,
                        onClick = { selectedChartTab = idx },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selectedChartTab == idx) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
                    )
                }

                FilterChip(
                    selected = showRechartsCodeSnippet,
                    onClick = { showRechartsCodeSnippet = !showRechartsCodeSnippet },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (showRechartsCodeSnippet) "Hide Recharts TSX" else "View Recharts TSX",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }

            // Chart 1: Search Traffic Volume (Multi-Source Stacked Area & Line Chart)
            if (selectedChartTab == 0 || selectedChartTab == 1) {
                SearchTrafficVolumeAreaChartCard(series = analytics.trafficSeries)
            }

            // Chart 2: Trust Score Distribution (0-100 Histogram Bar Chart)
            if (selectedChartTab == 0 || selectedChartTab == 2) {
                TrustScoreDistributionBarChartCard(buckets = analytics.trustDistribution)
            }

            // Chart 3: PivaSearchBot/1.0 Crawler Queue & Deduplication Metrics (Donut Gauge & Breakdown)
            if (selectedChartTab == 0 || selectedChartTab == 3) {
                CrawlerQueueMetricsChartCard(metrics = analytics.crawlerQueueMetrics)
            }

            // Expandable Recharts TypeScript Code Preview
            AnimatedVisibility(visible = showRechartsCodeSnippet) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "src/components/PivaAnalyticsDashboard.tsx • Recharts Implementation",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = PivaSearchBotEngine.typeScriptAndPwaReferenceModules.values.firstOrNull().orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsKpiBadge(
    title: String,
    value: String,
    accentColor: Color
) {
    Surface(
        color = accentColor.copy(alpha = 0.13f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor
            )
        }
    }
}

@Composable
private fun SearchTrafficVolumeAreaChartCard(series: List<TrafficVolumePoint>) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.QueryStats,
                        contentDescription = null,
                        tint = Color(0xFF2563EB),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "1. Search Traffic Volume & Multi-Connector Query Velocity",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = "Recharts AreaChart",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF2563EB)
                )
            }

            // Custom Canvas Area & Line Chart
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .padding(vertical = 6.dp)
            ) {
                if (series.isEmpty()) return@Canvas
                val maxVal = max(100, series.maxOf { it.totalQueries }).toFloat()
                val stepX = if (series.size > 1) size.width / (series.size - 1) else size.width

                // Horizontal grid lines
                for (i in 0..3) {
                    val y = size.height * (i / 3f)
                    drawLine(
                        color = Color.Gray.copy(alpha = 0.2f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val points = series.mapIndexed { idx, pt ->
                    val x = idx * stepX
                    val y = size.height - ((pt.totalQueries / maxVal) * (size.height * 0.85f))
                    Offset(x, y)
                }

                // Draw filled area under total queries curve
                val areaPath = Path().apply {
                    moveTo(0f, size.height)
                    points.forEach { pt -> lineTo(pt.x, pt.y) }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFF2563EB).copy(alpha = 0.42f),
                            Color(0xFF059669).copy(alpha = 0.06f)
                        )
                    )
                )

                // Draw main line stroke
                val linePath = Path().apply {
                    points.forEachIndexed { idx, pt ->
                        if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = Color(0xFF2563EB),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                // Draw secondary Encyclopedia curve
                val encPath = Path().apply {
                    series.forEachIndexed { idx, pt ->
                        val x = idx * stepX
                        val y = size.height - ((pt.encyclopediaHits / maxVal) * (size.height * 0.85f))
                        if (idx == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(
                    path = encPath,
                    color = Color(0xFF059669),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )

                // Draw data nodes
                points.forEach { pt ->
                    drawCircle(
                        color = Color.White,
                        radius = 5.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = Color(0xFF2563EB),
                        radius = 3.5.dp.toPx(),
                        center = pt
                    )
                }
            }

            // X-Axis Labels & Values Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                series.forEach { pt ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${pt.totalQueries}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF2563EB)
                        )
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Legend Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendItem(color = Color(0xFF2563EB), label = "Total Queries / Hr")
                ChartLegendItem(color = Color(0xFF059669), label = "Encyclopedia & Gov Hits")
                ChartLegendItem(color = Color(0xFF7C3AED), label = "Social & Map Lookups")
            }
        }
    }
}

@Composable
private fun TrustScoreDistributionBarChartCard(buckets: List<TrustScoreBucket>) {
    val barColors = listOf(
        Color(0xFF2563EB),
        Color(0xFF059669),
        Color(0xFF7C3AED),
        Color(0xFFD97706),
        Color(0xFFDC2626)
    )
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = Color(0xFF059669),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "2. Trust Score Distribution Across Authority Tiers (0–100)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = "Recharts BarChart",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF059669)
                )
            }

            // Custom Canvas Bar Chart
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(125.dp)
                    .padding(vertical = 4.dp)
            ) {
                if (buckets.isEmpty()) return@Canvas
                val maxDocs = max(1, buckets.maxOf { it.docCount }).toFloat()
                val slotWidth = size.width / buckets.size
                val barWidth = slotWidth * 0.55f

                buckets.forEachIndexed { idx, bucket ->
                    val ratio = (bucket.docCount / maxDocs).coerceIn(0.08f, 1f)
                    val barHeight = size.height * 0.88f * ratio
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val y = size.height - barHeight
                    val color = barColors.getOrElse(idx) { Color(0xFF2563EB) }

                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }

            // Bucket Details Breakdown
            buckets.forEachIndexed { idx, bucket ->
                val color = barColors.getOrElse(idx) { Color(0xFF2563EB) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${bucket.rangeLabel}: ${bucket.tierTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "${bucket.docCount} docs (${bucket.percentOfIndex}%)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                }
            }
        }
    }
}

@Composable
private fun CrawlerQueueMetricsChartCard(metrics: List<CrawlerQueueMetric>) {
    val metricColors = listOf(
        Color(0xFF059669),
        Color(0xFF2563EB),
        Color(0xFF7C3AED),
        Color(0xFFD97706),
        Color(0xFF0284C7)
    )
    val totalCount = max(1, metrics.sumOf { it.count })

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = Color(0xFF7C3AED),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "3. PivaSearchBot/1.0 Crawler Queue & Deduplication Pipeline",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = "Recharts PieChart",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF7C3AED)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Donut Ring Chart Canvas
                Box(
                    modifier = Modifier.size(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(100.dp)) {
                        var startAngle = -90f
                        metrics.forEachIndexed { idx, m ->
                            val sweep = (m.count.toFloat() / totalCount.toFloat()) * 360f
                            drawArc(
                                color = metricColors.getOrElse(idx) { Color(0xFF2563EB) },
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$totalCount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Queue Ops",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Queue Metrics Progress Breakdown
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    metrics.forEachIndexed { idx, metric ->
                        val color = metricColors.getOrElse(idx) { Color(0xFF2563EB) }
                        val progress = (metric.count.toFloat() / totalCount.toFloat()).coerceIn(0.05f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = metric.statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${metric.count} URLs",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = color
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                color = color,
                                trackColor = color.copy(alpha = 0.15f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
