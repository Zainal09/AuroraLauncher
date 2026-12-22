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

    /** Halaman 0 = widget, lalu halaman home, terakhir App Library. */
    const val HOME_START = 1

    enum class Kind { WIDGETS, HOME, LIBRARY }

    fun totalPages(appCount: Int, perPage: Int): Int = pageCount(appCount, perPage) + 1

    fun kind(page: Int, homePageCount: Int): Kind = when {
        page <= 0 -> Kind.WIDGETS
        page <= homePageCount -> Kind.HOME
        else -> Kind.LIBRARY
    }

    /** Indeks halaman home (mulai 0) untuk posisi pager [page]. */
    fun homeIndex(page: Int): Int = page - HOME_START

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

enum class GridSize(val columns: Int, val rows: Int, val label: String) {
    G4X5(4, 5, "4x5"),
    G4X6(4, 6, "4x6"),
    G5X6(5, 6, "5x6");

    val perPage: Int get() = columns * rows

    companion object {
        fun fromName(name: String?): GridSize = entries.firstOrNull { it.name == name } ?: G4X6
    }
}

enum class BackgroundMode {
    AURORA, WALLPAPER, EARTH;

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
    val grid: GridSize = GridSize.G4X6,
    val gestures: Boolean = true,
    val iconStyle: IconStyle = IconStyle.ORIGINAL,
    val zone: ZoneChoice = ZoneChoice.AUTO,
    val earthSpin: Boolean = true,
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

    /** Ikon juga tidak boleh lebih lebar dari slot kolomnya (penting untuk grid 5 kolom di layar sempit). */
    fun iconSize(slotHeight: Float, slotWidth: Float): Float =
        minOf(iconSize(slotHeight), (slotWidth - 12f).coerceAtLeast(MIN_ICON))

    /** Lebar label nama ikon (dp), maksimal 68. */
    fun labelWidth(slotWidth: Float): Float = (slotWidth - 8f).coerceIn(40f, 68f)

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

/** Daftar id widget tersimpan sebagai teks "12,15,20". */
object WidgetIds {
    fun decode(text: String?): List<Int> =
        text.orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }.distinct()

    fun encode(ids: List<Int>): String = ids.joinToString(",")
    fun add(ids: List<Int>, id: Int): List<Int> = if (id in ids) ids else ids + id
    fun remove(ids: List<Int>, id: Int): List<Int> = ids - id
}

data class NotifInfo(val pkg: String, val ongoing: Boolean, val groupSummary: Boolean)

object Badges {
    /** Hitung notifikasi per aplikasi. Notifikasi berjalan (musik, unduhan) dan ringkasan grup tidak dihitung. */
    fun count(list: List<NotifInfo>): Map<String, Int> =
        list.filter { !it.ongoing && !it.groupSummary }.groupingBy { it.pkg }.eachCount()

    fun label(n: Int): String = when {
        n <= 0 -> ""
        n > 99 -> "99+"
        else -> n.toString()
    }
}

/** Pemeriksa pembaruan: tag rilis otomatis berbentuk "build-N"; N = versionCode APK. */
object Updates {
    fun buildOf(tag: String?): Int? =
        tag?.trim()?.removePrefix("build-")?.takeIf { tag.trim().startsWith("build-") }?.toIntOrNull()

    /** True bila rilis [tag] lebih baru dari versionCode terpasang. Tag di luar pola dianggap bukan pembaruan. */
    fun isNewer(tag: String?, currentCode: Int): Boolean = (buildOf(tag) ?: 0) > currentCode
}

/** Status tombol Pusat Kontrol. Nilai Settings.Global.getInt: 1 = hidup. */
object ToggleState {
    fun isOn(globalValue: Int): Boolean = globalValue == 1
}

/** Gestur geser di halaman home. */
object Gestures {
    enum class Swipe { NONE, DOWN, UP }

    const val THRESHOLD = 90f // piksel

    /** [totalDy] positif = geser ke bawah. */
    fun classify(totalDy: Float, threshold: Float = THRESHOLD): Swipe = when {
        totalDy >= threshold -> Swipe.DOWN
        totalDy <= -threshold -> Swipe.UP
        else -> Swipe.NONE
    }
}

/** Kecerahan layar sistem: nilai 0..255, minimal 1 agar layar tidak mati total. */
object Brightness {
    const val MAX = 255

    fun toFraction(value: Int): Float = value.coerceIn(1, MAX) / MAX.toFloat()

    fun fromFraction(f: Float): Int = Math.round(f.coerceIn(0f, 1f) * MAX).coerceIn(1, MAX)
}

enum class IconStyle(val label: String) {
    ORIGINAL("Asli"),
    THEMED("Tema");

    companion object {
        fun fromName(name: String?): IconStyle = entries.firstOrNull { it.name == name } ?: ORIGINAL
    }
}

/** Ikon bertema: abu-abu lalu diwarnai warna aksen. Matriks 4x5 (baris-demi-baris) untuk ColorMatrix. */
object IconTint {
    private const val BOOST = 1.4f

    fun matrix(accentArgb: Long): FloatArray {
        val r = ((accentArgb shr 16) and 0xFF) / 255f
        val g = ((accentArgb shr 8) and 0xFF) / 255f
        val b = (accentArgb and 0xFF) / 255f
        fun row(c: Float) = floatArrayOf(0.213f * c * BOOST, 0.715f * c * BOOST, 0.072f * c * BOOST, 0f, 0f)
        return row(r) + row(g) + row(b) + floatArrayOf(0f, 0f, 0f, 1f, 0f)
    }
}

data class Folder(val id: String, val name: String, val apps: List<String>)

