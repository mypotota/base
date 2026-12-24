package com.zhao.artexplore.c10

import android.app.IntentService
import android.content.Intent
import android.os.SystemClock
import android.util.Log

/**
 * E51 · IntentService 考古标本：Service 的壳 + 内部自建 HandlerThread。
 *
 * 工作流：startService×N → intent 逐个入内部队列 → onHandleIntent 在子线程串行执行
 * → 每次处理完调 stopSelf(startId)，只有最后一个 startId 真正生效 → onDestroy 自动退役。
 *
 * （API 30 起 deprecated——后台 startService 限制抽走了它的地基，官方推荐 WorkManager。
 *   这里作为活标本实测其「排队串行 + 干完就走」的设计。）
 */
class E51IntentService : IntentService("E51Worker") {

  override fun onHandleIntent(intent: Intent?) {
    val no = intent?.getIntExtra(EXTRA_NO, -1) ?: -1
    val cost = intent?.getIntExtra(EXTRA_COST, 100) ?: 100
    Log.d(
      TAG,
      "[intent#$no] onHandleIntent 开始 thread=${Thread.currentThread().name} 耗时=${cost}ms",
    )
    SystemClock.sleep(cost.toLong())
    Log.d(TAG, "[intent#$no] 完成")
  }

  override fun onDestroy() {
    Log.d(TAG, "[IntentService] onDestroy —— 队列空了，最后一个 startId 的 stopSelf 生效，自动退役")
    super.onDestroy()
  }

  companion object {
    private const val TAG = "MsgLoop"
    const val EXTRA_NO = "no"
    const val EXTRA_COST = "cost"
  }
}
