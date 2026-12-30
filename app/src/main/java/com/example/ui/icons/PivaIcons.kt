package com.example.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Crisp 24x24 Iconify-inspired (Lucide / Tabler / Phosphor geometric stroke aesthetic)
 * custom vector icon library for Piva Browser & Piva AI.
 *
 * Replaces generic AI-cliché sparkle icons (`AutoAwesome`) and stock Material icons
 * with clean, modern, geometric precision strokes designed for browser, search,
 * privacy shield, crawler, DevTools, and AI research workflows.
 */
object PivaIcons {

    private fun strokeIcon(
        name: String,
        strokeWidth: Float = 1.85f,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private val strokeColor = SolidColor(Color.Black)

    /**
     * Piva AI Emblem — clean geometric compass-prism inside an orbital ring
     * (Tabler/Lucide style, zero cliché sparkles).
     */
    val PivaAi: ImageVector by lazy {
        strokeIcon("PivaAi") {
            // Outer clean geometric octagon/orbital ring
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2.5f)
                lineTo(19.5f, 6.8f)
                lineTo(19.5f, 17.2f)
                lineTo(12f, 21.5f)
                lineTo(4.5f, 17.2f)
                lineTo(4.5f, 6.8f)
                close()
            }
            // Inner intelligence diamond node
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 7.2f)
                lineTo(16.2f, 12f)
                lineTo(12f, 16.8f)
                lineTo(7.8f, 12f)
                close()
            }
            // Core precision focal dot
            path(fill = strokeColor) {
                moveTo(12f, 10.7f)
                arcTo(1.3f, 1.3f, 0f, true, true, 12f, 13.3f)
                arcTo(1.3f, 1.3f, 0f, true, true, 12f, 10.7f)
                close()
            }
        }
    }

    /**
     * Piva Shield — crisp Lucide/Tabler hexagonal security crest with verified check.
     */
    val ShieldCheck: ImageVector by lazy {
        strokeIcon("ShieldCheck") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2.8f)
                lineTo(19.5f, 5.8f)
                verticalLineTo(11.6f)
                curveTo(19.5f, 16.4f, 16.3f, 19.8f, 12f, 21.2f)
                curveTo(7.7f, 19.8f, 4.5f, 16.4f, 4.5f, 11.6f)
                verticalLineTo(5.8f)
                close()
            }
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9.2f, 12.1f)
                lineTo(11.1f, 14f)
                lineTo(15.2f, 9.8f)
            }
        }
    }

    /**
     * Shield Off / Paused state.
     */
    val ShieldOff: ImageVector by lazy {
        strokeIcon("ShieldOff") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2.8f)
                lineTo(19.5f, 5.8f)
                verticalLineTo(11.6f)
                curveTo(19.5f, 13.3f, 19.1f, 14.9f, 18.4f, 16.2f)
                moveTo(15.8f, 19.1f)
                curveTo(14.7f, 20f, 13.4f, 20.7f, 12f, 21.2f)
                curveTo(7.7f, 19.8f, 4.5f, 16.4f, 4.5f, 11.6f)
                verticalLineTo(5.8f)
                lineTo(7.5f, 4.6f)
                moveTo(3.5f, 3.5f)
                lineTo(20.5f, 20.5f)
            }
        }
    }

    /**
     * Web Crawler / Site Radar & Link Graph (Tabler `world-search` / `sitemap` style).
     */
    val SiteRadar: ImageVector by lazy {
        strokeIcon("SiteRadar") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, false, 21f, 12f)
                moveTo(3.6f, 9f)
                horizontalLineTo(15.5f)
                moveTo(3.6f, 15f)
                horizontalLineTo(20.4f)
                moveTo(11.5f, 3f)
                curveTo(9.2f, 6.2f, 9.2f, 17.8f, 11.5f, 21f)
                moveTo(12.5f, 3f)
                curveTo(14.1f, 5.3f, 14.7f, 8.3f, 14.6f, 11.5f)
                // Top-right radar pulse dot
                moveTo(17.5f, 6.5f)
                lineTo(21f, 3f)
                moveTo(16.5f, 3f)
                horizontalLineTo(21f)
                verticalLineTo(7.5f)
            }
        }
    }

    /**
     * Sitemap / Structure Tree icon (Lucide `network` style).
     */
    val SitemapTree: ImageVector by lazy {
        strokeIcon("SitemapTree") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Top root box
                moveTo(9.5f, 3.5f)
                horizontalLineTo(14.5f)
                verticalLineTo(7.5f)
                horizontalLineTo(9.5f)
                close()
                // Bottom-left box
                moveTo(3.5f, 16.5f)
                horizontalLineTo(8.5f)
                verticalLineTo(20.5f)
                horizontalLineTo(3.5f)
                close()
                // Bottom-center box
                moveTo(9.5f, 16.5f)
                horizontalLineTo(14.5f)
                verticalLineTo(20.5f)
                horizontalLineTo(9.5f)
                close()
                // Bottom-right box
                moveTo(15.5f, 16.5f)
                horizontalLineTo(20.5f)
                verticalLineTo(20.5f)
                horizontalLineTo(15.5f)
                close()
                // Connector branches
                moveTo(12f, 7.5f)
                verticalLineTo(16.5f)
                moveTo(6f, 16.5f)
                verticalLineTo(12f)
                horizontalLineTo(18f)
                verticalLineTo(16.5f)
            }
        }
    }

    /**
     * Clean Magnifier Search (Lucide `search` style).
     */
    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(11f, 3.5f)
                arcTo(7.5f, 7.5f, 0f, true, false, 11f, 18.5f)
                arcTo(7.5f, 7.5f, 0f, true, false, 11f, 3.5f)
                close()
                moveTo(20.5f, 20.5f)
                lineTo(16.4f, 16.4f)
            }
        }
    }

    /**
     * Globe / Web Search (Lucide `globe`).
     */
    val Globe: ImageVector by lazy {
        strokeIcon("Globe") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, false, 12f, 21f)
                arcTo(9f, 9f, 0f, true, false, 12f, 3f)
                close()
                moveTo(3.4f, 9.5f)
                horizontalLineTo(20.6f)
                moveTo(3.4f, 14.5f)
                horizontalLineTo(20.6f)
                moveTo(12f, 3f)
                curveTo(14.5f, 6f, 14.5f, 18f, 12f, 21f)
                moveTo(12f, 3f)
                curveTo(9.5f, 6f, 9.5f, 18f, 12f, 21f)
            }
        }
    }

    /**
     * Browser Tabs Stack (Tabler `browser-plus` / rounded tab counter frame).
     */
    val TabsStack: ImageVector by lazy {
        strokeIcon("TabsStack") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 7f)
                horizontalLineTo(17f)
                curveTo(18.1f, 7f, 19f, 7.9f, 19f, 9f)
                verticalLineTo(19f)
                curveTo(19f, 20.1f, 18.1f, 21f, 17f, 21f)
                horizontalLineTo(5f)
                curveTo(3.9f, 21f, 3f, 20.1f, 3f, 19f)
                verticalLineTo(9f)
                curveTo(3f, 7.9f, 3.9f, 7f, 5f, 7f)
                close()
                moveTo(8f, 4f)
                horizontalLineTo(19f)
                curveTo(20.1f, 4f, 21f, 4.9f, 21f, 6f)
                verticalLineTo(16f)
            }
        }
    }

    /**
     * Developer Tools / Terminal Code Inspector (Lucide `terminal-square`).
     */
    val DevTools: ImageVector by lazy {
        strokeIcon("DevTools") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 4f)
                horizontalLineTo(19f)
                curveTo(20.1f, 4f, 21f, 4.9f, 21f, 6f)
                verticalLineTo(18f)
                curveTo(21f, 19.1f, 20.1f, 20f, 19f, 20f)
                horizontalLineTo(5f)
                curveTo(3.9f, 20f, 3f, 19.1f, 3f, 18f)
                verticalLineTo(6f)
                curveTo(3f, 4.9f, 3.9f, 4f, 5f, 4f)
                close()
                moveTo(7.5f, 9.5f)
                lineTo(10.5f, 12f)
                lineTo(7.5f, 14.5f)
                moveTo(12.5f, 14.5f)
                horizontalLineTo(16.5f)
            }
        }
    }

    /**
     * Reader Mode / Clean Document View (Lucide `book-open-text`).
     */
    val ReaderPage: ImageVector by lazy {
        strokeIcon("ReaderPage") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 5.5f)
                curveTo(4f, 4.7f, 4.7f, 4f, 5.5f, 4f)
                horizontalLineTo(10f)
                curveTo(11.1f, 4f, 12f, 4.9f, 12f, 6f)
                verticalLineTo(19.5f)
                curveTo(12f, 18.7f, 11.3f, 18f, 10.5f, 18f)
                horizontalLineTo(4f)
                close()
                moveTo(20f, 5.5f)
                curveTo(20f, 4.7f, 19.3f, 4f, 18.5f, 4f)
                horizontalLineTo(14f)
                curveTo(12.9f, 4f, 12f, 4.9f, 12f, 6f)
                verticalLineTo(19.5f)
                curveTo(12f, 18.7f, 12.7f, 18f, 13.5f, 18f)
                horizontalLineTo(20f)
                close()
                moveTo(6.5f, 8.5f)
                horizontalLineTo(9.5f)
                moveTo(6.5f, 12f)
                horizontalLineTo(9.5f)
                moveTo(14.5f, 8.5f)
                horizontalLineTo(17.5f)
                moveTo(14.5f, 12f)
                horizontalLineTo(17.5f)
            }
        }
    }

    /**
     * Shred / Burn Site Data (Lucide `flame`).
     */
    val ShredFlame: ImageVector by lazy {
        strokeIcon("ShredFlame") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 21f)
                curveTo(16f, 21f, 19f, 17.8f, 19f, 13.8f)
                curveTo(19f, 10.6f, 17.2f, 8f, 15.2f, 6.2f)
                curveTo(14.9f, 8.2f, 13.7f, 9.2f, 12.5f, 9.6f)
                curveTo(13.2f, 6.8f, 12.1f, 4.2f, 9.8f, 3f)
                curveTo(9.8f, 6.4f, 5f, 9.2f, 5f, 13.8f)
                curveTo(5f, 17.8f, 8f, 21f, 12f, 21f)
                close()
            }
        }
    }

    /**
     * Password Vault / Key (Lucide `key-round`).
     */
    val KeyVault: ImageVector by lazy {
        strokeIcon("KeyVault") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(8.5f, 11f)
                arcTo(4.5f, 4.5f, 0f, true, false, 8.5f, 20f)
                arcTo(4.5f, 4.5f, 0f, true, false, 8.5f, 11f)
                close()
                moveTo(11.8f, 12.2f)
                lineTo(19.5f, 4.5f)
                moveTo(16.5f, 7.5f)
                lineTo(19f, 10f)
                moveTo(18.5f, 5.5f)
                lineTo(20.5f, 7.5f)
            }
        }
    }

    /**
     * Structured Data / Layers Extract (Lucide `layers`).
     */
    val ExtractLayers: ImageVector by lazy {
        strokeIcon("ExtractLayers") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(21f, 7.5f)
                lineTo(12f, 12f)
                lineTo(3f, 7.5f)
                close()
                moveTo(3f, 12f)
                lineTo(12f, 16.5f)
                lineTo(21f, 12f)
                moveTo(3f, 16.5f)
                lineTo(12f, 21f)
                lineTo(21f, 16.5f)
            }
        }
    }

    /**
     * Automation / Workflow Bolt (Lucide `zap` / `workflow`).
     */
    val WorkflowPulse: ImageVector by lazy {
        strokeIcon("WorkflowPulse") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(13f, 2.5f)
                lineTo(4.5f, 13.5f)
                horizontalLineTo(11.5f)
                lineTo(10.5f, 21.5f)
                lineTo(19.5f, 10.5f)
                horizontalLineTo(12.5f)
                close()
            }
        }
    }

    /**
     * NLP / Language Analysis Sliders (Lucide `scan-text`).
     */
    val NlpScan: ImageVector by lazy {
        strokeIcon("NlpScan") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 7.5f)
                verticalLineTo(5.5f)
                curveTo(3.5f, 4.4f, 4.4f, 3.5f, 5.5f, 3.5f)
                horizontalLineTo(7.5f)
                moveTo(16.5f, 3.5f)
                horizontalLineTo(18.5f)
                curveTo(19.6f, 3.5f, 20.5f, 4.4f, 20.5f, 5.5f)
                verticalLineTo(7.5f)
                moveTo(20.5f, 16.5f)
                verticalLineTo(18.5f)
                curveTo(20.5f, 19.6f, 19.6f, 20.5f, 18.5f, 20.5f)
                horizontalLineTo(16.5f)
                moveTo(7.5f, 20.5f)
                horizontalLineTo(5.5f)
                curveTo(4.4f, 20.5f, 3.5f, 19.6f, 3.5f, 18.5f)
                verticalLineTo(16.5f)
                moveTo(7.5f, 9f)
                horizontalLineTo(16.5f)
                moveTo(7.5f, 12.2f)
                horizontalLineTo(14.5f)
                moveTo(7.5f, 15.4f)
                horizontalLineTo(11.5f)
            }
        }
    }

    /**
     * Research Memory / Brain Circuit (clean geometric nodes, Lucide `cpu`).
     */
    val MemoryCore: ImageVector by lazy {
        strokeIcon("MemoryCore") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(7f, 6f)
                horizontalLineTo(17f)
                curveTo(17.6f, 6f, 18f, 6.4f, 18f, 7f)
                verticalLineTo(17f)
                curveTo(18f, 17.6f, 17.6f, 18f, 17f, 18f)
                horizontalLineTo(7f)
                curveTo(6.4f, 18f, 6f, 17.6f, 6f, 17f)
                verticalLineTo(7f)
                curveTo(6f, 6.4f, 6.4f, 6f, 7f, 6f)
                close()
                moveTo(9.5f, 9.5f)
                horizontalLineTo(14.5f)
                verticalLineTo(14.5f)
                horizontalLineTo(9.5f)
                close()
                moveTo(9.5f, 3f)
                verticalLineTo(6f)
                moveTo(14.5f, 3f)
                verticalLineTo(6f)
                moveTo(9.5f, 18f)
                verticalLineTo(21f)
                moveTo(14.5f, 18f)
                verticalLineTo(21f)
                moveTo(3f, 9.5f)
                horizontalLineTo(6f)
                moveTo(3f, 14.5f)
                horizontalLineTo(6f)
                moveTo(18f, 9.5f)
                horizontalLineTo(21f)
                moveTo(18f, 14.5f)
                horizontalLineTo(21f)
            }
        }
    }

    /**
     * Live News / Dispatch Feed (Lucide `newspaper`).
     */
    val NewsFeed: ImageVector by lazy {
        strokeIcon("NewsFeed") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 5f)
                horizontalLineTo(17f)
                curveTo(17.6f, 5f, 18f, 5.4f, 18f, 6f)
                verticalLineTo(19f)
                curveTo(18f, 19.6f, 17.6f, 20f, 17f, 20f)
                horizontalLineTo(5f)
                curveTo(4.4f, 20f, 4f, 19.6f, 4f, 19f)
                close()
                moveTo(18f, 9f)
                horizontalLineTo(20f)
                curveTo(20.6f, 9f, 21f, 9.4f, 21f, 10f)
                verticalLineTo(18f)
                curveTo(21f, 19.1f, 20.1f, 20f, 19f, 20f)
                horizontalLineTo(17f)
                moveTo(7.5f, 9f)
                horizontalLineTo(14.5f)
                moveTo(7.5f, 12.5f)
                horizontalLineTo(14.5f)
                moveTo(7.5f, 16f)
                horizontalLineTo(11.5f)
            }
        }
    }

    /**
     * Verified Lock / HTTPS Connection (Lucide `lock`).
     */
    val LockSecure: ImageVector by lazy {
        strokeIcon("LockSecure") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 11f)
                horizontalLineTo(18f)
                curveTo(19.1f, 11f, 20f, 11.9f, 20f, 13f)
                verticalLineTo(19f)
                curveTo(20f, 20.1f, 19.1f, 21f, 18f, 21f)
                horizontalLineTo(6f)
                curveTo(4.9f, 21f, 4f, 20.1f, 4f, 19f)
                verticalLineTo(13f)
                curveTo(4f, 11.9f, 4.9f, 11f, 6f, 11f)
                close()
                moveTo(8f, 11f)
                verticalLineTo(7.5f)
                curveTo(8f, 5.3f, 9.8f, 3.5f, 12f, 3.5f)
                curveTo(14.2f, 3.5f, 16f, 5.3f, 16f, 7.5f)
                verticalLineTo(11f)
            }
        }
    }

    /**
     * Navigation Arrow Left / Back (Lucide `arrow-left`).
     */
    val ArrowLeft: ImageVector by lazy {
        strokeIcon("ArrowLeft") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19f, 12f)
                horizontalLineTo(5f)
                moveTo(11.5f, 5.5f)
                lineTo(5f, 12f)
                lineTo(11.5f, 18.5f)
            }
        }
    }

    /**
     * Navigation Arrow Right / Forward (Lucide `arrow-right`).
     */
    val ArrowRight: ImageVector by lazy {
        strokeIcon("ArrowRight") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 12f)
                horizontalLineTo(19f)
                moveTo(12.5f, 5.5f)
                lineTo(19f, 12f)
                lineTo(12.5f, 18.5f)
            }
        }
    }

    /**
     * Shopping / Price Compare Tag (Lucide `tag`).
     */
    val PriceTag: ImageVector by lazy {
        strokeIcon("PriceTag") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12.5f, 3.5f)
                horizontalLineTo(5.5f)
                curveTo(4.4f, 3.5f, 3.5f, 4.4f, 3.5f, 5.5f)
                verticalLineTo(12.5f)
                lineTo(12.3f, 21.3f)
                curveTo(13.1f, 22.1f, 14.4f, 22.1f, 15.2f, 21.3f)
                lineTo(21.3f, 15.2f)
                curveTo(22.1f, 14.4f, 22.1f, 13.1f, 21.3f, 12.3f)
                close()
            }
            path(fill = strokeColor) {
                moveTo(8f, 7f)
                arcTo(1.2f, 1.2f, 0f, true, true, 8f, 9.4f)
                arcTo(1.2f, 1.2f, 0f, true, true, 8f, 7f)
                close()
            }
        }
    }

    /**
     * Compass / Discover / Explore (Lucide `compass`).
     */
    val Compass: ImageVector by lazy {
        strokeIcon("Compass") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, false, 12f, 21f)
                arcTo(9f, 9f, 0f, true, false, 12f, 3f)
                close()
                moveTo(15.8f, 8.2f)
                lineTo(13.7f, 13.7f)
                lineTo(8.2f, 15.8f)
                lineTo(10.3f, 10.3f)
                close()
            }
        }
    }

    /**
     * Clean Bookmark Ribbon (Lucide `bookmark`).
     */
    val BookmarkRibbon: ImageVector by lazy {
        strokeIcon("BookmarkRibbon") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 4.5f)
                curveTo(6f, 3.7f, 6.7f, 3f, 7.5f, 3f)
                horizontalLineTo(16.5f)
                curveTo(17.3f, 3f, 18f, 3.7f, 18f, 4.5f)
                verticalLineTo(21f)
                lineTo(12f, 16.8f)
                lineTo(6f, 21f)
                close()
            }
        }
    }

    /**
     * Clean Fact-Check / Verified Badge (Lucide `badge-check`).
     */
    val VerifiedCheck: ImageVector by lazy {
        strokeIcon("VerifiedCheck") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2.8f)
                lineTo(14.7f, 4.5f)
                lineTo(17.9f, 4.8f)
                lineTo(19.2f, 7.7f)
                lineTo(21.2f, 10.2f)
                lineTo(20.4f, 13.3f)
                lineTo(20.8f, 16.5f)
                lineTo(18f, 18.2f)
                lineTo(15.8f, 20.5f)
                lineTo(12f, 19.8f)
                lineTo(8.2f, 20.5f)
                lineTo(6f, 18.2f)
                lineTo(3.2f, 16.5f)
                lineTo(3.6f, 13.3f)
                lineTo(2.8f, 10.2f)
                lineTo(4.8f, 7.7f)
                lineTo(6.1f, 4.8f)
                lineTo(9.3f, 4.5f)
                close()
                moveTo(8.8f, 12.1f)
                lineTo(11f, 14.3f)
                lineTo(15.5f, 9.7f)
            }
        }
    }

    /**
     * Clean Desktop Monitor (Lucide `monitor`).
     */
    val DesktopMonitor: ImageVector by lazy {
        strokeIcon("DesktopMonitor") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 4f)
                horizontalLineTo(20f)
                curveTo(20.6f, 4f, 21f, 4.4f, 21f, 5f)
                verticalLineTo(15f)
                curveTo(21f, 15.6f, 20.6f, 16f, 20f, 16f)
                horizontalLineTo(4f)
                curveTo(3.4f, 16f, 3f, 15.6f, 3f, 15f)
                verticalLineTo(5f)
                curveTo(3f, 4.4f, 3.4f, 4f, 4f, 4f)
                close()
                moveTo(8f, 20f)
                horizontalLineTo(16f)
                moveTo(12f, 16f)
                verticalLineTo(20f)
            }
        }
    }

    /**
     * Clean Moon / Dark Page Mode (Lucide `moon`).
     */
    val DarkMoon: ImageVector by lazy {
        strokeIcon("DarkMoon") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20.2f, 14.8f)
                arcTo(8.2f, 8.2f, 0f, true, true, 9.2f, 3.8f)
                arcTo(6.5f, 6.5f, 0f, false, false, 20.2f, 14.8f)
                close()
            }
        }
    }

    /**
     * Clean Audio Wave / Listen Read-Aloud (Lucide `audio-lines`).
     */
    val AudioWave: ImageVector by lazy {
        strokeIcon("AudioWave") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 10f)
                verticalLineTo(14f)
                moveTo(8f, 6f)
                verticalLineTo(18f)
                moveTo(12f, 3.5f)
                verticalLineTo(20.5f)
                moveTo(16f, 7.5f)
                verticalLineTo(16.5f)
                moveTo(20f, 10f)
                verticalLineTo(14f)
            }
        }
    }

    /**
     * Clean Translate / Multilingual Icon (Lucide `languages`).
     */
    val Languages: ImageVector by lazy {
        strokeIcon("Languages") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 6f)
                horizontalLineTo(13f)
                moveTo(8.5f, 4f)
                verticalLineTo(6f)
                moveTo(11f, 6f)
                curveTo(10.2f, 9.8f, 7.8f, 12.6f, 4.5f, 14.5f)
                moveTo(6f, 9.5f)
                curveTo(7.4f, 11.4f, 9.5f, 13f, 12f, 14f)
                moveTo(13.5f, 20f)
                lineTo(17f, 11.5f)
                lineTo(20.5f, 20f)
                moveTo(14.8f, 17f)
                horizontalLineTo(19.2f)
            }
        }
    }

    /**
     * Clean Knowledge Graph / Connected Nodes (Lucide `share-2` / graph).
     */
    val KnowledgeGraph: ImageVector by lazy {
        strokeIcon("KnowledgeGraph") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 9.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 6f, 14.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 6f, 9.5f)
                close()
                moveTo(18f, 4f)
                arcTo(2.5f, 2.5f, 0f, true, false, 18f, 9f)
                arcTo(2.5f, 2.5f, 0f, true, false, 18f, 4f)
                close()
                moveTo(18f, 15f)
                arcTo(2.5f, 2.5f, 0f, true, false, 18f, 20f)
                arcTo(2.5f, 2.5f, 0f, true, false, 18f, 15f)
                close()
                moveTo(8.3f, 10.9f)
                lineTo(15.7f, 7.6f)
                moveTo(8.3f, 13.1f)
                lineTo(15.7f, 16.4f)
            }
        }
    }

    /**
     * Clean Image Frame (Lucide `image`).
     */
    val ImageFrame: ImageVector by lazy {
        strokeIcon("ImageFrame") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 4f)
                horizontalLineTo(19f)
                curveTo(20.1f, 4f, 21f, 4.9f, 21f, 6f)
                verticalLineTo(18f)
                curveTo(21f, 19.1f, 20.1f, 20f, 19f, 20f)
                horizontalLineTo(5f)
                curveTo(3.9f, 20f, 3f, 19.1f, 3f, 18f)
                verticalLineTo(6f)
                curveTo(3f, 4.9f, 3.9f, 4f, 5f, 4f)
                close()
                moveTo(4f, 16.5f)
                lineTo(9.5f, 11.5f)
                lineTo(14f, 15.5f)
                lineTo(16.8f, 13f)
                lineTo(20.5f, 16.5f)
            }
            path(fill = strokeColor) {
                moveTo(9f, 7.8f)
                arcTo(1.3f, 1.3f, 0f, true, true, 9f, 10.4f)
                arcTo(1.3f, 1.3f, 0f, true, true, 9f, 7.8f)
                close()
            }
        }
    }

    /**
     * Clean Video Play Frame (Lucide `play-square`).
     */
    val VideoPlay: ImageVector by lazy {
        strokeIcon("VideoPlay") {
            path(
                stroke = strokeColor,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 4f)
                horizontalLineTo(19f)
                curveTo(20.1f, 4f, 21f, 4.9f, 21f, 6f)
                verticalLineTo(18f)
                curveTo(21f, 19.1f, 20.1f, 20f, 19f, 20f)
                horizontalLineTo(5f)
                curveTo(3.9f, 20f, 3f, 19.1f, 3f, 18f)
                verticalLineTo(6f)
                curveTo(3f, 4.9f, 3.9f, 4f, 5f, 4f)
                close()
                moveTo(10f, 9f)
                lineTo(15.5f, 12f)
                lineTo(10f, 15f)
                close()
            }
        }
    }
}
