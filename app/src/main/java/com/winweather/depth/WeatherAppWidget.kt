package com.winweather.depth

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WeatherAppWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val city = WeatherRepository.DEFAULT_CITIES.first()
                val state = WeatherRepository.fetchWeather(city)
                val iconEmoji = when (state.scene) {
                    "clear_day" -> "☀️"
                    "clear_night" -> "🌙"
                    "rain" -> "🌧️"
                    "storm" -> "⛈️"
                    else -> "⛅"
                }

                for (appWidgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_weather)
                    views.setTextViewText(R.id.tvWidgetTemp, "${state.temp}°")
                    views.setTextViewText(R.id.tvWidgetCity, city.name)
                    views.setTextViewText(R.id.tvWidgetCond, "${state.condition} • Terasa ${state.feelsLike}°")
                    views.setTextViewText(R.id.tvWidgetBadge, iconEmoji)

                    val intent = Intent(context, MainActivity::class.java)
                    val pi = PendingIntent.getActivity(
                        context,
                        appWidgetId,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widgetRoot, pi)
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
