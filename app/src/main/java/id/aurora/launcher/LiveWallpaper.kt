package id.aurora.launcher

import android.content.Context
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/**
 * Wallpaper hidup "Bumi 24 Jam Indonesia": bola dunia dengan daratan nyata, sisi malam dari posisi
 * matahari asli. Bumi berputar pelan (bisa dimatikan di Pengaturan), atau diam menghadap Indonesia.
 */
class AuroraLiveWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = EarthEngine()

    private inner class EarthEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val prefs = applicationContext.getSharedPreferences("aurora", Context.MODE_PRIVATE)
        private var w = 0
        private var h = 0
        private var visible = false
        private var startMs = SystemClock.elapsedRealtime()

        @Volatile private var renderer: EarthRenderer? = null
        private val tick = object : Runnable {
            override fun run() {
                if (!visible) return
                drawFrame()
                val spin = prefs.getBoolean("earthSpin", true)
                handler.postDelayed(this, if (spin) FRAME_MS else IDLE_MS)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            Thread {
                try {
                    val r = EarthRenderer.load(applicationContext)
                    renderer = r
                    handler.post { if (visible) { handler.removeCallbacks(tick); tick.run() } }
                } catch (_: Throwable) {
                }
            }.start()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            handler.removeCallbacks(tick)
            if (visible) tick.run()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            w = width
            h = height
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(tick)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacksAndMessages(null)
            super.onDestroy()
        }

        private fun drawFrame() {
            val r = renderer ?: return
            if (w <= 0 || h <= 0) return
            var c: Canvas? = null
            try {
                c = surfaceHolder.lockCanvas()
                if (c != null) {
                    val spin = prefs.getBoolean("earthSpin", true)
                    val lon = EarthRenderer.viewLon(spin, SystemClock.elapsedRealtime() - startMs)
                    r.draw(c, w, h, lon, System.currentTimeMillis(), resources.displayMetrics.density.coerceAtLeast(1f) * 0.8f)
                }
            } catch (_: Exception) {
            } finally {
                if (c != null) {
                    try {
                        surfaceHolder.unlockCanvasAndPost(c)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private companion object {
        const val FRAME_MS = 42L // sekitar 24 bingkai per detik
        const val IDLE_MS = 30_000L // diam: cukup perbarui terminator tiap 30 detik
    }
}
