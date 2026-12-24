package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.AsyncImage
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.remote.GroundedVerificationReport
import com.example.data.remote.OSM_ODBL_ATTRIBUTION
import com.example.data.remote.PivaProgressiveLocalMapsEngine
import com.example.data.remote.ProgressiveLocalSearchResult
import com.example.data.remote.ProgressiveMapPin
import com.example.data.remote.WikidataPinnedEntity
import java.util.Locale

/**
 * Wikidata Entity Pinning Card:
 * Displays Official Website (P856) -> Wikipedia -> Britannica (P1417) -> Social Profiles
 * (LinkedIn, X, YouTube, GitHub, Facebook, Instagram), Logo (P154) / Image (P18), and HQ Pin (P625).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaWikidataEntityPinnedCard(
    entity: WikidataPinnedEntity,
    onOpenUrl: (String, String, String) -> Unit,
    onJumpToHqMap: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("wikidata_entity_pinned_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                val visualUrl = entity.logoUrl ?: entity.imageUrl
                if (!visualUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = visualUrl,
                        contentDescription = "${entity.name} logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(12.dp)
                            )
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "Verified entity",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Pinned Entity • ${entity.qid}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = entity.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entity.description.isNotBlank()) {
                        Text(
                            text = entity.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Primary canonical slots: Official Website -> Wikipedia -> Britannica -> HQ Map
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                entity.slots.officialWebsite?.let { siteUrl ->
                    val dom = siteUrl.substringAfter("://").substringBefore("/").removePrefix("www.")
                    FilledTonalButton(
                        onClick = { onOpenUrl("${entity.name} — Official Website", siteUrl, dom) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("entity_official_website_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Official Website", style = MaterialTheme.typography.labelMedium)
                    }
                }

                entity.slots.wikipedia?.let { wikiUrl ->
                    AssistChip(
                        onClick = { onOpenUrl("${entity.name} — Wikipedia", wikiUrl, "en.wikipedia.org") },
                        label = { Text("Wikipedia") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("entity_wikipedia_chip")
                    )
                }

                entity.slots.britannica?.let { britUrl ->
                    AssistChip(
                        onClick = { onOpenUrl("${entity.name} — Britannica", britUrl, "britannica.com") },
                        label = { Text("Britannica") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("entity_britannica_chip")
                    )
                }

                entity.coordinates?.let { coords ->
                    AssistChip(
                        onClick = onJumpToHqMap,
                        label = {
                            Text(
                                String.format(
                                    Locale.US,
                                    "HQ Map (%.2f, %.2f)",
                                    coords.lat,
                                    coords.lon
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier.testTag("entity_hq_map_chip")
                    )
                }
            }

            // Verified Social Profiles (LinkedIn, X, YouTube, GitHub, Facebook, Instagram)
            val socials = entity.slots.socials.asOrderedPairs()
            if (socials.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    socials.forEach { (platformLabel, profileUrl) ->
                        val host = profileUrl.substringAfter("://").substringBefore("/").removePrefix("www.")
                        AssistChip(
                            onClick = { onOpenUrl("${entity.name} ($platformLabel)", profileUrl, host) },
                            label = { Text(platformLabel, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("entity_social_${platformLabel.lowercase()}_chip")
                        )
                    }
                }
            }
        }
    }
}

/**
 * Multi-Pass Anti-Hallucination Verification Badge Row shown on the AI Overview Card.
 */
