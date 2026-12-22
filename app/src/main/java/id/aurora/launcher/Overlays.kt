package id.aurora.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.aurora.launcher.logic.Accents
import id.aurora.launcher.logic.AuroraSettings
import id.aurora.launcher.logic.BackgroundMode
import id.aurora.launcher.logic.ZoneChoice
import id.aurora.launcher.logic.Brightness
import id.aurora.launcher.logic.GridSize
import id.aurora.launcher.logic.IconPaths
import id.aurora.launcher.logic.IconStyle
import id.aurora.launcher.logic.Search
import id.aurora.launcher.logic.ThemeMode

@Composable
internal fun Scrim(p: Palette, onClose: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(p.scrim)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
    ) { content() }
}

/** Menahan ketukan agar tidak menembus ke scrim di belakang panel. */
internal fun Modifier.consumeTaps() =
    clickable(interactionSource = MutableInteractionSource(), indication = null, onClick = {})

// ---------------------------------------------------------------- Pusat Kontrol

private data class Tile(val iconPath: String, val label: String, val active: Boolean = false, val onClick: () -> Unit)

@Composable
fun ControlCenter(p: Palette, onClose: () -> Unit, onAuroraSettings: () -> Unit) {
    val ctx = LocalContext.current
    val audio = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    var torchOn by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(readControlStatus(ctx)) }
    DisposableEffect(Unit) {
        val stop = listenTorch(ctx) { torchOn = it }
        onDispose(stop)
    }
    // Status Wi-Fi/Bluetooth/pesawat dibaca ulang tiap detik selama panel terbuka.
    LaunchedEffect(Unit) {
        while (true) {
            status = readControlStatus(ctx)
            delay(1000)
        }
    }

    fun start(intent: Intent) {
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            onClose()
        } catch (_: ActivityNotFoundException) {
        }
    }

    val tiles = listOf(
        Tile(IconPaths.WIFI, "Wi-Fi", status.wifi) { start(Intent(Settings.Panel.ACTION_WIFI)) },
        Tile(IconPaths.BLUETOOTH, "Bluetooth", status.bluetooth) { start(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
        Tile(IconPaths.FLASH, "Senter", torchOn) { Torch.set(ctx, !torchOn) },
        Tile(IconPaths.AIRPLANE, "Mode pesawat", status.airplane) { start(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)) },
        Tile(IconPaths.CAMERA, "Kamera") { start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) },
        Tile(IconPaths.TUNE, "Aurora") { onAuroraSettings() },
    )

    Scrim(p, onClose) {
        Column(
            Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(p.panel)
                .border(1.dp, p.rim, RoundedCornerShape(32.dp))
                .consumeTaps()
                .padding(20.dp),
        ) {
            Text("Pusat Kontrol", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                tiles.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { t -> TileView(t, p, Modifier.weight(1f)) }
                    }
                }
            }
            Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                IconGlyph(IconPaths.VOLUME, p.subtext, 16.dp)
                Text("Volume media", color = p.subtext, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
            }
            Slider(
                value = volume,
                onValueChange = {
                    volume = it
                    try {
                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, it.toInt(), 0)
                    } catch (_: SecurityException) {
                    }
                },
                valueRange = 0f..maxVol.toFloat(),
            )
            BrightnessRow(p)
        }
    }
}

