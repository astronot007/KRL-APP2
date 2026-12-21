package com.example.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.example.data.local.KrlPreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class KrlWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = KrlWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        KrlWidgetRefreshWorker.schedule(context, 15)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        KrlWidgetRefreshWorker.cancel(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val prefs = KrlPreferencesStore(context.applicationContext)
        CoroutineScope(Dispatchers.IO).launch {
            appWidgetIds.forEach { id ->
                prefs.clearWidgetPrefs(id)
            }
        }
    }
}
