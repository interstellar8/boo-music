package com.booplayer.pro

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.booplayer.pro.data.MediaScannerRepository
import com.booplayer.pro.model.*
import com.booplayer.pro.player.AudioEngineController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    private lateinit var repository: MediaScannerRepository
    private lateinit var audioController: AudioEngineController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = MediaScannerRepository(this)
        audioController = AudioEngineController(this)

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BooPlayerApp(repository = repository, audioController = audioController)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        audioController.destroy()
    }
}

@Composable
fun BooPlayerApp(
    repository: MediaScannerRepository,
    audioController: AudioEngineController
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentTheme by remember {
        mutableStateOf(OLED_THEMES.find { it.id == repository.getSelectedTheme() } ?: OLED_THEMES.first())
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var tracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var pointAMs by remember { mutableStateOf<Long?>(null) }
    var pointBMs by remember { mutableStateOf<Long?>(null) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var filterMode by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var showFolderDialog by remember { mutableStateOf(false) }
    var allowedFolders by remember { mutableStateOf<Set<String>>(emptySet()) }
    var bookmarks by remember { mutableStateOf(repository.getBookmarks()) }
    var playLogs by remember { mutableStateOf(repository.getPlayLogs()) }
    var statsPeriod by remember { mutableStateOf("day") }
    var eqBands by remember { mutableStateOf(listOf(2f, 1f, 0f, 2f, 3f)) }

    fun rescanLibrary(showMessage: Boolean = true) {
        scope.launch {
            val scanned = repository.scanAudioFiles(allowedFolders)
            tracks = scanned
            if (showMessage) {
                Toast.makeText(context, "${scanned.size} فایل صوتی بروزرسانی شد", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        rescanLibrary(true)
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            val lastSeg = treeUri.lastPathSegment ?: ""
            val cleanPath = if (lastSeg.startsWith("primary:")) {
                "/storage/emulated/0/" + lastSeg.removePrefix("primary:")
            } else {
                "/storage/emulated/0/Download"
            }
            allowedFolders = allowedFolders + cleanPath
            rescanLibrary(true)
        }
    }

    LaunchedEffect(Unit) {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val granted = perms.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) {
            rescanLibrary(false)
        } else {
            permissionLauncher.launch(perms)
        }
    }

    fun playTrackAt(index: Int) {
        if (tracks.isEmpty()) return
        val safeIdx = ((index % tracks.size) + tracks.size) % tracks.size
        currentIndex = safeIdx
        val track = tracks[safeIdx]
        audioController.clearAbLoop()
        pointAMs = null
        pointBMs = null
        audioController.playUri(track.uri) {
            repository.recordPlay(track.id, track.durationMs)
            playLogs = repository.getPlayLogs()
            playTrackAt(safeIdx + 1)
        }
        isPlaying = true
        durationMs = track.durationMs
        repository.recordPlay(track.id, 15_000L)
        playLogs = repository.getPlayLogs()
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            audioController.checkAbLoop()
            positionMs = audioController.getCurrentPositionMs()
            val d = audioController.getDurationMs()
            if (d > 0) durationMs = d
            isPlaying = audioController.isPlaying
            delay(250L)
        }
    }

    val currentTrack = tracks.getOrNull(currentIndex)

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(currentTheme.accentSoft)
                                .border(1.dp, currentTheme.accent, RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("B", color = currentTheme.accent, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Boo Player Pro", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("تم: ${currentTheme.name}", color = Color(0xFF9898A6), fontSize = 11.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showFolderDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("پوشه‌ها", color = Color.White, fontSize = 11.sp)
                        }
                        Button(
                            onClick = { rescanLibrary(true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = currentTheme.accentSoft,
                                contentColor = currentTheme.accent
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .border(1.dp, currentTheme.accent, RoundedCornerShape(10.dp)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("بروزرسانی", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF0B0B0D))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${tracks.size} فایل صوتی · True OLED", color = Color(0xFF9898A6), fontSize = 11.sp)
                    val abLabel = if (pointAMs != null && pointBMs != null) {
                        "A-B: ${formatMs(pointAMs!!)} → ${formatMs(pointBMs!!)}"
                    } else if (pointAMs != null) {
                        "نقطه A: ${formatMs(pointAMs!!)}"
                    } else {
                        "A-B: خاموش"
                    }
                    Text(abLabel, color = currentTheme.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.background(Color(0xFF070709))) {
                if (currentTrack != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedTab = 1 }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                currentTrack.title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${currentTrack.artist} · ${currentTrack.folderName}",
                                color = Color(0xFF9898A6),
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(onClick = { playTrackAt(currentIndex - 1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.SkipPrevious, contentDescription = null, tint = Color.White)
                            }
                            IconButton(
                                onClick = {
                                    audioController.togglePlayPause()
                                    isPlaying = audioController.isPlaying
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(currentTheme.accent)
                            ) {
                                Icon(
                                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.Black
                                )
                            }
                            IconButton(onClick = { playTrackAt(currentIndex + 1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.SkipNext, contentDescription = null, tint = Color.White)
                            }
                        }
                    }
                }

                NavigationBar(containerColor = Color.Black, tonalElevation = 0.dp) {
                    val navItems = listOf(
                        "فایل‌ها" to Icons.Default.LibraryMusic,
                        "پخش و A-B" to Icons.Default.GraphicEq,
                        "رتبه‌بندی" to Icons.Default.Leaderboard,
                        "۱۰ تم و ۱۰۰+" to Icons.Default.Palette
                    )
                    navItems.forEachIndexed { idx, (label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = currentTheme.accent,
                                selectedTextColor = currentTheme.accent,
                                indicatorColor = currentTheme.accentSoft,
                                unselectedIconColor = Color(0xFF8E8E9E),
                                unselectedTextColor = Color(0xFF8E8E9E)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> LibraryTab(
                    tracks = tracks,
                    currentTrackId = currentTrack?.id,
                    theme = currentTheme,
                    filterMode = filterMode,
                    onFilterChange = { filterMode = it },
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    onSelectTrack = { track ->
                        val idx = tracks.indexOfFirst { it.id == track.id }
                        if (idx >= 0) {
                            playTrackAt(idx)
                            selectedTab = 1
                        }
                    }
                )
                1 -> NowPlayingTab(
                    track = currentTrack,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    pointAMs = pointAMs,
                    pointBMs = pointBMs,
                    speed = speed,
                    theme = currentTheme,
                    bookmarks = bookmarks.filter { it.trackId == currentTrack?.id },
                    onSeek = { targetMs ->
                        audioController.seekTo(targetMs)
                        positionMs = targetMs
                    },
                    onTogglePlay = {
                        if (currentTrack != null) {
                            if (audioController.getDurationMs() == 0L) {
                                playTrackAt(currentIndex)
                            } else {
                                audioController.togglePlayPause()
                                isPlaying = audioController.isPlaying
                            }
                        }
                    },
                    onPrev = { playTrackAt(currentIndex - 1) },
                    onNext = { playTrackAt(currentIndex + 1) },
                    onSetA = {
                        pointAMs = positionMs
                        audioController.pointAMs = positionMs
                        Toast.makeText(context, "نقطه A روی ${formatMs(positionMs)} ثبت شد", Toast.LENGTH_SHORT).show()
                    },
                    onSetB = {
                        val a = pointAMs ?: (positionMs - 8000L).coerceAtLeast(0L)
                        pointAMs = a
                        pointBMs = positionMs.coerceAtLeast(a + 1500L)
                        audioController.pointAMs = pointAMs
                        audioController.pointBMs = pointBMs
                        Toast.makeText(context, "تکرار A-B فعال شد", Toast.LENGTH_SHORT).show()
                    },
                    onClearAB = {
                        pointAMs = null
                        pointBMs = null
                        audioController.clearAbLoop()
                    },
                    onCycleSpeed = {
                        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                        speed = speeds[(speeds.indexOf(speed) + 1) % speeds.size]
                        audioController.applySpeed(speed)
                    },
                    onAddBookmark = {
                        currentTrack?.let { tr ->
                            val bm = TrackBookmark(tr.id, positionMs, "نشانک ${formatMs(positionMs)}")
                            repository.saveBookmark(bm)
                            bookmarks = repository.getBookmarks()
                            Toast.makeText(context, "نشانک ذخیره شد", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                2 -> StatsTab(
                    tracks = tracks,
                    logs = playLogs,
                    period = statsPeriod,
                    onPeriodChange = { statsPeriod = it },
                    theme = currentTheme
                )
                3 -> ThemesAndFeaturesTab(
                    currentTheme = currentTheme,
                    onSelectTheme = { th ->
                        currentTheme = th
                        repository.saveSelectedTheme(th.id)
                    },
                    eqBands = eqBands,
                    onBandChange = { bandIdx, valDb ->
                        val updated = eqBands.toMutableList()
                        updated[bandIdx] = valDb
                        eqBands = updated
                        audioController.setBandLevel(bandIdx.toShort(), (valDb * 100).toInt().toShort())
                    },
                    onResetEq = {
                        eqBands = listOf(0f, 0f, 0f, 0f, 0f)
                        audioController.resetEqualizer()
                    }
                )
            }
        }
    }

    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            containerColor = Color(0xFF0E0E12),
            title = { Text("دسترسی فایل‌منیجر و پوشه‌ها", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "می‌توانید پوشه‌های خاص (مثل دانلودهای تلگرام) را انتخاب کنید یا دسترسی کامل به همه فایل‌های صوتی بدهید.",
                        color = Color(0xFF9898A6),
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = { folderPickerLauncher.launch(null) },
                        colors = ButtonDefaults.buttonColors(containerColor = currentTheme.accent)
                    ) {
                        Text("انتخاب پوشه از فایل‌منیجر", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                        OutlinedButton(onClick = {
                            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        }) {
                            Text("فعال‌سازی دسترسی کامل فایل‌ها (All Files)", color = Color.White, fontSize = 11.sp)
                        }
                    }
                    if (allowedFolders.isNotEmpty()) {
                        Text("پوشه‌های فعال: ${allowedFolders.joinToString()}", color = currentTheme.accent, fontSize = 11.sp)
                        TextButton(onClick = {
                            allowedFolders = emptySet()
                            rescanLibrary(true)
                        }) {
                            Text("حذف فیلتر و نمایش کل حافظه", color = Color.Red)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showFolderDialog = false
                    rescanLibrary(true)
                }) {
                    Text("تایید و اسکن", color = currentTheme.accent)
                }
            }
        )
    }
}

@Composable
fun LibraryTab(
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    theme: OledTheme,
    filterMode: String,
    onFilterChange: (String) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSelectTrack: (AudioTrack) -> Unit
) {
    val nowSec = System.currentTimeMillis() / 1000L
    val filtered = remember(tracks, filterMode, searchQuery) {
        tracks.filter { t ->
            val matchSearch = searchQuery.isBlank() ||
                t.title.contains(searchQuery, true) ||
                t.artist.contains(searchQuery, true) ||
                t.folderName.contains(searchQuery, true)
            val matchFilter = when (filterMode) {
                "recent" -> (nowSec - t.dateAddedSec) <= 7 * 86400L
                "telegram" -> t.folderPath.contains("Telegram", true)
                "hires" -> t.mimeType.contains("flac", true) || t.bitrateKbps >= 320
                else -> true
            }
            matchSearch && matchFilter
        }.let { list ->
            if (filterMode == "recent") list.sortedByDescending { it.dateAddedSec } else list
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("جستجو در آهنگ‌ها، خواننده یا پوشه...", fontSize = 12.sp, color = Color.Gray) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = theme.accent,
                unfocusedBorderColor = Color(0xFF22222A),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            )
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chips = listOf(
                "all" to "همه آهنگ‌ها",
                "recent" to "آخرین اضافه‌شده‌ها",
                "telegram" to "دانلود تلگرام",
                "hires" to "کیفیت بالا (320/FLAC)"
            )
            chips.forEach { (key, label) ->
                FilterChip(
                    selected = filterMode == key,
                    onClick = { onFilterChange(key) },
                    label = { Text(label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = theme.accentSoft,
                        selectedLabelColor = theme.accent,
                        containerColor = Color(0xFF0C0C0F),
                        labelColor = Color(0xFF9898A6)
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "آهنگی یافت نشد. دکمه «بروزرسانی» بالا را بزنید یا دسترسی فایل‌ها را تایید کنید.",
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(filtered, key = { _, item -> item.id }) { index, track ->
                    val isCurrent = track.id == currentTrackId
                    val isNew = (nowSec - track.dateAddedSec) <= 3 * 86400L
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isCurrent) theme.accentSoft else Color(0xFF0B0B0D))
                            .border(
                                1.dp,
                                if (isCurrent) theme.accent else Color(0xFF1A1A20),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectTrack(track) }
                            .padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isCurrent) "▶" else "${index + 1}",
                            color = if (isCurrent) theme.accent else Color.Gray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.width(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    track.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isNew) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "جدید",
                                        color = Color.Black,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(theme.accent)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "${track.artist} · ${track.formattedTechSpec()}",
                                color = Color(0xFF9898A6),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatMs(track.durationMs), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(track.folderName, color = Color(0xFF666675), fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NowPlayingTab(
    track: AudioTrack?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    pointAMs: Long?,
    pointBMs: Long?,
    speed: Float,
    theme: OledTheme,
    bookmarks: List<TrackBookmark>,
    onSeek: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSetA: () -> Unit,
    onSetB: () -> Unit,
    onClearAB: () -> Unit,
    onCycleSpeed: () -> Unit,
    onAddBookmark: () -> Unit
) {
    if (track == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("ابتدا یک آهنگ از تب «فایل‌ها» انتخاب کنید", color = Color.Gray)
        }
        return
    }

    val safeDur = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(theme.accentSoft, Color(0xFF0A0A0D))
                    )
                )
                .border(1.dp, Color(0xFF22222A), RoundedCornerShape(20.dp))
                .padding(16.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Column {
                Text(
                    "پوشه: ${track.folderName}",
                    color = theme.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(track.title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, maxLines = 2)
                Text(track.artist, color = Color(0xFFB0B0BE), fontSize = 13.sp)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0B0B0D))
                .border(1.dp, Color(0xFF1D1D24), RoundedCornerShape(10.dp))
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(track.formattedTechSpec(), color = theme.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        // Waveform Visual + Slider
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0B0B0D))
                .border(1.dp, Color(0xFF1D1D24), RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val bars = 44
                for (i in 0 until bars) {
                    val ratio = i.toFloat() / bars.toFloat()
                    val hFrac = (0.28f + 0.65f * kotlin.math.abs(sin(i * 0.45))).toFloat()
                    val isPlayed = ratio <= progress
                    val inAb = pointAMs != null && pointBMs != null &&
                        ratio >= (pointAMs.toFloat() / safeDur) && ratio <= (pointBMs.toFloat() / safeDur)
                    val barColor = when {
                        inAb -> Color(0xFF22D3EE)
                        isPlayed -> theme.accent
                        else -> Color(0xFF2A2A35)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(hFrac)
                            .clip(RoundedCornerShape(2.dp))
                            .background(barColor)
                    )
                }
            }

            Slider(
                value = progress,
                onValueChange = { frac -> onSeek((frac * safeDur).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = theme.accent,
                    activeTrackColor = theme.accent,
                    inactiveTrackColor = Color(0xFF262630)
                )
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(positionMs), color = Color.Gray, fontSize = 11.sp)
                Text(formatMs(safeDur), color = Color.Gray, fontSize = 11.sp)
            }

            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onSetA,
                    modifier = Modifier.weight(1f).height(36.dp),
                    contentPadding = PaddingValues(0.dp)
                ) { Text("نقطه A", fontSize = 11.sp, color = Color.White) }

                OutlinedButton(
                    onClick = onSetB,
                    modifier = Modifier.weight(1f).height(36.dp),
                    contentPadding = PaddingValues(0.dp)
                ) { Text("نقطه B", fontSize = 11.sp, color = Color.White) }

                OutlinedButton(
                    onClick = onClearAB,
                    modifier = Modifier.weight(1f).height(36.dp),
                    contentPadding = PaddingValues(0.dp)
                ) { Text("حذف A-B", fontSize = 11.sp, color = Color.White) }

                OutlinedButton(
                    onClick = onCycleSpeed,
                    modifier = Modifier.weight(1f).height(36.dp),
                    contentPadding = PaddingValues(0.dp)
                ) { Text("${speed}x", fontSize = 11.sp, color = theme.accent) }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrev) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(theme.accent)
                        .clickable { onTogglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(32.dp)
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Default.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
                IconButton(onClick = onAddBookmark) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "نشانک", tint = theme.accent)
                }
            }

            if (bookmarks.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bookmarks.forEach { bm ->
                        AssistChip(
                            onClick = { onSeek(bm.positionMs) },
                            label = { Text(bm.label, fontSize = 11.sp, color = Color.White) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatsTab(
    tracks: List<AudioTrack>,
    logs: List<PlayLog>,
    period: String,
    onPeriodChange: (String) -> Unit,
    theme: OledTheme
) {
    val now = System.currentTimeMillis()
    val windowMs = when (period) {
        "day" -> 24L * 3600L * 1000L
        "week" -> 7L * 24L * 3600L * 1000L
        else -> 30L * 24L * 3600L * 1000L
    }

    val ranked = remember(tracks, logs, period) {
        val grouped = logs.filter { (now - it.timestampMs) <= windowMs }.groupBy { it.trackId }
        tracks.map { tr ->
            val entries = grouped[tr.id].orEmpty()
            Triple(tr, entries.size, entries.sumOf { it.listenedMs } / 60_000L)
        }.filter { it.second > 0 }.sortedByDescending { it.second }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("day" to "امروز", "week" to "این هفته", "month" to "این ماه").forEach { (key, label) ->
                FilterChip(
                    selected = period == key,
                    onClick = { onPeriodChange(key) },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = theme.accentSoft,
                        selectedLabelColor = theme.accent
                    )
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (ranked.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("هنوز در این بازه زمانی آهنگی پخش نشده است.", color = Color.Gray, fontSize = 13.sp)
            }
        } else {
            val maxPlays = ranked.first().second.coerceAtLeast(1)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(ranked) { idx, (tr, count, mins) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0B0B0D))
                            .padding(12.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("#${idx + 1}  ${tr.title}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("$count بار · ${mins} دقیقه", color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { count.toFloat() / maxPlays.toFloat() },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            color = theme.accent,
                            trackColor = Color(0xFF1D1D24)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThemesAndFeaturesTab(
    currentTheme: OledTheme,
    onSelectTheme: (OledTheme) -> Unit,
    eqBands: List<Float>,
    onBandChange: (Int, Float) -> Unit,
    onResetEq: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            Text("۱۰ تم گرافیکی تمام‌مشکی (True OLED #000000)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        itemsIndexed(OLED_THEMES.chunked(2)) { _, pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { th ->
                    val selected = th.id == currentTheme.id
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) th.accentSoft else Color(0xFF0B0B0D))
                            .border(1.dp, if (selected) th.accent else Color(0xFF1E1E26), RoundedCornerShape(12.dp))
                            .clickable { onSelectTheme(th) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(th.accent))
                        Spacer(Modifier.width(8.dp))
                        Text(th.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0B0B0D))
                    .padding(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("اکولایزر سخت‌افزاری اندروید", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    TextButton(onClick = onResetEq) { Text("ریست", color = currentTheme.accent, fontSize = 11.sp) }
                }
                val labels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
                eqBands.forEachIndexed { idx, value ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(labels[idx], color = Color.Gray, fontSize = 10.sp, modifier = Modifier.width(46.dp))
                        Slider(
                            value = value,
                            onValueChange = { onBandChange(idx, it) },
                            valueRange = -12f..12f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = currentTheme.accent, activeTrackColor = currentTheme.accent)
                        )
                        Text("${value.toInt()}dB", color = currentTheme.accent, fontSize = 10.sp, modifier = Modifier.width(34.dp))
                    }
                }
            }
        }

        item {
            Text("بسته‌بندی ۱۰۰ قابلیت در ۴ دسته تخصصی", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        itemsIndexed(FEATURE_CATEGORIES) { _, (catTitle, items) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0B0B0D))
                    .border(1.dp, Color(0xFF1A1A22), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(catTitle, color = currentTheme.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                items.forEach { feat ->
                    Text("• $feat", color = Color(0xFFB4B4C2), fontSize = 11.5.sp, modifier = Modifier.padding(vertical = 2.dp))
                }
            }
        }
    }
}

fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format("%02d:%02d", min, sec)
}
