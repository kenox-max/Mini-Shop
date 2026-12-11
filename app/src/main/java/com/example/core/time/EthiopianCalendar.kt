package com.example.core.time

import com.example.core.i18n.AppLanguage
import java.util.Calendar

data class GregorianDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
)

data class EthiopianDate(
    val year: Int,
    val month: Int, // 1..13 (13 = Pagume)
    val day: Int    // 1..30 (or 1..5/6 for Pagume)
)

object EthiopianCalendar {
    // Amete Mihret Year 1, Meskerem 1 (Julian Aug 29, 8 CE) in proleptic Gregorian JDN.
    private const val ETHIOPIAN_EPOCH_JDN = 1724221L

    fun isEthiopianLeapYear(ethYear: Int): Boolean =
        Math.floorMod(ethYear, 4) == 3

    fun daysInEthiopianMonth(ethYear: Int, ethMonth: Int): Int = when {
        ethMonth in 1..12 -> 30
        ethMonth == 13 -> if (isEthiopianLeapYear(ethYear)) 6 else 5
        else -> 30
    }

    fun isGregorianLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun daysInGregorianMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isGregorianLeapYear(year)) 29 else 28
        else -> 30
    }

    fun gregorianToJdn(year: Int, month: Int, day: Int): Long {
        val a = (14L - month) / 12L
        val y = year + 4800L - a
        val m = month + 12L * a - 3L
        return day + (153L * m + 2L) / 5L + 365L * y + y / 4L - y / 100L + y / 400L - 32045L
    }

    fun jdnToGregorian(jdn: Long): GregorianDate {
        val a = jdn + 32044L
        val b = (4L * a + 3L) / 146097L
        val c = a - (146097L * b) / 4L
        val d = (4L * c + 3L) / 1461L
        val e = c - (1461L * d) / 4L
        val m = (5L * e + 2L) / 153L
        val day = (e - (153L * m + 2L) / 5L + 1L).toInt()
        val month = (m + 3L - 12L * (m / 10L)).toInt()
        val year = (100L * b + d - 4800L + (m / 10L)).toInt()
        return GregorianDate(year = year, month = month, day = day)
    }

    fun ethiopianToJdn(year: Int, month: Int, day: Int): Long {
        val y = year.toLong()
        val leapDaysBefore = Math.floorDiv(y, 4L)
        return ETHIOPIAN_EPOCH_JDN +
            365L * (y - 1L) +
            leapDaysBefore +
            30L * (month - 1L) +
            (day - 1L)
    }

    fun jdnToEthiopian(jdn: Long): EthiopianDate {
        val days = jdn - ETHIOPIAN_EPOCH_JDN
        val q = Math.floorDiv(days, 1461L)
        val r = Math.floorMod(days, 1461L).toInt()
        val (yearInCycle, dayOfYear) = when {
            r < 365 -> 1 to r
            r < 730 -> 2 to (r - 365)
            r < 1096 -> 3 to (r - 730)
            else -> 4 to (r - 1096)
        }
        val ethYear = (q * 4L + yearInCycle).toInt()
        val ethMonth = (dayOfYear / 30) + 1
        val ethDay = (dayOfYear % 30) + 1
        return EthiopianDate(year = ethYear, month = ethMonth, day = ethDay)
    }

    fun gregorianToEthiopian(g: GregorianDate): EthiopianDate =
        jdnToEthiopian(gregorianToJdn(g.year, g.month, g.day))

    fun ethiopianToGregorian(e: EthiopianDate): GregorianDate =
        jdnToGregorian(ethiopianToJdn(e.year, e.month, e.day))

    fun epochMillisToGregorian(epochMs: Long): GregorianDate {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        return GregorianDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun epochMillisToEthiopian(epochMs: Long): EthiopianDate =
        gregorianToEthiopian(epochMillisToGregorian(epochMs))

    fun gregorianToStartOfDayMillis(g: GregorianDate): Long {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, g.year)
            set(Calendar.MONTH, g.month - 1)
            set(Calendar.DAY_OF_MONTH, g.day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun gregorianToEndOfDayMillis(g: GregorianDate): Long {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, g.year)
            set(Calendar.MONTH, g.month - 1)
            set(Calendar.DAY_OF_MONTH, g.day)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun ethiopianToStartOfDayMillis(e: EthiopianDate): Long =
        gregorianToStartOfDayMillis(ethiopianToGregorian(e))

    fun ethiopianToEndOfDayMillis(e: EthiopianDate): Long =
        gregorianToEndOfDayMillis(ethiopianToGregorian(e))

    fun ethiopianMonthName(month: Int, language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> ethiopianMonthsEn.getOrElse(month - 1) { "" }
        AppLanguage.AMHARIC -> ethiopianMonthsAm.getOrElse(month - 1) { "" }
        AppLanguage.AFAAN_OROMO -> ethiopianMonthsOm.getOrElse(month - 1) { "" }
    }

    fun gregorianMonthName(month: Int, language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> gregorianMonthsEn.getOrElse(month - 1) { "" }
        AppLanguage.AMHARIC -> gregorianMonthsAm.getOrElse(month - 1) { "" }
        AppLanguage.AFAAN_OROMO -> gregorianMonthsOm.getOrElse(month - 1) { "" }
    }

    fun formatEthiopian(e: EthiopianDate, language: AppLanguage): String =
        "${ethiopianMonthName(e.month, language)} ${e.day}, ${e.year}"

    fun formatGregorian(g: GregorianDate, language: AppLanguage): String =
        "${gregorianMonthName(g.month, language)} ${g.day}, ${g.year}"

    private val ethiopianMonthsEn = listOf(
        "Meskerem", "Tikimt", "Hidar", "Tahsas", "Tir", "Yekatit",
        "Megabit", "Miyazya", "Ginbot", "Sene", "Hamle", "Nehase", "Pagume"
    )

    private val ethiopianMonthsAm = listOf(
        "መስከረም", "ጥቅምት", "ኅዳር", "ታኅሣሥ", "ጥር", "የካቲት",
        "መጋቢት", "ሚያዝያ", "ግንቦት", "ሰኔ", "ሐምሌ", "ነሐሴ", "ጳጉሜ"
    )

    private val ethiopianMonthsOm = listOf(
        "Fulbaana (Meskerem)", "Onkololeessa (Tikimt)", "Sadaasa (Hidar)",
        "Muddee (Tahsas)", "Amajjii (Tir)", "Guraandhala (Yekatit)",
        "Bitooteessa (Megabit)", "Elba (Miyazya)", "Caamsaa (Ginbot)",
        "Waxabajjii (Sene)", "Adoolessa (Hamle)", "Hagayya (Nehase)", "Qaammee (Pagume)"
    )

    private val gregorianMonthsEn = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    private val gregorianMonthsAm = listOf(
        "ጃን", "ፌብ", "ማር", "ኤፕ", "ሜይ", "ጁን",
        "ጁላ", "ኦገ", "ሴፕ", "ኦክ", "ኖቬ", "ዲሴ"
    )

    private val gregorianMonthsOm = listOf(
        "Amajjii", "Guraandhala", "Bitooteessa", "Ebla", "Caamsaa", "Waxabajjii",
        "Adoolessa", "Hagayya", "Fulbaana", "Onkololeessa", "Sadaasa", "Muddee"
    )
}
