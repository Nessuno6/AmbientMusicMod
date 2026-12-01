package com.deang.nowplaying.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deang.nowplaying.ui.oneui.OneUi
import com.deang.nowplaying.ui.oneui.OneUiAction
import com.deang.nowplaying.ui.oneui.OneUiCardGroup
import com.deang.nowplaying.ui.oneui.OneUiChip
import com.deang.nowplaying.ui.oneui.OneUiDimens
import com.deang.nowplaying.ui.oneui.OneUiHeroScaffold
import com.deang.nowplaying.ui.oneui.OneUiListRow
import com.deang.nowplaying.ui.oneui.OneUiSectionLabel
import com.deang.nowplaying.ui.oneui.OneUiShapes
import com.deang.nowplaying.ui.oneui.RecoilKind
import com.deang.nowplaying.ui.oneui.oneUiGlass
import com.deang.nowplaying.ui.oneui.recoilClickable
import com.deang.nowplaying.utils.SpotifyHelper
import com.kieronquinn.app.ambientmusicmod.R
import com.kieronquinn.app.ambientmusicmod.model.database.ShardTrackCacheDatabase
import com.kieronquinn.app.ambientmusicmod.model.shards.ShardTrack
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository
import com.kieronquinn.app.ambientmusicmod.repositories.ShardsRepository.ShardCountry
import com.kieronquinn.app.ambientmusicmod.repositories.ShardsRepository.ShardCountry.Companion.CORE_SHARED_FILENAME
import com.kieronquinn.app.ambientmusicmod.utils.extensions.isArmv7
import com.kieronquinn.app.ambientmusicmod.utils.extensions.map
import com.kieronquinn.app.ambientmusicmod.utils.extensions.safeQuery
import com.kieronquinn.app.ambientmusicmod.utils.extensions.toStringArray
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.text.NumberFormat
import java.util.Locale

private const val LEVELDB_AUTHORITY = "com.google.android.as.pam.ambientmusic.leveldbprovider"
private const val TYPE_LINEAR_NORMAL = "linear.db"
private const val TYPE_LINEAR_V3 = "linear_v3.db"

private data class DownloadedDatabaseInfo(
    val id: String,
    val displayName: String,
    val rawName: String,
    val trackCount: Int,
    val isCustom: Boolean
)

private sealed class DatabaseLoadState {
    data class Loading(val status: String) : DatabaseLoadState()
    data class Loaded(
        val tracks: List<ShardTrack>,
        val databases: List<DownloadedDatabaseInfo>
    ) : DatabaseLoadState()
    data class Error(val message: String) : DatabaseLoadState()
}

private fun formatCount(n: Int): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(n)

private fun resolveDatabaseLabel(context: Context, dbKey: String?, isLinear: Boolean): String {
    if (isLinear) return "Custom (Personalised)"
    if (dbKey.isNullOrBlank() || dbKey == CORE_SHARED_FILENAME) return "Core (Global)"
    val normalized = dbKey
        .removePrefix("matcher_")
        .removeSuffix(".leveldb")
        .lowercase(Locale.US)
    val match = ShardCountry.values().firstOrNull { country ->
        country.codes().any { it.equals(normalized, ignoreCase = true) }
    }
    if (match != null) return context.getString(match.countryName)
    return normalized.uppercase(Locale.getDefault())
}

private fun normalizeDatabaseId(track: ShardTrack): String {
    if (track.isLinear) return "__custom__"
    return track.database?.takeIf { it.isNotBlank() } ?: CORE_SHARED_FILENAME
}

private fun queryRemoteHash(context: Context): Int? {
    val uri = Uri.Builder()
        .scheme("content")
        .authority(LEVELDB_AUTHORITY)
        .path("hash")
        .build()
    val cursor = context.contentResolver.safeQuery(uri, null, null, null, null) ?: return null
    return cursor.use { c ->
        c.map { it.getInt(0) }.firstOrNull()
    }
}

private fun queryShardNames(context: Context): List<String> {
    val uri = Uri.Builder()
        .scheme("content")
        .authority(LEVELDB_AUTHORITY)
        .path("list")
        .build()
    val cursor = context.contentResolver.safeQuery(uri, null, null, null, null) ?: return emptyList()
    return cursor.use { c ->
        c.map { it.getString(0) }
    }
}

