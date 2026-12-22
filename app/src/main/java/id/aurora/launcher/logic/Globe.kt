package id.aurora.launcher.logic

import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Titik dalam koordinat disk satuan (x kanan, y atas, panjang <= 1). */
class PointBuf {
    var a = FloatArray(4096)
    var n = 0

    fun clear() {
        n = 0
    }

    fun add(x: Float, y: Float) {
        if (n * 2 + 2 > a.size) a = a.copyOf(a.size * 2)
        a[n * 2] = x
        a[n * 2 + 1] = y
        n++
    }
}

/** Proyeksi ortografis bola ke disk, dengan pemotongan di cakrawala (seperti d3.geoOrthographic().clipAngle(90)). */
object Ortho {
    fun vec(lonDeg: Double, latDeg: Double): DoubleArray {
        val lo = Math.toRadians(lonDeg)
        val la = Math.toRadians(latDeg)
        return doubleArrayOf(cos(la) * cos(lo), cos(la) * sin(lo), sin(la))
    }

    /** Matriks 3x3 (baris demi baris) yang memutar bola agar titik ([lon0],[lat0]) menghadap penonton (+z). */
    fun rotation(lon0: Double, lat0: Double): DoubleArray {
        val l = Math.toRadians(lon0)
        val p = Math.toRadians(lat0)
        // pusat -> +z, utara -> atas (+y), timur -> kanan (+x)
        val ex = doubleArrayOf(-sin(l), cos(l), 0.0)
        val ey = doubleArrayOf(-sin(p) * cos(l), -sin(p) * sin(l), cos(p))
        val ez = doubleArrayOf(cos(p) * cos(l), cos(p) * sin(l), sin(p))
        return doubleArrayOf(ex[0], ex[1], ex[2], ey[0], ey[1], ey[2], ez[0], ez[1], ez[2])
    }

    fun angleBetween(a: DoubleArray, b: DoubleArray): Double =
        acos((a[0] * b[0] + a[1] * b[1] + a[2] * b[2]).coerceIn(-1.0, 1.0))

    /** Cincin lingkaran kecil berjari-jari [radiusDeg] di sekitar ([lon],[lat]), terurut searah jarum jam dari luar. */
    fun circle(lonDeg: Double, latDeg: Double, radiusDeg: Double, steps: Int = 96): FloatArray {
        val c = vec(lonDeg, latDeg)
        val up = if (kotlin.math.abs(c[2]) > 0.99) doubleArrayOf(1.0, 0.0, 0.0) else doubleArrayOf(0.0, 0.0, 1.0)
        // u = normalisasi(up x c), v = c x u
        var u = doubleArrayOf(up[1] * c[2] - up[2] * c[1], up[2] * c[0] - up[0] * c[2], up[0] * c[1] - up[1] * c[0])
        val un = hypot(hypot(u[0], u[1]), u[2])
        u = doubleArrayOf(u[0] / un, u[1] / un, u[2] / un)
        val v = doubleArrayOf(c[1] * u[2] - c[2] * u[1], c[2] * u[0] - c[0] * u[2], c[0] * u[1] - c[1] * u[0])
        val rho = Math.toRadians(radiusDeg)
        val out = FloatArray(steps * 3)
        for (i in 0 until steps) {
            val t = -2.0 * PI * i / steps // searah jarum jam
            val ct = cos(t)
            val st = sin(t)
            for (k in 0..2) {
                out[i * 3 + k] = (c[k] * cos(rho) + sin(rho) * (u[k] * ct + v[k] * st)).toFloat()
            }
        }
        return out
    }

    /** Pemroses cincin; menyimpan buffer kerja supaya tidak membuat sampah tiap bingkai. */
    class Projector {
        private var rx = FloatArray(0)
        private var ry = FloatArray(0)
        private var rz = FloatArray(0)
        val out = PointBuf()

        /** True bila cincin terakhir yang diproses terpotong di cakrawala. */
        var clipped = false

