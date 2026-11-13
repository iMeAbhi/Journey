package app.journeys

import java.time.LocalDate

internal val indiaRegions = listOf(
    "Andaman and Nicobar Islands", "Andhra Pradesh", "Arunachal Pradesh", "Assam", "Bihar", "Chandigarh",
    "Chhattisgarh", "Dadra and Nagar Haveli and Daman and Diu", "Delhi", "Goa", "Gujarat", "Haryana",
    "Himachal Pradesh", "Jammu and Kashmir", "Jharkhand", "Karnataka", "Kerala", "Ladakh", "Lakshadweep",
    "Madhya Pradesh", "Maharashtra", "Manipur", "Meghalaya", "Mizoram", "Nagaland", "Odisha", "Puducherry",
    "Punjab", "Rajasthan", "Sikkim", "Tamil Nadu", "Telangana", "Tripura", "Uttar Pradesh", "Uttarakhand", "West Bengal",
)

internal fun indiaRegion(name: String): String? {
    val normalized = name.trim().lowercase().replace("&", "and").replace(Regex("\\s+"), " ")
    return when (normalized) {
        "national capital territory of delhi", "nct of delhi", "new delhi" -> "Delhi"
        "orissa" -> "Odisha"
        "pondicherry" -> "Puducherry"
        "dadra and nagar haveli", "daman and diu" -> "Dadra and Nagar Haveli and Daman and Diu"
        "uttaranchal" -> "Uttarakhand"
        else -> indiaRegions.firstOrNull { it.equals(normalized, true) }
    }
}

internal fun tripDays(trip: Trip): Set<LocalDate> {
    val start = LocalDate.parse(trip.start)
    val end = LocalDate.parse(trip.end)
    return generateSequence(start) { it.plusDays(1) }.takeWhile { it <= end }.toSet()
}

internal fun isRoutineJournalEntry(memory: Memory): Boolean {
    val note = journalNote(memory).trim().lowercase()
    return note.startsWith("home at ") || note.startsWith("back home at ") ||
        note.startsWith("home in ") || note.startsWith("back home in ") ||
        (note.contains("boarding pass") && (note.contains("issued") || note.contains("booking")))
}
