package id.situs.omonomon

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Times and days like on the website (app/lib/time.ts). [zone] and [now] are there for the tests. */
class Clock(private val lang: Lang, private val hours24: Boolean, private val zone: ZoneId = ZoneId.systemDefault(), private val now: () -> Long = System::currentTimeMillis) {
    private val locale = if (lang == Lang.ID) Locale.forLanguageTag("id-ID") else Locale.ENGLISH

    fun day(t: Long): LocalDate = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()

    fun time(t: Long): String = format(t, if (lang == Lang.ID) "HH.mm" else if (hours24) "HH:mm" else "h:mm a")

    /** Today, Yesterday, a weekday in the last week, or the date. */
    fun dayLabel(t: Long): String {
        val today = day(now())
        val day = day(t)
        return when (val ago = ChronoUnit.DAYS.between(day, today)) {
            0L -> if (lang == Lang.ID) "Hari ini" else "Today"
            1L -> if (lang == Lang.ID) "Kemarin" else "Yesterday"
            else -> format(t, if (ago in 2..6) "EEEE" else if (day.year == today.year) "d MMM" else "d MMM yyyy")
        }
    }

    /** The time today, otherwise the day. */
    fun short(t: Long): String = if (day(t) == day(now())) time(t) else dayLabel(t)

    private fun format(t: Long, pattern: String) = DateTimeFormatter.ofPattern(pattern, locale).format(Instant.ofEpochMilli(t).atZone(zone))
}

/** The time of day in Jakarta. It darkens the stage and is sent with a message, so that the ghost's mood fits the hour. */
enum class DayPart(val code: String) {
    NIGHT("night"), MORNING("morning"), DAY("day"), EVENING("evening");

    companion object {
        fun at(t: Long): DayPart = when (Instant.ofEpochMilli(t).atOffset(ZoneOffset.ofHours(7)).hour) {
            in 5..10 -> MORNING
            in 11..17 -> DAY
            in 18..20 -> EVENING
            else -> NIGHT
        }
    }
}
