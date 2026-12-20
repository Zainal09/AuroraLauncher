package id.aurora.launcher.logic

/**
 * Logika inti launcher. Sengaja TANPA import Android/Compose supaya bisa diuji
 * sebagai Kotlin/JVM biasa (cepat, tanpa emulator).
 */

interface AppRef {
    val label: String
    val pkg: String
}

object Layout {
    const val COLUMNS = 4
    const val ROWS = 6
    const val PER_PAGE = COLUMNS * ROWS
    const val DOCK_SIZE = 4
}

object Paging {
    /** Bagi aplikasi ke halaman home. */
    fun <T> homePages(apps: List<T>, perPage: Int = Layout.PER_PAGE): List<List<T>> =
        if (perPage <= 0) emptyList() else apps.chunked(perPage)

    /** Jumlah halaman total = halaman home + 1 halaman App Library (selalu ada). */
    fun pageCount(appCount: Int, perPage: Int = Layout.PER_PAGE): Int {
        if (perPage <= 0 || appCount <= 0) return 1
        return (appCount + perPage - 1) / perPage + 1
    }

    fun clampPage(page: Int, pageCount: Int): Int = page.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
}

object Search {
    /**
     * Urutan: nama sama persis, awalan nama, awalan kata, mengandung. Query kosong = tanpa hasil.
     */
    fun <T : AppRef> filter(apps: List<T>, query: String): List<T> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return apps
            .mapNotNull { app ->
                val l = app.label.lowercase()
                val score = when {
                    l == q -> 0
                    l.startsWith(q) -> 1
                    l.split(' ', '-', '_', '.').any { it.startsWith(q) } -> 2
                    l.contains(q) -> 3
                    else -> null
                }
                score?.let { it to app }
            }
            .sortedWith(compareBy({ it.first }, { it.second.label.lowercase() }))
            .map { it.second }
    }
}

object Dock {
    /** Aplikasi favorit dulu (urutan sesuai preferensi), sisanya diisi dari daftar. */
    fun <T : AppRef> pick(apps: List<T>, preferred: List<String>, size: Int = Layout.DOCK_SIZE): List<T> {
        if (size <= 0) return emptyList()
        val byPkg = apps.associateBy { it.pkg }
        val chosen = preferred.mapNotNull { byPkg[it] }.distinctBy { it.pkg }.take(size)
        if (chosen.size >= size) return chosen
        val used = chosen.map { it.pkg }.toSet()
        return chosen + apps.filter { it.pkg !in used }.take(size - chosen.size)
    }
}

enum class ThemeMode {
    LIGHT, DARK, AUTO;

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        LIGHT -> false
        DARK -> true
        AUTO -> systemDark
    }

    companion object {
        fun fromName(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class BackgroundMode {
    AURORA, WALLPAPER;

    companion object {
        fun fromName(name: String?): BackgroundMode = entries.firstOrNull { it.name == name } ?: AURORA
    }
}

object Accents {
    /** Enam warna aksen (ARGB). */
    val COLORS: List<Long> = listOf(
        0xFF0A84FF, // biru
        0xFF30D158, // hijau
        0xFFFF9F0A, // oranye
        0xFFFF375F, // merah muda
        0xFFBF5AF2, // ungu
        0xFF64D2FF, // cyan
    )

    fun color(index: Int): Long = COLORS[index.coerceIn(0, COLORS.lastIndex)]
}

data class AuroraSettings(
    val accentIndex: Int = 0,
    val blur: Int = 60,
    val theme: ThemeMode = ThemeMode.AUTO,
    val showLabels: Boolean = true,
    val background: BackgroundMode = BackgroundMode.AURORA,
) {
    fun sanitized(): AuroraSettings = copy(
        accentIndex = accentIndex.coerceIn(0, Accents.COLORS.lastIndex),
        blur = blur.coerceIn(0, 100),
    )
}

/** Opasitas panel "kaca" dari slider 0..100. Mode terang butuh lebih pekat agar terbaca. */
fun glassAlpha(blur: Int, dark: Boolean): Float {
    val t = blur.coerceIn(0, 100) / 100f
    val base = 0.08f + 0.22f * t
    return if (dark) base else base + 0.35f
}

/** Ukuran adaptif agar 6 baris ikon selalu muat, dari layar tinggi sampai ponsel kecil. */
object GridMetrics {
    const val LABEL_BLOCK = 28f // padding + teks nama ikon (dp)
    const val MIN_ICON = 40f
    const val MAX_ICON = 60f

    /** Ukuran ikon (dp) untuk satu slot baris setinggi [slotHeight] dp. */
    fun iconSize(slotHeight: Float): Float = (slotHeight - LABEL_BLOCK).coerceIn(MIN_ICON, MAX_ICON)

    /** Nama ikon hanya ditampilkan bila slot cukup tinggi. */
    fun labelsFit(slotHeight: Float): Boolean = slotHeight >= MIN_ICON + LABEL_BLOCK

    /** Jam dikecilkan di layar pendek supaya grid tidak terpotong (sp). */
    fun clockSize(screenHeightDp: Float): Float = if (screenHeightDp < 800f) 56f else 72f
}

/** Efek visual ala iOS. Murni angka supaya mudah diuji. */
object Effects {
    const val BLUR_MIN_SDK = 31 // Modifier.blur hanya bekerja di Android 12+

    fun blurSupported(sdk: Int): Boolean = sdk >= BLUR_MIN_SDK

    /** Radius blur (dp) pada konten home saat panel terbuka. */
    fun overlayBlurRadius(overlayOpen: Boolean, sdk: Int): Float =
        if (overlayOpen && blurSupported(sdk)) 24f else 0f

    /** Panel boleh lebih bening bila latarnya sungguh buram. */
    fun panelAlpha(sdk: Int): Float = if (blurSupported(sdk)) 0.80f else 0.95f

    /** [offset] = jarak halaman dari tengah dalam satuan halaman (0 = aktif, 1 = tetangga). */
    fun pageAlpha(offset: Float): Float = 1f - 0.6f * kotlin.math.abs(offset).coerceIn(0f, 1f)

    fun pageScale(offset: Float): Float = 1f - 0.1f * kotlin.math.abs(offset).coerceIn(0f, 1f)

    /** Gelapkan wallpaper sistem sedikit supaya teks putih tetap terbaca. */
    fun wallpaperScrim(dark: Boolean): Float = if (dark) 0.28f else 0.12f
}
