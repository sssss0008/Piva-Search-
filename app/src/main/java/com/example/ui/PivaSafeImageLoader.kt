package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import coil.Coil
import coil.ImageLoader
import coil.decode.DecodeResult
import coil.decode.Decoder
import coil.fetch.SourceResult
import coil.memory.MemoryCache
import coil.request.Options
import coil.size.Dimension
import coil.size.Scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Installs a safe, memory-buffered Coil ImageLoader that eliminates Android's native
 * `E/HeifDecoderImpl: getSize: not supported!` error caused by Coil's default
 * `BitmapFactory.decodeStream` passing non-seekable OkHttp streams into Skia's codec prober.
 *
 * By reading bounded bytes into memory, verifying raster magic headers (PNG/JPEG/GIF/WebP/BMP/ICO-PNG)
 * before decoding, and decoding via `BitmapFactory.decodeByteArray` (backed by a sized SkMemoryStream),
 * unknown/HTML/SVG/HEIF responses never trigger `HeifDecoderImpl` stream errors.
 */
object PivaSafeImageLoader {

    private const val MAX_IMAGE_BYTES = 6 * 1024 * 1024 // 6 MB safety cap

    fun create(context: Context): ImageLoader {
        val appContext = context.applicationContext
        return ImageLoader.Builder(appContext)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.15)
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

    internal enum class RasterFormat {
        PNG, JPEG, GIF, WEBP, BMP, ICO, UNSUPPORTED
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
        return RasterFormat.UNSUPPORTED
    }

    /**
     * Extracts the largest PNG frame embedded inside a standard `.ico` container (if present).
     * Modern favicons embedded in ICO files use raw PNG payloads which decode cleanly with zero native errors.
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
            val decodableBytes = when (format) {
                RasterFormat.PNG,
                RasterFormat.JPEG,
                RasterFormat.GIF,
                RasterFormat.WEBP,
                RasterFormat.BMP -> rawBytes
                RasterFormat.ICO -> extractEmbeddedPngFromIco(rawBytes)
                    ?: throw IOException("ICO container without embedded PNG frame")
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
