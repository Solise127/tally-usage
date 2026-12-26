package dev.solise.tally.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import dev.solise.tally.MainActivity
import dev.solise.tally.R
import dev.solise.tally.data.CurrencyMode
import dev.solise.tally.data.Formatters
import dev.solise.tally.data.TallyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class TallyWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val repo = TallyRepository(context.applicationContext)
        for (id in appWidgetIds) {
            renderWidget(context, appWidgetManager, id, repo)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repo = TallyRepository(context.applicationContext)
                    val settings = repo.loadSettings()
                    if (settings.isConfigured) {
                        repo.syncFromWebDav(settings, force = false)
                    }
                    updateAll(context.applicationContext)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "dev.solise.tally.ACTION_REFRESH_WIDGET"
        private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())

        fun requestUpdate(context: Context) {
            updateAll(context.applicationContext)
        }

        private fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TallyWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val repo = TallyRepository(context)
            for (id in ids) {
                renderWidget(context, manager, id, repo)
            }
        }

        private fun renderWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            repo: TallyRepository,
        ) {
            val snap = repo.loadWidgetSnapshot()
            val currency = runCatching { CurrencyMode.valueOf(snap.currency) }.getOrDefault(CurrencyMode.USD)
            val views = RemoteViews(context.packageName, R.layout.widget_tally)

            views.setTextViewText(R.id.widget_cost, Formatters.formatCostPrimary(snap.todayCostUsd, currency, snap.cnyPerUsd))
            views.setTextViewText(R.id.widget_tokens, Formatters.formatTokens(snap.todayTokens))

            val updatedLabel = snap.updatedAt?.let { raw ->
                runCatching { "同步于 ${TIME_FMT.format(Instant.parse(raw))}" }.getOrNull()
            } ?: "今日预估费用"
            views.setTextViewText(R.id.widget_meta_left, updatedLabel)

            val rightMeta = when {
                snap.todayRequests > 0L -> "${Formatters.formatExactNumber(snap.todayRequests)} 次请求"
                snap.cacheHitPct != null -> "缓存命中 ${snap.cacheHitPct}%"
                else -> "今日 Token"
            }
            views.setTextViewText(R.id.widget_meta_right, rightMeta)

            if (snap.topSubLabel != null && snap.topSubUsedPct != null) {
                val winText = snap.topSubWindowLabel?.let { " · $it" }.orEmpty()
                val remPct = (100 - snap.topSubUsedPct).coerceIn(0, 100)
                views.setTextViewText(R.id.widget_sub_title, "${snap.topSubLabel}$winText")
                views.setTextViewText(R.id.widget_sub_pct, snap.topSubValueText ?: "剩余 $remPct%")
                views.setProgressBar(R.id.widget_progress, 100, remPct, false)
                views.setViewVisibility(R.id.widget_sub_row, View.VISIBLE)
            } else if (snap.topSubLabel != null && snap.topSubValueText != null) {
                val winText = snap.topSubWindowLabel?.let { " · $it" }.orEmpty()
                views.setTextViewText(R.id.widget_sub_title, "${snap.topSubLabel}$winText")
                views.setTextViewText(R.id.widget_sub_pct, snap.topSubValueText)
                views.setProgressBar(R.id.widget_progress, 100, 100, false)
                views.setViewVisibility(R.id.widget_sub_row, View.VISIBLE)
            } else if (snap.cacheHitPct != null) {
                views.setTextViewText(R.id.widget_sub_title, "今日缓存命中率")
                views.setTextViewText(R.id.widget_sub_pct, "${snap.cacheHitPct}%")
                views.setProgressBar(R.id.widget_progress, 100, snap.cacheHitPct.coerceIn(0, 100), false)
                views.setViewVisibility(R.id.widget_sub_row, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_sub_row, View.GONE)
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            val refreshIntent = Intent(context, TallyWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                1,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPending)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