/** [order]: urutan token di home; token = nama paket, atau "@id" untuk folder. */
data class HomeState(val order: List<String> = emptyList(), val folders: List<Folder> = emptyList())

object HomeLayout {
    const val PREFIX = "@"
    const val DEFAULT_NAME = "Folder"

    fun isFolder(token: String) = token.startsWith(PREFIX)
    fun folderId(token: String) = token.removePrefix(PREFIX)
    fun token(f: Folder) = PREFIX + f.id

    fun cleanName(name: String): String {
        val n = name.replace('|', ' ').replace(',', ' ').replace('\n', ' ').trim().take(20)
        return n.ifBlank { DEFAULT_NAME }
    }

    /** Folder yang masih berlaku: isi hanya aplikasi terpasang, folder kosong dibuang. */
    fun folders(installed: List<String>, s: HomeState): List<Folder> {
        val inst = installed.toSet()
        val taken = HashSet<String>()
        return s.folders.mapNotNull { f ->
            val apps = f.apps.filter { it in inst && taken.add(it) }
            if (apps.isEmpty()) null else f.copy(apps = apps)
        }
    }

    /** Urutan akhir isi home: aplikasi di dalam folder tidak muncul sendiri. */
    fun tokens(installed: List<String>, s: HomeState): List<String> {
        val inst = installed.toSet()
        val fs = folders(installed, s)
        val inFolder = fs.flatMap { it.apps }.toSet()
        val ids = fs.map { it.id }.toSet()
        val out = LinkedHashSet<String>()
        for (t in s.order) {
            if (isFolder(t)) {
                if (folderId(t) in ids) out.add(t)
            } else if (t in inst && t !in inFolder) out.add(t)
        }
        for (f in fs) out.add(token(f))
        for (p in installed) if (p !in inFolder) out.add(p)
        return out.toList()
    }

    fun move(installed: List<String>, s: HomeState, token: String, delta: Int): HomeState {
        val t = tokens(installed, s)
        val i = t.indexOf(token)
        if (i < 0) return s
        val j = (i + delta).coerceIn(0, t.lastIndex)
        if (i == j) return s.copy(order = t, folders = folders(installed, s))
        val m = t.toMutableList()
        m.removeAt(i)
        m.add(j, token)
        return s.copy(order = m, folders = folders(installed, s))
    }

    private fun nextId(fs: List<Folder>): String =
        "f" + ((fs.mapNotNull { it.id.removePrefix("f").toIntOrNull() }.maxOrNull() ?: 0) + 1)

    fun createFolder(installed: List<String>, s: HomeState, pkg: String): HomeState {
        val t = tokens(installed, s)
        val i = t.indexOf(pkg)
        if (i < 0) return s
        val fs = folders(installed, s)
        val f = Folder(nextId(fs), DEFAULT_NAME, listOf(pkg))
        val order = t.toMutableList()
        order[i] = token(f)
        return HomeState(order, fs + f)
    }

    fun addToFolder(installed: List<String>, s: HomeState, pkg: String, folderId: String): HomeState {
        val fs = folders(installed, s)
        if (fs.none { it.id == folderId } || fs.any { pkg in it.apps }) return s
        val order = tokens(installed, s).filter { it != pkg }
        return HomeState(order, fs.map { if (it.id == folderId) it.copy(apps = it.apps + pkg) else it })
    }

    fun removeFromFolder(installed: List<String>, s: HomeState, folderId: String, pkg: String): HomeState {
        val fs = folders(installed, s)
        val f = fs.firstOrNull { it.id == folderId } ?: return s
        if (pkg !in f.apps) return s
        val t = tokens(installed, s)
        val rest = f.apps - pkg
        val pos = t.indexOf(token(f))
        val order = t.toMutableList()
        if (rest.isEmpty()) {
            order[pos] = pkg
            return HomeState(order, fs.filter { it.id != folderId })
        }
        order.add(pos + 1, pkg)
        return HomeState(order, fs.map { if (it.id == folderId) it.copy(apps = rest) else it })
    }

    fun rename(s: HomeState, folderId: String, name: String): HomeState =
        s.copy(folders = s.folders.map { if (it.id == folderId) it.copy(name = cleanName(name)) else it })

    fun encodeOrder(s: HomeState): String = s.order.joinToString(",")

    fun encodeFolders(s: HomeState): String =
        s.folders.joinToString("\n") { "${it.id}|${cleanName(it.name)}|${it.apps.joinToString(",")}" }

    fun decode(order: String?, folders: String?): HomeState {
        val o = order.orEmpty().split(",").filter { it.isNotBlank() }
        val f = folders.orEmpty().split("\n").mapNotNull { line ->
            val p = line.split("|", limit = 3)
            if (p.size < 3 || p[0].isBlank()) null
            else Folder(p[0], cleanName(p[1]), p[2].split(",").filter { it.isNotBlank() })
        }
        return HomeState(o, f)
    }
}

/** Teks ringkas di bawah jam. Murni supaya mudah diuji. */
object Glance {
    fun greeting(hour: Int): String = when (hour) {
        in 4..10 -> "Selamat pagi"
        in 11..14 -> "Selamat siang"
        in 15..17 -> "Selamat sore"
        else -> "Selamat malam"
    }

    fun notifications(total: Int): String = when {
        total <= 0 -> "Tidak ada notifikasi"
        total == 1 -> "1 notifikasi"
        else -> "${Badges.label(total)} notifikasi"
    }

    /** -1 bila data baterai tidak tersedia. */
    fun batteryPercent(level: Int, scale: Int): Int =
        if (level < 0 || scale <= 0) -1 else (level * 100 / scale).coerceIn(0, 100)
}
