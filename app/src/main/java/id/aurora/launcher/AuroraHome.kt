package id.aurora.launcher

import android.app.ActivityOptions
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import id.aurora.launcher.logic.Glance
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.aurora.launcher.logic.Accents
import id.aurora.launcher.logic.AuroraSettings
import id.aurora.launcher.logic.BackgroundMode
import id.aurora.launcher.logic.ZoneChoice
import id.aurora.launcher.logic.Badges
import id.aurora.launcher.logic.Effects
import id.aurora.launcher.logic.GridSize
import id.aurora.launcher.logic.HomeLayout
import id.aurora.launcher.logic.HomeState
import id.aurora.launcher.logic.IconStyle
import id.aurora.launcher.logic.IconTint
import id.aurora.launcher.logic.Gestures
import id.aurora.launcher.logic.Dock
import id.aurora.launcher.logic.GridMetrics
import id.aurora.launcher.logic.IconPaths
import id.aurora.launcher.logic.Layout
import id.aurora.launcher.logic.Paging
import id.aurora.launcher.logic.glassAlpha
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Overlay { NONE, CONTROL, SEARCH, SETTINGS, WIDGETS, FOLDER }

private val DOCK_PREFERRED = listOf(
    "com.google.android.dialer",
    "com.google.android.apps.messaging",
    "com.android.chrome",
    "com.android.camera",
    "com.transsion.camera",
)

