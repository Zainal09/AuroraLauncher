package id.aurora.launcher.logic

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Bumi untuk wallpaper hidup. Benua digambar dari garis pantai kasar (lintang/bujur) lalu diberi
 * detail noise; warna darat dan laut, awan, es kutub, dan lampu kota dibuat prosedural.
 * [shade] memproyeksikan peta itu ke piringan bola dengan pencahayaan matahari yang benar.
 */
object EarthMap {
    const val TW = 1024
    const val TH = 512
    private const val CW = 512
    private const val CH = 256

    class Texture(
        val w: Int,
        val h: Int,
        val albedo: IntArray, // RGB tanpa pencahayaan, TW x TH
        val land: FloatArray, // 0 laut .. 1 darat
        val lights: FloatArray, // lampu kota 0..1
        val clouds: FloatArray, // CW x CH
    )

    // Garis pantai kasar: "bujur,lintang" berurutan.
    private val LAND = listOf(
        "-168,66 -162,70 -156,71.5 -141,70 -128,70 -115,68 -95,72 -82,69 -85,66 -94,60 -92,57 -82,55 -79,51 -78,62 -72,62 -65,60 -61,56 -56,52 -60,47 -66,45 -70,43 -70,41.5 -74,40 -76,37 -76,35 -81,31 -80,26 -82,27 -84,30 -89,30 -94,29.5 -97,27 -97.5,22 -95,19 -91,19 -90,21 -87,21 -88,16 -84,15.5 -83,10 -79.5,9 -77.5,8 -80,7.5 -83,8.5 -86,11 -87,13 -92,14.5 -96,16 -105,20 -106,23 -112,29 -114.7,31.5 -117,32.5 -120.5,34.5 -124,40 -124.5,46 -123,48.5 -127,51 -131,54.5 -137,58.5 -145,60.5 -152,59 -158,56.5 -164,54.5 -158,58.5 -162,60 -166,62 -165,64",  // namerica
        "-110,23 -112,25 -114.5,28.5 -113,29 -111,26 -109.5,23.5",  // baja
        "-73,78 -60,82 -30,83 -20,80 -18,75 -22,70 -32,68 -42,60 -50,61 -54,66 -58,75",  // greenland
        "-77.5,8 -72,12 -64,10.5 -60,8.5 -52,5 -50,0 -44,-2.5 -35,-5.5 -35,-9 -39,-14 -39,-18 -41,-22 -48,-26 -49,-29 -53,-34 -58,-35 -57,-38 -62,-39 -65,-42 -65,-47 -68,-51 -69,-52 -71,-54 -74,-52 -75,-47 -73,-40 -71.5,-30 -70.5,-18 -76,-14 -81,-6 -80,-2 -80,1 -78,2.5",  // samerica
        "-9,43 -1.5,43.5 -1.5,46 -4.5,48.3 -1.5,48.7 2,51 4.5,53 8,54 8.5,57 10.5,57.5 10.5,54.8 14,54 19,54.4 21,57 24,57.5 24,59.4 29,60 23,60 22,63 25,65.5 21.5,65 17.5,62.5 19,60 16.5,56.5 13,55.5 11.5,59 8,58 5,59.5 5,62 10,64.5 14,68 20,70 26,71 31,70 41,67 34,66 38,64.5 44,66 44,68.5 54,68.5 60,69 68,69 73,72 80,73 87,75 100,77 105,77.5 113,74 120,73 130,71 140,72.5 150,71 160,69.5 170,70 180,68.5 180,65 178,64.5 172,61 163,59.8 162,56 156,51 156,57.5 160,60.5 155,59 143,59.5 135,54.5 141,53 140,48 135,43.5 131,42.5 129.5,41 127.5,39.5 129,36 126.5,34.5 126,37.5 125,39.5 121.5,39 122,37 119,37 121,34 120.5,31.5 122,30 120,26.5 116,23 110,21 108,21.5 106,19 109,15 109,12 105,8.7 103,10.5 100,13.5 99.5,10 100.5,7 103.5,4 103.5,1.5 101,2.8 98.5,8 98.3,12.5 97.5,16.5 94.5,16 94,19 91.5,22.5 89,21.8 87,21 85,19.5 81.5,16.5 80.3,13 79.8,10 77.5,8.2 76,10.5 73,17.5 72.8,21 70,20.8 68.5,23.5 66.5,25.3 61.5,25.2 57.3,25.7 56.5,27 52,27.8 50,30 48,29.5 50.8,26 51.5,24.2 54,24.2 56.3,26.3 56.8,24.5 59.8,22.5 58,20.5 55,17 52,16 45,13 43.2,12.7 42.7,16 39,21.5 35,28 34.8,29.8 34.5,31.5 35.5,34 36,36.5 30,36.2 27,37 26.5,39 26.2,40.5 23,40.3 24,38 22,36.5 21,38.5 19.5,41.5 15.5,44.5 13.5,45.5 12.3,44.5 14,42 16,41 18.5,40.2 17,39 16.5,38 15.7,40 12,42 10.5,43.5 8.8,44.4 6.5,43.2 3.5,43.3 3,42 0,39.5 -0.8,37.6 -2.2,36.7 -4.5,36.6 -6.3,36.8 -8.9,37 -8.9,38.7 -9.4,39.4 -8.7,41.5",  // eurasia
        "-17,21 -16,24 -13,27.5 -9.8,30 -9.5,32.5 -6,35.8 -2,35.1 3,36.8 10,37.3 11,35.2 10,33.5 15,32.3 20,32.2 20,30.5 25,31.8 30,31.3 32.3,31.2 32.6,29.9 34,27.8 37,22 38.5,18 40,15 43,12.5 44.5,10.5 51,11.8 51,10.4 48.5,5 43,-1 40.5,-3 39,-6.5 40.5,-11 40.5,-15 35,-20 35.5,-24 32.8,-26 32.5,-28.5 30,-31.5 26,-34 20,-34.8 18.4,-34 17.5,-30 15,-26 14.5,-22 11.8,-17 13.5,-11.5 12.3,-6 9,-1 9.5,3.8 6,4.3 4.5,6.3 1,6 -4,5.2 -7.5,4.4 -11.5,6.8 -13.5,9.5 -16.8,12.5 -17.5,14.7 -16.5,19",  // africa
        "49.5,-12 50.5,-15.5 47.5,-25 44,-25 43.5,-21 44.5,-16 47,-15",  // madagascar
        "113.5,-22 114,-26 115,-34 118,-35 123.5,-34 131,-31.5 135,-34.5 138,-35.5 140,-38 145,-38.5 150,-37.5 153,-31 153.5,-25 150,-22 146,-18.8 145.3,-15 143.5,-14 142.5,-10.7 141,-17 137,-16 135.5,-12 131,-11.5 129,-15 125.5,-14 122.5,-17 119,-20",  // australia
        "144.7,-40.7 148.3,-40.9 148,-43.2 146,-43.6",  // tasmania
        "95.3,5.6 98,4 100.3,2.2 103.5,-0.8 106,-3 106,-5.8 104.5,-5.9 102,-4 99,-1.5 96,2.5",  // sumatra
        "105.2,-6.5 108,-6.3 111,-6.5 114.5,-7.8 114.5,-8.7 110,-8.2 106.5,-7.5 105.2,-6.8",  // java
        "109,1 110,1.8 113,3.2 115.5,5 117.5,7 119,5 118.2,2 117.5,0.5 116.5,-1.5 116,-3.8 114.5,-4 110.5,-3 110,-1.5 109,0",  // borneo
        "119.4,-5.6 119,-3 120,0.5 124.5,1.5 125,1 121.5,0.3 122.5,-2 123.2,-4 121,-4.8 122.5,-5.2",  // sulawesi
        "131,-0.8 135,-3.3 138,-1.7 141,-2.6 145,-4.5 147.5,-6 150.5,-10.5 147,-10 143.5,-8.5 141,-9.2 138,-8.3 137.5,-5.5 133,-4",  // newguinea
        "120.5,18.5 122.3,18.3 122,14 124,13 121,13.5 120.5,16",  // luzon
        "122,7 126.5,7.5 126,6 125,5.8 124,8.5 122.2,8",  // mindanao
        "130.8,33.8 135,34 139.8,35.2 141.5,38 141.5,41 140,40 139.8,38 136.8,36.8 133,35.6 130.8,34.5",  // honshu
        "140,41.5 141.5,42.5 145,43.5 143,45 141.5,45.4 140.5,43.5",  // hokkaido
        "-5.5,50 1.5,51 1.7,52.8 -0.5,54.5 -2,56 -2.2,57.6 -4,57.7 -6,58.5 -5,55 -3,54.2 -3.2,53.4 -4.5,53.3 -5,51.7",  // uk
        "-10,51.7 -6,52 -6,54.5 -8,55.2 -10,54 -9.8,52",  // ireland
        "-24,65.5 -22,66.3 -15,66.5 -13.5,65 -18,63.4 -22.5,63.8",  // iceland
        "172.7,-34.5 175,-37 178,-37.7 176,-39.5 175.2,-41.5 174.5,-39.5 173,-35.5",  // nz_n
        "172.7,-40.5 174.3,-41.5 171,-44.5 170.5,-46.3 167,-46 168,-44 171.5,-42",  // nz_s
        "-85,22 -80,23 -74,20 -77.5,19.8 -82,22.5",  // cuba
        "-74.5,18.5 -72,19.9 -68.5,18.6 -71,17.8",  // hispaniola
        "120.2,22.5 121.5,25 122,25 121,22",  // taiwan
        "79.8,9.5 81.8,7.5 81,6 80,6.2",  // srilanka
        "11,78.5 18,80.2 27,80 21,77",  // svalbard
        "52,71 57,75 68,77 60,73",  // novaya
        "142,46 143.5,49 143.2,54 142,53",  // sakhalin
        "155.5,51 158,53 162,57 160,60 156,58",  // kamchatka_s
        "-59,47.5 -56,51.5 -53,47 -55,46.8",  // newfoundland
        "-80,63 -75,66 -68,70 -75,72 -85,73 -90,70 -85,66",  // baffin
        "-118,70 -110,73 -102,70 -108,68",  // victoria
        "-90,77 -75,80 -62,82 -75,83 -92,81",  // ellesmere

    )

