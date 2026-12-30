package app.scanner

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Home-screen widgets (Sir scope): 2x1 Scan shortcut + 2x2 four
 *  shortcuts. Static RemoteViews, deep-link into MainActivity. */
abstract class ScannerWidget : AppWidgetProvider() {
    abstract val layoutId: Int
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            val views = RemoteViews(ctx.packageName, layoutId)
            fun bind(viewId: Int, open: String, req: Int) {
                val intent = Intent(ctx, MainActivity::class.java).apply {
                    putExtra("open", open)
                    putExtra("onboarded", true)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pi = PendingIntent.getActivity(
                    ctx, req, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(viewId, pi)
            }
            bind(R.id.widget_scan, "camera", 11)
            if (layoutId == R.layout.widget_scanner_2x2) {
                bind(R.id.widget_files, "files", 12)
                bind(R.id.widget_tools, "tools", 13)
                bind(R.id.widget_batch, "batch", 14)
            }
            mgr.updateAppWidget(id, views)
        }
    }
}

class ScannerWidget2x1 : ScannerWidget() {
    override val layoutId = R.layout.widget_scanner_2x1
}

class ScannerWidget2x2 : ScannerWidget() {
    override val layoutId = R.layout.widget_scanner_2x2
}
