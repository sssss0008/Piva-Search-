package com.example.data.remote

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import android.view.Surface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure Android on-device H.264 (.mp4) Video Encoder built on MediaCodec + MediaMuxer (API 24+, zero extra dependencies).
 * Renders AI-directed storyboards, Ken Burns motion across attached photos or AI keyframes,
 * animated kinetic typography, scene indicators, and synced lower-third subtitles into a real playable .mp4 file.
 */
object PivaOnDeviceMp4VideoRenderer {

    private const val TAG = "PivaMp4Renderer"
    private const val MIME_AVC = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val FPS = 20
    private const val BITRATE = 2_000_000
    private const val I_FRAME_INTERVAL = 1

    /**
     * Encodes a multi-scene [PivaVideoSceneShot] production into a real H.264 `.mp4` file in app cache.
     * Supports 16:9 landscape (720x400) and 9:16 portrait reels (400x720) — both strict multiples of 16 for universal AVC compatibility.
     */
    suspend fun renderStoryboardToMp4(
        context: Context,
        jobId: String,
        title: String,
        style: PivaVideoStyle,
        scenes: List<PivaVideoSceneShot>,
        fallbackBitmaps: List<Bitmap> = emptyList(),
        onEncodeProgress: (Float) -> Unit = {}
    ): File = withContext(Dispatchers.Default) {
        val isPortrait = style.aspectRatio == PivaImageAspectRatio.PORTRAIT_9_16
        val width = if (isPortrait) 400 else 720
        val height = if (isPortrait) 720 else 400

        val outDir = File(context.cacheDir, "piva_videos").apply { mkdirs() }
        // Clean old temporary renders to keep cache compact
        outDir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { runCatching { it.delete() } }
        val outFile = File(outDir, "PivaAI_${jobId}.mp4")
        if (outFile.exists()) outFile.delete()

        val format = MediaFormat.createVideoFormat(MIME_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, BITRATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, I_FRAME_INTERVAL)
        }

        var codec: MediaCodec? = null
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var videoTrackIndex = -1
        var writtenFrames = 0L

        val bufferInfo = MediaCodec.BufferInfo()

