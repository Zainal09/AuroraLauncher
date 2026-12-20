package id.aurora.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Activity HOME. Aplikasi dimuat ulang tiap kembali ke layar (pasang/copot aplikasi). */
class MainActivity : ComponentActivity() {
    private var refreshKey by mutableIntStateOf(0)
    private lateinit var widgets: WidgetController

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        widgets = WidgetController(this)
        setContent { AuroraHome(refreshKey, widgets) }
    }

    override fun onStart() {
        super.onStart()
        widgets.start()
    }

    override fun onStop() {
        widgets.stop()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        refreshKey++
    }

    @Deprecated("Dipakai karena AppWidgetHost memakai startActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (!widgets.handleResult(requestCode, resultCode)) {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }
}
