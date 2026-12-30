package com.example.data.remote

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import com.example.data.Bm25RankingEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

enum class PivaAiStudioTab(val id: String, val label: String) {
    CHAT_RAG("chat_rag", "Chat & RAG"),
    DOCUMENT_ANALYZER("doc_ai", "Document AI"),
    IMAGE_STUDIO("image_gen", "Image Studio"),
    VIDEO_STUDIO("video_studio", "Video Studio")
}

data class PivaAiChatSession(
    val id: String,
    val title: String,
    val messages: List<AiChatMessage>,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class PivaUploadedDocument(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val fileTypeLabel: String,
    val pageCount: Int,
    val wordCount: Int,
    val extractedText: String,
    val chunks: List<String>,
    val previewBitmaps: List<Bitmap> = emptyList(),
    val addedAtMs: Long = System.currentTimeMillis()
)

enum class PivaDocAnalysisAction(val id: String, val label: String, val instruction: String) {
    EXECUTIVE_SUMMARY(
        id = "exec_summary",
        label = "Summary",
        instruction = "Produce a structured Executive Summary and section/chapter-by-chapter breakdown citing exact document names and page/section numbers."
    ),
    TABLES_AND_DATA(
        id = "tables_data",
        label = "Tables & Data",
        instruction = "Extract all tables, numbers, financial ratios, dates, and key metrics into clean Markdown tables with exact source citations and anomaly notes."
    ),
    CONTRACT_AUDIT(
        id = "contract_audit",
        label = "Audit & Risks",
        instruction = "Analyze key obligations, clauses, deadlines, risks, invoices/totals, or research methodology strengths & weaknesses with page references."
    ),
    QUIZ_AND_FLASHCARDS(
        id = "quiz_flashcards",
        label = "Quiz & Cards",
        instruction = "Create 5 active-recall flashcards (Q -> A) and 5 multiple-choice quiz questions with an answer key strictly grounded in the uploaded documents."
    ),
    TRANSLATE_NEPALI(
        id = "translate_ne",
        label = "Translate Nepali",
        instruction = "Translate the core content and key takeaways accurately into natural Nepali (नेपाली) while preserving headings, numbers, and technical terms."
    ),
    TRANSLATE_SPANISH(
        id = "translate_es",
        label = "Translate Spanish",
        instruction = "Translate the core content and key takeaways accurately into clear Spanish while preserving structure, numbers, and terminology."
    ),
    COMPARE_DOCS(
        id = "compare_docs",
        label = "Compare Docs",
        instruction = "Compare all uploaded documents side-by-side: shared facts, differences, conflicting numbers, and unique insights in a structured comparison table."
    )
}

enum class PivaImageAspectRatio(val id: String, val label: String, val sdkAspectRatio: AspectRatio) {
    SQUARE_1_1("1_1", "1:1 Square", AspectRatio.SQUARE_1x1),
    LANDSCAPE_16_9("16_9", "16:9 Wide", AspectRatio.LANDSCAPE_16x9),
    PORTRAIT_9_16("9_16", "9:16 Reel", AspectRatio.PORTRAIT_9x16),
    CLASSIC_4_3("4_3", "4:3 Photo", AspectRatio.LANDSCAPE_4x3),
    PORTRAIT_3_4("3_4", "3:4 Poster", AspectRatio.PORTRAIT_3x4)
}

enum class PivaImageStudioMode(val id: String, val label: String, val subtitle: String) {
    AI_DESIGN_FREE(
        id = "design_free",
        label = "AI Design & Poster (Free)",
        subtitle = "Gemini-directed logos, posters, thumbnails & photo overlays — works without Blaze billing"
    ),
    AI_PHOTO_BLAZE(
        id = "photo_blaze",
        label = "AI Photo (Blaze Plan)",
        subtitle = "Photorealistic raster synthesis & AI photo editing (requires Firebase Blaze billing)"
    )
}

enum class PivaImageModelTier(val id: String, val modelName: String, val label: String) {
    PIVA_VISION_HD("piva_hd", "gemini-nano-banana-2.1", "Piva Vision HD"),
    PIVA_VISION_PRO("piva_pro", "gemini-3-pro-image", "Piva Vision Pro"),
    PIVA_VISION_FAST("piva_fast", "gemini-3.1-flash-lite-image", "Piva Vision Fast")
}

data class PivaVectorShapeLayer(
    val shapeType: String, // circle, ring, rect, pill, triangle, star, line
    val colorHex: String,
    val opacity: Float,
    val cx: Float, // 0..1 normalized
    val cy: Float, // 0..1 normalized
    val width: Float, // 0..1 normalized
    val height: Float, // 0..1 normalized
    val rotationDeg: Float = 0f
)

data class PivaVectorDesignSpec(
    val headline: String,
    val subtitle: String,
    val badgeText: String,
    val bgStartHex: String,
    val bgEndHex: String,
    val accentHex: String,
    val textHex: String,
    val shapes: List<PivaVectorShapeLayer>
)

enum class PivaImageStylePreset(val id: String, val label: String, val promptModifier: String) {
    NATURAL("natural", "Photorealistic", "photorealistic studio photography, crisp natural lighting, high dynamic range, sharp details"),
    LOGO_BRAND("logo", "Logo & Brand", "clean modern vector logo design, balanced minimal geometry, crisp edges, centered on solid neutral backdrop"),
    YOUTUBE_THUMB("yt_thumb", "Thumbnail", "high-contrast eye-catching YouTube thumbnail composition, dramatic lighting, vibrant depth, clean focal subject"),
    PRODUCT_STUDIO("product", "Product Shot", "commercial luxury product photography on minimalist studio pedestal, softbox rim light, ultra clean reflections"),
    ILLUSTRATION("illustration", "Illustration", "editorial digital illustration, rich cohesive color palette, expressive brushwork, gallery-grade composition"),
    CINEMATIC_3D("cinematic_3d", "3D Render", "cinematic 3D render, volumetric lighting, physically based materials, ultra detailed textures")
}

data class PivaGeneratedImageItem(
    val id: String,
    val prompt: String,
    val isEdit: Boolean,
    val aspectRatioLabel: String,
    val modelLabel: String,
    val bitmap: Bitmap,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class PivaVideoStyle(
    val id: String,
    val label: String,
    val aspectRatio: PivaImageAspectRatio
) {
    CINEMATIC("cinematic", "Cinematic 16:9", PivaImageAspectRatio.LANDSCAPE_16_9),
    SHORT_REEL("reel", "Short Reel 9:16", PivaImageAspectRatio.PORTRAIT_9_16),
    PRODUCT_AD("product_ad", "Product Ad 16:9", PivaImageAspectRatio.LANDSCAPE_16_9),
    EXPLAINER("explainer", "Explainer 16:9", PivaImageAspectRatio.LANDSCAPE_16_9),
    ANIMATED_STORY("animated", "Animated Story", PivaImageAspectRatio.LANDSCAPE_16_9)
}

data class PivaVideoSceneShot(
    val sceneNumber: Int,
    val durationSeconds: Int,
    val visualDescription: String,
    val cameraMotion: String,
    val voiceoverNarration: String,
    val subtitleLine: String,
    val veoMotionPrompt: String,
    val keyframeBitmap: Bitmap? = null
)

data class PivaVideoProductionJob(
    val jobId: String,
    val prompt: String,
    val style: PivaVideoStyle,
    val statusLabel: String,
    val progressFraction: Float,
    val isRunning: Boolean,
    val title: String = "",
    val totalDurationSeconds: Int = 0,
    val srtSubtitles: String = "",
    val scenes: List<PivaVideoSceneShot> = emptyList(),
    val renderedMp4Path: String? = null,
    val keyframeNotice: String? = null,
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Piva AI Studio Engine — Unified Multimodal AI Platform powered by Firebase AI Logic (`Firebase.ai`):
 * 1. Document Analyzer (Docling / Marker / Unstructured / AnythingLLM workspace): ingests PDFs,
 *    DOCX, XLSX, PPTX, CSV, TXT, Markdown, and images with zero storage permissions and runs
 *    multi-document RAG Q&A, OCR, table extraction, quizzes, flashcards, and translation.
 * 2. Image Studio (Gemini Nano Banana 2.1 / Pro / Lite): real runtime text-to-image generation
 *    and image-to-image AI editing with custom aspect ratios and MediaStore gallery export.
 * 3. Video Production Studio (Veo 3.1 / ComfyUI / LTX-2 Ready): async job queue generating
 *    structured director storyboards, camera motion prompts, .SRT subtitles, voiceover scripts,
 *    and real AI-generated keyframe visuals.
 * 4. Visual Understanding in Chat (Qwen3-VL / Gemini Multimodal): upload screenshots, charts,
 *    or photos in Piva AI Chat for instant grounded visual analysis.
 */
object PivaAiStudioEngine {

    private const val TAG = "PivaAiStudioEngine"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

    private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_PHRASES = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    private val primaryTextModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackTextModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val videoStoryboardSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Compelling short production title"),
                "scenes" to Schema.array(
                    description = "3 to 4 sequential cinematic scenes",
                    items = Schema.obj(
                        properties = mapOf(
                            "sceneNumber" to Schema.integer(),
                            "durationSeconds" to Schema.integer(),
                            "visualDescription" to Schema.string(description = "Detailed visual frame composition for keyframe generation"),
                            "cameraMotion" to Schema.string(description = "Camera lens, angle, and movement direction"),
                            "voiceoverNarration" to Schema.string(description = "Spoken narration line for this scene"),
                            "subtitleLine" to Schema.string(description = "Concise on-screen subtitle caption"),
                            "veoMotionPrompt" to Schema.string(description = "Direct text-to-video motion prompt ready for Veo 3.1 or LTX-2")
                        )
                    )
                )
            )
        )
    }

    private fun createStoryboardModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = videoStoryboardSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryStoryboardModel by lazy {
        createStoryboardModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackStoryboardModel by lazy {
        createStoryboardModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val vectorDesignSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "headline" to Schema.string(description = "Short punchy headline (2 to 6 words) matching the prompt"),
                "subtitle" to Schema.string(description = "Concise tagline or visual caption (4 to 12 words)"),
                "badgeText" to Schema.string(description = "Short uppercase category badge (1 to 3 words)"),
                "bgStartHex" to Schema.string(description = "6-digit hex color like #0F172A for background gradient start"),
                "bgEndHex" to Schema.string(description = "6-digit hex color like #312E81 for background gradient end"),
                "accentHex" to Schema.string(description = "6-digit vibrant accent hex color like #38BDF8"),
                "textHex" to Schema.string(description = "6-digit high-contrast foreground text hex like #F8FAFC"),
                "shapes" to Schema.array(
                    description = "8 to 14 layered vector artwork primitives composing the illustration, logo, or emblem",
                    items = Schema.obj(
                        properties = mapOf(
                            "shapeType" to Schema.enumeration(listOf("circle", "ring", "rect", "pill", "triangle", "star", "line")),
                            "colorHex" to Schema.string(description = "6-digit hex color like #F59E0B"),
                            "opacity" to Schema.double(description = "Opacity from 0.15 to 1.0"),
                            "cx" to Schema.double(description = "Normalized horizontal center 0.05 to 0.95"),
                            "cy" to Schema.double(description = "Normalized vertical center 0.05 to 0.95"),
                            "width" to Schema.double(description = "Normalized width 0.04 to 0.75"),
                            "height" to Schema.double(description = "Normalized height 0.04 to 0.75"),
                            "rotationDeg" to Schema.double(description = "Rotation angle in degrees -180 to 180")
                        )
                    )
                )
            )
        )
    }

    private fun createVectorDesignModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = vectorDesignSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryVectorDesignModel by lazy {
        createVectorDesignModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackVectorDesignModel by lazy {
        createVectorDesignModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientError(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFailover(
        primary: GenerativeModel = primaryTextModel,
        fallback: GenerativeModel = fallbackTextModel,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, "Piva AI • Gemini 4") }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientError(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, "Piva AI • Flash-Lite") }
    }

    /**
     * Loads and downsamples an image URI safely (< 1280px max edge) for multimodal Gemini inference
     * and Image-to-Image editing while staying far below the 20 MB inline payload limit.
     */
    suspend fun decodeScaledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 1280
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null

            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxDimensionPx * 2 ||
                boundsOpts.outHeight / sampleSize > maxDimensionPx * 2
            ) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val maxSide = maxOf(decoded.width, decoded.height)
            if (maxSide <= maxDimensionPx) return@withContext decoded
            val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
            if (scaled !== decoded) decoded.recycle()
            scaled
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap from URI: $uri", e)
            null
        }
    }

    /**
     * Multi-Format Document Ingestion (Docling / Marker / Unstructured style):
     * Reads PDFs (via PdfRenderer page bitmaps for OCR & visual table analysis), DOCX/XLSX/PPTX
     * (via ZipInputStream XML extraction), CSV/TXT/MD/JSON/HTML/Code files, and Image documents.
     */
    suspend fun ingestDocumentFromUri(
        context: Context,
        uri: Uri
    ): PivaUploadedDocument? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri).orEmpty().lowercase(Locale.US)
            val displayName = queryDisplayName(context, uri).ifBlank { "Document_${System.currentTimeMillis() % 10000}" }
            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)

            when {
                mimeType.contains("pdf") || ext == "pdf" -> {
                    val renderedPages = mutableListOf<Bitmap>()
                    var totalPages = 0
                    resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            totalPages = renderer.pageCount
                            val pagesToRender = totalPages.coerceAtMost(4)
                            for (i in 0 until pagesToRender) {
                                renderer.openPage(i).use { page ->
                                    val targetWidth = 1080
                                    val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1).toFloat()
                                    val targetHeight = (page.height * scale).toInt().coerceIn(200, 1800)
                                    val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                                    val canvas = Canvas(bmp)
                                    canvas.drawColor(Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    renderedPages.add(bmp)
                                }
                            }
                        }
                    }
                    val metaNote = "PDF Document \"$displayName\" ($totalPages pages total; ${renderedPages.size} page images rasterized for Piva AI visual OCR, table, and figure extraction)."
                    PivaUploadedDocument(
                        id = "doc_${UUID.randomUUID().toString().take(8)}",
                        displayName = displayName,
                        mimeType = mimeType.ifBlank { "application/pdf" },
                        fileTypeLabel = "PDF • $totalPages pg",
                        pageCount = totalPages.coerceAtLeast(1),
                        wordCount = 0,
                        extractedText = metaNote,
                        chunks = listOf(metaNote),
                        previewBitmaps = renderedPages
                    )
                }

                mimeType.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "webp") -> {
                    val bmp = decodeScaledBitmapFromUri(context, uri, maxDimensionPx = 1280) ?: return@withContext null
                    val metaNote = "Visual Document \"$displayName\" (${bmp.width}x${bmp.height}px) ready for OCR, chart, diagram, and visual Q&A."
                    PivaUploadedDocument(
                        id = "doc_${UUID.randomUUID().toString().take(8)}",
                        displayName = displayName,
                        mimeType = mimeType.ifBlank { "image/jpeg" },
                        fileTypeLabel = "IMAGE OCR",
                        pageCount = 1,
                        wordCount = 0,
                        extractedText = metaNote,
                        chunks = listOf(metaNote),
                        previewBitmaps = listOf(bmp)
                    )
                }

                ext in setOf("docx", "xlsx", "pptx") ||
                    mimeType.contains("officedocument") -> {
                    val extracted = resolver.openInputStream(uri)?.use { stream ->
                        extractOpenXmlOfficeText(stream, ext)
                    }.orEmpty().trim()
                    val cleanText = extracted.ifBlank {
                        "Uploaded Office file \"$displayName\" (empty or protected XML stream)."
                    }
                    val chunks = PivaLiveWebSearchCrawler.chunkText(cleanText, maxChars = 1100, overlap = 150)
                    val words = cleanText.split(Regex("\\s+")).count { it.isNotBlank() }
                    PivaUploadedDocument(
                        id = "doc_${UUID.randomUUID().toString().take(8)}",
                        displayName = displayName,
                        mimeType = mimeType.ifBlank { "application/octet-stream" },
                        fileTypeLabel = ext.uppercase(Locale.US).ifBlank { "OFFICE" },
                        pageCount = (words / 350).coerceAtLeast(1),
                        wordCount = words,
                        extractedText = cleanText.take(48_000),
                        chunks = chunks.take(36)
                    )
                }

                else -> {
                    val rawText = resolver.openInputStream(uri)?.use { stream ->
                        val bytes = ByteArray(180_000)
                        val read = stream.read(bytes)
                        if (read > 0) String(bytes, 0, read, Charsets.UTF_8) else ""
                    }.orEmpty().trim()
                    val cleanText = rawText
                        .replace("\r\n", "\n")
                        .replace(Regex("\n{3,}"), "\n\n")
                        .trim()
                        .ifBlank { "Uploaded file \"$displayName\" contained no readable UTF-8 text." }
                    val chunks = PivaLiveWebSearchCrawler.chunkText(cleanText, maxChars = 1100, overlap = 150)
                    val words = cleanText.split(Regex("\\s+")).count { it.isNotBlank() }
                    val label = when {
                        ext == "csv" || mimeType.contains("csv") -> "CSV DATA"
                        ext == "json" -> "JSON"
                        ext == "md" -> "MARKDOWN"
                        ext in setOf("kt", "py", "js", "ts", "java", "sql", "html", "xml") -> ext.uppercase(Locale.US)
                        else -> "TEXT"
                    }
                    PivaUploadedDocument(
                        id = "doc_${UUID.randomUUID().toString().take(8)}",
                        displayName = displayName,
                        mimeType = mimeType.ifBlank { "text/plain" },
                        fileTypeLabel = label,
                        pageCount = (words / 350).coerceAtLeast(1),
                        wordCount = words,
                        extractedText = cleanText.take(48_000),
                        chunks = chunks.take(36)
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to ingest document URI $uri", e)
            null
        }
    }

    /**
     * Pure-Kotlin OpenXML extractor for `.docx` (Word), `.xlsx` (Excel), and `.pptx` (PowerPoint)
     * using `ZipInputStream` — zero native/heavy third-party dependencies required.
     */
    internal fun extractOpenXmlOfficeText(inputStream: InputStream, extension: String): String {
        val sb = StringBuilder()
        val xmlTagRegex = Regex("<[^>]+>")
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.lowercase(Locale.US)
                val isTarget = when (extension) {
                    "docx" -> name == "word/document.xml" || name.startsWith("word/header") || name.startsWith("word/footer")
                    "xlsx" -> name == "xl/sharedstrings.xml" || name.startsWith("xl/worksheets/sheet")
                    "pptx" -> name.startsWith("ppt/slides/slide") && name.endsWith(".xml")
                    else -> name.endsWith(".xml") && (name.contains("document") || name.contains("slide") || name.contains("sheet"))
                }
                if (isTarget) {
                    val rawXml = zis.bufferedReader(Charsets.UTF_8).readText().take(120_000)
                    val withBreaks = rawXml
                        .replace(Regex("</(?:w:p|a:p|row|si)>", RegexOption.IGNORE_CASE), "\n")
                        .replace(Regex("</(?:w:tc|c)>", RegexOption.IGNORE_CASE), " | ")
                    val plain = xmlTagRegex.replace(withBreaks, " ")
                        .replace("&amp;", "&")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&quot;", "\"")
                        .replace("&apos;", "'")
                        .replace(Regex("[ \\t]+"), " ")
                        .replace(Regex("\n{3,}"), "\n\n")
                        .trim()
                    if (plain.isNotBlank()) {
                        if (name.startsWith("ppt/slides/slide")) {
                            val slideNum = name.substringAfter("slide").substringBefore(".")
                            sb.appendLine("--- Slide $slideNum ---")
                        }
                        sb.appendLine(plain)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
                if (sb.length > 48_000) break
            }
        }
        return sb.toString().trim()
    }

    /**
     * Haystack / LlamaIndex-inspired Multi-Document Chunk Retriever:
     * Ranks all chunks across uploaded documents by query stem overlap + exact phrase hits so
     * multi-document Q&A retrieves the exact highest-signal passages with document & section tags.
     */
    fun retrieveRelevantDocumentChunks(
        query: String,
        documents: List<PivaUploadedDocument>,
        maxChunks: Int = 8
    ): List<Triple<String, Int, String>> {
        if (documents.isEmpty()) return emptyList()
        val qLower = query.trim().lowercase(Locale.US)
        val qStems = Bm25RankingEngine.tokenize(query, filterStopWords = true)
            .map { Bm25RankingEngine.stemWord(it) }
            .distinct()

        data class ScoredChunk(val docName: String, val chunkIdx: Int, val text: String, val score: Double)
        val scored = mutableListOf<ScoredChunk>()
        for (doc in documents) {
            doc.chunks.forEachIndexed { idx, chunk ->
                val lower = chunk.lowercase(Locale.US)
                val chunkStems = Bm25RankingEngine.tokenize(lower, filterStopWords = true)
                    .map { Bm25RankingEngine.stemWord(it) }
                    .toSet()
                val overlap = if (qStems.isEmpty()) 0.5 else qStems.count { it in chunkStems }.toDouble() / qStems.size.toDouble()
                val phraseBonus = if (qLower.length >= 4 && lower.contains(qLower)) 1.2 else 0.0
                val leadBonus = if (idx == 0) 0.22 else 0.0
                scored.add(ScoredChunk(doc.displayName, idx + 1, chunk, overlap * 3.0 + phraseBonus + leadBonus))
            }
        }
        return scored
            .sortedByDescending { it.score }
            .take(maxChunks)
            .map { Triple(it.docName, it.chunkIdx, it.text) }
    }

    /**
     * Real Streaming Multi-Document Analyzer & Q&A powered by Firebase AI Logic (`gemini-4-hydrogen`
     * with `gemini-3.5-flash-lite` failover). Supports both text-based documents and visual PDF/image OCR!
     */
    suspend fun analyzeDocumentsStreaming(
        documents: List<PivaUploadedDocument>,
        userQuestion: String,
        action: PivaDocAnalysisAction? = null,
        onStreamUpdate: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        if (documents.isEmpty()) {
            throw IllegalArgumentException("Upload at least one PDF, DOCX, CSV, TXT, or Image document first.")
        }
        val cleanQuestion = userQuestion.trim().ifBlank {
            action?.instruction ?: PivaDocAnalysisAction.EXECUTIVE_SUMMARY.instruction
        }
        val retrievedChunks = retrieveRelevantDocumentChunks(cleanQuestion, documents, maxChunks = 10)
        val bitmapsToAttach = documents.flatMap { it.previewBitmaps }.take(4)

        val promptText = buildString {
            appendLine("You are Piva AI Document Analyzer (powered by structured OCR, table extraction, and grounded multi-document RAG).")
            appendLine("Strictly ground every claim in the uploaded documents below. Never invent numbers, names, or clauses.")
            appendLine("Cite the exact document name and section/page number (e.g. [Report.pdf • Page 2] or [Data.csv • Section 1]) for key facts.")
            appendLine()
            appendLine("Uploaded Workspace Documents (${documents.size}):")
            documents.forEachIndexed { idx, doc ->
                appendLine("${idx + 1}. ${doc.displayName} (${doc.fileTypeLabel}, ${doc.pageCount} pages, ${doc.wordCount} words)")
            }
            appendLine()
            if (retrievedChunks.isNotEmpty()) {
                appendLine("=== RETRIEVED DOCUMENT PASSAGES ===")
                retrievedChunks.forEach { (docName, sectionIdx, text) ->
                    appendLine("[$docName • Section $sectionIdx]:")
                    appendLine(text.take(1100))
                    appendLine()
                }
            }
            if (bitmapsToAttach.isNotEmpty()) {
                appendLine("NOTE: ${bitmapsToAttach.size} rendered document/PDF page image(s) are attached visually. Read all text, tables, charts, and figures directly from those images too.")
            }
            if (action != null) {
                appendLine("Requested Analysis Mode: ${action.label} — ${action.instruction}")
            }
            appendLine("User Request: $cleanQuestion")
        }

        val inputContent = content {
            bitmapsToAttach.forEach { bmp -> image(bmp) }
            text(promptText)
        }

        runWithFailover { model, _ ->
            val sb = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamUpdate(sb.toString())
                }
            }
            sb.toString().trim().takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Piva AI returned an empty document analysis.")
        }
    }

    /**
     * Multimodal Visual Understanding in Piva AI Chat (screenshots, charts, diagrams, OCR, product ID).
     */
    suspend fun analyzeImageInChatStreaming(
        bitmap: Bitmap,
        userQuestion: String,
        onStreamUpdate: (String, String) -> Unit
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val cleanQuestion = userQuestion.trim().ifBlank {
            "Describe this image in detail, extract any visible text (OCR), and explain key charts, objects, or insights."
        }
        val prompt = content {
            image(bitmap)
            text(
                """
                You are Piva AI Visual Intelligence Assistant.
                Analyze the attached image thoroughly:
                1. Answer the user's question directly and accurately.
                2. Extract any visible text, numbers, chart values, or code accurately.
                3. Format cleanly using Markdown headings and bullet points.

                User Question: $cleanQuestion
                """.trimIndent()
            )
        }
        var usedBadge = "Piva AI • Vision"
        val answer = runWithFailover { model, badge ->
            usedBadge = "$badge • Vision"
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamUpdate(sb.toString(), "$usedBadge • Streaming…")
                }
            }
            sb.toString().trim().takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Empty visual analysis response.")
        }
        answer to usedBadge
    }

    /**
     * Free-Tier AI Design, Logo, Poster & Thumbnail Generator powered by live Gemini (`gemini-4-hydrogen`
     * with `gemini-3.5-flash-lite` failover — requires NO Blaze billing).
     * Gemini authors a custom color palette, typography, and layered geometric vector composition via structured JSON,
     * which is then rendered at crisp 1024px resolution (or composited with a user's reference photo).
     */
    suspend fun generateVectorDesignImage(
        prompt: String,
        aspectRatio: PivaImageAspectRatio = PivaImageAspectRatio.SQUARE_1_1,
        stylePreset: PivaImageStylePreset? = null,
        referenceBitmap: Bitmap? = null
    ): Bitmap = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            throw IllegalArgumentException("Please enter a design prompt first.")
        }
        val designInstruction = """
            You are Piva AI Graphic & Vector Designer.
            Design an expressive, cohesive, modern graphic artwork (logo, poster, thumbnail, or visual emblem) for:
            "$cleanPrompt"
            Style direction: ${stylePreset?.label ?: "Modern Editorial"} (${stylePreset?.promptModifier ?: "balanced geometry and bold color harmony"}).
            Aspect ratio: ${aspectRatio.label}.
            ${if (referenceBitmap != null) "An existing photo is provided as background — harmonize the color palette and typography overlay with the attached image." else ""}
            Create 10 to 14 well-composed layered vector shapes (mountains, sun/moon, emblems, waves, geometric rings, stars, framing bars) that visually depict the prompt's subject cleanly.
            Return ONLY valid JSON matching the schema.
        """.trimIndent()

        val rawJson = runWithFailover(
            primary = primaryVectorDesignModel,
            fallback = fallbackVectorDesignModel
        ) { model, _ ->
            val sb = StringBuilder()
            val req = content {
                if (referenceBitmap != null) image(referenceBitmap)
                text(designInstruction)
            }
            model.generateContentStream(req).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString().trim()
        }

        val spec = parseVectorDesignJson(rawJson, cleanPrompt)
        renderVectorDesignSpecToBitmap(spec, aspectRatio, referenceBitmap)
    }

    internal fun parseVectorDesignJson(rawJson: String, fallbackPrompt: String): PivaVectorDesignSpec {
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            val obj = JSONObject(cleaned)
            val shapesArr = obj.optJSONArray("shapes") ?: JSONArray()
            val shapes = mutableListOf<PivaVectorShapeLayer>()
            for (i in 0 until shapesArr.length()) {
                val s = shapesArr.optJSONObject(i) ?: continue
                shapes.add(
                    PivaVectorShapeLayer(
                        shapeType = s.optString("shapeType", "circle").lowercase(Locale.US),
                        colorHex = s.optString("colorHex", "#38BDF8"),
                        opacity = s.optDouble("opacity", 0.75).toFloat().coerceIn(0.1f, 1.0f),
                        cx = s.optDouble("cx", 0.5).toFloat().coerceIn(0.02f, 0.98f),
                        cy = s.optDouble("cy", 0.45).toFloat().coerceIn(0.02f, 0.98f),
                        width = s.optDouble("width", 0.3).toFloat().coerceIn(0.03f, 0.95f),
                        height = s.optDouble("height", 0.3).toFloat().coerceIn(0.03f, 0.95f),
                        rotationDeg = s.optDouble("rotationDeg", 0.0).toFloat()
                    )
                )
            }
            PivaVectorDesignSpec(
                headline = obj.optString("headline", fallbackPrompt.take(36)).ifBlank { fallbackPrompt.take(36) },
                subtitle = obj.optString("subtitle", "").take(90),
                badgeText = obj.optString("badgeText", "PIVA AI DESIGN").ifBlank { "PIVA AI" }.take(24),
                bgStartHex = obj.optString("bgStartHex", "#0F172A"),
                bgEndHex = obj.optString("bgEndHex", "#312E81"),
                accentHex = obj.optString("accentHex", "#38BDF8"),
                textHex = obj.optString("textHex", "#F8FAFC"),
                shapes = shapes
            )
        } catch (_: RuntimeException) {
            fun extractStr(src: String, key: String, fallback: String): String {
                val m = Regex("\"$key\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(src)
                return m?.groupValues?.get(1)?.replace("\\\"", "\"")?.ifBlank { fallback } ?: fallback
            }
            fun extractDouble(src: String, key: String, fallback: Double): Double {
                return Regex("\"$key\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").find(src)?.groupValues?.get(1)?.toDoubleOrNull() ?: fallback
            }
            val shapesChunk = cleaned.substringAfter("\"shapes\"", "")
            val shapeBlocks = Regex("\\{[^{}]*\\}").findAll(shapesChunk).map { it.value }.toList()
            val shapes = shapeBlocks.map { blk ->
                PivaVectorShapeLayer(
                    shapeType = extractStr(blk, "shapeType", "circle").lowercase(Locale.US),
                    colorHex = extractStr(blk, "colorHex", "#38BDF8"),
                    opacity = extractDouble(blk, "opacity", 0.75).toFloat().coerceIn(0.1f, 1.0f),
                    cx = extractDouble(blk, "cx", 0.5).toFloat().coerceIn(0.02f, 0.98f),
                    cy = extractDouble(blk, "cy", 0.45).toFloat().coerceIn(0.02f, 0.98f),
                    width = extractDouble(blk, "width", 0.3).toFloat().coerceIn(0.03f, 0.95f),
                    height = extractDouble(blk, "height", 0.3).toFloat().coerceIn(0.03f, 0.95f),
                    rotationDeg = extractDouble(blk, "rotationDeg", 0.0).toFloat()
                )
            }
            PivaVectorDesignSpec(
                headline = extractStr(cleaned, "headline", fallbackPrompt.take(36)),
                subtitle = extractStr(cleaned, "subtitle", ""),
                badgeText = extractStr(cleaned, "badgeText", "PIVA AI DESIGN"),
                bgStartHex = extractStr(cleaned, "bgStartHex", "#0F172A"),
                bgEndHex = extractStr(cleaned, "bgEndHex", "#312E81"),
                accentHex = extractStr(cleaned, "accentHex", "#38BDF8"),
                textHex = extractStr(cleaned, "textHex", "#F8FAFC"),
                shapes = shapes
            )
        }
    }

    private fun safeParseColor(hex: String, fallback: Int): Int {
        val norm = hex.trim().let { if (it.startsWith("#")) it else "#$it" }
        return runCatching { Color.parseColor(norm) }.getOrDefault(fallback)
    }

    private fun renderVectorDesignSpecToBitmap(
        spec: PivaVectorDesignSpec,
        aspectRatio: PivaImageAspectRatio,
        referenceBitmap: Bitmap?
    ): Bitmap {
        val (w, h) = when (aspectRatio) {
            PivaImageAspectRatio.SQUARE_1_1 -> 1024 to 1024
            PivaImageAspectRatio.LANDSCAPE_16_9 -> 1024 to 576
            PivaImageAspectRatio.PORTRAIT_9_16 -> 576 to 1024
            PivaImageAspectRatio.CLASSIC_4_3 -> 1024 to 768
            PivaImageAspectRatio.PORTRAIT_3_4 -> 768 to 1024
        }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val wf = w.toFloat()
        val hf = h.toFloat()

        val bgStart = safeParseColor(spec.bgStartHex, Color.parseColor("#0F172A"))
        val bgEnd = safeParseColor(spec.bgEndHex, Color.parseColor("#312E81"))
        val accent = safeParseColor(spec.accentHex, Color.parseColor("#38BDF8"))
        val fgText = safeParseColor(spec.textHex, Color.parseColor("#F8FAFC"))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (referenceBitmap != null && !referenceBitmap.isRecycled) {
            // Center-crop user photo as base backdrop
            val bmpAspect = referenceBitmap.width.toFloat() / referenceBitmap.height.coerceAtLeast(1).toFloat()
            val viewAspect = wf / hf
            val drawW: Float
            val drawH: Float
            if (bmpAspect > viewAspect) {
                drawH = hf
                drawW = hf * bmpAspect
            } else {
                drawW = wf
                drawH = wf / bmpAspect
            }
            val dst = RectF((wf - drawW) / 2f, (hf - drawH) / 2f, (wf + drawW) / 2f, (hf + drawH) / 2f)
            canvas.drawBitmap(referenceBitmap, Rect(0, 0, referenceBitmap.width, referenceBitmap.height), dst, paint)
            paint.shader = LinearGradient(0f, hf * 0.25f, 0f, hf, Color.argb(40, 0, 0, 0), Color.argb(215, 9, 13, 22), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, wf, hf, paint)
            paint.shader = null
        } else {
            paint.shader = LinearGradient(0f, 0f, wf, hf, bgStart, bgEnd, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, wf, hf, paint)
            paint.shader = null
        }

        // Draw Gemini-authored vector layers
        spec.shapes.forEach { layer ->
            val col = safeParseColor(layer.colorHex, accent)
            val cx = layer.cx * wf
            val cy = layer.cy * hf
            val sw = layer.width * wf
            val sh = layer.height * hf
            val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = col
                alpha = (layer.opacity * (if (referenceBitmap != null) 140 else 255)).toInt().coerceIn(25, 255)
            }
            canvas.save()
            canvas.rotate(layer.rotationDeg, cx, cy)
            when (layer.shapeType) {
                "circle" -> {
                    canvas.drawOval(RectF(cx - sw / 2f, cy - sh / 2f, cx + sw / 2f, cy + sh / 2f), shapePaint)
                }
                "ring" -> {
                    shapePaint.style = Paint.Style.STROKE
                    shapePaint.strokeWidth = (minOf(sw, sh) * 0.08f).coerceIn(4f, 22f)
                    canvas.drawOval(RectF(cx - sw / 2f, cy - sh / 2f, cx + sw / 2f, cy + sh / 2f), shapePaint)
                }
                "pill" -> {
                    val r = minOf(sw, sh) / 2f
                    canvas.drawRoundRect(RectF(cx - sw / 2f, cy - sh / 2f, cx + sw / 2f, cy + sh / 2f), r, r, shapePaint)
                }
                "rect" -> {
                    canvas.drawRoundRect(RectF(cx - sw / 2f, cy - sh / 2f, cx + sw / 2f, cy + sh / 2f), 20f, 20f, shapePaint)
                }
                "triangle" -> {
                    val path = Path().apply {
                        moveTo(cx, cy - sh / 2f)
                        lineTo(cx + sw / 2f, cy + sh / 2f)
                        lineTo(cx - sw / 2f, cy + sh / 2f)
                        close()
                    }
                    canvas.drawPath(path, shapePaint)
                }
                "star" -> {
                    val path = Path()
                    val outerR = minOf(sw, sh) / 2f
                    val innerR = outerR * 0.45f
                    for (pt in 0 until 10) {
                        val r = if (pt % 2 == 0) outerR else innerR
                        val ang = Math.toRadians((pt * 36.0) - 90.0)
                        val px = cx + (r * kotlin.math.cos(ang)).toFloat()
                        val py = cy + (r * kotlin.math.sin(ang)).toFloat()
                        if (pt == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    canvas.drawPath(path, shapePaint)
                }
                "line" -> {
                    shapePaint.style = Paint.Style.STROKE
                    shapePaint.strokeWidth = (sh * 0.14f).coerceIn(3f, 16f)
                    shapePaint.strokeCap = Paint.Cap.ROUND
                    canvas.drawLine(cx - sw / 2f, cy, cx + sw / 2f, cy, shapePaint)
                }
                else -> {
                    canvas.drawCircle(cx, cy, minOf(sw, sh) / 2f, shapePaint)
                }
            }
            canvas.restore()
        }

        // Crisp Editorial Typography Overlay
        val pad = minOf(wf, hf) * 0.08f
        val textW = (wf - pad * 2f).toInt().coerceAtLeast(160)

        // Top badge pill
        val badgeText = spec.badgeText.uppercase(Locale.US)
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgText
            textSize = minOf(wf, hf) * 0.028f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val badgeW = badgeTextPaint.measureText(badgeText) + 36f
        val badgeH = badgeTextPaint.textSize + 24f
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            alpha = 215
        }
        canvas.drawRoundRect(RectF(pad, pad, pad + badgeW, pad + badgeH), badgeH / 2f, badgeH / 2f, badgeBg)
        canvas.drawText(badgeText, pad + 18f, pad + badgeH * 0.68f, badgeTextPaint)

        // Bottom Headline & Subtitle Card
        val headPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgText
            textSize = minOf(wf, hf) * 0.068f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(12f, 0f, 3f, Color.argb(140, 0, 0, 0))
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgText
            alpha = 225
            textSize = minOf(wf, hf) * 0.034f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val headLayout = StaticLayout.Builder.obtain(spec.headline, 0, spec.headline.length, headPaint, textW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(2)
            .build()
        val subLayout = if (spec.subtitle.isNotBlank()) {
            StaticLayout.Builder.obtain(spec.subtitle, 0, spec.subtitle.length, subPaint, textW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(2)
                .build()
        } else null

        val totalTextH = headLayout.height + (subLayout?.height?.plus(14) ?: 0)
        val textTop = hf - pad - totalTextH
        canvas.save()
        canvas.translate(pad, textTop)
        headLayout.draw(canvas)
        if (subLayout != null) {
            canvas.translate(0f, headLayout.height + 14f)
            subLayout.draw(canvas)
        }
        canvas.restore()

        return bitmap
    }

    /**
     * Real Runtime AI Raster Image Generator & Image-to-Image Editor powered by Firebase AI Logic
     * (`gemini-nano-banana-2.1`, `gemini-3-pro-image`, `gemini-3.1-flash-lite-image` — requires Firebase Blaze plan).
     * Automatically fails over across image tiers on transient errors and enforces strict transparent error propagation (zero mocks).
     */
    suspend fun generateOrEditImage(
        prompt: String,
        aspectRatio: PivaImageAspectRatio = PivaImageAspectRatio.SQUARE_1_1,
        modelTier: PivaImageModelTier = PivaImageModelTier.PIVA_VISION_HD,
        stylePreset: PivaImageStylePreset? = null,
        referenceBitmap: Bitmap? = null
    ): Bitmap = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            throw IllegalArgumentException("Please enter an image prompt or edit instruction.")
        }
        val fullPrompt = if (referenceBitmap != null) {
            if (stylePreset != null) {
                "$cleanPrompt. Apply style: ${stylePreset.promptModifier}."
            } else {
                cleanPrompt
            }
        } else {
            if (stylePreset != null) {
                "$cleanPrompt, ${stylePreset.promptModifier}"
            } else {
                cleanPrompt
            }
        }

        val candidateTiers = buildList {
            add(modelTier)
            if (modelTier != PivaImageModelTier.PIVA_VISION_FAST) add(PivaImageModelTier.PIVA_VISION_FAST)
            if (modelTier != PivaImageModelTier.PIVA_VISION_HD) add(PivaImageModelTier.PIVA_VISION_HD)
        }

        var lastError: Exception? = null
        for (tier in candidateTiers) {
            currentCoroutineContext().ensureActive()
            try {
                val config = generationConfig {
                    responseModalities = listOf(ResponseModality.IMAGE)
                    imageConfig = ImageConfig.builder()
                        .setAspectRatio(aspectRatio.sdkAspectRatio)
                        .setImageSize(ImageSize.SIZE_1K)
                        .build()
                }
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = tier.modelName,
                    generationConfig = config
                )
                val response = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
                    if (referenceBitmap != null) {
                        model.generateContent(
                            content {
                                image(referenceBitmap)
                                text(fullPrompt)
                            }
                        )
                    } else {
                        model.generateContent(fullPrompt)
                    }
                }
                val imagePart = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                if (imagePart?.image != null) {
                    return@withContext imagePart.image
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    lastError = e
                    Log.w(TAG, "${tier.label} timed out; trying next tier if available")
                    continue
                }
                throw e
            } catch (e: Exception) {
                lastError = e
                val msg = e.localizedMessage.orEmpty().lowercase(Locale.US)
                // If billing/free-tier limit: 0 is hit, fail immediately without wasting retries
                if (msg.contains("billing") || msg.contains("limit: 0") || msg.contains("free_tier")) {
                    throw e
                }
                if (!isTransientError(e)) {
                    throw e
                }
                Log.w(TAG, "${tier.label} hit transient error (${e.message}); trying fallback image tier")
            }
        }

        throw lastError ?: IllegalStateException(
            "No image was returned by ${modelTier.label}. Verify Firebase Blaze billing on project rising-area-466511-g1."
        )
    }

    /**
     * Saves a generated AI image directly to the device Photos/Gallery via MediaStore
     * (zero storage permissions needed on Android 10+).
     */
    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        displayTitle: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = "PivaAI_${displayTitle.replace(Regex("[^a-zA-Z0-9]+"), "_").take(28)}_${System.currentTimeMillis() % 100000}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PivaAI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create gallery entry.")
            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IllegalStateException("Failed to encode PNG.")
                }
            } ?: throw IllegalStateException("Unable to open gallery output stream.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            safeName
        }
    }

    /**
     * Async Video Production Pipeline:
     * 1. Gemini (`gemini-4-hydrogen` -> `gemini-3.5-flash-lite`, free tier — no billing required) directs
     *    a 3-scene storyboard, camera motions, voiceover script, .SRT subtitles, and Veo/LTX-2 prompts.
     * 2. Optionally generates AI photo keyframes when enabled (requires Firebase Blaze billing; gracefully
     *    continues to Step 3 with a clear notice if Blaze is not active).
     * 3. Encodes a real playable H.264 `.mp4` video file on-device via MediaCodec + MediaMuxer!
     */
    suspend fun runVideoProductionJob(
        context: Context?,
        jobId: String,
        prompt: String,
        style: PivaVideoStyle,
        referenceBitmap: Bitmap? = null,
        generateKeyframes: Boolean = false,
        onProgress: (PivaVideoProductionJob) -> Unit
    ): PivaVideoProductionJob = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        var current = PivaVideoProductionJob(
            jobId = jobId,
            prompt = cleanPrompt,
            style = style,
            statusLabel = "Step 1/3: Directing shot-by-shot storyboard, script & subtitles…",
            progressFraction = 0.20f,
            isRunning = true
        )
        onProgress(current)

        val storyboardPrompt = """
            You are Piva AI Video Director. Create a tight 3-scene video production plan for:
            "$cleanPrompt"
            Style: ${style.label} (${style.aspectRatio.label}).
            ${if (referenceBitmap != null) "Match the visual style, colors, and subject of the attached reference frame." else ""}
            Return valid JSON strictly matching the schema with 3 sequential scenes (each 4-5 seconds).
        """.trimIndent()

        val jsonStr = runWithFailover(
            primary = primaryStoryboardModel,
            fallback = fallbackStoryboardModel
        ) { model, _ ->
            val sb = StringBuilder()
            val reqContent = content {
                if (referenceBitmap != null) image(referenceBitmap)
                text(storyboardPrompt)
            }
            model.generateContentStream(reqContent).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString().trim()
        }

        val (title, parsedScenes) = parseVideoStoryboardJson(jsonStr, cleanPrompt)
        val totalSec = parsedScenes.sumOf { it.durationSeconds }
        val srt = buildSrtSubtitles(parsedScenes)

        val updatedScenes = parsedScenes.toMutableList()
        var keyframeNotice: String? = null

        current = current.copy(
            title = title,
            scenes = updatedScenes,
            totalDurationSeconds = totalSec,
            srtSubtitles = srt,
            statusLabel = if (generateKeyframes) {
                "Step 2/3: Generating AI photo keyframes…"
            } else {
                "Step 2/3: Preparing HD storyboard frames & synced captions…"
            },
            progressFraction = 0.42f,
            isRunning = true
        )
        onProgress(current)

        if (generateKeyframes && updatedScenes.isNotEmpty()) {
            val scenesToRender = updatedScenes.size.coerceAtMost(2)
            for (i in 0 until scenesToRender) {
                currentCoroutineContext().ensureActive()
                val shot = updatedScenes[i]
                current = current.copy(
                    statusLabel = "Step 2/3: Synthesizing Scene ${shot.sceneNumber} AI photo keyframe…",
                    progressFraction = if (i == 0) 0.48f else 0.56f
                )
                onProgress(current)
                try {
                    val keyframe = generateOrEditImage(
                        prompt = "${shot.visualDescription}. Camera: ${shot.cameraMotion}. Cinematic video still frame, high production value.",
                        aspectRatio = style.aspectRatio,
                        modelTier = PivaImageModelTier.PIVA_VISION_HD,
                        referenceBitmap = if (i == 0) referenceBitmap else null
                    )
                    updatedScenes[i] = shot.copy(keyframeBitmap = keyframe)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Keyframe ${shot.sceneNumber} skipped: ${e.message}")
                    keyframeNotice = "AI photo keyframes require Firebase Blaze billing — rendered HD animated storyboard MP4 instead."
                    break
                }
            }
        }

        var renderedMp4Path: String? = null
        if (context != null) {
            current = current.copy(
                scenes = updatedScenes,
                keyframeNotice = keyframeNotice,
                statusLabel = "Step 3/3: Encoding playable H.264 MP4 video on-device…",
                progressFraction = 0.65f,
                isRunning = true
            )
            onProgress(current)
            val fallbackFrames = listOfNotNull(referenceBitmap)
            val mp4Result = runCatching {
                PivaOnDeviceMp4VideoRenderer.renderStoryboardToMp4(
                    context = context,
                    jobId = jobId,
                    title = title,
                    style = style,
                    scenes = updatedScenes,
                    fallbackBitmaps = fallbackFrames,
                    onEncodeProgress = { frac ->
                        onProgress(
                            current.copy(
                                statusLabel = "Step 3/3: Encoding H.264 MP4 video (${(frac * 100).toInt()}%)…",
                                progressFraction = 0.65f + (frac * 0.32f)
                            )
                        )
                    }
                )
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.e(TAG, "On-device MP4 encoding failed", err)
            }.getOrNull()
            renderedMp4Path = mp4Result?.absolutePath
        }

        val renderedCount = updatedScenes.count { it.keyframeBitmap != null }
        val finalJob = current.copy(
            scenes = updatedScenes,
            renderedMp4Path = renderedMp4Path,
            keyframeNotice = keyframeNotice,
            statusLabel = buildString {
                append(if (renderedMp4Path != null) "MP4 Video Ready" else "Storyboard Ready")
                append(" • ${updatedScenes.size} scenes • ${totalSec}s")
                if (renderedCount > 0) append(" • $renderedCount AI keyframes")
            },
            progressFraction = 1.0f,
            isRunning = false
        )
        onProgress(finalJob)
        finalJob
    }

    internal fun parseVideoStoryboardJson(
        rawJson: String,
        fallbackPrompt: String
    ): Pair<String, List<PivaVideoSceneShot>> {
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            val json = JSONObject(cleaned)
            val title = json.optString("title", fallbackPrompt.take(54)).ifBlank { fallbackPrompt.take(54) }
            val scenesArr: JSONArray = json.optJSONArray("scenes") ?: JSONArray()
            val scenes = mutableListOf<PivaVideoSceneShot>()
            for (i in 0 until scenesArr.length()) {
                val obj = scenesArr.optJSONObject(i) ?: continue
                val visualDesc = obj.optString("visualDescription", "").ifBlank { obj.optString("visualPrompt", "") }
                val voiceover = obj.optString("voiceoverNarration", "").ifBlank { obj.optString("narration", "") }
                scenes.add(
                    PivaVideoSceneShot(
                        sceneNumber = obj.optInt("sceneNumber", i + 1),
                        durationSeconds = obj.optInt("durationSeconds", 5).coerceIn(2, 15),
                        visualDescription = visualDesc,
                        cameraMotion = obj.optString("cameraMotion", "Smooth cinematic pan"),
                        voiceoverNarration = voiceover,
                        subtitleLine = obj.optString("subtitleLine", "").ifBlank { voiceover },
                        veoMotionPrompt = obj.optString("veoMotionPrompt", "").ifBlank { visualDesc }
                    )
                )
            }
            title to scenes
        } catch (_: RuntimeException) {
            // Pure-Kotlin fallback for JVM unit tests where android.jar stubs org.json
            fun extractStr(block: String, vararg keys: String): String {
                for (k in keys) {
                    val m = Regex("\"$k\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(block)
                    if (m != null) return m.groupValues[1].replace("\\\"", "\"").replace("\\n", "\n")
                }
                return ""
            }
            fun extractInt(block: String, key: String, defaultVal: Int): Int {
                return Regex("\"$key\"\\s*:\\s*(\\d+)").find(block)?.groupValues?.get(1)?.toIntOrNull() ?: defaultVal
            }
            val title = extractStr(cleaned, "title").ifBlank { fallbackPrompt.take(54) }
            val scenesChunk = cleaned.substringAfter("\"scenes\"", "")
            val objectBlocks = Regex("\\{[^{}]*\\}").findAll(scenesChunk).map { it.value }.toList()
            val scenes = objectBlocks.mapIndexed { i, block ->
                val visualDesc = extractStr(block, "visualDescription", "visualPrompt")
                val voiceover = extractStr(block, "voiceoverNarration", "narration")
                PivaVideoSceneShot(
                    sceneNumber = extractInt(block, "sceneNumber", i + 1),
                    durationSeconds = extractInt(block, "durationSeconds", 5).coerceIn(2, 15),
                    visualDescription = visualDesc,
                    cameraMotion = extractStr(block, "cameraMotion").ifBlank { "Smooth cinematic pan" },
                    voiceoverNarration = voiceover,
                    subtitleLine = extractStr(block, "subtitleLine").ifBlank { voiceover },
                    veoMotionPrompt = extractStr(block, "veoMotionPrompt").ifBlank { visualDesc }
                )
            }
            title to scenes
        }
    }

    internal fun buildSrtSubtitles(scenes: List<PivaVideoSceneShot>): String {
        val sb = StringBuilder()
        var cursorSec = 0
        scenes.forEachIndexed { idx, scene ->
            val start = formatSrtTime(cursorSec)
            cursorSec += scene.durationSeconds.coerceAtLeast(2)
            val end = formatSrtTime(cursorSec)
            val line = scene.subtitleLine.ifBlank { scene.voiceoverNarration }.ifBlank { scene.visualDescription.take(80) }
            sb.appendLine(idx + 1)
            sb.appendLine("$start --> $end")
            sb.appendLine(line)
            sb.appendLine()
        }
        return sb.toString().trim()
    }

    private fun formatSrtTime(totalSeconds: Int): String {
        val hrs = totalSeconds / 3600
        val mins = (totalSeconds % 3600) / 60
        val secs = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d:%02d,000", hrs, mins, secs)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
            }.orEmpty()
        } catch (_: Exception) {
            uri.lastPathSegment.orEmpty()
        }
    }
}