@Composable
private fun TileView(t: Tile, p: Palette, modifier: Modifier) {
    Column(
        modifier
            .height(76.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (t.active) p.accent else p.text.copy(alpha = 0.10f))
            .clickable(onClick = t.onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconGlyph(t.iconPath, if (t.active) Color.White else p.text, 26.dp)
        Text(t.label, color = if (t.active) Color.White else p.subtext, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

// ---------------------------------------------------------------- Pencarian

@Composable
fun SearchOverlay(apps: List<AppItem>, p: Palette, onClose: () -> Unit, onOpen: (AppItem) -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(apps, query) { Search.filter(apps, query) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Scrim(p, onClose) {
        Column(
            Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
                .consumeTaps(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(p.panel)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = p.text, fontSize = 17.sp),
                    cursorBrush = SolidColor(p.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { results.firstOrNull()?.let(onOpen) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text("Cari aplikasi", color = p.subtext, fontSize = 17.sp)
                        inner()
                    },
                )
            }
            if (query.isNotBlank()) {
                Box(
                    Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(p.panel),
                ) {
                    if (results.isEmpty()) {
                        Text("Tidak ditemukan", color = p.subtext, modifier = Modifier.padding(20.dp))
                    } else {
                        LazyColumn {
                            items(results.size, key = { results[it].pkg }) { i -> AppRow(results[i], p, onOpen) }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Pengaturan

@Composable
fun SettingsOverlay(s: AuroraSettings, p: Palette, onChange: (AuroraSettings) -> Unit, onClose: () -> Unit) {
    Scrim(p, onClose) {
        Column(
            Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(p.panel)
                .border(1.dp, p.rim, RoundedCornerShape(28.dp))
                .consumeTaps()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Pengaturan Aurora", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)

            Text("Tema", color = p.subtext, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemeMode.LIGHT to "Terang", ThemeMode.DARK to "Gelap", ThemeMode.AUTO to "Otomatis").forEach { (mode, name) ->
                    val on = s.theme == mode
                    Text(
                        name,
                        color = if (on) Color.White else p.text,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) p.accent else p.text.copy(alpha = 0.10f))
                            .clickable { onChange(s.copy(theme = mode)) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            Text("Latar", color = p.subtext, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(BackgroundMode.AURORA to "Aurora", BackgroundMode.EARTH to "Bumi 24 Jam", BackgroundMode.WALLPAPER to "Wallpaper sistem").forEach { (mode, name) ->
                    val on = s.background == mode
                    Text(
                        name,
                        color = if (on) Color.White else p.text,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) p.accent else p.text.copy(alpha = 0.10f))
                            .clickable { onChange(s.copy(background = mode)) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            Text("Zona waktu jam", color = p.subtext, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZoneChoice.entries.forEach { z ->
                    val on = s.zone == z
                    Text(
                        z.label,
                        color = if (on) Color.White else p.text,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) p.accent else p.text.copy(alpha = 0.10f))
                            .clickable { onChange(s.copy(zone = z)) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Bumi berputar", color = p.text, fontSize = 16.sp)
                    Text("Berlaku di latar Bumi 24 Jam dan wallpaper live", color = p.subtext, fontSize = 12.sp)
                }
                Switch(checked = s.earthSpin, onCheckedChange = { onChange(s.copy(earthSpin = it)) })
            }

            Text("Ukuran grid", color = p.subtext, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GridSize.entries.forEach { g ->
                    val on = s.grid == g
                    Text(
                        g.label,
                        color = if (on) Color.White else p.text,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) p.accent else p.text.copy(alpha = 0.10f))
                            .clickable { onChange(s.copy(grid = g)) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            Text("Gaya ikon", color = p.subtext, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconStyle.entries.forEach { st ->
                    val on = s.iconStyle == st
                    Text(
                        st.label,
                        color = if (on) Color.White else p.text,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) p.accent else p.text.copy(alpha = 0.10f))
                            .clickable { onChange(s.copy(iconStyle = st)) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            Text("Warna aksen", color = p.subtext, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Accents.COLORS.forEachIndexed { i, argb ->
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(if (i == s.accentIndex) 3.dp else 0.dp, p.text, CircleShape)
                            .clickable { onChange(s.copy(accentIndex = i)) },
                    )
                }
            }

            Text("Intensitas kaca: ${s.blur}%", color = p.subtext, fontSize = 13.sp)
            Slider(
                value = s.blur.toFloat(),
                onValueChange = { onChange(s.copy(blur = it.toInt())) },
                valueRange = 0f..100f,
            )

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Tampilkan nama ikon", color = p.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Switch(checked = s.showLabels, onCheckedChange = { onChange(s.copy(showLabels = it)) })
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Gestur geser", color = p.text, fontSize = 16.sp)
                    Text("Turun = Cari, naik = App Library", color = p.subtext, fontSize = 12.sp)
                }
                Switch(checked = s.gestures, onCheckedChange = { onChange(s.copy(gestures = it)) })
            }

            val ctx = LocalContext.current
            val granted = isNotificationAccessGranted(ctx)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Badge notifikasi", color = p.text, fontSize = 16.sp)
                    Text(if (granted) "Aktif" else "Perlu izin akses notifikasi", color = p.subtext, fontSize = 12.sp)
                }
                if (!granted) {
                    Text(
                        "Izinkan",
                        color = p.accent,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                try {
                                    ctx.startActivity(
                                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                } catch (_: ActivityNotFoundException) {
                                }
                            }
                            .padding(8.dp),
                    )
                }
            }

            LiveWallpaperRow(p)

            UpdateRow(p)

            Text(
                "Selesai",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(p.accent)
                    .clickable(onClick = onClose)
                    .padding(vertical = 12.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun UpdateRow(p: Palette) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val v = remember { installedVersion(ctx) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateResult?>(null) }
    val info = when (val r = result) {
        null -> "Versi ${v.name} (build ${v.code})"
        UpdateResult.UpToDate -> "Sudah versi terbaru (build ${v.code})"
        is UpdateResult.Available -> "Tersedia: ${r.tag}"
        is UpdateResult.Failed -> r.reason
    }
    val avail = result as? UpdateResult.Available
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Pembaruan", color = p.text, fontSize = 16.sp)
            Text(info, color = p.subtext, fontSize = 12.sp)
        }
        Text(
            when {
                busy -> "Memeriksa..."
                avail != null -> "Unduh"
                else -> "Cek"
            },
            color = p.accent,
            fontSize = 14.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = !busy) {
                    if (avail != null) {
                        try {
                            ctx.startActivity(
                                Intent(Intent.ACTION_VIEW, android.net.Uri.parse(avail.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        } catch (_: ActivityNotFoundException) {
                        }
                    } else {
                        busy = true
                        scope.launch {
                            result = checkForUpdate(ctx)
                            busy = false
                        }
                    }
                }
                .padding(8.dp),
        )
    }
}

@Composable
private fun BrightnessRow(p: Palette) {
    val ctx = LocalContext.current
    val canWrite = Settings.System.canWrite(ctx)
    var level by remember {
        mutableFloatStateOf(
            Brightness.toFraction(Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)),
        )
    }
    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconGlyph(IconPaths.TUNE, p.subtext, 16.dp)
        Text("Kecerahan", color = p.subtext, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp).weight(1f))
        if (!canWrite) {
            Text(
                "Izinkan",
                color = p.accent,
                fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        try {
                            ctx.startActivity(
                                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        } catch (_: ActivityNotFoundException) {
                        }
                    }
                    .padding(8.dp),
            )
        }
    }
    Slider(
        value = level,
        enabled = canWrite,
        onValueChange = {
            level = it
            try {
                Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, Brightness.fromFraction(it))
            } catch (_: Exception) {
            }
        },
        valueRange = 0f..1f,
    )
}

@Composable
private fun LiveWallpaperRow(p: Palette) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Wallpaper Bumi dan Matahari", color = p.text, fontSize = 16.sp)
            Text("Bumi berputar mengikuti jam asli, siang dan malam", color = p.subtext, fontSize = 12.sp)
        }
        Text(
            "Pasang",
            color = p.accent,
            fontSize = 14.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    val intent = Intent(android.app.WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                        .putExtra(
                            android.app.WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                            android.content.ComponentName(ctx, AuroraLiveWallpaper::class.java),
                        )
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try {
                        ctx.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                    }
                }
                .padding(8.dp),
        )
    }
}
