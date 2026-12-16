package com.zhao.artexplore.c1

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log

/**
 * 生命周期日志基类：所有回调都打印 [场景名#实例哈希]。
 *
 * 打实例哈希有两个目的：
 * 1. 异常重建（转屏、进程回收）时能看出 Activity 对象被重新创建了；
 * 2. 第 1 章下半讲启动模式时，用来判断"是新实例还是复用旧实例"。
 *
 * 教学约定：每个回调都先调 super 再打日志——书 1.1.2 强调，
 * super 里的逻辑（Framework 层的状态登记）必须最先执行，否则系统会崩溃。
 */
abstract class LifecycleLogActivity : Activity() {

  protected abstract val sceneName: String

  private val instanceHash: String
    get() = Integer.toHexString(System.identityHashCode(this))

  private fun log(method: String, detail: String = "") {
    val suffix = if (detail.isEmpty()) "" else " $detail"
    Log.d("LifeCycle", "[$sceneName#$instanceHash@task$taskId] $method$suffix")
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    log("onCreate", "savedInstanceState=${if (savedInstanceState == null) "null" else "非空(重建)"}")
  }

  override fun onRestart() {
    super.onRestart()
    log("onRestart")
  }

  override fun onStart() {
    super.onStart()
    log("onStart")
  }

  override fun onResume() {
    super.onResume()
    log("onResume")
  }

  override fun onPause() {
    super.onPause()
    log("onPause")
  }

  override fun onStop() {
    super.onStop()
    log("onStop")
  }

  override fun onDestroy() {
    super.onDestroy()
    log("onDestroy")
  }

  /**
   * 复用已存在实例时的入口：系统不再走 onCreate，改走这里（第 2 课主角）。
   * 注意：子类处理完必须 setIntent(intent)，否则 getIntent() 仍是旧意图——书 1.2.4 的经典坑。
   */
  override fun onNewIntent(intent: Intent?) {
    super.onNewIntent(intent)
    log("onNewIntent", "action=${intent?.action ?: "-"}")
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    log("onSaveInstanceState")
  }

  override fun onRestoreInstanceState(savedInstanceState: Bundle) {
    super.onRestoreInstanceState(savedInstanceState)
    log("onRestoreInstanceState")
  }
}
