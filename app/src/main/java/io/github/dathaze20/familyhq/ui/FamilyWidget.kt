package io.github.dathaze20.familyhq.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.github.dathaze20.familyhq.MainActivity
import io.github.dathaze20.familyhq.R
import java.time.LocalTime

/**
 * The home screen widget: Nova, what's coming up next on the family calendar, and how close the
 * family goal is. The app writes the two lines whenever they change; the widget just shows them,
 * so it needs no sign-in and no internet of its own. Tapping it opens Family HQ.
 */
class FamilyWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        private const val PREFS = "family_hq_widget"

        /** Saves the lines and refreshes every widget on the home screen. Cheap: skips if unchanged. */
        fun push(context: Context, line1: String, line2: String) {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (p.getString("l1", null) == line1 && p.getString("l2", null) == line2) return
            p.edit().putString("l1", line1).putString("l2", line2).apply()
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, FamilyWidget::class.java))
            ids.forEach { manager.updateAppWidget(it, views(context)) }
        }

        private fun views(context: Context): RemoteViews {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val v = RemoteViews(context.packageName, R.layout.widget_family)
            val hour = LocalTime.now().hour
            v.setImageViewResource(R.id.widget_nova, if (hour >= 20 || hour < 6) R.drawable.nova_sleep else R.drawable.nova_wave)
            v.setTextViewText(R.id.widget_line1, p.getString("l1", null) ?: "Open Family HQ to start")
            v.setTextViewText(R.id.widget_line2, p.getString("l2", null) ?: "")
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            v.setOnClickPendingIntent(R.id.widget_root, open)
            return v
        }
    }
}
