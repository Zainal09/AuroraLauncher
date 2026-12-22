package id.aurora.launcher

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import id.aurora.launcher.logic.AppRef
import id.aurora.launcher.logic.AuroraSettings
import id.aurora.launcher.logic.BackgroundMode
import id.aurora.launcher.logic.ZoneChoice
import id.aurora.launcher.logic.GridSize
import id.aurora.launcher.logic.HomeLayout
import id.aurora.launcher.logic.HomeState
import id.aurora.launcher.logic.IconStyle
import id.aurora.launcher.logic.ThemeMode
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppItem(
    override val label: String,
    override val pkg: String,
    val icon: ImageBitmap,
) : AppRef

suspend fun loadApps(ctx: Context): List<AppItem> = withContext(Dispatchers.Default) {
    val pm = ctx.packageManager
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    pm.queryIntentActivities(query, 0)
        .filter { it.activityInfo.packageName != ctx.packageName }
        .distinctBy { it.activityInfo.packageName }
        .map { ri ->
            AppItem(
                label = ri.loadLabel(pm).toString(),
                pkg = ri.activityInfo.packageName,
                icon = ri.loadIcon(pm).toBitmap(144, 144).asImageBitmap(),
            )
        }
        .sortedBy { it.label.lowercase(Locale.getDefault()) }
}

class SettingsStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("aurora", Context.MODE_PRIVATE)

    fun load(): AuroraSettings = AuroraSettings(
        accentIndex = sp.getInt("accent", 0),
        blur = sp.getInt("blur", 60),
        theme = ThemeMode.fromName(sp.getString("theme", null)),
        showLabels = sp.getBoolean("labels", true),
        background = BackgroundMode.fromName(sp.getString("bg", null)),
        grid = GridSize.fromName(sp.getString("grid", null)),
        gestures = sp.getBoolean("gestures", true),
        iconStyle = IconStyle.fromName(sp.getString("iconStyle", null)),
        zone = ZoneChoice.fromName(sp.getString("zone", null)),
        earthSpin = sp.getBoolean("earthSpin", true),
    ).sanitized()

    fun loadHome(): HomeState = HomeLayout.decode(sp.getString("home_order", null), sp.getString("home_folders", null))

    fun saveHome(h: HomeState) {
        sp.edit()
            .putString("home_order", HomeLayout.encodeOrder(h))
            .putString("home_folders", HomeLayout.encodeFolders(h))
            .apply()
    }

    fun save(s: AuroraSettings) {
        sp.edit()
            .putInt("accent", s.accentIndex)
            .putInt("blur", s.blur)
            .putString("theme", s.theme.name)
            .putBoolean("labels", s.showLabels)
            .putString("bg", s.background.name)
            .putString("grid", s.grid.name)
            .putBoolean("gestures", s.gestures)
            .putString("iconStyle", s.iconStyle.name)
            .putString("zone", s.zone.name)
            .putBoolean("earthSpin", s.earthSpin)
            .apply()
    }
}

object Torch {
    /** Mengembalikan true bila senter berhasil diubah. Tidak butuh izin khusus. */
    fun set(ctx: Context, on: Boolean): Boolean {
        return try {
            val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull { cid ->
                val c = cm.getCameraCharacteristics(cid)
                c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: return false
            cm.setTorchMode(id, on)
            true
        } catch (e: Exception) {
            false
        }
    }
}
