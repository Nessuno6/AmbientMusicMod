package com.deang.nowplaying.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kieronquinn.app.ambientmusicmod.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Fetches and caches high-resolution song album artwork automatically with zero sign-in:
 * 1. Memory LruCache -> 2. Disk cache -> 3. Spotify oEmbed (if Spotify URL given) -> 4. iTunes Search API.
 */
object AlbumArtFetcher {

    private val memoryCache = LruCache<String, Bitmap>(160)
    private val failedKeys = java.util.Collections.synchronizedSet(HashSet<String>())

    private fun cacheKey(track: String, artist: String): String =
        "${track.trim().lowercase()}|${artist.trim().lowercase()}"

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun cacheFile(context: Context, key: String): File {
        val dir = File(context.cacheDir, "album_art").apply { if (!exists()) mkdirs() }
        return File(dir, "${sha256(key)}.jpg")
    }

    fun getCached(track: String, artist: String): Bitmap? =
        memoryCache.get(cacheKey(track, artist))

    fun roundCorners(source: Bitmap, cornerRadiusPx: Float, sizePx: Int = 160): Bitmap {
        val scaled = Bitmap.createScaledBitmap(source, sizePx, sizePx, true)
        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(0, 0, sizePx, sizePx)
        val rectF = RectF(rect)
        canvas.drawRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(scaled, rect, rect, paint)
        return output
    }

    suspend fun load(
        context: Context,
        track: String,
        artist: String,
        spotifyUrl: String? = null
    ): Bitmap? {
        if (track.isBlank()) return null
        val key = cacheKey(track, artist)
        memoryCache.get(key)?.let { return it }
        if (failedKeys.contains(key)) return null

        return withContext(Dispatchers.IO) {
            val file = cacheFile(context, key)
            if (file.exists() && file.length() > 0) {
                BitmapFactory.decodeFile(file.absolutePath)?.let { bmp ->
                    memoryCache.put(key, bmp)
                    return@withContext bmp
                }
            }

            val artUrl = fetchFromSpotifyOEmbed(spotifyUrl)
                ?: fetchFromItunes(track, artist)

            if (artUrl.isNullOrBlank()) {
                failedKeys.add(key)
                return@withContext null
            }

            val bmp = downloadBitmap(artUrl)
            if (bmp != null) {
                memoryCache.put(key, bmp)
                try {
                    FileOutputStream(file).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                } catch (_: Throwable) {}
            } else {
                failedKeys.add(key)
            }
            bmp
        }
    }

    private fun fetchFromSpotifyOEmbed(spotifyUrl: String?): String? {
        if (spotifyUrl.isNullOrBlank() || !spotifyUrl.contains("spotify.com")) return null
        return try {
            val encoded = Uri.encode(spotifyUrl)
            val json = httpGet("https://open.spotify.com/oembed?url=$encoded") ?: return null
            JSONObject(json).optString("thumbnail_url").takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun fetchFromItunes(track: String, artist: String): String? {
        return try {
            val term = Uri.encode("$track $artist".trim())
            val json = httpGet("https://itunes.apple.com/search?term=$term&entity=song&limit=1")
                ?: return null
            val results = JSONObject(json).optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            val rawUrl = results.getJSONObject(0).optString("artworkUrl100")
            if (rawUrl.isBlank()) null else rawUrl.replace("100x100bb", "300x300bb")
        } catch (_: Throwable) {
            null
        }
    }

    private fun httpGet(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.setRequestProperty("User-Agent", "NowPlaying-OneUI/2.5")
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadBitmap(urlStr: String): Bitmap? {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.connectTimeout = 6000
            conn.readTimeout = 6000
            conn.setRequestProperty("User-Agent", "NowPlaying-OneUI/2.5")
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } catch (_: Throwable) {
            null
        } finally {
            conn.disconnect()
        }
    }
}

@Composable
fun AlbumArtThumbnail(
    track: String,
    artist: String,
    fallbackColor: Color,
    size: Dp = 44.dp,
    spotifyUrl: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(track, artist) {
        mutableStateOf(AlbumArtFetcher.getCached(track, artist))
    }

    LaunchedEffect(track, artist, spotifyUrl) {
        if (bitmap == null && track.isNotBlank()) {
            bitmap = AlbumArtFetcher.load(context, track, artist, spotifyUrl)
        }
    }

    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded.asImageBitmap(),
            contentDescription = "$track album artwork",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .background(fallbackColor.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(R.drawable.oui_ic_audio_media_note_solid),
                contentDescription = null,
                tint = fallbackColor,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}
