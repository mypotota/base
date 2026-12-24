package com.zhao.artexplore.c10

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C10HandlerLeakLabBinding
import java.lang.ref.WeakReference

/**
 * E52 · Handler 延迟消息内存泄漏实验页（书 10.7 Handler 内存泄漏）。
 *
 * 泄漏链：主线程 Looper → MessageQueue → 60s 延迟 Message → Message.target(Handler)
 *        → 非静态 Handler 隐式持有的 Activity —— 消息不死，页面不灭。
 *
 * ① 埋雷（危险写法）：非静态 Handler + 60s 延迟消息 → 退出页面
 * ② 拆雷对照（安全写法）：文件级静态类 SafeHandler + WeakReference → 同样退出
 * ③ 验尸：Runtime.gc ×2 后查两组 WeakReference——谁还活着？
 * ④ 退出本页：制造「Activity 已死、消息还在队里」的验尸窗口
 */
class HandlerLeakLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "Handler泄漏实验"

  private lateinit var binding: C10HandlerLeakLabBinding
  private val instanceId: Int = ++instanceSeq

  // 约 2MB 页面载荷，让泄漏实例在内存中的分量可感
  @Suppress("unused")
  private val simulatedPagePayload = ByteArray(2 * 1024 * 1024)

  private var mineIsBuried = false
  private var mineIsSafe = false

  /** 危险写法：匿名对象引用了外类成员 instanceId → 隐式持有 this@HandlerLeakLabActivity（同 Java 非静态内部类）。 */
  private val dangerHandler = object : Handler(Looper.getMainLooper()) {
    override fun handleMessage(msg: Message) {
      Log.d(
        LEAK_TAG,
        "[危险组] 60s 消息到点——页面实例#$instanceId 早已 onDestroy，但引用链仍锁着它（泄漏）",
      )
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C10HandlerLeakLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.tvLeakTitle.text = "E52 · Handler 延迟消息内存泄漏（实例#$instanceId）"

    binding.btnBuryDanger.setOnClickListener {
      dangerInstances.add(WeakReference(this))
      mineIsBuried = true
      val n = instanceId // 只捕获局部 Int——泄漏链只留 Message→Handler→Activity 这一条，干净归因
      dangerHandler.postDelayed({
        Log.d(LEAK_TAG, "[危险组] 实例#$n 的 60s 计时 lambda 执行（无外类捕获）")
      }, 60_000)
      Log.d(LEAK_TAG, "[危险组#$instanceId] 已埋雷：60s 消息压队，Message→Handler→Activity 上锁。本页将退出并开新实例给对照组用。")
      updateStatus("[危险组#$instanceId] 已埋雷，正在退出并开出新实例……")
      // 关键设计：危险组与安全组必须是不同实例——同实例被 Handler 锁死后，安全组 WeakReference 永远不清空（对照组污染）
      finish()
      startActivity(Intent(this, HandlerLeakLabActivity::class.java))
    }

    binding.btnBurySafe.setOnClickListener {
      safeInstances.add(WeakReference(this))
      mineIsSafe = true
      val n = instanceId // 只捕获局部 Int：若 lambda 引用 instanceId（外类成员），Message.callback→Activity 会构成第二条泄漏链！
      SafeHandler(this).postDelayed({
        Log.d(LEAK_TAG, "[安全组] 实例#$n 的 60s 计时 lambda 执行")
      }, 60_000)
      Log.d(LEAK_TAG, "[安全组#$instanceId] 已拆雷：SafeHandler 文件级静态类 + WeakReference。本页退出，从上一页重进后验尸。")
      updateStatus("[安全组#$instanceId] 已拆雷，正在退出……请从上一页 ⑩ 重进后点③验尸。")
      finish()
    }

    binding.btnAutopsy.setOnClickListener {
      updateStatus("正在请求 ART GC 回收不可达对象…")
      Log.d(LEAK_TAG, "[验尸] 第一轮 Runtime.gc() + runFinalization()…")
      Runtime.getRuntime().gc()
      System.runFinalization()
      binding.root.postDelayed({
        Runtime.getRuntime().gc()
        System.runFinalization()
        Log.d(LEAK_TAG, "[验尸] 第二轮 GC 完成，开始清点两组 WeakReference…")
        binding.root.postDelayed({ autopsy() }, 120)
      }, 120)
    }

    binding.btnFinishPage.setOnClickListener {
      Log.d(LEAK_TAG, "[退出] 实例#$instanceId finish()——延迟消息仍在队列（若已埋雷）")
      finish()
    }

    refreshSummary("实例#$instanceId 就绪")
  }

  override fun onDestroy() {
    if (mineIsBuried) {
      Log.w(LEAK_TAG, "危险组#$instanceId onDestroy：60s 消息仍压队 → Message→Handler→Activity 引用链未断，等待验尸！")
    }
    if (mineIsSafe) {
      Log.d(LEAK_TAG, "安全组#$instanceId onDestroy：Handler 不持有页面，WeakReference 应随时置空")
    }
    super.onDestroy()
  }

  /** GC 后清点：危险组应「存活」（泄漏实锤），安全组应「已回收」。 */
  private fun autopsy() {
    val dangerAlive = dangerInstances.count { it.get() != null }
    val safeAlive = safeInstances.count { it.get() != null }
    val dangerDetail = dangerInstances.mapIndexed { i, ref ->
      val act = ref.get()
      "危险#${i + 1}:${if (act == null) "已回收" else if (act.isDestroyed) "仍存活(已销毁)·泄漏" else "仍存活(前台)"}"
    }
    val safeDetail = safeInstances.mapIndexed { i, ref ->
      val act = ref.get()
      "安全#${i + 1}:${if (act == null) "已回收✔" else if (act.isDestroyed) "仍存活(已销毁)" else "仍存活(前台)"}"
    }
    val verdict =
      if (dangerAlive > 0 && safeAlive == 0) "泄漏实锤：危险组 $dangerAlive/${dangerInstances.size} 存活，安全组全部回收"
      else "观察：危险组 $dangerAlive/${dangerInstances.size} 存活 | 安全组 $safeAlive/${safeInstances.size} 存活"
    val text = verdict + "\n" + dangerDetail.joinToString("  ") + "\n" + safeDetail.joinToString("  ")
    Log.d(LEAK_TAG, "[验尸结果] $verdict")
    dangerDetail.forEach { Log.d(LEAK_TAG, "[验尸结果] $it") }
    safeDetail.forEach { Log.d(LEAK_TAG, "[验尸结果] $it") }
    updateStatus(text)
  }

  private fun refreshSummary(prefix: String) {
    updateStatus(
      "$prefix | 危险组已埋 ${dangerInstances.size} 例 / 安全组已拆 ${safeInstances.size} 例\n" +
        "流程：①埋雷(危险实例，自动开新页) → ②拆雷(安全实例) → 从上一页⑩重进 → ③验尸（GC + WeakReference）",
    )
  }

  private fun updateStatus(text: String) {
    binding.tvLeakStatus.text = text
    Log.d(LEAK_TAG, "状态栏: $text")
  }

  companion object {
    const val LEAK_TAG = "LeakE52"
    private var instanceSeq = 0

    /** 两组历史实例的弱引用：若已被 GC 回收，ref.get() 变 null。 */
    val dangerInstances = mutableListOf<WeakReference<HandlerLeakLabActivity>>()
    val safeInstances = mutableListOf<WeakReference<HandlerLeakLabActivity>>()
  }
}

/**
 * 安全写法：文件级 private class（Kotlin 中即"静态"语义，不隐式持有任何外类），
 * 对 Activity 只握 WeakReference——延迟消息把 Handler 钉在队列里，也钉不住页面。
 */
private class SafeHandler(activity: HandlerLeakLabActivity) : Handler(Looper.getMainLooper()) {
  private val actRef = WeakReference(activity)

  override fun handleMessage(msg: Message) {
    val act = actRef.get()
    Log.d(
      "LeakE52",
      "[安全组] 60s 消息到点，Handler 仍被队列引用，但 Activity 存活=${act != null && !act.isDestroyed}",
    )
  }
}
