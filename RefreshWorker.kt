package ru.school200.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import org.jsoup.Jsoup
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class RefreshWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val doc = Jsoup.connect("https://www.school-200.ru/")
                .userAgent("Mozilla/5.0 (Android; School200Widget)")
                .timeout(20000)
                .get()

            val schedule = ScheduleParser.extract10A(doc)
            if (schedule.isNotBlank()) {
                val today = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
                applicationContext.getSharedPreferences("schedule", Context.MODE_PRIVATE)
                    .edit()
                    .putString("day_$today", schedule)
                    .putString(
                        "updated",
                        LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                    )
                    .apply()
            }

            ScheduleWidget.refreshAll(applicationContext)
            Result.success()
        } catch (_: Exception) {
            ScheduleWidget.refreshAll(applicationContext)
            Result.retry()
        }
    }
}

/**
 * Best-effort HTML parser. The school's page layout could not be verified
 * automatically, so this parser only extracts a nearby text block when it
 * finds a 10А heading. It intentionally does not invent lesson names or times.
 * If the site publishes a PDF or a separate attachment, a format-specific
 * parser will be needed.
 */
object ScheduleParser {
    private val classPattern = Regex("10\\s*[АA]", RegexOption.IGNORE_CASE)
    private val timePattern = Regex("\\b(?:[01]?\\d|2[0-3]):[0-5]\\d\\b")

    fun extract10A(doc: org.jsoup.nodes.Document): String {
        val candidates = doc.select("tr, li, article, section, p, div")
            .asSequence()
            .map { it.text().replace(Regex("\\s+"), " ").trim() }
            .filter { it.length in 12..1200 && classPattern.containsMatchIn(it) }
            .sortedBy { it.length }
            .toList()

        val candidate = candidates.firstOrNull { text ->
            timePattern.containsMatchIn(text) ||
                Regex("матем|русск|литератур|истор|англ|физик|хими|биолог|географ",
                    RegexOption.IGNORE_CASE).containsMatchIn(text)
        } ?: candidates.firstOrNull()

        if (candidate.isNullOrBlank()) return ""

        val cleaned = candidate
            .replace(Regex("(?i)10\\s*[АA]"), "10А")
            .take(260)

        return if (cleaned.length >= 12) cleaned else ""
    }
}
