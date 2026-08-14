package com.salaty.app

import kotlin.math.*

object Qibla {
    // Kaaba coordinates
    private const val KAABA_LAT = 21.422487
    private const val KAABA_LON = 39.826206

    fun bearingFrom(latitude: Double, longitude: Double): Double {
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(KAABA_LAT)
        val dLon = Math.toRadians(KAABA_LON - longitude)

        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) -
                sin(lat1) * cos(lat2) * cos(dLon)

        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }
}
