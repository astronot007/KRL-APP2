package com.example.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.KrlPreferencesStore
import com.example.data.repository.KrlRepository
import java.util.concurrent.TimeUnit

class KrlWidgetRefreshWorker(
    private val appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val manager = GlanceAppWidgetManager(appContext)
            val glanceIds = manager.getGlanceIds(KrlWidget::class.java)
            if (glanceIds.isEmpty()) return Result.success()

            val prefs = KrlPreferencesStore(appContext)
            val repository = KrlRepository(appContext, prefs = prefs)

            glanceIds.forEach { glanceId ->
                val appWidgetId = manager.getAppWidgetId(glanceId)
                val (originId, destId) = prefs.getWidgetRoutePair(appWidgetId)
                val result = repository.fetchRouteJourney(originId, destId)
                result.onSuccess { journey ->
                    prefs.saveWidgetSnapshotForId(appWidgetId, journey.widgetSnapshot)
                }
                KrlWidget().update(appContext, glanceId)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "krl_widget_periodic_refresh"

        fun schedule(context: Context, intervalMinutes: Int) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (intervalMinutes <= 0) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            val safeMinutes = intervalMinutes.coerceAtLeast(15).toLong()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<KrlWidgetRefreshWorker>(safeMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
