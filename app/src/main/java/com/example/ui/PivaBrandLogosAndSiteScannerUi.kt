package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.remote.SearchEngineProvider
import com.example.data.remote.WebsiteDeepScanReport

/**
 * High-resolution Authentic Brand Logo Badge for multi-source portals, search engines,
 * and search results (Wikipedia, Britannica, Google, Bing, DuckDuckGo, Brave, YouTube,
 * BBC, GitHub, X, LinkedIn, Facebook, NASA, NIH, MDN, MIT OCW, etc.).
 *
 * Loads official high-res site icons/logos via Coil and renders crisp, unmistakable
 * custom Canvas brand emblems (never generic "WB" placeholder text!) during load or offline.
 */
@Composable
fun PivaBrandLogoBadge(
    domain: String,
    brandName: String = "",
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cleanDomain = remember(domain) {
        domain.lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
            .trim()
    }
    val lowerName = brandName.lowercase()

    val isBingDomain = remember(cleanDomain) {
        cleanDomain == "bing.com" || cleanDomain.endsWith(".bing.com") || cleanDomain.startsWith("bing.")
    }

    val logoUrl = remember(cleanDomain, isBingDomain) {
        when {
            cleanDomain.contains("wikipedia.org") -> "https://upload.wikimedia.org/wikipedia/commons/thumb/8/80/Wikipedia-logo-v2.svg/128px-Wikipedia-logo-v2.svg.png"
            cleanDomain.contains("britannica.com") -> "https://www.google.com/s2/favicons?domain=britannica.com&sz=128"
            cleanDomain == "piva.search" -> ""
            isBingDomain -> ""
            cleanDomain.isNotBlank() -> "https://www.google.com/s2/favicons?domain=$cleanDomain&sz=128"
            else -> ""
        }
    }

    val containerBg = remember(cleanDomain, lowerName, isBingDomain) {
        when {
            cleanDomain == "piva.search" -> Color(0xFF0EA5E9).copy(alpha = 0.16f)
            cleanDomain.contains("wikipedia") -> Color(0xFFF8FAFC)
            cleanDomain.contains("britannica") -> Color(0xFF0B2545)
            cleanDomain.contains("google.") -> Color(0xFFFFFFFF)
            isBingDomain -> Color(0xFFFFFFFF)
            cleanDomain.contains("duckduckgo") -> Color(0xFFDE5833)
            cleanDomain.contains("brave") -> Color(0xFFFB542B).copy(alpha = 0.16f)
            cleanDomain.contains("youtube") -> Color(0xFFFF0000)
            cleanDomain.contains("bbc") -> Color(0xFF111111)
            cleanDomain.contains("cnn") -> Color(0xFFCC0000)
            cleanDomain.contains("github") -> Color(0xFF181717)
            cleanDomain.contains("facebook") -> Color(0xFF1877F2)
            cleanDomain.contains("linkedin") -> Color(0xFF0A66C2)
            cleanDomain.contains("x.com") || cleanDomain.contains("twitter") -> Color(0xFF0F1419)
            cleanDomain.contains("instagram") -> Color(0xFFE1306C)
            cleanDomain.contains("yahoo") -> Color(0xFF6001D2)
            cleanDomain.contains("ecosia") -> Color(0xFF2E7D32).copy(alpha = 0.16f)
            else -> Color(0xFFF1F5F9)
        }
    }

    Surface(
        shape = RoundedCornerShape((size.value * 0.28f).dp),
        color = containerBg,
        modifier = modifier
            .size(size)
            .border(
                width = 1.dp,
                color = if (isBingDomain) Color(0xFF0078D4).copy(alpha = 0.28f) else Color.Gray.copy(alpha = 0.22f),
                shape = RoundedCornerShape((size.value * 0.28f).dp)
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (logoUrl.isBlank()) {
                BrandCustomVectorMark(cleanDomain = cleanDomain, brandName = brandName, size = size)
            } else {
                val request = remember(logoUrl) {
                    ImageRequest.Builder(context)
                        .data(logoUrl)
                        .crossfade(true)
                        .addHeader("Accept", "image/png,image/webp,image/jpeg;q=0.9,*/*;q=0.1")
                        .build()
                }
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = "${brandName.ifBlank { cleanDomain }} logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(size * 0.74f)
                        .clip(RoundedCornerShape(4.dp)),
                    loading = {
                        BrandCustomVectorMark(cleanDomain = cleanDomain, brandName = brandName, size = size)
                    },
                    error = {
                        BrandCustomVectorMark(cleanDomain = cleanDomain, brandName = brandName, size = size)
                    }
                )
            }
        }
    }
}

