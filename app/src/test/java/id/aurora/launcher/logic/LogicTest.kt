package id.aurora.launcher.logic

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

private data class A(override val label: String, override val pkg: String = label.lowercase()) : AppRef

private fun apps(n: Int) = (1..n).map { A("App %02d".format(it)) }

class LogicTest {
    // ---- Paging ----
    @Test fun pageCount_noApps_onlyLibrary() = assertEquals(1, Paging.pageCount(0))
    @Test fun pageCount_oneFullPage() = assertEquals(2, Paging.pageCount(24))
    @Test fun pageCount_oneOverflow() = assertEquals(3, Paging.pageCount(25))
    @Test fun pageCount_badPerPage() = assertEquals(1, Paging.pageCount(10, 0))

    @Test fun homePages_sizes() {
        val pages = Paging.homePages(apps(50))
        assertEquals(listOf(24, 24, 2), pages.map { it.size })
    }

    @Test fun homePages_matchesPageCount() {
        for (n in listOf(0, 1, 23, 24, 25, 48, 49, 100)) {
            assertEquals(Paging.pageCount(n), Paging.homePages(apps(n)).size + 1, "n=$n")
        }
    }

    @Test fun clampPage_bounds() {
        assertEquals(0, Paging.clampPage(-3, 4))
        assertEquals(3, Paging.clampPage(9, 4))
        assertEquals(0, Paging.clampPage(5, 0))
    }

    // ---- Search ----
    private val sample = listOf(A("Kamera"), A("Kalkulator"), A("Google Maps"), A("Peta Kamera Lama"), A("WhatsApp"))

    @Test fun search_emptyQuery_noResults() {
        assertTrue(Search.filter(sample, "").isEmpty())
        assertTrue(Search.filter(sample, "   ").isEmpty())
    }

    @Test fun search_prefixBeforeContains() {
        val r = Search.filter(sample, "kam").map { it.label }
        assertEquals(listOf("Kamera", "Peta Kamera Lama"), r)
    }

    @Test fun search_exactFirst() {
        val r = Search.filter(listOf(A("Mapsku"), A("Maps")), "maps").map { it.label }
        assertEquals(listOf("Maps", "Mapsku"), r)
    }

    @Test fun search_wordPrefix() {
        assertEquals(listOf("Google Maps"), Search.filter(sample, "maps").map { it.label })
    }

    @Test fun search_caseInsensitive() {
        assertEquals(listOf("WhatsApp"), Search.filter(sample, "WHATS").map { it.label })
    }

    @Test fun search_noMatch() = assertTrue(Search.filter(sample, "zzz").isEmpty())

    // ---- Dock ----
    @Test fun dock_preferredOrderKept() {
        val list = listOf(A("A", "a"), A("B", "b"), A("C", "c"), A("D", "d"), A("E", "e"))
        assertEquals(listOf("c", "a", "b", "d"), Dock.pick(list, listOf("c", "a"), 4).map { it.pkg })
    }

    @Test fun dock_fillsRemainder() {
        val list = listOf(A("A", "a"), A("B", "b"), A("C", "c"))
        assertEquals(listOf("b", "a", "c"), Dock.pick(list, listOf("b"), 3).map { it.pkg })
    }

    @Test fun dock_missingPreferredIgnored() {
        val list = listOf(A("A", "a"), A("B", "b"))
        assertEquals(listOf("a", "b"), Dock.pick(list, listOf("zzz"), 4).map { it.pkg })
    }

    @Test fun dock_noDuplicates() {
        val list = listOf(A("A", "a"), A("B", "b"))
        assertEquals(listOf("a", "b"), Dock.pick(list, listOf("a", "a"), 2).map { it.pkg })
    }

    @Test fun dock_sizeZero() = assertTrue(Dock.pick(apps(5), emptyList(), 0).isEmpty())

    // ---- Settings / tema ----
    @Test fun settings_sanitizeClamps() {
        val s = AuroraSettings(accentIndex = 99, blur = 500).sanitized()
        assertEquals(Accents.COLORS.lastIndex, s.accentIndex)
        assertEquals(100, s.blur)
        assertEquals(0, AuroraSettings(accentIndex = -4, blur = -1).sanitized().accentIndex)
        assertEquals(0, AuroraSettings(blur = -1).sanitized().blur)
    }

