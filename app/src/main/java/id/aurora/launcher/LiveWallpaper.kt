package id.aurora.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import id.aurora.launcher.logic.EarthMap
import id.aurora.launcher.logic.EarthView
import java.time.ZonedDateTime
import kotlin.random.Random

/**
 * Wallpaper hidup: bumi di tengah layar yang berputar sekali tiap 24 jam mengikuti jam asli HP.
 * Matahari bersinar dari kanan; sisi yang menghadap matahari terang, sisi lain gelap dengan lampu
 * kota. Posisi benua mengikuti zona waktu perangkat dan sumbu bumi mengikuti musim.
 */
class AuroraLiveWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = EarthEngine()

    private inner class EarthEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var w = 0
        private var h = 0
        private var visible = false

        @Volatile private var texture: EarthMap.Texture? = null

        @Volatile private var globe: Bitmap? = null

        @Volatile private var busy = false
        private val starX = FloatArray(STARS)
        private val starY = FloatArray(STARS)
        private val starR = FloatArray(STARS)
        private val starA = IntArray(STARS)
        private val starC = IntArray(STARS)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val update = object : Runnable {
            override fun run() {
                refresh()
                if (visible) handler.postDelayed(this, UPDATE_MS)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            val rnd = Random(23)
            val tints = intArrayOf(0xFFFFFFFF.toInt(), 0xFFCFE0FF.toInt(), 0xFFFFE9C9.toInt(), 0xFFFFFFFF.toInt())
            for (i in 0 until STARS) {
                // Sebagian bintang dikumpulkan di pita Bima Sakti (diagonal), sisanya merata.
                if (i % 3 == 0) {
                    val t = rnd.nextFloat()
                    val off = (rnd.nextFloat() + rnd.nextFloat() - 1f) * 0.10f
                    starX[i] = (t + off * 0.45f).coerceIn(0f, 1f)
                    starY[i] = (0.85f - t * 0.7f + off).coerceIn(0f, 1f)
                } else {
                    starX[i] = rnd.nextFloat()
                    starY[i] = rnd.nextFloat()
                }
                val big = rnd.nextFloat() < 0.06f
                starR[i] = if (big) 1.8f + rnd.nextFloat() * 1.2f else 0.5f + rnd.nextFloat() * 1.0f
                starA[i] = (90 + rnd.nextInt(165)).coerceAtMost(255)
                starC[i] = tints[rnd.nextInt(tints.size)]
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            handler.removeCallbacks(update)
            if (visible) update.run()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            w = width
            h = height
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(update)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacksAndMessages(null)
            globe?.recycle()
            globe = null
            super.onDestroy()
        }

        /** Hitung ulang piringan bumi untuk waktu sekarang (di thread lain), lalu gambar. */
        private fun refresh() {
            if (busy) return
            busy = true
            Thread {
                try {
                    val tex = texture ?: EarthMap.buildTexture().also { texture = it }
                    val now = ZonedDateTime.now()
                    val hour = now.hour + now.minute / 60.0 + now.second / 3600.0
                    val tz = now.offset.totalSeconds / 3600.0
                    val px = EarthMap.shade(tex, SIZE, hour, tz, now.dayOfYear, cloudDriftDeg = hour * 1.5)
                    val bmp = Bitmap.createBitmap(px, SIZE, SIZE, Bitmap.Config.ARGB_8888)
                    handler.post {
                        val old = globe
                        globe = bmp
                        old?.recycle()
                        drawFrame()
                    }
                } catch (_: Throwable) {
                } finally {
                    busy = false
                }
            }.start()
        }

        private fun drawFrame() {
            if (w <= 0 || h <= 0) return
            val holder = surfaceHolder
            var c: Canvas? = null
            try {
                c = holder.lockCanvas()
                if (c != null) render(c)
            } catch (_: Exception) {
            } finally {
                if (c != null) {
                    try {
                        holder.unlockCanvasAndPost(c)
                    } catch (_: Exception) {
                    }
                }
            }
        }

        private fun a(color: Int, alpha: Float): Int =
            (color and 0x00FFFFFF) or ((alpha.coerceIn(0f, 1f) * 255f).toInt() shl 24)

        private fun render(c: Canvas) {
            val fw = w.toFloat()
            val fh = h.toFloat()
            val cx = fw * 0.5f
            val cy = fh * 0.47f
            val r = fw * 0.42f
            val add = PorterDuffXfermode(PorterDuff.Mode.ADD)

            // Ruang angkasa
            paint.shader = LinearGradient(0f, 0f, 0f, fh, 0xFF02040C.toInt(), 0xFF060A1A.toInt(), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, fw, fh, paint)
            // Kabut warna
            paint.shader = RadialGradient(fw * 0.15f, fh * 0.16f, fw * 0.75f, intArrayOf(0x305B2A8F, 0), null, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, fw, fh, paint)
            paint.shader = RadialGradient(fw * 0.9f, fh * 0.82f, fw * 0.8f, intArrayOf(0x28136F8A, 0), null, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, fw, fh, paint)
            // Pita Bima Sakti
            c.save()
            c.rotate(-32f, cx, cy)
            paint.shader = LinearGradient(
                0f, cy - fh * 0.13f, 0f, cy + fh * 0.13f,
                intArrayOf(0, 0x1AA8B8FF, 0x26C8C0FF, 0x1AA8B8FF, 0),
                floatArrayOf(0f, 0.3f, 0.5f, 0.7f, 1f),
                Shader.TileMode.CLAMP,
            )
            c.drawRect(-fw, cy - fh * 0.13f, fw * 2f, cy + fh * 0.13f, paint)
            c.restore()
            paint.shader = null
            // Bintang
            for (i in 0 until STARS) {
                paint.color = a(starC[i], starA[i] / 255f)
                c.drawCircle(starX[i] * fw, starY[i] * fh, starR[i], paint)
                if (starR[i] > 1.8f) {
                    paint.color = a(starC[i], 0.12f)
                    c.drawCircle(starX[i] * fw, starY[i] * fh, starR[i] * 3.2f, paint)
                }
            }

            // Matahari: arah sama dengan cahaya di bumi (kanan, sedikit ke atas)
            val l = EarthView.LIGHT
            val sx = cx + (l[0] * fw * 0.56f).toFloat()
            val sy = cy - (l[1] * fw * 0.56f).toFloat() - fh * 0.04f
            paint.xfermode = add
            paint.shader = RadialGradient(sx, sy, fw * 0.62f, intArrayOf(0x55FFB867, 0x22FF8A3C, 0), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(sx, sy, fw * 0.62f, paint)
            paint.shader = RadialGradient(sx, sy, fw * 0.16f, intArrayOf(0xCCFFE2A8.toInt(), 0), null, Shader.TileMode.CLAMP)
            c.drawCircle(sx, sy, fw * 0.16f, paint)
            // Garis cahaya horizontal tipis
            paint.shader = LinearGradient(
                sx - fw * 0.7f, 0f, sx + fw * 0.7f, 0f,
                intArrayOf(0, 0x40FFD9A0, 0x70FFF0D0, 0x40FFD9A0, 0),
                floatArrayOf(0f, 0.3f, 0.5f, 0.7f, 1f),
                Shader.TileMode.CLAMP,
            )
            c.drawRect(sx - fw * 0.7f, sy - 1.5f, sx + fw * 0.7f, sy + 1.5f, paint)
            paint.shader = null
            paint.xfermode = null
            paint.color = 0xFFFFF4D6.toInt()
            c.drawCircle(sx, sy, fw * 0.034f, paint)

            // Halo atmosfer di luar piringan bumi
            paint.shader = RadialGradient(
                cx, cy, r * 1.2f,
                intArrayOf(0, 0, 0x385AA8FF, 0x14508CFF, 0),
                floatArrayOf(0f, 0.83f, 0.845f, 0.92f, 1f),
                Shader.TileMode.CLAMP,
            )
            c.drawCircle(cx, cy, r * 1.2f, paint)
            paint.shader = null

            // Bumi
            val g = globe
            if (g != null) {
                c.drawBitmap(g, null, RectF(cx - r, cy - r, cx + r, cy + r), paint)
                // Cahaya hangat di tepi bumi yang menghadap matahari
                paint.xfermode = add
                val gx = cx + (l[0] * r).toFloat()
                val gy = cy - (l[1] * r).toFloat()
                paint.shader = RadialGradient(gx, gy, r * 0.75f, intArrayOf(0x30FFC890, 0), null, Shader.TileMode.CLAMP)
                c.drawCircle(gx, gy, r * 0.75f, paint)
                paint.shader = null
                paint.xfermode = null
            }

            // Vinyet dan peredam tipis agar ikon dan teks terbaca
            paint.shader = RadialGradient(cx, cy, fh * 0.75f, intArrayOf(0, 0, 0x66000000), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, fw, fh, paint)
            paint.shader = null
            paint.color = 0x14000000
            c.drawRect(0f, 0f, fw, fh, paint)
        }
    }

    private companion object {
        const val SIZE = 720
        const val STARS = 720
        const val UPDATE_MS = 60_000L
    }
}
