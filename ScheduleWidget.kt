package ru.school200.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class ScheduleWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, manager, it) }

        val periodic = PeriodicWorkRequestBuilder<RefreshWorker>(30, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "school200-refresh", ExistingPeriodicWorkPolicy.UPDATE, periodic
        )
        WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<RefreshWorker>().build())
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ScheduleWidget::class.java))
            ids.forEach { render(context, manager, it) }
        }

        fun render(context: Context, manager: AppWidgetManager, id: Int) {
            val prefs = context.getSharedPreferences("schedule", Context.MODE_PRIVATE)
            val today = LocalDate.now()
            val key = today.format(DateTimeFormatter.ISO_DATE)
            val saved = prefs.getString("day_$key", null)
                ?: "Расписание ещё не распознано.\nОткрой приложение и попробуй обновить."
            val dayName = today.format(
                DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("ru"))
            ).uppercase(Locale("ru"))
            val updated = prefs.getString("updated", "нет данных")

            val views = RemoteViews(context.packageName, R.layout.widget)
            views.setTextViewText(R.id.day, dayName)
            views.setTextViewText(R.id.lessons, saved)
            views.setTextViewText(R.id.footer, "10А • Обновлено: $updated")

            val intent = Intent(context, MainActivity::class.java)
            val pending = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(id, views)
        }
    }
}