    @Test fun theme_fromNameFallsBackToAuto() {
        assertEquals(ThemeMode.AUTO, ThemeMode.fromName(null))
        assertEquals(ThemeMode.AUTO, ThemeMode.fromName("RUSAK"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromName("DARK"))
    }

    @Test fun theme_isDark() {
        assertTrue(ThemeMode.DARK.isDark(false))
        assertTrue(!ThemeMode.LIGHT.isDark(true))
        assertTrue(ThemeMode.AUTO.isDark(true))
        assertTrue(!ThemeMode.AUTO.isDark(false))
    }

    @Test fun glassAlpha_rangeAndMonotonic() {
        var prev = -1f
        for (b in 0..100 step 10) {
            val a = glassAlpha(b, true)
            assertTrue(a in 0.08f..0.30001f, "alpha=$a")
            assertTrue(a >= prev)
            prev = a
        }
        assertTrue(glassAlpha(50, false) > glassAlpha(50, true))
        assertTrue(glassAlpha(100, false) <= 1f)
    }

    @Test fun accents_sixColors() = assertEquals(6, Accents.COLORS.size)

    // ---- GridMetrics ----
    @Test fun metrics_iconSizeClamped() {
        assertEquals(60f, GridMetrics.iconSize(200f))
        assertEquals(40f, GridMetrics.iconSize(10f))
        assertEquals(50f, GridMetrics.iconSize(78f))
    }

    @Test fun metrics_sixRowsAlwaysFitWhenLabelsShown() {
        // Bila label tampil, ikon + label tidak boleh melebihi slot.
        for (slot in 60..140) {
            val h = slot.toFloat()
            if (GridMetrics.labelsFit(h)) {
                assertTrue(GridMetrics.iconSize(h) + GridMetrics.LABEL_BLOCK <= h + 0.001f, "slot=$slot")
            } else {
                assertTrue(GridMetrics.iconSize(h) + 8f <= h + 0.001f || h < 48f, "slot=$slot")
            }
        }
    }

    @Test fun metrics_labelsHiddenOnTightSlots() {
        assertTrue(!GridMetrics.labelsFit(60f))
        assertTrue(GridMetrics.labelsFit(90f))
    }

    @Test fun metrics_clockShrinksOnShortScreens() {
        assertEquals(56f, GridMetrics.clockSize(740f))
        assertEquals(72f, GridMetrics.clockSize(915f))
    }

    // ---- Background / Effects / Ikon ----
    @Test fun background_fromNameFallsBackToAurora() {
        assertEquals(BackgroundMode.AURORA, BackgroundMode.fromName(null))
        assertEquals(BackgroundMode.AURORA, BackgroundMode.fromName("??"))
        assertEquals(BackgroundMode.WALLPAPER, BackgroundMode.fromName("WALLPAPER"))
    }

    @Test fun settings_defaultBackgroundIsAurora() = assertEquals(BackgroundMode.AURORA, AuroraSettings().background)

    @Test fun effects_blurOnlyOnAndroid12Plus() {
        assertEquals(24f, Effects.overlayBlurRadius(true, 31))
        assertEquals(24f, Effects.overlayBlurRadius(true, 35))
        assertEquals(0f, Effects.overlayBlurRadius(true, 30))
        assertEquals(0f, Effects.overlayBlurRadius(false, 35))
    }

    @Test fun effects_panelMoreOpaqueWithoutBlur() {
        assertTrue(Effects.panelAlpha(30) > Effects.panelAlpha(31))
        assertTrue(Effects.panelAlpha(29) <= 1f)
    }

    @Test fun effects_pageTransformBounds() {
        assertEquals(1f, Effects.pageAlpha(0f))
        assertEquals(1f, Effects.pageScale(0f))
        assertEquals(0.4f, Effects.pageAlpha(1f), 0.0001f)
        assertEquals(0.4f, Effects.pageAlpha(-1f), 0.0001f)
        assertEquals(0.4f, Effects.pageAlpha(5f), 0.0001f)
        assertEquals(0.9f, Effects.pageScale(-1f), 0.0001f)
        // simetris & menurun saat menjauh
        assertTrue(Effects.pageAlpha(0.3f) > Effects.pageAlpha(0.6f))
        assertEquals(Effects.pageAlpha(0.4f), Effects.pageAlpha(-0.4f))
    }

    @Test fun effects_wallpaperScrimSane() {
        assertTrue(Effects.wallpaperScrim(true) in 0f..0.5f)
        assertTrue(Effects.wallpaperScrim(true) > Effects.wallpaperScrim(false))
    }

    @Test fun icons_allPathsLookValid() {
        assertEquals(8, IconPaths.ALL.size)
        for ((name, d) in IconPaths.ALL) {
            assertTrue(d.startsWith("M"), "$name harus diawali M")
            assertTrue(d.trimEnd().endsWith("z") || d.trimEnd().endsWith("Z"), "$name harus ditutup")
            assertTrue(d.all { it.isDigit() || it in "MmLlHhVvCcSsQqTtAaZz .,-" }, "$name berisi karakter aneh")
        }
    }

    // ---- Grid size ----
    @Test fun grid_perPage() {
        assertEquals(20, GridSize.G4X5.perPage)
        assertEquals(24, GridSize.G4X6.perPage)
        assertEquals(30, GridSize.G5X6.perPage)
    }

    @Test fun grid_fromNameFallsBack() {
        assertEquals(GridSize.G4X6, GridSize.fromName(null))
        assertEquals(GridSize.G4X6, GridSize.fromName("RUSAK"))
        assertEquals(GridSize.G5X6, GridSize.fromName("G5X6"))
    }

    @Test fun grid_pagesChangeWithSize() {
        val a = apps(50)
        assertEquals(3, Paging.homePages(a, GridSize.G4X5.perPage).size)
        assertEquals(3, Paging.homePages(a, GridSize.G4X6.perPage).size)
        assertEquals(2, Paging.homePages(a, GridSize.G5X6.perPage).size)
        assertEquals(5, Paging.totalPages(50, GridSize.G4X5.perPage)) // widget + 3 home + library
        assertEquals(4, Paging.totalPages(50, GridSize.G5X6.perPage)) // widget + 2 home + library
    }

    @Test fun metrics_iconNeverWiderThanSlot() {
        // 5 kolom di layar 360dp: slot lebar sekitar 69dp
        assertTrue(GridMetrics.iconSize(100f, 69f) <= 69f - 12f + 0.001f)
        assertEquals(60f, GridMetrics.iconSize(100f, 100f))
        assertTrue(GridMetrics.iconSize(100f, 10f) >= GridMetrics.MIN_ICON)
    }

    @Test fun metrics_labelWidthBounds() {
        assertEquals(68f, GridMetrics.labelWidth(200f))
        assertEquals(40f, GridMetrics.labelWidth(10f))
        assertEquals(62f, GridMetrics.labelWidth(70f))
    }

    // ---- Halaman widget ----
    @Test fun pages_kinds() {
        assertEquals(Paging.Kind.WIDGETS, Paging.kind(0, 3))
        assertEquals(Paging.Kind.HOME, Paging.kind(1, 3))
        assertEquals(Paging.Kind.HOME, Paging.kind(3, 3))
        assertEquals(Paging.Kind.LIBRARY, Paging.kind(4, 3))
        assertEquals(Paging.Kind.LIBRARY, Paging.kind(1, 0)) // belum ada aplikasi
    }

    @Test fun pages_homeIndexAndTotal() {
        assertEquals(0, Paging.homeIndex(1))
        assertEquals(2, Paging.homeIndex(3))
        assertEquals(Paging.pageCount(24) + 1, Paging.totalPages(24, 24)) // widget + home + library = 3
        assertEquals(2, Paging.totalPages(0, 24)) // widget + library
    }

    // ---- Widget ids ----
    @Test fun widgetIds_roundTrip() {
        val ids = listOf(3, 7, 12)
        assertEquals(ids, WidgetIds.decode(WidgetIds.encode(ids)))
        assertEquals("", WidgetIds.encode(emptyList()))
    }

    @Test fun widgetIds_decodeIsForgiving() {
        assertEquals(emptyList(), WidgetIds.decode(null))
        assertEquals(emptyList(), WidgetIds.decode(""))
        assertEquals(listOf(1, 2), WidgetIds.decode(" 1, x ,2,,2"))
    }

    @Test fun widgetIds_addRemove() {
        assertEquals(listOf(1, 2), WidgetIds.add(listOf(1), 2))
        assertEquals(listOf(1), WidgetIds.add(listOf(1), 1))
        assertEquals(listOf(1), WidgetIds.remove(listOf(1, 2), 2))
        assertEquals(listOf(1), WidgetIds.remove(listOf(1), 99))
    }

    // ---- Badge ----
    @Test fun badges_countPerApp() {
        val m = Badges.count(
            listOf(
                NotifInfo("wa", false, false), NotifInfo("wa", false, false), NotifInfo("wa", false, true),
                NotifInfo("spotify", true, false), NotifInfo("gmail", false, false),
            ),
        )
        assertEquals(mapOf("wa" to 2, "gmail" to 1), m)
    }

    @Test fun badges_emptyList() = assertTrue(Badges.count(emptyList()).isEmpty())

    @Test fun badges_label() {
        assertEquals("", Badges.label(0))
        assertEquals("", Badges.label(-3))
        assertEquals("7", Badges.label(7))
        assertEquals("99", Badges.label(99))
        assertEquals("99+", Badges.label(100))
    }

    @Test fun settings_defaultGridIs4x6() = assertEquals(GridSize.G4X6, AuroraSettings().grid)

    @Test fun updates_buildOf() {
        assertEquals(12, Updates.buildOf("build-12"))
        assertEquals(12, Updates.buildOf(" build-12 "))
        assertEquals(null, Updates.buildOf("v0.3.0"))
        assertEquals(null, Updates.buildOf("build-x"))
        assertEquals(null, Updates.buildOf(null))
    }

    @Test fun updates_isNewer() {
        assertTrue(Updates.isNewer("build-9", 8))
        assertFalse(Updates.isNewer("build-8", 8))
        assertFalse(Updates.isNewer("build-7", 8))
        assertFalse(Updates.isNewer("v1.0.0", 8))
        assertFalse(Updates.isNewer(null, 8))
    }

    @Test fun toggle_isOn() {
        assertTrue(ToggleState.isOn(1))
        assertFalse(ToggleState.isOn(0))
        assertFalse(ToggleState.isOn(2))
    }

    @Test fun gestures_classify() {
        assertEquals(Gestures.Swipe.DOWN, Gestures.classify(120f))
        assertEquals(Gestures.Swipe.UP, Gestures.classify(-120f))
        assertEquals(Gestures.Swipe.NONE, Gestures.classify(40f))
        assertEquals(Gestures.Swipe.NONE, Gestures.classify(-89f))
        assertEquals(Gestures.Swipe.DOWN, Gestures.classify(90f))
    }

    @Test fun brightness_conversion() {
        assertEquals(1, Brightness.fromFraction(0f))
        assertEquals(255, Brightness.fromFraction(1f))
        assertEquals(128, Brightness.fromFraction(0.5f))
        assertEquals(1f, Brightness.toFraction(255))
        assertTrue(Brightness.toFraction(0) > 0f)
        assertEquals(1f, Brightness.toFraction(999))
    }

    @Test fun settings_gesturesOnByDefault() = assertTrue(AuroraSettings().gestures)

    private val inst = listOf("a", "b", "c", "d")

    @Test fun home_defaultIsInstalledOrder() = assertEquals(inst, HomeLayout.tokens(inst, HomeState()))

    @Test fun home_moveBy() {
        val s = HomeLayout.move(inst, HomeState(), "c", -1)
        assertEquals(listOf("a", "c", "b", "d"), HomeLayout.tokens(inst, s))
        val s2 = HomeLayout.move(inst, s, "a", -5)
        assertEquals(listOf("a", "c", "b", "d"), HomeLayout.tokens(inst, s2))
        val s3 = HomeLayout.move(inst, s, "a", 9)
        assertEquals(listOf("c", "b", "d", "a"), HomeLayout.tokens(inst, s3))
    }

    @Test fun home_newAppsAppendAtEnd() {
        val s = HomeLayout.move(inst, HomeState(), "d", -3)
        assertEquals(listOf("d", "a", "b", "c", "e"), HomeLayout.tokens(inst + "e", s))
    }

    @Test fun home_uninstalledAppsDropOut() {
        val s = HomeLayout.move(inst, HomeState(), "d", -3)
        assertEquals(listOf("d", "a", "c"), HomeLayout.tokens(listOf("a", "c", "d"), s))
    }

    @Test fun home_createFolderTakesAppPosition() {
        val s = HomeLayout.createFolder(inst, HomeState(), "b")
        assertEquals(listOf("a", "@f1", "c", "d"), HomeLayout.tokens(inst, s))
        assertEquals(listOf("b"), HomeLayout.folders(inst, s).single().apps)
    }

    @Test fun home_addAndRemoveFromFolder() {
        var s = HomeLayout.createFolder(inst, HomeState(), "b")
        s = HomeLayout.addToFolder(inst, s, "d", "f1")
        assertEquals(listOf("a", "@f1", "c"), HomeLayout.tokens(inst, s))
        assertEquals(listOf("b", "d"), HomeLayout.folders(inst, s).single().apps)
        s = HomeLayout.removeFromFolder(inst, s, "f1", "b")
        assertEquals(listOf("a", "@f1", "b", "c"), HomeLayout.tokens(inst, s))
        s = HomeLayout.removeFromFolder(inst, s, "f1", "d")
        assertEquals(inst, HomeLayout.tokens(inst, s).sorted())
        assertTrue(HomeLayout.folders(inst, s).isEmpty())
        assertTrue(HomeLayout.tokens(inst, s).none { HomeLayout.isFolder(it) })
    }

    @Test fun home_folderWithUninstalledAppsShrinksOrVanishes() {
        var s = HomeLayout.createFolder(inst, HomeState(), "b")
        s = HomeLayout.addToFolder(inst, s, "c", "f1")
        assertEquals(listOf("c"), HomeLayout.folders(listOf("a", "c"), s).single().apps)
        assertTrue(HomeLayout.folders(listOf("a"), s).isEmpty())
    }

    @Test fun home_cannotAddToTwoFolders() {
        var s = HomeLayout.createFolder(inst, HomeState(), "a")
        s = HomeLayout.createFolder(inst, s, "b")
        val before = s
        s = HomeLayout.addToFolder(inst, s, "a", "f2")
        assertEquals(before, s)
    }

    @Test fun home_folderIdsDoNotClash() {
        var s = HomeLayout.createFolder(inst, HomeState(), "a")
        s = HomeLayout.createFolder(inst, s, "b")
        assertEquals(listOf("f1", "f2"), HomeLayout.folders(inst, s).map { it.id })
    }

    @Test fun home_renameSanitizes() {
        var s = HomeLayout.createFolder(inst, HomeState(), "a")
        s = HomeLayout.rename(s, "f1", "  Game|Seru, ya  ")
        assertEquals("Game Seru  ya", HomeLayout.folders(inst, s).single().name)
        s = HomeLayout.rename(s, "f1", "   ")
        assertEquals("Folder", HomeLayout.folders(inst, s).single().name)
    }

    @Test fun home_encodeDecodeRoundTrip() {
        var s = HomeLayout.createFolder(inst, HomeState(), "b")
        s = HomeLayout.addToFolder(inst, s, "d", "f1")
        s = HomeLayout.rename(s, "f1", "Game")
        val back = HomeLayout.decode(HomeLayout.encodeOrder(s), HomeLayout.encodeFolders(s))
        assertEquals(HomeLayout.tokens(inst, s), HomeLayout.tokens(inst, back))
        assertEquals(HomeLayout.folders(inst, s), HomeLayout.folders(inst, back))
    }

    @Test fun home_decodeIsForgiving() {
        val s = HomeLayout.decode(null, "rusak\n|x|y")
        assertTrue(s.order.isEmpty() && s.folders.isEmpty())
    }

    @Test fun iconTint_matrixShape() {
        val m = IconTint.matrix(0xFF0A84FFL)
        assertEquals(20, m.size)
        assertEquals(listOf(0f, 0f, 0f, 1f, 0f), m.slice(15..19))
        assertTrue(m[10] > m[0]) // biru lebih kuat dari merah
    }

    @Test fun iconStyle_fromName() {
        assertEquals(IconStyle.THEMED, IconStyle.fromName("THEMED"))
        assertEquals(IconStyle.ORIGINAL, IconStyle.fromName("x"))
        assertEquals(IconStyle.ORIGINAL, AuroraSettings().iconStyle)
    }

    @Test fun glance_greeting() {
        assertEquals("Selamat pagi", Glance.greeting(4))
        assertEquals("Selamat pagi", Glance.greeting(10))
        assertEquals("Selamat siang", Glance.greeting(12))
        assertEquals("Selamat sore", Glance.greeting(17))
        assertEquals("Selamat malam", Glance.greeting(18))
        assertEquals("Selamat malam", Glance.greeting(0))
        assertEquals("Selamat malam", Glance.greeting(3))
    }

    @Test fun glance_notifications() {
        assertEquals("Tidak ada notifikasi", Glance.notifications(0))
        assertEquals("1 notifikasi", Glance.notifications(1))
        assertEquals("12 notifikasi", Glance.notifications(12))
        assertEquals("99+ notifikasi", Glance.notifications(240))
    }

    @Test fun glance_battery() {
        assertEquals(87, Glance.batteryPercent(87, 100))
        assertEquals(50, Glance.batteryPercent(2500, 5000))
        assertEquals(-1, Glance.batteryPercent(-1, 100))
        assertEquals(-1, Glance.batteryPercent(50, 0))
        assertEquals(100, Glance.batteryPercent(120, 100))
    }

    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int) =
        java.time.ZonedDateTime.of(y, mo, d, h, mi, 0, 0, java.time.ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test fun sunPos_solsticeNoonUtc() {
        val s = SunPos.subsolar(ms(2026, 12, 21, 12, 0))
        assertEquals(-23.4, s.lat, 0.3)
        assertEquals(0.0, s.lon, 1.5)
    }

    @Test fun sunPos_equinoxHasZeroLatitude() {
        val s = SunPos.subsolar(ms(2026, 3, 20, 14, 46))
        assertEquals(0.0, s.lat, 0.8)
        assertEquals(-41.0, s.lon, 2.0) // 14.77 jam UTC: matahari 41 derajat di barat Greenwich
    }

    @Test fun sunPos_movesWestFifteenDegreesPerHour() {
        val a = SunPos.subsolar(ms(2026, 6, 1, 6, 0)).lon
        val b = SunPos.subsolar(ms(2026, 6, 1, 7, 0)).lon
        assertEquals(-15.0, b - a, 0.2)
        assertTrue(SunPos.subsolar(ms(2026, 6, 1, 0, 0)).lon in -180.0..180.0)
    }

    @Test fun sunPos_indonesiaNoonIsAround0500Utc() {
        // Tengah hari WIB (UTC+7) = 05.00 UTC: matahari tepat di atas bujur 105 derajat timur.
        assertEquals(105.0, SunPos.subsolar(ms(2026, 12, 21, 5, 0)).lon, 2.0)
    }

    @Test fun ortho_centerAndLimb() {
        val m = Ortho.rotation(118.0, -2.0)
        fun p(lon: Double, lat: Double): DoubleArray {
            val v = Ortho.vec(lon, lat)
            return doubleArrayOf(
                m[0] * v[0] + m[1] * v[1] + m[2] * v[2],
                m[3] * v[0] + m[4] * v[1] + m[5] * v[2],
                m[6] * v[0] + m[7] * v[1] + m[8] * v[2],
            )
        }
        val c = p(118.0, -2.0)
        assertEquals(0.0, c[0], 1e-9); assertEquals(0.0, c[1], 1e-9); assertEquals(1.0, c[2], 1e-9)
        val east = p(208.0, -2.0) // 90 derajat di timur: tepi kanan
        assertEquals(1.0, east[0], 1e-3); assertEquals(0.0, east[2], 5e-3)
        assertTrue(p(118.0, 80.0)[1] > 0.9) // utara di atas
        assertTrue(p(298.0, 2.0)[2] < -0.99) // sisi seberang tersembunyi
    }

    private fun toRing(vararg ll: Pair<Double, Double>): FloatArray {
        val out = FloatArray(ll.size * 3)
        ll.forEachIndexed { i, (lo, la) ->
            val v = Ortho.vec(lo, la)
            out[i * 3] = v[0].toFloat(); out[i * 3 + 1] = v[1].toFloat(); out[i * 3 + 2] = v[2].toFloat()
        }
        return out
    }

    @Test fun ortho_visibleRingKeepsItsPoints() {
        val m = Ortho.rotation(0.0, 0.0)
        val pr = Ortho.Projector()
        val n = pr.ring(toRing(-10.0 to -10.0, -10.0 to 10.0, 10.0 to 10.0, 10.0 to -10.0), m)
        assertEquals(4, n)
    }

    @Test fun ortho_hiddenRingIsDropped() {
        val m = Ortho.rotation(0.0, 0.0)
        assertEquals(0, Ortho.Projector().ring(toRing(170.0 to -10.0, 170.0 to 10.0, -170.0 to 10.0, -170.0 to -10.0), m))
    }

    @Test fun ortho_partialRingStaysInsideDisc() {
        val m = Ortho.rotation(0.0, 0.0)
        val pr = Ortho.Projector()
        val n = pr.ring(toRing(60.0 to -20.0, 60.0 to 20.0, 120.0 to 20.0, 120.0 to -20.0), m)
        assertTrue(n > 4)
        for (i in 0 until n) {
            val x = pr.out.a[i * 2]; val y = pr.out.a[i * 2 + 1]
            assertTrue(Math.hypot(x.toDouble(), y.toDouble()) <= 1.0001, "titik di luar disk: $x,$y")
        }
    }

    @Test fun ortho_circleStartsAtRequestedRadius() {
        val c = Ortho.vec(30.0, 10.0)
        val ring = Ortho.circle(30.0, 10.0, 84.0, 24)
        for (i in 0 until 24) {
            val p = doubleArrayOf(ring[i * 3].toDouble(), ring[i * 3 + 1].toDouble(), ring[i * 3 + 2].toDouble())
            assertEquals(Math.toRadians(84.0), Ortho.angleBetween(c, p), 1e-4)
        }
    }

    @Test fun ortho_nightCircleCoversHalfDiscWhenTerminatorCrossesView() {
        // Antisolar di sisi kiri jauh: hanya sebagian disk yang gelap, tepi dalam disk, bukan seluruhnya.
        val m = Ortho.rotation(0.0, 0.0)
        val pr = Ortho.Projector()
        val n = pr.ring(Ortho.circle(-80.0, 0.0, 90.0), m)
        assertTrue(n > 10)
        var minX = 1f; var maxX = -1f
        for (i in 0 until n) { val x = pr.out.a[i * 2]; if (x < minX) minX = x; if (x > maxX) maxX = x }
        assertTrue(minX < -0.99f)
        assertTrue(maxX > 0.1f && maxX < 0.5f) // batas malam sekitar x = sin(10 derajat)
    }

    @Test fun world_assetParsesAndLooksLikeEarth() {
        val f = java.io.File("src/main/res/raw/world_land.bin")
        if (!f.exists()) return // dijalankan dari folder lain
        val rings = WorldLand.parse(f.readBytes())
        assertTrue(rings.size in 100..200, "jumlah cincin ${rings.size}")
        val pts = rings.sumOf { it.size / 3 }
        assertTrue(pts in 3000..20000, "jumlah titik $pts")
        for (r in rings) for (i in 0 until r.size / 3) {
            val len = Math.sqrt((r[i * 3] * r[i * 3] + r[i * 3 + 1] * r[i * 3 + 1] + r[i * 3 + 2] * r[i * 3 + 2]).toDouble())
            assertEquals(1.0, len, 1e-3)
        }
        // Pusat tampilan Indonesia harus berisi daratan di dekat Jawa: ada titik cincin dalam 15 derajat dari (110E, 7S).
        val java = Ortho.vec(110.0, -7.0)
        val near = rings.any { r ->
            (0 until r.size / 3).any { i ->
                Ortho.angleBetween(java, doubleArrayOf(r[i * 3].toDouble(), r[i * 3 + 1].toDouble(), r[i * 3 + 2].toDouble())) < Math.toRadians(5.0)
            }
        }
        assertTrue(near)
    }

    @Test fun zone_choices() {
        assertEquals(7, ZoneChoice.WIB.offsetHours)
        assertEquals(8, ZoneChoice.WITA.offsetHours)
        assertEquals(9, ZoneChoice.WIT.offsetHours)
        assertEquals(null, ZoneChoice.AUTO.offsetHours)
        assertEquals(ZoneChoice.WITA, ZoneChoice.fromName("WITA"))
        assertEquals(ZoneChoice.AUTO, ZoneChoice.fromName("x"))
    }

    @Test fun settings_earthDefaults() {
        assertTrue(AuroraSettings().earthSpin)
        assertEquals(ZoneChoice.AUTO, AuroraSettings().zone)
        assertEquals(BackgroundMode.EARTH, BackgroundMode.fromName("EARTH"))
    }
}
