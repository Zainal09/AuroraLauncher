package id.aurora.launcher

import android.content.Context
import android.hardware.camera2.CameraManager
import android.net.wifi.WifiManager
import android.provider.Settings
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import id.aurora.launcher.logic.Glance
import id.aurora.launcher.logic.ToggleState

/** Status sungguhan untuk tombol Pusat Kontrol. Tanpa izin berbahaya: semua dibaca dari Settings/Wifi. */
data class ControlStatus(val wifi: Boolean, val bluetooth: Boolean, val airplane: Boolean)

fun readControlStatus(ctx: Context): ControlStatus {
    fun global(name: String): Boolean = try {
        ToggleState.isOn(Settings.Global.getInt(ctx.contentResolver, name, 0))
    } catch (_: Exception) {
        false
    }
    val wifi = try {
        (ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
    } catch (_: Exception) {
        false
    }
    return ControlStatus(wifi = wifi, bluetooth = global("bluetooth_on"), airplane = global(Settings.Global.AIRPLANE_MODE_ON))
}

/** Mendengarkan perubahan senter (termasuk dari luar launcher). Mengembalikan fungsi untuk berhenti. */
fun listenTorch(ctx: Context, onChange: (Boolean) -> Unit): () -> Unit {
    val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    val cb = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) = onChange(enabled)
    }
    val noop: () -> Unit = {}
    return try {
        cm.registerTorchCallback(cb, null)
        val stop: () -> Unit = { cm.unregisterTorchCallback(cb) }
        stop
    } catch (_: Exception) {
        noop
    }
}

/** Persen baterai dari broadcast sticky (tanpa izin). -1 bila tidak tersedia. */
fun batteryPercent(ctx: Context): Int = try {
    val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    Glance.batteryPercent(
        i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1,
        i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1,
    )
} catch (_: Exception) {
    -1
}
