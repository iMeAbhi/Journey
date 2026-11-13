package app.journeys

import java.time.DayOfWeek
import java.time.LocalDate

data class LeaveCategory(val id: String, val name: String, val allowance: Int)
data class LeaveDay(val date: String, val categoryId: String)
data class LeaveSettings(
    val home: String = "",
    val categories: List<LeaveCategory> = emptyList(),
    val corporateHolidays: String = "",
    val booked: List<LeaveDay> = emptyList(),
)
data class LeaveBlock(val dates: List<LocalDate>, val weekends: Int, val holidays: Map<LocalDate, String>, val leave: List<LocalDate>) {
    val free get() = dates.size - leave.size
}

object LeavePlanner {
    fun weekend(date: LocalDate) = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

    fun holidays(text: String, years: IntRange): Map<LocalDate, String> {
        if (text.isBlank()) return years.flatMap { year ->
            listOf(LocalDate.of(year, 1, 26) to "Republic Day", LocalDate.of(year, 8, 15) to "Independence Day",
                LocalDate.of(year, 10, 2) to "Gandhi Jayanti")
        }.toMap()
        val result = linkedMapOf<LocalDate, String>()
        text.lineSequence().filter(String::isNotBlank).forEach { line ->
            val parts = line.split(',', limit = 2)
            require(parts.size == 2 && parts[1].isNotBlank()) { "Use YYYY-MM-DD, Name on each line." }
            val date = runCatching { LocalDate.parse(parts[0].trim()) }.getOrElse { error("Use a valid YYYY-MM-DD date.") }
            require(result.put(date, parts[1].trim()) == null) { "Enter each holiday date once." }
        }
        return result
    }

    fun block(start: LocalDate, length: Int, holidays: Map<LocalDate, String>): LeaveBlock {
        val dates = List(length) { start.plusDays(it.toLong()) }
        return LeaveBlock(dates, dates.count(::weekend), holidays.filterKeys { it in dates && !weekend(it) },
            dates.filter { !weekend(it) && it !in holidays })
    }

    fun best(today: LocalDate, length: Int, holidays: Map<LocalDate, String>, occupied: List<ClosedRange<LocalDate>> = emptyList()): List<LeaveBlock> {
        require(length in 2..30)
        val sorted = (0..364-length).map { block(today.plusDays(it.toLong()), length, holidays) }
            .filter { block -> occupied.none { range -> block.dates.first() <= range.endInclusive && range.start <= block.dates.last() } }
            .sortedWith(compareBy<LeaveBlock> { it.leave.size }.thenByDescending { it.free }.thenBy { it.dates.first() })
        val result = mutableListOf<LeaveBlock>()
        for (option in sorted) {
            if (result.none { it.dates.first() <= option.dates.last() && option.dates.first() <= it.dates.last() }) result.add(option)
            if (result.size == 5) break
        }
        return result
    }
}

internal fun LeaveSettings.remainingLeave(today: LocalDate): Int {
    val holidays = LeavePlanner.holidays(corporateHolidays, today.year..today.year)
    val dates = booked.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
        .filter { it.year == today.year && !LeavePlanner.weekend(it) && it !in holidays }
        .distinct()
    return (categories.sumOf { it.allowance } - dates.size).coerceAtLeast(0)
}

internal data class AnnualTimeOff(val yearDays: Int, val weekends: Int, val holidays: Int, val leave: Int) {
    val total get() = weekends + holidays + leave
}

internal fun LeaveSettings.annualTimeOff(year: Int): AnnualTimeOff {
    val start = LocalDate.of(year, 1, 1)
    val days = List(start.lengthOfYear()) { start.plusDays(it.toLong()) }
    val weekends = days.count(LeavePlanner::weekend)
    val holidays = LeavePlanner.holidays(corporateHolidays, year..year)
        .keys.count { it.year == year && !LeavePlanner.weekend(it) }
    val leave = categories.sumOf { it.allowance }.coerceIn(0, days.size - weekends - holidays)
    return AnnualTimeOff(days.size, weekends, holidays, leave)
}
