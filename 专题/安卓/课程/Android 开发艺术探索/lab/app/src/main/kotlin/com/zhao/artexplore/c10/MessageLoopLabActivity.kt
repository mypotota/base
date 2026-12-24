package com.zhao.artexplore.c10

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.MessageQueue
import android.os.SystemClock
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C10MessageLoopLabBinding
import kotlin.concurrent.thread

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
  private var idleCount = 0
  private var tIdle0 = 0L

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

    // ④ IdleHandler 时机对照：false-idle + 连发 3 条无延时消息——触发顺序？
    binding.btnIdleBasic.setOnClickListener {
      val idle = MessageQueue.IdleHandler {
        Log.d("IdleLab", "[idle#false] 触发 thread=${Thread.currentThread().name}")
        false // 用完即移除
      }
      mainHandler.looper.queue.addIdleHandler(idle)
      repeat(3) { i -> mainHandler.post { Log.d("IdleLab", "[消息$i] 执行") } }
      updateStatus("已注册 false-idle + 连发 3 条消息——idle 在何时触发？（logcat 顺序）")
    }

    // ⑤ delayed 消息压队 + true-idle：idle 是"队列空"还是"此刻没事干"？
    binding.btnIdleDelayed.setOnClickListener {
      idleCount = 0
      tIdle0 = SystemClock.uptimeMillis()
      mainHandler.looper.queue.addIdleHandler {
        idleCount++
        Log.d("IdleLab", "[idle#true#$idleCount] 触发 +${SystemClock.uptimeMillis() - tIdle0}ms")
        true // 保活：下次空闲还会再触发
      }
      mainHandler.postDelayed({ Log.d("IdleLab", "[delayed 800ms] 执行") }, 800)
      updateStatus("已注册 true-idle + postDelayed(800ms)——idle 立刻触发还是 800ms 后？")
    }

    // ⑥ 制造第二段空闲：验证 true-idle 的保活特性
    binding.btnIdleSecond.setOnClickListener {
      mainHandler.post { Log.d("IdleLab", "[手动消息] 执行") }
      updateStatus("已发一条手动消息——队列空后 true-idle 应再次触发（保活实锤？）")
    }

    // ⑦ 裸 Thread×3 抢跑：同批任务（0最慢450ms/1中300ms/2最快150ms），完成顺序？
    binding.btnNakedThreads.setOnClickListener {
      val t0 = SystemClock.uptimeMillis()
      repeat(3) { i ->
        val cost = ((3 - i) * 150).toLong()
        thread {
          Log.d(
            TAG,
            "[裸#$i] 开始 +${SystemClock.uptimeMillis() - t0}ms 耗时=${cost}ms " +
              "thread=${Thread.currentThread().name}",
          )
          SystemClock.sleep(cost)
          Log.d(TAG, "[裸#$i] 完成 +${SystemClock.uptimeMillis() - t0}ms")
        }
      }
      updateStatus("裸 Thread×3 已抢跑——logcat 看完成顺序：0,1,2 还是 2,1,0？")
    }

    // ⑧ HandlerThread 排队串行：同批任务投给一个常驻队列线程——顺序还乱吗？
    binding.btnSerialQueue.setOnClickListener {
      val t0 = SystemClock.uptimeMillis()
      val ht = HandlerThread("E51Worker").apply { start() }
      val h = Handler(ht.looper)
      repeat(3) { i ->
        val cost = ((3 - i) * 150).toLong()
        h.post {
          Log.d(
            TAG,
            "[队列#$i] 开始 +${SystemClock.uptimeMillis() - t0}ms 耗时=${cost}ms " +
              "thread=${Thread.currentThread().name}",
          )
          SystemClock.sleep(cost)
          Log.d(TAG, "[队列#$i] 完成 +${SystemClock.uptimeMillis() - t0}ms")
          if (i == 2) {
            Log.d(TAG, "[队列] 最后一个任务完成，quitSafely 退役")
            ht.quitSafely()
          }
        }
      }
      updateStatus("3 个任务已入队 HandlerThread——开始/完成顺序分别是什么？")
    }

    // ⑨ IntentService 连发 3 个 intent：串行 + 全部处理完自动 onDestroy
    binding.btnIntentService.setOnClickListener {
      repeat(3) { i ->
        startService(
          Intent(this, E51IntentService::class.java)
            .putExtra(E51IntentService.EXTRA_NO, i)
            .putExtra(E51IntentService.EXTRA_COST, (3 - i) * 150),
        )
      }
      updateStatus("已连发 3 个 intent——logcat 看串行顺序 + onDestroy 自动退役时机")
    }

    // ⑩ 打开 E52 泄漏实验页：埋雷 → 退出 → 重进 → 验尸
    binding.btnE52.setOnClickListener {
      startActivity(Intent(this, HandlerLeakLabActivity::class.java))
    }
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
