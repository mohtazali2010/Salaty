package com.salaty.app

import java.util.Calendar
import kotlin.math.*

data class Prayer(
    val name: String,
    val hour: Int,
    val minute: Int
)

object PrayerTimes {

    private fun fixHour(v: Double): Double = ((v % 24.0) + 24.0) % 24.0

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) { y--; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) +
                floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixHour(357.529 + 0.98560028 * d)
        val q = fixHour(280.459 + 0.98564736 * d)
        val l = fixHour(q + 1.915 * sin(Math.toRadians(g)) +
                0.020 * sin(Math.toRadians(2 * g)))
        val e = 23.439 - 0.00000036 * d
        val ra = Math.toDegrees(atan2(
            cos(Math.toRadians(e)) * sin(Math.toRadians(l)),
            cos(Math.toRadians(l))
        )) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = Math.toDegrees(asin(
            sin(Math.toRadians(e)) * sin(Math.toRadians(l))
        ))
        return Pair(eqt, decl)
    }

    private fun noon(tz: Double, longitude: Double, eqt: Double): Double =
        12.0 - eqt + tz - longitude / 15.0

    private fun hourAngle(
        angle: Double,
        latitude: Double,
        declination: Double,
        direction: Double = 1.0
    ): Double {
        val cosH = (cos(Math.toRadians(angle)) -
                sin(Math.toRadians(latitude)) * sin(Math.toRadians(declination))) /
                (cos(Math.toRadians(latitude)) * cos(Math.toRadians(declination)))
        if (cosH > 1 || cosH < -1) return Double.NaN
        return Math.toDegrees(acos(cosH)) / 15.0 * direction
    }

    private fun timeForAngle(
        angle: Double,
        latitude: Double,
        longitude: Double,
        tz: Double,
        decl: Double,
        eqt: Double,
        direction: Double
    ): Double {
        val n = noon(tz, longitude, eqt)
        return n + hourAngle(angle, latitude, decl, direction)
    }

    private fun asr(latitude: Double, decl: Double, factor: Double = 1.0): Double {
        val angle = -Math.toDegrees(atan(1.0 / (factor + tan(abs(Math.toRadians(latitude - decl))))))
        return angle
    }

    private fun fmt(v: Double): Prayer {
        val total = ((v * 60).roundToInt() + 1440) % 1440
        return Prayer("", total / 60, total % 60)
    }

    fun calculate(latitude: Double, longitude: Double, tz: Double, calendar: Calendar = Calendar.getInstance()): List<Prayer> {
        val jd = julian(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH))
        val (eqt, decl) = sunPosition(jd)

        val fajr = timeForAngle(18.0, latitude, longitude, tz, decl, eqt, -1.0)
        val sunrise = timeForAngle(0.833, latitude, longitude, tz, decl, eqt, -1.0)
        val dhuhr = noon(tz, longitude, eqt)
        val asr = run {
            val n = noon(tz, longitude, eqt)
            n + hourAngle(-asr(latitude, decl), latitude, decl, 1.0)
        }
        val sunset = timeForAngle(0.833, latitude, longitude, tz, decl, eqt, 1.0)
        val isha = timeForAngle(17.0, latitude, longitude, tz, decl, eqt, 1.0)

        val values = listOf(
            "الفجر" to fajr,
            "الشروق" to sunrise,
            "الظهر" to dhuhr,
            "العصر" to asr,
            "المغرب" to sunset,
            "العشاء" to isha
        )
        return values.map { (name, value) ->
            val p = fmt(value)
            p.copy(name = name)
        }
    }
}
