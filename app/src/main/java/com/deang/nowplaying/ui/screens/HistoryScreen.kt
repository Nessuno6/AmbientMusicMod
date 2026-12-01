package com.deang.nowplaying.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import com.deang.nowplaying.ui.oneui.OneUi
import com.deang.nowplaying.ui.oneui.OneUiAction
import com.deang.nowplaying.ui.oneui.OneUiCardGroup
import com.deang.nowplaying.ui.oneui.OneUiChip
import com.deang.nowplaying.ui.oneui.OneUiHeroScaffold
import com.deang.nowplaying.ui.oneui.OneUiListRow
import com.deang.nowplaying.ui.oneui.OneUiSectionLabel
import com.deang.nowplaying.ui.oneui.OneUiShapes
import com.deang.nowplaying.ui.oneui.RecoilKind
import com.deang.nowplaying.ui.oneui.oneUiGlass
import com.deang.nowplaying.ui.oneui.recoilClickable
import com.deang.nowplaying.utils.AlbumArtThumbnail
import com.kieronquinn.app.ambientmusicmod.R
import com.kieronquinn.app.pixelambientmusic.model.RecognitionSource
import dev.chrisbanes.haze.HazeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    songs: List<HistorySong>,
    hazeState: HazeState,
    bottomBar: (@Composable (Modifier) -> Unit)?,
    onOpenSettings: () -> Unit
) {
    val c = OneUi.colors
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var filterIndex by rememberSaveable { mutableStateOf(0) } // 0=All, 1=Offline, 2=On Demand
    var selectedSong by remember { mutableStateOf<HistorySong?>(null) }

    val filtered = remember(songs, query, filterIndex) {
        songs.filter { song ->
            val matchesSource = when (filterIndex) {
                1 -> song.source == RecognitionSource.NNFP
                2 -> song.source == RecognitionSource.ON_DEMAND
                else -> true
            }
            val matchesQuery = query.isBlank() ||
                song.title.contains(query, ignoreCase = true) ||
                song.artist.contains(query, ignoreCase = true)
            matchesSource && matchesQuery
        }
    }

    OneUiHeroScaffold(
        title = "History",
        subtitle = if (songs.isEmpty()) "No songs yet" else "${songs.size} songs recognised",
        actions = listOf(
            OneUiAction(
                icon = painterResource(R.drawable.oui_tw_ic_ab_setting_mtrl),
                label = "Settings",
                onClick = onOpenSettings
            )
        ),
        upIcon = painterResource(R.drawable.oui_fallback_expand_less),
        hazeState = hazeState,
        bottomBar = bottomBar
    ) {
        // Inline One UI search pill & filter chips
        item(key = "history-controls") {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .oneUiGlass(hazeState, CircleShape)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painterResource(R.drawable.oui_fallback_search),
                        contentDescription = "Search",
                        tint = c.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(10.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                "Search songs or artists",
                                style = OneUi.type.body,
                                color = c.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = OneUi.type.body.copy(color = c.onSurface),
                            cursorBrush = SolidColor(c.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            Modifier
                                .size(32.dp)
                                .recoilClickable(RecoilKind.Button, CircleShape) { query = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painterResource(R.drawable.oui_fallback_close),
                                contentDescription = "Clear",
                                tint = c.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OneUiChip("All", selected = filterIndex == 0) { filterIndex = 0 }
                    OneUiChip("Offline", selected = filterIndex == 1) { filterIndex = 1 }
                    OneUiChip("On Demand", selected = filterIndex == 2) { filterIndex = 2 }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        if (filtered.isEmpty()) {
            item(key = "history-empty") {
                OneUiCardGroup {
                    Column(
                        Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            painterResource(R.drawable.oui_ic_audio_media_note_solid),
                            contentDescription = null,
                            tint = c.onSurfaceTertiary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (query.isNotBlank()) "No matching songs" else "No songs recognised yet",
                            style = OneUi.type.listPrimary,
                            color = c.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Play music nearby and Now Playing will log tracks automatically.",
                            style = OneUi.type.listSecondary,
                            color = c.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item(key = "history-list-header") {
                OneUiSectionLabel("Recognised tracks")
                OneUiCardGroup {
                    filtered.forEachIndexed { index, song ->
                        val rel = DateUtils.getRelativeTimeSpanString(song.timestamp).toString()
                        val tag = if (song.source == RecognitionSource.ON_DEMAND) "On Demand" else "Offline"
                        val accentColor = if (song.source == RecognitionSource.ON_DEMAND) c.warning else c.accent
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .recoilClickable(RecoilKind.List, OneUiShapes.Card) { selectedSong = song }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AlbumArtThumbnail(
                                    track = song.title,
                                    artist = song.artist,
                                    fallbackColor = accentColor,
                                    size = 44.dp
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = OneUi.type.listPrimary,
                                        color = c.onSurface,
                                        maxLines = 1
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${song.artist} • $rel • $tag",
                                        style = OneUi.type.listSecondary,
                                        color = c.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (index < filtered.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                                    thickness = 0.75.dp,
                                    color = c.divider
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedSong?.let { song ->
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { selectedSong = null },
            sheetState = sheetState,
            shape = OneUiShapes.Panel,
            containerColor = c.surface,
            tonalElevation = 0.dp
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AlbumArtThumbnail(
                        track = song.title,
                        artist = song.artist,
                        fallbackColor = c.accent,
                        size = 52.dp
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(song.title, style = OneUi.type.sectionHeader, color = c.onSurface)
                        Spacer(Modifier.height(2.dp))
                        Text(song.artist, style = OneUi.type.body, color = c.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(16.dp))
                OneUiCardGroup(Modifier.background(c.background, OneUiShapes.Card)) {
                    val searchQuery = Uri.encode("${song.title} ${song.artist}")
                    OneUiListRow(
                        title = "Open in Spotify",
                        leadingIcon = painterResource(R.drawable.oui_list_ic_av_music_studio_5),
                        onClick = {
                            openUrl(context, "https://open.spotify.com/search/$searchQuery")
                            selectedSong = null
                        }
                    )
                    OneUiListRow(
                        title = "Open in YouTube Music",
                        leadingIcon = painterResource(R.drawable.oui_ic_audio_media_note_solid),
                        onClick = {
                            openUrl(context, "https://music.youtube.com/search?q=$searchQuery")
                            selectedSong = null
                        }
                    )
                    OneUiListRow(
                        title = "Open in YouTube",
                        leadingIcon = painterResource(R.drawable.oui_ic_notifications_sound),
                        showDivider = false,
                        onClick = {
                            openUrl(context, "https://www.youtube.com/results?search_query=$searchQuery")
                            selectedSong = null
                        }
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Throwable) {}
}
