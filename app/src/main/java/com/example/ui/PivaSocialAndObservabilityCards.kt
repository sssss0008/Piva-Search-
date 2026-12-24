package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PivaPipelineCoreAlgorithms
import com.example.data.PivaRrfCrossEncoderMmrEngine
import com.example.data.remote.PivaSocialPost
import com.example.data.remote.SocialTrendSignal
import com.example.data.remote.TrendTrajectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Compact Live Social Discussions & Trend Pulse card displayed in Search Results when
 * live public social connectors (Reddit, Hacker News, Bluesky, Stack Exchange) return
 * community discussions and trend velocity signals. Every item opens strictly in-app.
 */
@Composable
fun PivaLiveSocialDiscussionsCard(
    posts: List<PivaSocialPost>,
    trends: List<SocialTrendSignal>,
    onOpenInReader: (title: String, url: String, domain: String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (posts.isEmpty() && trends.isEmpty()) return

    val primaryTrend = trends.firstOrNull()
    val trajectoryContainer = when (primaryTrend?.trajectory) {
        TrendTrajectory.SURGING -> MaterialTheme.colorScheme.errorContainer
        TrendTrajectory.GROWING -> MaterialTheme.colorScheme.primaryContainer
        TrendTrajectory.STABLE -> MaterialTheme.colorScheme.secondaryContainer
        TrendTrajectory.COOLING, null -> MaterialTheme.colorScheme.surfaceVariant
    }
    val trajectoryOnContainer = when (primaryTrend?.trajectory) {
        TrendTrajectory.SURGING -> MaterialTheme.colorScheme.onErrorContainer
        TrendTrajectory.GROWING -> MaterialTheme.colorScheme.onPrimaryContainer
        TrendTrajectory.STABLE -> MaterialTheme.colorScheme.onSecondaryContainer
        TrendTrajectory.COOLING, null -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_social_discussions_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Forum,
                        contentDescription = "Live social discussions",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "LIVE SOCIAL & TREND PULSE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val platformSummary = primaryTrend?.platforms?.joinToString(" • ")
                            ?: posts.map { it.platform }.distinct().joinToString(" • ")
                        Text(
                            text = "${posts.size} verified community posts • $platformSummary",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (primaryTrend != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = trajectoryContainer,
                        modifier = Modifier.testTag("social_trend_trajectory_badge")
                    ) {
                        val scorePct = (primaryTrend.trendScore * 100.0).toInt().coerceIn(0, 100)
                        Text(
                            text = "${primaryTrend.trajectory.label} $scorePct%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = trajectoryOnContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (primaryTrend != null) {
                Text(
                    text = String.format(
                        Locale.US,
                        "Velocity %.2f • Acceleration %.2f • Engagement %.2f • Diversity %.2f",
                        primaryTrend.velocityScore,
                        primaryTrend.accelerationScore,
                        primaryTrend.engagementScore,
                        primaryTrend.diversityScore
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (primaryTrend != null && primaryTrend.sampleHashtags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    primaryTrend.sampleHashtags.take(6).forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (posts.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    posts.take(8).forEachIndexed { idx, post ->
                        val domain = post.url.substringAfter("://")
                            .substringBefore("/")
                            .removePrefix("www.")
                            .ifBlank { post.platform.lowercase() }
                        Surface(
                            onClick = {
                                onOpenInReader(
                                    post.title.ifBlank { "${post.platform} Discussion" },
                                    post.url,
                                    domain
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .width(236.dp)
                                .testTag("social_post_card_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = post.platform,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (post.authorName.isNotBlank()) {
                                        Text(
                                            text = post.authorName.take(18),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = post.title.ifBlank { post.text },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (post.text.isNotBlank() && post.text != post.title) {
                                    Text(
                                        text = post.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${post.likes} votes • ${post.comments} replies",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Search Pipeline Observability & Graded Relevance Quality Benchmark Card (Spec Sections 21 & 22):
 * Surfaces live p50/p95/p99 query latency, active ranking pipeline version, per-provider
 * circuit breaker states, and a 1-tap built-in NDCG@10 / MRR / Precision@3 evaluator.
 */
@Composable
fun PivaPipelineObservabilityAndBenchmarkCard(
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    var refreshTick by remember { mutableIntStateOf(0) }
    var benchmarkReport by remember {
        mutableStateOf<PivaRrfCrossEncoderMmrEngine.SearchQualityBenchmarkReport?>(null)
    }
    var isRunningBenchmark by remember { mutableStateOf(false) }

    val latencyMetrics = remember(refreshTick) {
        PivaPipelineCoreAlgorithms.PipelineObservabilityRegistry.getLatencyMetrics()
    }
    val providerHealth = remember(refreshTick) {
        PivaPipelineCoreAlgorithms.PipelineObservabilityRegistry.getAllProviderHealth()
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("pipeline_observability_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = "Pipeline observability",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "PIPELINE OBSERVABILITY & NDCG@10",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = PivaPipelineCoreAlgorithms.ACTIVE_RANKING_VERSION,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = { refreshTick++ },
                    modifier = Modifier.testTag("observability_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh pipeline telemetry",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Live Latency Percentiles Row (p50 / p95 / p99)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ObservabilityMetricPill(
                    label = "p50",
                    value = if (latencyMetrics.sampleCount > 0) "${latencyMetrics.p50Ms}ms" else "—",
                    modifier = Modifier.weight(1f)
                )
                ObservabilityMetricPill(
                    label = "p95",
                    value = if (latencyMetrics.sampleCount > 0) "${latencyMetrics.p95Ms}ms" else "—",
                    modifier = Modifier.weight(1f)
                )
                ObservabilityMetricPill(
                    label = "p99",
                    value = if (latencyMetrics.sampleCount > 0) "${latencyMetrics.p99Ms}ms" else "—",
                    modifier = Modifier.weight(1f)
                )
                ObservabilityMetricPill(
                    label = "Queries",
                    value = "${latencyMetrics.sampleCount}",
                    modifier = Modifier.weight(1f)
                )
            }

            // Per-Provider Circuit Breaker Health Chips
            if (providerHealth.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    providerHealth.forEach { snap ->
                        val isHealthy = snap.state == PivaPipelineCoreAlgorithms.CircuitState.CLOSED
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isHealthy) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isHealthy) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = "${snap.providerName} ${snap.state.name}",
                                    tint = if (isHealthy) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${snap.providerName}: ${snap.state.name} (${snap.lastLatencyMs}ms)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isHealthy) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 1-Tap Graded Relevance Benchmark Runner
            Button(
                onClick = {
                    if (!isRunningBenchmark) {
                        isRunningBenchmark = true
                        coroutineScope.launch {
                            val report = withContext(Dispatchers.Default) {
                                PivaRrfCrossEncoderMmrEngine.runBuiltInRelevanceBenchmarkSuite()
                            }
                            benchmarkReport = report
                            isRunningBenchmark = false
                            refreshTick++
                        }
                    }
                },
                enabled = !isRunningBenchmark,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_ndcg_benchmark_button")
            ) {
                if (isRunningBenchmark) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Evaluating 6-Category Relevance Suite…")
                } else {
                    Text(
                        text = if (benchmarkReport == null) {
                            "Run NDCG@10 Quality Benchmark"
                        } else {
                            "Re-run NDCG@10 Quality Benchmark"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            benchmarkReport?.let { report ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("ndcg_benchmark_results")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ObservabilityMetricPill(
                            label = "NDCG@10",
                            value = String.format(Locale.US, "%.3f", report.averageNdcgAt10),
                            modifier = Modifier.weight(1f)
                        )
                        ObservabilityMetricPill(
                            label = "MRR",
                            value = String.format(Locale.US, "%.3f", report.averageMrr),
                            modifier = Modifier.weight(1f)
                        )
                        ObservabilityMetricPill(
                            label = "P@3",
                            value = String.format(Locale.US, "%.3f", report.averagePrecisionAt3),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    report.caseResults.forEach { case ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${case.category} → ${case.topRankedDomain}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "NDCG %.2f • MRR %.2f",
                                    case.ndcgAt10,
                                    case.mrr
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ObservabilityMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