@Composable
fun AuroraHome(refreshKey: Int, widgets: WidgetController) {
    val ctx = LocalContext.current
    val store = remember { SettingsStore(ctx) }
    var settings by remember { mutableStateOf(store.load()) }
    fun update(s: AuroraSettings) {
        settings = s.sanitized()
        store.save(settings)
    }

    val dark = settings.theme.isDark(isSystemInDarkTheme()) || settings.background == BackgroundMode.EARTH
    val palette = remember(settings, dark) {
        Palette(dark, Accents.color(settings.accentIndex), glassAlpha(settings.blur, dark), Effects.panelAlpha(Build.VERSION.SDK_INT))
    }

    // Ikon status bar mengikuti tema pilihan (bukan hanya tema sistem).
    LaunchedEffect(dark) {
        val style = if (dark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        }
        (ctx as? ComponentActivity)?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    val apps by produceState(emptyList<AppItem>(), ctx, refreshKey) { value = loadApps(ctx) }
    val grid = settings.grid
    var overlay by remember { mutableStateOf(Overlay.NONE) }
    var homeState by remember { mutableStateOf(store.loadHome()) }
    fun updateHome(h: HomeState) {
        homeState = h
        store.saveHome(h)
    }
    val pkgs = remember(apps) { apps.map { it.pkg } }
    val byPkg = remember(apps) { apps.associateBy { it.pkg } }
    val folders = remember(pkgs, homeState) { HomeLayout.folders(pkgs, homeState) }
    val tiles = remember(pkgs, byPkg, homeState) {
        val fs = folders.associateBy { it.id }
        HomeLayout.tokens(pkgs, homeState).mapNotNull { t ->
            if (HomeLayout.isFolder(t)) {
                fs[HomeLayout.folderId(t)]?.let { f -> HomeTile.Dir(f, f.apps.mapNotNull { byPkg[it] }) }
            } else {
                byPkg[t]?.let { HomeTile.App(it) }
            }
        }
    }
    val tint = remember(settings.iconStyle, settings.accentIndex) {
        if (settings.iconStyle == IconStyle.THEMED) {
            ColorFilter.colorMatrix(ColorMatrix(IconTint.matrix(Accents.color(settings.accentIndex))))
        } else {
            null
        }
    }
    var openFolderId by remember { mutableStateOf<String?>(null) }
    val actions = HomeActions(
        folders = folders,
        move = { token, delta -> updateHome(HomeLayout.move(pkgs, homeState, token, delta)) },
        newFolder = { pkg -> updateHome(HomeLayout.createFolder(pkgs, homeState, pkg)) },
        toFolder = { pkg, id -> updateHome(HomeLayout.addToFolder(pkgs, homeState, pkg, id)) },
        openFolder = { id ->
            openFolderId = id
            overlay = Overlay.FOLDER
        },
    )
    val pages = remember(tiles, grid) { Paging.homePages(tiles, grid.perPage) }
    val pageCount = pages.size + 2 // widget + halaman home + App Library
    val pager = rememberPagerState(initialPage = Paging.HOME_START, pageCount = { pageCount })
    val badges by BadgeStore.counts.collectAsState()
    val scope = rememberCoroutineScope()

    fun open(app: AppItem) {
        ctx.packageManager.getLaunchIntentForPackage(app.pkg)?.let { intent ->
            // Animasi zoom ala iOS saat aplikasi terbuka.
            val opts = ActivityOptions.makeCustomAnimation(ctx, R.anim.app_open_enter, R.anim.app_open_exit)
            try {
                ctx.startActivity(intent, opts.toBundle())
            } catch (_: Exception) {
            }
        }
        overlay = Overlay.NONE
    }

    BackHandler(enabled = overlay != Overlay.NONE || pager.currentPage != Paging.HOME_START) {
        if (overlay != Overlay.NONE) overlay = Overlay.NONE
        else scope.launch { pager.animateScrollToPage(Paging.HOME_START) }
    }

    val dock = remember(apps) { Dock.pick(apps, DOCK_PREFERRED, Layout.DOCK_SIZE) }

    // Konten home ikut buram saat panel terbuka (Android 12+). Di bawahnya tetap scrim biasa.
    val blurRadius by animateDpAsState(
        Effects.overlayBlurRadius(overlay != Overlay.NONE, Build.VERSION.SDK_INT).dp,
        label = "blur",
    )
    val backdrop = if (settings.background == BackgroundMode.WALLPAPER) {
        val a = Effects.wallpaperScrim(dark)
        Modifier.background(
            Brush.verticalGradient(listOf(Color.Black.copy(alpha = a), Color.Transparent, Color.Black.copy(alpha = a * 1.5f))),
        )
    } else {
        Modifier
    }

    Box(Modifier.fillMaxSize().then(backdrop)) {
        when (settings.background) {
            BackgroundMode.WALLPAPER -> {}
            BackgroundMode.EARTH -> EarthBackground(settings.earthSpin, Modifier.fillMaxSize())
            BackgroundMode.AURORA -> AuroraBackground(palette, Modifier.fillMaxSize())
        }
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier),
        ) {
            // Area kanan-atas: ketuk atau geser turun = Pusat Kontrol.
            Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.CenterEnd) {
                ControlHandle(palette) { overlay = Overlay.CONTROL }
            }

            val screenH = LocalConfiguration.current.screenHeightDp.toFloat()
            Clock(
                p = palette,
                sizeSp = GridMetrics.clockSize(screenH) * 0.92f,
                notifTotal = badges.values.sum(),
                showGlance = screenH >= 760f,
                zone = settings.zone,
                onNotifClick = { overlay = Overlay.SETTINGS },
                onLongPress = { overlay = Overlay.SETTINGS },
            )

            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        // Halaman memudar dan mengecil sedikit saat digeser.
                        val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                        alpha = Effects.pageAlpha(offset)
                        scaleX = Effects.pageScale(offset)
                        scaleY = scaleX
                    },
                ) {
                    when (Paging.kind(page, pages.size)) {
                        Paging.Kind.WIDGETS -> WidgetsPage(widgets, palette) { overlay = Overlay.WIDGETS }
                        Paging.Kind.HOME -> Box(
                            Modifier.fillMaxSize().then(
                                if (settings.gestures) {
                                    Modifier.homeSwipes(
                                        onDown = { overlay = Overlay.SEARCH },
                                        onUp = { scope.launch { pager.animateScrollToPage(pageCount - 1) } },
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                        ) {
                            AppGrid(pages[Paging.homeIndex(page)], palette, settings.showLabels, grid, badges, tint, actions, ::open)
                        }
                        Paging.Kind.LIBRARY -> AppLibrary(apps, palette, ::open) { overlay = Overlay.SETTINGS }
                    }
                }
            }

            SearchPill(palette) { overlay = Overlay.SEARCH }
            PageDots(pageCount, pager.currentPage, palette)

            GlassBar(palette) {
                dock.forEach { app -> AppIcon(app, palette, showLabel = false, badge = badges[app.pkg] ?: 0, tint = tint) { open(app) } }
            }
        }

        AnimatedVisibility(overlay == Overlay.CONTROL, enter = fadeIn(), exit = fadeOut()) {
            ControlCenter(palette, onClose = { overlay = Overlay.NONE }, onAuroraSettings = { overlay = Overlay.SETTINGS })
        }
        AnimatedVisibility(overlay == Overlay.SEARCH, enter = fadeIn(), exit = fadeOut()) {
            SearchOverlay(apps, palette, onClose = { overlay = Overlay.NONE }, onOpen = ::open)
        }
        AnimatedVisibility(overlay == Overlay.SETTINGS, enter = fadeIn(), exit = fadeOut()) {
            SettingsOverlay(settings, palette, onChange = ::update, onClose = { overlay = Overlay.NONE })
        }
        val openFolder = folders.firstOrNull { it.id == openFolderId }
        LaunchedEffect(openFolder, overlay) {
            if (overlay == Overlay.FOLDER && openFolder == null) overlay = Overlay.NONE
        }
        AnimatedVisibility(overlay == Overlay.FOLDER && openFolder != null, enter = fadeIn(), exit = fadeOut()) {
            openFolder?.let { f ->
                FolderOverlay(
                    folder = f,
                    apps = f.apps.mapNotNull { byPkg[it] },
                    p = palette,
                    tint = tint,
                    onRename = { name -> updateHome(HomeLayout.rename(homeState, f.id, name)) },
                    onRemove = { app -> updateHome(HomeLayout.removeFromFolder(pkgs, homeState, f.id, app.pkg)) },
                    onOpen = ::open,
                    onClose = { overlay = Overlay.NONE },
                )
            }
        }
        AnimatedVisibility(overlay == Overlay.WIDGETS, enter = fadeIn(), exit = fadeOut()) {
            WidgetPicker(widgets, palette, onPick = { overlay = Overlay.NONE; widgets.add(it) }, onClose = { overlay = Overlay.NONE })
        }
    }
}