    private val SEA = listOf(
        "28,42 28.5,44.5 30.5,46 33,46 35.5,45 37.5,44.5 41,42 41.5,41 36,41.7 32,41.5 29,41.2",  // blacksea
        "47,45 50,46 53,45.5 53,42 54,40 53.5,37 50.5,37 49,38.5 49,40.5 47.5,43",  // caspian
    )

    private class City(val lon: Float, val lat: Float, val r: Float, val s: Float)

    private val CITIES = listOf(
        City(106.8f, -6.2f, 2.0f, 1.0f), City(112.7f, -7.3f, 1.6f, 0.8f), City(107.6f, -6.9f, 0.9f, 0.7f),
        City(98.7f, 3.6f, 1.2f, 0.6f), City(119.4f, -5.1f, 1.0f, 0.5f), City(103.8f, 1.3f, 1.5f, 1.0f),
        City(100.5f, 13.8f, 1.6f, 0.9f), City(121f, 14.6f, 1.5f, 0.9f), City(106.7f, 10.8f, 1.5f, 0.8f),
        City(105.8f, 21f, 1.4f, 0.7f), City(77.2f, 28.6f, 2.5f, 1.0f), City(72.9f, 19f, 2.0f, 0.9f),
        City(88.4f, 22.6f, 2.0f, 0.8f), City(77.6f, 13f, 1.8f, 0.7f), City(90.4f, 23.8f, 1.6f, 0.9f),
        City(67f, 24.9f, 1.5f, 0.7f), City(116.4f, 39.9f, 2.5f, 1.0f), City(121.5f, 31.2f, 3.0f, 1.0f),
        City(113.5f, 23f, 2.5f, 1.0f), City(104f, 30.7f, 1.8f, 0.7f), City(127f, 37.5f, 1.8f, 1.0f),
        City(139.7f, 35.7f, 2.2f, 1.0f), City(135.5f, 34.7f, 1.5f, 0.9f), City(51.4f, 35.7f, 1.6f, 0.7f),
        City(29f, 41f, 1.5f, 0.8f), City(31.2f, 30f, 1.8f, 0.9f), City(3.4f, 6.5f, 1.5f, 0.8f),
        City(15.3f, -4.3f, 1.2f, 0.5f), City(28f, -26.2f, 1.6f, 0.7f), City(36.8f, -1.3f, 1.2f, 0.5f),
        City(37.6f, 55.8f, 2.2f, 0.9f), City(-0.1f, 51.5f, 2.0f, 1.0f), City(2.3f, 48.9f, 1.8f, 1.0f),
        City(10f, 51f, 3.0f, 1.0f), City(-3.7f, 40.4f, 1.5f, 0.7f), City(10f, 44f, 2.5f, 0.8f),
        City(-74f, 40.7f, 2.4f, 1.0f), City(-87.6f, 41.9f, 1.8f, 0.9f), City(-118.2f, 34f, 2.0f, 1.0f),
        City(-99.1f, 19.4f, 1.8f, 0.9f), City(-96f, 31f, 2.4f, 0.7f), City(-80.2f, 25.8f, 1.4f, 0.7f),
        City(-46.6f, -23.5f, 2.0f, 1.0f), City(-43.2f, -22.9f, 1.5f, 0.8f), City(-58.4f, -34.6f, 2.0f, 0.9f),
        City(-77f, -12f, 1.3f, 0.6f), City(-74f, 4.7f, 1.4f, 0.6f), City(151.2f, -33.9f, 1.6f, 0.8f),
        City(145f, -37.8f, 1.4f, 0.6f),
    )

