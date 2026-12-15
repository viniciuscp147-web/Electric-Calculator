package com.example.data

import java.util.Calendar

/**
 * Semana ISO (segunda a domingo) calculada com aritmética pura de dias.
 *
 * Não usa java.time porque o minSdk é 24 (java.time exige API 26 sem
 * desugaring). O algoritmo de dias civis foi conferido contra o calendário
 * ISO para vários anos.
 */
object WeekUtils {

    data class IsoWeek(
        val year: Int,
        val week: Int,
        val monday: String, // dd/MM/aaaa
        val sunday: String  // dd/MM/aaaa
    ) {
        /** Chave da semana (ex.: "2026-S51"), como o semanaId do precos.json. */
        val key: String get() = "$year-S$week"
    }

    fun currentIsoWeek(nowMillis: Long = System.currentTimeMillis()): IsoWeek {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        val epochDay = daysFromCivil(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        return isoWeekOf(epochDay)
    }

    fun isoWeekOf(epochDay: Long): IsoWeek {
        // 1970-01-01 foi quinta-feira: dow 1 = segunda ... 7 = domingo.
        val dow = ((epochDay + 3) % 7 + 7) % 7 + 1
        val thursday = epochDay + (4 - dow)
        val weekYear = civilFromDays(thursday).first
        val jan1 = daysFromCivil(weekYear, 1, 1)
        val jan1Dow = ((jan1 + 3) % 7 + 7) % 7 + 1
        val firstThursday = jan1 + ((4 - jan1Dow) % 7 + 7) % 7
        val week = ((thursday - firstThursday) / 7 + 1).toInt()
        val monday = epochDay - (dow - 1)
        return IsoWeek(
            year = weekYear,
            week = week,
            monday = formatDay(monday),
            sunday = formatDay(monday + 6)
        )
    }

    /** Compara (ano, semana): negativo se a < b, 0 se iguais, positivo se a > b. */
    fun compare(yearA: Int, weekA: Int, yearB: Int, weekB: Int): Int =
        if (yearA != yearB) yearA - yearB else weekA - weekB

    fun formatDay(epochDay: Long): String {
        val (y, m, d) = civilFromDays(epochDay)
        return "%02d/%02d/%04d".format(d, m, y)
    }

    fun todayFormatted(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        return "%02d/%02d/%04d".format(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
    }

    // Algoritmo de Howard Hinnant (days_from_civil / civil_from_days).
    private fun daysFromCivil(yearIn: Int, month: Int, day: Int): Long {
        val y = if (month <= 2) yearIn - 1 else yearIn
        val era = if (y >= 0) y else y - 399
        val eraDiv = era / 400
        val yoe = y - eraDiv * 400
        val mp = if (month > 2) month - 3 else month + 9
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return eraDiv * 146097L + doe - 719468L
    }

    private fun civilFromDays(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468L
        val era = if (z >= 0) z else z - 146096L
        val eraDiv = era / 146097L
        val doe = z - eraDiv * 146097L
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + eraDiv * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
        val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
        val year = (if (m <= 2) y + 1 else y).toInt()
        return Triple(year, m, d)
    }
}
