package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.decode.DecodeResult
import coil.decode.Decoder
import coil.disk.DiskCache
import coil.fetch.SourceResult
import coil.memory.MemoryCache
import coil.request.Options
import coil.size.Dimension
import coil.size.Scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Installs a safe, high-compatibility Coil ImageLoader that:
 * 1. Uses real mobile Chrome headers for external CDNs (Unsplash, Pexels, Canva, Bing, YouTube,
 *    Facebook, Pixabay, Flickr, Reddit, News outlets) and Wikimedia-compliant UA for Wikipedia/Wikimedia,
 *    requesting WebP/JPEG/PNG instead of AVIF so remote CDNs never return 403 or undecodable payloads.
 * 2. Decodes PNG/JPEG/GIF/WebP/BMP/ICO via sized ByteArrays and AVIF/HEIF (on API 28+) via sized
 *    in-memory ByteBuffer `ImageDecoder.createSource`, eliminating Android's `HeifDecoderImpl: getSize`
 *    stream errors while ensuring every real web image renders crisply.
 */
object PivaSafeImageLoader {

    private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024 // 8 MB safety cap

    internal const val BROWSER_IMAGE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    internal const val WIKIMEDIA_IMAGE_UA =
        "PivaSearch/3.0 (https://en.wikipedia.org; Android 14; Open-Source Search)"

    // Explicitly prefer WebP/JPEG/PNG/GIF so CDNs like Unsplash/Pexels/Canva/Cloudflare serve universal raster formats
    internal const val IMAGE_ACCEPT_HEADER =
        "image/webp,image/jpeg,image/png,image/gif,image/apng,*/*;q=0.8"

    private val HTTPS_UPGRADE_HOSTS = listOf(
        "unsplash.com", "pexels.com", "pixabay.com", "canva.com", "ytimg.com",
        "mm.bing.net", "wikimedia.org", "wikipedia.org", "fbcdn.net", "cdninstagram.com",
        "staticflickr.com", "archive.org", "nasa.gov", "redd.it", "redditmedia.com",
        "dailymotion.com", "dmcdn.net", "vimeocdn.com", "pinimg.com", "freepik.com"
    )

    fun create(context: Context): ImageLoader {
        val appContext = context.applicationContext
        val imageOkHttpBuilder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val original = chain.request()
                val host = original.url.host.lowercase(Locale.US)
                val ua = if (host.contains("wikimedia.org") || host.contains("wikipedia.org")) {
                    WIKIMEDIA_IMAGE_UA
                } else {
                    BROWSER_IMAGE_UA
                }
                val builder = original.newBuilder()
                    .header("User-Agent", ua)
                    .header("Accept", IMAGE_ACCEPT_HEADER)
                    .header("Accept-Language", "en-US,en;q=0.9")
                chain.proceed(builder.build())
            }
        val imageOkHttp = com.example.data.PivaCdnAndCrashShieldEngine
            .applyCdnAndResilience(imageOkHttpBuilder, enableDiskCache = false)
            .build()