    // ---- noise ----
    private fun hash(x: Int, y: Int, z: Int, seed: Int): Float {
        var n = x * 374761393 + y * 668265263 + z * 1274126177 + seed * 144665
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return (n and 0xFFFFFF) / 16777215f
    }

    private fun sm(t: Float) = t * t * (3f - 2f * t)

    private fun noise3(x: Float, y: Float, z: Float, seed: Int): Float {
        val xi = floor(x.toDouble()).toInt()
        val yi = floor(y.toDouble()).toInt()
        val zi = floor(z.toDouble()).toInt()
        val fx = sm(x - xi)
        val fy = sm(y - yi)
        val fz = sm(z - zi)
        fun l(a: Float, b: Float, t: Float) = a + (b - a) * t
        return l(
            l(l(hash(xi, yi, zi, seed), hash(xi + 1, yi, zi, seed), fx), l(hash(xi, yi + 1, zi, seed), hash(xi + 1, yi + 1, zi, seed), fx), fy),
            l(l(hash(xi, yi, zi + 1, seed), hash(xi + 1, yi, zi + 1, seed), fx), l(hash(xi, yi + 1, zi + 1, seed), hash(xi + 1, yi + 1, zi + 1, seed), fx), fy),
            fz,
        )
    }

    private fun fbm(x: Float, y: Float, z: Float, seed: Int, oct: Int = 5): Float {
        var amp = 0.5f
        var f = 1f
        var sum = 0f
        var norm = 0f
        repeat(oct) {
            sum += amp * noise3(x * f, y * f, z * f, seed + it * 31)
            norm += amp
            amp *= 0.5f
            f *= 2.03f
        }
        return sum / norm
    }