        /**
         * Proyeksikan [world] (xyz satuan berurutan, cincin tertutup, bagian dalam di sisi KANAN arah jalan)
         * dengan matriks [m]. Hasil di [out]. Mengembalikan jumlah titik; 0 bila seluruhnya di belakang.
         */
        fun ring(world: FloatArray, m: DoubleArray): Int {
            val n = world.size / 3
            out.clear()
            clipped = false
            contourCount = 0
            if (n < 3) return 0
            if (rx.size < n) {
                rx = FloatArray(n); ry = FloatArray(n); rz = FloatArray(n)
            }
            var anyVisible = false
            for (i in 0 until n) {
                val x = world[i * 3].toDouble()
                val y = world[i * 3 + 1].toDouble()
                val z = world[i * 3 + 2].toDouble()
                rx[i] = (m[0] * x + m[1] * y + m[2] * z).toFloat()
                ry[i] = (m[3] * x + m[4] * y + m[5] * z).toFloat()
                rz[i] = (m[6] * x + m[7] * y + m[8] * z).toFloat()
                if (rz[i] >= 0f) anyVisible = true
            }
            if (!anyVisible) return 0
            // Mulai dari titik tampak yang titik sebelumnya tersembunyi (masuk dari cakrawala).
            var start = -1
            for (i in 0 until n) {
                if (rz[i] >= 0f && rz[(i + n - 1) % n] < 0f) { start = i; break }
            }
            if (start < 0) {
                // seluruh cincin tampak
                for (i in 0 until n) out.add(rx[i], ry[i])
                contourStart(0)
                return out.n
            }
            clipped = true
            tmp.clear()
            runs = 0
            // Entri awal: potongan sisi (start-1 -> start)
            cross((start + n - 1) % n, start)
            beginRun(Math.atan2(cy.toDouble(), cx.toDouble()))
            tmp.add(cx, cy)
            for (k in 0 until n) {
                val i = (start + k) % n
                val j = (i + 1) % n
                val visI = rz[i] >= 0f
                val visJ = rz[j] >= 0f
                if (visI) tmp.add(rx[i], ry[i])
                if (visI && !visJ) {
                    cross(i, j)
                    tmp.add(cx, cy)
                    endRun(Math.atan2(cy.toDouble(), cx.toDouble()))
                } else if (!visI && visJ && k < n - 1) {
                    cross(i, j)
                    beginRun(Math.atan2(cy.toDouble(), cx.toDouble()))
                    tmp.add(cx, cy)
                }
            }
            // Hubungkan: dari titik keluar, susuri tepi searah jarum jam ke titik masuk terdekat.
            java.util.Arrays.fill(used, 0, runs, false)
            for (first in 0 until runs) {
                if (used[first]) continue
                contourStart(out.n)
                var cur = first
                var guard = 0
                while (guard++ <= runs) {
                    used[cur] = true
                    val a = tmp.a
                    for (q in runFrom[cur] until runTo[cur]) out.add(a[q * 2], a[q * 2 + 1])
                    var best = -1
                    var bestD = Double.MAX_VALUE
                    for (q in 0 until runs) {
                        if (used[q] && q != first) continue
                        var d = (exitA[cur] - entA[q]) % (2 * PI)
                        if (d < 0) d += 2 * PI
                        if (d < bestD) { bestD = d; best = q }
                    }
                    if (best < 0) break
                    arcClockwise(exitA[cur], entA[best])
                    if (best == first) break
                    cur = best
                }
            }
            return out.n
        }

        private var cx = 0f
        private var cy = 0f
        private val tmp = PointBuf()
        private var runs = 0
        private var runFrom = IntArray(64)
        private var runTo = IntArray(64)
        private var entA = DoubleArray(64)
        private var exitA = DoubleArray(64)
        private var used = BooleanArray(64)

        /** Awal tiap kontur di [out] (indeks titik); jumlahnya [contourCount]. */
        var contourStarts = IntArray(16)
        var contourCount = 0

        private fun contourStart(at: Int) {
            if (contourCount == contourStarts.size) contourStarts = contourStarts.copyOf(contourCount * 2)
            contourStarts[contourCount++] = at
        }

        private fun beginRun(ang: Double) {
            if (runs == runFrom.size) {
                val s = runs * 2
                runFrom = runFrom.copyOf(s); runTo = runTo.copyOf(s)
                entA = entA.copyOf(s); exitA = exitA.copyOf(s); used = used.copyOf(s)
            }
            runFrom[runs] = tmp.n
            entA[runs] = ang
        }

        private fun endRun(ang: Double) {
            runTo[runs] = tmp.n
            exitA[runs] = ang
            runs++
        }

        // Titik potong sisi (i,j) dengan cakrawala, hasil di cx,cy (satuan panjang 1).
        private fun cross(i: Int, j: Int) {
            val t = rz[i] / (rz[i] - rz[j])
            var x = rx[i] + t * (rx[j] - rx[i])
            var y = ry[i] + t * (ry[j] - ry[i])
            val len = hypot(x.toDouble(), y.toDouble()).toFloat()
            if (len < 1e-6f) {
                val l2 = hypot(rx[i].toDouble(), ry[i].toDouble()).toFloat().coerceAtLeast(1e-6f)
                x = rx[i] / l2; y = ry[i] / l2
            } else {
                x /= len; y /= len
            }
            cx = x; cy = y
        }

