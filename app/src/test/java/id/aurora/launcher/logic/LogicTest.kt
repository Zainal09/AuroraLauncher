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

    @Test fun sun_anglesAtKeyHours() {
        assertEquals(0.0, SunSky.angle(6.0), 1e-9)
        assertEquals(Math.PI / 2, SunSky.angle(12.0), 1e-9)
        assertEquals(Math.PI, SunSky.angle(18.0), 1e-9)
        assertEquals(1.0, SunSky.elevation(12.0), 1e-9)
        assertEquals(-1.0, SunSky.elevation(0.0), 1e-9)
    }

    @Test fun sun_elevationSymmetricAroundNoon() =
        assertEquals(SunSky.elevation(9.0), SunSky.elevation(15.0), 1e-9)

    @Test fun sun_positionNoonTopLeftRight() {
        val (x12, y12) = SunSky.position(12.0, 500f, 2000f, 400f, 1500f)
        assertEquals(500f, x12, 0.01f)
        assertEquals(500f, y12, 0.01f)
        val (x6, y6) = SunSky.position(6.0, 500f, 2000f, 400f, 1500f)
        assertEquals(100f, x6, 0.01f)
        assertEquals(2000f, y6, 0.01f)
        val (x18, _) = SunSky.position(18.0, 500f, 2000f, 400f, 1500f)
        assertEquals(900f, x18, 0.01f)
        val (_, y0) = SunSky.position(0.0, 500f, 2000f, 400f, 1500f)
        assertTrue(y0 > 2000f) // tengah malam di bawah bumi
    }

    @Test fun sun_nightAndGlow() {
        assertEquals(0f, SunSky.night(12.0))
        assertEquals(1f, SunSky.night(0.0))
        assertEquals(1f, SunSky.night(3.0))
        assertTrue(SunSky.night(6.0) in 0.1f..0.9f)
        assertEquals(1f, SunSky.glow(12.0))
        assertEquals(0f, SunSky.glow(0.0))
    }

    @Test fun sun_twilightPeaksNearHorizon() {
        assertTrue(SunSky.twilight(6.2) > 0.8f)
        assertTrue(SunSky.twilight(17.8) > 0.8f)
        assertEquals(0f, SunSky.twilight(12.0))
        assertEquals(0f, SunSky.twilight(0.0))
    }

    @Test fun sky_matchesKeyframesAndWraps() {
        assertEquals(0xFF2F7FE8.toInt(), SunSky.skyTop(12.0))
        assertEquals(0xFF9CCBFF.toInt(), SunSky.skyHorizon(12.0))
        assertEquals(SunSky.skyTop(0.0), SunSky.skyTop(24.0))
        assertEquals(SunSky.skyTop(1.0), SunSky.skyTop(25.0))
        val mid = SunSky.skyTop(10.0) // di antara 08:00 dan 12:00
        assertTrue(mid != SunSky.skyTop(8.0) && mid != SunSky.skyTop(12.0))
    }

    @Test fun sky_nightDarkerThanDay() {
        fun lum(c: Int) = ((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF)
        assertTrue(lum(SunSky.skyTop(0.0)) < lum(SunSky.skyTop(12.0)))
        assertTrue(lum(SunSky.skyHorizon(6.5)) > lum(SunSky.skyHorizon(2.0)))
    }

    @Test fun sky_lerpColorEndsAndMid() {
        assertEquals(0xFF000000.toInt(), SunSky.lerpColor(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0f))
        assertEquals(0xFFFFFFFF.toInt(), SunSky.lerpColor(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 1f))
        assertEquals(0xFF808080.toInt(), SunSky.lerpColor(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0.5f))
    }

    @Test fun sun_colorWarmLowWhiteHigh() {
        val low = SunSky.sunColor(6.0)
        val high = SunSky.sunColor(12.0)
        assertTrue((low and 0xFF) < (high and 0xFF)) // biru lebih sedikit saat rendah
    }

    @Test fun earthView_declinationRange() {
        assertEquals(-23.44, EarthView.declination(356), 0.3)   // sekitar 22 Des
        assertEquals(23.44, EarthView.declination(172), 0.3)    // sekitar 21 Jun
        assertEquals(0.0, EarthView.declination(80), 1.0)       // sekitar ekuinoks Maret
    }

    @Test fun earthView_basisIsOrthonormalAndLitAtDeclination() {
        for (d in listOf(-23.44, 0.0, 15.0, 23.44)) {
            val b = EarthView.basis(d)
            assertEquals(1.0, EarthView.dot(b.y, b.y), 1e-9)
            assertEquals(1.0, EarthView.dot(b.e, b.e), 1e-9)
            assertEquals(1.0, EarthView.dot(b.f, b.f), 1e-9)
            assertEquals(0.0, EarthView.dot(b.y, b.e), 1e-9)
            assertEquals(0.0, EarthView.dot(b.y, b.f), 1e-9)
            assertEquals(Math.sin(Math.toRadians(d)), EarthView.dot(EarthView.LIGHT, b.y), 1e-6)
            assertTrue(b.y[1] > 0.5) // utara tetap menghadap ke atas
        }
    }

    @Test fun earthView_subSolarLongitude() {
        assertEquals(105.0, EarthView.subSolarLongitude(12.0, 7.0), 1e-9)   // WIB, tengah hari
        assertEquals(195.0 - 360.0, EarthView.subSolarLongitude(6.0, 7.0) , 1e-9) // 6 pagi: matahari 90 derajat di timur
        assertEquals(15.0, EarthView.subSolarLongitude(12.0, 7.0) - EarthView.subSolarLongitude(13.0, 7.0), 1e-9)
        assertTrue(EarthView.subSolarLongitude(0.0, 12.0) in -180.0..180.0)
    }

    @Test fun earth_textureHasLandAndSea() {
        val tex = EarthMap.buildTexture(256, 128)
        val frac = tex.land.count { it > 0.5f } / tex.land.size.toFloat()
        assertTrue(frac in 0.2f..0.45f, "fraksi daratan $frac")
        // Pulau Jawa (107E, 7S) darat; Samudra Pasifik tengah (-150, 0) laut.
        fun at(lon: Float, lat: Float) = tex.land[((90f - lat) / 180f * 128).toInt() * 256 + ((lon + 180f) / 360f * 256).toInt()]
        assertTrue(at(110f, -7.4f) > 0.5f || at(105f, 23f) > 0.5f)
        assertTrue(at(-150f, 0f) < 0.5f)
        assertTrue(at(15f, 20f) > 0.5f) // Sahara
        assertTrue(at(-40f, -35f) < 0.5f) // Atlantik selatan
    }

    @Test fun earth_citiesOnlyOnLand() {
        val tex = EarthMap.buildTexture(256, 128)
        for (i in tex.lights.indices) if (tex.lights[i] > 0f) assertTrue(tex.land[i] > 0.5f)
        assertTrue(tex.lights.any { it > 0.1f })
    }

    @Test fun earth_shadeShapeAndDayNight() {
        val tex = EarthMap.buildTexture(256, 128)
        val n = 96
        val px = EarthMap.shade(tex, n, 12.0, 7.0, 355)
        assertEquals(n * n, px.size)
        assertEquals(255, px[n / 2 * n + n / 2] ushr 24)
        assertEquals(0, px[0] ushr 24)
        fun lum(c: Int) = ((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF)
        // Cahaya datang dari kanan: sisi kanan lebih terang daripada sisi kiri.
        var left = 0L; var right = 0L
        for (j in 0 until n) for (i in 0 until n) {
            val c = px[j * n + i]
            if (c ushr 24 < 200) continue
            if (i < n / 2) left += lum(c) else right += lum(c)
        }
        assertTrue(right > left * 2, "kanan $right kiri $left")
    }

    @Test fun earth_rotatesWithTime() {
        val tex = EarthMap.buildTexture(256, 128)
        val a = EarthMap.shade(tex, 64, 12.0, 7.0, 355)
        val b = EarthMap.shade(tex, 64, 18.0, 7.0, 355)
        assertTrue(!a.contentEquals(b))
        assertTrue(a.contentEquals(EarthMap.shade(tex, 64, 12.0, 7.0, 355)))
    }
}