@Composable
private fun BrandCustomVectorMark(
    cleanDomain: String,
    brandName: String,
    size: Dp
) {
    when {
        cleanDomain == "piva.search" -> {
            // Piva Private Search Shield + Radar Prism
            Canvas(modifier = Modifier.size(size * 0.72f)) {
                val r = this.size.minDimension / 2f
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                drawCircle(color = Color(0xFF0EA5E9), radius = r, style = Stroke(width = r * 0.22f))
                drawCircle(color = Color(0xFFA78BFA), radius = r * 0.42f)
                drawLine(
                    color = Color(0xFF6D28D9),
                    start = Offset(c.x + r * 0.55f, c.y + r * 0.55f),
                    end = Offset(this.size.width * 0.96f, this.size.height * 0.96f),
                    strokeWidth = r * 0.26f,
                    cap = StrokeCap.Round
                )
            }
        }

        cleanDomain.contains("wikipedia") -> {
            // Wikipedia Classic Globe + Serif 'W'
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(size * 0.82f)) {
                    val r = this.size.minDimension / 2f
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    drawCircle(color = Color(0xFFE2E8F0), radius = r)
                    drawCircle(color = Color(0xFF334155), radius = r, style = Stroke(width = 1.4.dp.toPx()))
                    drawArc(
                        color = Color(0xFF64748B).copy(alpha = 0.45f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(center.x - r * 0.52f, center.y - r),
                        size = Size(r * 1.04f, r * 2f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                Text(
                    text = "W",
                    color = Color(0xFF0F172A),
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    fontSize = (size.value * 0.44f).sp
                )
            }
        }

        cleanDomain.contains("britannica") -> {
            // Encyclopaedia Britannica Gold Crest & Thistle Accent on Royal Navy
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(size * 0.82f)) {
                    val w = this.size.width
                    val h = this.size.height
                    // Gold Scottish thistle/crown rays above serif B
                    drawCircle(color = Color(0xFFF59E0B), radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.22f))
                    drawLine(
                        color = Color(0xFFF59E0B),
                        start = Offset(w * 0.25f, h * 0.84f),
                        end = Offset(w * 0.75f, h * 0.84f),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                Text(
                    text = "B",
                    color = Color(0xFFFFFFFF),
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    fontSize = (size.value * 0.46f).sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        cleanDomain.contains("google.") -> {
            // Google 4-color segmented G ring
            Canvas(modifier = Modifier.size(size * 0.72f)) {
                val stroke = Stroke(width = this.size.minDimension * 0.21f, cap = StrokeCap.Butt)
                val inset = this.size.minDimension * 0.12f
                val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
                val tl = Offset(inset, inset)
                drawArc(Color(0xFFEA4335), startAngle = 215f, sweepAngle = 100f, useCenter = false, topLeft = tl, size = arcSize, style = stroke)
                drawArc(Color(0xFFFBBC05), startAngle = 135f, sweepAngle = 80f, useCenter = false, topLeft = tl, size = arcSize, style = stroke)
                drawArc(Color(0xFF34A853), startAngle = 45f, sweepAngle = 90f, useCenter = false, topLeft = tl, size = arcSize, style = stroke)
                drawArc(Color(0xFF4285F4), startAngle = -10f, sweepAngle = 60f, useCenter = false, topLeft = tl, size = arcSize, style = stroke)
                drawLine(
                    color = Color(0xFF4285F4),
                    start = Offset(this.size.width * 0.52f, this.size.height * 0.50f),
                    end = Offset(this.size.width * 0.90f, this.size.height * 0.50f),
                    strokeWidth = this.size.minDimension * 0.18f,
                    cap = StrokeCap.Round
                )
            }
        }

        cleanDomain == "bing.com" || cleanDomain.endsWith(".bing.com") || cleanDomain.startsWith("bing.") -> {
            // Microsoft Bing Edge-Gradient Ribbon + Official 4-Color Microsoft Logo Emblem
            Canvas(modifier = Modifier.size(size * 0.86f)) {
                val w = this.size.width
                val h = this.size.height

                // Modern Microsoft Bing / Edge cyan-to-azure-to-teal gradient ribbon 'b'
                val bingStem = Path().apply {
                    moveTo(w * 0.14f, h * 0.06f)
                    lineTo(w * 0.35f, h * 0.14f)
                    lineTo(w * 0.35f, h * 0.66f)
                    lineTo(w * 0.67f, h * 0.48f)
                    lineTo(w * 0.49f, h * 0.40f)
                    lineTo(w * 0.43f, h * 0.27f)
                    lineTo(w * 0.78f, h * 0.41f)
                    lineTo(w * 0.78f, h * 0.61f)
                    lineTo(w * 0.35f, h * 0.86f)
                    lineTo(w * 0.14f, h * 0.74f)
                    close()
                }
                drawPath(
                    path = bingStem,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF0078D4), // Microsoft Azure Blue
                            Color(0xFF28AFEA), // Edge Cyan
                            Color(0xFF00B294)  // Edge / Bing Teal
                        ),
                        start = Offset(w * 0.14f, h * 0.06f),
                        end = Offset(w * 0.78f, h * 0.86f)
                    )
                )

                // Bright Edge-cyan upper wing highlight for dimensional polish
                val bingWing = Path().apply {
                    moveTo(w * 0.43f, h * 0.27f)
                    lineTo(w * 0.78f, h * 0.41f)
                    lineTo(w * 0.67f, h * 0.48f)
                    lineTo(w * 0.49f, h * 0.40f)
                    close()
                }
                drawPath(
                    path = bingWing,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF50E6FF), Color(0xFF00A88F)),
                        start = Offset(w * 0.43f, h * 0.27f),
                        end = Offset(w * 0.78f, h * 0.48f)
                    )
                )

                // Crisp Microsoft 4-Color Window Emblem overlaid on bottom-right of Bing logo
                val badgeSize = w * 0.48f
                val badgeLeft = w - badgeSize
                val badgeTop = h - badgeSize
                val corner = CornerRadius(badgeSize * 0.22f, badgeSize * 0.22f)

                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(badgeLeft, badgeTop),
                    size = Size(badgeSize, badgeSize),
                    cornerRadius = corner
                )
                drawRoundRect(
                    color = Color(0xFFCBD5E1),
                    topLeft = Offset(badgeLeft, badgeTop),
                    size = Size(badgeSize, badgeSize),
                    cornerRadius = corner,
                    style = Stroke(width = (w * 0.025f).coerceAtLeast(1f))
                )

                val pad = badgeSize * 0.14f
                val gap = badgeSize * 0.08f
                val tile = (badgeSize - pad * 2f - gap) / 2f
                val tileLeft1 = badgeLeft + pad
                val tileLeft2 = tileLeft1 + tile + gap
                val tileTop1 = badgeTop + pad
                val tileTop2 = tileTop1 + tile + gap

                // Microsoft 4 official brand tiles: Red-Orange, Green, Blue, Yellow
                drawRect(Color(0xFFF25022), topLeft = Offset(tileLeft1, tileTop1), size = Size(tile, tile))
                drawRect(Color(0xFF7FBA00), topLeft = Offset(tileLeft2, tileTop1), size = Size(tile, tile))
                drawRect(Color(0xFF00A4EF), topLeft = Offset(tileLeft1, tileTop2), size = Size(tile, tile))
                drawRect(Color(0xFFFFB900), topLeft = Offset(tileLeft2, tileTop2), size = Size(tile, tile))
            }
        }

        cleanDomain.contains("microsoft.com") -> {
            // Official 4-Color Microsoft Window Mark
            Canvas(modifier = Modifier.size(size * 0.68f)) {
                val w = this.size.width
                val gap = w * 0.09f
                val tile = (w - gap) / 2f
                drawRect(Color(0xFFF25022), topLeft = Offset(0f, 0f), size = Size(tile, tile))
                drawRect(Color(0xFF7FBA00), topLeft = Offset(tile + gap, 0f), size = Size(tile, tile))
                drawRect(Color(0xFF00A4EF), topLeft = Offset(0f, tile + gap), size = Size(tile, tile))
                drawRect(Color(0xFFFFB900), topLeft = Offset(tile + gap, tile + gap), size = Size(tile, tile))
            }
        }

        cleanDomain.contains("youtube") -> {
            // YouTube Play Triangle
            Canvas(modifier = Modifier.size(size * 0.62f)) {
                val w = this.size.width
                val h = this.size.height
                val tri = Path().apply {
                    moveTo(w * 0.32f, h * 0.22f)
                    lineTo(w * 0.80f, h * 0.50f)
                    lineTo(w * 0.32f, h * 0.78f)
                    close()
                }
                drawPath(tri, color = Color.White)
            }
        }

        cleanDomain.contains("bbc") -> {
            Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                listOf("B", "B", "C").forEach { ch ->
                    Box(
                        modifier = Modifier
                            .background(Color.White, RoundedCornerShape(1.dp))
                            .padding(horizontal = 2.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ch,
                            color = Color.Black,
                            fontSize = (size.value * 0.24f).sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        cleanDomain.contains("duckduckgo") -> {
            Text(
                text = "D",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                fontSize = (size.value * 0.46f).sp
            )
        }

        cleanDomain.contains("brave") -> {
            Canvas(modifier = Modifier.size(size * 0.68f)) {
                val w = this.size.width
                val h = this.size.height
                val shield = Path().apply {
                    moveTo(w * 0.5f, h * 0.08f)
                    lineTo(w * 0.88f, h * 0.24f)
                    lineTo(w * 0.78f, h * 0.72f)
                    lineTo(w * 0.5f, h * 0.94f)
                    lineTo(w * 0.22f, h * 0.72f)
                    lineTo(w * 0.12f, h * 0.24f)
                    close()
                }
                drawPath(shield, color = Color(0xFFFB542B))
            }
        }

        cleanDomain.contains("github") -> {
            Icon(
                imageVector = Icons.Default.Code,
                contentDescription = "GitHub",
                tint = Color.White,
                modifier = Modifier.size(size * 0.58f)
            )
        }

        cleanDomain.contains("x.com") || cleanDomain.contains("twitter") -> {
            Text("𝕏", color = Color.White, fontWeight = FontWeight.Black, fontSize = (size.value * 0.46f).sp)
        }

        cleanDomain.contains("linkedin") -> {
            Text("in", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.42f).sp)
        }

        cleanDomain.contains("facebook") -> {
            Text("f", color = Color.White, fontWeight = FontWeight.Black, fontSize = (size.value * 0.52f).sp)
        }

        cleanDomain.contains("cnn") -> {
            Text("CNN", color = Color.White, fontWeight = FontWeight.Black, fontSize = (size.value * 0.26f).sp)
        }

        cleanDomain.endsWith(".gov") || cleanDomain.contains(".gov.") -> {
            Icon(
                imageVector = Icons.Default.AccountBalance,
                contentDescription = cleanDomain,
                tint = Color(0xFF047857),
                modifier = Modifier.size(size * 0.58f)
            )
        }

        cleanDomain.endsWith(".edu") || cleanDomain.contains("ocw.mit") -> {
            Icon(
                imageVector = Icons.Default.School,
                contentDescription = cleanDomain,
                tint = Color(0xFF1D4ED8),
                modifier = Modifier.size(size * 0.58f)
            )
        }

        else -> {
            Icon(
                imageVector = Icons.Default.Public,
                contentDescription = brandName.ifBlank { cleanDomain },
                tint = Color(0xFF6D28D9),
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}

/**
 * Interactive Switchable Search Engine Picker (Piva Private, Google, Bing, DuckDuckGo, Brave, Yahoo, Ecosia, Wikipedia, GitHub, Scholar)
 * with authentic brand logos, !bang shortcut hints, and Direct Engine WebView Mode toggle.
 */
@Composable
fun PivaSearchEngineSelectorBar(
    selectedEngine: SearchEngineProvider,
    directWebViewMode: Boolean,
    onSelectEngine: (SearchEngineProvider) -> Unit,
    onToggleDirectWebViewMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Surface(
                    onClick = { expandedMenu = true },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(selectedEngine.brandColorHex).copy(alpha = 0.14f),
                    modifier = Modifier
                        .border(
                            1.dp,
                            Color(selectedEngine.brandColorHex).copy(alpha = 0.45f),
                            RoundedCornerShape(12.dp)
                        )
                        .testTag("search_engine_selector_dropdown_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        PivaBrandLogoBadge(
                            domain = selectedEngine.domain,
                            brandName = selectedEngine.displayName,
                            size = 22.dp
                        )
                        Column {
                            Text(
                                text = "Engine: ${selectedEngine.displayName}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${selectedEngine.bangShortcut} • Tap to switch Google, Bing & more",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Choose search engine",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = expandedMenu,
                    onDismissRequest = { expandedMenu = false },
                    modifier = Modifier.widthIn(min = 250.dp)
                ) {
                    SearchEngineProvider.entries.forEach { engine ->
                        DropdownMenuItem(
                            leadingIcon = {
                                PivaBrandLogoBadge(
                                    domain = engine.domain,
                                    brandName = engine.displayName,
                                    size = 24.dp
                                )
                            },
                            text = {
                                Column {
                                    Text(
                                        text = "${engine.displayName} (${engine.bangShortcut})",
                                        fontWeight = if (engine == selectedEngine) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (engine == selectedEngine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = engine.tagline,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            onClick = {
                                onSelectEngine(engine)
                                expandedMenu = false
                            },
                            modifier = Modifier.testTag("select_engine_item_${engine.id}")
                        )
                    }
                }
            }

            if (selectedEngine != SearchEngineProvider.PIVA_PRIVATE) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Direct Live",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Switch(
                        checked = directWebViewMode,
                        onCheckedChange = onToggleDirectWebViewMode,
                        modifier = Modifier.testTag("direct_engine_webview_switch")
                    )
                }
            }
        }

        // Quick 1-Tap Engine Switcher Strip (Piva, Google, Bing, DuckDuckGo, Brave, Wikipedia, GitHub)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                SearchEngineProvider.PIVA_PRIVATE,
                SearchEngineProvider.GOOGLE,
                SearchEngineProvider.BING,
                SearchEngineProvider.DUCKDUCKGO,
                SearchEngineProvider.BRAVE_SEARCH,
                SearchEngineProvider.WIKIPEDIA,
                SearchEngineProvider.GITHUB,
                SearchEngineProvider.GOOGLE_SCHOLAR
            ).forEach { engine ->
                val isSelected = engine == selectedEngine
                Surface(
                    onClick = { onSelectEngine(engine) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSelected) {
                        Color(engine.brandColorHex).copy(alpha = 0.22f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                    },
                    modifier = Modifier
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) Color(engine.brandColorHex) else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .testTag("quick_engine_pill_${engine.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        PivaBrandLogoBadge(
                            domain = engine.domain,
                            brandName = engine.shortName,
                            size = 18.dp
                        )
                        Text(
                            text = engine.shortName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-Featured Website Deep Scanner & User Site Indexer Dialog (Crawl4AI + Readability + RFC-9309 robots.txt).
 * Lets users submit any website URL, inspect live HTTPS/SEO/robots.txt/headings/Readability Markdown,
 * and index the primary page + internal subpages directly into Piva's Room BM25 + Cloud Firestore index.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaWebsiteScannerAndIndexerDialog(
    report: WebsiteDeepScanReport?,
    isScanning: Boolean,
    scanStatusFeedback: String?,
    onScanAndIndexSite: (String, Boolean) -> Unit,
    onOpenScannedSiteInReader: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var urlInput by remember { mutableStateOf(report?.submittedUrl.orEmpty()) }
    var includeSubpages by remember { mutableStateOf(true) }
    var showMarkdownPreview by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 760.dp)
                .heightIn(max = 760.dp)
                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .testTag("website_deep_scanner_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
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
                            imageVector = Icons.Default.Radar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "Website Deep Scanner & Site Indexer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Scan any website live (HTTPS, robots.txt, SEO, Readability MD) & index directly into Piva Search",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_site_scanner_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close website scanner")
                    }
                }

                // URL Input + Deep Scan & Index Button
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Enter Your Website URL to Scan & Index") },
                    placeholder = { Text("https://example.com or yoursite.org") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("site_scanner_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Switch(
                            checked = includeSubpages,
                            onCheckedChange = { includeSubpages = it }
                        )
                        Text(
                            text = "Also crawl & index internal subpages",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    Button(
                        onClick = {
                            if (urlInput.isNotBlank()) {
                                onScanAndIndexSite(urlInput.trim(), includeSubpages)
                            }
                        },
                        enabled = !isScanning && urlInput.isNotBlank(),
                        modifier = Modifier.testTag("run_site_deep_scan_button")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scanning…")
                        } else {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan & Index Site")
                        }
                    }
                }

                // Quick Example Sites to Test Live Scanner Immediately
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "wikipedia.org" to "https://en.wikipedia.org/wiki/Search_engine",
                        "mozilla.org" to "https://developer.mozilla.org/en-US/",
                        "nasa.gov" to "https://www.nasa.gov/",
                        "ocw.mit.edu" to "https://ocw.mit.edu/"
                    ).forEach { (label, sampleUrl) ->
                        AssistChip(
                            onClick = {
                                urlInput = sampleUrl
                                onScanAndIndexSite(sampleUrl, includeSubpages)
                            },
                            leadingIcon = {
                                PivaBrandLogoBadge(domain = label, size = 18.dp)
                            },
                            label = { Text("Scan $label", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (!scanStatusFeedback.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = scanStatusFeedback,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Detailed Live Scan Report
                if (report != null) {
                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            PivaBrandLogoBadge(domain = report.domain, brandName = report.title, size = 40.dp)
                            Column {
                                Text(
                                    text = report.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${report.canonicalUrl} • HTTP ${report.httpStatusCode} (${report.responseTimeMs}ms)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            color = if (report.seoHealthScore >= 75) Color(0xFF10B981).copy(alpha = 0.18f) else Color(0xFFF59E0B).copy(alpha = 0.18f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${report.seoHealthScore}/100",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = if (report.seoHealthScore >= 75) Color(0xFF10B981) else Color(0xFFF59E0B)
                                )
                                Text(
                                    text = "SEO Score",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (report.seoHealthScore / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    Text(
                        text = "Indexed ${report.indexedDocuments.size} page(s) • ${report.wordCount} clean words • ${report.internalLinksCount} internal links • ${report.externalLinksCount} outbound links • ${report.discoveredSitemaps.size} sitemap(s)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Audit Checklist
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        report.checklist.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.passed) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (item.passed) Color(0xFF10B981) else Color(0xFFF59E0B),
                                    modifier = Modifier.size(16.dp)
                                )
                                Column {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = item.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showMarkdownPreview = !showMarkdownPreview },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (showMarkdownPreview) "Hide Extracted MD" else "View Readability MD")
                        }
                        Button(
                            onClick = {
                                onOpenScannedSiteInReader(report.title, report.canonicalUrl, report.domain)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Page")
                        }
                    }

                    AnimatedVisibility(visible = showMarkdownPreview) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = report.readabilityMarkdown.ifBlank { "No clean markdown content extracted." },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
