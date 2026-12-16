package com.zhao.artexplore.c5

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.zhao.artexplore.R

/**
 * E32：桌面小部件宿主。
 * 小部件的 UI 画在桌面（Launcher）进程里——我们只能给它两样东西：
 * RemoteViews（界面的描述）和 PendingIntent（点击的响应授权）。
 */
class MyAppWidgetProvider: AppWidgetProvider() {

  companion object {
    const val ACTION_WIDGET_CLICK = "com.zhao.artexplore.c5.ACTION_WIDGET_CLICK"
  }

  private fun getClickPendingIntent(context: Context) =
    PendingIntent.getBroadcast(
      context, 0,
      Intent(context, MyAppWidgetProvider::class.java).apply {
        setAction(ACTION_WIDGET_CLICK)
      },
      // FLAG_UPDATE_CURRENT：重复获取时拿到最新授权（审阅补充：原实现缺这个，只剩默认"无则建有则复用"）
      // FLAG_MUTABLE：targetSdk 31+ 必须声明可变性；本授权不需要第三方改 extras，但保持可变以兼容系统填充
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
    )


  override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
    val views = RemoteViews(context.packageName, R.layout.c5_widget)
    views.setTextViewText(R.id.tv_widget, "小部件就绪")
    views.setOnClickPendingIntent(R.id.btn_widget, getClickPendingIntent(context))
    appWidgetIds.forEach {
      manager.updateAppWidget(it, views)
    }
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    if (intent.action == ACTION_WIDGET_CLICK) {
      val manager = AppWidgetManager.getInstance(context)
      val views = RemoteViews(context.packageName, R.layout.c5_widget)
      views.setTextViewText(R.id.tv_widget, "已在 ${System.currentTimeMillis() / 1000} 秒收到点击")
      manager.updateAppWidget(
        manager.getAppWidgetIds(ComponentName(context, MyAppWidgetProvider::class.java)),
        views
      )
    }
  }
}
