package id.aurora.launcher.logic

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geometri tampilan bumi: cahaya matahari tetap dari kanan-depan, bumi berputar di bawahnya
 * (sekali per 24 jam), dan sumbu bumi miring mengikuti musim (deklinasi matahari).
 */
object EarthView {
    /** Arah cahaya matahari di ruang layar: x kanan, y atas, z ke arah penonton. */
    val LIGHT: DoubleArray = normalize(doubleArrayOf(0.92, 0.12, 0.37))

    /** Sumbu bumi condong ke arah penonton sekian derajat, supaya belahan utara lebih terlihat. */
    const val AXIS_TOWARD_VIEWER_DEG = 10.0

    class Basis(val y: DoubleArray, val e: DoubleArray, val f: DoubleArray)

    fun normalize(v: DoubleArray): DoubleArray {
        val n = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        return doubleArrayOf(v[0] / n, v[1] / n, v[2] / n)
    }

    fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

    fun cross(a: DoubleArray, b: DoubleArray) =
        doubleArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])

    /** Lintang titik tepat di bawah matahari (derajat) pada hari ke-[dayOfYear] (1..366). */
    fun declination(dayOfYear: Int): Double = -23.44 * cos(2.0 * PI * (dayOfYear + 10) / 365.0)

    private fun wrap(a: Double): Double {
        var x = a
        while (x > PI) x -= 2 * PI
        while (x <= -PI) x += 2 * PI
        return x
    }

    /**
     * Kerangka bumi di ruang layar: [Basis.y] sumbu utara, [Basis.e] arah meridian di bawah matahari,
     * [Basis.f] arah timur. Dipilih agar cahaya tepat jatuh di lintang [declDeg].
     */
    fun basis(declDeg: Double): Basis {
        val d = Math.toRadians(declDeg)
        val tau = Math.toRadians(AXIS_TOWARD_VIEWER_DEG)
        val a = cos(tau) * LIGHT[0]
        val b = cos(tau) * LIGHT[1]
        val c = sin(d) - sin(tau) * LIGHT[2]
        val r = hypot(a, b)
        val theta = atan2(b, a)
        val s = (c / r).coerceIn(-1.0, 1.0)
        val r1 = wrap(asin(s) - theta)
        val r2 = wrap(PI - asin(s) - theta)
        val rho = if (abs(r1) <= abs(r2)) r1 else r2
        val axis = doubleArrayOf(sin(rho) * cos(tau), cos(rho) * cos(tau), sin(tau))
        val k = sin(d)
        val e = normalize(doubleArrayOf(LIGHT[0] - k * axis[0], LIGHT[1] - k * axis[1], LIGHT[2] - k * axis[2]))
        return Basis(axis, e, cross(axis, e))
    }

    /** Bujur (derajat) yang sedang tepat di bawah matahari, untuk jam lokal dan zona waktu perangkat. */
    fun subSolarLongitude(localHour: Double, tzHours: Double): Double {
        var l = tzHours * 15.0 + (12.0 - localHour) * 15.0
        while (l > 180.0) l -= 360.0
        while (l <= -180.0) l += 360.0
        return l
    }
}
