package com.sakina.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Petite carte transparente (écran verrouillé ou d'accueil) : verset/dhikr qui change selon le moment et le jour, avec la source. */
class AyahWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { updateAll(c) }
    companion object {
        fun updateAll(c: Context) = runCatching {
            val wm = AppWidgetManager.getInstance(c); val ids = wm.getAppWidgetIds(ComponentName(c, AyahWidget::class.java))
            if (ids.isEmpty()) return@runCatching
            val (t, r) = LockWall.context(c)
            val v = RemoteViews(c.packageName, R.layout.widget_ayah)
            v.setTextViewText(R.id.aref, "سكينتي · $r"); v.setTextViewText(R.id.atxt, t)
            v.setOnClickPendingIntent(R.id.aroot, PendingIntent.getActivity(c, 7, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            wm.updateAppWidget(ids, v)
        }
    }
}
