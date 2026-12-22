package id.aurora.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import id.aurora.launcher.logic.Cities
import id.aurora.launcher.logic.Ortho
import id.aurora.launcher.logic.SunPos
import id.aurora.launcher.logic.WorldLand
import kotlin.math.cos
import kotlin.math.min
import kotlin.random.Random

/**
 * Port dari "Bumi 24 Jam Indonesia" (d3 orthographic): bola biru, daratan nyata, grafis 10 derajat,
 * sisi malam dari posisi matahari asli (UTC), lampu kota, bintang dan atmosfer.
 */
class EarthRenderer(private val rings: List<FloatArray>) {
    private val proj = Ortho.Projector()
    private val landPath = Path().apply { fillType = Path.FillType.EVEN_ODD }
    private val nightPath = Path()
    private val gratPath = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val m = DoubleArray(9)

    private val starX = FloatArray(STARS)
    private val starY = FloatArray(STARS)
    private val starR = FloatArray(STARS)
    private val starA = IntArray(STARS)

    private val graticule: List<FloatArray>

    private var atmoW = -1
    private var atmoH = -1
    private var atmo: RadialGradient? = null

    init {
        val rnd = Random(11)
        for (i in 0 until STARS) {
            starX[i] = rnd.nextFloat()
            starY[i] = rnd.nextFloat()
            starR[i] = rnd.nextFloat() * 1.3f
            starA[i] = (60 + rnd.nextInt(170))
        }
        val lines = ArrayList<FloatArray>()
        // meridian tiap 10 derajat dan paralel tiap 10 derajat
        for (lon in -180 until 180 step 10) {
            val pts = ArrayList<Double>()
            var lat = -80
            while (lat <= 80) {
                pts.addAll(Ortho.vec(lon.toDouble(), lat.toDouble()).toList()); lat += 4
            }
            lines.add(FloatArray(pts.size) { pts[it].toFloat() })
        }
        for (lat in -80..80 step 10) {
            val pts = ArrayList<Double>()
            var lon = -180
            while (lon <= 180) {
                pts.addAll(Ortho.vec(lon.toDouble(), lat.toDouble()).toList()); lon += 4
            }
            lines.add(FloatArray(pts.size) { pts[it].toFloat() })
        }
        graticule = lines
    }

