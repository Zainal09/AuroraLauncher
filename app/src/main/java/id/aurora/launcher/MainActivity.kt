package id.aurora.launcher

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

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { AuroraHome(refreshKey) }
    }

    override fun onResume() {
        super.onResume()
        refreshKey++
    }
}
