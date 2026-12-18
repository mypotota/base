package com.zhao.artexplore.c9

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.Looper
import android.util.Log

/**
 * 第 9 章 · 实验用本地服务：全生命周期打点 + 线程证据。
 * 本章核心结论的观测点：组件回调全部在主线程执行（Binder 池收件 → H 消息 → 主线程）。
 */
class LoggedService : Service() {

  private val binder = LocalBinder()
  private var startCount = 0

  /** 本地 Binder：同进程 bind 时 app 拿到的就是它（跨进程时拿到的是它的代理——第 2 章 BinderPool 同构） */
  inner class LocalBinder : Binder() {
    fun getService(): LoggedService = this@LoggedService
  }

  /** 供 onServiceConnected 里调用的回执方法：返回线程信息，验证"组件回调在主线程" */
  fun ping(caller: String): String {
    val info = "Service 收到 ping('$caller') @ ${Thread.currentThread().name} 主线程=${isOnMain()}"
    Log.d(TAG, info)
    return info
  }

  override fun onCreate() {
    super.onCreate()
    logLife("onCreate")
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    startCount++
    logLife("onStartCommand startId=$startCount")
    return START_NOT_STICKY
  }

  override fun onBind(intent: Intent?): IBinder {
    logLife("onBind")
    return binder
  }

  override fun onUnbind(intent: Intent?): Boolean {
    logLife("onUnbind")
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    super.onDestroy()
    logLife("onDestroy")
  }

  private fun logLife(cb: String) {
    Log.d(TAG, "[$cb] thread=${Thread.currentThread().name} 主线程=${isOnMain()}")
  }

  private fun isOnMain(): Boolean = Looper.myLooper() == Looper.getMainLooper()

  companion object {
    private const val TAG = "ServiceLifeCycle"
  }
}