        // Dari sudut a0 ke a1 searah jarum jam (sudut menurun) menyusuri tepi bola.
        private fun arcClockwise(a0: Double, a1: Double) {
            var d = a1 - a0
            while (d > 0) d -= 2 * PI
            while (d <= -2 * PI) d += 2 * PI
            val steps = kotlin.math.ceil(kotlin.math.abs(d) / 0.0873).toInt().coerceAtLeast(1)
            for (s in 1 until steps) {
                val a = a0 + d * s / steps
                out.add(cos(a).toFloat(), sin(a).toFloat())
            }
        }
    }
}

/** Posisi matahari (titik tepat di bawahnya) dari waktu UTC, rumus sama dengan "Bumi 24 Jam Indonesia". */
object SunPos {
    class Point(val lon: Double, val lat: Double)

    fun subsolar(epochMs: Long): Point {
        val t = Instant.ofEpochMilli(epochMs).atZone(ZoneOffset.UTC)
        val j = t.hour + t.minute / 60.0 + t.second / 3600.0 + t.nano / 3.6e12
        val n = t.dayOfYear + j / 24.0
        val b = 2 * PI * (n - 81) / 364
        val eot = 9.87 * sin(2 * b) - 7.53 * cos(b) - 1.5 * sin(b)
        var lon = -15 * (j - 12 + eot / 60)
        lon = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
        val lat = -23.44 * cos(2 * PI * (n + 10) / 365)
        return Point(lon, lat)
    }
}

/** Data daratan: file biner `world_land.bin` (jumlah cincin, lalu tiap cincin: jumlah titik + pasangan int16 bujur/lintang x100). */
object WorldLand {
    fun parse(bytes: ByteArray): List<FloatArray> {
        val bb = java.nio.ByteBuffer.wrap(bytes) // big-endian
        val rings = ArrayList<FloatArray>()
        val count = bb.int
        repeat(count) {
            val n = bb.int
            val xyz = FloatArray(n * 3)
            val lons = DoubleArray(n)
            val lats = DoubleArray(n)
            for (i in 0 until n) {
                val lon = bb.short / 100.0
                val lat = bb.short / 100.0
                lons[i] = lon; lats[i] = lat
                val v = Ortho.vec(lon, lat)
                xyz[i * 3] = v[0].toFloat(); xyz[i * 3 + 1] = v[1].toFloat(); xyz[i * 3 + 2] = v[2].toFloat()
            }
            // Cincin lubang (danau seperti Laut Kaspia) berlawanan arah jarum jam. Balik urutannya supaya
            // bagian dalamnya adalah danau itu sendiri; isi EVEN_ODD lalu melubangi daratan.
            var area = 0.0
            for (i in 0 until n) {
                val j = (i + 1) % n
                area += lons[i] * lats[j] - lons[j] * lats[i]
            }
            val span = (lons.maxOrNull() ?: 0.0) - (lons.minOrNull() ?: 0.0)
            if (area > 0 && span < 90.0) {
                for (i in 0 until n / 2) {
                    val k = n - 1 - i
                    for (c in 0..2) {
                        val t = xyz[i * 3 + c]; xyz[i * 3 + c] = xyz[k * 3 + c]; xyz[k * 3 + c] = t
                    }
                }
            }
            rings.add(xyz)
        }
        return rings
    }
}

object Cities {
    /** Pasangan bujur,lintang kota yang lampunya menyala di sisi malam. */
    val LIST = listOf(
        106.8 to -6.2, 112.7 to -7.3, 107.6 to -6.9, 98.7 to 3.6, 119.4 to -5.1, 104.7 to -3.0, 115.2 to -8.7,
        110.4 to -7.0, 116.8 to -1.3, 140.7 to -2.5, 128.2 to -3.7, 103.8 to 1.3, 101.7 to 3.1, 100.5 to 13.7,
        121.0 to 14.6, 139.7 to 35.7, 121.5 to 31.2, 72.9 to 19.0, 151.2 to -33.9, 31.2 to 30.0, 2.3 to 48.9,
        -0.1 to 51.5, -74.0 to 40.7, -118.0 to 34.0, -46.6 to -23.5,
    )
}

/** Pilihan zona waktu untuk jam di beranda. */
enum class ZoneChoice(val label: String, val offsetHours: Int?) {
    AUTO("Otomatis", null),
    WIB("WIB", 7),
    WITA("WITA", 8),
    WIT("WIT", 9);

    companion object {
        fun fromName(name: String?): ZoneChoice = entries.firstOrNull { it.name == name } ?: AUTO
    }
}
