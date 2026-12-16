package com.zhao.artexplore.c5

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
class MyAppWidgetProvider : AppWidgetProvider() {

  companion object {
    const val ACTION_WIDGET_CLICK = "com.zhao.artexplore.c5.ACTION_WIDGET_CLICK"
  }

  override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
    // TODO(human): 把初始界面推给每个 widget 实例——共 4 步：
    //  ① 构造 RemoteViews(context.packageName, R.layout.c5_widget)
    //  ② views.setTextViewText(R.id.tv_widget, "小部件就绪")
    //  ③ views.setOnClickPendingIntent(R.id.btn_widget, 点击授权)：
    //     PendingIntent.getBroadcast(context, 0,
    //       Intent(context, MyAppWidgetProvider::class.java).setAction(ACTION_WIDGET_CLICK),
    //       ???
    //     ）——??? 处是"两个 flag 的或运算"：
    //       其一回答"重复获取同一 Intent 时怎么办"（本场景每次都要拿到最新授权），
    //       其二是 targetSdk 31+ 强制的可变性声明（我们不需要别人改它）。
    //  ④ appWidgetIds.forEach { manager.updateAppWidget(it, views) }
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
