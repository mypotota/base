package com.zhao.artexplore.c10

import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C10MessageLoopLabBinding

/**
 * 第 10 章 · 消息循环实验台。
 *
 * E49 三连测：
 *   ① 串行性 + 死循环≠ANR——主线程 post 耗时消息(sleep 1500)再 post 轻消息，
 *      看轻消息被执行的时刻（被拖住=串行实锤；期间不弹 ANR）
 *   ② HandlerThread——子线程 Looper 不用手写 loop()，消息跑在专用线程
 *   ③ quitSafely 后再 post——死线程投递：崩溃 / 静默 / 日志，三选一？
 */
class MessageLoopLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "消息循环实验"

  private lateinit var binding: C10MessageLoopLabBinding
  private val mainHandler = Handler(Looper.getMainLooper())
  private var worker: HandlerThread? = null
  private var workerHandler: Handler? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C10MessageLoopLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnMsgSerial.setOnClickListener {
      val t0 = SystemClock.uptimeMillis()
      updateStatus("已 post 两条消息：耗时(sleep 1500)在前、轻消息在后——看 logcat 执行时刻")
      mainHandler.post {
        Log.d(TAG, "[耗时消息] 开始 +${SystemClock.uptimeMillis() - t0}ms，sleep 1500ms…")
        SystemClock.sleep(1500)
        Log.d(TAG, "[耗时消息] 完成 +${SystemClock.uptimeMillis() - t0}ms")
        updateStatus("耗时消息完成于 +${SystemClock.uptimeMillis() - t0}ms——期间没弹 ANR（死循环≠ANR）")
      }
      mainHandler.post {
        Log.d(TAG, "[轻消息] 执行 +${SystemClock.uptimeMillis() - t0}ms thread=main")
        updateStatus("轻消息被拖到 +${SystemClock.uptimeMillis() - t0}ms 才执行——串行实锤")
      }
    }

    binding.btnMsgWorkerStart.setOnClickListener {
      if (worker != null) {
        updateStatus("HandlerThread 已在运行，点③注销后再赌 post 结果")
        return@setOnClickListener
      }
      worker = HandlerThread("E49Worker").apply { start() }
      workerHandler = Handler(worker!!.looper)
      workerHandler?.post {
        Log.d(TAG, "[HandlerThread] 消息执行于 thread=${Thread.currentThread().name}")
      }
      updateStatus("HandlerThread 已启动 + 投递一条消息（logcat 看 thread=E49Worker）")
    }

    binding.btnMsgWorkerQuit.setOnClickListener {
      if (worker == null) {
        updateStatus("还没启动 HandlerThread，先点②")
        return@setOnClickListener
      }
      worker?.quitSafely()
      worker = null
      val ok = workerHandler?.post { Log.d(TAG, "死线程消息——不应执行") } ?: false
      Log.d(TAG, "[quit 后 post] 返回值=$ok")
      updateStatus("quitSafely 后再 post：返回值=$ok（不崩溃？看 logcat MessageQueue 的 E 级日志）")
    }

    updateStatus(
      "先赌三件事再点：\n· ①里轻消息何时执行？会弹 ANR 吗？\n" +
        "· ②的消息跑在哪个线程？\n· ③quit 后再 post：崩溃 / 静默 / 日志三选一？"
    )
  }

  override fun onDestroy() {
    worker?.quitSafely()
    super.onDestroy()
  }

  private fun updateStatus(text: String) {
    binding.tvMsgStatus.text = text
    Log.d(TAG, "状态栏: $text")
  }

  companion object {
    private const val TAG = "MsgLoop"
  }
}