@Composable
fun PivaAiVerificationStatusPill(
    report: GroundedVerificationReport,
    modifier: Modifier = Modifier
) {
    val confidencePct = (report.confidence * 100.0).toInt().coerceIn(0, 100)
    val isAbstained = report.answer.contains(
        "Verified sources in the current search results do not contain enough information",
        ignoreCase = true
    )
    val bgColor = when {
        report.verified -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        isAbstained -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
    }
    val fgColor = when {
        report.verified -> MaterialTheme.colorScheme.onPrimaryContainer
        isAbstained -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val statusText = when {
        report.verified -> "${report.passesExecuted}-Pass Grounded • $confidencePct% Confidence • ${report.auditedChunksCount} Sources Audited"
        isAbstained -> "Abstention Gate • Insufficient verified evidence"
        else -> "Audited ($confidencePct%) • ${report.droppedCitations.size} unverified item(s) filtered"
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_verification_status_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = if (report.verified) Icons.Default.Verified else Icons.Default.Warning,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Progressive Local Radius Maps Panel (2 km -> 10 km -> 35 km -> 100 km via OpenStreetMap Overpass API).
 * Uses client lat/lon (optional runtime ACCESS_COARSE_LOCATION) OR any user-typed city/area via Nominatim
 * (never hardcoded to one country), merges Wikidata HQ pins, and displays mandatory ODbL attribution.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaProgressiveLocalMapsPanel(
    query: String,
    pinnedEntity: WikidataPinnedEntity?,
    initialHqPins: List<ProgressiveMapPin>,
    localResult: ProgressiveLocalSearchResult?,
    isLoading: Boolean,
    onRunLocalSearchWithCoords: (String, Double, Double) -> Unit,
    onGeocodeAndRunLocalSearch: (String, String) -> Unit,
    onOpenUrl: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var cityInput by remember { mutableStateOf("") }
    var locationNotice by remember { mutableStateOf<String?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val coords = readLastKnownCoarseLocation(context)
            if (coords != null) {
                locationNotice = null
                onRunLocalSearchWithCoords(query, coords.first, coords.second)
            } else {
                locationNotice = "Device location unavailable right now — enter any city or region below."
            }
        } else {
            locationNotice = "Location permission declined — enter any city or area below to run concentric radius search."
        }
    }

    val activePins = remember(localResult, initialHqPins) {
        val merged = (localResult?.pins.orEmpty() + initialHqPins).distinctBy { it.id }
        merged
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("progressive_local_maps_panel")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Radar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Progressive Local Radius Maps",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Concentric Overpass rings: 2 km → 10 km → 35 km → 100 km",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Ring indicator pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PivaProgressiveLocalMapsEngine.CONCENTRIC_RINGS_KM.forEach { ringKm ->
                    val isUsed = localResult != null && localResult.radiusUsedKm == ringKm
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isUsed) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        }
                    ) {
                        Text(
                            text = if (isUsed) "${ringKm} km • Active" else "${ringKm} km",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isUsed) FontWeight.Bold else FontWeight.Medium,
                            color = if (isUsed) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Controls: Use My Location OR Search Any City/Region (never hardcoded to one country)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            val coords = readLastKnownCoarseLocation(context)
                            if (coords != null) {
                                locationNotice = null
                                onRunLocalSearchWithCoords(query, coords.first, coords.second)
                            } else {
                                locationNotice = "No recent GPS fix — enter any city below to search nearby."
                            }
                        } else {
                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    },
                    modifier = Modifier.testTag("use_my_location_maps_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Use My Location", style = MaterialTheme.typography.labelMedium)
                }

                pinnedEntity?.coordinates?.let { hq ->
                    OutlinedButton(
                        onClick = { onRunLocalSearchWithCoords(query, hq.lat, hq.lon) },
                        modifier = Modifier.testTag("search_near_hq_maps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Near HQ", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = cityInput,
                onValueChange = { cityInput = it },
                placeholder = { Text("Enter any city or area (e.g. Tokyo, London, Kathmandu, Austin)") },
                singleLine = true,
                trailingIcon = {
                    FilledTonalButton(
                        onClick = {
                            if (cityInput.isNotBlank()) {
                                locationNotice = null
                                onGeocodeAndRunLocalSearch(query, cityInput.trim())
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("geocode_local_maps_go_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search city", modifier = Modifier.size(16.dp))
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    if (cityInput.isNotBlank()) {
                        locationNotice = null
                        onGeocodeAndRunLocalSearch(query, cityInput.trim())
                    }
                }),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("progressive_maps_city_input")
            )

            locationNotice?.let { notice ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (isLoading) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Scanning Overpass concentric rings (2 km → 100 km)…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (activePins.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = buildString {
                        append("${activePins.size} place pin(s)")
                        if (localResult != null && localResult.radiusUsedKm > 0) {
                            append(" • Radius ${localResult.radiusUsedKm} km")
                        }
                        if (localResult?.fromCache == true) {
                            append(" • Cached")
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activePins.take(12).forEach { pin ->
                        ProgressiveMapPinRow(pin = pin, onOpenUrl = onOpenUrl)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = localResult?.attributionText ?: OSM_ODBL_ATTRIBUTION,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("osm_odbl_attribution_text")
            )
        }
    }
}

@Composable
private fun ProgressiveMapPinRow(
    pin: ProgressiveMapPin,
    onOpenUrl: (String, String, String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (pin.isHeadquartersPin) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("progressive_map_pin_${pin.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (pin.isHeadquartersPin) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = if (pin.isHeadquartersPin) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pin.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaLine = buildString {
                    append(pin.category.replaceFirstChar { it.uppercase() })
                    if (!pin.isHeadquartersPin && pin.distanceKm > 0.0) {
                        append(String.format(Locale.US, " • %.1f km away (≤%d km ring)", pin.distanceKm, pin.ringKm))
                    } else if (pin.isHeadquartersPin) {
                        append(String.format(Locale.US, " • %.4f, %.4f", pin.lat, pin.lon))
                    }
                }
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                pin.address?.let { addr ->
                    Text(
                        text = addr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            FilledTonalButton(
                onClick = { onOpenUrl(pin.name, pin.website ?: pin.osmUrl, if (pin.website != null) "Website" else "openstreetmap.org") },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Open map pin",
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (pin.website != null) "Site" else "Map", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun readLastKnownCoarseLocation(context: Context): Pair<Double, Double>? {
    return runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER
        )
        for (provider in providers) {
            if (runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false)) {
                val loc = lm.getLastKnownLocation(provider)
                if (loc != null) {
                    return loc.latitude to loc.longitude
                }
            }
        }
        null
    }.getOrNull()
}
