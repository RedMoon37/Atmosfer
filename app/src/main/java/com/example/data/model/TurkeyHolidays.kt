package com.example.data.model

import java.util.Calendar
import java.util.TimeZone

data class TurkeyHoliday(
  val year: Int,
  val month: Int, // 1..12
  val day: Int,   // 1..31
  val nameTr: String,
) {
  fun shortDateTr(): String {
    val months = arrayOf(
      "Oca", "Şub", "Mar", "Nis", "May", "Haz",
      "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara",
    )
    return "$day ${months[(month - 1).coerceIn(0, 11)]} $year"
  }
}

/**
 * Offline Turkish public & religious holiday calendar (Diyanet official dates 2026–2030).
 * Uses java.util.Calendar for full minSdk 24 compatibility.
 */
object TurkeyHolidays {

  private fun fixedHolidaysForYear(year: Int): List<TurkeyHoliday> = listOf(
    TurkeyHoliday(year, 1, 1, "Yılbaşı"),
    TurkeyHoliday(year, 4, 23, "Ulusal Egemenlik ve Çocuk Bayramı"),
    TurkeyHoliday(year, 5, 1, "Emek ve Dayanışma Günü"),
    TurkeyHoliday(year, 5, 19, "Atatürk'ü Anma, Gençlik ve Spor Bayramı"),
    TurkeyHoliday(year, 7, 15, "Demokrasi ve Milli Birlik Günü"),
    TurkeyHoliday(year, 8, 30, "Zafer Bayramı"),
    TurkeyHoliday(year, 10, 29, "Cumhuriyet Bayramı"),
  )

  private val religiousHolidays: List<TurkeyHoliday> = listOf(
    // 2026
    TurkeyHoliday(2026, 3, 19, "Ramazan Bayramı Arifesi"),
    TurkeyHoliday(2026, 3, 20, "Ramazan Bayramı (1. Gün)"),
    TurkeyHoliday(2026, 3, 21, "Ramazan Bayramı (2. Gün)"),
    TurkeyHoliday(2026, 3, 22, "Ramazan Bayramı (3. Gün)"),
    TurkeyHoliday(2026, 5, 26, "Kurban Bayramı Arifesi"),
    TurkeyHoliday(2026, 5, 27, "Kurban Bayramı (1. Gün)"),
    TurkeyHoliday(2026, 5, 28, "Kurban Bayramı (2. Gün)"),
    TurkeyHoliday(2026, 5, 29, "Kurban Bayramı (3. Gün)"),
    TurkeyHoliday(2026, 5, 30, "Kurban Bayramı (4. Gün)"),
    // 2027
    TurkeyHoliday(2027, 3, 8, "Ramazan Bayramı Arifesi"),
    TurkeyHoliday(2027, 3, 9, "Ramazan Bayramı (1. Gün)"),
    TurkeyHoliday(2027, 3, 10, "Ramazan Bayramı (2. Gün)"),
    TurkeyHoliday(2027, 3, 11, "Ramazan Bayramı (3. Gün)"),
    TurkeyHoliday(2027, 5, 15, "Kurban Bayramı Arifesi"),
    TurkeyHoliday(2027, 5, 16, "Kurban Bayramı (1. Gün)"),
    TurkeyHoliday(2027, 5, 17, "Kurban Bayramı (2. Gün)"),
    TurkeyHoliday(2027, 5, 18, "Kurban Bayramı (3. Gün)"),
    TurkeyHoliday(2027, 5, 19, "Kurban Bayramı (4. Gün)"),
    // 2028
    TurkeyHoliday(2028, 2, 25, "Ramazan Bayramı Arifesi"),
    TurkeyHoliday(2028, 2, 26, "Ramazan Bayramı (1. Gün)"),
    TurkeyHoliday(2028, 2, 27, "Ramazan Bayramı (2. Gün)"),
    TurkeyHoliday(2028, 2, 28, "Ramazan Bayramı (3. Gün)"),
    TurkeyHoliday(2028, 5, 4, "Kurban Bayramı Arifesi"),
    TurkeyHoliday(2028, 5, 5, "Kurban Bayramı (1. Gün)"),
    TurkeyHoliday(2028, 5, 6, "Kurban Bayramı (2. Gün)"),
    TurkeyHoliday(2028, 5, 7, "Kurban Bayramı (3. Gün)"),
    TurkeyHoliday(2028, 5, 8, "Kurban Bayramı (4. Gün)"),
    // 2029
    TurkeyHoliday(2029, 2, 13, "Ramazan Bayramı Arifesi"),
    TurkeyHoliday(2029, 2, 14, "Ramazan Bayramı (1. Gün)"),
    TurkeyHoliday(2029, 2, 15, "Ramazan Bayramı (2. Gün)"),
    TurkeyHoliday(2029, 2, 16, "Ramazan Bayramı (3. Gün)"),
    TurkeyHoliday(2029, 4, 23, "Kurban Bayramı Arifesi"),
    TurkeyHoliday(2029, 4, 24, "Kurban Bayramı (1. Gün)"),
    TurkeyHoliday(2029, 4, 25, "Kurban Bayramı (2. Gün)"),
    TurkeyHoliday(2029, 4, 26, "Kurban Bayramı (3. Gün)"),
    TurkeyHoliday(2029, 4, 27, "Kurban Bayramı (4. Gün)"),
    // 2030
    TurkeyHoliday(2030, 2, 3, "Ramazan Bayramı Arifesi"),
    TurkeyHoliday(2030, 2, 4, "Ramazan Bayramı (1. Gün)"),
    TurkeyHoliday(2030, 2, 5, "Ramazan Bayramı (2. Gün)"),
    TurkeyHoliday(2030, 2, 6, "Ramazan Bayramı (3. Gün)"),
    TurkeyHoliday(2030, 4, 12, "Kurban Bayramı Arifesi"),
    TurkeyHoliday(2030, 4, 13, "Kurban Bayramı (1. Gün)"),
    TurkeyHoliday(2030, 4, 14, "Kurban Bayramı (2. Gün)"),
    TurkeyHoliday(2030, 4, 15, "Kurban Bayramı (3. Gün)"),
    TurkeyHoliday(2030, 4, 16, "Kurban Bayramı (4. Gün)"),
  )

