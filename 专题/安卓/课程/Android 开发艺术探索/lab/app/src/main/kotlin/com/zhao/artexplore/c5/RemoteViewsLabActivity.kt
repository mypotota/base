package com.zhao.artexplore.c5

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import com.zhao.artexplore.R
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C5RemoteviewsLabBinding

/**
 * E31：普通通知 vs 自定义 RemoteViews 通知。
 * 自定义布局由 RemoteViews 描述（每个 set 只是一条 Action 记录），
 * 跨进程后由系统通知进程按序回放——我们的进程从不碰通知栏的 View 对象。
 */
class RemoteViewsLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "RemoteViews"

  companion object {
    private const val CHANNEL_ID = "c5_remoteviews"
    private const val NORMAL_ID = 1000
    private const val REMOTE_ID = 1001
  }

  private lateinit var binding: C5RemoteviewsLabBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C5RemoteviewsLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnNormal.setOnClickListener { fire(remote = false) }
    binding.btnRemote.setOnClickListener { fire(remote = true) }
  }

  private fun fire(remote: Boolean) {
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= 26) {
      nm.createNotificationChannel(
        NotificationChannel(CHANNEL_ID, "RemoteViews 实验", NotificationManager.IMPORTANCE_DEFAULT)
      )
    }
    val builder = Notification.Builder(this, CHANNEL_ID)
      .setSmallIcon(android.R.drawable.sym_def_app_icon)
      .setContentTitle("普通内容标题")
      .setContentText("这是系统的标准通知布局")

    if (remote) {
      val remoteViews = RemoteViews(packageName, R.layout.c5_notification_remote)
      remoteViews.setTextViewText(R.id.tv_remote_title, "自定义 RemoteViews 通知")
      remoteViews.setTextViewText(R.id.tv_remote_content, "布局与更新都在我们进程描述，画在系统进程")
      remoteViews.setProgressBar(R.id.pb_remote, 100, 60, false)
      builder.setCustomContentView(remoteViews)
      builder.setCustomBigContentView(remoteViews)
    }

    nm.notify(if (remote) REMOTE_ID else NORMAL_ID, builder.build())
  }
}