    /** Gambar satu bingkai. [viewLon] = bujur pusat pandang, [nowMs] = waktu epoch (untuk posisi matahari). */
    fun draw(c: Canvas, w: Int, h: Int, viewLon: Double, nowMs: Long, density: Float = 1f) {
        val cx = w / 2f
        val cy = h * 0.55f
        val r = min(w * 0.44f, h * 0.30f)
        val rotation = Ortho.rotation(viewLon, VIEW_LAT)
        for (i in 0..8) m[i] = rotation[i]

        c.drawColor(BG)

        // bintang
        paint.style = Paint.Style.FILL
        paint.shader = null
        for (i in 0 until STARS) {
            paint.color = (starA[i] shl 24) or 0x00cdd9ff
            c.drawCircle(starX[i] * w, starY[i] * h, starR[i] * density, paint)
        }

        // atmosfer
        if (atmo == null || atmoW != w || atmoH != h) {
            atmoW = w; atmoH = h
            atmo = RadialGradient(
                cx, cy, r * 1.18f,
                intArrayOf(0x004aa8ff, 0x994aa8ff.toInt(), 0x004aa8ff),
                floatArrayOf(0f, 0.95f / 1.18f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        paint.shader = atmo
        c.drawCircle(cx, cy, r * 1.18f, paint)
        paint.shader = null

        // bola
        paint.color = SPHERE
        c.drawCircle(cx, cy, r, paint)

        // daratan
        landPath.rewind()
        for (ring in rings) {
            if (proj.ring(ring, m) < 3) continue
            addRing(landPath, cx, cy, r)
        }
        paint.color = LAND
        c.drawPath(landPath, paint)

        // grafis
        stroke.color = GRATICULE
        stroke.strokeWidth = 0.6f * density
        gratPath.rewind()
        for (g in graticule) addVisibleLine(gratPath, g, cx, cy, r)
        c.drawPath(gratPath, stroke)

        // malam
        val sun = SunPos.subsolar(nowMs)
        val antiLon = sun.lon + 180.0
        val antiLat = -sun.lat
        val anti = Ortho.vec(antiLon, antiLat)
        val viewVec = Ortho.vec(viewLon, VIEW_LAT)
        val antiZ = m[6] * anti[0] + m[7] * anti[1] + m[8] * anti[2]
        paint.color = NIGHT
        for (radius in NIGHT_RADII) {
            val ring = Ortho.circle(antiLon, antiLat, radius)
            val n = proj.ring(ring, m)
            if (n < 3) {
                if (Ortho.angleBetween(viewVec, anti) < Math.toRadians(radius)) c.drawCircle(cx, cy, r, paint)
                continue
            }
            nightPath.rewind()
            if (!proj.clipped && antiZ < 0) {
                // cincin utuh di sisi depan, malam di luarnya: isi cakram dikurangi cincin
                nightPath.fillType = Path.FillType.EVEN_ODD
                nightPath.addCircle(cx, cy, r, Path.Direction.CW)
            } else {
                nightPath.fillType = Path.FillType.WINDING
            }
            addRing(nightPath, cx, cy, r)
            c.drawPath(nightPath, paint)
        }

        // lampu kota di sisi malam
        val cosAnti = cos(1.5)
        val cosView = cos(1.55)
        for ((lon, lat) in Cities.LIST) {
            val v = Ortho.vec(lon, lat)
            if (v[0] * anti[0] + v[1] * anti[1] + v[2] * anti[2] < cosAnti) continue
            val z = m[6] * v[0] + m[7] * v[1] + m[8] * v[2]
            if (z < cosView) continue
            val x = cx + r * (m[0] * v[0] + m[1] * v[1] + m[2] * v[2]).toFloat()
            val y = cy - r * (m[3] * v[0] + m[4] * v[1] + m[5] * v[2]).toFloat()
            paint.color = CITY_GLOW
            c.drawCircle(x, y, 5f * density, paint)
            paint.color = CITY
            c.drawCircle(x, y, 1.6f * density, paint)
        }
    }

    private fun addRing(path: Path, cx: Float, cy: Float, r: Float) {
        val a = proj.out.a
        for (k in 0 until proj.contourCount) {
            val from = proj.contourStarts[k]
            val to = if (k + 1 < proj.contourCount) proj.contourStarts[k + 1] else proj.out.n
            if (to - from < 3) continue
            path.moveTo(cx + r * a[from * 2], cy - r * a[from * 2 + 1])
            for (i in from + 1 until to) path.lineTo(cx + r * a[i * 2], cy - r * a[i * 2 + 1])
            path.close()
        }
    }

    private fun addVisibleLine(path: Path, xyz: FloatArray, cx: Float, cy: Float, r: Float) {
        var pen = false
        for (i in 0 until xyz.size / 3) {
            val x = xyz[i * 3].toDouble()
            val y = xyz[i * 3 + 1].toDouble()
            val z = xyz[i * 3 + 2].toDouble()
            val rz = m[6] * x + m[7] * y + m[8] * z
            if (rz < 0) {
                pen = false
                continue
            }
            val px = cx + r * (m[0] * x + m[1] * y + m[2] * z).toFloat()
            val py = cy - r * (m[3] * x + m[4] * y + m[5] * z).toFloat()
            if (pen) path.lineTo(px, py) else path.moveTo(px, py)
            pen = true
        }
    }

    companion object {
        const val STARS = 180
        const val VIEW_LAT = -2.0
        const val BASE_LON = 118.0
        /** 0,012 derajat per milidetik = 12 derajat per detik, sama seperti versi HTML. */
        const val SPIN_DEG_PER_MS = 0.012
        private val NIGHT_RADII = doubleArrayOf(96.0, 90.0, 84.0, 78.0)
        private const val BG = 0xFF050914.toInt()
        private const val SPHERE = 0xFF1565b0.toInt()
        private const val LAND = 0xFF4f9b58.toInt()
        private const val GRATICULE = 0x18ffffff
        private const val NIGHT = 0x57020618 // rgba(2,6,24,.34)
        private const val CITY = 0xFFffd27a.toInt()
        private const val CITY_GLOW = 0x2effd27a

        fun viewLon(spin: Boolean, elapsedMs: Long): Double {
            if (!spin) return BASE_LON
            var l = BASE_LON - elapsedMs * SPIN_DEG_PER_MS
            l %= 360.0
            if (l < -180.0) l += 360.0
            return l
        }

        fun load(ctx: Context): EarthRenderer {
            val bytes = ctx.resources.openRawResource(R.raw.world_land).use { it.readBytes() }
            return EarthRenderer(WorldLand.parse(bytes))
        }
    }
}