    private fun step(a: Float, b: Float, x: Float): Float = sm(((x - a) / (b - a)).coerceIn(0f, 1f))

    private fun mix(a: Int, b: Int, t: Float) = SunSky.lerpColor(a, b, t)

    private fun blob(lon: Float, lat: Float, cx: Float, cy: Float, rx: Float, ry: Float): Float {
        val dx = (lon - cx) / rx
        val dy = (lat - cy) / ry
        return exp(-(dx * dx + dy * dy))
    }

    // ---- bangun tekstur ----
    private fun parse(s: String): FloatArray {
        val p = s.trim().split(" ")
        val out = FloatArray(p.size * 2)
        p.forEachIndexed { i, t ->
            val c = t.split(",")
            out[i * 2] = c[0].toFloat()
            out[i * 2 + 1] = c[1].toFloat()
        }
        return out
    }

    private fun fill(mask: ByteArray, w: Int, h: Int, poly: FloatArray, value: Byte) {
        val n = poly.size / 2
        val xs = FloatArray(n)
        val ys = FloatArray(n)
        for (i in 0 until n) {
            xs[i] = (poly[i * 2] + 180f) / 360f * w
            ys[i] = (90f - poly[i * 2 + 1]) / 180f * h
        }
        val hit = FloatArray(n)
        for (y in 0 until h) {
            val yc = y + 0.5f
            var k = 0
            for (i in 0 until n) {
                val j = (i + 1) % n
                val y0 = ys[i]
                val y1 = ys[j]
                if ((y0 <= yc && y1 > yc) || (y1 <= yc && y0 > yc)) {
                    hit[k++] = xs[i] + (yc - y0) / (y1 - y0) * (xs[j] - xs[i])
                }
            }
            java.util.Arrays.sort(hit, 0, k)
            var a = 0
            while (a + 1 < k) {
                val x0 = max(0, Math.round(hit[a]))
                val x1 = min(w - 1, Math.round(hit[a + 1]))
                for (x in x0..x1) mask[y * w + x] = value
                a += 2
            }
        }
    }

