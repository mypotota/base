package com.zhao.artexplore.c11

import android.os.AsyncTask
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C11ThreadLabBinding
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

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

    // ③ 调度规则实测：core=2 / max=4 / queue=3，一口气提交 7 个 300ms 任务——七字诀逐字应验？
    binding.btnPoolRules.setOnClickListener {
      val t0 = SystemClock.uptimeMillis()
      val seq = AtomicInteger()
      val done = AtomicInteger()
      val pool = ThreadPoolExecutor(
        2, 4, 3L, TimeUnit.SECONDS,
        LinkedBlockingQueue(3),
      ) { r -> Thread(r, "E54-T${seq.incrementAndGet()}") }
      updateStatus("已建池 core=2/max=4/queue=3 并提交 7 个任务——盯住每次提交时的 poolSize/queue 数值")
      repeat(7) { i ->
        Log.d(
          TAG,
          "[提交#$i] poolSize=${pool.poolSize} queue=${pool.queue.size} active=${pool.activeCount}",
        )
        pool.execute {
          Log.d(
            TAG,
            "[T#$i] 开始 +${SystemClock.uptimeMillis() - t0}ms thread=${Thread.currentThread().name}",
          )
          SystemClock.sleep(300)
          Log.d(TAG, "[T#$i] 完成 +${SystemClock.uptimeMillis() - t0}ms")
          if (done.incrementAndGet() == 7) {
            Log.d(TAG, "[池] 7 个任务全部完成，shutdown() 退役")
            pool.shutdown()
          }
        }
      }
    }

    // ④ 拒绝策略（默认 AbortPolicy）：同池配置提交 8 个——第 8 个的下场
    binding.btnPoolAbort.setOnClickListener {
      val t0 = SystemClock.uptimeMillis()
      val seq = AtomicInteger()
      val done = AtomicInteger()
      val pool = ThreadPoolExecutor(
        2, 4, 3L, TimeUnit.SECONDS,
        LinkedBlockingQueue(3),
      ) { r -> Thread(r, "E54-A${seq.incrementAndGet()}") }
      var rejected = 0
      repeat(8) { i ->
        try {
          pool.execute {
            SystemClock.sleep(300)
            Log.d(
              TAG,
              "[A#$i] 完成 +${SystemClock.uptimeMillis() - t0}ms thread=${Thread.currentThread().name}",
            )
            if (done.incrementAndGet() == 7) pool.shutdown()
          }
        } catch (e: RejectedExecutionException) {
          rejected++
          Log.d(TAG, "[拒绝#$i] 第 ${i + 1} 个任务被拒：RejectedExecutionException（默认 AbortPolicy）")
        }
      }
      updateStatus("已提交 8 个任务，其中 $rejected 个被拒——被拒的那个去哪了？看 logcat")
    }

    // ⑤ CallerRunsPolicy 对照：同样 8 个任务——第 8 个由谁代跑？
    binding.btnPoolCaller.setOnClickListener {
      val t0 = SystemClock.uptimeMillis()
      val seq = AtomicInteger()
      val done = AtomicInteger()
      val pool = ThreadPoolExecutor(
        2, 4, 3L, TimeUnit.SECONDS,
        LinkedBlockingQueue(3),
      ) { r -> Thread(r, "E54-C${seq.incrementAndGet()}") }
      pool.rejectedExecutionHandler = ThreadPoolExecutor.CallerRunsPolicy()
      repeat(8) { i ->
        pool.execute {
          Log.d(
            TAG,
            "[C#$i] 开始 +${SystemClock.uptimeMillis() - t0}ms thread=${Thread.currentThread().name}",
          )
          SystemClock.sleep(300)
          Log.d(TAG, "[C#$i] 完成 +${SystemClock.uptimeMillis() - t0}ms")
          if (done.incrementAndGet() == 8) pool.shutdown()
        }
      }
      updateStatus("已提交 8 个任务（CallerRunsPolicy）——第 8 个由谁代跑？（提交后 300ms 内主线程会卡一下）")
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
