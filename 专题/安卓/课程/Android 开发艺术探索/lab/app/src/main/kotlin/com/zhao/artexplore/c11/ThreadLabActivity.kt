package com.zhao.artexplore.c11

import android.os.AsyncTask
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C11ThreadLabBinding

/**
 * 第 11 章 · 线程实验台。
 *
 * E53 双连测（书 11.2.1 AsyncTask）：
 *   ① 默认 execute()×3——同批 3 个任务（450/300/150ms），默认执行器给几个线程？顺序如何？
 *   ② executeOnExecutor(THREAD_POOL_EXECUTOR)×3——同一批任务的并行对照组。
 */
class ThreadLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "线程实验台"

  private lateinit var binding: C11ThreadLabBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C11ThreadLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    // ① AsyncTask 默认 execute×3：串行还是并行？各跑在几个线程上？
    binding.btnAsyncSerial.setOnClickListener {
      val t0 = SystemClock.uptimeMillis()
      updateStatus("已默认 execute()×3——各跑几个线程？开始/完成顺序？（logcat ThreadLab）")
      repeat(3) { i -> makeTask(i, t0).execute() }
    }

    // ② executeOnExecutor(THREAD_POOL_EXECUTOR)×3：与①的质变对照
    binding.btnAsyncParallel.setOnClickListener {
      val t0 = SystemClock.uptimeMillis()
      updateStatus("已 executeOnExecutor(THREAD_POOL_EXECUTOR)×3——与①比质变在哪？")
      repeat(3) { i -> makeTask(i, t0).executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR) }
    }
  }

  private fun updateStatus(text: String) {
    binding.tvThreadStatus.text = text
    Log.d(TAG, "状态栏: $text")
  }

  /** 同一批测试任务：任务0 最慢 450ms，任务1 中 300ms，任务2 最快 150ms。 */
  @Suppress("DEPRECATION")
  private fun makeTask(i: Int, t0: Long): AsyncTask<Void, Void, String> {
    return object : AsyncTask<Void, Void, String>() {
      override fun onPreExecute() {
        Log.d(
          TAG,
          "[AT#$i] onPreExecute +${SystemClock.uptimeMillis() - t0}ms " +
            "thread=${Thread.currentThread().name}",
        )
      }

      override fun doInBackground(vararg params: Void?): String {
        val cost = (3 - i) * 150L
        Log.d(
          TAG,
          "[AT#$i] doInBackground 开始 +${SystemClock.uptimeMillis() - t0}ms " +
            "thread=${Thread.currentThread().name} 耗时=${cost}ms",
        )
        SystemClock.sleep(cost)
        Log.d(TAG, "[AT#$i] doInBackground 完成 +${SystemClock.uptimeMillis() - t0}ms")
        return "task#$i-done"
      }

      override fun onPostExecute(result: String) {
        Log.d(
          TAG,
          "[AT#$i] onPostExecute thread=${Thread.currentThread().name} result=$result",
        )
      }
    }
  }

  companion object {
    private const val TAG = "ThreadLab"
  }
}
