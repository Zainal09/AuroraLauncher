package id.aurora.launcher.logic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Matahari dan langit untuk wallpaper hidup. Murni angka supaya bisa diuji.
 * Jam desimal 0..24: 06:00 matahari di horizon kiri, 12:00 di puncak, 18:00 di horizon kanan,
 * 00:00 di bawah bumi (tidak terlihat).
 */
object SunSky {
    fun angle(hour: Double): Double = 2.0 * PI * (hour - 6.0) / 24.0

    /** Ketinggian matahari -1..1 (1 = tepat di atas, 0 = horizon, -1 = di sisi balik bumi). */
    fun elevation(hour: Double): Double = sin(angle(hour))

    /** Posisi layar matahari pada orbit elips di sekeliling pusat bumi ([cx], [cy]). */
    fun position(hour: Double, cx: Float, cy: Float, rx: Float, ry: Float): Pair<Float, Float> {
        val a = angle(hour)
        return Pair(cx - rx * cos(a).toFloat(), cy - ry * sin(a).toFloat())
    }

    /** 0 = siang bolong, 1 = malam penuh. Dipakai untuk bintang dan lampu kota. */
    fun night(hour: Double): Float = ((0.06 - elevation(hour)) / 0.22).coerceIn(0.0, 1.0).toFloat()

    /** Kekuatan cahaya sekeliling matahari; hilang saat jauh di bawah horizon. */
    fun glow(hour: Double): Float = ((elevation(hour) + 0.35) / 0.5).coerceIn(0.0, 1.0).toFloat()

    /** Kekuatan semburat senja di tepi bumi sisi matahari (puncak saat matahari dekat horizon). */
    fun twilight(hour: Double): Float = (1.0 - abs(elevation(hour) - 0.04) / 0.42).coerceIn(0.0, 1.0).toFloat()

    // Kunci warna per jam: atas langit, dan dekat horizon.
    private val KEYS = listOf(
        Key(0.0, 0xFF050914, 0xFF0B1530),
        Key(4.5, 0xFF070C20, 0xFF16204A),
        Key(5.5, 0xFF1B2352, 0xFF8A4B6B),
        Key(6.5, 0xFF3A5CA8, 0xFFFF9A5A),
        Key(8.0, 0xFF4C8DE0, 0xFFBFD9F5),
        Key(12.0, 0xFF2F7FE8, 0xFF9CCBFF),
        Key(16.0, 0xFF3F86DD, 0xFFB5D5F2),
        Key(17.5, 0xFF4A6FB8, 0xFFFFB070),
        Key(18.5, 0xFF3A3568, 0xFFFF6E4A),
        Key(19.5, 0xFF151B45, 0xFF4A2F5E),
        Key(21.0, 0xFF070C20, 0xFF101A3C),
        Key(24.0, 0xFF050914, 0xFF0B1530),
    )

    private class Key(val hour: Double, val top: Long, val horizon: Long)

    private fun pick(hour: Double, top: Boolean): Int {
        val h = ((hour % 24.0) + 24.0) % 24.0
        val i = KEYS.indexOfLast { it.hour <= h }.coerceAtMost(KEYS.size - 2)
        val a = KEYS[i]
        val b = KEYS[i + 1]
        val t = ((h - a.hour) / (b.hour - a.hour)).toFloat()
        return lerpColor(if (top) a.top.toInt() else a.horizon.toInt(), if (top) b.top.toInt() else b.horizon.toInt(), t)
    }

    fun skyTop(hour: Double): Int = pick(hour, true)
    fun skyHorizon(hour: Double): Int = pick(hour, false)

    /** Warna matahari: jingga kemerahan dekat horizon, putih kekuningan saat tinggi. */
    fun sunColor(hour: Double): Int =
        lerpColor(0xFFFF7A3C.toInt(), 0xFFFFF1C2.toInt(), ((elevation(hour) - 0.05) / 0.45).coerceIn(0.0, 1.0).toFloat())

    /** Warna lingkar atmosfer: biru di siang hari, jingga saat senja. */
    fun rimColor(hour: Double): Int = lerpColor(0xFF7CC4FF.toInt(), 0xFFFF9A5A.toInt(), twilight(hour))

    fun lerpColor(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        fun ch(shift: Int): Int {
            val x = (a ushr shift) and 0xFF
            val y = (b ushr shift) and 0xFF
            return (x + (y - x) * k + 0.5f).toInt().coerceIn(0, 255)
        }
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
