package id.aurora.launcher

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import id.aurora.launcher.logic.Glance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import id.aurora.launcher.logic.WidgetIds

/**
 * Mengelola widget Android (AppWidgetHost). Alur tambah: alokasi id, bind (minta izin sistem
 * bila perlu), konfigurasi (bila widget punya layar konfigurasi), lalu simpan id.
 */
class WidgetController(private val activity: ComponentActivity) {
    private val host = AppWidgetHost(activity, HOST_ID)
    val manager: AppWidgetManager = AppWidgetManager.getInstance(activity)
    private val prefs = activity.getSharedPreferences("aurora", Context.MODE_PRIVATE)
    private var pendingId = -1

    var ids: List<Int> by mutableStateOf(emptyList())
        private set

    init {
        // Buang id yang aplikasi penyedianya sudah dihapus.
        val saved = WidgetIds.decode(prefs.getString("widgets", ""))
        val alive = saved.filter { manager.getAppWidgetInfo(it) != null }
        saved.filter { it !in alive }.forEach { safeDelete(it) }
        ids = alive
        if (alive != saved) save()
    }

    fun start() {
        try {
            host.startListening()
        } catch (_: Exception) {
        }
    }

    fun stop() {
        try {
            host.stopListening()
        } catch (_: Exception) {
        }
    }

    /** Widget layar utama yang terpasang di perangkat. */
    fun providers(): List<AppWidgetProviderInfo> {
        val all = try {
            manager.installedProviders.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        val home = all.filter { (it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0 }
        return home.ifEmpty { all }
    }

    @Suppress("DEPRECATION")
    fun add(provider: AppWidgetProviderInfo) {
        val id = host.allocateAppWidgetId()
        if (manager.bindAppWidgetIdIfAllowed(id, provider.provider)) {
            configureOrFinish(id)
        } else {
            // Android meminta persetujuan pengguna dulu (dialog sistem).
            pendingId = id
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
            try {
                activity.startActivityForResult(intent, REQ_BIND)
            } catch (_: Exception) {
                discard(id)
                android.widget.Toast.makeText(activity, "Widget tidak bisa dipasang", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Dipanggil dari Activity.onActivityResult. True bila hasilnya milik widget. */
    fun handleResult(requestCode: Int, resultCode: Int): Boolean {
        if (requestCode != REQ_BIND && requestCode != REQ_CONFIG) return false
        val id = pendingId
        pendingId = -1
        if (id < 0) return true
        when {
            resultCode != Activity.RESULT_OK -> discard(id)
            requestCode == REQ_BIND -> configureOrFinish(id)
            else -> finish(id)
        }
        return true
    }

    fun remove(id: Int) {
        safeDelete(id)
        ids = WidgetIds.remove(ids, id)
        save()
    }

    fun createView(ctx: Context, id: Int): AppWidgetHostView? {
        val info = manager.getAppWidgetInfo(id) ?: return null
        return host.createView(ctx, id, info)
    }

    private fun configureOrFinish(id: Int) {
        val info = manager.getAppWidgetInfo(id)
        if (info?.configure != null) {
            pendingId = id
            try {
                host.startAppWidgetConfigureActivityForResult(activity, id, 0, REQ_CONFIG, null)
            } catch (_: Exception) {
                pendingId = -1
                finish(id) // layar konfigurasi gagal dibuka: pakai pengaturan bawaan widget
            }
        } else {
            finish(id)
        }
    }

    private fun finish(id: Int) {
        ids = WidgetIds.add(ids, id)
        save()
    }

    private fun discard(id: Int) = safeDelete(id)

    private fun safeDelete(id: Int) {
        try {
            host.deleteAppWidgetId(id)
        } catch (_: Exception) {
        }
    }

    private fun save() {
        prefs.edit().putString("widgets", WidgetIds.encode(ids)).apply()
    }

    private companion object {
        const val HOST_ID = 4242
        const val REQ_BIND = 7001
        const val REQ_CONFIG = 7002
    }
}

/** Halaman paling kiri: daftar widget, plus tombol Tambah dan mode Ubah (hapus). */
@Composable
fun WidgetsPage(ctrl: WidgetController, p: Palette, onAdd: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(Glance.greeting(java.time.LocalTime.now().hour), color = p.subtext, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("Widget", color = p.text, fontSize = 30.sp, fontWeight = FontWeight.Light)
            }
            if (ctrl.ids.isNotEmpty()) {
                Text(
                    if (editing) "Selesai" else "Ubah",
                    color = p.accent,
                    fontSize = 15.sp,
                    modifier = Modifier.glass(p, 50.dp).clickable { editing = !editing }.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (ctrl.ids.isEmpty()) {
                Text(
                    "Belum ada widget. Ketuk Tambah widget untuk memasang jam, cuaca, musik, atau widget aplikasi lain.",
                    color = p.subtext,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            ctrl.ids.forEach { id -> key(id) { WidgetCard(ctrl, id, p, editing) } }
            Text(
                "+ Tambah widget",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.horizontalGradient(listOf(p.accent, p.accent.copy(alpha = 0.7f))))
                    .clickable(onClick = onAdd)
                    .padding(vertical = 14.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WidgetCard(ctrl: WidgetController, id: Int, p: Palette, editing: Boolean) {
    val density = LocalDensity.current.density
    val info = remember(id) { ctrl.manager.getAppWidgetInfo(id) } ?: return
    // minHeight dari sistem dalam piksel; ubah ke dp dan batasi agar masuk akal.
    val heightDp = (info.minHeight / density).coerceIn(90f, 360f)
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(heightDp.dp).glass(p, 28.dp, elevation = 6.dp),
    ) {
        val w = maxWidth.value.toInt()
        val h = heightDp.toInt()
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c -> ctrl.createView(c, id) ?: View(c) },
            update = { v -> (v as? AppWidgetHostView)?.updateAppWidgetSize(Bundle(), w, h, w, h) },
        )
        if (editing) {
            Text(
                "Hapus",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFFF3B30))
                    .clickable { ctrl.remove(id) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

/** Daftar widget yang tersedia di perangkat. */
@Composable
fun WidgetPicker(ctrl: WidgetController, p: Palette, onPick: (AppWidgetProviderInfo) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val entries = remember {
        ctrl.providers()
            .map { Triple(it, it.loadLabel(ctx.packageManager).orEmpty(), appLabel(ctx, it.provider.packageName)) }
            .sortedWith(compareBy({ it.third.lowercase() }, { it.second.lowercase() }))
    }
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
                .padding(vertical = 16.dp),
        ) {
            Text(
                "Pilih widget",
                color = p.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            Text(
                "${entries.size} widget tersedia",
                color = p.subtext,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            )
            if (entries.isEmpty()) {
                Text(
                    "Tidak ada widget terdeteksi di perangkat ini. Pasang aplikasi yang punya widget (jam, cuaca, kalender) lalu coba lagi.",
                    color = p.subtext,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(entries.size) { i ->
                        val (info, name, app) = entries[i]
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(info) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                        ) {
                            Text(name.ifBlank { app }, color = p.text, fontSize = 16.sp)
                            Text(app, color = p.subtext, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun appLabel(ctx: Context, pkg: String): String = try {
    val pm = ctx.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
} catch (_: Exception) {
    pkg
}