        return ImageLoader.Builder(appContext)
            .okHttpClient(imageOkHttp)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.05)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(appContext.cacheDir, "piva_image_cache"))
                    .maxSizeBytes(24L * 1024L * 1024L)
                    .build()
            }
            .components {
                add(SafeByteArrayBitmapDecoder.Factory())
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }

    fun clearMemoryCache(context: Context?) {
        val appCtx = context?.applicationContext ?: return
        runCatching {
            Coil.imageLoader(appCtx).memoryCache?.clear()
        }
    }

    /**
     * Normalizes remote image URLs so HTML entities, protocol-relative URLs, Unsplash AVIF auto-format,
     * and cleartext URLs on HTTPS CDNs never fail to load.
     */
    fun normalizeImageUrl(rawUrl: String?): String? {
        val raw = rawUrl?.trim().orEmpty()
        if (raw.isBlank() || raw.startsWith("data:", ignoreCase = true)) return null
        var cleaned = raw
            .replace("&amp;", "&")
            .replace("\\u0026", "&")
            .replace("\\u003d", "=")
            .replace("\\/", "/")
            .trim()
        if (cleaned.startsWith("//")) {
            cleaned = "https:$cleaned"
        }
        if (cleaned.startsWith("http://", ignoreCase = true)) {
            val lower = cleaned.lowercase(Locale.US)
            if (HTTPS_UPGRADE_HOSTS.any { lower.contains(it) }) {
                cleaned = "https://" + cleaned.removePrefix("http://").removePrefix("HTTP://")
            }
        }
        if (!cleaned.startsWith("https://", ignoreCase = true) &&
            !cleaned.startsWith("http://", ignoreCase = true)
        ) {
            return null
        }
        // Guarantee Unsplash serves fast universal JPEG instead of AVIF
        if (cleaned.contains("images.unsplash.com/", ignoreCase = true)) {
            cleaned = cleaned.replace("auto=format", "fm=jpg", ignoreCase = true)
            if (!cleaned.contains("fm=", ignoreCase = true)) {
                cleaned += if (cleaned.contains("?")) "&fm=jpg" else "?fm=jpg&w=800&q=80"
            }
        }
        return cleaned
    }

    /**
     * Builds a deduplicated, prioritized list of fallback URLs for an image or video thumbnail.
     */
    fun buildCandidateUrls(primaryUrl: String?, fallbackUrl: String? = null): List<String> {
        val out = LinkedHashSet<String>()
        normalizeImageUrl(primaryUrl)?.let { out.add(it) }
        normalizeImageUrl(fallbackUrl)?.let { out.add(it) }
        // Add YouTube alternate thumbnail resolutions automatically if a YouTube thumbnail is supplied
        val snapshot = out.toList()
        for (u in snapshot) {
            val ytMatch = Regex("""i\.ytimg\.com/vi/([A-Za-z0-9_-]{11})/""", RegexOption.IGNORE_CASE).find(u)
            if (ytMatch != null) {
                val vidId = ytMatch.groupValues[1]
                out.add("https://i.ytimg.com/vi/$vidId/hqdefault.jpg")
                out.add("https://i.ytimg.com/vi/$vidId/mqdefault.jpg")
            }
        }
        // Final resilient WebP CDN mirror fallback if origin rejects hotlinking or times out
        snapshot.firstOrNull()?.let { primary ->
            com.example.data.PivaCdnAndCrashShieldEngine.buildCdnImageMirrorUrl(primary)?.let { out.add(it) }
        }
        return out.toList()
    }

    internal enum class RasterFormat {
        PNG, JPEG, GIF, WEBP, BMP, ICO, AVIF_OR_HEIF, UNSUPPORTED
    }

    internal fun sniffRasterFormat(bytes: ByteArray): RasterFormat {
        if (bytes.size < 12) return RasterFormat.UNSUPPORTED
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF

        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47 &&
            (bytes[4].toInt() and 0xFF) == 0x0D &&
            (bytes[5].toInt() and 0xFF) == 0x0A &&
            (bytes[6].toInt() and 0xFF) == 0x1A &&
            (bytes[7].toInt() and 0xFF) == 0x0A
        ) {
            return RasterFormat.PNG
        }
        // JPEG: FF D8 FF
        if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) {
            return RasterFormat.JPEG
        }
        // GIF: "GIF8"
        if (b0 == 0x47 && b1 == 0x49 && b2 == 0x46 && b3 == 0x38) {
            return RasterFormat.GIF
        }
        // WebP: "RIFF" .... "WEBP"
        if (b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46 &&
            (bytes[8].toInt() and 0xFF) == 0x57 &&
            (bytes[9].toInt() and 0xFF) == 0x45 &&
            (bytes[10].toInt() and 0xFF) == 0x42 &&
            (bytes[11].toInt() and 0xFF) == 0x50
        ) {
            return RasterFormat.WEBP
        }
        // BMP: "BM"
        if (b0 == 0x42 && b1 == 0x4D) {
            return RasterFormat.BMP
        }
        // ICO: 00 00 01 00
        if (b0 == 0x00 && b1 == 0x00 && b2 == 0x01 && b3 == 0x00) {
            return RasterFormat.ICO
        }
        // ISO-BMFF Web AVIF: bytes 4..7 == "ftyp" and brand is avif/avis (keep HEIC/HEIF rejected to avoid HeifDecoderImpl)
        if ((bytes[4].toInt() and 0xFF) == 0x66 &&
            (bytes[5].toInt() and 0xFF) == 0x74 &&
            (bytes[6].toInt() and 0xFF) == 0x79 &&
            (bytes[7].toInt() and 0xFF) == 0x70
        ) {
            val brand = String(bytes, 8, 4, Charsets.US_ASCII).lowercase(Locale.US)
            if (brand == "avif" || brand == "avis") {
                return RasterFormat.AVIF_OR_HEIF
            }
        }
        return RasterFormat.UNSUPPORTED
    }

    /**
     * Extracts the largest PNG frame embedded inside a standard `.ico` container (if present).
     */
    internal fun extractEmbeddedPngFromIco(icoBytes: ByteArray): ByteArray? {
        if (icoBytes.size < 22) return null
        val count = ((icoBytes[4].toInt() and 0xFF) or ((icoBytes[5].toInt() and 0xFF) shl 8))
            .coerceIn(0, 64)
        var bestFrame: ByteArray? = null
        var bestSize = 0
        for (i in 0 until count) {
            val entryOffset = 6 + i * 16
            if (entryOffset + 16 > icoBytes.size) break
            val dataSize = readInt32Le(icoBytes, entryOffset + 8)
            val dataOffset = readInt32Le(icoBytes, entryOffset + 12)
            if (dataSize <= 12 || dataOffset < 0 || dataOffset + dataSize > icoBytes.size) continue
            if (isPngHeaderAt(icoBytes, dataOffset) && dataSize > bestSize) {
                bestSize = dataSize
                bestFrame = icoBytes.copyOfRange(dataOffset, dataOffset + dataSize)
            }
        }
        return bestFrame
    }

    private fun readInt32Le(buf: ByteArray, offset: Int): Int {
        return (buf[offset].toInt() and 0xFF) or
            ((buf[offset + 1].toInt() and 0xFF) shl 8) or
            ((buf[offset + 2].toInt() and 0xFF) shl 16) or
            ((buf[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun isPngHeaderAt(buf: ByteArray, offset: Int): Boolean {
        if (offset + 8 > buf.size) return false
        return (buf[offset].toInt() and 0xFF) == 0x89 &&
            (buf[offset + 1].toInt() and 0xFF) == 0x50 &&
            (buf[offset + 2].toInt() and 0xFF) == 0x4E &&
            (buf[offset + 3].toInt() and 0xFF) == 0x47
    }

    internal class SafeByteArrayBitmapDecoder(
        private val source: SourceResult,
        private val options: Options
    ) : Decoder {

        override suspend fun decode(): DecodeResult = withContext(Dispatchers.IO) {
            val rawBytes = source.source.use { imageSource ->
                val buffered = imageSource.source()
                buffered.request(MAX_IMAGE_BYTES.toLong() + 1L)
                if (buffered.buffer.size > MAX_IMAGE_BYTES.toLong()) {
                    throw IOException("Image exceeds safe memory decode cap ($MAX_IMAGE_BYTES bytes)")
                }
                buffered.readByteArray()
            }

            val format = sniffRasterFormat(rawBytes)

            // Decode AVIF/HEIF safely from a sized in-memory ByteBuffer on API 28+ (never a raw stream)
            if (format == RasterFormat.AVIF_OR_HEIF) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val imgSource = ImageDecoder.createSource(ByteBuffer.wrap(rawBytes))
                    val targetW = (options.size.width as? Dimension.Pixels)?.px ?: 1024
                    val targetH = (options.size.height as? Dimension.Pixels)?.px ?: 1024
                    val bitmap = ImageDecoder.decodeBitmap(imgSource) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val srcW = info.size.width.coerceAtLeast(1)
                        val srcH = info.size.height.coerceAtLeast(1)
                        val sample = computeInSampleSize(srcW, srcH, targetW, targetH, options.scale)
                        if (sample > 1) {
                            decoder.setTargetSampleSize(sample)
                        }
                    }
                    return@withContext DecodeResult(
                        drawable = BitmapDrawable(options.context.resources, bitmap),
                        isSampled = false
                    )
                } else {
                    throw IOException("AVIF/HEIF not supported below Android 9")
                }
            }

            val decodableBytes = when (format) {
                RasterFormat.PNG,
                RasterFormat.JPEG,
                RasterFormat.GIF,
                RasterFormat.WEBP,
                RasterFormat.BMP -> rawBytes
                RasterFormat.ICO -> extractEmbeddedPngFromIco(rawBytes)
                    ?: throw IOException("ICO container without embedded PNG frame")
                RasterFormat.AVIF_OR_HEIF,
                RasterFormat.UNSUPPORTED ->
                    throw IOException("Skipped unsupported/non-raster image payload (${rawBytes.size} bytes)")
            }

            // Pass 1: Measure dimensions from sized ByteArray (never invokes non-seekable InputStream)
            val boundsOpts = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(decodableBytes, 0, decodableBytes.size, boundsOpts)
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) {
                throw IOException("Invalid image dimensions ($srcW x $srcH)")
            }

            val targetW = (options.size.width as? Dimension.Pixels)?.px ?: srcW
            val targetH = (options.size.height as? Dimension.Pixels)?.px ?: srcH
            val sampleSize = computeInSampleSize(srcW, srcH, targetW, targetH, options.scale)

            // Pass 2: Decode downsampled bitmap from ByteArray
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = if (options.config == Bitmap.Config.RGB_565 && format == RasterFormat.JPEG) {
                    Bitmap.Config.RGB_565
                } else {
                    Bitmap.Config.ARGB_8888
                }
            }
            val bitmap = BitmapFactory.decodeByteArray(decodableBytes, 0, decodableBytes.size, decodeOpts)
                ?: throw IOException("BitmapFactory failed to decode validated ${format.name} payload")

            DecodeResult(
                drawable = BitmapDrawable(options.context.resources, bitmap),
                isSampled = sampleSize > 1
            )
        }

        private fun computeInSampleSize(
            srcW: Int,
            srcH: Int,
            reqW: Int,
            reqH: Int,
            scale: Scale
        ): Int {
            if (reqW <= 0 || reqH <= 0) return 1
            var sample = 1
            if (srcW > reqW || srcH > reqH) {
                val halfW = srcW / 2
                val halfH = srcH / 2
                while (true) {
                    val fitsW = (halfW / sample) >= reqW
                    val fitsH = (halfH / sample) >= reqH
                    val shouldContinue = when (scale) {
                        Scale.FILL -> fitsW && fitsH
                        Scale.FIT -> fitsW || fitsH
                    }
                    if (!shouldContinue) break
                    sample *= 2
                }
            }
            return sample.coerceAtLeast(1)
        }

        class Factory : Decoder.Factory {
            override fun create(
                result: SourceResult,
                options: Options,
                imageLoader: ImageLoader
            ): Decoder = SafeByteArrayBitmapDecoder(result, options)
        }
    }
}

