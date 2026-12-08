package com.example.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object LayerImageCodec {
    private val bitmapCache = LruCache<String, Bitmap>(24)
    private val composeBitmapCache = LruCache<String, ImageBitmap>(24)

    fun encodeUriToBase64(context: Context, uri: Uri): String? {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val maxDim = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            val sampleSize = (maxDim / 220).coerceAtLeast(1)

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return null

            val targetMax = 210f
            val scale = (targetMax / max(decoded.width, decoded.height).toFloat()).coerceAtMost(1f)
            val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = if (targetW != decoded.width || targetH != decoded.height) {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val hasAlpha = scaled.hasAlpha()
            val out = ByteArrayOutputStream()
            if (hasAlpha) {
                scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
                if (out.size() > 34_000) {
                    out.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
                }
            } else {
                scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }
            val compressed = out.toByteArray()
            val encoded = Base64.encodeToString(compressed, Base64.NO_WRAP)
            if (encoded.length > 47_500) {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, 58, out)
                val fallbackEncoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (fallbackEncoded.length > 47_500) return null
                return fallbackEncoded
            }
            bitmapCache.put(encoded.take(64) + encoded.length, scaled)
            encoded
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        val cacheKey = base64.take(64) + base64.length
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
                bitmapCache.put(cacheKey, bmp)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun decodeImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        val cacheKey = base64.take(64) + base64.length
        composeBitmapCache.get(cacheKey)?.let { return it }
        val bmp = decodeBitmap(base64) ?: return null
        return bmp.asImageBitmap().also { img ->
            composeBitmapCache.put(cacheKey, img)
        }
    }
}
