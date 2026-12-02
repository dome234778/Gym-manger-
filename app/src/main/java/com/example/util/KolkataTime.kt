package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object KolkataTime {
    val ZONE: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")
    private val INDIA_LOCALE = Locale("en", "IN")

    private fun isoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = ZONE
            isLenient = false
        }

    private fun timeFormat(): SimpleDateFormat =
        SimpleDateFormat("HH:mm:ss", Locale.US).apply {
            timeZone = ZONE
        }

    private fun displayDateFormat(): SimpleDateFormat =
        SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
            timeZone = ZONE
        }

    private fun monthLabelFormat(): SimpleDateFormat =
        SimpleDateFormat("MMM", Locale.US).apply {
            timeZone = ZONE
        }

    fun todayIso(): String = isoFormat().format(Date())

    fun currentTimeIso(): String = timeFormat().format(Date())

    fun currentMonthPrefix(): String = todayIso().take(7)

    fun parseIso(dateIso: String): Date? = try {
        isoFormat().parse(dateIso.trim())
    } catch (_: Exception) {
        null
    }

    fun addDays(startDateIso: String, days: Int): String {
        val base = parseIso(startDateIso) ?: Date()
        val cal = Calendar.getInstance(ZONE).apply {
            time = base
            add(Calendar.DAY_OF_YEAR, days)
        }
        return isoFormat().format(cal.time)
    }

    fun daysBetween(fromIso: String, toIso: String): Long {
        val from = parseIso(fromIso) ?: return 0L
        val to = parseIso(toIso) ?: return 0L
        val calFrom = Calendar.getInstance(ZONE).apply {
            time = from
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val calTo = Calendar.getInstance(ZONE).apply {
            time = to
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return TimeUnit.MILLISECONDS.toDays(calTo.timeInMillis - calFrom.timeInMillis)
    }

    fun daysUntilExpiry(expiryIso: String): Long = daysBetween(todayIso(), expiryIso)

    fun isExpiringWithin7Days(expiryIso: String): Boolean {
        val days = daysUntilExpiry(expiryIso)
        return days in 0L..7L
    }

    fun isExpired(expiryIso: String): Boolean = daysUntilExpiry(expiryIso) < 0L

    fun isWithinLast7Days(dateIso: String): Boolean {
        val daysAgo = daysBetween(dateIso, todayIso())
        return daysAgo in 0L..6L
    }

    fun formatDisplayDate(dateIso: String): String {
        val parsed = parseIso(dateIso) ?: return dateIso
        return displayDateFormat().format(parsed)
    }

    fun lastNMonthsPrefixes(count: Int): List<Pair<String, String>> {
        val cal = Calendar.getInstance(ZONE).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -(count - 1))
        }
        val fmtPrefix = SimpleDateFormat("yyyy-MM", Locale.US).apply { timeZone = ZONE }
        val fmtLabel = monthLabelFormat()
        return (0 until count).map {
            val prefix = fmtPrefix.format(cal.time)
            val label = fmtLabel.format(cal.time)
            cal.add(Calendar.MONTH, 1)
            prefix to label
        }
    }

    fun lastNDaysIso(count: Int): List<Pair<String, String>> {
        val cal = Calendar.getInstance(ZONE).apply {
            add(Calendar.DAY_OF_YEAR, -(count - 1))
        }
        val fmtDay = SimpleDateFormat("dd", Locale.US).apply { timeZone = ZONE }
        val fmtIso = isoFormat()
        return (0 until count).map {
            val iso = fmtIso.format(cal.time)
            val label = fmtDay.format(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, 1)
            iso to label
        }
    }

    fun formatInr(amount: Double): String {
        val nf = NumberFormat.getCurrencyInstance(INDIA_LOCALE).apply {
            maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            minimumFractionDigits = 0
        }
        return nf.format(amount)
    }

    fun receiptTimestampSuffix(): String {
        val fmt = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).apply { timeZone = ZONE }
        return fmt.format(Date())
    }
}