/**
 * Resilient remote image composable that automatically normalizes URLs and falls back across
 * thumbnail -> full-size -> alternate CDN URLs whenever a remote host rejects hotlinking or times out.
 */
@Composable
fun PivaResilientImage(
    primaryUrl: String?,
    fallbackUrl: String? = null,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderDomain: String = "",
    showPlaceholder: Boolean = true
) {
    val context = LocalContext.current
    val candidates = remember(primaryUrl, fallbackUrl) {
        PivaSafeImageLoader.buildCandidateUrls(primaryUrl, fallbackUrl)
    }
    var candidateIdx by remember(primaryUrl, fallbackUrl) { mutableIntStateOf(0) }
    var isLoaded by remember(primaryUrl, fallbackUrl) { mutableStateOf(false) }
    val activeUrl = candidates.getOrNull(candidateIdx)

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (showPlaceholder && !isLoaded) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    modifier = Modifier.size(24.dp)
                )
                if (placeholderDomain.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = placeholderDomain,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (!activeUrl.isNullOrBlank()) {
            AsyncImage(
                model = buildZeroTraceImageRequest(context, activeUrl),
                contentDescription = contentDescription,
                contentScale = contentScale,
                onState = { state ->
                    when (state) {
                        is AsyncImagePainter.State.Success -> {
                            isLoaded = true
                        }
                        is AsyncImagePainter.State.Error -> {
                            isLoaded = false
                            if (candidateIdx + 1 < candidates.size) {
                                candidateIdx += 1
                            }
                        }
                        else -> Unit
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
