package com.zhao.artexplore.c9

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C9BroadcastLabBinding

/**
 * 第 9 章 · 广播实验台。
 *
 * E47：动态注册专线三件套
 *   ① registerReceiver：铺设专线——LoadedApk 此刻自动创建 InnerReceiver（Binder 存根）递给 AMS
 *   ② sendBroadcast：事件逆行——AMS 匹配登记表 → 顺着存根 Binder 回调 → post 主线程
 *   ③ unregisterReceiver：拆专线——再点②还有回音吗？（两端契约的解除）
 */
class BroadcastLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "广播实验"

  private lateinit var binding: C9BroadcastLabBinding
  private var registered = false

  private val receiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      // ════════════════════════ TODO() 位置留白 ════════════════════════
      // 【输入/上下文】
      //   · intent：发送方 sendBroadcast() 塞来的那个 Intent
      //     （action = ACTION_PING，extra 里有一个 key 为 "token" 的字符串，值 "E47"）
      //   · context：注意——这不是你的 Activity！动态接收器拿到的是 Application 环境的
      //     ReceiverRestrictedContext（可以打印它的 javaClass 看看真身）
      //
      // 【思考方向 / 关键 API】
      //   ① 取指纹：intent?.action / intent?.getStringExtra("token")
      //   ② 线程证据（照抄 E46 LoggedService.ping() 的格式）：
      //      Thread.currentThread().name
      //      Looper.myLooper() == Looper.getMainLooper()
      //   ③ 回显：updateStatus(...) 把结论打上屏，方便截图
      //
      // 【预期效果】
      //   · 点②后 logcat -s BroadcastLab 出现
      //     [onReceive] action=...BROADCAST_PING token=E47 thread=main 主线程=true
      //   · ③注销后再点②：logcat 死寂、状态栏纹丝不动——专线已拆
      //
      TODO("实现 onReceive：提取 action/token → 打印 thread= 与 主线程= 证据 → updateStatus 回显")
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C9BroadcastLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnRegisterReceiver.setOnClickListener {
      if (registered) {
        updateStatus("已注册过（专线已在 AMS 登记簿上）")
        return@setOnClickListener
      }
      // 门禁⑤（Android 13 / targetSdk 33+ 强制）：动态接收器必须声明 EXPORTED 与否，
      // 否则 AMS 端裁决 SecurityException（异常经 Binder 回包搬回本进程抛出）。
      // RECEIVER_NOT_EXPORTED = 只有本 App + 系统广播能按这只铃——内部实验正确选型。
      registerReceiver(receiver, IntentFilter(ACTION_PING), Context.RECEIVER_NOT_EXPORTED)
      registered = true
      updateStatus("已注册：InnerReceiver 存根已递给 AMS（专线铺设完毕）")
    }

    binding.btnSendBroadcast.setOnClickListener {
      sendBroadcast(Intent(ACTION_PING).putExtra("token", "E47"))
      updateStatus("已发广播（logcat：onReceive 来了吗？哪个线程？）")
    }

    binding.btnUnregisterReceiver.setOnClickListener {
      if (!registered) {
        updateStatus("还没注册，不用注销")
        return@setOnClickListener
      }
      unregisterReceiver(receiver)
      registered = false
      updateStatus("已注销（专线已拆）——再点②试试，还有回音吗？")
    }

    updateStatus("先赌再点：\n· ②发出后 onReceive 在哪个线程？\n· ③注销后再②，还有回音吗？\n· onReceive 的 context 参数是谁？")
  }

  override fun onDestroy() {
    // 生命周期资源释放：Activity 死了专线必须拆，否则 AMS 还握着存根 → 泄漏 + 崩溃风险
    if (registered) {
      unregisterReceiver(receiver)
      Log.d(TAG, "onDestroy: 顺手注销残留接收器")
    }
    super.onDestroy()
  }

  private fun updateStatus(text: String) {
    binding.tvBroadcastStatus.text = text
    Log.d(TAG, "状态栏: $text")
  }

  companion object {
    const val ACTION_PING = "com.zhao.artexplore.action.BROADCAST_PING"
    const val TAG = "BroadcastLab"
  }
}