    private fun blurRow(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int) {
        val inv = 1f / (2 * r + 1)
        for (y in 0 until h) {
            var acc = 0f
            for (k in -r..r) acc += src[y * w + ((k % w) + w) % w]
            for (x in 0 until w) {
                dst[y * w + x] = acc * inv
                acc += src[y * w + (x + r + 1) % w] - src[y * w + ((x - r) % w + w) % w]
            }
        }
    }

    private fun blurCol(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int) {
        val inv = 1f / (2 * r + 1)
        for (x in 0 until w) {
            for (y in 0 until h) {
                var acc = 0f
                for (k in -r..r) acc += src[(y + k).coerceIn(0, h - 1) * w + x]
                dst[y * w + x] = acc * inv
            }
        }
    }

    fun buildTexture(tw: Int = TW, th: Int = TH): Texture {
        val mask = ByteArray(tw * th)
        for (p in LAND) fill(mask, tw, th, parse(p), 1)
        for (p in SEA) fill(mask, tw, th, parse(p), 0)
        // Antartika
        for (y in 0 until th) {
            val lat = 90f - (y + 0.5f) / th * 180f
            if (lat < -66f) for (x in 0 until tw) mask[y * tw + x] = 1
        }
        val m0 = FloatArray(tw * th) { mask[it].toFloat() }
        val m1 = FloatArray(tw * th)
        val m2 = FloatArray(tw * th)
        val r = max(2, tw / 256)
        blurRow(m0, m1, tw, th, r); blurCol(m1, m2, tw, th, r)
        blurRow(m2, m1, tw, th, r); blurCol(m1, m2, tw, th, r)

        val albedo = IntArray(tw * th)
        val land = FloatArray(tw * th)
        val lights = FloatArray(tw * th)
        for (y in 0 until th) {
            val lat = 90f - (y + 0.5f) / th * 180f
            val phi = Math.toRadians(lat.toDouble()).toFloat()
            val cp = cos(phi); val sp = sin(phi)
            for (x in 0 until tw) {
                val lon = (x + 0.5f) / tw * 360f - 180f
                val lam = Math.toRadians(lon.toDouble()).toFloat()
                val px = cp * cos(lam); val py = sp; val pz = cp * sin(lam)
                val coast = fbm(px * 7f, py * 7f, pz * 7f, 3, 4)
                val v = m2[y * tw + x] + (coast - 0.5f) * 0.6f
                val isLand = v > 0.5f
                val i = y * tw + x
                val absLat = kotlin.math.abs(lat)
                if (!isLand) {
                    val shelf = 1f - step(0f, 0.32f, 0.5f - v)
                    var c = mix(0xFF062A5E.toInt(), 0xFF0D4F93.toInt(), step(0f, 0.5f, 0.5f - v + 0.12f * fbm(px * 3f, py * 3f, pz * 3f, 9, 3)))
                    c = mix(c, 0xFF29A7C9.toInt(), shelf * shelf * 0.85f)
                    c = mix(c, 0xFFE9F2FA.toInt(), step(71f, 79f, absLat))
                    albedo[i] = c
                    land[i] = 0f
                } else {
                    val veg = fbm(px * 3.2f, py * 3.2f, pz * 3.2f, 5, 4)
                    val detail = fbm(px * 14f, py * 14f, pz * 14f, 17, 3)
                    var c = mix(0xFF4F9441.toInt(), 0xFFA3A04E.toInt(), step(0.46f, 0.62f, 1f - veg))
                    val desert = max(
                        max(blob(lon, lat, 10f, 23f, 26f, 8f), blob(lon, lat, 46f, 24f, 12f, 7f)),
                        max(
                            max(blob(lon, lat, 103f, 42f, 13f, 5f), blob(lon, lat, 133f, -25f, 13f, 8f)),
                            max(max(blob(lon, lat, 21f, -23f, 7f, 5f), blob(lon, lat, -110f, 34f, 8f, 5f)), max(blob(lon, lat, 62f, 41f, 10f, 4f), blob(lon, lat, 71f, 27f, 4f, 3f))),
                        ),
                    ) * (0.7f + 0.5f * detail)
                    val forest = max(
                        max(blob(lon, lat, -62f, -4f, 12f, 8f), blob(lon, lat, 22f, -1f, 8f, 6f)),
                        max(
                            max(blob(lon, lat, 112f, -1f, 26f, 6f), blob(lon, lat, 100f, 60f, 50f, 7f)),
                            max(max(blob(lon, lat, -95f, 55f, 25f, 7f), blob(lon, lat, 20f, 62f, 10f, 5f)), max(blob(lon, lat, -82f, 37f, 9f, 7f), blob(lon, lat, 10f, 48f, 12f, 5f))),
                        ),
                    )
                    val mount = max(
                        max(blob(lon, lat, 85f, 31f, 18f, 4f), blob(lon, lat, 90f, 33f, 10f, 4f)),
                        max(
                            max(blob(lon, lat, -70f, -20f, 4f, 25f), blob(lon, lat, -75f, 5f, 4f, 8f)),
                            max(max(blob(lon, lat, -112f, 45f, 5f, 15f), blob(lon, lat, 10f, 46.5f, 5f, 2f)), max(blob(lon, lat, 38f, 8f, 4f, 4f), blob(lon, lat, 80f, 42f, 10f, 2.5f))),
                        ),
                    )
                    c = mix(c, 0xFF2B6A35.toInt(), (forest * 0.9f).coerceIn(0f, 1f))
                    c = mix(c, 0xFFD2B070.toInt(), desert.coerceIn(0f, 1f))
                    c = mix(c, 0xFF8A7B6A.toInt(), (mount * (0.45f + 0.9f * detail)).coerceIn(0f, 1f))
                    val green = (lon > -75f && lon < -10f && lat > 59f)
                    val snow = max(step(64f, 78f, absLat), if (green) step(59f, 68f, lat) else 0f)
                    c = mix(c, 0xFFF4F7FA.toInt(), max(snow, step(0.7f, 0.9f, mount * detail * 1.6f) * 0.35f))
                    val k = 0.92f + 0.16f * detail
                    val rr = (((c shr 16) and 0xFF) * k).toInt().coerceIn(0, 255)
                    val gg = (((c shr 8) and 0xFF) * k).toInt().coerceIn(0, 255)
                    val bb = ((c and 0xFF) * k).toInt().coerceIn(0, 255)
                    albedo[i] = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
                    land[i] = 1f
                    var li = 0f
                    for (ct in CITIES) {
                        val dl = (lon - ct.lon) * cp.coerceAtLeast(0.3f)
                        val dt = lat - ct.lat
                        if (kotlin.math.abs(dl) > ct.r * 3f || kotlin.math.abs(dt) > ct.r * 3f) continue
                        li += ct.s * exp(-(dl * dl + dt * dt) / (ct.r * ct.r))
                    }
                    if (li > 0.02f) {
                        val speck = step(0.50f, 0.78f, noise3(px * 230f, py * 230f, pz * 230f, 41))
                        lights[i] = (li.coerceAtMost(1.2f) * (0.25f + 0.75f * speck)).coerceIn(0f, 1f)
                    }
                }
            }
        }
        val clouds = FloatArray(CW * CH)
        for (y in 0 until CH) {
            val lat = 90f - (y + 0.5f) / CH * 180f
            val phi = Math.toRadians(lat.toDouble()).toFloat()
            for (x in 0 until CW) {
                val lam = Math.toRadians(((x + 0.5f) / CW * 360f - 180f).toDouble()).toFloat()
                val px = cos(phi) * cos(lam); val py = sin(phi); val pz = cos(phi) * sin(lam)
                val wx = fbm(px * 2f + 7f, py * 2f, pz * 2f, 51, 3) * 0.9f
                val f = fbm(px * 3.4f + wx, py * 3.4f * 1.5f + wx, pz * 3.4f + wx, 61, 5)
                val band = 0.06f * exp(-(lat * lat) / 120f)
                clouds[y * CW + x] = step(0.56f, 0.78f, f + band)
            }
        }
        return Texture(tw, th, albedo, land, lights, clouds)
    }