private fun queryTracksForUri(context: Context, uri: Uri, isLinear: Boolean): List<ShardTrack> {
    val cursor = context.contentResolver.safeQuery(uri, null, null, null, null) ?: return emptyList()
    return cursor.use { c ->
        val colDbId = c.getColumnIndex("db_id")
        val colId = c.getColumnIndex("id")
        val colTrackName = c.getColumnIndex("track_name")
        val colArtist = c.getColumnIndex("artist")
        val colGoogleId = c.getColumnIndex("google_id")
        val colPlayers = c.getColumnIndex("players")
        val colAlbum = c.getColumnIndex("album")
        val colYear = c.getColumnIndex("year")
        val colDatabase = c.getColumnIndex("database")
        c.map { row ->
            val playersJson = if (colPlayers >= 0) row.getString(colPlayers) else "[]"
            val players = try {
                JSONArray(playersJson).toStringArray()
            } catch (_: Throwable) {
                emptyArray()
            }
            ShardTrack(
                dbId = if (colDbId >= 0) row.getString(colDbId) ?: "" else "",
                id = if (colId >= 0) row.getString(colId) ?: "" else "",
                trackName = if (colTrackName >= 0) row.getString(colTrackName) ?: "" else "",
                artist = if (colArtist >= 0) row.getString(colArtist) ?: "" else "",
                googleId = if (colGoogleId >= 0) row.getString(colGoogleId) ?: "" else "",
                playerUrls = players,
                album = if (colAlbum >= 0) row.getString(colAlbum) else null,
                year = if (colYear >= 0) row.getInt(colYear).takeIf { it > 0 } else null,
                isLinear = isLinear,
                database = if (colDatabase >= 0) row.getString(colDatabase) else null
            )
        }
    }
}

