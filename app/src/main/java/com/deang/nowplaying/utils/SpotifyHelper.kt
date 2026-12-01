package com.deang.nowplaying.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.kieronquinn.app.ambientmusicmod.model.recognition.Player

/**
 * Opens a recognised song directly in Spotify (using the exact Spotify deep-link when present
 * in the recognition result, or falling back to a Spotify search intent / web link).
 */
object SpotifyHelper {

    private const val SPOTIFY_PACKAGE = "com.spotify.music"

    fun openTrack(
        context: Context,
        trackName: String,
        artist: String,
        playerUrls: Array<String>? = null
    ) {
        val directSpotify = playerUrls?.firstOrNull { it.startsWith("android-app://$SPOTIFY_PACKAGE") }
        val intent = if (directSpotify != null) {
            Player.Spotify(directSpotify).getIntent()
        } else {
            val query = Uri.encode("$trackName $artist")
            Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:$query")).apply {
                `package` = SPOTIFY_PACKAGE
            }
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
            // Fallback to Spotify web URL if Spotify app is not installed
            val query = Uri.encode("$trackName $artist")
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://open.spotify.com/search/$query")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(webIntent)
            } catch (_: Throwable) {}
        }
    }
}