    // ---- sampling ----
    private fun wrapX(x: Int, w: Int) = ((x % w) + w) % w

    private fun sampleF(a: FloatArray, w: Int, h: Int, u: Float, v: Float): Float {
        val x = u * w - 0.5f
        val y = (v * h - 0.5f).coerceIn(0f, h - 1.001f)
        val x0 = floor(x.toDouble()).toInt()
        val y0 = y.toInt()
        val fx = x - x0
        val fy = y - y0
        val xa = wrapX(x0, w); val xb = wrapX(x0 + 1, w)
        val top = a[y0 * w + xa] * (1 - fx) + a[y0 * w + xb] * fx
        val bot = a[(y0 + 1) * w + xa] * (1 - fx) + a[(y0 + 1) * w + xb] * fx
        return top * (1 - fy) + bot * fy
    }

    private fun sampleRgb(a: IntArray, w: Int, h: Int, u: Float, v: Float, out: FloatArray) {
        val x = u * w - 0.5f
        val y = (v * h - 0.5f).coerceIn(0f, h - 1.001f)
        val x0 = floor(x.toDouble()).toInt()
        val y0 = y.toInt()
        val fx = x - x0
        val fy = y - y0
        val xa = wrapX(x0, w); val xb = wrapX(x0 + 1, w)
        val c00 = a[y0 * w + xa]; val c10 = a[y0 * w + xb]
        val c01 = a[(y0 + 1) * w + xa]; val c11 = a[(y0 + 1) * w + xb]
        for (ch in 0..2) {
            val s = 16 - 8 * ch
            val t = ((c00 shr s) and 0xFF) * (1 - fx) + ((c10 shr s) and 0xFF) * fx
            val b = ((c01 shr s) and 0xFF) * (1 - fx) + ((c11 shr s) and 0xFF) * fx
            out[ch] = (t * (1 - fy) + b * fy) / 255f
        }
    }