private suspend fun loadAllDownloadedDatabases(
    context: Context,
    settingsRepository: SettingsRepository,
    forceRefresh: Boolean,
    onProgress: (String) -> Unit
): DatabaseLoadState = withContext(Dispatchers.IO) {
    try {
        val cacheDb = ShardTrackCacheDatabase.getDatabase(context)
        val dao = cacheDb.shardTrackDao()
        val remoteHash = queryRemoteHash(context)
        val localHash = settingsRepository.shardsCacheHash.get()
            .takeIf { it.isNotBlank() }?.toIntOrNull()

        val shardTracks: List<ShardTrack> = if (
            !forceRefresh &&
            remoteHash != null &&
            localHash == remoteHash &&
            ShardTrackCacheDatabase.exists(context)
        ) {
            onProgress("Loading cached offline catalog…")
            dao.getAll()
        } else {
            onProgress("Listing downloaded databases…")
            val shards = queryShardNames(context)
            if (shards.isEmpty()) {
                emptyList()
            } else {
                val all = ArrayList<ShardTrack>(shards.size * 15000)
                shards.forEachIndexed { idx, name ->
                    val label = resolveDatabaseLabel(context, name, false)
                    onProgress("Reading $label (${idx + 1}/${shards.size})…")
                    val uri = Uri.Builder()
                        .scheme("content")
                        .authority(LEVELDB_AUTHORITY)
                        .path("get")
                        .appendPath(name)
                        .build()
                    all.addAll(queryTracksForUri(context, uri, false))
                }
                if (remoteHash != null && all.isNotEmpty()) {
                    onProgress("Caching ${formatCount(all.size)} tracks…")
                    dao.clear()
                    dao.insert(all)
                    settingsRepository.shardsCacheHash.set(remoteHash.toString())
                }
                all
            }
        }

        onProgress("Reading custom tracks…")
        val linearName = if (isArmv7) TYPE_LINEAR_NORMAL else TYPE_LINEAR_V3
        val linearUri = Uri.Builder()
            .scheme("content")
            .authority(LEVELDB_AUTHORITY)
            .path("linear")
            .appendPath(linearName)
            .build()
        val linearTracks = queryTracksForUri(context, linearUri, true)

        val combined = (shardTracks + linearTracks)
            .filter { it.trackName.isNotBlank() }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.trackName })

        val countsByDb = combined.groupingBy { normalizeDatabaseId(it) }.eachCount()
        val dbInfos = countsByDb.entries
            .map { (id, count) ->
                val isCustom = id == "__custom__"
                DownloadedDatabaseInfo(
                    id = id,
                    displayName = resolveDatabaseLabel(context, if (isCustom) null else id, isCustom),
                    rawName = if (isCustom) linearName else id,
                    trackCount = count,
                    isCustom = isCustom
                )
            }
            .sortedWith(
                compareByDescending<DownloadedDatabaseInfo> { it.id == CORE_SHARED_FILENAME }
                    .thenBy { it.isCustom }
                    .thenByDescending { it.trackCount }
            )

        DatabaseLoadState.Loaded(tracks = combined, databases = dbInfos)
    } catch (t: Throwable) {
        DatabaseLoadState.Error(t.message ?: "Unable to read offline databases")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatabaseBrowserScreen(
    settingsRepository: SettingsRepository,
    hazeState: HazeState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val c = OneUi.colors
    val context = LocalContext.current

    var loadState by remember { mutableStateOf<DatabaseLoadState>(DatabaseLoadState.Loading("Querying databases…")) }
    var refreshNonce by remember { mutableStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedDbId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTrack by remember { mutableStateOf<ShardTrack?>(null) }

    LaunchedEffect(refreshNonce) {
        val force = refreshNonce > 0
        loadState = DatabaseLoadState.Loading(if (force) "Refreshing databases…" else "Querying databases…")
        loadState = loadAllDownloadedDatabases(
            context = context,
            settingsRepository = settingsRepository,
            forceRefresh = force,
            onProgress = { msg -> loadState = DatabaseLoadState.Loading(msg) }
        )
    }

    val loaded = loadState as? DatabaseLoadState.Loaded
    val filteredTracks = remember(loaded, query, selectedDbId) {
        val all = loaded?.tracks ?: return@remember emptyList()
        val q = query.trim()
        all.filter { track ->
            val matchesDb = selectedDbId == null || normalizeDatabaseId(track) == selectedDbId
            val matchesQuery = q.isEmpty() ||
                track.trackName.contains(q, ignoreCase = true) ||
                track.artist.contains(q, ignoreCase = true) ||
                (track.album?.contains(q, ignoreCase = true) == true)
            matchesDb && matchesQuery
        }
    }

    val subtitle = when (val st = loadState) {
        is DatabaseLoadState.Loading -> st.status
        is DatabaseLoadState.Error -> "Could not load databases"
        is DatabaseLoadState.Loaded -> {
            val dbCount = st.databases.size
            val dbWord = if (dbCount == 1) "database" else "databases"
            "${formatCount(st.tracks.size)} songs · $dbCount $dbWord"
        }
    }

    OneUiHeroScaffold(
        title = "Databases",
        subtitle = subtitle,
        actions = listOf(
            OneUiAction(
                icon = painterResource(R.drawable.oui_fallback_close),
                label = "Close",
                onClick = onBack
            )
        ),
        upIcon = painterResource(R.drawable.oui_fallback_expand_less),
        hazeState = hazeState,
        bottomBar = null
    ) {
        when (val st = loadState) {
            is DatabaseLoadState.Loading -> {
                item(key = "db-loading") {
                    OneUiCardGroup {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                color = c.accent,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                st.status,
                                style = OneUi.type.body,
                                color = c.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is DatabaseLoadState.Error -> {
                item(key = "db-error") {
                    OneUiCardGroup {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Couldn't read downloaded databases",
                                style = OneUi.type.listPrimary,
                                color = c.onSurface
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                st.message,
                                style = OneUi.type.listSecondary,
                                color = c.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))
                            OneUiChip(
                                text = "Retry",
                                selected = true,
                                onClick = { refreshNonce++ }
                            )
                        }
                    }
                }
            }

            is DatabaseLoadState.Loaded -> {
                // 1. Downloaded databases summary card
                if (st.databases.isNotEmpty()) {
                    item(key = "db-summary-header") {
                        OneUiSectionLabel("Downloaded databases (${st.databases.size})")
                    }
                    item(key = "db-summary-card") {
                        OneUiCardGroup {
                            st.databases.forEachIndexed { idx, info ->
                                val isSelected = selectedDbId == info.id
                                OneUiListRow(
                                    title = info.displayName,
                                    summary = info.rawName,
                                    value = "${formatCount(info.trackCount)} songs",
                                    leadingIcon = painterResource(R.drawable.oui_ic_audio_media_note_solid),
                                    leadingCircleColor = if (isSelected) c.accent else c.surfaceContainerHigh,
                                    showDivider = idx < st.databases.lastIndex,
                                    onClick = {
                                        selectedDbId = if (isSelected) null else info.id
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                }

                // 2. Search pill & database filter chips
                item(key = "db-controls") {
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
                                        "Search ${formatCount(st.tracks.size)} offline songs",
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

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OneUiChip(
                                text = "All (${formatCount(st.tracks.size)})",
                                selected = selectedDbId == null,
                                onClick = { selectedDbId = null }
                            )
                            st.databases.forEach { info ->
                                OneUiChip(
                                    text = "${info.displayName} (${formatCount(info.trackCount)})",
                                    selected = selectedDbId == info.id,
                                    onClick = {
                                        selectedDbId = if (selectedDbId == info.id) null else info.id
                                    }
                                )
                            }
                            OneUiChip(
                                text = "Refresh",
                                selected = false,
                                onClick = { refreshNonce++ }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }

                // 3. Track list header
                item(key = "db-tracks-header") {
                    val label = if (query.isNotBlank() || selectedDbId != null) {
                        "Matching tracks (${formatCount(filteredTracks.size)})"
                    } else {
                        "All tracks (${formatCount(filteredTracks.size)})"
                    }
                    OneUiSectionLabel(label)
                }

                // 4. Virtualized tracks list styled as a continuous One UI 9 26dp card group
                if (filteredTracks.isEmpty()) {
                    item(key = "db-empty") {
                        OneUiCardGroup {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp, horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    if (st.tracks.isEmpty()) "No offline databases downloaded yet" else "No matching songs",
                                    style = OneUi.type.listPrimary,
                                    color = c.onSurface
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (st.tracks.isEmpty()) {
                                        "Select a primary country in Settings and wait for the offline catalog to sync."
                                    } else {
                                        "Try another song title, artist, or database filter."
                                    },
                                    style = OneUi.type.listSecondary,
                                    color = c.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filteredTracks,
                        key = { index, track -> "${track.dbId}_${track.id}_$index" }
                    ) { index, track ->
                        val isFirst = index == 0
                        val isLast = index == filteredTracks.lastIndex
                        val r = 26.dp
                        val shape = RoundedCornerShape(
                            topStart = if (isFirst) r else 0.dp,
                            topEnd = if (isFirst) r else 0.dp,
                            bottomStart = if (isLast) r else 0.dp,
                            bottomEnd = if (isLast) r else 0.dp
                        )
                        val dbLabel = remember(track.database, track.isLinear) {
                            resolveDatabaseLabel(context, track.database, track.isLinear)
                        }
                        val subtitleLine = buildString {
                            append(track.artist)
                            if (!track.album.isNullOrBlank()) {
                                append(" · ")
                                append(track.album)
                            }
                            if (track.year != null && track.year > 0) {
                                append(" (")
                                append(track.year)
                                append(")")
                            }
                        }

                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(c.surface)
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .recoilClickable(RecoilKind.List, shape) {
                                        selectedTrack = track
                                    }
                                    .padding(horizontal = 20.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = track.trackName,
                                        style = OneUi.type.listPrimary,
                                        color = c.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (subtitleLine.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = subtitleLine,
                                            style = OneUi.type.listSecondary,
                                            color = c.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    Modifier
                                        .clip(CircleShape)
                                        .background(c.surfaceContainerHigh)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = dbLabel,
                                        style = OneUi.type.chip,
                                        color = c.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (!isLast) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                    thickness = 0.5.dp,
                                    color = c.divider
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedTrack?.let { track ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val dbLabel = resolveDatabaseLabel(context, track.database, track.isLinear)
        ModalBottomSheet(
            onDismissRequest = { selectedTrack = null },
            sheetState = sheetState,
            containerColor = c.surface,
            shape = OneUiShapes.Panel,
            tonalElevation = 0.dp
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    track.trackName,
                    style = OneUi.type.sectionHeader,
                    color = c.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    buildString {
                        append(track.artist)
                        if (!track.album.isNullOrBlank()) append(" · ${track.album}")
                        if (track.year != null && track.year > 0) append(" (${track.year})")
                    },
                    style = OneUi.type.body,
                    color = c.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Database: $dbLabel" + (track.database?.let { " ($it)" } ?: ""),
                    style = OneUi.type.listSecondary,
                    color = c.onSurfaceTertiary
                )
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = c.divider, thickness = 0.5.dp)
                OneUiListRow(
                    title = "Open in Spotify",
                    leadingIcon = painterResource(R.drawable.oui_ic_audio_media_note_solid),
                    leadingCircleColor = c.accent,
                    onClick = {
                        selectedTrack = null
                        SpotifyHelper.openTrack(
                            context = context,
                            trackName = track.trackName,
                            artist = track.artist,
                            playerUrls = track.playerUrls
                        )
                    }
                )
                OneUiListRow(
                    title = "Search on YouTube",
                    leadingIcon = painterResource(R.drawable.oui_fallback_search),
                    leadingCircleColor = c.surfaceContainerHigh,
                    showDivider = false,
                    onClick = {
                        selectedTrack = null
                        val q = Uri.encode("${track.trackName} ${track.artist}")
                        try {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://www.youtube.com/results?search_query=$q")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Throwable) {}
                    }
                )
            }
        }
    }
}