/** Geser turun di halaman home = Cari, geser naik = App Library. */
private fun Modifier.homeSwipes(onDown: () -> Unit, onUp: () -> Unit): Modifier = pointerInput(Unit) {
    var total = 0f
    detectVerticalDragGestures(
        onDragStart = { total = 0f },
        onDragEnd = {
            when (Gestures.classify(total)) {
                Gestures.Swipe.DOWN -> onDown()
                Gestures.Swipe.UP -> onUp()
                Gestures.Swipe.NONE -> {}
            }
        },
        onDragCancel = { total = 0f },
    ) { _, dy -> total += dy }
}

@Composable
private fun ControlHandle(p: Palette, onOpen: () -> Unit) {
    var total by remember { mutableStateOf(0f) }
    Box(
        Modifier
            .fillMaxWidth(0.5f)
            .height(36.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total > 60f) onOpen() },
                    onDragCancel = { total = 0f },
                ) { _, dy -> total += dy }
            }
            .clickable(onClick = onOpen),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
            Modifier
                .padding(end = 24.dp)
                .size(width = 40.dp, height = 5.dp)
                .clip(CircleShape)
                .background(p.text.copy(alpha = 0.45f)),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Clock(
    p: Palette,
    sizeSp: Float,
    notifTotal: Int,
    showGlance: Boolean,
    zone: ZoneChoice,
    onNotifClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val ctx = LocalContext.current
    val zoneId = remember(zone) { zone.offsetHours?.let { ZoneOffset.ofHours(it) as ZoneId } ?: ZoneId.systemDefault() }
    val now by produceState(LocalDateTime.now(zoneId), zoneId) {
        while (true) {
            value = LocalDateTime.now(zoneId)
            delay(1000)
        }
    }
    val locale = Locale.getDefault()
    val colonAlpha = if (now.second % 2 == 0) 1f else 0.35f
    val time = buildAnnotatedString {
        append(now.format(DateTimeFormatter.ofPattern("HH", locale)))
        withStyle(SpanStyle(color = p.accent.copy(alpha = colonAlpha), fontWeight = FontWeight.Normal)) { append(":") }
        withStyle(SpanStyle(color = p.text.copy(alpha = 0.78f))) { append(now.format(DateTimeFormatter.ofPattern("mm", locale))) }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp)
            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}, onLongClick = onLongPress),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)).uppercase(locale),
            color = p.subtext,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            time,
            color = p.text,
            fontSize = sizeSp.sp,
            fontWeight = FontWeight.ExtraLight,
            letterSpacing = (-2).sp,
            lineHeight = (sizeSp * 1.05f).sp,
        )
        if (showGlance) {
            val battery = batteryPercent(ctx)
            val granted = isNotificationAccessGranted(ctx)
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlancePill(Glance.greeting(now.hour), p)
                if (battery >= 0) GlancePill("$battery%", p)
                GlancePill(
                    if (granted) Glance.notifications(notifTotal) else "Aktifkan notifikasi",
                    p,
                    highlight = granted && notifTotal > 0,
                    onClick = if (granted) null else onNotifClick,
                )
            }
        }
    }
}