    /**
     * Piringan bumi ([size] x [size], ARGB) untuk jam lokal [localHour] di zona waktu [tzHours].
     * [cloudDriftDeg] menggeser awan terhadap daratan.
     */
    fun shade(
        tex: Texture,
        size: Int,
        localHour: Double,
        tzHours: Double,
        dayOfYear: Int,
        cloudDriftDeg: Double = 0.0,
    ): IntArray {
        val out = IntArray(size * size)
        val b = EarthView.basis(EarthView.declination(dayOfYear))
        val lamS = EarthView.subSolarLongitude(localHour, tzHours)
        val L = EarthView.LIGHT
        val hx = L[0]; val hy = L[1]; val hz = L[2] + 1.0
        val hl = sqrt(hx * hx + hy * hy + hz * hz)
        val H = doubleArrayOf(hx / hl, hy / hl, hz / hl)
        val rgb = FloatArray(3)
        for (j in 0 until size) {
            val ny = 1.0 - (j + 0.5) / size * 2.0
            for (i in 0 until size) {
                val nx = (i + 0.5) / size * 2.0 - 1.0
                val r2 = nx * nx + ny * ny
                if (r2 >= 1.0) continue
                val r = sqrt(r2)
                val edge = ((1.0 - r) * size / 2.0 / 1.4).coerceIn(0.0, 1.0)
                if (edge <= 0.0) continue
                val nz = sqrt(1.0 - r2)
                val yp = nx * b.y[0] + ny * b.y[1] + nz * b.y[2]
                val e = nx * b.e[0] + ny * b.e[1] + nz * b.e[2]
                val f = nx * b.f[0] + ny * b.f[1] + nz * b.f[2]
                val lat = asin(yp.coerceIn(-1.0, 1.0))
                var lon = lamS + Math.toDegrees(atan2(f, e))
                lon = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
                val u = ((lon + 180.0) / 360.0).toFloat()
                val v = (0.5 - lat / PI).toFloat()
                val uc = (((lon + cloudDriftDeg + 180.0) % 360.0 + 360.0) % 360.0 / 360.0).toFloat()

                val l = (nx * L[0] + ny * L[1] + nz * L[2]).toFloat()
                sampleRgb(tex.albedo, tex.w, tex.h, u, v, rgb)
                val landV = sampleF(tex.land, tex.w, tex.h, u, v)
                val cl = sampleF(tex.clouds, CW, CH, uc, v)
                val lit = sampleF(tex.lights, tex.w, tex.h, u, v)

                val shade = 0.035f + 0.965f * step(-0.06f, 0.62f, l)
                val limb = (0.55f + 0.45f * nz.toFloat())
                var cr = rgb[0] * shade * limb + 0.010f * (1f - shade)
                var cg = rgb[1] * shade * limb + 0.020f * (1f - shade)
                var cb = rgb[2] * shade * limb + 0.050f * (1f - shade)

                // pantulan matahari di laut
                if (landV < 0.5f && l > 0f) {
                    val nh = (nx * H[0] + ny * H[1] + nz * H[2]).toFloat().coerceAtLeast(0f)
                    val spec = nh.pow(260f) * 0.35f * (1f - 0.9f * cl)
                    cr += spec; cg += spec * 0.95f; cb += spec * 0.85f
                }
                // awan
                val cs = (0.03f + 0.97f * step(-0.08f, 0.5f, l)) * 1.05f
                val ca = cl * 0.72f
                cr = cr * (1 - ca) + cs * ca
                cg = cg * (1 - ca) + cs * ca
                cb = cb * (1 - ca) + cs * 1.02f * ca
                // semburat senja di garis terminator
                val tw = exp(-(((l - 0.03f) / 0.10f) * ((l - 0.03f) / 0.10f))) * 0.24f
                val tws = tw * (0.15f + 0.85f * cl)
                cr += tws * 0.80f; cg += tws * 0.32f; cb += tws * 0.08f
                // lampu kota di sisi gelap
                val night = 1f - step(-0.10f, 0.12f, l)
                val lg = lit * night * (1f - 0.85f * cl) * 1.4f
                cr += lg * 1.0f; cg += lg * 0.78f; cb += lg * 0.38f
                // atmosfer: cahaya biru di tepi, menjingga di senja
                val rim = (1f - nz.toFloat()).pow(3f)
                val atmo = rim * (0.10f + 0.90f * step(-0.35f, 0.5f, l))
                val ts = exp(-((l / 0.28f) * (l / 0.28f)))
                cr += atmo * (0.30f + 0.65f * ts)
                cg += atmo * (0.60f - 0.20f * ts)
                cb += atmo * (1.00f - 0.80f * ts)
                val haze = (1f - nz.toFloat()) * 0.07f * step(-0.1f, 0.5f, l)
                cr += haze * 0.3f; cg += haze * 0.6f; cb += haze

                val ri = (cr.coerceIn(0f, 1f) * 255f).toInt()
                val gi = (cg.coerceIn(0f, 1f) * 255f).toInt()
                val bi = (cb.coerceIn(0f, 1f) * 255f).toInt()
                out[j * size + i] = ((edge * 255.0).toInt() shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
        }
        return out
    }
}
