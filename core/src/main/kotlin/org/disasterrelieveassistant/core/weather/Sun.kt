package org.disasterrelieveassistant.core.weather

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * Zonsopgang en -ondergang, lokaal berekend zonder internet (spec weather-info, design D10).
 * Algoritme uit de "Almanac for Computers" (US Naval Observatory), nauwkeurig tot ~1–2 minuten.
 */
object Sun {
    private const val ZENITH = 90.833

    data class Times(val sunrise: ZonedDateTime?, val sunset: ZonedDateTime?)

    fun times(date: LocalDate, lat: Double, lon: Double, zone: ZoneId): Times =
        Times(calc(date, lat, lon, zone, rising = true), calc(date, lat, lon, zone, rising = false))

    private fun calc(date: LocalDate, lat: Double, lon: Double, zone: ZoneId, rising: Boolean): ZonedDateTime? {
        val n = date.dayOfYear
        val lngHour = lon / 15.0
        val t = n + ((if (rising) 6.0 else 18.0) - lngHour) / 24.0
        val m = 0.9856 * t - 3.289
        val l = norm(m + 1.916 * sin(Math.toRadians(m)) + 0.020 * sin(Math.toRadians(2 * m)) + 282.634, 360.0)
        var ra = norm(Math.toDegrees(atan(0.91764 * tan(Math.toRadians(l)))), 360.0)
        ra = (ra + (floor(l / 90.0) * 90.0 - floor(ra / 90.0) * 90.0)) / 15.0
        val sinDec = 0.39782 * sin(Math.toRadians(l))
        val cosDec = cos(asin(sinDec))
        val cosH = (cos(Math.toRadians(ZENITH)) - sinDec * sin(Math.toRadians(lat))) / (cosDec * cos(Math.toRadians(lat)))
        if (cosH > 1 || cosH < -1) return null // poolnacht of middernachtzon
        val h = (if (rising) 360.0 - Math.toDegrees(acos(cosH)) else Math.toDegrees(acos(cosH))) / 15.0
        val ut = norm(h + ra - 0.06571 * t - 6.622 - lngHour, 24.0)
        var z = date.atStartOfDay(ZoneOffset.UTC).plusSeconds((ut * 3600).toLong()).withZoneSameInstant(zone)
        if (z.toLocalDate() < date) z = z.plusDays(1) else if (z.toLocalDate() > date) z = z.minusDays(1)
        return z
    }

    private fun norm(v: Double, max: Double): Double {
        val x = v % max
        return if (x < 0) x + max else x
    }
}