@Composable
private fun GlancePill(text: String, p: Palette, highlight: Boolean = false, onClick: (() -> Unit)? = null) {
    Text(
        text,
        color = if (highlight) Color.White else p.text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (highlight) p.accent.copy(alpha = 0.85f) else Color.Transparent)
            .then(if (highlight) Modifier else Modifier.glass(p, 50.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
private fun AppGrid(
    tiles: List<HomeTile>,
    p: Palette,
    showLabels: Boolean,
    grid: GridSize,
    badges: Map<String, Int>,
    tint: ColorFilter?,
    actions: HomeActions,
    onOpen: (AppItem) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        val slot = maxHeight.value / grid.rows
        val slotW = maxWidth.value / grid.columns
        val iconSize = GridMetrics.iconSize(slot, slotW).dp
        val labelW = GridMetrics.labelWidth(slotW).dp
        val labels = showLabels && GridMetrics.labelsFit(slot)
        val rows = tiles.chunked(grid.columns)
        Column(Modifier.fillMaxSize()) {
            // Selalu 6 slot baris setinggi sama: halaman yang isinya sedikit tetap rapi dari atas.
            repeat(grid.rows) { r ->
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    val row = rows.getOrNull(r).orEmpty()
                    row.forEach { tile ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            when (tile) {
                                is HomeTile.App -> AppIcon(
                                    tile.app,
                                    p,
                                    iconSize,
                                    showLabel = labels,
                                    labelWidth = labelW,
                                    badge = badges[tile.app.pkg] ?: 0,
                                    tint = tint,
                                    extraMenu = actions.appMenu(tile.app.pkg),
                                ) { onOpen(tile.app) }
                                is HomeTile.Dir -> FolderIcon(tile, p, iconSize, labels, labelW, tint, actions)
                            }
                        }
                    }
                    repeat(grid.columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIcon(
    app: AppItem,
    p: Palette,
    size: Dp = 60.dp,
    showLabel: Boolean = true,
    labelWidth: Dp = 68.dp,
    badge: Int = 0,
    tint: ColorFilter? = null,
    extraMenu: List<Pair<String, () -> Unit>> = emptyList(),
    onClick: () -> Unit,
) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val src = remember { MutableInteractionSource() }
    Box {
        Column(
            Modifier
                .pressScale(src)
                .clip(RoundedCornerShape(18.dp))
                .combinedClickable(interactionSource = src, indication = null, onClick = onClick, onLongClick = { menu = true })
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.label,
                    colorFilter = tint,
                    modifier = Modifier
                        .size(size)
                        .shadow(6.dp, RoundedCornerShape(size * 0.26f), ambientColor = p.shadow, spotColor = p.shadow)
                        .clip(RoundedCornerShape(size * 0.26f)),
                )
                if (badge > 0) {
                    Text(
                        Badges.label(badge),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 6.dp, y = (-6).dp)
                            .defaultMinSize(minWidth = 20.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFFF3B30))
                            .border(1.5.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(50))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (showLabel) {
                Text(
                    app.label,
                    color = p.text,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp).width(labelWidth),
                    textAlign = TextAlign.Center,
                )
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            extraMenu.forEach { (label, action) ->
                DropdownMenuItem(text = { Text(label) }, onClick = {
                    menu = false
                    action()
                })
            }
            DropdownMenuItem(text = { Text("Info aplikasi") }, onClick = {
                menu = false
                ctx.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            })
            DropdownMenuItem(text = { Text("Copot pemasangan") }, onClick = {
                menu = false
                ctx.startActivity(
                    Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            })
        }
    }
}

@Composable
private fun AppLibrary(apps: List<AppItem>, p: Palette, onOpen: (AppItem) -> Unit, onSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("App Library", color = p.text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Pengaturan",
                color = p.accent,
                fontSize = 15.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onSettings).padding(8.dp),
            )
        }
        LazyColumn(
            Modifier
                .fillMaxSize()
                .glass(p, 28.dp),
        ) {
            items(apps.size, key = { apps[it].pkg }) { i ->
                AppRow(apps[i], p, onOpen)
            }
        }
    }
}

@Composable
fun AppRow(app: AppItem, p: Palette, onOpen: (AppItem) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onOpen(app) }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = app.label,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
        )
        Text(app.label, color = p.text, fontSize = 16.sp, modifier = Modifier.padding(start = 14.dp))
    }
}