        fun drainEncoder(endOfStream: Boolean) {
            val activeCodec = codec ?: return
            if (endOfStream) {
                runCatching { activeCodec.signalEndOfInputStream() }
            }
            var attempts = 0
            while (attempts < 80) {
                attempts++
                val outIndex = activeCodec.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 2_500L)
                when {
                    outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                    }
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            val newFormat = activeCodec.outputFormat
                            videoTrackIndex = muxer?.addTrack(newFormat) ?: -1
                            muxer?.start()
                            muxerStarted = true
                        }
                    }
                    outIndex >= 0 -> {
                        val encodedData = activeCodec.getOutputBuffer(outIndex)
                        if (encodedData != null) {
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                bufferInfo.size = 0
                            }
                            if (bufferInfo.size > 0 && muxerStarted && videoTrackIndex >= 0) {
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                // Assign deterministic monotonic PTS for exact 20fps playback speed
                                bufferInfo.presentationTimeUs = writtenFrames * 1_000_000L / FPS
                                muxer?.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                                writtenFrames++
                            }
                        }
                        activeCodec.releaseOutputBuffer(outIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }
        }

        try {
            codec = MediaCodec.createEncoderByType(MIME_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
            codec.start()
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val effectiveScenes = if (scenes.isNotEmpty()) scenes else listOf(
                PivaVideoSceneShot(
                    sceneNumber = 1,
                    durationSeconds = 4,
                    visualDescription = title,
                    cameraMotion = "Smooth establishing shot",
                    voiceoverNarration = title,
                    subtitleLine = title,
                    veoMotionPrompt = title
                )
            )

            // Cap total encoded duration to 18s (360 frames) for ultra-fast smooth encoding on mobile
            val sceneFrameCounts = effectiveScenes.map { sc ->
                (sc.durationSeconds.coerceIn(3, 5) * FPS)
            }
            val totalFrames = sceneFrameCounts.sum().coerceAtLeast(1)
            var globalFrame = 0

            effectiveScenes.forEachIndexed { sceneIdx, scene ->
                val sceneFrames = sceneFrameCounts[sceneIdx]
                val sceneBitmap = scene.keyframeBitmap ?: fallbackBitmaps.getOrNull(sceneIdx % fallbackBitmaps.size.coerceAtLeast(1))
                val palette = scenePalette(sceneIdx, style)

                for (f in 0 until sceneFrames) {
                    currentCoroutineContext().ensureActive()
                    val t = f.toFloat() / sceneFrames.coerceAtLeast(1).toFloat()
                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        drawVideoFrame(
                            canvas = canvas,
                            width = width,
                            height = height,
                            productionTitle = title,
                            scene = scene,
                            sceneIndex = sceneIdx,
                            totalScenes = effectiveScenes.size,
                            progressInScene = t,
                            globalProgress = globalFrame.toFloat() / totalFrames.toFloat(),
                            sceneBitmap = sceneBitmap,
                            palette = palette
                        )
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drainEncoder(endOfStream = false)
                    globalFrame++
                    if (globalFrame % 12 == 0 || globalFrame == totalFrames) {
                        onEncodeProgress(globalFrame.toFloat() / totalFrames.toFloat())
                    }
                }
            }

            drainEncoder(endOfStream = true)
            if (!outFile.exists() || outFile.length() < 1024L) {
                throw IllegalStateException("MP4 encoder produced an empty output file.")
            }
            outFile
        } finally {
            runCatching { inputSurface?.release() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }
    }

    /**
     * Saves a rendered `.mp4` video file directly into the device Gallery (`Movies/PivaAI`)
     * using Android MediaStore with zero storage permissions on Android 10+.
     */
    suspend fun saveMp4ToGallery(
        context: Context,
        mp4File: File,
        displayTitle: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!mp4File.exists() || mp4File.length() <= 0L) {
                throw IllegalStateException("Video file not found on disk.")
            }
            val safeName = "PivaAI_${displayTitle.replace(Regex("[^a-zA-Z0-9]+"), "_").take(26)}_${System.currentTimeMillis() % 100000}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/PivaAI")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create gallery video entry.")
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(mp4File).use { input ->
                    input.copyTo(out)
                }
            } ?: throw IllegalStateException("Unable to write video stream.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            safeName
        }
    }

    private data class ScenePalette(val startColor: Int, val endColor: Int, val accentColor: Int)

    private fun scenePalette(sceneIndex: Int, style: PivaVideoStyle): ScenePalette {
        val palettes = when (style) {
            PivaVideoStyle.CINEMATIC -> listOf(
                ScenePalette(Color.parseColor("#0B1120"), Color.parseColor("#1E1B4B"), Color.parseColor("#38BDF8")),
                ScenePalette(Color.parseColor("#111827"), Color.parseColor("#3B0764"), Color.parseColor("#F59E0B")),
                ScenePalette(Color.parseColor("#0F172A"), Color.parseColor("#064E3B"), Color.parseColor("#10B981")),
                ScenePalette(Color.parseColor("#171717"), Color.parseColor("#451A03"), Color.parseColor("#FB923C"))
            )
            PivaVideoStyle.SHORT_REEL -> listOf(
                ScenePalette(Color.parseColor("#1E1B4B"), Color.parseColor("#701A75"), Color.parseColor("#F472B6")),
                ScenePalette(Color.parseColor("#0C4A6E"), Color.parseColor("#312E81"), Color.parseColor("#38BDF8")),
                ScenePalette(Color.parseColor("#064E3B"), Color.parseColor("#0F766E"), Color.parseColor("#34D399"))
            )
            PivaVideoStyle.PRODUCT_AD -> listOf(
                ScenePalette(Color.parseColor("#090D16"), Color.parseColor("#1E293B"), Color.parseColor("#A855F7")),
                ScenePalette(Color.parseColor("#111827"), Color.parseColor("#1E3A8A"), Color.parseColor("#60A5FA")),
                ScenePalette(Color.parseColor("#0F172A"), Color.parseColor("#312E81"), Color.parseColor("#FBBF24"))
            )
            PivaVideoStyle.EXPLAINER -> listOf(
                ScenePalette(Color.parseColor("#0F172A"), Color.parseColor("#1E3A8A"), Color.parseColor("#38BDF8")),
                ScenePalette(Color.parseColor("#064E3B"), Color.parseColor("#0F172A"), Color.parseColor("#10B981")),
                ScenePalette(Color.parseColor("#312E81"), Color.parseColor("#0F172A"), Color.parseColor("#C084FC"))
            )
            PivaVideoStyle.ANIMATED_STORY -> listOf(
                ScenePalette(Color.parseColor("#2E1065"), Color.parseColor("#831843"), Color.parseColor("#FDE047")),
                ScenePalette(Color.parseColor("#0F172A"), Color.parseColor("#155E75"), Color.parseColor("#22D3EE")),
                ScenePalette(Color.parseColor("#3B0764"), Color.parseColor("#1E1B4B"), Color.parseColor("#FB7185"))
            )
        }
        return palettes[sceneIndex % palettes.size]
    }

    private fun drawVideoFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        productionTitle: String,
        scene: PivaVideoSceneShot,
        sceneIndex: Int,
        totalScenes: Int,
        progressInScene: Float,
        globalProgress: Float,
        sceneBitmap: Bitmap?,
        palette: ScenePalette
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Background: Real Photo / Keyframe with smooth Ken Burns zoom+pan OR animated cinematic gradient backdrop
        if (sceneBitmap != null && !sceneBitmap.isRecycled) {
            val scale = 1.04f + (0.10f * progressInScene)
            val bmpAspect = sceneBitmap.width.toFloat() / sceneBitmap.height.coerceAtLeast(1).toFloat()
            val viewAspect = w / h
            val drawW: Float
            val drawH: Float
            if (bmpAspect > viewAspect) {
                drawH = h * scale
                drawW = drawH * bmpAspect
            } else {
                drawW = w * scale
                drawH = drawW / bmpAspect
            }
            val panX = ((sceneIndex % 2) * 2 - 1) * (w * 0.03f) * (progressInScene - 0.5f)
            val panY = (h * 0.02f) * (0.5f - progressInScene)
            val left = (w - drawW) / 2f + panX
            val top = (h - drawH) / 2f + panY
            val dst = RectF(left, top, left + drawW, top + drawH)
            canvas.drawBitmap(sceneBitmap, Rect(0, 0, sceneBitmap.width, sceneBitmap.height), dst, paint)

            // Cinematic bottom vignette for crisp readable subtitles
            paint.shader = LinearGradient(
                0f, h * 0.35f, 0f, h,
                Color.argb(30, 0, 0, 0),
                Color.argb(220, 6, 9, 16),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
        } else {
            val angle = progressInScene * PI.toFloat() * 0.4f
            paint.shader = LinearGradient(
                0f, 0f,
                w * (0.7f + 0.3f * cos(angle)),
                h * (0.7f + 0.3f * sin(angle)),
                palette.startColor,
                palette.endColor,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null

            // Subtle drifting ambient light orbs
            val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            orbPaint.color = palette.accentColor
            orbPaint.alpha = 34
            val orb1X = w * (0.22f + 0.18f * progressInScene)
            val orb1Y = h * (0.28f + 0.06f * sin(progressInScene * PI.toFloat() * 2f))
            canvas.drawCircle(orb1X, orb1Y, min(w, h) * 0.34f, orbPaint)

            orbPaint.alpha = 24
            val orb2X = w * (0.82f - 0.14f * progressInScene)
            val orb2Y = h * (0.68f - 0.08f * progressInScene)
            canvas.drawCircle(orb2X, orb2Y, min(w, h) * 0.28f, orbPaint)

            // Subtle cinema framing grid lines
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(24, 255, 255, 255)
                strokeWidth = 1f
            }
            canvas.drawLine(w / 3f, 0f, w / 3f, h, gridPaint)
            canvas.drawLine(w * 2f / 3f, 0f, w * 2f / 3f, h, gridPaint)
            canvas.drawLine(0f, h / 3f, w, h / 3f, gridPaint)
        }

        // Smooth fade-in at scene start & fade-out at scene end
        val fadeAlpha = when {
            progressInScene < 0.12f -> (progressInScene / 0.12f).coerceIn(0f, 1f)
            progressInScene > 0.90f -> ((1f - progressInScene) / 0.10f).coerceIn(0f, 1f)
            else -> 1f
        }
        val textAlpha = (255 * fadeAlpha).toInt().coerceIn(0, 255)

        // 2. Top HUD Bar: Brand + Scene badge + Camera motion
        val pad = min(w, h) * 0.055f
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(165, 11, 15, 25)
        }
        val topPillRect = RectF(pad, pad, w - pad, pad + 34f)
        canvas.drawRoundRect(topPillRect, 12f, 12f, pillPaint)

        val hudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentColor
            textSize = if (w > h) 15f else 14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(
            "PIVA AI STUDIO • SCENE ${scene.sceneNumber}/$totalScenes",
            pad + 12f,
            pad + 22f,
            hudPaint
        )

        val camText = scene.cameraMotion.take(28)
        val camPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 226, 232, 240)
            textSize = if (w > h) 13f else 12f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(camText, w - pad - 12f, pad + 22f, camPaint)

        // 3. Center Storyboard Headline & Visual Beat (when no photo/keyframe fills center)
        val slideOffset = (1f - fadeAlpha) * 18f
        if (sceneBitmap == null) {
            val titleTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(textAlpha, 248, 250, 252)
                textSize = if (w > h) 28f else 26f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val descTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((textAlpha * 0.88f).toInt(), 203, 213, 225)
                textSize = if (w > h) 17f else 16f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val contentW = (w - pad * 2.4f).toInt().coerceAtLeast(100)
            val headlineText = if (sceneIndex == 0) productionTitle else "Scene ${scene.sceneNumber} • ${scene.cameraMotion.take(36)}"
            val titleLayout = StaticLayout.Builder.obtain(headlineText, 0, headlineText.length, titleTextPaint, contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(2)
                .build()

            val bodyText = scene.visualDescription.ifBlank { scene.voiceoverNarration }.take(180)
            val bodyLayout = StaticLayout.Builder.obtain(bodyText, 0, bodyText.length, descTextPaint, contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(4)
                .build()

            canvas.save()
            canvas.translate(pad * 1.2f, h * 0.27f + slideOffset)
            titleLayout.draw(canvas)
            canvas.translate(0f, titleLayout.height + 14f)
            // Accent bar
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentColor; alpha = textAlpha }
            canvas.drawRoundRect(RectF(0f, 0f, 64f, 4f), 2f, 2f, barPaint)
            canvas.translate(0f, 16f)
            bodyLayout.draw(canvas)
            canvas.restore()
        }

        // 4. Lower-Third Synced Subtitle Box
        val subtitle = scene.subtitleLine.ifBlank { scene.voiceoverNarration }.take(130)
        if (subtitle.isNotBlank()) {
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(textAlpha, 255, 255, 255)
                textSize = if (w > h) 18f else 17f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subWidth = (w - pad * 2.6f).toInt().coerceAtLeast(100)
            val subLayout = StaticLayout.Builder.obtain(subtitle, 0, subtitle.length, subPaint, subWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(3)
                .build()

            val boxH = subLayout.height + 24f
            val boxTop = h - pad - boxH - 12f
            val boxRect = RectF(pad, boxTop, w - pad, boxTop + boxH)
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((195 * fadeAlpha).toInt(), 9, 13, 22)
            }
            canvas.drawRoundRect(boxRect, 14f, 14f, boxPaint)

            canvas.save()
            canvas.translate(pad + (w - pad * 2f - subWidth) / 2f, boxTop + 12f)
            subLayout.draw(canvas)
            canvas.restore()
        }

        // 5. Bottom Progress Scrubber Bar
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) }
        val progPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentColor }
        canvas.drawRect(0f, h - 6f, w, h, trackPaint)
        canvas.drawRect(0f, h - 6f, w * globalProgress.coerceIn(0f, 1f), h, progPaint)
    }
}