  private fun dayKeyMillis(year: Int, month: Int, day: Int): Long {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("GMT")).apply {
      clear()
      set(year, month - 1, day, 0, 0, 0)
    }
    return cal.timeInMillis
  }

  /**
   * Returns today's or the next upcoming official Turkish holiday with days remaining.
   */
  fun nextHoliday(
    nowMillis: Long = System.currentTimeMillis(),
    utcOffsetSeconds: Int = 10800,
  ): Pair<TurkeyHoliday, Int> {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("GMT")).apply {
      timeInMillis = nowMillis + utcOffsetSeconds * 1000L
    }
    val todayYear = cal.get(Calendar.YEAR)
    val todayMonth = cal.get(Calendar.MONTH) + 1
    val todayDay = cal.get(Calendar.DAY_OF_MONTH)
    val todayMs = dayKeyMillis(todayYear, todayMonth, todayDay)

    val candidates = mutableListOf<TurkeyHoliday>().apply {
      addAll(fixedHolidaysForYear(todayYear))
      addAll(fixedHolidaysForYear(todayYear + 1))
      addAll(religiousHolidays.filter { it.year == todayYear || it.year == todayYear + 1 })
    }

    var bestHoliday = TurkeyHoliday(todayYear + 1, 1, 1, "Yılbaşı")
    var bestDays = Int.MAX_VALUE

    candidates.forEach { holiday ->
      val hMs = dayKeyMillis(holiday.year, holiday.month, holiday.day)
      val diffDays = ((hMs - todayMs) / 86_400_000L).toInt()
      if (diffDays in 0 until bestDays) {
        bestDays = diffDays
        bestHoliday = holiday
      }
    }

    return bestHoliday to bestDays.coerceAtLeast(0)
  }

  fun formatSummaryLine(
    nowMillis: Long = System.currentTimeMillis(),
    utcOffsetSeconds: Int = 10800,
  ): String {
    val (holiday, daysLeft) = nextHoliday(nowMillis, utcOffsetSeconds)
    return when (daysLeft) {
      0 -> "Bugün: ${holiday.nameTr}"
      1 -> "Yarın: ${holiday.nameTr} (${holiday.shortDateTr()})"
      else -> "${holiday.nameTr} • ${holiday.shortDateTr()} ($daysLeft gün)"
    }
  }
}