@Composable
private fun SearchPill(p: Palette, onClick: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 56.dp, vertical = 6.dp)
            .fillMaxWidth()
            .glass(p, 50.dp, elevation = 4.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconGlyph(IconPaths.SEARCH, p.subtext, 16.dp)
        Spacer(Modifier.width(6.dp))
        Text("Cari", color = p.subtext, fontSize = 14.sp)
    }
}

@Composable
private fun PageDots(count: Int, current: Int, p: Palette) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(count) { i ->
            val on = i == current
            val w by animateDpAsState(if (on) 20.dp else 7.dp, label = "dotW")
            val al by animateFloatAsState(if (on) 0.95f else 0.35f, label = "dotA")
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .height(7.dp)
                    .width(w)
                    .clip(CircleShape)
                    .background(if (on) p.accent.copy(alpha = 0.95f) else p.text.copy(alpha = al)),
            )
        }
    }
}

@Composable
fun GlassBar(p: Palette, content: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .glass(p, 36.dp, elevation = 12.dp)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) { content() }
}

/** Latar "Bumi 24 Jam": bola dunia nyata dengan sisi malam sesuai matahari asli. */
@Composable
private fun EarthBackground(spin: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val density = LocalDensity.current.density * 0.8f
    var renderer by remember { mutableStateOf<EarthRenderer?>(null) }
    var tick by remember { mutableLongStateOf(0L) }
    val start = remember { android.os.SystemClock.elapsedRealtime() }
    LaunchedEffect(Unit) {
        renderer = withContext(Dispatchers.Default) { runCatching { EarthRenderer.load(ctx) }.getOrNull() }
    }
    LaunchedEffect(spin) {
        while (true) {
            tick = android.os.SystemClock.elapsedRealtime()
            delay(if (spin) 42L else 30_000L)
        }
    }
    Box(
        modifier
            .background(Color(0xFF050914))
            .drawBehind {
                val r = renderer ?: return@drawBehind
                val t = tick // dibaca di fase gambar saja
                val lon = EarthRenderer.viewLon(spin, t - start)
                drawIntoCanvas { c ->
                    r.draw(c.nativeCanvas, size.width.toInt(), size.height.toInt(), lon, System.currentTimeMillis(), density)
                }
            },
    )
}
